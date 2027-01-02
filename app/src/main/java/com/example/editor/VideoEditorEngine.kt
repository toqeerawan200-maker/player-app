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
import android.util.LruCache
import androidx.annotation.OptIn
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.audio.SonicAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Contrast
import androidx.media3.effect.Crop
import androidx.media3.effect.HslAdjustment
import androidx.media3.effect.Presentation
import androidx.media3.effect.RgbAdjustment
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

    private val thumbnailStripCache = LruCache<String, List<Bitmap>>(6)

    /**
     * Loads a small cached thumbnail strip for trim preview bars safely on IO dispatcher.
     */
    suspend fun loadVideoPreviewFrames(
        context: Context,
        uri: Uri,
        durationMs: Long,
        count: Int = 8,
    ): List<Bitmap> = withContext(Dispatchers.IO) {
        val key = "${uri}_$count"
        thumbnailStripCache.get(key)?.takeIf { it.isNotEmpty() && it.none { bmp -> bmp.isRecycled } }?.let {
            return@withContext it
        }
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
                    val targetW = 144
                    val targetH = ((raw.height.toFloat() / raw.width.coerceAtLeast(1)) * targetW).roundToInt().coerceIn(56, 144)
                    val scaled = Bitmap.createScaledBitmap(raw, targetW, targetH, true)
                    if (scaled !== raw) raw.recycle()
                    val rgb565 = scaled.copy(Bitmap.Config.RGB_565, false)
                    if (rgb565 != null) {
                        if (rgb565 !== scaled) scaled.recycle()
                        frames.add(rgb565)
                    } else {
                        frames.add(scaled)
                    }
                }
            }
            if (frames.isNotEmpty()) {
                thumbnailStripCache.put(key, frames)
            }
        } catch (_: Throwable) {
            // Return whatever frames succeeded
        } finally {
            runCatching { retriever.release() }
        }
        frames
    }

    fun clearPreviewCache() {
        thumbnailStripCache.evictAll()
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
                val runTransformerTrim: suspend () -> Unit = {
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
                if (fastKeyframeCut) {
                    val fastResult = runCatching {
                        fastMuxTrim(context, sourceUri, startMs * 1000L, endMs * 1000L, tempFile, onProgress)
                    }
                    if (fastResult.isFailure) {
                        val err = fastResult.exceptionOrNull()
                        if (err is CancellationException) throw err
                        runCatching { tempFile.delete() }
                        runTransformerTrim()
                    }
                } else {
                    runTransformerTrim()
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
                    val segProgress: (Float) -> Unit = { p ->
                        onProgress(((i + p) / safeParts.toFloat()).coerceIn(0f, 1f))
                    }
                    val fastSeg = runCatching {
                        fastMuxTrim(context, sourceUri, startMs * 1000L, endMs * 1000L, temp, segProgress)
                    }
                    if (fastSeg.isFailure) {
                        val err = fastSeg.exceptionOrNull()
                        if (err is CancellationException) throw err
                        runCatching { temp.delete() }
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
                            outputFile = temp,
                            onProgress = segProgress,
                        )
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
        if (targetAspect == CropAspect.FREE || targetAspect.ratio <= 0f) return emptyList()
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

    fun freeCropEffect(leftInset: Float, rightInset: Float, topInset: Float, bottomInset: Float): List<Effect> {
        val l = (-1f + (leftInset.coerceIn(0f, 0.45f) * 2f))
        val r = (1f - (rightInset.coerceIn(0f, 0.45f) * 2f))
        val b = (-1f + (bottomInset.coerceIn(0f, 0.45f) * 2f))
        val t = (1f - (topInset.coerceIn(0f, 0.45f) * 2f))
        if (l <= -0.99f && r >= 0.99f && b <= -0.99f && t >= 0.99f) return emptyList()
        if (r - l < 0.2f || t - b < 0.2f) return emptyList()
        return listOf(Crop(l, r, b, t))
    }

    fun colorEffects(params: VideoColorParams): List<Effect> {
        if (params.isIdentity) return emptyList()
        val list = mutableListOf<Effect>()
        if (kotlin.math.abs(params.brightness) >= 0.01f) {
            val scale = (1f + params.brightness).coerceIn(0.4f, 1.75f)
            list.add(RgbAdjustment.Builder().setRedScale(scale).setGreenScale(scale).setBlueScale(scale).build())
        }
        if (kotlin.math.abs(params.contrast) >= 0.01f) {
            list.add(Contrast(params.contrast.coerceIn(-0.6f, 0.6f)))
        }
        if (kotlin.math.abs(params.saturation) >= 0.01f) {
            // HslAdjustment expects saturation adjustment in [-100, 100]
            list.add(HslAdjustment.Builder().adjustSaturation((params.saturation * 100f).coerceIn(-100f, 100f)).build())
        }
        return list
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

    /**
     * Splits a video cleanly into 2 parts at [splitMs] using fast keyframe muxing.
     */
    suspend fun splitAtPosition(
        context: Context,
        sourceUri: Uri,
        baseTitle: String,
        durationMs: Long,
        splitMs: Long,
        onProgress: (Float) -> Unit,
    ): Result<ExportOutput> = withContext(Dispatchers.IO) {
        runCatching {
            require(durationMs > 1200L) { "Video is too short to split." }
            val safeSplit = splitMs.coerceIn(500L, durationMs - 500L)
            MediaOutputStore.ensureEnoughSpace(context)
            val temp1 = MediaOutputStore.newTempFile(context, "split_a", "mp4")
            val temp2 = MediaOutputStore.newTempFile(context, "split_b", "mp4")
            try {
                fastMuxTrim(context, sourceUri, 0L, safeSplit * 1000L, temp1) { p -> onProgress(p * 0.48f) }
                currentCoroutineContext().ensureActive()
                val name1 = MediaOutputStore.uniqueDisplayName(baseTitle, "part1", "mp4")
                val out1 = MediaOutputStore.publishVideoToMediaStore(context, temp1, name1, "video/mp4", safeSplit)

                fastMuxTrim(context, sourceUri, safeSplit * 1000L, durationMs * 1000L, temp2) { p ->
                    onProgress(0.50f + p * 0.48f)
                }
                val name2 = MediaOutputStore.uniqueDisplayName(baseTitle, "part2", "mp4")
                val out2 = MediaOutputStore.publishVideoToMediaStore(context, temp2, name2, "video/mp4", durationMs - safeSplit)
                onProgress(1f)
                out1.copy(extraOutputs = listOf(out1.displayName, out2.displayName))
            } finally {
                runCatching { temp1.delete() }
                runCatching { temp2.delete() }
            }
        }
    }

    /**
     * Unified single-pass Media3 Transformer export supporting trim, merge clips, flip/mirror,
     * rotate, crop (preset or free), color grading, speed, volume/mute, fade in/out, and compression.
     * Saves to Movies/VeloPlay via MediaStore and never overwrites the original file.
     */
    suspend fun exportEditedVideo(
        context: Context,
        spec: VideoEditSpec,
        onProgress: (Float) -> Unit,
    ): Result<ExportOutput> = withContext(Dispatchers.IO) {
        runCatching {
            val primaryUri = Uri.parse(spec.sourceUri)
            val hasTrim = spec.durationMs > 0L &&
                (spec.trimStartMs > 150L || (spec.trimEndMs > 0L && spec.trimEndMs < spec.durationMs - 150L))
            val effectiveStartMs = if (hasTrim) spec.trimStartMs.coerceAtLeast(0L) else 0L
            val effectiveEndMs = if (hasTrim && spec.trimEndMs > effectiveStartMs + 200L) {
                spec.trimEndMs
            } else {
                spec.durationMs
            }
            val effectiveDurMs = (effectiveEndMs - effectiveStartMs).coerceAtLeast(0L)
            val videoEffects = mutableListOf<Effect>()
            val audioProcessors = mutableListOf<AudioProcessor>()

            if (spec.flipHorizontal || spec.flipVertical) {
                videoEffects.addAll(mirrorEffect(spec.flipHorizontal, spec.flipVertical))
            }
            val rot = ((spec.rotationDegrees % 360) + 360) % 360
            if (rot != 0) {
                videoEffects.addAll(rotateEffect(rot.toFloat()))
            }
            if (spec.cropAspect != CropAspect.FREE) {
                var srcW = spec.sourceWidth
                var srcH = spec.sourceHeight
                if (srcW <= 0 || srcH <= 0) {
                    val probed = probeVideoDimensions(context, primaryUri)
                    srcW = probed.first
                    srcH = probed.second
                }
                val effects = cropEffect(srcW, srcH, spec.cropAspect)
                require(effects.isNotEmpty()) { "Could not read video dimensions for ${spec.cropAspect.label} crop." }
                videoEffects.addAll(effects)
            } else {
                videoEffects.addAll(freeCropEffect(spec.freeCropLeft, spec.freeCropRight, spec.freeCropTop, spec.freeCropBottom))
            }
            videoEffects.addAll(colorEffects(spec.colorParams))

            val speedSafe = spec.speed.coerceIn(0.25f, 4f)
            if (kotlin.math.abs(speedSafe - 1f) >= 0.02f) {
                val (sa, sv) = speedEffects(speedSafe)
                audioProcessors.addAll(sa)
                videoEffects.addAll(sv)
            }
            val gain = (spec.volumePercent / 100f).coerceIn(0f, 3f)
            val hasAudioEnvelope = kotlin.math.abs(gain - 1f) >= 0.02f || spec.fadeInMs > 0L || spec.fadeOutMs > 0L
            if (!spec.mute && hasAudioEnvelope) {
                val scaledDurMs = if (effectiveDurMs > 0L) (effectiveDurMs / speedSafe).toLong() else 0L
                audioProcessors.add(
                    PcmGainAudioProcessor(
                        gain = gain,
                        fadeInMs = spec.fadeInMs.coerceIn(0L, 10_000L),
                        fadeOutMs = spec.fadeOutMs.coerceIn(0L, 10_000L),
                        approxTotalDurationMs = scaledDurMs,
                    ),
                )
            }

            if (spec.compressPreset != null) {
                videoEffects.add(Presentation.createForHeight(spec.compressPreset.heightPx))
            } else if (spec.extraClipUris.isNotEmpty()) {
                videoEffects.add(Presentation.createForHeight(720))
            }

            val nothingModified = !hasTrim &&
                spec.extraClipUris.isEmpty() &&
                videoEffects.isEmpty() &&
                audioProcessors.isEmpty() &&
                !spec.mute &&
                spec.compressPreset == null

            MediaOutputStore.ensureEnoughSpace(context, if (spec.extraClipUris.isNotEmpty()) 96L * 1024L * 1024L else 48L * 1024L * 1024L)
            val tempFile = MediaOutputStore.newTempFile(context, "edited", "mp4")
            try {
                val runPrimaryTransformer: suspend () -> Unit = {
                    val primaryItemBuilder = MediaItem.Builder().setUri(primaryUri)
                    if (hasTrim && effectiveEndMs > effectiveStartMs + 200L) {
                        primaryItemBuilder.setClippingConfiguration(
                            MediaItem.ClippingConfiguration.Builder()
                                .setStartPositionMs(effectiveStartMs)
                                .setEndPositionMs(effectiveEndMs)
                                .build(),
                        )
                    }
                    val editedList = mutableListOf<EditedMediaItem>()
                    editedList.add(
                        EditedMediaItem.Builder(primaryItemBuilder.build())
                            .setRemoveAudio(spec.mute)
                            .setEffects(Effects(audioProcessors, videoEffects))
                            .build(),
                    )
                    val mergeHeight = spec.compressPreset?.heightPx ?: 720
                    spec.extraClipUris.forEach { extraStr ->
                        val extraEffects = mutableListOf<Effect>(Presentation.createForHeight(mergeHeight))
                        val extraAudio = if (!spec.mute && kotlin.math.abs(gain - 1f) >= 0.02f) {
                            listOf(PcmGainAudioProcessor(gain))
                        } else emptyList()
                        editedList.add(
                            EditedMediaItem.Builder(MediaItem.fromUri(Uri.parse(extraStr)))
                                .setRemoveAudio(spec.mute)
                                .setEffects(Effects(extraAudio, extraEffects))
                                .build(),
                        )
                    }
                    runTransformer(
                        context = context,
                        composition = Composition.Builder(EditedMediaItemSequence.Builder(editedList).build()).build(),
                        outputFile = tempFile,
                        videoBitrate = spec.compressPreset?.videoBitrate,
                        onProgress = onProgress,
                    )
                }
                if (hasTrim && nothingModified.not() && spec.extraClipUris.isEmpty() && videoEffects.isEmpty() && audioProcessors.isEmpty() && !spec.mute) {
                    val fastOk = runCatching {
                        fastMuxTrim(context, primaryUri, effectiveStartMs * 1000L, effectiveEndMs * 1000L, tempFile, onProgress)
                    }
                    if (fastOk.isFailure) {
                        val err = fastOk.exceptionOrNull()
                        if (err is CancellationException) throw err
                        runCatching { tempFile.delete() }
                        runPrimaryTransformer()
                    }
                } else {
                    runPrimaryTransformer()
                }
                val suffix = when {
                    spec.extraClipUris.isNotEmpty() -> "merged"
                    spec.compressPreset != null -> "compressed"
                    else -> "edited"
                }
                val primaryOutDurMs = if (speedSafe > 0f) (effectiveDurMs / speedSafe).toLong() else effectiveDurMs
                val extraDurMs = spec.extraClipUris.sumOf { extraStr ->
                    probeVideoDurationMs(context, Uri.parse(extraStr))
                }
                val name = MediaOutputStore.uniqueDisplayName(spec.baseTitle, suffix, "mp4")
                MediaOutputStore.publishVideoToMediaStore(
                    context = context,
                    sourceTempFile = tempFile,
                    displayName = name,
                    mimeType = "video/mp4",
                    durationMs = primaryOutDurMs + extraDurMs,
                )
            } finally {
                runCatching { tempFile.delete() }
            }
        }
    }

    /**
     * Exports a non-destructive [VideoTimelineState] with:
     * - Multiple segments (Trim + Cut Middle joined in a single pass)
     * - Optional Split at Playhead (exports 2 separate MP4 files: _part1 and _part2)
     * - Rotate, Mirror, Crop (9:16 / 16:9 / 1:1 / Free), Color (Brightness/Contrast/Saturation),
     *   pitch-locked Speed (0.5x–2.0x), Mute, and Compress (480p / 720p / 1080p)
     * - Custom file name saved inside Movies/VeloPlay/
     */
    suspend fun exportVideoTimeline(
        context: Context,
        sourceUri: Uri,
        timeline: VideoTimelineState,
        customFileName: String,
        onProgress: (Float) -> Unit,
    ): Result<ExportOutput> = withContext(Dispatchers.IO) {
        runCatching {
            require(timeline.segments.isNotEmpty()) { "کوئی ویڈیو حصہ موجود نہیں ہے۔" }
            val totalRawMs = timeline.rawDurationMs
            require(totalRawMs >= 200L) { "ویڈیو کا دورانیہ محفوظ کرنے کے لیے بہت چھوٹا ہے۔" }

            val safeName = MediaOutputStore.sanitizeName(customFileName, "VeloVideo")
            val splitMark = timeline.splitTimelineMs
            if (splitMark != null && splitMark in 500L..(totalRawMs - 500L)) {
                val leftSegs = VideoTimelineOps.sliceSegments(timeline.segments, 0L, splitMark)
                val rightSegs = VideoTimelineOps.sliceSegments(timeline.segments, splitMark, totalRawMs)
                require(leftSegs.isNotEmpty() && rightSegs.isNotEmpty()) {
                    "Split کے لیے دونوں حصے کم از کم 0.5 سیکنڈ ہونے چاہئیں۔"
                }
                val out1 = exportVideoSegmentsToFile(
                    context = context,
                    sourceUri = sourceUri,
                    timeline = timeline.copy(segments = leftSegs, splitTimelineMs = null),
                    cleanBaseName = "${safeName}_part1",
                    onProgress = { p -> onProgress((p * 0.49f).coerceIn(0f, 0.49f)) },
                ).getOrThrow()
                currentCoroutineContext().ensureActive()
                val out2 = exportVideoSegmentsToFile(
                    context = context,
                    sourceUri = sourceUri,
                    timeline = timeline.copy(segments = rightSegs, splitTimelineMs = null),
                    cleanBaseName = "${safeName}_part2",
                    onProgress = { p -> onProgress((0.50f + p * 0.50f).coerceIn(0.50f, 1f)) },
                ).getOrThrow()
                onProgress(1f)
                out1.copy(extraOutputs = listOf(out1.displayName, out2.displayName))
            } else {
                val out = exportVideoSegmentsToFile(
                    context = context,
                    sourceUri = sourceUri,
                    timeline = timeline,
                    cleanBaseName = safeName,
                    onProgress = onProgress,
                ).getOrThrow()
                onProgress(1f)
                out
            }
        }
    }

    private suspend fun exportVideoSegmentsToFile(
        context: Context,
        sourceUri: Uri,
        timeline: VideoTimelineState,
        cleanBaseName: String,
        onProgress: (Float) -> Unit,
    ): Result<ExportOutput> = withContext(Dispatchers.IO) {
        runCatching {
            val segments = timeline.segments.filter { it.durationMs >= 100L }
            require(segments.isNotEmpty()) { "محفوظ کرنے کے لیے کوئی قابلِ استعمال حصہ نہیں ملا۔" }

            val videoEffects = mutableListOf<Effect>()
            val audioProcessors = mutableListOf<AudioProcessor>()

            if (timeline.flipHorizontal || timeline.flipVertical) {
                videoEffects.addAll(mirrorEffect(timeline.flipHorizontal, timeline.flipVertical))
            }
            val rot = timeline.normalizedRotation
            if (rot != 0) {
                videoEffects.addAll(rotateEffect(rot.toFloat()))
            }

            if (timeline.cropAspect != CropAspect.FREE) {
                var srcW = timeline.sourceWidth
                var srcH = timeline.sourceHeight
                if (srcW <= 0 || srcH <= 0) {
                    val probed = probeVideoDimensions(context, sourceUri)
                    srcW = probed.first
                    srcH = probed.second
                }
                val effW = if (rot == 90 || rot == 270) srcH else srcW
                val effH = if (rot == 90 || rot == 270) srcW else srcH
                val cropFx = cropEffect(effW, effH, timeline.cropAspect)
                require(cropFx.isNotEmpty()) {
                    "اس ویڈیو کے ابعاد (dimensions) نہیں پڑھے جا سکے؛ ${timeline.cropAspect.label} crop نہیں ہو سکا۔"
                }
                videoEffects.addAll(cropFx)
            } else if (timeline.hasFreeCrop) {
                videoEffects.addAll(
                    freeCropEffect(
                        timeline.freeCropLeft,
                        timeline.freeCropRight,
                        timeline.freeCropTop,
                        timeline.freeCropBottom,
                    ),
                )
            }

            videoEffects.addAll(
                colorEffects(
                    VideoColorParams(
                        brightness = timeline.brightness,
                        contrast = timeline.contrast,
                        saturation = timeline.saturation,
                    ),
                ),
            )

            val speedSafe = if (timeline.speed.isFinite()) timeline.speed.coerceIn(0.5f, 2.0f) else 1f
            if (kotlin.math.abs(speedSafe - 1f) >= 0.02f) {
                val (sa, sv) = speedEffects(speedSafe)
                audioProcessors.addAll(sa)
                videoEffects.addAll(sv)
            }

            timeline.compressPreset?.let { preset ->
                videoEffects.add(Presentation.createForHeight(preset.heightPx))
            }

            val rawDurMs = segments.sumOf { it.durationMs }
            val outDurMs = (rawDurMs / speedSafe).toLong().coerceAtLeast(0L)

            MediaOutputStore.ensureEnoughSpace(context, 48L * 1024L * 1024L)
            val tempFile = MediaOutputStore.newTempFile(context, "vedit", "mp4")
            try {
                val runMultiPass: suspend () -> Unit = {
                    val editedItems = segments.map { seg ->
                        val item = MediaItem.Builder()
                            .setUri(sourceUri)
                            .setClippingConfiguration(
                                MediaItem.ClippingConfiguration.Builder()
                                    .setStartPositionMs(seg.srcStartMs)
                                    .setEndPositionMs(seg.srcEndMs)
                                    .build(),
                            )
                            .build()
                        EditedMediaItem.Builder(item)
                            .setRemoveAudio(timeline.mute)
                            .setEffects(Effects(audioProcessors, videoEffects))
                            .build()
                    }
                    val seq = EditedMediaItemSequence.Builder(editedItems).build()
                    runTransformer(
                        context = context,
                        composition = Composition.Builder(seq).build(),
                        outputFile = tempFile,
                        videoBitrate = timeline.compressPreset?.videoBitrate,
                        onProgress = onProgress,
                    )
                }

                // Fast keyframe copy when single simple segment trim with no transforms
                val canFastTrim = segments.size == 1 && !timeline.hasVisualOrAudioTransforms
                if (canFastTrim) {
                    val seg = segments.first()
                    val fastTry = runCatching {
                        fastMuxTrim(context, sourceUri, seg.srcStartMs * 1000L, seg.srcEndMs * 1000L, tempFile, onProgress)
                    }
                    if (fastTry.isFailure) {
                        val err = fastTry.exceptionOrNull()
                        if (err is CancellationException) throw err
                        runCatching { tempFile.delete() }
                        runMultiPass()
                    }
                } else {
                    runMultiPass()
                }

                val stamp = (System.currentTimeMillis() % 10_000L).toString().padStart(4, '0')
                val displayName = "${cleanBaseName}_$stamp.mp4"
                MediaOutputStore.publishVideoToMediaStore(
                    context = context,
                    sourceTempFile = tempFile,
                    displayName = displayName,
                    mimeType = "video/mp4",
                    durationMs = outDurMs,
                )
            } finally {
                runCatching { tempFile.delete() }
            }
        }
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
     * Lightweight PCM 16-bit gain & optional fade-in/out processor for Media3 Transformer.
     */
    private class PcmGainAudioProcessor(
        private val gain: Float,
        private val fadeInMs: Long = 0L,
        private val fadeOutMs: Long = 0L,
        private val approxTotalDurationMs: Long = 0L,
    ) : BaseAudioProcessor() {
        private var processedFrames: Long = 0L
        private var sampleRate: Int = 44100
        private var channelCount: Int = 2

        override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
            return if (inputAudioFormat.encoding == androidx.media3.common.C.ENCODING_PCM_16BIT) {
                sampleRate = inputAudioFormat.sampleRate.coerceAtLeast(8000)
                channelCount = inputAudioFormat.channelCount.coerceAtLeast(1)
                processedFrames = 0L
                inputAudioFormat
            } else {
                AudioProcessor.AudioFormat.NOT_SET
            }
        }

        override fun onFlush() {
            processedFrames = 0L
        }

        override fun queueInput(inputBuffer: ByteBuffer) {
            val remaining = inputBuffer.remaining()
            if (remaining == 0) return
            val out = replaceOutputBuffer(remaining)
            out.order(ByteOrder.LITTLE_ENDIAN)
            inputBuffer.order(ByteOrder.LITTLE_ENDIAN)

            val fadeInFrames = ((fadeInMs / 1000f) * sampleRate).toLong().coerceAtLeast(0L)
            val totalFrames = ((approxTotalDurationMs / 1000f) * sampleRate).toLong().coerceAtLeast(0L)
            val fadeOutFrames = if (totalFrames > 0L) ((fadeOutMs / 1000f) * sampleRate).toLong().coerceIn(0L, totalFrames / 2) else 0L
            val bytesPerFrame = channelCount * 2

            while (inputBuffer.remaining() >= bytesPerFrame) {
                var env = gain
                if (fadeInFrames > 0L && processedFrames < fadeInFrames) {
                    env *= processedFrames.toFloat() / fadeInFrames.toFloat()
                }
                if (fadeOutFrames > 0L && totalFrames > 0L && processedFrames >= totalFrames - fadeOutFrames) {
                    env *= ((totalFrames - processedFrames).coerceAtLeast(0L)).toFloat() / fadeOutFrames.toFloat()
                }
                for (c in 0 until channelCount) {
                    val sample = inputBuffer.short.toInt()
                    val prod = sample * env
                    val scaled = (if (prod.isFinite()) prod.roundToInt() else 0).coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                    out.putShort(scaled.toShort())
                }
                processedFrames++
            }
            // Drain any stray bytes
            while (inputBuffer.remaining() >= 2) {
                val sample = inputBuffer.short.toInt()
                val prod = sample * gain
                val scaled = (if (prod.isFinite()) prod.roundToInt() else 0).coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                out.putShort(scaled.toShort())
            }
            out.flip()
        }
    }

    private fun probeVideoDurationMs(context: Context, uri: Uri): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } catch (_: Throwable) {
            0L
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun probeVideoDimensions(context: Context, uri: Uri): Pair<Int, Int> {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val rawW = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            val rawH = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            val rot = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            if (rot == 90 || rot == 270) rawH to rawW else rawW to rawH
        } catch (_: Throwable) {
            0 to 0
        } finally {
            runCatching { retriever.release() }
        }
    }
}
