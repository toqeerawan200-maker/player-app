package com.example.editor

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.MediaStore
import java.io.File
import java.io.FileInputStream

/**
 * Shared MediaStore publishing, storage-space checks, and temp-file cleanup helper.
 * Always writes NEW files to Movies/VeloPlay, Music/VeloPlay, Pictures/VeloPlay,
 * or Ringtones/VeloPlay — never overwrites the user's original file.
 */
object MediaOutputStore {

    private const val MIN_FREE_BYTES = 32L * 1024L * 1024L // 32 MB safety cushion

    fun ensureEnoughSpace(context: Context, requiredBytes: Long = MIN_FREE_BYTES) {
        val stat = runCatching { StatFs(context.cacheDir.absolutePath) }.getOrNull() ?: return
        val free = stat.availableBytes
        val needed = requiredBytes.coerceAtLeast(MIN_FREE_BYTES)
        if (free < needed) {
            val freeMb = free / (1024L * 1024L)
            val needMb = needed / (1024L * 1024L)
            error("Low storage: ${freeMb} MB free (need at least ${needMb} MB).")
        }
    }

    fun sanitizeName(raw: String, fallback: String = "VeloEdit"): String {
        return raw
            .replace(Regex("[^a-zA-Z0-9_\\- ]"), "")
            .trim()
            .replace(Regex("\\s+"), "_")
            .take(38)
            .ifBlank { fallback }
    }

    fun uniqueDisplayName(base: String, suffix: String, extension: String): String {
        val stamp = (System.currentTimeMillis() % 1_000_000L).toString().padStart(6, '0')
        return "${sanitizeName(base)}_${suffix}_$stamp.$extension"
    }

    fun newTempFile(context: Context, prefix: String, extension: String): File {
        val dir = File(context.cacheDir, "velo_editor_tmp").apply { mkdirs() }
        return File(dir, "${prefix}_${System.nanoTime()}.$extension")
    }

    fun cleanupTempFiles(context: Context) {
        runCatching {
            val dir = File(context.cacheDir, "velo_editor_tmp")
            if (dir.exists()) {
                dir.listFiles()?.forEach { runCatching { it.delete() } }
            }
        }
    }

    fun publishVideoToMediaStore(
        context: Context,
        sourceTempFile: File,
        displayName: String,
        mimeType: String = "video/mp4",
        durationMs: Long = 0L,
    ): ExportOutput {
        val relativeFolder = "${Environment.DIRECTORY_MOVIES}/VeloPlay"
        val sizeBytes = sourceTempFile.length()
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Video.Media.TITLE, displayName.substringBeforeLast('.'))
            put(MediaStore.Video.Media.MIME_TYPE, mimeType)
            if (durationMs > 0L) put(MediaStore.Video.Media.DURATION, durationMs)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Video.Media.RELATIVE_PATH, relativeFolder)
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
        }
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        }
        val uri = insertAndCopy(context, collection, values, sourceTempFile, isPendingSupported = true)
        return ExportOutput(uri.toString(), displayName, mimeType, relativeFolder, sizeBytes, durationMs)
    }

    fun publishImageToMediaStore(
        context: Context,
        sourceTempFile: File,
        displayName: String,
        mimeType: String,
    ): ExportOutput {
        val relativeFolder = "${Environment.DIRECTORY_PICTURES}/VeloPlay"
        val sizeBytes = sourceTempFile.length()
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Images.Media.TITLE, displayName.substringBeforeLast('.'))
            put(MediaStore.Images.Media.MIME_TYPE, mimeType)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, relativeFolder)
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else {
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }
        val uri = insertAndCopy(context, collection, values, sourceTempFile, isPendingSupported = true)
        return ExportOutput(uri.toString(), displayName, mimeType, relativeFolder, sizeBytes, 0L)
    }

    fun publishAudioToMediaStore(
        context: Context,
        sourceTempFile: File,
        displayName: String,
        mimeType: String,
        title: String,
        durationMs: Long = 0L,
        ringtoneTarget: RingtoneTarget? = null,
    ): ExportOutput {
        val baseDir = when (ringtoneTarget) {
            RingtoneTarget.RINGTONE -> Environment.DIRECTORY_RINGTONES
            RingtoneTarget.NOTIFICATION -> Environment.DIRECTORY_NOTIFICATIONS
            RingtoneTarget.ALARM -> Environment.DIRECTORY_ALARMS
            null -> Environment.DIRECTORY_MUSIC
        }
        val relativeFolder = "$baseDir/VeloPlay"
        val sizeBytes = sourceTempFile.length()
        val values = ContentValues().apply {
            put(MediaStore.Audio.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Audio.Media.TITLE, title.ifBlank { displayName.substringBeforeLast('.') })
            put(MediaStore.Audio.Media.MIME_TYPE, mimeType)
            put(MediaStore.Audio.Media.IS_MUSIC, if (ringtoneTarget == null) 1 else 0)
            if (ringtoneTarget == RingtoneTarget.RINGTONE) put(MediaStore.Audio.Media.IS_RINGTONE, 1)
            if (ringtoneTarget == RingtoneTarget.NOTIFICATION) put(MediaStore.Audio.Media.IS_NOTIFICATION, 1)
            if (ringtoneTarget == RingtoneTarget.ALARM) put(MediaStore.Audio.Media.IS_ALARM, 1)
            if (durationMs > 0L) put(MediaStore.Audio.Media.DURATION, durationMs)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Audio.Media.RELATIVE_PATH, relativeFolder)
                put(MediaStore.Audio.Media.IS_PENDING, 1)
            }
        }
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }
        val uri = insertAndCopy(context, collection, values, sourceTempFile, isPendingSupported = true)
        return ExportOutput(uri.toString(), displayName, mimeType, relativeFolder, sizeBytes, durationMs)
    }

    private fun insertAndCopy(
        context: Context,
        collection: Uri,
        values: ContentValues,
        sourceTempFile: File,
        isPendingSupported: Boolean,
    ): Uri {
        val resolver = context.contentResolver
        val destUri = resolver.insert(collection, values)
            ?: error("Could not create destination file in MediaStore.")
        try {
            resolver.openOutputStream(destUri)?.use { out ->
                FileInputStream(sourceTempFile).use { input ->
                    input.copyTo(out)
                }
            } ?: error("Could not open output stream for destination file.")
            if (isPendingSupported && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val done = ContentValues().apply {
                    put(MediaStore.MediaColumns.IS_PENDING, 0)
                }
                resolver.update(destUri, done, null, null)
            }
            return destUri
        } catch (t: Throwable) {
            runCatching { resolver.delete(destUri, null, null) }
            throw t
        }
    }
}
