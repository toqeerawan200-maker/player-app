package com.example.vault

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.Log
import android.util.LruCache
import android.webkit.MimeTypeMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.coroutineContext

/**
 * Manages the app-private encrypted Private Vault stored under `filesDir/vault/`.
 * - Random UUID filenames on disk; original names & metadata live only in `index.enc`.
 * - Streaming chunked AES-256-GCM encryption for arbitrarily large files (multi-GB safe).
 * - Temporary decrypted documents live exclusively under `cacheDir/vault_temp/`.
 * - PIN-protected `.vpvault` backup/restore archives survive app uninstall or device transfer.
 */
class VaultStorageManager(private val context: Context) {

    private val vaultDir: File by lazy {
        File(context.filesDir, "vault").apply { mkdirs() }
    }
    private val thumbsDir: File by lazy {
        File(vaultDir, "thumbs").apply { mkdirs() }
    }
    private val tempDir: File by lazy {
        File(context.cacheDir, "vault_temp").apply { mkdirs() }
    }
    private val indexFile: File by lazy {
        File(vaultDir, "index.enc")
    }

    private val indexMutex = Mutex()
    private val _indexFlow = MutableStateFlow(VaultIndex())
    val indexFlow: StateFlow<VaultIndex> = _indexFlow.asStateFlow()

    private val _progressFlow = MutableStateFlow(VaultProgressState())
    val progressFlow: StateFlow<VaultProgressState> = _progressFlow.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    private val cancelFlag = AtomicBoolean(false)
    private val thumbCache = LruCache<String, ByteArray>(128)
    @Volatile
    private var loaded = false

    fun clearError() {
        _lastError.value = null
    }

    fun requestCancel() {
        cancelFlag.set(true)
    }

    fun clearThumbMemoryCache() {
        thumbCache.evictAll()
    }

    /**
     * Returns true when encrypted vault metadata or encrypted payload files exist on disk,
     * even if the in-memory index has not been decrypted yet.
     */
    fun hasPersistedVaultData(): Boolean {
        return runCatching {
            if (indexFile.exists() && indexFile.length() > 0L) return@runCatching true
            val dir = File(context.filesDir, "vault")
            if (!dir.exists()) return@runCatching false
            dir.listFiles()?.any { f -> f.isFile && f.name.endsWith(".enc") } == true
        }.getOrDefault(false)
    }

    suspend fun ensureLoaded(forceRetry: Boolean = false): VaultIndex = withContext(Dispatchers.IO) {
        if (loaded && !forceRetry) return@withContext _indexFlow.value
        indexMutex.withLock {
            if (!loaded || forceRetry) {
                try {
                    val parsed = readIndexInternal()
                    _indexFlow.value = parsed
                    loaded = true
                    _lastError.value = null
                } catch (t: Throwable) {
                    com.example.VeloPlayApp.recordNonFatal(context, "VaultLoad", t)
                    _lastError.value = t.localizedMessage ?: "Unable to open encrypted Vault storage."
                    loaded = false
                }
            }
            _indexFlow.value
        }
    }

    fun resolveEncryptedFileById(entryId: String): File? {
        val entry = _indexFlow.value.entries.firstOrNull { it.id == entryId } ?: return null
        return safeChildFile(vaultDir, entry.diskFileName)
    }

    fun cleanTempDecryptedFiles() {
        runCatching {
            val root = File(context.cacheDir, "vault_temp")
            if (root.exists()) {
                root.listFiles()?.forEach { f ->
                    runCatching { f.deleteRecursively() }
                }
            }
        }
    }

    suspend fun getVaultStorageUsedBytes(): Long = withContext(Dispatchers.IO) {
        runCatching {
            vaultDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        }.getOrDefault(0L)
    }

    suspend fun importUris(
        uris: List<Uri>,
        defaultType: VaultMediaType? = null,
        targetFolderId: String? = null,
    ): Pair<List<VaultEntry>, VaultOperationResult> = withContext(Dispatchers.IO) {
        if (uris.isEmpty()) return@withContext emptyList<VaultEntry>() to VaultOperationResult.Failure("No files selected.")
        ensureLoaded()
        cancelFlag.set(false)
        val imported = mutableListOf<VaultEntry>()
        val errors = mutableListOf<String>()
        try {
            uris.forEachIndexed { idx, uri ->
                coroutineContext.ensureActive()
                if (cancelFlag.get()) throw CancellationException("Import cancelled")
                val meta = queryUriMeta(uri)
                val mime = meta.mimeType.ifBlank { guessMimeFromName(meta.displayName) }
                val mediaType = defaultType ?: classifyMediaType(mime, meta.displayName)

                _progressFlow.value = VaultProgressState(
                    active = true,
                    label = "Encrypting to Vault",
                    currentItem = idx + 1,
                    totalItems = uris.size,
                    fraction = idx.toFloat() / uris.size.toFloat(),
                    detail = meta.displayName,
                )

                val freeBytes = availableBytes(vaultDir)
                val requiredBytes = (meta.sizeBytes.coerceAtLeast(0L) + 16L * 1024L * 1024L)
                if (freeBytes in 1L until requiredBytes) {
                    errors.add("${meta.displayName}: Not enough storage space.")
                    return@forEachIndexed
                }

                val entryId = UUID.randomUUID().toString()
                val diskName = "${UUID.randomUUID()}.enc"
                val destFile = safeChildFile(vaultDir, diskName)
                if (destFile == null) {
                    errors.add("${meta.displayName}: Invalid storage path.")
                    return@forEachIndexed
                }

                val plainResult = runCatching {
                    val input = context.contentResolver.openInputStream(uri)
                        ?: throw IllegalStateException("Cannot read selected file")
                    val totalWritten = input.use { rawIn ->
                        BufferedInputStream(rawIn, 64 * 1024).use { bin ->
                            FileOutputStream(destFile).use { rawOut ->
                                BufferedOutputStream(rawOut, 64 * 1024).use { bout ->
                                    VaultCrypto.encryptStream(
                                        input = bin,
                                        output = bout,
                                        expectedSize = meta.sizeBytes.takeIf { it >= 0L } ?: -1L,
                                        shouldCancel = { cancelFlag.get() },
                                        onProgress = { done ->
                                            val itemFrac = if (meta.sizeBytes > 0L) {
                                                (done.toFloat() / meta.sizeBytes.toFloat()).coerceIn(0f, 1f)
                                            } else {
                                                0.5f
                                            }
                                            val overall = ((idx + itemFrac) / uris.size.toFloat()).coerceIn(0f, 1f)
                                            _progressFlow.value = VaultProgressState(
                                                active = true,
                                                label = "Encrypting to Vault",
                                                currentItem = idx + 1,
                                                totalItems = uris.size,
                                                fraction = overall,
                                                detail = meta.displayName,
                                            )
                                        },
                                    )
                                }
                            }
                        }
                    }
                    if (meta.sizeBytes < 0L) {
                        VaultCrypto.patchPlaintextSize(destFile, totalWritten)
                    }
                    totalWritten
                }

                if (plainResult.isFailure) {
                    runCatching { destFile.delete() }
                    val ex = plainResult.exceptionOrNull()
                    if (ex is CancellationException) throw ex
                    errors.add("${meta.displayName}: ${ex?.localizedMessage ?: "Encryption failed"}")
                    return@forEachIndexed
                }

                val finalSize = plainResult.getOrDefault(0L)
                val probe = extractQuickMediaProbe(uri, mediaType)
                val thumbName = createEncryptedThumbnail(uri, mediaType)

                val entry = VaultEntry(
                    id = entryId,
                    diskFileName = diskName,
                    thumbFileName = thumbName,
                    displayName = sanitizeDisplayName(meta.displayName),
                    mimeType = mime,
                    mediaType = mediaType,
                    sizeBytes = finalSize,
                    durationMs = probe.durationMs,
                    width = probe.width,
                    height = probe.height,
                    originalPath = uri.toString(),
                    addedAtMs = System.currentTimeMillis(),
                    folderId = targetFolderId,
                )
                imported.add(entry)
            }

            if (imported.isNotEmpty()) {
                mutateIndex { idx ->
                    idx.copy(entries = imported + idx.entries)
                }
            }

            val result = when {
                imported.isNotEmpty() && errors.isEmpty() ->
                    VaultOperationResult.Success("Added ${imported.size} item(s) to Vault.", imported.size)
                imported.isNotEmpty() ->
                    VaultOperationResult.Success("Added ${imported.size}; ${errors.size} failed.", imported.size)
                else ->
                    VaultOperationResult.Failure(errors.firstOrNull() ?: "Could not add selected files.")
            }
            imported to result
        } catch (_: CancellationException) {
            if (imported.isNotEmpty()) {
                mutateIndex { idx -> idx.copy(entries = imported + idx.entries) }
            }
            imported to VaultOperationResult.Failure("Import cancelled (${imported.size} saved).")
        } finally {
            _progressFlow.value = VaultProgressState(active = false)
        }
    }

    suspend fun readDecryptedThumbnail(entry: VaultEntry): ByteArray? = withContext(Dispatchers.IO) {
        val thumbName = entry.thumbFileName ?: return@withContext null
        thumbCache.get(entry.id)?.let { return@withContext it }
        val file = safeChildFile(thumbsDir, thumbName) ?: return@withContext null
        if (!file.exists()) return@withContext null
        val plain = runCatching {
            VaultCrypto.decryptBytes(file.readBytes())
        }.getOrNull() ?: return@withContext null
        thumbCache.put(entry.id, plain)
        plain
    }

    suspend fun readDecryptedImageBytes(entry: VaultEntry, maxBytes: Long = 24L * 1024L * 1024L): ByteArray? =
        withContext(Dispatchers.IO) {
            if (entry.sizeBytes > maxBytes) {
                return@withContext readDecryptedThumbnail(entry)
            }
            val encFile = safeChildFile(vaultDir, entry.diskFileName) ?: return@withContext null
            if (!encFile.exists()) return@withContext null
            runCatching {
                val out = ByteArrayOutputStream(entry.sizeBytes.coerceIn(1024L, maxBytes).toInt())
                FileInputStream(encFile).use { raw ->
                    BufferedInputStream(raw, 64 * 1024).use { bin ->
                        VaultCrypto.decryptStream(bin, out)
                    }
                }
                out.toByteArray()
            }.getOrNull()
        }

    suspend fun prepareTempDecryptedDocument(entry: VaultEntry): File? = withContext(Dispatchers.IO) {
        val encFile = safeChildFile(vaultDir, entry.diskFileName) ?: return@withContext null
        if (!encFile.exists()) return@withContext null
        val safeName = sanitizeDisplayName(entry.displayName).ifBlank { "document_${entry.id}" }
        val outFile = safeChildFile(tempDir, "${entry.id.take(8)}_$safeName") ?: return@withContext null
        val freeBytes = availableBytes(tempDir)
        if (freeBytes in 1L until (entry.sizeBytes + 4L * 1024L * 1024L)) {
            return@withContext null
        }
        val ok = runCatching {
            tempDir.mkdirs()
            FileInputStream(encFile).use { rawIn ->
                BufferedInputStream(rawIn, 64 * 1024).use { bin ->
                    FileOutputStream(outFile).use { rawOut ->
                        BufferedOutputStream(rawOut, 64 * 1024).use { bout ->
                            VaultCrypto.decryptStream(bin, bout)
                        }
                    }
                }
            }
            true
        }.getOrDefault(false)
        if (!ok) {
            runCatching { outFile.delete() }
            null
        } else {
            outFile
        }
    }

    suspend fun restoreEntries(
        entries: List<VaultEntry>,
        customTreeUri: Uri? = null,
        deleteAfterRestore: Boolean = false,
    ): VaultOperationResult = withContext(Dispatchers.IO) {
        if (entries.isEmpty()) return@withContext VaultOperationResult.Failure("No items selected.")
        ensureLoaded()
        cancelFlag.set(false)
        var restored = 0
        val errors = mutableListOf<String>()
        try {
            entries.forEachIndexed { idx, entry ->
                coroutineContext.ensureActive()
                if (cancelFlag.get()) throw CancellationException("Restore cancelled")
                val encFile = safeChildFile(vaultDir, entry.diskFileName)
                if (encFile == null || !encFile.exists()) {
                    errors.add("${entry.displayName}: File missing in Vault.")
                    return@forEachIndexed
                }
                _progressFlow.value = VaultProgressState(
                    active = true,
                    label = "Restoring from Vault",
                    currentItem = idx + 1,
                    totalItems = entries.size,
                    fraction = idx.toFloat() / entries.size.toFloat(),
                    detail = entry.displayName,
                )

                val ok = runCatching {
                    val outStream = if (customTreeUri != null) {
                        val docUri = createSafDocument(customTreeUri, entry.mimeType, entry.displayName)
                            ?: throw IllegalStateException("Cannot create file in chosen folder")
                        context.contentResolver.openOutputStream(docUri)
                            ?: throw IllegalStateException("Cannot open chosen folder stream")
                    } else {
                        val mediaUri = insertIntoPublicMediaStore(entry)
                            ?: throw IllegalStateException("Cannot create public file")
                        context.contentResolver.openOutputStream(mediaUri)
                            ?: throw IllegalStateException("Cannot write to public storage")
                    }
                    outStream.use { rawOut ->
                        BufferedOutputStream(rawOut, 64 * 1024).use { bout ->
                            FileInputStream(encFile).use { rawIn ->
                                BufferedInputStream(rawIn, 64 * 1024).use { bin ->
                                    VaultCrypto.decryptStream(
                                        input = bin,
                                        output = bout,
                                        shouldCancel = { cancelFlag.get() },
                                        onProgress = { done ->
                                            val itemFrac = if (entry.sizeBytes > 0L) {
                                                (done.toFloat() / entry.sizeBytes.toFloat()).coerceIn(0f, 1f)
                                            } else 0.5f
                                            _progressFlow.value = VaultProgressState(
                                                active = true,
                                                label = "Restoring from Vault",
                                                currentItem = idx + 1,
                                                totalItems = entries.size,
                                                fraction = ((idx + itemFrac) / entries.size.toFloat()).coerceIn(0f, 1f),
                                                detail = entry.displayName,
                                            )
                                        },
                                    )
                                }
                            }
                        }
                    }
                    true
                }

                if (ok.isSuccess) {
                    restored++
                    if (deleteAfterRestore) {
                        removeEntryFiles(entry)
                    }
                } else {
                    val ex = ok.exceptionOrNull()
                    if (ex is CancellationException) throw ex
                    errors.add("${entry.displayName}: ${ex?.localizedMessage ?: "Restore failed"}")
                }
            }

            if (deleteAfterRestore && restored > 0) {
                val restoredIds = entries.map { it.id }.toSet()
                mutateIndex { idx -> idx.copy(entries = idx.entries.filterNot { it.id in restoredIds && safeChildFile(vaultDir, it.diskFileName)?.exists() != true }) }
            }

            when {
                restored > 0 && errors.isEmpty() -> VaultOperationResult.Success("Restored $restored item(s).", restored)
                restored > 0 -> VaultOperationResult.Success("Restored $restored; ${errors.size} failed.", restored)
                else -> VaultOperationResult.Failure(errors.firstOrNull() ?: "Restore failed.")
            }
        } catch (_: CancellationException) {
            VaultOperationResult.Failure("Restore cancelled ($restored done).")
        } finally {
            _progressFlow.value = VaultProgressState(active = false)
        }
    }

    suspend fun createFolder(name: String): VaultFolder? = withContext(Dispatchers.IO) {
        val clean = name.trim().take(48)
        if (clean.isBlank()) return@withContext null
        val folder = VaultFolder(
            id = UUID.randomUUID().toString(),
            name = clean,
            createdAtMs = System.currentTimeMillis(),
        )
        mutateIndex { idx -> idx.copy(folders = idx.folders + folder) }
        folder
    }

    suspend fun renameFolder(folderId: String, newName: String) = withContext(Dispatchers.IO) {
        val clean = newName.trim().take(48)
        if (clean.isBlank()) return@withContext
        mutateIndex { idx ->
            idx.copy(folders = idx.folders.map { if (it.id == folderId) it.copy(name = clean) else it })
        }
    }

    suspend fun deleteFolder(folderId: String) = withContext(Dispatchers.IO) {
        mutateIndex { idx ->
            idx.copy(
                folders = idx.folders.filterNot { it.id == folderId },
                entries = idx.entries.map { if (it.folderId == folderId) it.copy(folderId = null) else it },
            )
        }
    }

    suspend fun renameEntry(entryId: String, newName: String) = withContext(Dispatchers.IO) {
        val clean = sanitizeDisplayName(newName)
        if (clean.isBlank()) return@withContext
        mutateIndex { idx ->
            idx.copy(entries = idx.entries.map { if (it.id == entryId) it.copy(displayName = clean) else it })
        }
    }

    suspend fun moveEntriesToFolder(entryIds: Set<String>, folderId: String?) = withContext(Dispatchers.IO) {
        mutateIndex { idx ->
            idx.copy(entries = idx.entries.map { if (it.id in entryIds) it.copy(folderId = folderId) else it })
        }
    }

    suspend fun deleteEntries(entryIds: Set<String>): Int = withContext(Dispatchers.IO) {
        val index = ensureLoaded()
        val toRemove = index.entries.filter { it.id in entryIds }
        toRemove.forEach { entry ->
            removeEntryFiles(entry)
            thumbCache.remove(entry.id)
        }
        mutateIndex { idx ->
            idx.copy(entries = idx.entries.filterNot { it.id in entryIds })
        }
        toRemove.size
    }

    /**
     * Exports a PIN-protected `.vpvault` archive containing the entire vault index + all files.
     * Each entry is decrypted from the device Keystore key and re-encrypted in streaming chunks
     * under a PBKDF2-derived key from [backupPin], so backups work across reinstalls/devices.
     */
    suspend fun exportEncryptedBackup(
        targetUri: Uri,
        backupPin: String,
    ): VaultOperationResult = withContext(Dispatchers.IO) {
        if (backupPin.length < 4) {
            return@withContext VaultOperationResult.Failure("Set a 4+ digit Vault PIN before exporting a backup.")
        }
        val index = ensureLoaded()
        cancelFlag.set(false)
        try {
            val salt = VaultCrypto.generateSalt(16)
            val backupKey = VaultCrypto.deriveBackupKey(backupPin, salt)
            val rawOut = context.contentResolver.openOutputStream(targetUri)
                ?: return@withContext VaultOperationResult.Failure("Cannot write to selected backup location.")
            rawOut.use { os ->
                val dos = DataOutputStream(BufferedOutputStream(os, 64 * 1024))
                dos.writeBytes(BACKUP_MAGIC)
                dos.writeInt(BACKUP_VERSION)
                dos.writeInt(salt.size)
                dos.write(salt)

                val metaBytes = serializeIndex(index).toByteArray(Charsets.UTF_8)
                val encMeta = VaultCrypto.encryptBytes(metaBytes, backupKey)
                dos.writeInt(encMeta.size)
                dos.write(encMeta)

                dos.writeInt(index.entries.size)
                index.entries.forEachIndexed { idx, entry ->
                    coroutineContext.ensureActive()
                    if (cancelFlag.get()) throw CancellationException("Backup cancelled")
                    _progressFlow.value = VaultProgressState(
                        active = true,
                        label = "Exporting Encrypted Backup",
                        currentItem = idx + 1,
                        totalItems = index.entries.size,
                        fraction = idx.toFloat() / index.entries.size.coerceAtLeast(1).toFloat(),
                        detail = entry.displayName,
                    )
                    dos.writeUTF(entry.id)
                    val encFile = safeChildFile(vaultDir, entry.diskFileName)
                    if (encFile != null && encFile.exists()) {
                        // Pipe decrypted plaintext chunks directly into backupKey-encrypted stream (no temp file)
                        dos.writeBoolean(true)
                        val pipeOut = java.io.PipedOutputStream()
                        val pipeIn = java.io.PipedInputStream(pipeOut, 128 * 1024)
                        val writerError = arrayOfNulls<Throwable>(1)
                        val decryptThread = Thread {
                            try {
                                pipeOut.use { po ->
                                    FileInputStream(encFile).use { fis ->
                                        BufferedInputStream(fis, 64 * 1024).use { bin ->
                                            VaultCrypto.decryptStream(bin, po, shouldCancel = { cancelFlag.get() })
                                        }
                                    }
                                }
                            } catch (t: Throwable) {
                                writerError[0] = t
                                runCatching { pipeOut.close() }
                            }
                        }.apply { name = "VaultBackupDecrypt"; start() }

                        try {
                            VaultCrypto.encryptStream(
                                input = pipeIn,
                                output = dos,
                                expectedSize = entry.sizeBytes,
                                key = backupKey,
                                shouldCancel = { cancelFlag.get() },
                            )
                        } finally {
                            runCatching { pipeIn.close() }
                            decryptThread.join(10_000L)
                        }
                        writerError[0]?.let { throw it }
                    } else {
                        dos.writeBoolean(false)
                    }

                    val thumbBytes = readDecryptedThumbnail(entry)
                    if (thumbBytes != null && thumbBytes.isNotEmpty()) {
                        val encThumb = VaultCrypto.encryptBytes(thumbBytes, backupKey)
                        dos.writeInt(encThumb.size)
                        dos.write(encThumb)
                    } else {
                        dos.writeInt(0)
                    }
                }
                dos.flush()
            }
            VaultOperationResult.Success("Encrypted backup saved (${index.entries.size} item(s)).", index.entries.size)
        } catch (_: CancellationException) {
            VaultOperationResult.Failure("Backup cancelled.")
        } catch (t: Throwable) {
            Log.e(TAG, "exportEncryptedBackup failed", t)
            VaultOperationResult.Failure("Backup failed: ${t.localizedMessage ?: "Unknown error"}")
        } finally {
            _progressFlow.value = VaultProgressState(active = false)
        }
    }

    /**
     * Imports a PIN-protected `.vpvault` backup archive, re-encrypting every item under the
     * current device's Android Keystore master key and merging with existing Vault entries.
     */
    suspend fun importEncryptedBackup(
        sourceUri: Uri,
        backupPin: String,
    ): VaultOperationResult = withContext(Dispatchers.IO) {
        if (backupPin.length < 4) {
            return@withContext VaultOperationResult.Failure("Enter the PIN that was used to protect this backup.")
        }
        ensureLoaded()
        cancelFlag.set(false)
        try {
            val rawIn = context.contentResolver.openInputStream(sourceUri)
                ?: return@withContext VaultOperationResult.Failure("Cannot open selected backup file.")
            var importedCount = 0
            rawIn.use { is0 ->
                val dis = DataInputStream(BufferedInputStream(is0, 64 * 1024))
                val magicBytes = ByteArray(4)
                dis.readFully(magicBytes)
                if (String(magicBytes, Charsets.US_ASCII) != BACKUP_MAGIC) {
                    return@withContext VaultOperationResult.Failure("Not a valid VeloPlay Vault backup file.")
                }
                val version = dis.readInt()
                if (version != BACKUP_VERSION) {
                    return@withContext VaultOperationResult.Failure("Unsupported backup version: $version")
                }
                val saltLen = dis.readInt()
                require(saltLen in 8..64) { "Invalid backup salt length" }
                val salt = ByteArray(saltLen)
                dis.readFully(salt)
                val backupKey = VaultCrypto.deriveBackupKey(backupPin, salt)

                val encMetaLen = dis.readInt()
                require(encMetaLen in 16..(16 * 1024 * 1024)) { "Invalid backup metadata size" }
                val encMeta = ByteArray(encMetaLen)
                dis.readFully(encMeta)
                val metaPlain = try {
                    VaultCrypto.decryptBytes(encMeta, backupKey)
                } catch (_: Exception) {
                    return@withContext VaultOperationResult.Failure("Incorrect backup PIN or corrupted backup file.")
                }
                val backupIndex = parseIndex(String(metaPlain, Charsets.UTF_8))
                val entryMap = backupIndex.entries.associateBy { it.id }

                val totalEntries = dis.readInt().coerceAtLeast(0)
                val newEntries = mutableListOf<VaultEntry>()

                for (i in 0 until totalEntries) {
                    coroutineContext.ensureActive()
                    if (cancelFlag.get()) throw CancellationException("Backup import cancelled")
                    val origId = dis.readUTF()
                    val origEntry = entryMap[origId]
                    val hasBody = dis.readBoolean()

                    _progressFlow.value = VaultProgressState(
                        active = true,
                        label = "Restoring Encrypted Backup",
                        currentItem = i + 1,
                        totalItems = totalEntries.coerceAtLeast(1),
                        fraction = i.toFloat() / totalEntries.coerceAtLeast(1).toFloat(),
                        detail = origEntry?.displayName ?: "Item ${i + 1}",
                    )

                    val newDiskName = "${UUID.randomUUID()}.enc"
                    val destFile = safeChildFile(vaultDir, newDiskName) ?: continue
                    var restoredSize = origEntry?.sizeBytes ?: 0L
                    if (hasBody) {
                        val pipeOut = java.io.PipedOutputStream()
                        val pipeIn = java.io.PipedInputStream(pipeOut, 128 * 1024)
                        val readerError = arrayOfNulls<Throwable>(1)
                        val encThread = Thread {
                            try {
                                pipeIn.use { pi ->
                                    FileOutputStream(destFile).use { fos ->
                                        BufferedOutputStream(fos, 64 * 1024).use { bout ->
                                            restoredSize = VaultCrypto.encryptStream(
                                                input = pi,
                                                output = bout,
                                                expectedSize = origEntry?.sizeBytes ?: -1L,
                                                shouldCancel = { cancelFlag.get() },
                                            )
                                            if ((origEntry?.sizeBytes ?: -1L) < 0L) {
                                                VaultCrypto.patchPlaintextSize(destFile, restoredSize)
                                            }
                                        }
                                    }
                                }
                            } catch (t: Throwable) {
                                readerError[0] = t
                                runCatching { pipeIn.close() }
                            }
                        }.apply { name = "VaultBackupEncrypt"; start() }

                        try {
                            VaultCrypto.decryptStream(
                                input = dis,
                                output = pipeOut,
                                key = backupKey,
                                shouldCancel = { cancelFlag.get() },
                            )
                        } finally {
                            runCatching { pipeOut.close() }
                            encThread.join(10_000L)
                        }
                        readerError[0]?.let { throw it }
                    }

                    val encThumbLen = dis.readInt()
                    var newThumbName: String? = null
                    if (encThumbLen > 0) {
                        val encThumb = ByteArray(encThumbLen)
                        dis.readFully(encThumb)
                        runCatching {
                            val plainThumb = VaultCrypto.decryptBytes(encThumb, backupKey)
                            val tName = "${UUID.randomUUID()}.enc"
                            safeChildFile(thumbsDir, tName)?.writeBytes(VaultCrypto.encryptBytes(plainThumb))
                            newThumbName = tName
                        }
                    }

                    if (hasBody && origEntry != null) {
                        newEntries.add(
                            origEntry.copy(
                                id = UUID.randomUUID().toString(),
                                diskFileName = newDiskName,
                                thumbFileName = newThumbName,
                                sizeBytes = restoredSize,
                            ),
                        )
                        importedCount++
                    } else {
                        runCatching { destFile.delete() }
                    }
                }

                mutateIndex { cur ->
                    val mergedFolders = (cur.folders + backupIndex.folders).distinctBy { it.id }
                    cur.copy(folders = mergedFolders, entries = newEntries + cur.entries)
                }
            }
            VaultOperationResult.Success("Restored $importedCount item(s) from backup.", importedCount)
        } catch (_: CancellationException) {
            VaultOperationResult.Failure("Backup restore cancelled.")
        } catch (t: Throwable) {
            Log.e(TAG, "importEncryptedBackup failed", t)
            VaultOperationResult.Failure("Import failed: ${t.localizedMessage ?: "Invalid or corrupt backup"}")
        } finally {
            _progressFlow.value = VaultProgressState(active = false)
        }
    }

    private suspend fun mutateIndex(transform: (VaultIndex) -> VaultIndex) {
        indexMutex.withLock {
            val next = transform(_indexFlow.value)
            writeIndexInternal(next)
            _indexFlow.value = next
            loaded = true
        }
    }

    private fun readIndexInternal(): VaultIndex {
        if (!indexFile.exists()) return VaultIndex()
        return try {
            val plain = VaultCrypto.decryptBytes(indexFile.readBytes())
            parseIndex(String(plain, Charsets.UTF_8))
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to read encrypted vault index", t)
            com.example.VeloPlayApp.recordNonFatal(context, "VaultIndexRead", t)
            _lastError.value = "Could not decrypt Vault index: ${t.localizedMessage ?: "Keystore error"}"
            VaultIndex()
        }
    }

    private fun writeIndexInternal(index: VaultIndex) {
        vaultDir.mkdirs()
        val json = serializeIndex(index)
        val encrypted = VaultCrypto.encryptBytes(json.toByteArray(Charsets.UTF_8))
        val tmp = File(vaultDir, "index.enc.tmp")
        tmp.writeBytes(encrypted)
        if (!tmp.renameTo(indexFile)) {
            indexFile.writeBytes(encrypted)
            tmp.delete()
        }
    }

    private fun serializeIndex(index: VaultIndex): String {
        val root = JSONObject()
        root.put("version", index.version)
        val foldersArr = JSONArray()
        index.folders.forEach { f ->
            foldersArr.put(
                JSONObject()
                    .put("id", f.id)
                    .put("name", f.name)
                    .put("createdAtMs", f.createdAtMs),
            )
        }
        root.put("folders", foldersArr)
        val entriesArr = JSONArray()
        index.entries.forEach { e ->
            entriesArr.put(
                JSONObject()
                    .put("id", e.id)
                    .put("diskFileName", e.diskFileName)
                    .put("thumbFileName", e.thumbFileName ?: JSONObject.NULL)
                    .put("displayName", e.displayName)
                    .put("mimeType", e.mimeType)
                    .put("mediaType", e.mediaType.name)
                    .put("sizeBytes", e.sizeBytes)
                    .put("durationMs", e.durationMs)
                    .put("width", e.width)
                    .put("height", e.height)
                    .put("originalPath", e.originalPath)
                    .put("addedAtMs", e.addedAtMs)
                    .put("folderId", e.folderId ?: JSONObject.NULL),
            )
        }
        root.put("entries", entriesArr)
        return root.toString()
    }

    private fun parseIndex(jsonStr: String): VaultIndex {
        val root = JSONObject(jsonStr)
        val folders = mutableListOf<VaultFolder>()
        root.optJSONArray("folders")?.let { arr ->
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                folders.add(
                    VaultFolder(
                        id = obj.optString("id"),
                        name = obj.optString("name"),
                        createdAtMs = obj.optLong("createdAtMs"),
                    ),
                )
            }
        }
        val entries = mutableListOf<VaultEntry>()
        root.optJSONArray("entries")?.let { arr ->
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val mediaType = runCatching {
                    VaultMediaType.valueOf(obj.optString("mediaType", VaultMediaType.DOCUMENT.name))
                }.getOrDefault(VaultMediaType.DOCUMENT)
                entries.add(
                    VaultEntry(
                        id = obj.optString("id"),
                        diskFileName = obj.optString("diskFileName"),
                        thumbFileName = obj.optString("thumbFileName").takeIf { it.isNotBlank() && it != "null" },
                        displayName = obj.optString("displayName"),
                        mimeType = obj.optString("mimeType", "application/octet-stream"),
                        mediaType = mediaType,
                        sizeBytes = obj.optLong("sizeBytes", 0L),
                        durationMs = obj.optLong("durationMs", 0L),
                        width = obj.optInt("width", 0),
                        height = obj.optInt("height", 0),
                        originalPath = obj.optString("originalPath", ""),
                        addedAtMs = obj.optLong("addedAtMs", 0L),
                        folderId = obj.optString("folderId").takeIf { it.isNotBlank() && it != "null" },
                    ),
                )
            }
        }
        return VaultIndex(
            version = root.optInt("version", 1),
            folders = folders,
            entries = entries,
        )
    }

    private fun removeEntryFiles(entry: VaultEntry) {
        safeChildFile(vaultDir, entry.diskFileName)?.let { runCatching { it.delete() } }
        entry.thumbFileName?.let { tn ->
            safeChildFile(thumbsDir, tn)?.let { runCatching { it.delete() } }
        }
    }

    private fun safeChildFile(base: File, childName: String): File? {
        if (childName.isBlank() || childName.contains("..") || childName.contains("/") || childName.contains("\\")) {
            return null
        }
        return runCatching {
            val baseCanonical = base.canonicalFile
            val candidate = File(baseCanonical, childName).canonicalFile
            if (candidate.path.startsWith(baseCanonical.path + File.separator)) candidate else null
        }.getOrNull()
    }

    private fun createEncryptedThumbnail(uri: Uri, type: VaultMediaType): String? {
        if (type == VaultMediaType.DOCUMENT) return null
        val bmp: Bitmap = runCatching {
            when (type) {
                VaultMediaType.PHOTO -> decodeSampledBitmap(uri, 320)
                VaultMediaType.VIDEO -> {
                    val mmr = MediaMetadataRetriever()
                    try {
                        mmr.setDataSource(context, uri)
                        val frame = mmr.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                            ?: mmr.getFrameAtTime(0L)
                        frame?.let { scaleDown(it, 320) }
                    } finally {
                        runCatching { mmr.release() }
                    }
                }
                VaultMediaType.AUDIO -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        runCatching { context.contentResolver.loadThumbnail(uri, android.util.Size(256, 256), null) }.getOrNull()
                    } else null
                }
                VaultMediaType.DOCUMENT -> null
            }
        }.getOrNull() ?: return null

        return runCatching {
            val bos = ByteArrayOutputStream()
            bmp.compress(Bitmap.CompressFormat.JPEG, 78, bos)
            if (!bmp.isRecycled) bmp.recycle()
            val tName = "${UUID.randomUUID()}.enc"
            val target = safeChildFile(thumbsDir, tName) ?: return null
            thumbsDir.mkdirs()
            target.writeBytes(VaultCrypto.encryptBytes(bos.toByteArray()))
            tName
        }.getOrNull()
    }

    private fun decodeSampledBitmap(uri: Uri, maxDim: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        val w = bounds.outWidth
        val h = bounds.outHeight
        if (w <= 0 || h <= 0) return null
        var sample = 1
        while (w / sample > maxDim * 2 || h / sample > maxDim * 2) sample *= 2
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        val raw = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) } ?: return null
        return scaleDown(raw, maxDim)
    }

    private fun scaleDown(src: Bitmap, maxDim: Int): Bitmap {
        val maxSide = maxOf(src.width, src.height)
        if (maxSide <= maxDim || maxSide <= 0) return src
        val ratio = maxDim.toFloat() / maxSide.toFloat()
        val targetW = (src.width * ratio).toInt().coerceAtLeast(1)
        val targetH = (src.height * ratio).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(src, targetW, targetH, true)
        if (scaled !== src && !src.isRecycled) src.recycle()
        return scaled
    }

    private data class UriMeta(val displayName: String, val mimeType: String, val sizeBytes: Long)
    private data class MediaProbe(val durationMs: Long = 0L, val width: Int = 0, val height: Int = 0)

    private fun queryUriMeta(uri: Uri): UriMeta {
        var name = uri.lastPathSegment?.substringAfterLast('/') ?: "vault_item"
        var size = -1L
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val nameIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = c.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) c.getString(nameIdx)?.takeIf { it.isNotBlank() }?.let { name = it }
                    if (sizeIdx >= 0 && !c.isNull(sizeIdx)) size = c.getLong(sizeIdx)
                }
            }
        }
        val mime = runCatching { context.contentResolver.getType(uri) }.getOrNull().orEmpty()
        return UriMeta(name, mime, size)
    }

    private fun extractQuickMediaProbe(uri: Uri, type: VaultMediaType): MediaProbe {
        if (type != VaultMediaType.VIDEO && type != VaultMediaType.AUDIO) return MediaProbe()
        return runCatching {
            val mmr = MediaMetadataRetriever()
            try {
                mmr.setDataSource(context, uri)
                val dur = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                val w = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
                val h = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
                MediaProbe(dur, w, h)
            } finally {
                runCatching { mmr.release() }
            }
        }.getOrDefault(MediaProbe())
    }

    private fun insertIntoPublicMediaStore(entry: VaultEntry): Uri? {
        val (collection, relPath) = when (entry.mediaType) {
            VaultMediaType.PHOTO -> MediaStore.Images.Media.EXTERNAL_CONTENT_URI to "${Environment.DIRECTORY_PICTURES}/VeloPlay Restored"
            VaultMediaType.VIDEO -> MediaStore.Video.Media.EXTERNAL_CONTENT_URI to "${Environment.DIRECTORY_MOVIES}/VeloPlay Restored"
            VaultMediaType.AUDIO -> MediaStore.Audio.Media.EXTERNAL_CONTENT_URI to "${Environment.DIRECTORY_MUSIC}/VeloPlay Restored"
            VaultMediaType.DOCUMENT -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    MediaStore.Downloads.EXTERNAL_CONTENT_URI to "${Environment.DIRECTORY_DOWNLOADS}/VeloPlay Restored"
                } else {
                    MediaStore.Files.getContentUri("external") to Environment.DIRECTORY_DOCUMENTS
                }
            }
        }
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, entry.displayName)
            put(MediaStore.MediaColumns.MIME_TYPE, entry.mimeType.ifBlank { "application/octet-stream" })
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.MediaColumns.RELATIVE_PATH, relPath)
            }
        }
        return runCatching { context.contentResolver.insert(collection, values) }.getOrNull()
    }

    private fun createSafDocument(treeUri: Uri, mimeType: String, displayName: String): Uri? {
        return runCatching {
            val docId = DocumentsContract.getTreeDocumentId(treeUri)
            val parent = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
            DocumentsContract.createDocument(
                context.contentResolver,
                parent,
                mimeType.ifBlank { "application/octet-stream" },
                displayName,
            )
        }.getOrNull()
    }

    private fun availableBytes(dir: File): Long {
        return runCatching {
            dir.mkdirs()
            StatFs(dir.path).availableBytes
        }.getOrDefault(-1L)
    }

    companion object {
        private const val TAG = "VaultStorageManager"
        private const val BACKUP_MAGIC = "VPVB"
        private const val BACKUP_VERSION = 1

        fun classifyMediaType(mimeType: String, fileName: String): VaultMediaType {
            val m = mimeType.lowercase()
            return when {
                m.startsWith("image/") -> VaultMediaType.PHOTO
                m.startsWith("video/") -> VaultMediaType.VIDEO
                m.startsWith("audio/") -> VaultMediaType.AUDIO
                else -> {
                    val ext = fileName.substringAfterLast('.', "").lowercase()
                    when (ext) {
                        "jpg", "jpeg", "png", "webp", "gif", "heic", "bmp" -> VaultMediaType.PHOTO
                        "mp4", "mkv", "webm", "avi", "mov", "m4v", "3gp", "ts" -> VaultMediaType.VIDEO
                        "mp3", "m4a", "flac", "wav", "ogg", "aac", "opus" -> VaultMediaType.AUDIO
                        else -> VaultMediaType.DOCUMENT
                    }
                }
            }
        }

        fun guessMimeFromName(fileName: String): String {
            val ext = fileName.substringAfterLast('.', "").lowercase()
            if (ext.isBlank()) return "application/octet-stream"
            return MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "application/octet-stream"
        }

        fun sanitizeDisplayName(raw: String): String {
            return raw.replace(Regex("[/\\\\:*?\"<>|]"), "_").trim().take(120).ifBlank { "vault_item" }
        }
    }
}
