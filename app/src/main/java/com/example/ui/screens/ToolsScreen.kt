package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.model.EqualizerPreset
import com.example.data.model.EqualizerUiState
import com.example.data.model.MediaItemData
import com.example.data.model.ReverbPreset
import com.example.data.model.VisualizerStyle
import com.example.player.AudioConversionResult
import com.example.player.RecompDiagnostics
import com.example.player.VisualizerFrame
import com.example.ui.ConversionUiState
import com.example.ui.components.AudioWaveformVisualizer
import com.example.ui.components.HighEqualizerCard
import com.example.ui.components.VideoToAudioConverterCard
import com.example.ui.components.VolumeBoostCard
import kotlinx.coroutines.flow.StateFlow

/**
 * Focused Studio DSP & Equalizer hub.
 * All general app preferences (themes, visualizer style, gestures, vault, subtitles, playback)
 * live inside the dedicated SettingsScreen.
 */
@Composable
fun ToolsScreen(
    eqState: EqualizerUiState,
    isPlaying: Boolean,
    isMuted: Boolean,
    skipSilence: Boolean,
    pitch: Float,
    sleepTimerRemainingSec: Int,
    sleepAtEndOfTrack: Boolean,
    videos: List<MediaItemData>,
    conversionState: ConversionUiState,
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
    onStartConvertVideo: (MediaItemData) -> Unit,
    onPickVideoToConvert: () -> Unit,
    onCancelConversion: () -> Unit,
    onResetConversion: () -> Unit,
    onPlayConvertedAudio: (AudioConversionResult) -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenSettings: () -> Unit,
    onPersistEqNow: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    RecompDiagnostics.record("ToolsScreen")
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
                        "300% Boost • 10-Band Equalizer • Sleep Timer",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.testTag("tools_open_settings_btn"),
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
                                color = if (isPlaying) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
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

        // Video to Audio (.m4a AAC) Lossless Extractor Card
        item {
            VideoToAudioConverterCard(
                videos = videos,
                conversionState = conversionState,
                onStartConvert = onStartConvertVideo,
                onPickVideoFile = onPickVideoToConvert,
                onCancel = onCancelConversion,
                onReset = onResetConversion,
                onPlayConverted = onPlayConvertedAudio,
            )
        }

        // Sleep Timer Card
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                onClick = onOpenSleepTimer,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tools_sleep_timer_card"),
            ) {
                Row(
                    modifier = Modifier.padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.secondaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Bedtime, null, tint = MaterialTheme.colorScheme.secondary)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Sleep Timer", style = MaterialTheme.typography.titleMedium)
                        val status = when {
                            sleepTimerRemainingSec > 0 -> {
                                val m = sleepTimerRemainingSec / 60
                                val s = sleepTimerRemainingSec % 60
                                "Active • %02d:%02d remaining".format(m, s)
                            }
                            sleepAtEndOfTrack -> "Active • End of current track"
                            else -> "Auto-pause playback after a set duration"
                        }
                        Text(
                            text = status,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (sleepTimerRemainingSec > 0 || sleepAtEndOfTrack) {
                                MaterialTheme.colorScheme.secondary
                            } else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text("Configure", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}
