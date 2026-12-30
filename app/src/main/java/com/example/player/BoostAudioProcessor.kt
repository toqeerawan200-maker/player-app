package com.example.player

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.tanh

/**
 * Real-time PCM AudioProcessor for true 0%..300% software volume boost,
 * preamp gain, night-mode dynamic range compression, and soft-knee tanh limiting
 * to prevent harsh digital clipping at high boost levels.
 */
@OptIn(UnstableApi::class)
class BoostAudioProcessor(
    val spectrumAnalyzer: AudioSpectrumAnalyzer = AudioSpectrumAnalyzer(),
) : BaseAudioProcessor() {

    @Volatile
    var boostPercent: Int = 100

    @Volatile
    var preampDb: Float = 0f

    @Volatile
    var replayGainDb: Float = 0f

    @Volatile
    var nightModeEnabled: Boolean = false

    @Volatile
    var voiceClarityEnabled: Boolean = false

    @Volatile
    var muted: Boolean = false

    @Volatile
    var stereoBalance: Float = 0f // -1f Left .. 0f Center .. +1f Right

    @Volatile
    var monoEnabled: Boolean = false

    @Volatile
    var vocalReduceEnabled: Boolean = false

    @Volatile
    var extraLoudnessGainMb: Int = 0 // 0..1200 mB

    private var prevSampleL: Float = 0f
    private var prevSampleR: Float = 0f
    private var decimateCounter: Int = 0
    private val zeroChunk = ByteArray(4096)

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        return when (inputAudioFormat.encoding) {
            C.ENCODING_PCM_16BIT, C.ENCODING_PCM_FLOAT -> inputAudioFormat
            else -> AudioFormat.NOT_SET
        }
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val startPosition = inputBuffer.position()
        val limit = inputBuffer.limit()
        val remaining = limit - startPosition
        if (remaining <= 0) return

        val outputBuffer = replaceOutputBuffer(remaining)
        try {
            val encoding = inputAudioFormat.encoding
            val channelCount = inputAudioFormat.channelCount.coerceAtLeast(1)

            inputBuffer.order(ByteOrder.nativeOrder())
            outputBuffer.order(ByteOrder.nativeOrder())

            if (muted) {
                inputBuffer.position(limit)
                var toWrite = remaining
                while (toWrite > 0) {
                    val step = minOf(toWrite, zeroChunk.size)
                    outputBuffer.put(zeroChunk, 0, step)
                    toWrite -= step
                }
                outputBuffer.flip()
                spectrumAnalyzer.reset()
                return
            }

            val bal = stereoBalance.coerceIn(-1f, 1f)
            val mono = monoEnabled
            val vocalReduce = vocalReduceEnabled
            val extraMb = extraLoudnessGainMb.coerceIn(0, 1200)

            // Fast bypass when completely neutral, still tapping PCM for real-time visualizer
            val isNeutral = boostPercent == 100 &&
                preampDb == 0f &&
                replayGainDb == 0f &&
                extraMb == 0 &&
                !nightModeEnabled &&
                !voiceClarityEnabled &&
                !mono &&
                !vocalReduce &&
                abs(bal) < 0.01f
            if (isNeutral) {
                if (spectrumAnalyzer.isActive) {
                    tapNeutralSamples(inputBuffer, encoding, channelCount)
                }
                outputBuffer.put(inputBuffer)
                outputBuffer.flip()
                spectrumAnalyzer.maybeEmitFrame()
                return
            }

            val linearBoost = (boostPercent.coerceIn(0, 300) / 100f)
            val extraLoudnessDb = extraMb / 100f
            val preampGain = 10.0.pow(((preampDb.coerceIn(-12f, 12f) + replayGainDb.coerceIn(-12f, 12f) + extraLoudnessDb * 0.35f) / 20.0)).toFloat()
            val clarityLift = if (voiceClarityEnabled) 1.18f else 1.0f
            val totalGain = linearBoost * preampGain * clarityLift
            val gainL = totalGain * (if (bal > 0f) (1f - bal) else 1f)
            val gainR = totalGain * (if (bal < 0f) (1f + bal) else 1f)
            val softLimitActive = totalGain > 1.05f || nightModeEnabled

            when (encoding) {
                C.ENCODING_PCM_16BIT -> {
                    if (channelCount == 2) {
                        while (inputBuffer.remaining() >= 4) {
                            var sL = inputBuffer.short / 32768f
                            var sR = inputBuffer.short / 32768f
                            if (vocalReduce) {
                                // Experimental center-channel cancellation (keeps stereo sides, attenuates center vocals)
                                val side = (sL - sR) * 0.5f
                                val mid = (sL + sR) * 0.5f
                                sL = (side * 1.15f + mid * 0.14f)
                                sR = (-side * 1.15f + mid * 0.14f)
                            }
                            if (mono) {
                                val m = (sL + sR) * 0.5f
                                sL = m
                                sR = m
                            }
                            if (voiceClarityEnabled) {
                                val hL = sL - prevSampleL * 0.28f
                                val hR = sR - prevSampleR * 0.28f
                                prevSampleL = sL
                                prevSampleR = sR
                                sL = hL
                                sR = hR
                            }
                            sL *= gainL
                            sR *= gainR
                            if (nightModeEnabled) {
                                sL = applyNightComp(sL)
                                sR = applyNightComp(sR)
                            }
                            sL = if (softLimitActive) softClip(sL) else sL.coerceIn(-1f, 1f)
                            sR = if (softLimitActive) softClip(sR) else sR.coerceIn(-1f, 1f)
                            if (spectrumAnalyzer.isActive) {
                                pushDecimatedSample((sL + sR) * 0.5f)
                            }
                            outputBuffer.putShort((sL * 32767f).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort())
                            outputBuffer.putShort((sR * 32767f).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort())
                        }
                    } else {
                        var chIdx = 0
                        while (inputBuffer.remaining() >= 2) {
                            var processed = inputBuffer.short / 32768f
                            if (voiceClarityEnabled) {
                                val prev = if (chIdx % channelCount == 0) prevSampleL else prevSampleR
                                val high = processed - prev * 0.28f
                                if (chIdx % channelCount == 0) prevSampleL = processed else prevSampleR = processed
                                processed = high
                            }
                            processed *= totalGain
                            if (nightModeEnabled) processed = applyNightComp(processed)
                            processed = if (softLimitActive) softClip(processed) else processed.coerceIn(-1f, 1f)
                            if (chIdx % channelCount == 0 && spectrumAnalyzer.isActive) {
                                pushDecimatedSample(processed)
                            }
                            outputBuffer.putShort((processed * 32767f).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort())
                            chIdx++
                        }
                    }
                    while (inputBuffer.hasRemaining()) {
                        outputBuffer.put(inputBuffer.get())
                    }
                }
                C.ENCODING_PCM_FLOAT -> {
                    if (channelCount == 2) {
                        while (inputBuffer.remaining() >= 8) {
                            var sL = inputBuffer.float
                            var sR = inputBuffer.float
                            if (!sL.isFinite()) sL = 0f
                            if (!sR.isFinite()) sR = 0f
                            if (vocalReduce) {
                                val side = (sL - sR) * 0.5f
                                val mid = (sL + sR) * 0.5f
                                sL = (side * 1.15f + mid * 0.14f)
                                sR = (-side * 1.15f + mid * 0.14f)
                            }
                            if (mono) {
                                val m = (sL + sR) * 0.5f
                                sL = m
                                sR = m
                            }
                            if (voiceClarityEnabled) {
                                val hL = sL - prevSampleL * 0.28f
                                val hR = sR - prevSampleR * 0.28f
                                prevSampleL = sL
                                prevSampleR = sR
                                sL = hL
                                sR = hR
                            }
                            sL *= gainL
                            sR *= gainR
                            if (nightModeEnabled) {
                                sL = applyNightComp(sL)
                                sR = applyNightComp(sR)
                            }
                            sL = if (softLimitActive) softClip(sL) else sL.coerceIn(-1f, 1f)
                            sR = if (softLimitActive) softClip(sR) else sR.coerceIn(-1f, 1f)
                            if (spectrumAnalyzer.isActive) {
                                pushDecimatedSample((sL + sR) * 0.5f)
                            }
                            outputBuffer.putFloat(sL)
                            outputBuffer.putFloat(sR)
                        }
                    } else {
                        var chIdx = 0
                        while (inputBuffer.remaining() >= 4) {
                            var processed = inputBuffer.float
                            if (!processed.isFinite()) processed = 0f
                            if (voiceClarityEnabled) {
                                val prev = if (chIdx % channelCount == 0) prevSampleL else prevSampleR
                                val high = processed - prev * 0.28f
                                if (chIdx % channelCount == 0) prevSampleL = processed else prevSampleR = processed
                                processed = high
                            }
                            processed *= totalGain
                            if (nightModeEnabled) processed = applyNightComp(processed)
                            processed = if (softLimitActive) softClip(processed) else processed.coerceIn(-1f, 1f)
                            if (chIdx % channelCount == 0 && spectrumAnalyzer.isActive) {
                                pushDecimatedSample(processed)
                            }
                            outputBuffer.putFloat(processed)
                            chIdx++
                        }
                    }
                    while (inputBuffer.hasRemaining()) {
                        outputBuffer.put(inputBuffer.get())
                    }
                }
                else -> outputBuffer.put(inputBuffer)
            }
            outputBuffer.flip()
            spectrumAnalyzer.maybeEmitFrame()
        } catch (_: Throwable) {
            // Never kill the audio thread: pass original input bytes straight through unchanged
            outputBuffer.clear()
            inputBuffer.position(startPosition)
            inputBuffer.limit(limit)
            outputBuffer.put(inputBuffer)
            outputBuffer.flip()
        }
    }

    private fun applyNightComp(x: Float): Float {
        val sign = if (x >= 0f) 1f else -1f
        val mag = abs(x)
        return sign * (mag * 1.45f / (1f + mag * 0.85f))
    }

    private fun tapNeutralSamples(buffer: ByteBuffer, encoding: Int, channelCount: Int) {
        val dup = buffer.duplicate().order(ByteOrder.nativeOrder())
        val stride = channelCount.coerceAtLeast(1) * 4 // Tap every 4th frame for balanced frequency view
        when (encoding) {
            C.ENCODING_PCM_16BIT -> {
                val byteStep = stride * 2
                var pos = dup.position()
                val limit = dup.limit() - 2
                while (pos <= limit) {
                    spectrumAnalyzer.onPcmSampleMono(dup.getShort(pos) / 32768f)
                    pos += byteStep
                }
            }
            C.ENCODING_PCM_FLOAT -> {
                val byteStep = stride * 4
                var pos = dup.position()
                val limit = dup.limit() - 4
                while (pos <= limit) {
                    val sample = dup.getFloat(pos)
                    if (sample.isFinite()) {
                        spectrumAnalyzer.onPcmSampleMono(sample)
                    }
                    pos += byteStep
                }
            }
        }
    }

    private fun pushDecimatedSample(sample: Float) {
        decimateCounter++
        if (decimateCounter >= 4) {
            decimateCounter = 0
            spectrumAnalyzer.onPcmSampleMono(sample)
        }
    }

    override fun onFlush() {
        prevSampleL = 0f
        prevSampleR = 0f
        decimateCounter = 0
        spectrumAnalyzer.reset()
    }

    override fun onReset() {
        prevSampleL = 0f
        prevSampleR = 0f
        decimateCounter = 0
        spectrumAnalyzer.reset()
    }

    /**
     * Smooth tanh soft-knee saturation keeping waveforms musical and loud up to 300% boost.
     */
    private fun softClip(x: Float): Float {
        if (!x.isFinite()) return 0f
        if (abs(x) <= 0.65f) return x
        return tanh(x.toDouble()).toFloat().coerceIn(-0.995f, 0.995f)
    }
}
