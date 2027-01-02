package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.model.CustomEqPreset
import com.example.data.model.EqualizerPreset
import com.example.data.model.EqualizerUiState
import com.example.data.model.ReverbPreset
import com.example.data.model.VisualizerStyle
import com.example.player.RecompDiagnostics
import com.example.player.VisualizerFrame
import com.example.ui.components.RedesignedEqualizerPanel
import com.example.ui.theme.VeloSharedTopBar
import kotlinx.coroutines.flow.StateFlow

/**
 * Dedicated Studio DSP & Equalizer screen backed by the shared [RedesignedEqualizerPanel]
 * (identical curve, presets, custom presets, A/B compare, balance, mono, vocal-reduce,
 * loudness enhancer, output device switcher, and 300% boost as the video player sheet).
 */
@Composable
fun EqScreen(
    eqState: EqualizerUiState,
    customPresets: List<CustomEqPreset> = emptyList(),
    outputDeviceLabel: String = "Phone Speaker",
    isPlaying: Boolean,
    isMuted: Boolean,
    skipSilence: Boolean,
    pitch: Float,
    visualizerEnabled: Boolean,
    visualizerStyle: VisualizerStyle,
    visualizerSensitivity: Float,
    visualizerFramesFlow: StateFlow<VisualizerFrame>,
    isScreenOn: Boolean,
    bottomContentPadding: Dp,
    onBoostChange: (Int) -> Unit,
    onBoostDrag: ((Int) -> Unit)? = null,
    onBoostCommit: ((Int) -> Unit)? = null,
    onEqDrag: ((EqualizerUiState) -> Unit)? = null,
    onEqCommit: ((EqualizerUiState) -> Unit)? = null,
    onToggleMute: () -> Unit,
    onToggleEq: (Boolean) -> Unit,
    onSetCompareBypass: (Boolean) -> Unit = {},
    onSelectPreset: (EqualizerPreset) -> Unit,
    onApplyCustomPreset: (CustomEqPreset) -> Unit = {},
    onSaveCustomPreset: (String) -> Unit = {},
    onRenameCustomPreset: (String, String) -> Unit = { _, _ -> },
    onDeleteCustomPreset: (String) -> Unit = {},
    onUpdateBand: (Int, Float) -> Unit,
    onUpdateBass: (Int) -> Unit,
    onUpdateVirtualizer: (Int) -> Unit,
    onUpdatePreamp: (Float) -> Unit,
    onUpdateLoudnessGainMb: (Int) -> Unit = {},
    onUpdateStereoBalance: (Float) -> Unit = {},
    onToggleMono: (Boolean) -> Unit = {},
    onToggleVocalReduce: (Boolean) -> Unit = {},
    onTogglePerMediaMemory: (Boolean) -> Unit = {},
    onSelectReverb: (ReverbPreset) -> Unit,
    onUpdateReverbStrength: (Int) -> Unit = {},
    onToggleVoiceClarity: (Boolean) -> Unit,
    onToggleNightMode: (Boolean) -> Unit,
    onToggleSkipSilence: (Boolean) -> Unit,
    onPitchChange: (Float) -> Unit,
    onPitchDrag: ((Float) -> Unit)? = null,
    onResetEq: () -> Unit,
    onOpenSettings: () -> Unit,
    onPersistEqNow: () -> Unit = {},
    onSetMeterActive: ((Boolean) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    RecompDiagnostics.record("EqScreen")
    Column(modifier = modifier.fillMaxSize()) {
        VeloSharedTopBar(
            title = "Equalizer & Boost",
            subtitle = "10-Band Curve • 300% Boost • Studio DSP",
            showLogo = true,
        )
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 12.dp,
                bottom = bottomContentPadding + 16.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "redesigned_eq_panel") {
                RedesignedEqualizerPanel(
                    eqState = eqState,
                    customPresets = customPresets,
                    isPlaying = isPlaying,
                    isMuted = isMuted,
                    skipSilence = skipSilence,
                    pitch = pitch,
                    visualizerFramesFlow = visualizerFramesFlow,
                    outputDeviceLabel = outputDeviceLabel,
                    onBoostChange = onBoostChange,
                    onBoostDrag = onBoostDrag,
                    onBoostCommit = onBoostCommit,
                    onEqDrag = onEqDrag,
                    onEqCommit = onEqCommit,
                    onToggleMute = onToggleMute,
                    onToggleEq = onToggleEq,
                    onSetCompareBypass = onSetCompareBypass,
                    onSelectPreset = onSelectPreset,
                    onApplyCustomPreset = onApplyCustomPreset,
                    onSaveCustomPreset = onSaveCustomPreset,
                    onRenameCustomPreset = onRenameCustomPreset,
                    onDeleteCustomPreset = onDeleteCustomPreset,
                    onUpdateBand = onUpdateBand,
                    onUpdateBass = onUpdateBass,
                    onUpdateVirtualizer = onUpdateVirtualizer,
                    onUpdatePreamp = onUpdatePreamp,
                    onUpdateLoudnessGainMb = onUpdateLoudnessGainMb,
                    onUpdateStereoBalance = onUpdateStereoBalance,
                    onToggleMono = onToggleMono,
                    onToggleVocalReduce = onToggleVocalReduce,
                    onTogglePerMediaMemory = onTogglePerMediaMemory,
                    onSelectReverb = onSelectReverb,
                    onUpdateReverbStrength = onUpdateReverbStrength,
                    onToggleVoiceClarity = onToggleVoiceClarity,
                    onToggleNightMode = onToggleNightMode,
                    onToggleSkipSilence = onToggleSkipSilence,
                    onPitchChange = onPitchChange,
                    onPitchDrag = onPitchDrag,
                    onResetEq = onResetEq,
                    onPersistEqNow = onPersistEqNow,
                    onSetMeterActive = onSetMeterActive,
                )
            }
        }
    }
}
