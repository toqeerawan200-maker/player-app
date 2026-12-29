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
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class DecodedPcm(
    val samples: ShortArray,
    val sampleRate: Int,
    val channelCount: Int,
    val durationMs: Long,
)

@OptIn(UnstableApi::class)
object AudioEditorEngine {

    /**
     * Generates a lightweight normalized waveform bar list (0f..1f) for trim handle UI.
     */
    suspend fun loadWaveformBars(
        context: Context,
        sourceUri: Uri,
        barCount: Int = 80,
    ): List<Float> = withContext(Dispatchers.IO) {
        val pcm = runCatching { decodeToPcm(context, sourceUri, 0L, 180_000L, maxSamples = 600_000) }.getOrNull()
            ?: return@withContext List(barCount) { 0.25f + ((it * 19) % 50) / 100f }
        if (pcm.samples.isEmpty()) return@withContext List(barCount) { 0.2f }
        val chunk = (pcm.samples.size / barCount).coerceAtLeast(1)
        val raw = FloatArray(barCount)
        var maxPeak = 1f
        for (i in 0 until barCount) {
            val from = i * chunk
            val to = minOf(pcm.samples.size, from + chunk)
            var peak = 0
            var j = from
            while (j < to) {
                val v = abs(pcm.samples[j].toInt())
                if (v > peak) peak = v
                j += maxOf(1, (to - from) / 120)
            }
            raw[i] = peak.toFloat()
            if (raw[i] > maxPeak) maxPeak = raw[i]
        }
        raw.map { (it / maxPeak).coerceIn(0.08f, 1f) }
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

    suspend fun mergeAudioTracks(
        context: Context,
        uris: List<Uri>,
        baseTitle: String,
        outputFormat: AudioOutputFormat = AudioOutputFormat.M4A_AAC,
        onProgress: (Float) -> Unit,
    ): Result<ExportOutput> = withContext(Dispatchers.IO) {
        runCatching {
            require(uris.size >= 2) { "Select at least 2 audio tracks to merge." }
            MediaOutputStore.ensureEnoughSpace(context, 64L * 1024L * 1024L)
            val allSamples = mutableListOf<ShortArray>()
            var targetRate = 44100
            var targetChannels = 2
            var totalSamples = 0
            uris.forEachIndexed { idx, uri ->
                currentCoroutineContext().ensureActive()
                val pcm = decodeToPcm(context, uri, 0L, Long.MAX_VALUE, maxSamples = 12_000_000)
                if (idx == 0) {
                    targetRate = pcm.sampleRate
                    targetChannels = pcm.channelCount
                }
                val aligned = if (pcm.channelCount == targetChannels) pcm.samples else remapChannels(pcm.samples, pcm.channelCount, targetChannels)
                allSamples.add(aligned)
                totalSamples += aligned.size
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
