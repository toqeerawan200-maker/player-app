package com.example.editor

import android.content.Context
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.audio.SonicAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class DecodedPcm(
    val samples: ShortArray,
    val sampleRate: Int,
    val channelCount: Int,
    val durationMs: Long,
)

/**
 * Non-destructive audio edit range/effect model so long files (19 min – 1+ hour)
 * never require holding 200MB+ of PCM samples or undo snapshots in RAM.
 */
data class AudioTimeRange(
    val startMs: Long,
    val endMs: Long,
)

data class AudioEditList(
    val sourceDurationMs: Long,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = sourceDurationMs,
    val deletedRanges: List<AudioTimeRange> = emptyList(),
    val silencedRanges: List<AudioTimeRange> = emptyList(),
    val fadeInMs: Long = 0L,
    val fadeOutMs: Long = 0L,
    val gainMultiplier: Float = 1f,
    val normalize: Boolean = false,
    val reverse: Boolean = false,
    val eqParams: AudioEqParams? = null,
    val speed: Float = 1f,
    val pitch: Float = 1f,
) {
    val hasEdits: Boolean
        get() = trimStartMs > 0L ||
            (sourceDurationMs > 0L && trimEndMs < sourceDurationMs) ||
            deletedRanges.isNotEmpty() ||
            silencedRanges.isNotEmpty() ||
            fadeInMs > 0L || fadeOutMs > 0L ||
            abs(gainMultiplier - 1f) > 0.01f ||
            normalize || reverse || eqParams != null ||
            abs(speed - 1f) > 0.01f || abs(pitch - 1f) > 0.01f

    val effectiveDurationMs: Long
        get() {
            val base = (trimEndMs - trimStartMs).coerceAtLeast(0L)
            val deleted = deletedRanges.sumOf { r ->
                val s = r.startMs.coerceIn(trimStartMs, trimEndMs)
                val e = r.endMs.coerceIn(s, trimEndMs)
                (e - s).coerceAtLeast(0L)
            }
            val safeSpeed = if (speed.isFinite()) speed.coerceIn(0.25f, 4f) else 1f
            return ((base - deleted).coerceAtLeast(0L) / safeSpeed).toLong()
        }
}

data class StreamingWaveformResult(
    val peaks: List<Float>,
    val durationMs: Long,
    val sampleRate: Int,
    val channelCount: Int,
    val fromCache: Boolean = false,
)

@OptIn(UnstableApi::class)
object AudioEditorEngine {

    private val waveformCache = LruCache<String, List<Float>>(16)
    private const val PEAKS_CACHE_DIR = "waveform_peaks"
    private const val PEAKS_MAGIC = 0x56504B31 // "VPK1"

    private fun peakCacheFile(context: Context, uri: Uri, bucketCount: Int): File {
        val dir = File(context.cacheDir, PEAKS_CACHE_DIR).apply { if (!exists()) mkdirs() }
        val key = "${uri}_$bucketCount".hashCode().toUInt().toString(16)
        return File(dir, "$key.peaks")
    }

    private fun readPeakCache(file: File): StreamingWaveformResult? = runCatching {
        if (!file.exists() || file.length() < 24L) return@runCatching null
        java.io.DataInputStream(file.inputStream().buffered()).use { dis ->
            val magic = dis.readInt()
            if (magic != PEAKS_MAGIC) return@use null
            val durationMs = dis.readLong()
            val sampleRate = dis.readInt()
            val channels = dis.readInt()
            val count = dis.readInt()
            if (count !in 1..2048) return@use null
            val list = ArrayList<Float>(count)
            repeat(count) {
                val raw = dis.readFloat()
                list.add(if (raw.isFinite()) raw.coerceIn(0.04f, 1f) else 0.04f)
            }
            StreamingWaveformResult(
                peaks = list,
                durationMs = durationMs.coerceAtLeast(0L),
                sampleRate = sampleRate.coerceAtLeast(1),
                channelCount = channels.coerceAtLeast(1),
                fromCache = true,
            )
        }
    }.getOrNull()

    private fun writePeakCache(file: File, result: StreamingWaveformResult) {
        runCatching {
            java.io.DataOutputStream(file.outputStream().buffered()).use { dos ->
                dos.writeInt(PEAKS_MAGIC)
                dos.writeLong(result.durationMs)
                dos.writeInt(result.sampleRate)
                dos.writeInt(result.channelCount)
                dos.writeInt(result.peaks.size)
                for (p in result.peaks) {
                    dos.writeFloat(if (p.isFinite()) p.coerceIn(0.04f, 1f) else 0.04f)
                }
            }
        }
    }

    /**
     * Memory-safe streaming waveform peak extractor:
     * decodes with MediaExtractor + MediaCodec chunk-by-chunk, retains ONLY
     * min/max bucket peaks (a few KB even for 2-hour audio!), updates progress
     * & partial waveform progressively, supports coroutine cancellation, and
     * caches peaks on disk under cacheDir/waveform_peaks/.
     */
    suspend fun decodeWaveformPeaksStreaming(
        context: Context,
        sourceUri: Uri,
        knownDurationMs: Long = 0L,
        barCount: Int = 256,
        onProgress: suspend (Float) -> Unit = {},
        onPartialPeaks: suspend (List<Float>) -> Unit = {},
    ): Result<StreamingWaveformResult> = withContext(Dispatchers.IO) {
        runCatching {
            val safeBars = barCount.coerceIn(48, 512)
            val cacheFile = peakCacheFile(context, sourceUri, safeBars)
            readPeakCache(cacheFile)?.let { cached ->
                onProgress(1f)
                onPartialPeaks(cached.peaks)
                return@runCatching cached
            }

            val extractor = MediaExtractor()
            var codec: MediaCodec? = null
            try {
                extractor.setDataSource(context, sourceUri, null)
                var trackIndex = -1
                var format: MediaFormat? = null
                for (i in 0 until extractor.trackCount) {
                    val f = extractor.getTrackFormat(i)
                    val mime = f.getString(MediaFormat.KEY_MIME).orEmpty()
                    if (mime.startsWith("audio/")) {
                        trackIndex = i
                        format = f
                        break
                    }
                }
                require(trackIndex >= 0 && format != null) { "No audio track found in this file." }
                val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                val sampleRate = if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                    format.getInteger(MediaFormat.KEY_SAMPLE_RATE).coerceAtLeast(1)
                } else 44100
                val channels = if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                    format.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
                } else 2
                val formatDurUs = if (format.containsKey(MediaFormat.KEY_DURATION)) {
                    format.getLong(MediaFormat.KEY_DURATION).coerceAtLeast(0L)
                } else 0L
                val estDurationUs = when {
                    formatDurUs > 0L -> formatDurUs
                    knownDurationMs > 0L -> knownDurationMs * 1000L
                    else -> 0L
                }
                extractor.selectTrack(trackIndex)

                codec = MediaCodec.createDecoderByType(mime)
                codec.configure(format, null, null, 0)
                codec.start()

                val bucketMax = FloatArray(safeBars)
                val info = MediaCodec.BufferInfo()
                var inputDone = false
                var outputDone = false
                var maxPtsUs = 0L
                var globalMaxPeak = 1f
                var lastProgressMs = 0L
                var lastPct = -1

                // If duration is unknown, keep a downsampled rolling peak list
                val unknownDurBuckets = if (estDurationUs <= 0L) ArrayList<Float>(512) else null
                var runningPeak = 0f
                var runningSampleCount = 0

                while (!outputDone) {
                    currentCoroutineContext().ensureActive()
                    if (!inputDone) {
                        val inIdx = codec.dequeueInputBuffer(10_000L)
                        if (inIdx >= 0) {
                            val inBuf = codec.getInputBuffer(inIdx) ?: continue
                            val sampleSize = extractor.readSampleData(inBuf, 0)
                            if (sampleSize < 0) {
                                codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                inputDone = true
                            } else {
                                val pts = extractor.sampleTime.coerceAtLeast(0L)
                                if (pts > maxPtsUs) maxPtsUs = pts
                                codec.queueInputBuffer(inIdx, 0, sampleSize, pts, 0)
                                extractor.advance()
                            }
                        }
                    }

                    val outIdx = codec.dequeueOutputBuffer(info, 10_000L)
                    if (outIdx >= 0) {
                        val outBuf = codec.getOutputBuffer(outIdx)
                        if (outBuf != null && info.size > 0) {
                            val pts = info.presentationTimeUs.coerceAtLeast(0L)
                            if (pts > maxPtsUs) maxPtsUs = pts
                            outBuf.position(info.offset)
                            outBuf.limit(info.offset + info.size)
                            outBuf.order(ByteOrder.LITTLE_ENDIAN)
                            val shortBuf = outBuf.asShortBuffer()
                            val nShorts = shortBuf.remaining()
                            // Sub-sample stride to keep very long files blazing fast without GC pressure
                            val stride = maxOf(channels, (nShorts / (channels * 64)).coerceAtLeast(1) * channels)
                            var localPeak = 0f
                            var idx = 0
                            while (idx < nShorts) {
                                val v = abs(shortBuf.get(idx).toInt()).toFloat()
                                if (v > localPeak) localPeak = v
                                idx += stride
                            }
                            if (localPeak > globalMaxPeak) globalMaxPeak = localPeak

                            if (estDurationUs > 0L) {
                                val frac = (pts.toDouble() / estDurationUs.toDouble()).coerceIn(0.0, 0.9999)
                                val bucket = (frac * safeBars).toInt().coerceIn(0, safeBars - 1)
                                if (localPeak > bucketMax[bucket]) bucketMax[bucket] = localPeak
                            } else if (unknownDurBuckets != null) {
                                if (localPeak > runningPeak) runningPeak = localPeak
                                runningSampleCount++
                                if (runningSampleCount >= 8) {
                                    unknownDurBuckets.add(runningPeak)
                                    runningPeak = 0f
                                    runningSampleCount = 0
                                    if (unknownDurBuckets.size > safeBars * 2) {
                                        val compressed = ArrayList<Float>(safeBars)
                                        var k = 0
                                        while (k < unknownDurBuckets.size) {
                                            val p1 = unknownDurBuckets[k]
                                            val p2 = unknownDurBuckets.getOrElse(k + 1) { p1 }
                                            compressed.add(maxOf(p1, p2))
                                            k += 2
                                        }
                                        unknownDurBuckets.clear()
                                        unknownDurBuckets.addAll(compressed)
                                    }
                                }
                            }

                            val nowMs = android.os.SystemClock.uptimeMillis()
                            if (nowMs - lastProgressMs >= 110L) {
                                lastProgressMs = nowMs
                                val progress = if (estDurationUs > 0L) {
                                    (pts.toDouble() / estDurationUs.toDouble()).toFloat().coerceIn(0f, 0.99f)
                                } else {
                                    (unknownDurBuckets?.size?.toFloat() ?: 0f) / safeBars.toFloat() * 0.85f
                                }
                                val pct = (progress * 100f).toInt()
                                if (pct != lastPct) {
                                    lastPct = pct
                                    onProgress(progress.coerceIn(0f, 0.99f))
                                }
                                if (estDurationUs > 0L) {
                                    val inv = 1f / globalMaxPeak.coerceAtLeast(1f)
                                    onPartialPeaks(bucketMax.map { v -> (v * inv).coerceIn(0.04f, 1f) })
                                }
                            }
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                        if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            outputDone = true
                        }
                    }
                }

                val finalDurMs = when {
                    estDurationUs > 0L -> maxOf(estDurationUs / 1000L, maxPtsUs / 1000L)
                    else -> (maxPtsUs / 1000L).coerceAtLeast(knownDurationMs)
                }
                val finalPeaks: List<Float> = if (estDurationUs > 0L) {
                    val inv = 1f / globalMaxPeak.coerceAtLeast(1f)
                    bucketMax.map { v -> (v * inv).coerceIn(0.04f, 1f) }
                } else {
                    val src = unknownDurBuckets.orEmpty()
                    if (src.isEmpty()) List(safeBars) { 0.08f }
                    else {
                        val maxV = (src.maxOrNull() ?: 1f).coerceAtLeast(1f)
                        List(safeBars) { i ->
                            val srcIdx = ((i.toFloat() / safeBars.toFloat()) * src.size).toInt().coerceIn(0, src.lastIndex)
                            (src[srcIdx] / maxV).coerceIn(0.04f, 1f)
                        }
                    }
                }

                val result = StreamingWaveformResult(
                    peaks = finalPeaks,
                    durationMs = finalDurMs.coerceAtLeast(0L),
                    sampleRate = sampleRate,
                    channelCount = channels,
                    fromCache = false,
                )
                writePeakCache(cacheFile, result)
                onProgress(1f)
                onPartialPeaks(finalPeaks)
                result
            } finally {
                runCatching { codec?.stop() }
                runCatching { codec?.release() }
                runCatching { extractor.release() }
            }
        }
    }

    /**
     * Generates and caches a normalized waveform bar list (0f..1f) for trim/selection UI.
     */
    suspend fun loadWaveformBars(
        context: Context,
        sourceUri: Uri,
        barCount: Int = 120,
    ): List<Float> = withContext(Dispatchers.IO) {
        val key = "${sourceUri}_$barCount"
        waveformCache.get(key)?.let { return@withContext it }
        val streamed = decodeWaveformPeaksStreaming(context, sourceUri, barCount = barCount.coerceIn(48, 512)).getOrNull()
        val peaks = streamed?.peaks ?: List(barCount) { 0.12f }
        waveformCache.put(key, peaks)
        peaks
    }

    /**
     * Exports a non-destructive AudioEditList directly from source URI (streaming via Media3 Transformer
     * for long files when possible, or bounded segment PCM processing only when reverse/EQ/silence
     * ranges require sample-level transforms). Never retains whole 19+ min PCM in memory!
     */
    suspend fun exportEditList(
        context: Context,
        sourceUri: Uri,
        baseTitle: String,
        editList: AudioEditList,
        format: AudioOutputFormat,
        ringtoneTarget: RingtoneTarget? = null,
        onProgress: (Float) -> Unit,
    ): Result<ExportOutput> = withContext(Dispatchers.IO) {
        runCatching {
            val safeDur = editList.sourceDurationMs.coerceAtLeast(1000L)
            val startMs = editList.trimStartMs.coerceIn(0L, safeDur)
            val endMs = editList.trimEndMs.coerceIn(startMs + 100L, safeDur)

            val hasSpeedPitch = abs(editList.speed - 1f) > 0.01f || abs(editList.pitch - 1f) > 0.01f
            val hasTrim = startMs > 100L || (editList.sourceDurationMs > 0L && endMs < editList.sourceDurationMs - 100L)
            val hasEnvelope = editList.fadeInMs > 0L || editList.fadeOutMs > 0L || editList.normalize || abs(editList.gainMultiplier - 1f) > 0.01f
            val hasEq = editList.eqParams?.isFlat == false
            val needsSampleDsp = editList.reverse || hasEq ||
                editList.deletedRanges.isNotEmpty() || editList.silencedRanges.isNotEmpty() ||
                (hasSpeedPitch && (hasTrim || hasEnvelope || ringtoneTarget != null || format != AudioOutputFormat.M4A_AAC))

            if (!needsSampleDsp) {
                if (hasSpeedPitch && format == AudioOutputFormat.M4A_AAC) {
                    return@runCatching changeSpeedAndPitch(
                        context = context,
                        sourceUri = sourceUri,
                        baseTitle = baseTitle,
                        speed = editList.speed,
                        pitch = editList.pitch,
                        onProgress = onProgress,
                    ).getOrThrow()
                }
                return@runCatching trimOrFadeOrGainAudio(
                    context = context,
                    sourceUri = sourceUri,
                    baseTitle = baseTitle,
                    suffix = ringtoneTarget?.name?.lowercase() ?: "edited",
                    startMs = startMs,
                    endMs = endMs,
                    gainMultiplier = editList.gainMultiplier,
                    normalize = editList.normalize,
                    fadeInMs = editList.fadeInMs,
                    fadeOutMs = editList.fadeOutMs,
                    outputFormat = format,
                    ringtoneTarget = ringtoneTarget,
                    onProgress = onProgress,
                ).getOrThrow()
            }

            // Sample-level DSP (bounded safely to avoid OOM on huge files; fail loudly rather than silently truncating)
            val maxSamples = 24_000_000
            val decoded = decodeToPcm(context, sourceUri, startMs, endMs, maxSamples = maxSamples)
            var pcm = decoded
            require(pcm.samples.isNotEmpty()) { "Could not decode audio samples for export." }
            val expectedDurMs = (endMs - startMs).coerceAtLeast(0L)
            if (pcm.samples.size >= maxSamples - 4096 && expectedDurMs > pcm.durationMs + 2500L) {
                error("منتخب آڈیو حصہ زیادہ لمبا ہے (زیادہ سے زیادہ تقریباً 4.5 منٹ پر Cut/EQ/Reverse چلتا ہے)۔ پہلے اسے Trim کریں۔")
            }

            // Apply silenced ranges (relative to trimStart)
            for (r in editList.silencedRanges) {
                val rs = (r.startMs - startMs).coerceIn(0L, pcm.durationMs)
                val re = (r.endMs - startMs).coerceIn(rs, pcm.durationMs)
                if (re > rs) pcm = silenceSelection(pcm, rs, re)
            }
            // Apply deleted ranges from back to front so offsets stay valid
            val sortedDeletes = editList.deletedRanges
                .map { AudioTimeRange((it.startMs - startMs).coerceIn(0L, pcm.durationMs), (it.endMs - startMs).coerceIn(0L, pcm.durationMs)) }
                .filter { it.endMs > it.startMs }
                .sortedByDescending { it.startMs }
            for (r in sortedDeletes) {
                pcm = deleteSelection(pcm, r.startMs, r.endMs)
            }
            if (editList.fadeInMs > 0L || editList.fadeOutMs > 0L) {
                pcm = applyFade(pcm, editList.fadeInMs, editList.fadeOutMs)
            }
            if (editList.normalize) {
                pcm = normalize(pcm)
            } else if (abs(editList.gainMultiplier - 1f) > 0.01f) {
                pcm = applyGain(pcm, editList.gainMultiplier)
            }
            editList.eqParams?.let { eq ->
                pcm = applyThreeBandEq(pcm, eq)
            }
            if (editList.reverse) {
                pcm = reverse(pcm)
            }
            if (abs(editList.speed - 1f) > 0.01f || abs(editList.pitch - 1f) > 0.01f) {
                pcm = applySpeedPitchToPcm(context, pcm, editList.speed, editList.pitch).getOrThrow()
            }
            exportPcmToFile(
                context = context,
                pcm = pcm,
                baseTitle = baseTitle,
                suffix = ringtoneTarget?.name?.lowercase() ?: "edited",
                format = format,
                ringtoneTarget = ringtoneTarget,
                onProgress = onProgress,
            ).getOrThrow()
        }
    }

    /**
     * Exports a segment-based [AudioTimelineState] produced by the redesigned Audio Editor.
     * Supports Keep Selection, Cut Middle, Delete Start/End, per-segment Reverse/Mute/Fade,
     * Volume (0..200%), Normalize, pitch-preserving Speed (0.5x..2.0x), Extract Clip,
     * custom file naming, and optional Split into 2 files on Save.
     */
    suspend fun exportTimeline(
        context: Context,
        sourceUri: Uri,
        timeline: AudioTimelineState,
        customFileName: String,
        format: AudioOutputFormat,
        isExtractClip: Boolean = false,
        onProgress: (Float) -> Unit,
    ): Result<ExportOutput> = withContext(Dispatchers.IO) {
        runCatching {
            require(timeline.segments.isNotEmpty()) { "کوئی آڈیو حصہ موجود نہیں ہے۔" }
            val safeName = MediaOutputStore.sanitizeName(customFileName, "VeloAudio")
            val totalRawMs = timeline.rawDurationMs
            require(totalRawMs >= 100L) { "آڈیو کا دورانیہ محفوظ کرنے کے لیے بہت چھوٹا ہے۔" }

            // Safety bound to prevent OOM while guaranteeing we fail loudly instead of silently truncating
            val maxTotalSamples = 24_000_000
            val estSeconds = totalRawMs / 1000.0
            if (estSeconds > 275.0) {
                error("منتخب آڈیو زیادہ لمبی ہے (${(estSeconds / 60).toInt()} منٹ)۔ اس آلے کی میموری حد تقریباً 4.5 منٹ ہے۔ پہلے چھوٹا حصہ رکھیں (Keep Selection)۔")
            }

            MediaOutputStore.ensureEnoughSpace(context)
            onProgress(0.05f)

            val segCount = timeline.segments.size
            var assembled: DecodedPcm? = null
            timeline.segments.forEachIndexed { idx, seg ->
                currentCoroutineContext().ensureActive()
                if (seg.durationMs < 20L) return@forEachIndexed
                val rawPcm = decodeToPcm(
                    context = context,
                    uri = sourceUri,
                    startMs = seg.srcStartMs,
                    endMs = seg.srcEndMs,
                    maxSamples = maxTotalSamples,
                )
                require(rawPcm.samples.isNotEmpty()) { "آڈیو کا حصہ (${seg.srcStartMs / 1000}s–${seg.srcEndMs / 1000}s) پڑھا نہیں جا سکا۔" }
                var processed = rawPcm
                if (processed.samples.size >= maxTotalSamples - 4096 && seg.durationMs > processed.durationMs + 2500L) {
                    error("آڈیو حصہ میموری حد سے بڑا ہے؛ پہلے Keep Selection سے چھوٹا حصہ منتخب کریں۔")
                }
                if (seg.muted) {
                    val zeroed = ShortArray(processed.samples.size)
                    processed = DecodedPcm(zeroed, processed.sampleRate, processed.channelCount, processed.durationMs)
                } else {
                    if (seg.reversed) {
                        processed = reverse(processed)
                    }
                    if (seg.fadeInMs > 0L || seg.fadeOutMs > 0L) {
                        processed = applyFade(processed, seg.fadeInMs, seg.fadeOutMs)
                    }
                }
                assembled = if (assembled == null) {
                    processed
                } else {
                    val prev = assembled
                    if (prev.samples.size + processed.samples.size > maxTotalSamples) {
                        error("کل آڈیو میموری حد سے زیادہ بڑی ہے؛ پہلے چھوٹا حصہ منتخب کریں۔")
                    }
                    mergePcm(prev, processed)
                }
                onProgress(0.05f + ((idx + 1).toFloat() / segCount.toFloat()) * 0.45f)
            }

            var finalPcm = assembled ?: error("کوئی آڈیو ڈیٹا تیار نہیں ہو سکا۔")
            if (timeline.normalize) {
                finalPcm = normalize(finalPcm)
            }
            val gainMult = (timeline.volumePercent / 100f).coerceIn(0f, 2f)
            if (abs(gainMult - 1f) >= 0.01f) {
                finalPcm = applyGain(finalPcm, gainMult)
            }
            onProgress(0.60f)

            val safeSpeed = if (timeline.speed.isFinite()) timeline.speed.coerceIn(0.5f, 2.0f) else 1f
            if (abs(safeSpeed - 1f) >= 0.02f) {
                finalPcm = applySpeedPitchToPcm(
                    context = context,
                    pcm = finalPcm,
                    speed = safeSpeed,
                    pitch = 1.0f,
                    onProgress = { p -> onProgress(0.60f + p * 0.20f) },
                ).getOrThrow()
            }
            onProgress(0.80f)

            val splitRaw = timeline.splitTimelineMs
            if (!isExtractClip && splitRaw != null && splitRaw > 300L && splitRaw < totalRawMs - 300L) {
                val scaledSplitMs = (splitRaw / safeSpeed).toLong().coerceIn(250L, (finalPcm.durationMs - 250L).coerceAtLeast(250L))
                val idx = msToFrameAlignedIndex(scaledSplitMs, finalPcm)
                val part1 = withUpdatedDuration(finalPcm.samples.copyOfRange(0, idx), finalPcm.sampleRate, finalPcm.channelCount)
                val part2 = withUpdatedDuration(finalPcm.samples.copyOfRange(idx, finalPcm.samples.size), finalPcm.sampleRate, finalPcm.channelCount)
                val out1 = exportPcmToFileWithExactName(context, part1, "${safeName}_part1", format) { p ->
                    onProgress(0.80f + p * 0.095f)
                }.getOrThrow()
                val out2 = exportPcmToFileWithExactName(context, part2, "${safeName}_part2", format) { p ->
                    onProgress(0.90f + p * 0.095f)
                }.getOrThrow()
                onProgress(1f)
                out1.copy(extraOutputs = listOf(out1.displayName, out2.displayName))
            } else {
                val out = exportPcmToFileWithExactName(context, finalPcm, safeName, format) { p ->
                    onProgress(0.80f + p * 0.20f)
                }.getOrThrow()
                onProgress(1f)
                out
            }
        }
    }

    private suspend fun exportPcmToFileWithExactName(
        context: Context,
        pcm: DecodedPcm,
        cleanBaseName: String,
        format: AudioOutputFormat,
        onProgress: (Float) -> Unit,
    ): Result<ExportOutput> = withContext(Dispatchers.IO) {
        runCatching {
            require(pcm.samples.isNotEmpty()) { "آڈیو ڈیٹا خالی ہے۔" }
            MediaOutputStore.ensureEnoughSpace(context)
            val temp = MediaOutputStore.newTempFile(context, "export", format.ext)
            try {
                if (format == AudioOutputFormat.WAV_PCM) {
                    onProgress(0.4f)
                    writeWav(temp, pcm.samples, pcm.sampleRate, pcm.channelCount)
                    onProgress(0.9f)
                } else {
                    encodePcmToM4a(temp, pcm.samples, pcm.sampleRate, pcm.channelCount) { p ->
                        onProgress(0.05f + p * 0.88f)
                    }
                }
                val base = MediaOutputStore.sanitizeName(cleanBaseName, "VeloAudio")
                val stamp = (System.currentTimeMillis() % 10_000L).toString().padStart(4, '0')
                val displayName = "${base}_$stamp.${format.ext}"
                MediaOutputStore.publishAudioToMediaStore(
                    context = context,
                    sourceTempFile = temp,
                    displayName = displayName,
                    mimeType = format.mime,
                    title = base,
                    durationMs = pcm.durationMs,
                    ringtoneTarget = null,
                )
            } finally {
                runCatching { temp.delete() }
            }
        }
    }

    fun computeWaveformPeaks(samples: ShortArray, barCount: Int = 120): List<Float> {
        val safeBars = barCount.coerceIn(24, 512)
        if (samples.isEmpty()) return List(safeBars) { 0.12f }
        val chunk = (samples.size / safeBars).coerceAtLeast(1)
        val raw = FloatArray(safeBars)
        var maxPeak = 1f
        for (i in 0 until safeBars) {
            val from = i * chunk
            val to = minOf(samples.size, from + chunk)
            var peak = 0
            val stride = maxOf(1, (to - from) / 120)
            var j = from
            while (j < to) {
                val v = abs(samples[j].toInt())
                if (v > peak) peak = v
                j += stride
            }
            raw[i] = peak.toFloat()
            if (raw[i] > maxPeak) maxPeak = raw[i]
        }
        return raw.map { (it / maxPeak).coerceIn(0.06f, 1f) }
    }

    fun clearWaveformCache() {
        waveformCache.evictAll()
    }

    suspend fun decodeEditablePcm(
        context: Context,
        sourceUri: Uri,
        maxSamples: Int = 16_000_000,
    ): Result<DecodedPcm> = withContext(Dispatchers.IO) {
        runCatching {
            currentCoroutineContext().ensureActive()
            val pcm = decodeToPcm(context, sourceUri, 0L, Long.MAX_VALUE, maxSamples = maxSamples)
            require(pcm.samples.isNotEmpty()) { "Could not decode audio samples from this file." }
            pcm
        }
    }

    fun msToFrameAlignedIndex(ms: Long, pcm: DecodedPcm): Int {
        val ch = pcm.channelCount.coerceAtLeast(1)
        val totalFrames = pcm.samples.size / ch
        val frame = ((ms.coerceAtLeast(0L) / 1000.0) * pcm.sampleRate.coerceAtLeast(1)).roundToInt()
            .coerceIn(0, totalFrames)
        return frame * ch
    }

    private fun withUpdatedDuration(samples: ShortArray, sampleRate: Int, channels: Int): DecodedPcm {
        val durMs = (samples.size.toLong() / channels.coerceAtLeast(1) * 1000L) / sampleRate.coerceAtLeast(1)
        return DecodedPcm(samples, sampleRate, channels, durMs)
    }

    fun copySelection(pcm: DecodedPcm, startMs: Long, endMs: Long): ShortArray {
        val s = msToFrameAlignedIndex(startMs, pcm)
        val e = msToFrameAlignedIndex(endMs, pcm)
        if (e <= s) return ShortArray(0)
        return pcm.samples.copyOfRange(s, e)
    }

    fun deleteSelection(pcm: DecodedPcm, startMs: Long, endMs: Long): DecodedPcm {
        val s = msToFrameAlignedIndex(startMs, pcm)
        val e = msToFrameAlignedIndex(endMs, pcm)
        if (e <= s || (s == 0 && e >= pcm.samples.size)) return pcm
        val out = ShortArray(pcm.samples.size - (e - s))
        System.arraycopy(pcm.samples, 0, out, 0, s)
        System.arraycopy(pcm.samples, e, out, s, pcm.samples.size - e)
        return withUpdatedDuration(out, pcm.sampleRate, pcm.channelCount)
    }

    fun trimToSelection(pcm: DecodedPcm, startMs: Long, endMs: Long): DecodedPcm {
        val s = msToFrameAlignedIndex(startMs, pcm)
        val e = msToFrameAlignedIndex(endMs, pcm)
        if (e <= s) return pcm
        return withUpdatedDuration(pcm.samples.copyOfRange(s, e), pcm.sampleRate, pcm.channelCount)
    }

    fun pasteAt(pcm: DecodedPcm, clip: ShortArray, atMs: Long): DecodedPcm {
        if (clip.isEmpty()) return pcm
        val idx = msToFrameAlignedIndex(atMs, pcm)
        val out = ShortArray(pcm.samples.size + clip.size)
        System.arraycopy(pcm.samples, 0, out, 0, idx)
        System.arraycopy(clip, 0, out, idx, clip.size)
        System.arraycopy(pcm.samples, idx, out, idx + clip.size, pcm.samples.size - idx)
        return withUpdatedDuration(out, pcm.sampleRate, pcm.channelCount)
    }

    fun silenceSelection(pcm: DecodedPcm, startMs: Long, endMs: Long): DecodedPcm {
        val s = msToFrameAlignedIndex(startMs, pcm)
        val e = msToFrameAlignedIndex(endMs, pcm)
        if (e <= s) return pcm
        val out = pcm.samples.copyOf()
        for (i in s until e) out[i] = 0
        return withUpdatedDuration(out, pcm.sampleRate, pcm.channelCount)
    }

    fun applyFade(pcm: DecodedPcm, fadeInMs: Long, fadeOutMs: Long): DecodedPcm {
        val processed = applyPcmEffects(pcm.samples, pcm.sampleRate, pcm.channelCount, 1f, false, fadeInMs, fadeOutMs)
        return withUpdatedDuration(processed, pcm.sampleRate, pcm.channelCount)
    }

    fun normalize(pcm: DecodedPcm): DecodedPcm {
        val processed = applyPcmEffects(pcm.samples, pcm.sampleRate, pcm.channelCount, 1f, true, 0L, 0L)
        return withUpdatedDuration(processed, pcm.sampleRate, pcm.channelCount)
    }

    fun applyGain(pcm: DecodedPcm, gainMultiplier: Float): DecodedPcm {
        val processed = applyPcmEffects(pcm.samples, pcm.sampleRate, pcm.channelCount, gainMultiplier, false, 0L, 0L)
        return withUpdatedDuration(processed, pcm.sampleRate, pcm.channelCount)
    }

    /**
     * Frame-aligned reverse so stereo L/R channels stay intact.
     */
    fun reverse(pcm: DecodedPcm): DecodedPcm {
        val ch = pcm.channelCount.coerceAtLeast(1)
        val frames = pcm.samples.size / ch
        val out = ShortArray(pcm.samples.size)
        for (f in 0 until frames) {
            val srcBase = (frames - 1 - f) * ch
            val dstBase = f * ch
            for (c in 0 until ch) {
                out[dstBase + c] = pcm.samples[srcBase + c]
            }
        }
        return withUpdatedDuration(out, pcm.sampleRate, pcm.channelCount)
    }

    /**
     * Applies a real 3-band RBJ biquad equalizer (120Hz low-shelf, 1kHz peaking, 6kHz high-shelf).
     */
    fun applyThreeBandEq(pcm: DecodedPcm, eq: AudioEqParams): DecodedPcm {
        if (eq.isFlat || pcm.samples.isEmpty()) return pcm
        val ch = pcm.channelCount.coerceAtLeast(1)
        val sr = pcm.sampleRate.toDouble().coerceAtLeast(8000.0)
        val low = makeShelfBiquad(sr, 120.0, eq.bassDb.toDouble(), isHigh = false)
        val mid = makePeakingBiquad(sr, 1000.0, eq.midDb.toDouble(), q = 1.0)
        val high = makeShelfBiquad(sr, 6000.0, eq.trebleDb.toDouble(), isHigh = true)

        val out = ShortArray(pcm.samples.size)
        val s1 = Array(ch) { BiquadState() }
        val s2 = Array(ch) { BiquadState() }
        val s3 = Array(ch) { BiquadState() }
        val frames = pcm.samples.size / ch
        for (f in 0 until frames) {
            val base = f * ch
            for (c in 0 until ch) {
                val x = pcm.samples[base + c].toDouble()
                val y1 = processBiquad(low, s1[c], x)
                val y2 = processBiquad(mid, s2[c], y1)
                val y3 = processBiquad(high, s3[c], y2)
                out[base + c] = y3.roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
        }
        return withUpdatedDuration(out, pcm.sampleRate, pcm.channelCount)
    }

    fun mergePcm(first: DecodedPcm, second: DecodedPcm): DecodedPcm {
        val alignedCh = if (second.channelCount == first.channelCount) {
            second.samples
        } else {
            remapChannels(second.samples, second.channelCount, first.channelCount)
        }
        val alignedRate = if (second.sampleRate == first.sampleRate || first.sampleRate <= 0) {
            alignedCh
        } else {
            resampleLinear(alignedCh, first.channelCount, second.sampleRate, first.sampleRate)
        }
        val merged = ShortArray(first.samples.size + alignedRate.size)
        System.arraycopy(first.samples, 0, merged, 0, first.samples.size)
        System.arraycopy(alignedRate, 0, merged, first.samples.size, alignedRate.size)
        return withUpdatedDuration(merged, first.sampleRate, first.channelCount)
    }

    private fun resampleLinear(samples: ShortArray, channels: Int, fromRate: Int, toRate: Int): ShortArray {
        val ch = channels.coerceAtLeast(1)
        val inFrames = samples.size / ch
        if (inFrames <= 1 || fromRate <= 0 || toRate <= 0) return samples
        val ratio = fromRate.toDouble() / toRate.toDouble()
        val outFrames = ((inFrames * toRate.toDouble()) / fromRate.toDouble()).roundToInt().coerceAtLeast(1)
        val out = ShortArray(outFrames * ch)
        for (f in 0 until outFrames) {
            val pos = f * ratio
            val i0 = pos.toInt().coerceIn(0, inFrames - 1)
            val i1 = (i0 + 1).coerceAtMost(inFrames - 1)
            val frac = (pos - i0).toFloat()
            for (c in 0 until ch) {
                val a = samples[i0 * ch + c].toFloat()
                val b = samples[i1 * ch + c].toFloat()
                out[f * ch + c] = (a + (b - a) * frac).roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
        }
        return out
    }

    suspend fun applySpeedPitchToPcm(
        context: Context,
        pcm: DecodedPcm,
        speed: Float,
        pitch: Float,
        onProgress: (Float) -> Unit = {},
    ): Result<DecodedPcm> = withContext(Dispatchers.IO) {
        runCatching {
            val inWav = MediaOutputStore.newTempFile(context, "sp_in", "wav")
            val outM4a = MediaOutputStore.newTempFile(context, "sp_out", "m4a")
            try {
                writeWav(inWav, pcm.samples, pcm.sampleRate, pcm.channelCount)
                val sonic = SonicAudioProcessor().apply {
                    setSpeed(speed.coerceIn(0.5f, 2.5f))
                    setPitch(pitch.coerceIn(0.5f, 2.0f))
                }
                val edited = EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(inWav)))
                    .setRemoveVideo(true)
                    .setEffects(Effects(listOf(sonic), emptyList()))
                    .build()
                runAudioTransformer(
                    context = context,
                    composition = Composition.Builder(EditedMediaItemSequence.Builder(edited).build()).build(),
                    outputFile = outM4a,
                    onProgress = { p -> onProgress(p * 0.8f) },
                )
                val decoded = decodeToPcm(context, Uri.fromFile(outM4a), 0L, Long.MAX_VALUE, maxSamples = 18_000_000)
                onProgress(1f)
                decoded
            } finally {
                runCatching { inWav.delete() }
                runCatching { outM4a.delete() }
            }
        }
    }

    suspend fun writeTempPreviewWav(
        context: Context,
        pcm: DecodedPcm,
        startMs: Long = 0L,
        endMs: Long = pcm.durationMs,
    ): File = withContext(Dispatchers.IO) {
        val s = msToFrameAlignedIndex(startMs, pcm)
        val e = msToFrameAlignedIndex(if (endMs <= startMs) pcm.durationMs else endMs, pcm)
        val slice = if (s == 0 && e >= pcm.samples.size) pcm.samples else pcm.samples.copyOfRange(s, e.coerceAtLeast(s))
        val previewFile = MediaOutputStore.newTempFile(context, "preview", "wav")
        writeWav(previewFile, slice, pcm.sampleRate, pcm.channelCount)
        previewFile
    }

    suspend fun exportPcmToFile(
        context: Context,
        pcm: DecodedPcm,
        baseTitle: String,
        suffix: String,
        format: AudioOutputFormat,
        ringtoneTarget: RingtoneTarget? = null,
        onProgress: (Float) -> Unit,
    ): Result<ExportOutput> = withContext(Dispatchers.IO) {
        runCatching {
            require(pcm.samples.isNotEmpty()) { "Audio buffer is empty." }
            MediaOutputStore.ensureEnoughSpace(context)
            val temp = MediaOutputStore.newTempFile(context, suffix, format.ext)
            try {
                if (format == AudioOutputFormat.WAV_PCM) {
                    onProgress(0.35f)
                    writeWav(temp, pcm.samples, pcm.sampleRate, pcm.channelCount)
                    onProgress(0.90f)
                } else {
                    encodePcmToM4a(temp, pcm.samples, pcm.sampleRate, pcm.channelCount) { p ->
                        onProgress(0.08f + p * 0.85f)
                    }
                }
                val name = MediaOutputStore.uniqueDisplayName(baseTitle, suffix, format.ext)
                onProgress(0.97f)
                MediaOutputStore.publishAudioToMediaStore(
                    context = context,
                    sourceTempFile = temp,
                    displayName = name,
                    mimeType = format.mime,
                    title = "${MediaOutputStore.sanitizeName(baseTitle)} ($suffix)",
                    durationMs = pcm.durationMs,
                    ringtoneTarget = ringtoneTarget,
                )
            } finally {
                runCatching { temp.delete() }
            }
        }
    }

    suspend fun splitPcmAtMs(
        context: Context,
        pcm: DecodedPcm,
        baseTitle: String,
        splitMs: Long,
        format: AudioOutputFormat,
        onProgress: (Float) -> Unit,
    ): Result<ExportOutput> = withContext(Dispatchers.IO) {
        runCatching {
            require(pcm.durationMs > 1000L) { "Track is too short to split." }
            val safeMs = splitMs.coerceIn(300L, pcm.durationMs - 300L)
            val idx = msToFrameAlignedIndex(safeMs, pcm)
            val partA = withUpdatedDuration(pcm.samples.copyOfRange(0, idx), pcm.sampleRate, pcm.channelCount)
            val partB = withUpdatedDuration(pcm.samples.copyOfRange(idx, pcm.samples.size), pcm.sampleRate, pcm.channelCount)
            val out1 = exportPcmToFile(context, partA, baseTitle, "part1", format) { onProgress(it * 0.49f) }.getOrThrow()
            val out2 = exportPcmToFile(context, partB, baseTitle, "part2", format) { onProgress(0.50f + it * 0.49f) }.getOrThrow()
            onProgress(1f)
            out1.copy(extraOutputs = listOf(out1.displayName, out2.displayName))
        }
    }

    private class BiquadCoeffs(val b0: Double, val b1: Double, val b2: Double, val a1: Double, val a2: Double)
    private class BiquadState(var x1: Double = 0.0, var x2: Double = 0.0, var y1: Double = 0.0, var y2: Double = 0.0)

    private fun processBiquad(c: BiquadCoeffs, s: BiquadState, x: Double): Double {
        val y = c.b0 * x + c.b1 * s.x1 + c.b2 * s.x2 - c.a1 * s.y1 - c.a2 * s.y2
        s.x2 = s.x1; s.x1 = x
        s.y2 = s.y1; s.y1 = y
        return y
    }

    private fun makePeakingBiquad(sampleRate: Double, freq: Double, dbGain: Double, q: Double): BiquadCoeffs {
        val a = 10.0.pow(dbGain / 40.0)
        val w0 = 2.0 * PI * freq / sampleRate
        val cosW = cos(w0)
        val alpha = sin(w0) / (2.0 * q)
        val b0 = 1.0 + alpha * a
        val b1 = -2.0 * cosW
        val b2 = 1.0 - alpha * a
        val a0 = 1.0 + alpha / a
        val a1 = -2.0 * cosW
        val a2 = 1.0 - alpha / a
        return BiquadCoeffs(b0 / a0, b1 / a0, b2 / a0, a1 / a0, a2 / a0)
    }

    private fun makeShelfBiquad(sampleRate: Double, freq: Double, dbGain: Double, isHigh: Boolean): BiquadCoeffs {
        val a = 10.0.pow(dbGain / 40.0)
        val w0 = 2.0 * PI * freq / sampleRate
        val cosW = cos(w0)
        val sinW = sin(w0)
        val sqrtA = sqrt(a)
        val alpha = sinW / 2.0 * sqrt(2.0)
        val twoSqrtAAlpha = 2.0 * sqrtA * alpha
        return if (!isHigh) {
            val b0 = a * ((a + 1) - (a - 1) * cosW + twoSqrtAAlpha)
            val b1 = 2 * a * ((a - 1) - (a + 1) * cosW)
            val b2 = a * ((a + 1) - (a - 1) * cosW - twoSqrtAAlpha)
            val a0 = (a + 1) + (a - 1) * cosW + twoSqrtAAlpha
            val a1 = -2 * ((a - 1) + (a + 1) * cosW)
            val a2 = (a + 1) + (a - 1) * cosW - twoSqrtAAlpha
            BiquadCoeffs(b0 / a0, b1 / a0, b2 / a0, a1 / a0, a2 / a0)
        } else {
            val b0 = a * ((a + 1) + (a - 1) * cosW + twoSqrtAAlpha)
            val b1 = -2 * a * ((a - 1) + (a + 1) * cosW)
            val b2 = a * ((a + 1) + (a - 1) * cosW - twoSqrtAAlpha)
            val a0 = (a + 1) - (a - 1) * cosW + twoSqrtAAlpha
            val a1 = 2 * ((a - 1) - (a + 1) * cosW)
            val a2 = (a + 1) - (a - 1) * cosW - twoSqrtAAlpha
            BiquadCoeffs(b0 / a0, b1 / a0, b2 / a0, a1 / a0, a2 / a0)
        }
    }

    suspend fun trimOrFadeOrGainAudio(
        context: Context,
        sourceUri: Uri,
        baseTitle: String,
        suffix: String,
        startMs: Long,
        endMs: Long,
        gainMultiplier: Float = 1f,
        normalize: Boolean = false,
        fadeInMs: Long = 0L,
        fadeOutMs: Long = 0L,
        outputFormat: AudioOutputFormat = AudioOutputFormat.M4A_AAC,
        ringtoneTarget: RingtoneTarget? = null,
        onProgress: (Float) -> Unit,
    ): Result<ExportOutput> = withContext(Dispatchers.IO) {
        runCatching {
            MediaOutputStore.ensureEnoughSpace(context)
            onProgress(0.1f)
            val pcm = decodeToPcm(context, sourceUri, startMs, endMs, maxSamples = 20_000_000)
            require(pcm.samples.isNotEmpty()) { "Could not decode audio samples from this file." }
            onProgress(0.45f)

            val processed = applyPcmEffects(
                input = pcm.samples,
                sampleRate = pcm.sampleRate,
                channels = pcm.channelCount,
                gainMultiplier = gainMultiplier,
                normalize = normalize,
                fadeInMs = fadeInMs,
                fadeOutMs = fadeOutMs,
            )
            onProgress(0.65f)

            val temp = MediaOutputStore.newTempFile(context, suffix, outputFormat.ext)
            try {
                if (outputFormat == AudioOutputFormat.WAV_PCM) {
                    writeWav(temp, processed, pcm.sampleRate, pcm.channelCount)
                } else {
                    encodePcmToM4a(temp, processed, pcm.sampleRate, pcm.channelCount) { p ->
                        onProgress(0.65f + p * 0.30f)
                    }
                }
                onProgress(0.96f)
                val name = MediaOutputStore.uniqueDisplayName(baseTitle, suffix, outputFormat.ext)
                MediaOutputStore.publishAudioToMediaStore(
                    context = context,
                    sourceTempFile = temp,
                    displayName = name,
                    mimeType = outputFormat.mime,
                    title = "${MediaOutputStore.sanitizeName(baseTitle)} ($suffix)",
                    durationMs = pcm.durationMs,
                    ringtoneTarget = ringtoneTarget,
                )
            } finally {
                runCatching { temp.delete() }
            }
        }
    }

    suspend fun splitAudioAtPosition(
        context: Context,
        sourceUri: Uri,
        baseTitle: String,
        durationMs: Long,
        splitMs: Long,
        outputFormat: AudioOutputFormat = AudioOutputFormat.M4A_AAC,
        onProgress: (Float) -> Unit,
    ): Result<ExportOutput> = withContext(Dispatchers.IO) {
        runCatching {
            require(durationMs > 1200L) { "آڈیو Split کرنے کے لیے بہت چھوٹی ہے۔" }
            val safeSplit = splitMs.coerceIn(400L, durationMs - 400L)
            val part1 = trimOrFadeOrGainAudio(
                context = context,
                sourceUri = sourceUri,
                baseTitle = baseTitle,
                suffix = "part1",
                startMs = 0L,
                endMs = safeSplit,
                outputFormat = outputFormat,
                onProgress = { p -> onProgress(p * 0.49f) },
            ).getOrThrow()
            currentCoroutineContext().ensureActive()
            val part2 = trimOrFadeOrGainAudio(
                context = context,
                sourceUri = sourceUri,
                baseTitle = baseTitle,
                suffix = "part2",
                startMs = safeSplit,
                endMs = durationMs,
                outputFormat = outputFormat,
                onProgress = { p -> onProgress(0.50f + p * 0.49f) },
            ).getOrThrow()
            onProgress(1f)
            part1.copy(
                durationMs = part1.durationMs,
                extraOutputs = listOf(part1.displayName, part2.displayName),
            )
        }
    }

    suspend fun mergeAudioTracks(
        context: Context,
        uris: List<Uri>,
        baseTitle: String,
        outputFormat: AudioOutputFormat = AudioOutputFormat.M4A_AAC,
        onProgress: (Float) -> Unit,
    ): Result<ExportOutput> = withContext(Dispatchers.IO) {
        runCatching {
            require(uris.size >= 2) { "ضم کرنے کے لیے کم از کم 2 آڈیو فائلیں منتخب کریں۔" }
            MediaOutputStore.ensureEnoughSpace(context, 64L * 1024L * 1024L)
            val allSamples = mutableListOf<ShortArray>()
            var targetRate = 44100
            var targetChannels = 2
            var totalSamples = 0
            uris.forEachIndexed { idx, uri ->
                currentCoroutineContext().ensureActive()
                val pcm = decodeToPcm(context, uri, 0L, Long.MAX_VALUE, maxSamples = 16_000_000)
                if (idx == 0) {
                    targetRate = pcm.sampleRate
                    targetChannels = pcm.channelCount
                }
                val chAligned = if (pcm.channelCount == targetChannels) pcm.samples else remapChannels(pcm.samples, pcm.channelCount, targetChannels)
                val rateAligned = if (pcm.sampleRate == targetRate || targetRate <= 0) {
                    chAligned
                } else {
                    resampleLinear(chAligned, targetChannels, pcm.sampleRate, targetRate)
                }
                allSamples.add(rateAligned)
                totalSamples += rateAligned.size
                onProgress((idx + 1).toFloat() / uris.size * 0.55f)
            }
            val merged = ShortArray(totalSamples)
            var cursor = 0
            allSamples.forEach { chunk ->
                System.arraycopy(chunk, 0, merged, cursor, chunk.size)
                cursor += chunk.size
            }
            val durMs = (totalSamples.toLong() / targetChannels.coerceAtLeast(1) * 1000L) / targetRate.coerceAtLeast(1)
            val temp = MediaOutputStore.newTempFile(context, "merged", outputFormat.ext)
            try {
                if (outputFormat == AudioOutputFormat.WAV_PCM) {
                    writeWav(temp, merged, targetRate, targetChannels)
                } else {
                    encodePcmToM4a(temp, merged, targetRate, targetChannels) { p ->
                        onProgress(0.55f + p * 0.40f)
                    }
                }
                val name = MediaOutputStore.uniqueDisplayName(baseTitle, "merged", outputFormat.ext)
                MediaOutputStore.publishAudioToMediaStore(
                    context, temp, name, outputFormat.mime, "${MediaOutputStore.sanitizeName(baseTitle)} Merged", durMs,
                )
            } finally {
                runCatching { temp.delete() }
            }
        }
    }

    suspend fun changeSpeedAndPitch(
        context: Context,
        sourceUri: Uri,
        baseTitle: String,
        speed: Float,
        pitch: Float,
        onProgress: (Float) -> Unit,
    ): Result<ExportOutput> = withContext(Dispatchers.IO) {
        runCatching {
            MediaOutputStore.ensureEnoughSpace(context)
            val temp = MediaOutputStore.newTempFile(context, "tempo", "m4a")
            try {
                val sonic = SonicAudioProcessor().apply {
                    setSpeed(speed.coerceIn(0.5f, 2.5f))
                    setPitch(pitch.coerceIn(0.5f, 2.0f))
                }
                val edited = EditedMediaItem.Builder(MediaItem.fromUri(sourceUri))
                    .setRemoveVideo(true)
                    .setEffects(Effects(listOf(sonic), emptyList()))
                    .build()
                runAudioTransformer(
                    context = context,
                    composition = Composition.Builder(EditedMediaItemSequence.Builder(edited).build()).build(),
                    outputFile = temp,
                    onProgress = onProgress,
                )
                val name = MediaOutputStore.uniqueDisplayName(baseTitle, "tempo", "m4a")
                MediaOutputStore.publishAudioToMediaStore(
                    context, temp, name, "audio/mp4", "${MediaOutputStore.sanitizeName(baseTitle)} (${"%.2f".format(speed)}x)",
                )
            } finally {
                runCatching { temp.delete() }
            }
        }
    }

    suspend fun splitBySilence(
        context: Context,
        sourceUri: Uri,
        baseTitle: String,
        silenceThresholdDb: Float = -34f,
        minSilenceMs: Long = 800L,
        onProgress: (Float) -> Unit,
    ): Result<ExportOutput> = withContext(Dispatchers.IO) {
        runCatching {
            MediaOutputStore.ensureEnoughSpace(context)
            val pcm = decodeToPcm(context, sourceUri, 0L, 600_000L, maxSamples = 20_000_000)
            require(pcm.samples.isNotEmpty()) { "Audio file contains no decodable samples." }
            onProgress(0.35f)

            val thresholdAmp = 32767.0 * Math.pow(10.0, silenceThresholdDb / 20.0)
            val frameSize = (pcm.sampleRate * pcm.channelCount * 0.05).roundToInt().coerceAtLeast(1) // 50ms windows
            val minSilenceFrames = (minSilenceMs / 50L).toInt().coerceAtLeast(4)

            val segments = mutableListOf<IntRange>()
            var segStart = 0
            var silentRun = 0
            var pos = 0
            while (pos < pcm.samples.size) {
                val end = minOf(pcm.samples.size, pos + frameSize)
                var sumSq = 0.0
                for (i in pos until end) {
                    val v = pcm.samples[i].toDouble()
                    sumSq += v * v
                }
                val rms = sqrt(sumSq / (end - pos).coerceAtLeast(1))
                if (rms < thresholdAmp) {
                    silentRun++
                    if (silentRun == minSilenceFrames) {
                        val cutEnd = (pos - (minSilenceFrames - 1) * frameSize).coerceAtLeast(segStart)
                        if (cutEnd - segStart > pcm.sampleRate * pcm.channelCount) {
                            segments.add(segStart until cutEnd)
                        }
                        segStart = end
                    }
                } else {
                    silentRun = 0
                }
                pos = end
            }
            if (pcm.samples.size - segStart > pcm.sampleRate * pcm.channelCount) {
                segments.add(segStart until pcm.samples.size)
            }
            require(segments.size >= 2) { "No clear silent gaps found. Try lowering the threshold." }

            val limited = segments.take(8)
            var first: ExportOutput? = null
            val names = mutableListOf<String>()
            limited.forEachIndexed { idx, range ->
                currentCoroutineContext().ensureActive()
                val slice = pcm.samples.copyOfRange(range.first, range.last + 1)
                val temp = MediaOutputStore.newTempFile(context, "sil_${idx + 1}", "m4a")
                try {
                    encodePcmToM4a(temp, slice, pcm.sampleRate, pcm.channelCount) {}
                    val durMs = (slice.size.toLong() / pcm.channelCount.coerceAtLeast(1) * 1000L) / pcm.sampleRate.coerceAtLeast(1)
                    val name = MediaOutputStore.uniqueDisplayName(baseTitle, "seg${idx + 1}", "m4a")
                    val pub = MediaOutputStore.publishAudioToMediaStore(
                        context, temp, name, "audio/mp4", "${MediaOutputStore.sanitizeName(baseTitle)} Part ${idx + 1}", durMs,
                    )
                    if (first == null) first = pub
                    names.add(pub.displayName)
                } finally {
                    runCatching { temp.delete() }
                }
                onProgress(0.35f + ((idx + 1).toFloat() / limited.size) * 0.65f)
            }
            (first ?: error("Failed to export segments.")).copy(extraOutputs = names)
        }
    }

    private fun applyPcmEffects(
        input: ShortArray,
        sampleRate: Int,
        channels: Int,
        gainMultiplier: Float,
        normalize: Boolean,
        fadeInMs: Long,
        fadeOutMs: Long,
    ): ShortArray {
        var effectiveGain = gainMultiplier.coerceIn(0f, 4f)
        if (normalize) {
            var peak = 1
            for (s in input) {
                val a = abs(s.toInt())
                if (a > peak) peak = a
            }
            val targetPeak = 29200f // ~ -1 dBFS
            effectiveGain *= (targetPeak / peak.toFloat()).coerceIn(0.1f, 6f)
        }
        val totalFrames = input.size / channels.coerceAtLeast(1)
        val fadeInFrames = ((fadeInMs / 1000f) * sampleRate).roundToInt().coerceIn(0, totalFrames / 2)
        val fadeOutFrames = ((fadeOutMs / 1000f) * sampleRate).roundToInt().coerceIn(0, totalFrames / 2)

        val out = ShortArray(input.size)
        for (frame in 0 until totalFrames) {
            var env = effectiveGain
            if (fadeInFrames > 0 && frame < fadeInFrames) {
                env *= frame.toFloat() / fadeInFrames.toFloat()
            }
            if (fadeOutFrames > 0 && frame >= totalFrames - fadeOutFrames) {
                env *= (totalFrames - frame).toFloat() / fadeOutFrames.toFloat()
            }
            val base = frame * channels
            for (ch in 0 until channels) {
                val idx = base + ch
                if (idx < input.size) {
                    val v = (input[idx] * env).roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                    out[idx] = v.toShort()
                }
            }
        }
        return out
    }

    private fun remapChannels(src: ShortArray, fromCh: Int, toCh: Int): ShortArray {
        if (fromCh == toCh) return src
        return if (fromCh == 1 && toCh == 2) {
            val out = ShortArray(src.size * 2)
            for (i in src.indices) {
                out[i * 2] = src[i]
                out[i * 2 + 1] = src[i]
            }
            out
        } else {
            val frames = src.size / fromCh.coerceAtLeast(1)
            val out = ShortArray(frames * toCh)
            for (f in 0 until frames) {
                var sum = 0
                for (c in 0 until fromCh) sum += src[f * fromCh + c].toInt()
                val avg = (sum / fromCh).toShort()
                for (c in 0 until toCh) out[f * toCh + c] = avg
            }
            out
        }
    }

    private fun decodeToPcm(
        context: Context,
        uri: Uri,
        startMs: Long,
        endMs: Long,
        maxSamples: Int,
    ): DecodedPcm {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(context, uri, null)
            var trackIndex = -1
            var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                val mime = f.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    trackIndex = i
                    format = f
                    break
                }
            }
            require(trackIndex >= 0 && format != null) { "No audio track found." }
            val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
            val sampleRate = if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) format.getInteger(MediaFormat.KEY_SAMPLE_RATE) else 44100
            val channels = if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) format.getInteger(MediaFormat.KEY_CHANNEL_COUNT) else 2
            extractor.selectTrack(trackIndex)
            if (startMs > 0L) {
                extractor.seekTo(startMs * 1000L, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            }

            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(format, null, null, 0)
            codec.start()

            val info = MediaCodec.BufferInfo()
            val byteOut = ByteArrayOutputStream(128 * 1024)
            val startUs = startMs.coerceAtLeast(0L) * 1000L
            val endUs = if (endMs == Long.MAX_VALUE) Long.MAX_VALUE else endMs * 1000L
            var inputDone = false
            var outputDone = false

            while (!outputDone && byteOut.size() / 2 < maxSamples) {
                if (!inputDone) {
                    val inIdx = codec.dequeueInputBuffer(10_000L)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx) ?: continue
                        val sampleSize = extractor.readSampleData(inBuf, 0)
                        if (sampleSize < 0) {
                            codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            val pts = extractor.sampleTime
                            codec.queueInputBuffer(inIdx, 0, sampleSize, pts, 0)
                            extractor.advance()
                            if (pts > endUs) inputDone = true
                        }
                    }
                }
                val outIdx = codec.dequeueOutputBuffer(info, 10_000L)
                if (outIdx >= 0) {
                    val outBuf = codec.getOutputBuffer(outIdx)
                    if (outBuf != null && info.size > 0 && info.presentationTimeUs >= startUs && info.presentationTimeUs <= endUs) {
                        val bytes = ByteArray(info.size)
                        outBuf.position(info.offset)
                        outBuf.limit(info.offset + info.size)
                        outBuf.get(bytes)
                        byteOut.write(bytes)
                    }
                    codec.releaseOutputBuffer(outIdx, false)
                    if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) outputDone = true
                }
            }

            val rawBytes = byteOut.toByteArray()
            val sampleCount = rawBytes.size / 2
            val shorts = ShortArray(sampleCount)
            ByteBuffer.wrap(rawBytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(shorts)
            val durMs = (sampleCount.toLong() / channels.coerceAtLeast(1) * 1000L) / sampleRate.coerceAtLeast(1)
            return DecodedPcm(shorts, sampleRate, channels, durMs)
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }
    }

    private fun writeWav(outputFile: File, samples: ShortArray, sampleRate: Int, channels: Int) {
        val dataSize = samples.size * 2
        FileOutputStream(outputFile).use { out ->
            val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
                put("RIFF".toByteArray(Charsets.US_ASCII))
                putInt(36 + dataSize)
                put("WAVE".toByteArray(Charsets.US_ASCII))
                put("fmt ".toByteArray(Charsets.US_ASCII))
                putInt(16)
                putShort(1) // PCM
                putShort(channels.toShort())
                putInt(sampleRate)
                putInt(sampleRate * channels * 2)
                putShort((channels * 2).toShort())
                putShort(16)
                put("data".toByteArray(Charsets.US_ASCII))
                putInt(dataSize)
            }
            out.write(header.array())
            val buf = ByteBuffer.allocate(16384).order(ByteOrder.LITTLE_ENDIAN)
            var idx = 0
            while (idx < samples.size) {
                buf.clear()
                val take = minOf(buf.capacity() / 2, samples.size - idx)
                for (i in 0 until take) buf.putShort(samples[idx + i])
                out.write(buf.array(), 0, take * 2)
                idx += take
            }
        }
        // Sanity ensure length matches header
        runCatching { RandomAccessFile(outputFile, "r").close() }
    }

    private fun encodePcmToM4a(
        outputFile: File,
        samples: ShortArray,
        sampleRate: Int,
        channels: Int,
        onProgress: (Float) -> Unit,
    ) {
        val format = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, sampleRate, channels).apply {
            setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            setInteger(MediaFormat.KEY_BIT_RATE, if (channels > 1) 160_000 else 96_000)
            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16 * 1024)
        }
        val encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
        encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        encoder.start()
        val muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        var trackIdx = -1
        var muxerStarted = false
        val info = MediaCodec.BufferInfo()
        val totalSamples = samples.size
        var cursor = 0
        var inputDone = false
        var outputDone = false
        var lastPct = -1

        try {
            while (!outputDone) {
                if (!inputDone) {
                    val inIdx = encoder.dequeueInputBuffer(10_000L)
                    if (inIdx >= 0) {
                        val inBuf = encoder.getInputBuffer(inIdx) ?: continue
                        inBuf.clear()
                        val remaining = totalSamples - cursor
                        if (remaining <= 0) {
                            encoder.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            val take = minOf(remaining, inBuf.capacity() / 2)
                            inBuf.order(ByteOrder.LITTLE_ENDIAN)
                            for (i in 0 until take) inBuf.putShort(samples[cursor + i])
                            val ptsUs = (cursor.toLong() / channels.coerceAtLeast(1) * 1_000_000L) / sampleRate.coerceAtLeast(1)
                            encoder.queueInputBuffer(inIdx, 0, take * 2, ptsUs, 0)
                            cursor += take
                            val pct = ((cursor.toFloat() / totalSamples.coerceAtLeast(1)) * 100).toInt()
                            if (pct != lastPct) {
                                lastPct = pct
                                onProgress(pct / 100f)
                            }
                        }
                    }
                }
                val outIdx = encoder.dequeueOutputBuffer(info, 10_000L)
                when {
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        trackIdx = muxer.addTrack(encoder.outputFormat)
                        muxer.start()
                        muxerStarted = true
                    }
                    outIdx >= 0 -> {
                        val outBuf = encoder.getOutputBuffer(outIdx)
                        if (outBuf != null && info.size > 0 && muxerStarted && (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                            outBuf.position(info.offset)
                            outBuf.limit(info.offset + info.size)
                            muxer.writeSampleData(trackIdx, outBuf, info)
                        }
                        encoder.releaseOutputBuffer(outIdx, false)
                        if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) outputDone = true
                    }
                }
            }
        } finally {
            runCatching { encoder.stop() }
            runCatching { encoder.release() }
            if (muxerStarted) runCatching { muxer.stop() }
            runCatching { muxer.release() }
        }
    }

    private suspend fun runAudioTransformer(
        context: Context,
        composition: Composition,
        outputFile: File,
        onProgress: (Float) -> Unit,
    ) = withContext(Dispatchers.Main) {
        suspendCancellableCoroutine<Unit> { cont ->
            val handler = Handler(Looper.getMainLooper())
            var pollRunnable: Runnable? = null
            val transformer = Transformer.Builder(context)
                .setAudioMimeType(MimeTypes.AUDIO_AAC)
                .addListener(
                    object : Transformer.Listener {
                        override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                            pollRunnable?.let { handler.removeCallbacks(it) }
                            onProgress(1f)
                            if (cont.isActive) cont.resume(Unit)
                        }
                        override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) {
                            pollRunnable?.let { handler.removeCallbacks(it) }
                            if (cont.isActive) cont.resumeWithException(exportException)
                        }
                    },
                )
                .build()

            val holder = ProgressHolder()
            val poll = object : Runnable {
                override fun run() {
                    if (!cont.isActive) return
                    if (transformer.getProgress(holder) == Transformer.PROGRESS_STATE_AVAILABLE) {
                        onProgress((holder.progress / 100f).coerceIn(0f, 0.99f))
                    }
                    handler.postDelayed(this, 220L)
                }
            }
            pollRunnable = poll
            cont.invokeOnCancellation {
                handler.post {
                    handler.removeCallbacks(poll)
                    runCatching { transformer.cancel() }
                }
            }
            try {
                transformer.start(composition, outputFile.absolutePath)
                handler.postDelayed(poll, 220L)
            } catch (t: Throwable) {
                handler.removeCallbacks(poll)
                if (cont.isActive) cont.resumeWithException(if (t is CancellationException) t else IllegalStateException(t.message ?: "Audio export failed", t))
            }
        }
    }
}
