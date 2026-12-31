package com.example.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.LruCache
import android.util.Size
import coil.ImageLoader
import coil.decode.DataSource
import coil.decode.ImageSource
import coil.fetch.DrawableResult
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.fetch.SourceResult
import coil.request.Options
import okio.Buffer
import okio.buffer
import okio.source

/**
 * Immutable Coil request key identifying an audio track's artwork across multiple sources.
 * Guarantees embedded ID3/MP4/FLAC cover art stays reliably visible on Android 7–16+.
 */
data class AudioArtworkRequest(
    val audioUri: String,
    val albumArtUri: String?,
)

class AudioArtworkFetcher(
    private val context: Context,
    private val data: AudioArtworkRequest,
    private val options: Options,
) : Fetcher {

    override suspend fun fetch(): FetchResult? {
        val cacheKey = "${data.audioUri}|${data.albumArtUri.orEmpty()}"
        if (missingArtworkCache.get(cacheKey) == true) {
            return null
        }

        val audioUri = runCatching { Uri.parse(data.audioUri) }.getOrNull()
        val isLocalUri = audioUri != null && (
            audioUri.scheme.equals("content", ignoreCase = true) ||
                audioUri.scheme.equals("file", ignoreCase = true)
            )
        val isMediaStoreUri = audioUri != null &&
            audioUri.scheme.equals("content", ignoreCase = true) &&
            audioUri.authority.equals(MediaStore.AUTHORITY, ignoreCase = true)

        // 1. Prefer Android 10+ OS-cached embedded thumbnail (fast & avoids direct JNI errors)
        if (audioUri != null && isLocalUri && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val bmp: Bitmap? = runCatching {
                context.contentResolver.loadThumbnail(audioUri, Size(320, 320), null)
            }.getOrNull()
            if (bmp != null && !bmp.isRecycled) {
                return DrawableResult(
                    drawable = BitmapDrawable(context.resources, bmp),
                    isSampled = true,
                    dataSource = DataSource.DISK,
                )
            }
        }

        // 2. Check legacy MediaStore albumart URI next (cheap stream open; no MediaMetadataRetrieverJNI error logs)
        val albumUriStr = data.albumArtUri
        if (!albumUriStr.isNullOrBlank()) {
            val albumUri = runCatching { Uri.parse(albumUriStr) }.getOrNull()
            if (albumUri != null) {
                val stream = runCatching { context.contentResolver.openInputStream(albumUri) }.getOrNull()
                if (stream != null) {
                    return SourceResult(
                        source = ImageSource(source = stream.source().buffer(), context = context),
                        mimeType = null,
                        dataSource = DataSource.DISK,
                    )
                }
            }
        }

        // 3. Fallback: extract embedded art via MediaMetadataRetriever only when MediaStore loadThumbnail
        // couldn't have handled it (API < 29 or non-MediaStore file/SAF URIs).
        // Calling getEmbeddedPicture() on artless MediaStore tracks on API 29+ triggers repeated
        // E/MediaMetadataRetrieverJNI: getEmbeddedPicture failed logs.
        val shouldTryMmr = audioUri != null && isLocalUri &&
            (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || !isMediaStoreUri)
        if (shouldTryMmr && audioUri != null) {
            val embeddedBytes: ByteArray? = runCatching {
                val mmr = MediaMetadataRetriever()
                try {
                    mmr.setDataSource(context, audioUri)
                    val hasAudioOrMime = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE)
                    if (hasAudioOrMime != null) mmr.embeddedPicture else null
                } finally {
                    runCatching { mmr.release() }
                }
            }.getOrNull()
            if (embeddedBytes != null && embeddedBytes.isNotEmpty() && embeddedBytes.size <= MAX_EMBEDDED_ART_BYTES) {
                val buf = Buffer().write(embeddedBytes)
                return SourceResult(
                    source = ImageSource(source = buf, context = context),
                    mimeType = null,
                    dataSource = DataSource.DISK,
                )
            }
        }

        missingArtworkCache.put(cacheKey, true)
        return null
    }

    class Factory(private val context: Context) : Fetcher.Factory<AudioArtworkRequest> {
        override fun create(
            data: AudioArtworkRequest,
            options: Options,
            imageLoader: ImageLoader,
        ): Fetcher = AudioArtworkFetcher(context.applicationContext, data, options)
    }

    companion object {
        private const val MAX_EMBEDDED_ART_BYTES = 8 * 1024 * 1024
        private val missingArtworkCache = LruCache<String, Boolean>(512)
    }
}
