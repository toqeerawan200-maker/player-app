package com.example.vault

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import java.io.EOFException
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import javax.crypto.SecretKey

/**
 * Custom Media3 [DataSource] that decrypts `vault://entry/<id>` files on the fly in 256 KB chunks.
 * Supports random-access seeking inside multi-GB videos with zero temporary plaintext files on disk.
 */
@OptIn(UnstableApi::class)
class VaultDataSource(
    private val vaultStorage: VaultStorageManager,
) : BaseDataSource(/* isNetwork = */ false) {

    private var currentUri: Uri? = null
    private var raf: RandomAccessFile? = null
    private var header: VaultCrypto.StreamHeader? = null
    private var masterKey: SecretKey? = null
    private var currentPosition: Long = 0L
    private var bytesRemaining: Long = C.LENGTH_UNSET.toLong()
    private var cachedChunkIdx: Int = -1
    private var cachedChunkPlain: ByteArray? = null
    private var opened: Boolean = false

    override fun open(dataSpec: DataSpec): Long {
        transferInitializing(dataSpec)
        val uri = dataSpec.uri
        currentUri = uri
        val entryId = uri.lastPathSegment
            ?: throw IOException("Missing vault entry ID in URI: $uri")
        val file: File = vaultStorage.resolveEncryptedFileById(entryId)
            ?: throw IOException("Vault item not found: $entryId")
        if (!file.exists()) {
            throw IOException("Encrypted vault file missing on disk")
        }

        val hdr = VaultCrypto.readHeader(file)
        val totalSize = hdr.plaintextSize
        if (totalSize < 0L) {
            throw IOException("Vault file header missing plaintext size")
        }
        val startPos = dataSpec.position
        if (startPos > totalSize) {
            throw EOFException("Requested position $startPos past end of vault file $totalSize")
        }

        val openRaf = RandomAccessFile(file, "r")
        raf = openRaf
        header = hdr
        masterKey = VaultCrypto.getOrCreateMasterKey()
        currentPosition = startPos
        bytesRemaining = if (dataSpec.length != C.LENGTH_UNSET.toLong()) {
            minOf(dataSpec.length, totalSize - startPos)
        } else {
            totalSize - startPos
        }
        cachedChunkIdx = -1
        cachedChunkPlain = null
        opened = true
        transferStarted(dataSpec)
        return bytesRemaining
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (bytesRemaining == 0L) return C.RESULT_END_OF_INPUT
        val hdr = header ?: return C.RESULT_END_OF_INPUT
        val openRaf = raf ?: return C.RESULT_END_OF_INPUT
        val key = masterKey ?: return C.RESULT_END_OF_INPUT

        val maxToRead = if (bytesRemaining == C.LENGTH_UNSET.toLong()) {
            length
        } else {
            minOf(length.toLong(), bytesRemaining).toInt()
        }
        if (maxToRead <= 0) return C.RESULT_END_OF_INPUT

        var totalCopied = 0
        while (totalCopied < maxToRead) {
            val chunkIdx = (currentPosition / hdr.chunkSize).toInt()
            if (chunkIdx >= hdr.chunkCount) break
            val inChunkOffset = (currentPosition % hdr.chunkSize).toInt()

            val plainChunk = if (chunkIdx == cachedChunkIdx && cachedChunkPlain != null) {
                cachedChunkPlain!!
            } else {
                val decoded = try {
                    VaultCrypto.decryptChunkAt(openRaf, hdr, chunkIdx, key)
                } catch (e: Exception) {
                    throw IOException("Failed to decrypt vault chunk $chunkIdx", e)
                }
                cachedChunkIdx = chunkIdx
                cachedChunkPlain = decoded
                decoded
            }

            val available = plainChunk.size - inChunkOffset
            if (available <= 0) break
            val copyCount = minOf(available, maxToRead - totalCopied)
            System.arraycopy(plainChunk, inChunkOffset, buffer, offset + totalCopied, copyCount)
            currentPosition += copyCount
            totalCopied += copyCount
            if (bytesRemaining != C.LENGTH_UNSET.toLong()) {
                bytesRemaining -= copyCount
            }
        }

        if (totalCopied == 0) return C.RESULT_END_OF_INPUT
        bytesTransferred(totalCopied)
        return totalCopied
    }

    override fun getUri(): Uri? = currentUri

    override fun close() {
        currentUri = null
        cachedChunkPlain = null
        cachedChunkIdx = -1
        header = null
        masterKey = null
        runCatching { raf?.close() }
        raf = null
        if (opened) {
            opened = false
            transferEnded()
        }
    }

    class Factory(
        private val vaultStorage: VaultStorageManager,
        private val fallbackFactory: DataSource.Factory,
    ) : DataSource.Factory {
        override fun createDataSource(): DataSource {
            return RoutingVaultDataSource(VaultDataSource(vaultStorage), fallbackFactory.createDataSource())
        }
    }

    /**
     * Routes `vault://` URIs to [VaultDataSource] and all other URIs (content://, file://, https://)
     * to the standard Media3 data source without overhead.
     */
    private class RoutingVaultDataSource(
        private val vaultDs: VaultDataSource,
        private val fallbackDs: DataSource,
    ) : DataSource {
        private var active: DataSource? = null

        override fun addTransferListener(transferListener: androidx.media3.datasource.TransferListener) {
            vaultDs.addTransferListener(transferListener)
            fallbackDs.addTransferListener(transferListener)
        }

        override fun open(dataSpec: DataSpec): Long {
            val chosen = if (dataSpec.uri.scheme.equals("vault", ignoreCase = true)) vaultDs else fallbackDs
            active = chosen
            return chosen.open(dataSpec)
        }

        override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
            return active?.read(buffer, offset, length) ?: C.RESULT_END_OF_INPUT
        }

        override fun getUri(): Uri? = active?.uri

        override fun getResponseHeaders(): Map<String, List<String>> {
            return active?.responseHeaders ?: emptyMap()
        }

        override fun close() {
            val cur = active
            active = null
            cur?.close()
        }
    }
}
