package com.example.player

import android.media.audiofx.AudioEffect
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.PresetReverb
import android.media.audiofx.Virtualizer
import com.example.data.model.EqualizerUiState
import com.example.data.model.ReverbPreset
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID
import kotlin.math.roundToInt

data class EffectSupport(
    val equalizer: Boolean = true,
    val bassBoost: Boolean = true,
    val virtualizer: Boolean = true,
    val loudnessEnhancer: Boolean = true,
    val presetReverb: Boolean = true,
)

/**
 * Dual-layer AudioFX engine binding Android Equalizer (10-band mapped),
 * BassBoost, Virtualizer, LoudnessEnhancer (+15dB turbo headroom above 100%),
 * and real-time software DSP fallbacks + Schroeder Reverb inside [BoostAudioProcessor].
 */
class AudioFxEngine(
    val boostProcessor: BoostAudioProcessor = BoostAudioProcessor(),
) {
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var presetReverb: PresetReverb? = null

    @Volatile
    private var attachedSessionId: Int = 0
    @Volatile
    private var currentState: EqualizerUiState = EqualizerUiState()
    @Volatile
    private var replayGainEnabled: Boolean = true

    private var equalizerUnsupported: Boolean = false
    @Volatile private var bassBoostUnsupported: Boolean = false
    @Volatile private var virtualizerUnsupported: Boolean = false
    @Volatile private var loudnessEnhancerUnsupported: Boolean = false
    @Volatile private var presetReverbUnsupported: Boolean = false

    private val fxExecutor = java.util.concurrent.Executors.newSingleThreadExecutor { r ->
        Thread(r, "VeloPlay-AudioFx").apply { isDaemon = true }
    }
    private val supportedEffects: List<AudioEffect.Descriptor> by lazy {
        runCatching { AudioEffect.queryEffects()?.toList().orEmpty() }.getOrDefault(emptyList())
    }

    val visualizerFrames = boostProcessor.spectrumAnalyzer.frames

    var hardwareSupported: Boolean = true
        private set

    private val _effectSupportFlow = MutableStateFlow(EffectSupport())
    val effectSupportFlow: StateFlow<EffectSupport> = _effectSupportFlow.asStateFlow()

    private fun isHwBassBoostOk(): Boolean =
        !bassBoostUnsupported && isEffectSupported(AudioEffect.EFFECT_TYPE_BASS_BOOST)

    private fun isHwVirtualizerOk(): Boolean =
        !virtualizerUnsupported && isEffectSupported(AudioEffect.EFFECT_TYPE_VIRTUALIZER)

    private fun isHwLoudnessOk(): Boolean =
        !loudnessEnhancerUnsupported && isEffectSupported(EFFECT_TYPE_LOUDNESS_ENHANCER_UUID)

    private fun isHwReverbOk(): Boolean =
        !presetReverbUnsupported && isEffectSupported(AudioEffect.EFFECT_TYPE_PRESET_REVERB)

    private fun publishSupport() {
        val eqOk = !equalizerUnsupported && isEffectSupported(AudioEffect.EFFECT_TYPE_EQUALIZER)
        val bbOk = isHwBassBoostOk()
        val vzOk = isHwVirtualizerOk()
        val leOk = isHwLoudnessOk()
        // Reverb runs via Media3 BoostAudioProcessor Schroeder DSP on every device so intensity works universally.
        val prOk = isHwReverbOk()
        hardwareSupported = eqOk
        _effectSupportFlow.value = EffectSupport(
            equalizer = eqOk,
            bassBoost = bbOk,
            virtualizer = vzOk,
            loudnessEnhancer = leOk,
            presetReverb = prOk,
        )
    }

    private fun isEffectSupported(typeUuid: UUID): Boolean {
        return supportedEffects.any { descriptor -> descriptor.type == typeUuid }
    }

    private fun ensureEqualizer(sessionId: Int): Equalizer? {
        equalizer?.let { return it }
        if (sessionId == 0 || equalizerUnsupported) return null
        if (!isEffectSupported(AudioEffect.EFFECT_TYPE_EQUALIZER)) {
            equalizerUnsupported = true
            publishSupport()
            return null
        }
        val created = runCatching { Equalizer(0, sessionId) }.getOrNull()
        if (created == null) {
            equalizerUnsupported = true
        } else {
            equalizer = created
        }
        publishSupport()
        return created
    }

    private fun ensureBassBoost(sessionId: Int): BassBoost? {
        bassBoost?.let { return it }
        if (sessionId == 0 || bassBoostUnsupported) return null
        if (!isEffectSupported(AudioEffect.EFFECT_TYPE_BASS_BOOST)) {
            bassBoostUnsupported = true
            publishSupport()
            return null
        }
        val created = runCatching { BassBoost(0, sessionId) }.getOrNull()
        if (created == null) {
            bassBoostUnsupported = true
            publishSupport()
        } else {
            bassBoost = created
        }
        return created
    }

    private fun ensureVirtualizer(sessionId: Int): Virtualizer? {
        virtualizer?.let { return it }
        if (sessionId == 0 || virtualizerUnsupported) return null
        if (!isEffectSupported(AudioEffect.EFFECT_TYPE_VIRTUALIZER)) {
            virtualizerUnsupported = true
            publishSupport()
            return null
        }
        val created = runCatching { Virtualizer(0, sessionId) }.getOrNull()
        if (created == null) {
            virtualizerUnsupported = true
            publishSupport()
        } else {
            virtualizer = created
        }
        return created
    }

    private fun ensureLoudnessEnhancer(sessionId: Int): LoudnessEnhancer? {
        loudnessEnhancer?.let { return it }
        if (sessionId == 0 || loudnessEnhancerUnsupported) return null
        if (!isEffectSupported(EFFECT_TYPE_LOUDNESS_ENHANCER_UUID)) {
            loudnessEnhancerUnsupported = true
            publishSupport()
            return null
        }
        val created = runCatching { LoudnessEnhancer(sessionId) }.getOrNull()
        if (created == null) {
            loudnessEnhancerUnsupported = true
            publishSupport()
        } else {
            loudnessEnhancer = created
        }
        return created
    }

    fun setVisualizerEnabled(enabled: Boolean) {
        boostProcessor.spectrumAnalyzer.enabled = enabled
        if (!enabled) boostProcessor.spectrumAnalyzer.reset()
    }

    fun setVisualizerVisible(visible: Boolean) {
        boostProcessor.spectrumAnalyzer.visible = visible
        if (!visible) boostProcessor.spectrumAnalyzer.reset()
    }

    fun setScreenOn(screenOn: Boolean) {
        boostProcessor.spectrumAnalyzer.screenOn = screenOn
        if (!screenOn) boostProcessor.spectrumAnalyzer.reset()
    }

    fun setReplayGainEnabled(enabled: Boolean) {
        replayGainEnabled = enabled
        boostProcessor.replayGainDb = if (enabled) currentState.replayGainDb else 0f
    }

    fun attachToSession(sessionId: Int) {
        if (sessionId == 0 || sessionId == attachedSessionId) return
        fxExecutor.execute {
            runCatching {
                releaseInternal()
                attachedSessionId = sessionId
                publishSupport()
                applySoftParamsImmediate(currentState)
                applyHardwareEffects(currentState)
            }
        }
    }

    /**
     * Lock-free immediate update for real-time software DSP parameters while dragging sliders.
     * Zero allocations and zero Binder IPC.
     */
    fun applySoftParamsImmediate(state: EqualizerUiState) {
        val hwBbOk = isHwBassBoostOk() && attachedSessionId != 0
        val hwVzOk = isHwVirtualizerOk() && attachedSessionId != 0
        val hwLeOk = isHwLoudnessOk() && attachedSessionId != 0

        boostProcessor.boostPercent = state.volumeBoostPercent.coerceIn(0, 300)
        boostProcessor.preampDb = if (state.enabled) state.preampDb.coerceIn(-12f, 12f) else 0f
        boostProcessor.replayGainDb = if (replayGainEnabled) state.replayGainDb.coerceIn(-12f, 12f) else 0f
        boostProcessor.nightModeEnabled = state.nightMode
        boostProcessor.voiceClarityEnabled = state.voiceClarity
        boostProcessor.stereoBalance = state.stereoBalance.coerceIn(-1f, 1f)
        boostProcessor.monoEnabled = state.monoEnabled
        boostProcessor.vocalReduceEnabled = state.enabled && state.vocalReduceEnabled
        boostProcessor.extraLoudnessGainMb = if (state.enabled) state.loudnessEnhancerGainMb.coerceIn(0, 1200) else 0
        boostProcessor.swLoudnessFullGain = !hwLeOk
        boostProcessor.swBassBoostStrength = if (state.enabled && !hwBbOk) state.bassBoost.coerceIn(0, 1000) else 0
        boostProcessor.swVirtualizerStrength = if (state.enabled && !hwVzOk) state.virtualizer.coerceIn(0, 1000) else 0
        boostProcessor.reverbPreset = if (state.enabled) state.reverbPreset else ReverbPreset.NONE
        boostProcessor.reverbStrength = state.reverbStrength.coerceIn(0, 1000)
    }

    fun applyState(state: EqualizerUiState) {
        currentState = state
        applySoftParamsImmediate(state)
        fxExecutor.execute {
            runCatching { applyHardwareEffects(state) }
        }
    }

    private fun applyHardwareEffects(state: EqualizerUiState) {
        val sessionId = attachedSessionId
        if (sessionId == 0) return

        val eqNeeded = state.enabled && (state.bandLevelsDb.any { it != 0f } || state.voiceClarity)
        val eq = if (eqNeeded) ensureEqualizer(sessionId) else equalizer
        if (eq != null) {
            runCatching {
                eq.enabled = state.enabled
                val numBands = eq.numberOfBands.toInt()
                val range = eq.bandLevelRange
                val minMb = range[0].toInt()
                val maxMb = range[1].toInt()
                for (i in 0 until numBands) {
                    val mappedDb = interpolateBandDb(state, i, numBands)
                    val safeDb = if (mappedDb.isFinite()) mappedDb else 0f
                    val mb = (safeDb * 100f).roundToInt().coerceIn(minMb, maxMb).toShort()
                    eq.setBandLevel(i.toShort(), mb)
                }
            }
        }
        runCatching {
            if (state.enabled && state.bassBoost > 0 && isHwBassBoostOk()) {
                val bb = ensureBassBoost(sessionId)
                if (bb != null) {
                    bb.enabled = true
                    if (bb.strengthSupported) {
                        bb.setStrength(state.bassBoost.coerceIn(0, 1000).toShort())
                        boostProcessor.swBassBoostStrength = 0
                    } else {
                        // Hardware BassBoost doesn't support variable strength; fall back permanently to SW low-shelf
                        bb.enabled = false
                        bassBoostUnsupported = true
                        publishSupport()
                        boostProcessor.swBassBoostStrength = state.bassBoost.coerceIn(0, 1000)
                    }
                } else {
                    boostProcessor.swBassBoostStrength = state.bassBoost.coerceIn(0, 1000)
                }
            } else {
                bassBoost?.enabled = false
                if (!state.enabled) boostProcessor.swBassBoostStrength = 0
            }
        }
        runCatching {
            if (state.enabled && state.virtualizer > 0 && isHwVirtualizerOk()) {
                val vz = ensureVirtualizer(sessionId)
                if (vz != null) {
                    vz.enabled = true
                    if (vz.strengthSupported) {
                        vz.setStrength(state.virtualizer.coerceIn(0, 1000).toShort())
                        boostProcessor.swVirtualizerStrength = 0
                    } else {
                        vz.enabled = false
                        virtualizerUnsupported = true
                        publishSupport()
                        boostProcessor.swVirtualizerStrength = state.virtualizer.coerceIn(0, 1000)
                    }
                } else {
                    boostProcessor.swVirtualizerStrength = state.virtualizer.coerceIn(0, 1000)
                }
            } else {
                virtualizer?.enabled = false
                if (!state.enabled) boostProcessor.swVirtualizerStrength = 0
            }
        }
        runCatching {
            val boostOver100 = (state.volumeBoostPercent - 100).coerceIn(0, 200)
            val manualGainMb = if (state.enabled) state.loudnessEnhancerGainMb.coerceIn(0, 1200) else 0
            val combinedGainMb = (boostOver100 * 6 + manualGainMb).coerceIn(0, 1600)
            if (combinedGainMb > 0 && isHwLoudnessOk()) {
                val le = ensureLoudnessEnhancer(sessionId)
                if (le != null) {
                    le.setTargetGain(combinedGainMb)
                    le.enabled = true
                    boostProcessor.swLoudnessFullGain = false
                } else {
                    boostProcessor.swLoudnessFullGain = true
                }
            } else {
                loudnessEnhancer?.let { le ->
                    le.setTargetGain(0)
                    le.enabled = false
                }
                boostProcessor.swLoudnessFullGain = !isHwLoudnessOk()
            }
        }
        // Keep hardware PresetReverb disabled because software Schroeder Reverb inside BoostAudioProcessor
        // handles all presets (including Stadium & Cave) plus smooth 0%..100% intensity without double-reverb.
        runCatching {
            presetReverb?.enabled = false
        }
    }

    fun setMuted(muted: Boolean) {
        boostProcessor.muted = muted
    }

    fun setVolumeBoostOnly(percent: Int) {
        applyState(currentState.copy(volumeBoostPercent = percent.coerceIn(0, 300)))
    }

    private fun interpolateBandDb(state: EqualizerUiState, hwBandIdx: Int, numHwBands: Int): Float {
        if (state.bandLevelsDb.isEmpty()) return 0f
        if (numHwBands <= 1) return state.bandLevelsDb.first()
        val pos = hwBandIdx.toFloat() / (numHwBands - 1).toFloat() * (state.bandLevelsDb.size - 1)
        val lo = pos.toInt().coerceIn(0, state.bandLevelsDb.lastIndex)
        val hi = (lo + 1).coerceIn(0, state.bandLevelsDb.lastIndex)
        val frac = pos - lo
        var db = state.bandLevelsDb[lo] * (1f - frac) + state.bandLevelsDb[hi] * frac
        if (state.voiceClarity) {
            val norm = hwBandIdx.toFloat() / (numHwBands - 1).toFloat()
            if (norm in 0.4f..0.8f) db += 3.5f
        }
        return db
    }

    fun release() {
        fxExecutor.execute {
            releaseInternal()
        }
    }

    private fun releaseInternal() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { virtualizer?.release() }
        runCatching { loudnessEnhancer?.release() }
        runCatching { presetReverb?.release() }
        equalizer = null
        bassBoost = null
        virtualizer = null
        loudnessEnhancer = null
        presetReverb = null
        attachedSessionId = 0
    }

    private companion object {
        val EFFECT_TYPE_LOUDNESS_ENHANCER_UUID: UUID =
            UUID.fromString("fe3199be-aed0-413f-87bb-11260eb63cf1")
    }
}
