package com.example.editor

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.audio.SonicAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Crop
import androidx.media3.effect.Presentation
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.media3.effect.SpeedChangeEffect
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import com.example.player.VideoToAudioConverter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.min
import kotlin.math.roundToInt

@OptIn(UnstableApi::class)
object VideoEditorEngine {

    /**
     * Loads a small thumbnail strip for trim preview bars safely on IO dispatcher.
     */
    suspend fun loadVideoPreviewFrames(
        context: Context,
        uri: Uri,
        durationMs: Long,
        count: Int = 8,
    ): List<Bitmap> = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        val frames = mutableListOf<Bitmap>()
        try {
            retriever.setDataSource(context, uri)
            val safeDur = durationMs.coerceAtLeast(1000L)
            val step = safeDur / count.coerceAtLeast(1)
            for (i in 0 until count) {
                currentCoroutineContext().ensureActive()
                val timeUs = (i * step + step / 2).coerceAtMost(safeDur - 100L) * 1000L
                val raw = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                if (raw != null) {
                    val targetW = 160
                    val targetH = ((raw.height.toFloat() / raw.width.coerceAtLeast(1)) * targetW).roundToInt().coerceIn(60, 180)
                    val scaled = Bitmap.createScaledBitmap(raw, targetW, targetH, true)
                    if (scaled !== raw) raw.recycle()
                    frames.add(scaled)
                }
            }
        } catch (_: Throwable) {
            // Return whatever frames succeeded
        } finally {
            runCatching { retriever.release() }
        }
        frames
    }

    suspend fun loadSingleFrame(
        context: Context,
        uri: Uri,
        positionMs: Long,
        maxDim: Int = 960,
    ): Bitmap? = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            val raw = retriever.getFrameAtTime(
                positionMs.coerceAtLeast(0L) * 1000L,
                MediaMetadataRetriever.OPTION_CLOSEST,
            ) ?: return@withContext null
            val scale = (maxDim.toFloat() / maxOf(raw.width, raw.height).coerceAtLeast(1)).coerceAtMost(1f)
            if (scale < 1f) {
                val scaled = Bitmap.createScaledBitmap(
                    raw,
                    (raw.width * scale).roundToInt().coerceAtLeast(1),
                    (raw.height * scale).roundToInt().coerceAtLeast(1),
                    true,
                )
                raw.recycle()
                scaled
            } else {
                raw
            }
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    suspend fun trimFastOrAccurate(
        context: Context,
        sourceUri: Uri,
        baseTitle: String,
        startMs: Long,
        endMs: Long,
        fastKeyframeCut: Boolean,
        onProgress: (Float) -> Unit,
    ): Result<ExportOutput> = withContext(Dispatchers.IO) {
        runCatching {
            require(endMs > startMs + 200L) { "End time must be after start time." }
            MediaOutputStore.ensureEnoughSpace(context)
            val tempFile = MediaOutputStore.newTempFile(context, "trim", "mp4")
            try {
                if (fastKeyframeCut) {
                    fastMuxTrim(context, sourceUri, startMs * 1000L, endMs * 1000L, tempFile, onProgress)
                } else {
                    val item = MediaItem.Builder()
                        .setUri(sourceUri)
                        .setClippingConfiguration(
                            MediaItem.ClippingConfiguration.Builder()
                                .setStartPositionMs(startMs)
                                .setEndPositionMs(endMs)
                                .build(),
                        )
                        .build()
                    runTransformer(
                        context = context,
                        composition = Composition.Builder(EditedMediaItemSequence.Builder(EditedMediaItem.Builder(item).build()).build()).build(),
                        outputFile = tempFile,
                        onProgress = onProgress,
                    )
                }
                val name = MediaOutputStore.uniqueDisplayName(baseTitle, "trim", "mp4")
                MediaOutputStore.publishVideoToMediaStore(context, tempFile, name, "video/mp4", endMs - startMs)
            } finally {
                runCatching { tempFile.delete() }
            }
        }
    }

    suspend fun splitIntoParts(
        context: Context,
        sourceUri: Uri,
        baseTitle: String,
        durationMs: Long,
        partsCount: Int,
        onProgress: (Float) -> Unit,
    ): Result<ExportOutput> = withContext(Dispatchers.IO) {
        runCatching {
            val safeParts = partsCount.coerceIn(2, 8)
            require(durationMs > safeParts * 1000L) { "Video is too short to split into $safeParts parts." }
            MediaOutputStore.ensureEnoughSpace(context)
            val partDurMs = durationMs / safeParts
            var firstOut: ExportOutput? = null
            val allNames = mutableListOf<String>()
            for (i in 0 until safeParts) {
                currentCoroutineContext().ensureActive()
                val startMs = i * partDurMs
                val endMs = if (i == safeParts - 1) durationMs else (i + 1) * partDurMs
                val temp = MediaOutputStore.newTempFile(context, "split_${i + 1}", "mp4")
                try {
                    fastMuxTrim(context, sourceUri, startMs * 1000L, endMs * 1000L, temp) { p ->
                        onProgress(((i + p) / safeParts.toFloat()).coerceIn(0f, 1f))
                    }
                    val name = MediaOutputStore.uniqueDisplayName(baseTitle, "part${i + 1}", "mp4")
                    val published = MediaOutputStore.publishVideoToMediaStore(context, temp, name, "video/mp4", endMs - startMs)
                    if (firstOut == null) firstOut = published
                    allNames.add(published.displayName)
                } finally {
                    runCatching { temp.delete() }
                }
            }
            val first = firstOut ?: error("No split segments were written.")
            first.copy(extraOutputs = allNames)
        }
    }

    suspend fun mergeVideos(
        context: Context,
        sourceUris: List<Uri>,
        baseTitle: String,
        onProgress: (Float) -> Unit,
    ): Result<ExportOutput> = withContext(Dispatchers.IO) {
        runCatching {
            require(sourceUris.size >= 2) { "Select at least 2 videos to merge." }
            MediaOutputStore.ensureEnoughSpace(context, 96L * 1024L * 1024L)
            val tempFile = MediaOutputStore.newTempFile(context, "merge", "mp4")
            try {
                val editedItems = sourceUris.map { uri ->
                    EditedMediaItem.Builder(MediaItem.fromUri(uri))
                        .setEffects(Effects(emptyList(), listOf(Presentation.createForHeight(720))))
                        .build()
                }
                val seq = EditedMediaItemSequence.Builder(editedItems).build()
                runTransformer(
                    context = context,
                    composition = Composition.Builder(seq).build(),
                    outputFile = tempFile,
                    onProgress = onProgress,
                )
                val name = MediaOutputStore.uniqueDisplayName(baseTitle, "merged", "mp4")
                MediaOutputStore.publishVideoToMediaStore(context, tempFile, name, "video/mp4")
            } finally {
                runCatching { tempFile.delete() }
            }
        }
    }

    suspend fun transformVideo(
        context: Context,
        sourceUri: Uri,
        baseTitle: String,
        suffix: String,
        videoEffects: List<Effect> = emptyList(),
        audioProcessors: List<AudioProcessor> = emptyList(),
        removeAudio: Boolean = false,
        videoBitrate: Int? = null,
        onProgress: (Float) -> Unit,
    ): Result<ExportOutput> = withContext(Dispatchers.IO) {
        runCatching {
            MediaOutputStore.ensureEnoughSpace(context)
            val tempFile = MediaOutputStore.newTempFile(context, suffix, "mp4")
            try {
                val edited = EditedMediaItem.Builder(MediaItem.fromUri(sourceUri))
                    .setRemoveAudio(removeAudio)
                    .setEffects(Effects(audioProcessors, videoEffects))
                    .build()
                runTransformer(
                    context = context,
                    composition = Composition.Builder(EditedMediaItemSequence.Builder(edited).build()).build(),
                    outputFile = tempFile,
                    videoBitrate = videoBitrate,
                    onProgress = onProgress,
                )
                val name = MediaOutputStore.uniqueDisplayName(baseTitle, suffix, "mp4")
                MediaOutputStore.publishVideoToMediaStore(context, tempFile, name, "video/mp4")
            } finally {
                runCatching { tempFile.delete() }
            }
        }
    }

    fun mirrorEffect(flipHorizontal: Boolean, flipVertical: Boolean): List<Effect> {
        val sx = if (flipHorizontal) -1f else 1f
        val sy = if (flipVertical) -1f else 1f
        return listOf(ScaleAndRotateTransformation.Builder().setScale(sx, sy).build())
    }

    fun rotateEffect(degrees: Float): List<Effect> {
        return listOf(ScaleAndRotateTransformation.Builder().setRotationDegrees(degrees).build())
    }

    fun cropEffect(sourceWidth: Int, sourceHeight: Int, targetAspect: CropAspect): List<Effect> {
        if (sourceWidth <= 0 || sourceHeight <= 0) return emptyList()
        val srcRatio = sourceWidth.toFloat() / sourceHeight.toFloat()
        val tgtRatio = targetAspect.ratio
        return if (srcRatio > tgtRatio) {
            val keep = (tgtRatio / srcRatio).coerceIn(0.2f, 1f)
            listOf(Crop(-keep, keep, -1f, 1f))
        } else {
            val keep = (srcRatio / tgtRatio).coerceIn(0.2f, 1f)
            listOf(Crop(-1f, 1f, -keep, keep))
        }
    }

    fun speedEffects(speed: Float): Pair<List<AudioProcessor>, List<Effect>> {
        val safe = speed.coerceIn(0.25f, 4.0f)
        val sonic = SonicAudioProcessor().apply {
            setSpeed(safe)
            setPitch(1.0f)
        }
        return listOf(sonic) to listOf(SpeedChangeEffect(safe))
    }

    fun volumeAudioProcessor(gainMultiplier: Float): AudioProcessor {
        return PcmGainAudioProcessor(gainMultiplier.coerceIn(0f, 3f))
    }

    suspend fun extractAudio(
        context: Context,
        sourceUri: Uri,
        baseTitle: String,
        onProgress: (Float) -> Unit,
    ): Result<ExportOutput> = withContext(Dispatchers.IO) {
        VideoToAudioConverter.extractAudio(context, sourceUri, baseTitle, onProgress).map { res ->
            ExportOutput(
                uri = res.outputUri,
                displayName = res.outputDisplayName,
                mimeType = res.mimeType,
                relativeFolder = "Music/VeloPlay",
                sizeBytes = res.sizeBytes,
                durationMs = res.durationMs,
            )
        }
    }

    suspend fun exportVideoToGif(
        context: Context,
        sourceUri: Uri,
        baseTitle: String,
        startMs: Long,
        durationMs: Long,
        fps: Int = 6,
        onProgress: (Float) -> Unit,
    ): Result<ExportOutput> = withContext(Dispatchers.IO) {
        runCatching {
            val safeDurMs = durationMs.coerceIn(500L, 6000L)
            val safeFps = fps.coerceIn(3, 10)
            val frameCount = ((safeDurMs / 1000f) * safeFps).roundToInt().coerceIn(4, 36)
            MediaOutputStore.ensureEnoughSpace(context)
            val retriever = MediaMetadataRetriever()
            val tempFile = MediaOutputStore.newTempFile(context, "gif", "gif")
            val bitmaps = mutableListOf<Bitmap>()
            try {
                retriever.setDataSource(context, sourceUri)
                val stepMs = safeDurMs / frameCount.coerceAtLeast(1)
                for (i in 0 until frameCount) {
                    currentCoroutineContext().ensureActive()
                    val tUs = (startMs + i * stepMs) * 1000L
                    val raw = retriever.getFrameAtTime(tUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    if (raw != null) {
                        val targetW = min(320, raw.width).coerceAtLeast(120)
                        val targetH = ((raw.height.toFloat() / raw.width.coerceAtLeast(1)) * targetW).roundToInt().coerceAtLeast(90)
                        val scaled = Bitmap.createScaledBitmap(raw, targetW, targetH, true)
                        if (scaled !== raw) raw.recycle()
                        bitmaps.add(scaled)
                    }
                    onProgress((i + 1).toFloat() / frameCount.toFloat() * 0.7f)
                }
                require(bitmaps.isNotEmpty()) { "Could not decode frames for GIF." }
                FileOutputStream(tempFile).use { out ->
                    AnimatedGifEncoder.encode(bitmaps, delayMs = (1000 / safeFps), output = out)
                }
                onProgress(0.95f)
                val name = MediaOutputStore.uniqueDisplayName(baseTitle, "clip", "gif")
                MediaOutputStore.publishImageToMediaStore(context, tempFile, name, "image/gif")
            } finally {
                bitmaps.forEach { runCatching { it.recycle() } }
                runCatching { retriever.release() }
                runCatching { tempFile.delete() }
            }
        }
    }

    suspend fun captureFramePng(
        context: Context,
        sourceUri: Uri,
        baseTitle: String,
        positionMs: Long,
        onProgress: (Float) -> Unit,
    ): Result<ExportOutput> = withContext(Dispatchers.IO) {
        runCatching {
            MediaOutputStore.ensureEnoughSpace(context, 16L * 1024L * 1024L)
            onProgress(0.2f)
            val bitmap = loadSingleFrame(context, sourceUri, positionMs, maxDim = 1920)
                ?: error("Could not decode frame at ${positionMs / 1000}s.")
            val tempFile = MediaOutputStore.newTempFile(context, "frame", "png")
            try {
                FileOutputStream(tempFile).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                onProgress(0.85f)
                val name = MediaOutputStore.uniqueDisplayName(baseTitle, "frame", "png")
                MediaOutputStore.publishImageToMediaStore(context, tempFile, name, "image/png")
            } finally {
                runCatching { bitmap.recycle() }
                runCatching { tempFile.delete() }
            }
        }
    }

    private suspend fun fastMuxTrim(
        context: Context,
        sourceUri: Uri,
        startUs: Long,
        endUs: Long,
        outputFile: File,
        onProgress: (Float) -> Unit,
    ) {
        val extractor = MediaExtractor()
        var muxer: MediaMuxer? = null
        var started = false
        try {
            extractor.setDataSource(context, sourceUri, null)
            muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val trackMap = HashMap<Int, Int>()
            var maxBuffer = 512 * 1024
            var rotation = 0

            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("video/") || mime.startsWith("audio/")) {
                    extractor.selectTrack(i)
                    trackMap[i] = muxer.addTrack(format)
                    if (format.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                        maxBuffer = maxOf(maxBuffer, format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE).coerceIn(64 * 1024, 4 * 1024 * 1024))
                    }
                    if (mime.startsWith("video/") && format.containsKey(MediaFormat.KEY_ROTATION)) {
                        rotation = format.getInteger(MediaFormat.KEY_ROTATION)
                    }
                }
            }
            require(trackMap.isNotEmpty()) { "No playable video or audio track found." }
            if (rotation != 0) muxer.setOrientationHint(rotation)

            extractor.seekTo(startUs.coerceAtLeast(0L), MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            muxer.start()
            started = true

            var buffer = ByteBuffer.allocate(maxBuffer)
            val info = MediaCodec.BufferInfo()
            val totalUs = (endUs - startUs).coerceAtLeast(1L)
            var basePtsUs = -1L

            while (true) {
                currentCoroutineContext().ensureActive()
                val upcoming = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) extractor.sampleSize else -1L
                if (upcoming > buffer.capacity() && upcoming <= 8L * 1024L * 1024L) {
                    buffer = ByteBuffer.allocate(upcoming.toInt() + 16 * 1024)
                }
                val trackIndex = extractor.sampleTrackIndex
                if (trackIndex < 0) break
                val pts = extractor.sampleTime
                if (pts > endUs) break
                buffer.clear()
                val size = extractor.readSampleData(buffer, 0)
                if (size < 0) break

                val outTrack = trackMap[trackIndex]
                if (outTrack != null && pts >= startUs - 500_000L) {
                    if (basePtsUs < 0L) basePtsUs = pts
                    info.offset = 0
                    info.size = size
                    info.presentationTimeUs = (pts - basePtsUs).coerceAtLeast(0L)
                    @Suppress("WrongConstant")
                    info.flags = extractor.sampleFlags
                    muxer.writeSampleData(outTrack, buffer, info)
                    onProgress(((pts - startUs).toFloat() / totalUs.toFloat()).coerceIn(0f, 1f))
                }
                extractor.advance()
            }
            onProgress(1f)
            muxer.stop()
            started = false
        } finally {
            if (started) runCatching { muxer?.stop() }
            runCatching { muxer?.release() }
            runCatching { extractor.release() }
        }
    }

    private suspend fun runTransformer(
        context: Context,
        composition: Composition,
        outputFile: File,
        videoBitrate: Int? = null,
        onProgress: (Float) -> Unit,
    ) = withContext(Dispatchers.Main) {
        suspendCancellableCoroutine<Unit> { cont ->
            val mainHandler = Handler(Looper.getMainLooper())
            val builder = Transformer.Builder(context)
                .setVideoMimeType(MimeTypes.VIDEO_H264)
                .setAudioMimeType(MimeTypes.AUDIO_AAC)

            if (videoBitrate != null) {
                val enc = VideoEncoderSettings.Builder()
                    .setBitrate(videoBitrate)
                    .build()
                builder.setEncoderFactory(
                    androidx.media3.transformer.DefaultEncoderFactory.Builder(context)
                        .setRequestedVideoEncoderSettings(enc)
                        .build(),
                )
            }

            var progressRunnable: Runnable? = null
            val transformer = builder.addListener(
                object : Transformer.Listener {
                    override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                        progressRunnable?.let { mainHandler.removeCallbacks(it) }
                        onProgress(1f)
                        if (cont.isActive) cont.resume(Unit)
                    }

                    override fun onError(
                        composition: Composition,
                        exportResult: ExportResult,
                        exportException: ExportException,
                    ) {
                        progressRunnable?.let { mainHandler.removeCallbacks(it) }
                        if (cont.isActive) cont.resumeWithException(exportException)
                    }
                },
            ).build()

            val holder = ProgressHolder()
            val poll = object : Runnable {
                override fun run() {
                    if (!cont.isActive) return
                    val state = transformer.getProgress(holder)
                    if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                        onProgress((holder.progress / 100f).coerceIn(0f, 0.99f))
                    }
                    mainHandler.postDelayed(this, 220L)
                }
            }
            progressRunnable = poll

            cont.invokeOnCancellation {
                mainHandler.post {
                    mainHandler.removeCallbacks(poll)
                    runCatching { transformer.cancel() }
                }
            }

            try {
                transformer.start(composition, outputFile.absolutePath)
                mainHandler.postDelayed(poll, 220L)
            } catch (t: Throwable) {
                mainHandler.removeCallbacks(poll)
                if (cont.isActive) cont.resumeWithException(if (t is CancellationException) t else IllegalStateException(t.message ?: "Export failed", t))
            }
        }
    }

    /**
     * Lightweight PCM 16-bit gain processor for Media3 Transformer volume adjustment (0%..300%).
     */
    private class PcmGainAudioProcessor(private val gain: Float) : BaseAudioProcessor() {
        override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
            return if (inputAudioFormat.encoding == androidx.media3.common.C.ENCODING_PCM_16BIT) {
                inputAudioFormat
            } else {
                AudioProcessor.AudioFormat.NOT_SET
            }
        }

        override fun queueInput(inputBuffer: ByteBuffer) {
            val remaining = inputBuffer.remaining()
            if (remaining == 0) return
            val out = replaceOutputBuffer(remaining)
            out.order(ByteOrder.LITTLE_ENDIAN)
            inputBuffer.order(ByteOrder.LITTLE_ENDIAN)
            while (inputBuffer.remaining() >= 2) {
                val sample = inputBuffer.short.toInt()
                val scaled = (sample * gain).roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                out.putShort(scaled.toShort())
            }
            out.flip()
        }
    }
}
