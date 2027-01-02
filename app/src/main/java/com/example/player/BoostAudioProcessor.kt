package com.example.player

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import com.example.data.model.ReverbPreset
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * Real-time PCM AudioProcessor for:
 * - True 0%..300% software volume boost & preamp gain
 * - Software low-shelf Bass Boost biquad fallback (when hardware BassBoost is unsupported)
 * - Software Stereo Virtualizer / Surround fallback (M/S width + subtle Haas cross-delay)
 * - Software full-gain Loudness fallback (when hardware LoudnessEnhancer is unsupported)
 * - Stereo Balance (-100% Left .. 0% Center .. +100% Right)
 * - Mono mixdown, experimental center-channel Vocal Reduce, Voice Clarity high-shelf lift
 * - Night-mode dynamic range compression & soft-knee tanh limiting
 * - Stereo Schroeder/Freeverb-style Reverb Environment (Room, Studio, Hall, Arena, Stadium, Cave, Plate)
 *   with live 0%..100% wet intensity slider on every Android device.
 */
@OptIn(UnstableApi::class)
class BoostAudioProcessor(
    val spectrumAnalyzer: AudioSpectrumAnalyzer = AudioSpectrumAnalyzer(),
) : BaseAudioProcessor() {

    @Volatile var boostPercent: Int = 100
    @Volatile var preampDb: Float = 0f
    @Volatile var replayGainDb: Float = 0f
    @Volatile var nightModeEnabled: Boolean = false
    @Volatile var voiceClarityEnabled: Boolean = false
    @Volatile var muted: Boolean = false
    @Volatile var stereoBalance: Float = 0f // -1f Left .. 0f Center .. +1f Right
    @Volatile var monoEnabled: Boolean = false
    @Volatile var vocalReduceEnabled: Boolean = false
    @Volatile var extraLoudnessGainMb: Int = 0 // 0..1200 mB
    @Volatile var swLoudnessFullGain: Boolean = false
    @Volatile var swBassBoostStrength: Int = 0 // 0..1000 (software fallback)
    @Volatile var swVirtualizerStrength: Int = 0 // 0..1000 (software fallback)
    @Volatile var reverbPreset: ReverbPreset = ReverbPreset.NONE
    @Volatile var reverbStrength: Int = 550 // 0..1000 (0%..100%)

    private var sampleRate: Int = 44100
    private var prevSampleL: Float = 0f
    private var prevSampleR: Float = 0f
    private var decimateCounter: Int = 0
    private val zeroChunk = ByteArray(4096)

    // Low-shelf Bass Boost biquad state (95 Hz, S = 1.0, 0..+12 dB)
    private var lastBassStrength: Int = -1
    private var lastBassSampleRate: Int = -1
    private var bbB0: Float = 1f
    private var bbB1: Float = 0f
    private var bbB2: Float = 0f
    private var bbA1: Float = 0f
    private var bbA2: Float = 0f
    private var bbX1L: Float = 0f
    private var bbX2L: Float = 0f
    private var bbY1L: Float = 0f
    private var bbY2L: Float = 0f
    private var bbX1R: Float = 0f
    private var bbX2R: Float = 0f
    private var bbY1R: Float = 0f
    private var bbY2R: Float = 0f

    // Haas micro-delay line for software Virtualizer (~7ms)
    private var vzDelayL: FloatArray = FloatArray(1)
    private var vzDelayR: FloatArray = FloatArray(1)
    private var vzIdx: Int = 0

    // Stereo Schroeder/Freeverb reverb buffers (4 parallel damped combs + 2 series allpass per channel)
    private var combL: Array<FloatArray> = Array(4) { FloatArray(1) }
    private var combR: Array<FloatArray> = Array(4) { FloatArray(1) }
    private var combIdxL: IntArray = IntArray(4)
    private var combIdxR: IntArray = IntArray(4)
    private var combStoreL: FloatArray = FloatArray(4)
    private var combStoreR: FloatArray = FloatArray(4)

    private var apL: Array<FloatArray> = Array(2) { FloatArray(1) }
    private var apR: Array<FloatArray> = Array(2) { FloatArray(1) }
    private var apIdxL: IntArray = IntArray(2)
    private var apIdxR: IntArray = IntArray(2)

    private var allocatedSampleRate: Int = -1

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        return when (inputAudioFormat.encoding) {
            C.ENCODING_PCM_16BIT, C.ENCODING_PCM_FLOAT -> {
                sampleRate = inputAudioFormat.sampleRate.coerceAtLeast(8000)
                ensureDelayBuffers(sampleRate)
                updateBassCoefficients(swBassBoostStrength)
                inputAudioFormat
            }
            else -> AudioFormat.NOT_SET
        }
    }

    private fun ensureDelayBuffers(sr: Int) {
        if (sr == allocatedSampleRate && vzDelayL.size > 1) return
        allocatedSampleRate = sr
        val scale = sr / 44100.0
        val vzLen = (sr * 0.007f).toInt().coerceAtLeast(32)
        vzDelayL = FloatArray(vzLen)
        vzDelayR = FloatArray(vzLen)
        vzIdx = 0

        val combLengthsBase = intArrayOf(1116, 1188, 1277, 1356)
        val stereoSpread = (23.0 * scale).toInt().coerceAtLeast(1)
        combL = Array(4) { i -> FloatArray((combLengthsBase[i] * scale).toInt().coerceAtLeast(64)) }
        combR = Array(4) { i -> FloatArray(((combLengthsBase[i] * scale).toInt() + stereoSpread).coerceAtLeast(64)) }
        combIdxL = IntArray(4)
        combIdxR = IntArray(4)
        combStoreL = FloatArray(4)
        combStoreR = FloatArray(4)

        val apLengthsBase = intArrayOf(556, 441)
        apL = Array(2) { i -> FloatArray((apLengthsBase[i] * scale).toInt().coerceAtLeast(32)) }
        apR = Array(2) { i -> FloatArray(((apLengthsBase[i] * scale).toInt() + stereoSpread).coerceAtLeast(32)) }
        apIdxL = IntArray(2)
        apIdxR = IntArray(2)
    }

    private fun updateBassCoefficients(strength: Int) {
        val clamped = strength.coerceIn(0, 1000)
        if (clamped == lastBassStrength && sampleRate == lastBassSampleRate) return
        lastBassStrength = clamped
        lastBassSampleRate = sampleRate
        if (clamped <= 0) {
            bbB0 = 1f; bbB1 = 0f; bbB2 = 0f; bbA1 = 0f; bbA2 = 0f
            return
        }
        val gainDb = (clamped / 1000.0) * 12.0
        val a = 10.0.pow(gainDb / 40.0)
        val fc = 95.0.coerceAtMost(sampleRate * 0.25)
        val w0 = 2.0 * PI * fc / sampleRate.toDouble()
        val cosw = cos(w0)
        val alpha = sin(w0) * 0.7071067811865476 // S = 1.0
        val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha
        val a0 = (a + 1.0) + (a - 1.0) * cosw + twoSqrtAAlpha
        if (abs(a0) < 1e-9) {
            bbB0 = 1f; bbB1 = 0f; bbB2 = 0f; bbA1 = 0f; bbA2 = 0f
            return
        }
        bbB0 = (a * ((a + 1.0) - (a - 1.0) * cosw + twoSqrtAAlpha) / a0).toFloat()
        bbB1 = (2.0 * a * ((a - 1.0) - (a + 1.0) * cosw) / a0).toFloat()
        bbB2 = (a * ((a + 1.0) - (a - 1.0) * cosw - twoSqrtAAlpha) / a0).toFloat()
        bbA1 = (-2.0 * ((a - 1.0) + (a + 1.0) * cosw) / a0).toFloat()
        bbA2 = (((a + 1.0) + (a - 1.0) * cosw - twoSqrtAAlpha) / a0).toFloat()
    }

    private fun processBassL(x: Float): Float {
        val y = bbB0 * x + bbB1 * bbX1L + bbB2 * bbX2L - bbA1 * bbY1L - bbA2 * bbY2L
        val safeY = if (y.isFinite()) y else x
        bbX2L = bbX1L; bbX1L = x
        bbY2L = bbY1L; bbY1L = safeY
        return safeY
    }

    private fun processBassR(x: Float): Float {
        val y = bbB0 * x + bbB1 * bbX1R + bbB2 * bbX2R - bbA1 * bbY1R - bbA2 * bbY2R
        val safeY = if (y.isFinite()) y else x
        bbX2R = bbX1R; bbX1R = x
        bbY2R = bbY1R; bbY1R = safeY
        return safeY
    }

    private fun reverbParamsFor(preset: ReverbPreset): ReverbParams = when (preset) {
        ReverbPreset.NONE -> REVERB_OFF
        ReverbPreset.SMALL_ROOM -> REVERB_ROOM
        ReverbPreset.MEDIUM_ROOM -> REVERB_STUDIO
        ReverbPreset.LARGE_ROOM -> REVERB_HALL
        ReverbPreset.LARGE_HALL -> REVERB_ARENA
        ReverbPreset.STADIUM -> REVERB_STADIUM
        ReverbPreset.CAVE -> REVERB_CAVE
        ReverbPreset.PLATE -> REVERB_PLATE
    }

    private fun processReverbSampleL(input: Float, feedback: Float, damp: Float): Float {
        val dampInv = 1f - damp
        val scaled = input * 0.025f
        var out = 0f
        for (i in 0 until 4) {
            val buf = combL[i]
            val idx = combIdxL[i]
            val delayed = buf[idx]
            val filt = delayed * dampInv + combStoreL[i] * damp
            combStoreL[i] = if (filt.isFinite()) filt else 0f
            buf[idx] = (scaled + combStoreL[i] * feedback).coerceIn(-2f, 2f)
            combIdxL[i] = if (idx + 1 >= buf.size) 0 else idx + 1
            out += delayed
        }
        for (i in 0 until 2) {
            val buf = apL[i]
            val idx = apIdxL[i]
            val bufOut = buf[idx]
            val nextVal = out + bufOut * 0.5f
            buf[idx] = nextVal.coerceIn(-2f, 2f)
            out = bufOut - out
            apIdxL[i] = if (idx + 1 >= buf.size) 0 else idx + 1
        }
        return if (out.isFinite()) out * 8f else 0f
    }

    private fun processReverbSampleR(input: Float, feedback: Float, damp: Float): Float {
        val dampInv = 1f - damp
        val scaled = input * 0.025f
        var out = 0f
        for (i in 0 until 4) {
            val buf = combR[i]
            val idx = combIdxR[i]
            val delayed = buf[idx]
            val filt = delayed * dampInv + combStoreR[i] * damp
            combStoreR[i] = if (filt.isFinite()) filt else 0f
            buf[idx] = (scaled + combStoreR[i] * feedback).coerceIn(-2f, 2f)
            combIdxR[i] = if (idx + 1 >= buf.size) 0 else idx + 1
            out += delayed
        }
        for (i in 0 until 2) {
            val buf = apR[i]
            val idx = apIdxR[i]
            val bufOut = buf[idx]
            val nextVal = out + bufOut * 0.5f
            buf[idx] = nextVal.coerceIn(-2f, 2f)
            out = bufOut - out
            apIdxR[i] = if (idx + 1 >= buf.size) 0 else idx + 1
        }
        return if (out.isFinite()) out * 8f else 0f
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
            val swBass = swBassBoostStrength.coerceIn(0, 1000)
            val swVirt = swVirtualizerStrength.coerceIn(0, 1000)
            val activeReverb = reverbPreset
            val revStrengthNorm = reverbStrength.coerceIn(0, 1000) / 1000f
            val revActive = activeReverb != ReverbPreset.NONE && revStrengthNorm > 0.005f

            // Fast bypass when completely neutral, still tapping PCM for real-time visualizer
            val isNeutral = boostPercent == 100 &&
                preampDb == 0f &&
                replayGainDb == 0f &&
                extraMb == 0 &&
                swBass == 0 &&
                swVirt == 0 &&
                !revActive &&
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

            if (swBass > 0) updateBassCoefficients(swBass)
            val revParams = if (revActive) reverbParamsFor(activeReverb) else REVERB_OFF
            val revWet = if (revActive) revParams.wetMax * revStrengthNorm else 0f
            val revDry = if (revActive) (1f - revWet * 0.30f) else 1f
            val vzAmount = swVirt / 1000f
            val vzWidth = 1f + vzAmount * 0.95f
            val vzCross = vzAmount * 0.22f
            val vzSize = vzDelayL.size

            val linearBoost = (boostPercent.coerceIn(0, 300) / 100f)
            val extraLoudnessDb = extraMb / 100f
            val loudnessFactor = if (swLoudnessFullGain) 1.0f else 0.35f
            val preampGain = 10.0.pow(
                ((preampDb.coerceIn(-12f, 12f) + replayGainDb.coerceIn(-12f, 12f) + extraLoudnessDb * loudnessFactor) / 20.0)
            ).toFloat()
            val clarityLift = if (voiceClarityEnabled) 1.18f else 1.0f
            val totalGain = linearBoost * preampGain * clarityLift
            val gainL = totalGain * (if (bal > 0f) (1f - bal) else 1f)
            val gainR = totalGain * (if (bal < 0f) (1f + bal) else 1f)
            val softLimitActive = totalGain > 1.05f || nightModeEnabled || swBass > 0 || revActive

            when (encoding) {
                C.ENCODING_PCM_16BIT -> {
                    if (channelCount == 2) {
                        while (inputBuffer.remaining() >= 4) {
                            var sL = inputBuffer.short / 32768f
                            var sR = inputBuffer.short / 32768f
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
                            if (swBass > 0) {
                                sL = processBassL(sL)
                                sR = processBassR(sR)
                            }
                            if (vzAmount > 0.005f && !mono) {
                                val mid = (sL + sR) * 0.5f
                                val side = (sL - sR) * 0.5f * vzWidth
                                val delL = vzDelayL[vzIdx]
                                val delR = vzDelayR[vzIdx]
                                vzDelayL[vzIdx] = sL
                                vzDelayR[vzIdx] = sR
                                vzIdx = if (vzIdx + 1 >= vzSize) 0 else vzIdx + 1
                                sL = mid + side + delR * vzCross
                                sR = mid - side - delL * vzCross
                            }
                            if (voiceClarityEnabled) {
                                val hL = sL - prevSampleL * 0.28f
                                val hR = sR - prevSampleR * 0.28f
                                prevSampleL = sL
                                prevSampleR = sR
                                sL = hL
                                sR = hR
                            }
                            if (revActive) {
                                val wetL = processReverbSampleL(sL, revParams.feedback, revParams.damping)
                                val wetR = processReverbSampleR(sR, revParams.feedback, revParams.damping)
                                sL = sL * revDry + wetL * revWet
                                sR = sR * revDry + wetR * revWet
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
                            val isPrimary = (chIdx % channelCount == 0)
                            if (swBass > 0 && isPrimary) {
                                processed = processBassL(processed)
                            }
                            if (voiceClarityEnabled) {
                                val prev = if (isPrimary) prevSampleL else prevSampleR
                                val high = processed - prev * 0.28f
                                if (isPrimary) prevSampleL = processed else prevSampleR = processed
                                processed = high
                            }
                            if (revActive && isPrimary) {
                                val wet = processReverbSampleL(processed, revParams.feedback, revParams.damping)
                                processed = processed * revDry + wet * revWet
                            }
                            processed *= totalGain
                            if (nightModeEnabled) processed = applyNightComp(processed)
                            processed = if (softLimitActive) softClip(processed) else processed.coerceIn(-1f, 1f)
                            if (isPrimary && spectrumAnalyzer.isActive) {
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
                            if (swBass > 0) {
                                sL = processBassL(sL)
                                sR = processBassR(sR)
                            }
                            if (vzAmount > 0.005f && !mono) {
                                val mid = (sL + sR) * 0.5f
                                val side = (sL - sR) * 0.5f * vzWidth
                                val delL = vzDelayL[vzIdx]
                                val delR = vzDelayR[vzIdx]
                                vzDelayL[vzIdx] = sL
                                vzDelayR[vzIdx] = sR
                                vzIdx = if (vzIdx + 1 >= vzSize) 0 else vzIdx + 1
                                sL = mid + side + delR * vzCross
                                sR = mid - side - delL * vzCross
                            }
                            if (voiceClarityEnabled) {
                                val hL = sL - prevSampleL * 0.28f
                                val hR = sR - prevSampleR * 0.28f
                                prevSampleL = sL
                                prevSampleR = sR
                                sL = hL
                                sR = hR
                            }
                            if (revActive) {
                                val wetL = processReverbSampleL(sL, revParams.feedback, revParams.damping)
                                val wetR = processReverbSampleR(sR, revParams.feedback, revParams.damping)
                                sL = sL * revDry + wetL * revWet
                                sR = sR * revDry + wetR * revWet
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
                            val isPrimary = (chIdx % channelCount == 0)
                            if (swBass > 0 && isPrimary) {
                                processed = processBassL(processed)
                            }
                            if (voiceClarityEnabled) {
                                val prev = if (isPrimary) prevSampleL else prevSampleR
                                val high = processed - prev * 0.28f
                                if (isPrimary) prevSampleL = processed else prevSampleR = processed
                                processed = high
                            }
                            if (revActive && isPrimary) {
                                val wet = processReverbSampleL(processed, revParams.feedback, revParams.damping)
                                processed = processed * revDry + wet * revWet
                            }
                            processed *= totalGain
                            if (nightModeEnabled) processed = applyNightComp(processed)
                            processed = if (softLimitActive) softClip(processed) else processed.coerceIn(-1f, 1f)
                            if (isPrimary && spectrumAnalyzer.isActive) {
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
        val stride = channelCount.coerceAtLeast(1) * 4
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

    private fun clearDspStates() {
        prevSampleL = 0f
        prevSampleR = 0f
        bbX1L = 0f; bbX2L = 0f; bbY1L = 0f; bbY2L = 0f
        bbX1R = 0f; bbX2R = 0f; bbY1R = 0f; bbY2R = 0f
        vzDelayL.fill(0f)
        vzDelayR.fill(0f)
        vzIdx = 0
        for (i in 0 until 4) {
            combL[i].fill(0f)
            combR[i].fill(0f)
            combIdxL[i] = 0
            combIdxR[i] = 0
            combStoreL[i] = 0f
            combStoreR[i] = 0f
        }
        for (i in 0 until 2) {
            apL[i].fill(0f)
            apR[i].fill(0f)
            apIdxL[i] = 0
            apIdxR[i] = 0
        }
        decimateCounter = 0
    }

    override fun onFlush() {
        clearDspStates()
        spectrumAnalyzer.reset()
    }

    override fun onReset() {
        clearDspStates()
        spectrumAnalyzer.reset()
    }

    private fun softClip(x: Float): Float {
        if (!x.isFinite()) return 0f
        if (abs(x) <= 0.65f) return x
        return tanh(x.toDouble()).toFloat().coerceIn(-0.995f, 0.995f)
    }

    private data class ReverbParams(
        val feedback: Float,
        val damping: Float,
        val wetMax: Float,
    )

    private companion object {
        val REVERB_OFF = ReverbParams(0f, 0f, 0f)
        val REVERB_ROOM = ReverbParams(0.74f, 0.35f, 0.42f)
        val REVERB_STUDIO = ReverbParams(0.79f, 0.42f, 0.48f)
        val REVERB_HALL = ReverbParams(0.86f, 0.28f, 0.56f)
        val REVERB_ARENA = ReverbParams(0.90f, 0.22f, 0.62f)
        val REVERB_STADIUM = ReverbParams(0.93f, 0.18f, 0.68f)
        val REVERB_CAVE = ReverbParams(0.95f, 0.45f, 0.74f)
        val REVERB_PLATE = ReverbParams(0.83f, 0.14f, 0.54f)
    }
}
