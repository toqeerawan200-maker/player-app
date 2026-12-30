package com.example.player

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.media.MediaScannerConnection
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.Settings
import com.example.data.model.MediaItemData
import com.example.data.model.MediaKind
import com.example.editor.RingtoneTarget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

/**
 * Helper for Share, Delete, Rename, Copy, Move (MediaStore & SAF), and Ringtone actions
 * respecting Android Scoped Storage (API 30+ IntentSender requests) with progress & errors.
 */
object MediaFileOperations {

    fun shareMedia(context: Context, item: MediaItemData): Boolean {
        return shareMultipleMedia(context, listOf(item))
    }

    fun shareMultipleMedia(context: Context, items: List<MediaItemData>): Boolean {
        if (items.isEmpty()) return false
        return runCatching {
            if (items.size == 1) {
                val item = items.first()
                val uri = Uri.parse(item.uri)
                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                    type = item.mimeType.ifBlank {
                        if (item.kind == MediaKind.VIDEO) "video/*" else "audio/*"
                    }
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_SUBJECT, item.title)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                val chooser = Intent.createChooser(sendIntent, "Share ${item.title}")
                chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(chooser)
            } else {
                val uris = ArrayList<Uri>(items.size)
                items.forEach { runCatching { uris.add(Uri.parse(it.uri)) } }
                if (uris.isEmpty()) return false
                val allVideo = items.all { it.kind == MediaKind.VIDEO }
                val allAudio = items.all { it.kind == MediaKind.AUDIO }
                val sendIntent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                    type = when {
                        allVideo -> "video/*"
                        allAudio -> "audio/*"
                        else -> "*/*"
                    }
                    putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                val chooser = Intent.createChooser(sendIntent, "Share ${items.size} items")
                chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(chooser)
            }
            true
        }.getOrDefault(false)
    }

    fun deleteMedia(context: Context, item: MediaItemData): DeleteOutcome {
        return deleteMultipleMedia(context, listOf(item))
    }

    fun deleteMultipleMedia(context: Context, items: List<MediaItemData>): DeleteOutcome {
        if (items.isEmpty()) return DeleteOutcome.Failed("No items selected")
        val contentUris = mutableListOf<Uri>()
        var fileDeletedAny = false
        var lastError: String? = null

        for (item in items) {
            val uri = runCatching { Uri.parse(item.uri) }.getOrNull() ?: continue
            if (uri.scheme.equals("file", ignoreCase = true)) {
                val path = uri.path ?: item.filePath
                if (!path.isNullOrBlank()) {
                    val ok = runCatching { File(path).delete() }.getOrDefault(false)
                    if (ok) fileDeletedAny = true else lastError = "Could not delete ${item.title}"
                }
            } else if (uri.authority == MediaStore.AUTHORITY) {
                contentUris.add(uri)
            } else {
                val ok = runCatching {
                    DocumentsContract.deleteDocument(context.contentResolver, uri)
                }.getOrDefault(false)
                if (ok) fileDeletedAny = true else lastError = "Could not delete ${item.title}"
            }
        }

        if (contentUris.isNotEmpty()) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                return runCatching {
                    val pi = MediaStore.createDeleteRequest(context.contentResolver, contentUris)
                    DeleteOutcome.NeedsUserConfirmation(pi.intentSender)
                }.getOrElse { err ->
                    DeleteOutcome.Failed(err.localizedMessage ?: "Delete request failed")
                }
            }
            var deletedCount = 0
            for (u in contentUris) {
                runCatching {
                    deletedCount += context.contentResolver.delete(u, null, null)
                }.onFailure { lastError = it.localizedMessage }
            }
            if (deletedCount > 0 || fileDeletedAny) return DeleteOutcome.Deleted
            return DeleteOutcome.Failed(lastError ?: "Permission required to delete")
        }

        return if (fileDeletedAny) DeleteOutcome.Deleted
        else DeleteOutcome.Failed(lastError ?: "Could not delete file")
    }

    fun renameMedia(
        context: Context,
        item: MediaItemData,
        newBaseName: String,
    ): RenameOutcome {
        val clean = newBaseName.trim().replace(Regex("[\\\\/:*?\"<>|]"), "")
        if (clean.isBlank()) return RenameOutcome.Failed("Enter a valid name")
        val uri = runCatching { Uri.parse(item.uri) }.getOrNull() ?: return RenameOutcome.Failed("Invalid URI")

        if (uri.scheme.equals("file", ignoreCase = true)) {
            val file = uri.path?.let { File(it) } ?: return RenameOutcome.Failed("Missing file")
            val ext = file.extension
            val targetName = if (ext.isNotBlank()) "$clean.$ext" else clean
            val target = File(file.parentFile ?: return RenameOutcome.Failed("Invalid folder"), targetName)
            val ok = runCatching { file.renameTo(target) }.getOrDefault(false)
            if (ok) {
                MediaScannerConnection.scanFile(context, arrayOf(target.absolutePath), null, null)
            }
            return if (ok) RenameOutcome.Renamed(clean) else RenameOutcome.Failed("Rename failed")
        }

        val ext = item.extensionLabel.lowercase().takeIf { it.length in 2..5 && it != "video" && it != "audio" }
        val displayName = if (ext != null) "$clean.$ext" else clean
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
        }
        return try {
            val updated = context.contentResolver.update(uri, values, null, null)
            if (updated > 0) RenameOutcome.Renamed(clean)
            else RenameOutcome.Failed("Could not rename item")
        } catch (sec: SecurityException) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && uri.authority == MediaStore.AUTHORITY) {
                runCatching {
                    val pi = MediaStore.createWriteRequest(context.contentResolver, listOf(uri))
                    RenameOutcome.NeedsUserConfirmation(pi.intentSender, displayName)
                }.getOrElse { RenameOutcome.Failed(sec.localizedMessage ?: "Permission denied") }
            } else {
                RenameOutcome.Failed("Permission denied to rename this file")
            }
        } catch (t: Throwable) {
            RenameOutcome.Failed(t.localizedMessage ?: "Rename failed")
        }
    }

    fun applyConfirmedRename(context: Context, uri: Uri, displayName: String): Boolean {
        return runCatching {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
            }
            context.contentResolver.update(uri, values, null, null) > 0
        }.getOrDefault(false)
    }

    /**
     * Suggested MediaStore destinations for Move / Copy actions.
     */
    fun suggestedFolders(kind: MediaKind): List<String> {
        return if (kind == MediaKind.VIDEO) {
            listOf(
                "${Environment.DIRECTORY_MOVIES}/VeloPlay",
                "${Environment.DIRECTORY_MOVIES}/Favorites",
                "${Environment.DIRECTORY_MOVIES}/Clips",
                "${Environment.DIRECTORY_DOWNLOADS}/VeloPlay",
            )
        } else {
            listOf(
                "${Environment.DIRECTORY_MUSIC}/VeloPlay",
                "${Environment.DIRECTORY_MUSIC}/Favorites",
                "${Environment.DIRECTORY_DOWNLOADS}/VeloPlay",
                "${Environment.DIRECTORY_RINGTONES}/VeloPlay",
            )
        }
    }

    /**
     * Copies one or more media files into a MediaStore relative path (never overwrites existing files).
     * When [deleteSourceAfterCopy] is true (Move), attempts to delete originals or returns an
     * IntentSender on API 30+ so Android prompts the user for permission on other apps' files.
     */
    suspend fun transferMediaToFolder(
        context: Context,
        items: List<MediaItemData>,
        targetRelativeFolder: String,
        deleteSourceAfterCopy: Boolean,
        onProgress: (Float) -> Unit = {},
    ): TransferOutcome = withContext(Dispatchers.IO) {
        if (items.isEmpty()) return@withContext TransferOutcome.Failed("No items selected")
        val normalizedFolder = targetRelativeFolder.trim('/').ifBlank {
            if (items.first().kind == MediaKind.VIDEO) "${Environment.DIRECTORY_MOVIES}/VeloPlay"
            else "${Environment.DIRECTORY_MUSIC}/VeloPlay"
        }
        val resolver = context.contentResolver
        val copiedCount = mutableListOf<Uri>()
        val sourceUrisToDelete = mutableListOf<Uri>()

        try {
            items.forEachIndexed { idx, item ->
                val srcUri = runCatching { Uri.parse(item.uri) }.getOrNull()
                    ?: return@forEachIndexed
                val mime = item.mimeType.ifBlank {
                    if (item.kind == MediaKind.VIDEO) "video/mp4" else "audio/mp4"
                }
                val ext = resolveExtension(item, mime)
                val baseName = item.title
                    .substringBeforeLast('.')
                    .replace(Regex("[\\\\/:*?\"<>|]"), "_")
                    .trim()
                    .ifBlank { if (item.kind == MediaKind.VIDEO) "video" else "audio" }
                val uniqueName = "${baseName}_${System.currentTimeMillis() % 10_000}.$ext"

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val collection = when {
                        normalizedFolder.startsWith(Environment.DIRECTORY_DOWNLOADS) ->
                            MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                        item.kind == MediaKind.VIDEO ->
                            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                        else ->
                            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                    }
                    val values = ContentValues().apply {
                        put(MediaStore.MediaColumns.DISPLAY_NAME, uniqueName)
                        put(MediaStore.MediaColumns.MIME_TYPE, mime)
                        put(MediaStore.MediaColumns.RELATIVE_PATH, normalizedFolder)
                        put(MediaStore.MediaColumns.IS_PENDING, 1)
                        if (item.kind == MediaKind.AUDIO && !normalizedFolder.startsWith(Environment.DIRECTORY_DOWNLOADS)) {
                            put(
                                MediaStore.Audio.Media.IS_RINGTONE,
                                if (normalizedFolder.startsWith(Environment.DIRECTORY_RINGTONES)) 1 else 0,
                            )
                            put(
                                MediaStore.Audio.Media.IS_MUSIC,
                                if (normalizedFolder.startsWith(Environment.DIRECTORY_MUSIC)) 1 else 0,
                            )
                        }
                    }
                    val destUri = resolver.insert(collection, values)
                        ?: return@withContext TransferOutcome.Failed("Could not create file in $normalizedFolder")
                    try {
                        resolver.openInputStream(srcUri)?.use { input ->
                            resolver.openOutputStream(destUri)?.use { output ->
                                input.copyTo(output, 64 * 1024)
                            } ?: error("Cannot write destination file")
                        } ?: error("Cannot read source file ${item.title}")
                        resolver.update(destUri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
                        copiedCount.add(destUri)
                        if (deleteSourceAfterCopy) sourceUrisToDelete.add(srcUri)
                    } catch (t: Throwable) {
                        runCatching { resolver.delete(destUri, null, null) }
                        return@withContext TransferOutcome.Failed(t.localizedMessage ?: "Transfer failed")
                    }
                } else {
                    val rootDir = File(Environment.getExternalStorageDirectory(), normalizedFolder)
                    rootDir.mkdirs()
                    val destFile = File(rootDir, uniqueName)
                    resolver.openInputStream(srcUri)?.use { input ->
                        FileOutputStream(destFile).use { output ->
                            input.copyTo(output, 64 * 1024)
                        }
                    } ?: return@withContext TransferOutcome.Failed("Cannot read ${item.title}")
                    MediaScannerConnection.scanFile(context, arrayOf(destFile.absolutePath), arrayOf(mime), null)
                    copiedCount.add(Uri.fromFile(destFile))
                    if (deleteSourceAfterCopy) sourceUrisToDelete.add(srcUri)
                }
                onProgress(((idx + 1).toFloat() / items.size.toFloat()).coerceIn(0f, 1f))
            }

            if (copiedCount.isEmpty()) {
                return@withContext TransferOutcome.Failed("No files could be transferred")
            }

            if (deleteSourceAfterCopy && sourceUrisToDelete.isNotEmpty()) {
                val msUris = sourceUrisToDelete.filter { it.authority == MediaStore.AUTHORITY }
                val fileUris = sourceUrisToDelete.filter { it.scheme.equals("file", ignoreCase = true) }
                fileUris.forEach { u -> u.path?.let { runCatching { File(it).delete() } } }
                if (msUris.isNotEmpty()) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        val pi = MediaStore.createDeleteRequest(resolver, msUris)
                        return@withContext TransferOutcome.NeedsSourceDeleteConfirmation(
                            intentSender = pi.intentSender,
                            copiedCount = copiedCount.size,
                            targetFolder = normalizedFolder,
                        )
                    } else {
                        msUris.forEach { u -> runCatching { resolver.delete(u, null, null) } }
                    }
                }
            }
            TransferOutcome.Completed(copiedCount.size, normalizedFolder, moved = deleteSourceAfterCopy)
        } catch (t: Throwable) {
            TransferOutcome.Failed(t.localizedMessage ?: "Transfer failed")
        }
    }

    /**
     * Copies or moves media items into a user-selected SAF folder tree URI.
     */
    suspend fun transferMediaToSafTree(
        context: Context,
        items: List<MediaItemData>,
        treeUri: Uri,
        deleteSourceAfterCopy: Boolean,
        onProgress: (Float) -> Unit = {},
    ): TransferOutcome = withContext(Dispatchers.IO) {
        if (items.isEmpty()) return@withContext TransferOutcome.Failed("No items selected")
        val resolver = context.contentResolver
        val treeDocId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
            ?: return@withContext TransferOutcome.Failed("Invalid destination folder")
        val parentDocUri = runCatching {
            DocumentsContract.buildDocumentUriUsingTree(treeUri, treeDocId)
        }.getOrNull() ?: return@withContext TransferOutcome.Failed("Invalid destination folder")
        val folderLabel = runCatching {
            resolver.query(
                parentDocUri,
                arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: "Selected folder"
        var copiedCount = 0
        val sourceUrisToDelete = mutableListOf<Uri>()

        try {
            items.forEachIndexed { idx, item ->
                val srcUri = runCatching { Uri.parse(item.uri) }.getOrNull() ?: return@forEachIndexed
                val mime = item.mimeType.ifBlank {
                    if (item.kind == MediaKind.VIDEO) "video/mp4" else "audio/mp4"
                }
                val ext = resolveExtension(item, mime)
                val baseName = item.title
                    .substringBeforeLast('.')
                    .replace(Regex("[\\\\/:*?\"<>|]"), "_")
                    .trim()
                    .ifBlank { "media" }
                val targetName = "${baseName}_${System.currentTimeMillis() % 10_000}.$ext"
                val destDocUri = runCatching {
                    DocumentsContract.createDocument(resolver, parentDocUri, mime, targetName)
                }.getOrNull() ?: return@withContext TransferOutcome.Failed("Cannot create file in $folderLabel")
                try {
                    resolver.openInputStream(srcUri)?.use { input ->
                        resolver.openOutputStream(destDocUri)?.use { output ->
                            input.copyTo(output, 64 * 1024)
                        } ?: error("Cannot open SAF output stream")
                    } ?: error("Cannot read ${item.title}")
                    copiedCount++
                    if (deleteSourceAfterCopy) sourceUrisToDelete.add(srcUri)
                } catch (t: Throwable) {
                    runCatching { DocumentsContract.deleteDocument(resolver, destDocUri) }
                    return@withContext TransferOutcome.Failed(t.localizedMessage ?: "SAF copy failed")
                }
                onProgress(((idx + 1).toFloat() / items.size.toFloat()).coerceIn(0f, 1f))
            }

            if (copiedCount == 0) {
                return@withContext TransferOutcome.Failed("No files were copied")
            }

            if (deleteSourceAfterCopy && sourceUrisToDelete.isNotEmpty()) {
                val msUris = sourceUrisToDelete.filter { it.authority == MediaStore.AUTHORITY }
                val fileUris = sourceUrisToDelete.filter { it.scheme.equals("file", ignoreCase = true) }
                fileUris.forEach { u -> u.path?.let { runCatching { File(it).delete() } } }
                if (msUris.isNotEmpty() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    val pi = MediaStore.createDeleteRequest(resolver, msUris)
                    return@withContext TransferOutcome.NeedsSourceDeleteConfirmation(
                        intentSender = pi.intentSender,
                        copiedCount = copiedCount,
                        targetFolder = folderLabel,
                    )
                } else {
                    msUris.forEach { u -> runCatching { resolver.delete(u, null, null) } }
                }
            }
            TransferOutcome.Completed(copiedCount, folderLabel, moved = deleteSourceAfterCopy)
        } catch (t: Throwable) {
            TransferOutcome.Failed(t.localizedMessage ?: "Folder transfer failed")
        }
    }

    /**
     * Assigns an audio track as the system Ringtone, Notification, or Alarm sound.
     * Returns [RingtoneOutcome.NeedsWriteSettings] if user must grant "Modify system settings".
     */
    fun setAsRingtone(
        context: Context,
        item: MediaItemData,
        target: RingtoneTarget,
    ): RingtoneOutcome {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.System.canWrite(context)) {
            val intent = Intent(
                Settings.ACTION_MANAGE_WRITE_SETTINGS,
                Uri.parse("package:${context.packageName}"),
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            return RingtoneOutcome.NeedsWriteSettings(intent)
        }
        return runCatching {
            val uri = Uri.parse(item.uri)
            val type = when (target) {
                RingtoneTarget.RINGTONE -> RingtoneManager.TYPE_RINGTONE
                RingtoneTarget.NOTIFICATION -> RingtoneManager.TYPE_NOTIFICATION
                RingtoneTarget.ALARM -> RingtoneManager.TYPE_ALARM
            }
            RingtoneManager.setActualDefaultRingtoneUri(context, type, uri)
            RingtoneOutcome.Applied(target)
        }.getOrElse { err ->
            RingtoneOutcome.Failed(err.localizedMessage ?: "Could not set ${target.label.lowercase()}")
        }
    }

    fun copyFileToStream(source: File, dest: File): Boolean = runCatching {
        FileInputStream(source).use { input ->
            FileOutputStream(dest).use { output ->
                input.copyTo(output, 64 * 1024)
            }
        }
        true
    }.getOrDefault(false)

    private fun resolveExtension(item: MediaItemData, mime: String): String {
        val fromLabel = item.extensionLabel.lowercase()
            .takeIf { it.length in 2..5 && it != "video" && it != "audio" }
        if (fromLabel != null) return fromLabel
        return when {
            mime.contains("mp4") && item.kind == MediaKind.VIDEO -> "mp4"
            mime.contains("mkv") -> "mkv"
            mime.contains("webm") -> "webm"
            mime.contains("mpeg") -> "mp3"
            mime.contains("mp4") || mime.contains("m4a") -> "m4a"
            mime.contains("wav") -> "wav"
            mime.contains("ogg") -> "ogg"
            mime.contains("flac") -> "flac"
            else -> if (item.kind == MediaKind.VIDEO) "mp4" else "m4a"
        }
    }

    sealed interface DeleteOutcome {
        data object Deleted : DeleteOutcome
        data class NeedsUserConfirmation(val intentSender: IntentSender) : DeleteOutcome
        data class Failed(val reason: String) : DeleteOutcome
    }

    sealed interface RenameOutcome {
        data class Renamed(val newTitle: String) : RenameOutcome
        data class NeedsUserConfirmation(val intentSender: IntentSender, val pendingDisplayName: String) : RenameOutcome
        data class Failed(val reason: String) : RenameOutcome
    }

    sealed interface TransferOutcome {
        data class Completed(val count: Int, val targetFolder: String, val moved: Boolean) : TransferOutcome
        data class NeedsSourceDeleteConfirmation(
            val intentSender: IntentSender,
            val copiedCount: Int,
            val targetFolder: String,
        ) : TransferOutcome
        data class Failed(val reason: String) : TransferOutcome
    }

    sealed interface RingtoneOutcome {
        data class Applied(val target: RingtoneTarget) : RingtoneOutcome
        data class NeedsWriteSettings(val permissionIntent: Intent) : RingtoneOutcome
        data class Failed(val reason: String) : RingtoneOutcome
    }
}
