package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.model.EqualizerPreset
import com.example.data.model.EqualizerUiState
import com.example.data.model.ReverbPreset
import com.example.data.model.VisualizerStyle
import com.example.player.RecompDiagnostics
import com.example.player.VisualizerFrame
import com.example.ui.components.AudioWaveformVisualizer
import com.example.ui.components.HighEqualizerCard
import com.example.ui.components.VolumeBoostCard
import kotlinx.coroutines.flow.StateFlow

/**
 * Dedicated Studio DSP & Equalizer screen moved from the former ToolsScreen.
 * Video-to-Audio conversion and Sleep Timer now live in the Tools hub.
 */
@Composable
fun EqScreen(
    eqState: EqualizerUiState,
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
    onSelectPreset: (EqualizerPreset) -> Unit,
    onUpdateBand: (Int, Float) -> Unit,
    onUpdateBass: (Int) -> Unit,
    onUpdateVirtualizer: (Int) -> Unit,
    onUpdatePreamp: (Float) -> Unit,
    onSelectReverb: (ReverbPreset) -> Unit,
    onToggleVoiceClarity: (Boolean) -> Unit,
    onToggleNightMode: (Boolean) -> Unit,
    onToggleSkipSilence: (Boolean) -> Unit,
    onPitchChange: (Float) -> Unit,
    onResetEq: () -> Unit,
    onOpenSettings: () -> Unit,
    onPersistEqNow: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    RecompDiagnostics.record("EqScreen")
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 12.dp,
            bottom = bottomContentPadding,
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Studio DSP & EQ", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "300% Boost • 10-Band Equalizer • Live Spectrum",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.testTag("eq_open_settings_btn"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Open Settings",
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }

        // Live Real-Time Audio Spectrum Card
        if (visualizerEnabled) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "Live Spectrum Monitor",
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                if (isPlaying) "ACTIVE" else "IDLE",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isPlaying) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        AudioWaveformVisualizer(
                            framesFlow = visualizerFramesFlow,
                            isPlaying = isPlaying,
                            style = if (visualizerStyle == VisualizerStyle.RADIAL) VisualizerStyle.BARS else visualizerStyle,
                            primaryColor = MaterialTheme.colorScheme.primary,
                            secondaryColor = MaterialTheme.colorScheme.secondary,
                            sensitivity = visualizerSensitivity,
                            isScreenOn = isScreenOn,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(68.dp),
                        )
                    }
                }
            }
        }

        // 300% Turbo Volume Boost Card
        item {
            VolumeBoostCard(
                boostPercent = eqState.volumeBoostPercent,
                isMuted = isMuted,
                onBoostChange = onBoostChange,
                onToggleMute = onToggleMute,
                onPersistEqNow = onPersistEqNow,
                onBoostDrag = onBoostDrag,
                onBoostCommit = onBoostCommit,
            )
        }

        // 10-Band High Equalizer
        item {
            HighEqualizerCard(
                eqState = eqState,
                skipSilence = skipSilence,
                pitch = pitch,
                onToggleEq = onToggleEq,
                onSelectPreset = onSelectPreset,
                onUpdateBand = onUpdateBand,
                onUpdateBass = onUpdateBass,
                onUpdateVirtualizer = onUpdateVirtualizer,
                onUpdatePreamp = onUpdatePreamp,
                onSelectReverb = onSelectReverb,
                onToggleVoiceClarity = onToggleVoiceClarity,
                onToggleNightMode = onToggleNightMode,
                onToggleSkipSilence = onToggleSkipSilence,
                onPitchChange = onPitchChange,
                onResetEq = onResetEq,
                onPersistEqNow = onPersistEqNow,
                onEqDrag = onEqDrag,
                onEqCommit = onEqCommit,
            )
        }
    }
}
