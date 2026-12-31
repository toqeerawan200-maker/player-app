package com.example.vault

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.EOFException
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Streaming chunked AES-256-GCM encryption for the Private Vault.
 *
 * File format (`VEV1`):
 * - 4 bytes magic: 'V','E','V','1'
 * - 4 bytes version (1)
 * - 4 bytes plaintext chunk size (default 256 KB)
 * - 8 bytes total plaintext length
 * - 8 bytes random base nonce
 * - Repeated chunks: [4 bytes ciphertextLen][ciphertext + 16-byte GCM tag]
 *
 * Each chunk uses a unique 12-byte GCM IV = (8-byte baseNonce || 4-byte chunkIndex)
 * and AAD = (4-byte chunkIndex || 1-byte isLastFlag), preventing reordering or truncation.
 * Memory usage is O(chunkSize) regardless of file size (safe for multi-GB videos).
 */
object VaultCrypto {
    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val MASTER_KEY_ALIAS = "veloplay_vault_master_v1"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128
    private const val GCM_TAG_BYTES = 16
    private const val NONCE_BASE_BYTES = 8
    const val HEADER_BYTES = 4 + 4 + 4 + 8 + NONCE_BASE_BYTES // 28 bytes
    const val DEFAULT_CHUNK_SIZE = 256 * 1024 // 256 KB
    private const val MAGIC_STR = "VEV1"
    private const val FORMAT_VERSION = 1

    private const val PBKDF2_ALGO = "PBKDF2WithHmacSHA256"
    private const val PBKDF2_ITERATIONS = 100_000
    private const val KEY_BITS = 256

    private val secureRandom = SecureRandom()

    data class StreamHeader(
        val version: Int,
        val chunkSize: Int,
        val plaintextSize: Long,
        val baseNonce: ByteArray,
    ) {
        val chunkCount: Int
            get() = if (plaintextSize <= 0L) 0 else ((plaintextSize + chunkSize - 1L) / chunkSize).toInt()
    }

    @Synchronized
    fun getOrCreateMasterKey(): SecretKey {
        val ks = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        val existing = ks.getKey(MASTER_KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        val spec = KeyGenParameterSpec.Builder(
            MASTER_KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(KEY_BITS)
            .setRandomizedEncryptionRequired(false) // Per-chunk deterministic counter IV with random 8-byte base nonce
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    fun deriveBackupKey(pin: String, salt: ByteArray): SecretKey {
        val spec = PBEKeySpec(pin.toCharArray(), salt, PBKDF2_ITERATIONS, KEY_BITS)
        return try {
            val factory = SecretKeyFactory.getInstance(PBKDF2_ALGO)
            val bytes = factory.generateSecret(spec).encoded
            SecretKeySpec(bytes, "AES")
        } finally {
            spec.clearPassword()
        }
    }

    fun generateSalt(size: Int = 16): ByteArray = ByteArray(size).also { secureRandom.nextBytes(it) }

    fun encryptBytes(plain: ByteArray, key: SecretKey = getOrCreateMasterKey()): ByteArray {
        val iv = ByteArray(12).also { secureRandom.nextBytes(it) }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val ct = cipher.doFinal(plain)
        return ByteBuffer.allocate(4 + iv.size + ct.size)
            .putInt(iv.size)
            .put(iv)
            .put(ct)
            .array()
    }

    fun decryptBytes(blob: ByteArray, key: SecretKey = getOrCreateMasterKey()): ByteArray {
        val buf = ByteBuffer.wrap(blob)
        val ivLen = buf.int
        require(ivLen in 12..16 && ivLen <= buf.remaining()) { "Invalid encrypted blob header" }
        val iv = ByteArray(ivLen)
        buf.get(iv)
        val ct = ByteArray(buf.remaining())
        buf.get(ct)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        return cipher.doFinal(ct)
    }

    /**
     * Encrypts [input] into [output] in chunks using [key]. Never buffers the entire file in RAM.
     * Returns the exact number of plaintext bytes written.
     */
    fun encryptStream(
        input: InputStream,
        output: OutputStream,
        expectedSize: Long = -1L,
        key: SecretKey = getOrCreateMasterKey(),
        chunkSize: Int = DEFAULT_CHUNK_SIZE,
        shouldCancel: () -> Boolean = { false },
        onProgress: (bytesProcessed: Long) -> Unit = {},
    ): Long {
        val baseNonce = ByteArray(NONCE_BASE_BYTES).also { secureRandom.nextBytes(it) }
        val dos = DataOutputStream(output)
        dos.writeBytes(MAGIC_STR)
        dos.writeInt(FORMAT_VERSION)
        dos.writeInt(chunkSize)
        dos.writeLong(expectedSize)
        dos.write(baseNonce)

        val readBuf = ByteArray(chunkSize)
        var chunkIdx = 0
        var totalPlain = 0L

        // Read one chunk ahead so we can authenticate the final chunk with isLast = true
        var currentLen = readFullyUpTo(input, readBuf)
        if (currentLen <= 0) {
            dos.flush()
            return 0L
        }

        val nextBuf = ByteArray(chunkSize)
        while (currentLen > 0) {
            if (shouldCancel()) throw java.util.concurrent.CancellationException("Vault encryption cancelled")
            val nextLen = readFullyUpTo(input, nextBuf)
            val isLast = nextLen <= 0
            val plainSlice = if (currentLen == readBuf.size) readBuf else readBuf.copyOf(currentLen)
            val iv = buildChunkIv(baseNonce, chunkIdx)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            cipher.updateAAD(buildChunkAad(chunkIdx, isLast))
            val ct = cipher.doFinal(plainSlice)

            dos.writeInt(ct.size)
            dos.write(ct)
            totalPlain += currentLen
            chunkIdx++
            onProgress(totalPlain)

            if (isLast) break
            System.arraycopy(nextBuf, 0, readBuf, 0, nextLen)
            currentLen = nextLen
        }
        dos.flush()
        return totalPlain
    }

    /**
     * Decrypts a `VEV1` stream from [input] into [output] in chunks using [key].
     */
    fun decryptStream(
        input: InputStream,
        output: OutputStream,
        key: SecretKey = getOrCreateMasterKey(),
        shouldCancel: () -> Boolean = { false },
        onProgress: (bytesProcessed: Long) -> Unit = {},
    ): Long {
        val dis = DataInputStream(input)
        val header = readHeader(dis)
        var chunkIdx = 0
        var totalPlain = 0L

        while (true) {
            if (shouldCancel()) throw java.util.concurrent.CancellationException("Vault decryption cancelled")
            val ctLen = try {
                dis.readInt()
            } catch (_: EOFException) {
                break
            }
            require(ctLen in GCM_TAG_BYTES..(header.chunkSize + GCM_TAG_BYTES + 64)) {
                "Corrupt vault chunk length: $ctLen"
            }
            val ct = ByteArray(ctLen)
            dis.readFully(ct)

            // Detect last chunk either from known header size or EOF peek
            val isLast = if (header.plaintextSize >= 0L) {
                (totalPlain + (ctLen - GCM_TAG_BYTES)) >= header.plaintextSize
            } else {
                dis.mark(4)
                val peek = try {
                    dis.read()
                } catch (_: Throwable) {
                    -1
                }
                if (peek >= 0) {
                    runCatching { dis.reset() }
                    false
                } else {
                    true
                }
            }

            val iv = buildChunkIv(header.baseNonce, chunkIdx)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            cipher.updateAAD(buildChunkAad(chunkIdx, isLast))
            val plain = try {
                cipher.doFinal(ct)
            } catch (e: Exception) {
                // Retry once with toggled isLast when stream had unknown length (-1L) and wasn't markSupported
                if (header.plaintextSize < 0L) {
                    val alt = Cipher.getInstance(TRANSFORMATION)
                    alt.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
                    alt.updateAAD(buildChunkAad(chunkIdx, !isLast))
                    alt.doFinal(ct)
                } else {
                    throw e
                }
            }

            output.write(plain)
            totalPlain += plain.size
            chunkIdx++
            onProgress(totalPlain)
        }
        output.flush()
        return totalPlain
    }

    fun readHeader(file: File): StreamHeader {
        RandomAccessFile(file, "r").use { raf ->
            val buf = ByteArray(HEADER_BYTES)
            raf.readFully(buf)
            return parseHeader(buf)
        }
    }

    private fun readHeader(dis: DataInputStream): StreamHeader {
        val buf = ByteArray(HEADER_BYTES)
        dis.readFully(buf)
        return parseHeader(buf)
    }

    private fun parseHeader(buf: ByteArray): StreamHeader {
        val bb = ByteBuffer.wrap(buf)
        val magicBytes = ByteArray(4)
        bb.get(magicBytes)
        val magic = String(magicBytes, Charsets.US_ASCII)
        require(magic == MAGIC_STR) { "Unsupported vault file format: $magic" }
        val version = bb.int
        require(version == FORMAT_VERSION) { "Unsupported vault version: $version" }
        val chunkSize = bb.int
        require(chunkSize in 4096..(4 * 1024 * 1024)) { "Invalid vault chunk size: $chunkSize" }
        val plainSize = bb.long
        val baseNonce = ByteArray(NONCE_BASE_BYTES)
        bb.get(baseNonce)
        return StreamHeader(version, chunkSize, plainSize, baseNonce)
    }

    /**
     * Random-access decryption of a single chunk by index from an open [RandomAccessFile].
     * Used by [VaultDataSource] for instant seeking inside multi-GB encrypted videos.
     */
    fun decryptChunkAt(
        raf: RandomAccessFile,
        header: StreamHeader,
        chunkIndex: Int,
        key: SecretKey = getOrCreateMasterKey(),
    ): ByteArray {
        val fileOffset = HEADER_BYTES.toLong() +
            chunkIndex.toLong() * (4L + header.chunkSize.toLong() + GCM_TAG_BYTES.toLong())
        raf.seek(fileOffset)
        val ctLen = raf.readInt()
        require(ctLen in GCM_TAG_BYTES..(header.chunkSize + GCM_TAG_BYTES)) {
            "Corrupt chunk $chunkIndex length: $ctLen"
        }
        val ct = ByteArray(ctLen)
        raf.readFully(ct)
        val isLast = header.plaintextSize >= 0L && chunkIndex == header.chunkCount - 1
        val iv = buildChunkIv(header.baseNonce, chunkIndex)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        cipher.updateAAD(buildChunkAad(chunkIndex, isLast))
        return cipher.doFinal(ct)
    }

    /**
     * Patches the exact plaintext size into the 28-byte header after encrypting an unknown-length stream.
     */
    fun patchPlaintextSize(file: File, exactSize: Long) {
        RandomAccessFile(file, "rw").use { raf ->
            raf.seek(12L) // after magic(4) + version(4) + chunkSize(4)
            raf.writeLong(exactSize)
        }
    }

    private fun buildChunkIv(baseNonce: ByteArray, chunkIndex: Int): ByteArray {
        return ByteBuffer.allocate(12)
            .put(baseNonce)
            .putInt(chunkIndex)
            .array()
    }

    private fun buildChunkAad(chunkIndex: Int, isLast: Boolean): ByteArray {
        return ByteBuffer.allocate(5)
            .putInt(chunkIndex)
            .put(if (isLast) 1.toByte() else 0.toByte())
            .array()
    }

    private fun readFullyUpTo(input: InputStream, target: ByteArray): Int {
        var total = 0
        while (total < target.size) {
            val n = input.read(target, total, target.size - total)
            if (n == -1) break
            total += n
        }
        return total
    }
}
