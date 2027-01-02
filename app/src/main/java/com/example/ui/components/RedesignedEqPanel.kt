package com.example.ui.components

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import com.example.ui.util.safeRoundToInt
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.CustomEqPreset
import com.example.data.model.EqualizerPreset
import com.example.data.model.EqualizerPresets
import com.example.data.model.EqualizerUiState
import com.example.data.model.ReverbPreset
import com.example.player.VisualizerFrame
import com.example.ui.theme.LocalAppTheme
import com.example.ui.theme.ThemedSurfaceCard
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Shared redesigned Studio Equalizer panel used identically inside:
 * - Full-screen [com.example.ui.screens.EqScreen]
 * - Video player [ProAudioBottomSheet]
 *
 * Fast-path performance guarantees:
 * - Smooth curve + 10 draggable nodes rendered in a single [Canvas].
 * - Band drags update local draft state and call debounced (~30ms) [onEqDrag]; persisted on release via [onEqCommit].
 * - Live level meter collects [visualizerFramesFlow] strictly while this composable is visible.
 */
@OptIn(ExperimentalLayoutApi::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun RedesignedEqualizerPanel(
    eqState: EqualizerUiState,
    customPresets: List<CustomEqPreset>,
    isPlaying: Boolean,
    isMuted: Boolean,
    skipSilence: Boolean,
    pitch: Float,
    visualizerFramesFlow: StateFlow<VisualizerFrame>?,
    outputDeviceLabel: String,
    onBoostChange: (Int) -> Unit,
    onBoostDrag: ((Int) -> Unit)? = null,
    onBoostCommit: ((Int) -> Unit)? = null,
    onEqDrag: ((EqualizerUiState) -> Unit)? = null,
    onEqCommit: ((EqualizerUiState) -> Unit)? = null,
    onToggleMute: () -> Unit,
    onToggleEq: (Boolean) -> Unit,
    onSetCompareBypass: (Boolean) -> Unit,
    onSelectPreset: (EqualizerPreset) -> Unit,
    onApplyCustomPreset: (CustomEqPreset) -> Unit,
    onSaveCustomPreset: (String) -> Unit,
    onRenameCustomPreset: (String, String) -> Unit,
    onDeleteCustomPreset: (String) -> Unit,
    onUpdateBand: (Int, Float) -> Unit,
    onUpdateBass: (Int) -> Unit,
    onUpdateVirtualizer: (Int) -> Unit,
    onUpdatePreamp: (Float) -> Unit,
    onUpdateLoudnessGainMb: (Int) -> Unit,
    onUpdateStereoBalance: (Float) -> Unit,
    onToggleMono: (Boolean) -> Unit,
    onToggleVocalReduce: (Boolean) -> Unit,
    onTogglePerMediaMemory: (Boolean) -> Unit,
    onSelectReverb: (ReverbPreset) -> Unit,
    onUpdateReverbStrength: (Int) -> Unit = {},
    onToggleVoiceClarity: (Boolean) -> Unit,
    onToggleNightMode: (Boolean) -> Unit,
    onToggleSkipSilence: (Boolean) -> Unit,
    onPitchChange: (Float) -> Unit,
    onPitchDrag: ((Float) -> Unit)? = null,
    onResetEq: () -> Unit,
    onPersistEqNow: () -> Unit = {},
    onSetMeterActive: ((Boolean) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val theme = LocalAppTheme.current
    val context = LocalContext.current

    var draftState by remember { mutableStateOf(eqState) }
    var isDragging by remember { mutableStateOf(false) }
    var activeBandIndex by remember { mutableIntStateOf(-1) }
    var compareBypass by remember { mutableStateOf(false) }
    var showClassicSliders by remember { mutableStateOf(false) }

    var showSaveDialog by remember { mutableStateOf(false) }
    var presetNameInput by remember { mutableStateOf("") }
    var editingPreset by remember { mutableStateOf<CustomEqPreset?>(null) }

    LaunchedEffect(eqState) {
        if (!isDragging) draftState = eqState
    }

    // Activate live level meter strictly while this EQ UI is visible
    DisposableEffect(Unit) {
        onSetMeterActive?.invoke(true)
        onDispose {
            onSetMeterActive?.invoke(false)
            if (compareBypass) onSetCompareBypass(false)
        }
    }

    val active = if (isDragging) draftState else eqState
    val effectiveEnabled = active.enabled && !compareBypass

    fun pushDrag(next: EqualizerUiState) {
        isDragging = true
        draftState = next
        if (compareBypass) {
            compareBypass = false
            onSetCompareBypass(false)
        }
        onEqDrag?.invoke(next)
    }

    fun pushCommit(next: EqualizerUiState) {
        isDragging = false
        activeBandIndex = -1
        draftState = next
        if (onEqCommit != null) {
            onEqCommit(next)
        } else {
            onPersistEqNow()
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 1. Top Control Strip: Big On/Off + A/B Compare + Curve/Sliders + Reset
        ThemedSurfaceCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Equalizer,
                        contentDescription = null,
                        tint = if (effectiveEnabled) theme.colors.primary else theme.colors.onSurfaceVariant,
                        modifier = Modifier.size(22.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (compareBypass) "Bypassed (Original)" else active.presetName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = theme.colors.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (active.hardwareSupported) "10-Band DSP + Hardware FX" else "10-Band PCM DSP",
                            style = MaterialTheme.typography.labelSmall,
                            color = theme.colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Switch(
                        checked = active.enabled,
                        onCheckedChange = {
                            if (compareBypass) {
                                compareBypass = false
                                onSetCompareBypass(false)
                            }
                            onToggleEq(it)
                        },
                        modifier = Modifier.testTag("eq_master_switch"),
                    )
                }

                // Live compact level meter (only while EQ UI is mounted)
                if (visualizerFramesFlow != null) {
                    CompactEqLevelMeter(
                        framesFlow = visualizerFramesFlow,
                        isPlaying = isPlaying && !isMuted,
                        accentColor = if (compareBypass) theme.colors.onSurfaceVariant else theme.colors.primary,
                        peakColor = theme.colors.error,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilterChip(
                        selected = compareBypass,
                        onClick = {
                            val nextBypass = !compareBypass
                            compareBypass = nextBypass
                            onSetCompareBypass(nextBypass)
                        },
                        leadingIcon = { Icon(Icons.Rounded.CompareArrows, null, Modifier.size(16.dp)) },
                        label = { Text(if (compareBypass) "A: Bypass" else "B: EQ On", fontWeight = FontWeight.Bold, maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = theme.colors.tertiaryContainer,
                            selectedLabelColor = theme.colors.onTertiaryContainer,
                            selectedLeadingIconColor = theme.colors.onTertiaryContainer,
                        ),
                        modifier = Modifier.heightIn(min = 48.dp).testTag("eq_ab_compare_btn"),
                    )
                    FilterChip(
                        selected = showClassicSliders,
                        onClick = { showClassicSliders = !showClassicSliders },
                        leadingIcon = {
                            Icon(
                                if (showClassicSliders) Icons.Rounded.ShowChart else Icons.Rounded.Tune,
                                null,
                                Modifier.size(16.dp),
                            )
                        },
                        label = { Text(if (showClassicSliders) "Curve" else "Sliders", fontWeight = FontWeight.SemiBold, maxLines = 1) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("eq_view_mode_btn"),
                    )
                    Spacer(Modifier.weight(1f))
                    IconButton(
                        onClick = {
                            compareBypass = false
                            onSetCompareBypass(false)
                            onResetEq()
                        },
                        modifier = Modifier.testTag("eq_reset_btn"),
                    ) {
                        Icon(Icons.Rounded.RestartAlt, contentDescription = "Reset EQ", tint = theme.colors.onSurface)
                    }
                }
            }
        }

        // 2. Preset Chips (Built-in + Saved Custom + Save)
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            item(key = "save_custom_preset") {
                FilterChip(
                    selected = false,
                    onClick = {
                        presetNameInput = if (EqualizerPresets.All.any { it.name == active.presetName }) "" else active.presetName
                        showSaveDialog = true
                    },
                    leadingIcon = { Icon(Icons.Rounded.Add, null, Modifier.size(16.dp)) },
                    label = { Text("Save", fontWeight = FontWeight.Bold, maxLines = 1) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("eq_save_preset_btn"),
                )
            }
            items(EqualizerPresets.All, key = { "builtin_${it.name}" }) { preset ->
                val selected = !compareBypass && active.presetName == preset.name
                FilterChip(
                    selected = selected,
                    onClick = {
                        compareBypass = false
                        onSetCompareBypass(false)
                        onSelectPreset(preset)
                    },
                    label = { Text(preset.name, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, maxLines = 1) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = theme.colors.primary,
                        selectedLabelColor = theme.colors.onPrimary,
                    ),
                    modifier = Modifier.heightIn(min = 48.dp),
                )
            }
            items(customPresets, key = { "custom_${it.id}" }) { custom ->
                val selected = !compareBypass && active.presetName == custom.name
                Surface(
                    shape = RoundedCornerShape(theme.shapes.chipCornerDp),
                    color = if (selected) theme.colors.secondary else theme.colors.surfaceContainerHigh,
                    contentColor = if (selected) theme.colors.onSecondary else theme.colors.onSurface,
                    border = BorderStroke(
                        1.dp,
                        if (selected) theme.colors.secondary else theme.cardBorderColor.copy(alpha = 0.72f),
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(theme.shapes.chipCornerDp))
                        .combinedClickable(
                            onClick = {
                                compareBypass = false
                                onSetCompareBypass(false)
                                onApplyCustomPreset(custom)
                            },
                            onLongClick = { editingPreset = custom },
                        ),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(custom.name, fontWeight = FontWeight.Bold, maxLines = 1)
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Manage custom preset",
                            modifier = Modifier
                                .size(15.dp)
                                .clickable { editingPreset = custom },
                        )
                    }
                }
            }
        }

        // 3. Interactive Single-Canvas Smooth Frequency-Response Curve OR Classic 10 Vertical Sliders
        ThemedSurfaceCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (showClassicSliders) "10-Band Vertical Sliders" else "Interactive EQ Curve",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = theme.colors.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = if (activeBandIndex in active.bandLevelsDb.indices) {
                            val db = active.bandLevelsDb[activeBandIndex]
                            "${EqualizerPresets.BandLabels[activeBandIndex]}Hz: ${if (db >= 0) "+" else ""}${"%.1f".format(db)} dB"
                        } else {
                            "Double-tap node to reset"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (activeBandIndex >= 0) FontWeight.Bold else FontWeight.Normal,
                        color = if (activeBandIndex >= 0) theme.colors.primary else theme.colors.onSurfaceVariant,
                    )
                }

                Spacer(Modifier.height(10.dp))

                if (!showClassicSliders) {
                    InteractiveEqCurveCanvas(
                        bands = active.bandLevelsDb,
                        enabled = effectiveEnabled,
                        activeBandIndex = activeBandIndex,
                        primaryColor = theme.colors.primary,
                        secondaryColor = theme.colors.secondary,
                        gridColor = theme.colors.outlineVariant,
                        labelColor = theme.colors.onSurfaceVariant,
                        nodeBgColor = theme.colors.surface,
                        onDragStart = { idx ->
                            activeBandIndex = idx
                        },
                        onBandChange = { idx, db ->
                            val updated = active.bandLevelsDb.toMutableList().apply {
                                if (idx in indices) set(idx, db.coerceIn(-15f, 15f))
                            }
                            activeBandIndex = idx
                            pushDrag(active.copy(enabled = true, presetName = "Custom", bandLevelsDb = updated))
                        },
                        onDragEnd = {
                            if (isDragging) pushCommit(draftState)
                            activeBandIndex = -1
                        },
                        onDoubleTapBand = { idx ->
                            val updated = active.bandLevelsDb.toMutableList().apply {
                                if (idx in indices) set(idx, 0f)
                            }
                            pushCommit(active.copy(enabled = true, presetName = "Custom", bandLevelsDb = updated))
                            onUpdateBand(idx, 0f)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                            .testTag("eq_interactive_curve"),
                    )
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        EqualizerPresets.BandLabels.forEachIndexed { idx, label ->
                            val value = active.bandLevelsDb.getOrElse(idx) { 0f }
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.width(50.dp),
                            ) {
                                Text(
                                    text = "${if (value > 0f) "+" else ""}${value.safeRoundToInt(0)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (effectiveEnabled) theme.colors.primary else theme.colors.onSurfaceVariant,
                                    fontWeight = FontWeight.Bold,
                                )
                                Box(
                                    modifier = Modifier.height(152.dp).width(44.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Slider(
                                        value = value,
                                        enabled = effectiveEnabled,
                                        onValueChange = { db ->
                                            val updated = active.bandLevelsDb.toMutableList().apply {
                                                if (idx in indices) set(idx, db.coerceIn(-15f, 15f))
                                            }
                                            activeBandIndex = idx
                                            pushDrag(active.copy(enabled = true, presetName = "Custom", bandLevelsDb = updated))
                                        },
                                        onValueChangeFinished = {
                                            pushCommit(draftState)
                                        },
                                        valueRange = -15f..15f,
                                        modifier = Modifier
                                            .graphicsLayer {
                                                rotationZ = -90f
                                                transformOrigin = TransformOrigin(0.5f, 0.5f)
                                            }
                                            .width(136.dp),
                                    )
                                }
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = theme.colors.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }

        // 4. 300% Volume Boost Card (warning tint above 150%)
        VolumeBoostCard(
            boostPercent = active.volumeBoostPercent,
            isMuted = isMuted,
            onBoostChange = onBoostChange,
            onToggleMute = onToggleMute,
            onPersistEqNow = onPersistEqNow,
            onBoostDrag = onBoostDrag,
            onBoostCommit = onBoostCommit,
        )

        // 5. Tone & Spatial DSP
        ThemedSurfaceCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Tone & Spatial DSP",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = theme.colors.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        onClick = {
                            val reset = active.copy(
                                preampDb = 0f,
                                bassBoost = 0,
                                virtualizer = 0,
                                loudnessEnhancerGainMb = 0,
                                stereoBalance = 0f,
                                reverbPreset = ReverbPreset.NONE,
                                reverbStrength = 550,
                            )
                            pushCommit(reset)
                            onUpdatePreamp(0f)
                            onUpdateBass(0)
                            onUpdateVirtualizer(0)
                            onUpdateLoudnessGainMb(0)
                            onUpdateStereoBalance(0f)
                            onSelectReverb(ReverbPreset.NONE)
                            onUpdateReverbStrength(550)
                        },
                        modifier = Modifier.testTag("eq_dsp_card_reset_btn"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RestartAlt,
                            contentDescription = "Reset Tone & Spatial DSP",
                            tint = theme.colors.onSurface,
                        )
                    }
                }

                // Preamp Gain
                EqLabeledSlider(
                    label = "Preamp Gain",
                    valueText = "${if (active.preampDb >= 0f) "+" else ""}${"%.1f".format(active.preampDb)} dB",
                    value = active.preampDb,
                    range = -12f..12f,
                    enabled = effectiveEnabled,
                    onReset = if (abs(active.preampDb) > 0.05f) {
                        {
                            pushCommit(active.copy(preampDb = 0f))
                            onUpdatePreamp(0f)
                        }
                    } else null,
                    onChange = { pushDrag(active.copy(enabled = true, presetName = "Custom", preampDb = it)) },
                    onFinish = {
                        pushCommit(draftState)
                        onUpdatePreamp(draftState.preampDb)
                    },
                )

                HorizontalDivider(color = theme.colors.outlineVariant.copy(alpha = 0.45f))

                // Bass Boost
                EqLabeledSlider(
                    label = "Bass Boost",
                    valueText = "${(active.bassBoost / 10f).safeRoundToInt(0)}%",
                    value = active.bassBoost.toFloat(),
                    range = 0f..1000f,
                    enabled = effectiveEnabled,
                    isSupported = true,
                    onReset = if (active.bassBoost > 0) {
                        {
                            pushCommit(active.copy(bassBoost = 0))
                            onUpdateBass(0)
                        }
                    } else null,
                    onChange = { pushDrag(active.copy(enabled = true, presetName = "Custom", bassBoost = it.safeRoundToInt(0))) },
                    onFinish = {
                        pushCommit(draftState)
                        onUpdateBass(draftState.bassBoost)
                    },
                )

                HorizontalDivider(color = theme.colors.outlineVariant.copy(alpha = 0.45f))

                // Virtualizer / Surround
                EqLabeledSlider(
                    label = "Virtualizer / Surround",
                    valueText = "${(active.virtualizer / 10f).safeRoundToInt(0)}%",
                    value = active.virtualizer.toFloat(),
                    range = 0f..1000f,
                    enabled = effectiveEnabled,
                    isSupported = true,
                    onReset = if (active.virtualizer > 0) {
                        {
                            pushCommit(active.copy(virtualizer = 0))
                            onUpdateVirtualizer(0)
                        }
                    } else null,
                    onChange = { pushDrag(active.copy(enabled = true, presetName = "Custom", virtualizer = it.safeRoundToInt(0))) },
                    onFinish = {
                        pushCommit(draftState)
                        onUpdateVirtualizer(draftState.virtualizer)
                    },
                )

                HorizontalDivider(color = theme.colors.outlineVariant.copy(alpha = 0.45f))

                // Loudness Enhancer
                EqLabeledSlider(
                    label = "Loudness Enhancer",
                    valueText = "+${"%.1f".format(active.loudnessEnhancerGainMb / 100f)} dB",
                    value = active.loudnessEnhancerGainMb.toFloat(),
                    range = 0f..1200f,
                    enabled = effectiveEnabled,
                    isSupported = true,
                    onReset = if (active.loudnessEnhancerGainMb > 0) {
                        {
                            pushCommit(active.copy(loudnessEnhancerGainMb = 0))
                            onUpdateLoudnessGainMb(0)
                        }
                    } else null,
                    onChange = { pushDrag(active.copy(enabled = true, loudnessEnhancerGainMb = it.safeRoundToInt(0))) },
                    onFinish = {
                        pushCommit(draftState)
                        onUpdateLoudnessGainMb(draftState.loudnessEnhancerGainMb)
                    },
                )

                HorizontalDivider(color = theme.colors.outlineVariant.copy(alpha = 0.45f))

                // Stereo Balance (-100..+100)
                val balPct = (active.stereoBalance * 100f).safeRoundToInt(0)
                EqLabeledSlider(
                    label = "Stereo Balance",
                    valueText = when {
                        abs(balPct) <= 2 -> "0"
                        balPct < 0 -> "$balPct"
                        else -> "+$balPct"
                    },
                    value = active.stereoBalance,
                    range = -1f..1f,
                    enabled = true,
                    onReset = if (abs(balPct) > 0) {
                        {
                            pushCommit(active.copy(stereoBalance = 0f))
                            onUpdateStereoBalance(0f)
                        }
                    } else null,
                    onChange = { pushDrag(active.copy(stereoBalance = it.coerceIn(-1f, 1f))) },
                    onFinish = {
                        pushCommit(draftState)
                        onUpdateStereoBalance(draftState.stereoBalance)
                    },
                )

                HorizontalDivider(color = theme.colors.outlineVariant.copy(alpha = 0.45f))

                // Reverb Environment
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Reverb Environment",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = theme.colors.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        if (active.reverbPreset != ReverbPreset.NONE) {
                            IconButton(
                                onClick = {
                                    pushCommit(active.copy(reverbPreset = ReverbPreset.NONE, reverbStrength = 550))
                                    onSelectReverb(ReverbPreset.NONE)
                                    onUpdateReverbStrength(550)
                                },
                                modifier = Modifier.testTag("eq_reverb_reset_btn"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.RestartAlt,
                                    contentDescription = "Reset Reverb",
                                    tint = theme.colors.onSurface,
                                )
                            }
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        ReverbPreset.entries.forEach { preset ->
                            val selected = active.reverbPreset == preset
                            FilterChip(
                                selected = selected,
                                enabled = active.reverbSupported && (effectiveEnabled || preset == ReverbPreset.NONE),
                                onClick = {
                                    val nextStrength = if (preset != ReverbPreset.NONE && active.reverbStrength <= 0) 550 else active.reverbStrength
                                    pushCommit(active.copy(enabled = if (preset != ReverbPreset.NONE) true else active.enabled, reverbPreset = preset, reverbStrength = nextStrength))
                                    onSelectReverb(preset)
                                },
                                label = {
                                    Text(
                                        text = preset.label,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                        maxLines = 1,
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = theme.colors.primary,
                                    selectedLabelColor = theme.colors.onPrimary,
                                ),
                                modifier = Modifier.heightIn(min = 48.dp),
                            )
                        }
                    }

                    EqLabeledSlider(
                        label = "Reverb Intensity",
                        valueText = "${(active.reverbStrength / 10f).safeRoundToInt(0)}%",
                        value = active.reverbStrength.toFloat(),
                        range = 0f..1000f,
                        enabled = effectiveEnabled && active.reverbPreset != ReverbPreset.NONE,
                        isSupported = active.reverbSupported,
                        onReset = if (active.reverbPreset != ReverbPreset.NONE && active.reverbStrength != 550) {
                            {
                                pushCommit(active.copy(reverbStrength = 550))
                                onUpdateReverbStrength(550)
                            }
                        } else null,
                        onChange = { pushDrag(active.copy(enabled = true, reverbStrength = it.safeRoundToInt(0))) },
                        onFinish = {
                            pushCommit(draftState)
                            onUpdateReverbStrength(draftState.reverbStrength)
                        },
                    )
                }
            }
        }

        // 6. Extras: Per-song Memory, Output Device, Mono, Karaoke (Experimental), Clarity, Night, Skip Silence, Pitch
        ThemedSurfaceCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "Audio Routing & Smart DSP",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = theme.colors.onSurface,
                )
                Text(
                    text = "صرف پلے بیک میں",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = theme.colors.primary,
                )
                Spacer(Modifier.height(2.dp))

                // Output Device Picker Row
                Surface(
                    onClick = {
                        runCatching {
                            context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        }.onFailure {
                            runCatching {
                                context.startActivity(Intent(Settings.ACTION_SOUND_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            }
                        }
                    },
                    shape = RoundedCornerShape(theme.shapes.chipCornerDp.coerceAtMost(14.dp)),
                    color = theme.colors.surfaceContainerHigh,
                    contentColor = theme.colors.onSurface,
                    border = BorderStroke(1.dp, theme.cardBorderColor.copy(alpha = 0.65f)),
                    modifier = Modifier.fillMaxWidth().testTag("eq_output_device_btn"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        val icon = when {
                            outputDeviceLabel.contains("head", ignoreCase = true) -> Icons.Rounded.Headphones
                            outputDeviceLabel.contains("speaker", ignoreCase = true) -> Icons.Rounded.Speaker
                            else -> Icons.Rounded.BluetoothAudio
                        }
                        Icon(icon, contentDescription = null, tint = theme.colors.primary)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Output Device", style = MaterialTheme.typography.labelSmall, color = theme.colors.onSurfaceVariant)
                            Text(outputDeviceLabel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Text("Switch", style = MaterialTheme.typography.labelLarge, color = theme.colors.primary, fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(Modifier.height(6.dp))
                EqToggleItem("Per-song / folder EQ memory", "ہر گانے یا فولڈر کے لیے ایکولائزر ترتیب یاد رکھے", active.perMediaMemoryEnabled, onTogglePerMediaMemory)
                EqToggleItem("Mono audio", "بائیں اور دائیں آواز کو ایک متوازن چینل میں ملائے", active.monoEnabled, onToggleMono)
                EqToggleItem("Karaoke / Vocal Reduce", "درمیانی گلوکاری کم کرے (بہترین اثر صرف اسٹیریو پر)", active.vocalReduceEnabled, onToggleVocalReduce)
                EqToggleItem("Voice clarity boost", "تقریر اور مکالموں کو صاف اور نمایاں کرے", active.voiceClarity, onToggleVoiceClarity)
                EqToggleItem("Night mode compressor", "تیز آوازیں دھیمی اور ہلکی آوازیں واضح کرے", active.nightMode, onToggleNightMode)
                EqToggleItem("Skip silence", "خالی خاموش حصوں کو خود بخود آگے بڑھائے", skipSilence, onToggleSkipSilence)

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 6.dp),
                    color = theme.colors.outlineVariant.copy(alpha = 0.45f),
                )
                EqLabeledSlider(
                    label = "Audio Pitch",
                    badge = "فوری اثر",
                    description = "آواز کا سر نیچا یا اونچا کریں • صرف پلے بیک میں",
                    valueText = "${"%.2f".format(pitch)}x",
                    valueTextProvider = { "${"%.2f".format(it)}x" },
                    value = pitch,
                    range = 0.5f..2.0f,
                    enabled = true,
                    onReset = if (abs(pitch - 1.0f) > 0.01f) {
                        { onPitchChange(1.0f) }
                    } else null,
                    onChange = {},
                    onFinish = {},
                    directOnDrag = onPitchDrag ?: onPitchChange,
                    directOnChange = onPitchChange,
                )
            }
        }
    }

    if (showSaveDialog) {
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text("Save Custom Preset") },
            text = {
                OutlinedTextField(
                    value = presetNameInput,
                    onValueChange = { presetNameInput = it.take(28) },
                    singleLine = true,
                    label = { Text("Preset name") },
                    placeholder = { Text("e.g. Car Bass, Studio") },
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveCustomPreset(presetNameInput)
                        showSaveDialog = false
                    },
                    enabled = presetNameInput.trim().isNotEmpty(),
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) { Text("Cancel") }
            },
        )
    }

    editingPreset?.let { target ->
        var renameText by remember(target.id) { mutableStateOf(target.name) }
        AlertDialog(
            onDismissRequest = { editingPreset = null },
            title = { Text("Edit Custom Preset") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = renameText,
                        onValueChange = { renameText = it.take(28) },
                        singleLine = true,
                        label = { Text("Name") },
                    )
                    OutlinedButton(
                        onClick = {
                            onDeleteCustomPreset(target.id)
                            editingPreset = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.Delete, null, tint = theme.colors.error)
                        Spacer(Modifier.width(6.dp))
                        Text("Delete preset", color = theme.colors.error)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRenameCustomPreset(target.id, renameText)
                        editingPreset = null
                    },
                    enabled = renameText.trim().isNotEmpty(),
                ) {
                    Text("Rename")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingPreset = null }) { Text("Close") }
            },
        )
    }
}

/**
 * Single-Canvas 10-band smooth frequency-response curve with draggable nodes,
 * gradient fill, double-tap band reset, and live floating dB indicator.
 */
@Composable
private fun InteractiveEqCurveCanvas(
    bands: List<Float>,
    enabled: Boolean,
    activeBandIndex: Int,
    primaryColor: Color,
    secondaryColor: Color,
    gridColor: Color,
    labelColor: Color,
    nodeBgColor: Color,
    onDragStart: (Int) -> Unit,
    onBandChange: (Int, Float) -> Unit,
    onDragEnd: () -> Unit,
    onDoubleTapBand: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentBands by rememberUpdatedState(bands)
    val currentEnabled by rememberUpdatedState(enabled)

    Column(modifier = modifier) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .pointerInput(Unit) {
                    detectTapGestures(
                        onDoubleTap = { pos ->
                            if (!currentEnabled) return@detectTapGestures
                            val count = EqualizerPresets.BandCount
                            val padX = 20.dp.toPx()
                            val usableW = (size.width - padX * 2f).coerceAtLeast(1f)
                            val relX = if (pos.x.isFinite()) ((pos.x - padX) / usableW) else 0f
                            val idx = (relX.takeIf { it.isFinite() } ?: 0f)
                                .coerceIn(0f, 1f)
                                .let { (it * (count - 1)).roundToInt().coerceIn(0, count - 1) }
                            onDoubleTapBand(idx)
                        },
                    )
                }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        if (!currentEnabled) return@awaitEachGesture
                        val count = EqualizerPresets.BandCount
                        val padX = 20.dp.toPx()
                        val padY = 18.dp.toPx()
                        val usableW = (size.width - padX * 2f).coerceAtLeast(1f)
                        val usableH = (size.height - padY * 2f).coerceAtLeast(1f)
                        val relX = if (down.position.x.isFinite()) ((down.position.x - padX) / usableW) else 0f
                        val bandIdx = (relX.takeIf { it.isFinite() } ?: 0f)
                            .coerceIn(0f, 1f)
                            .let { (it * (count - 1)).roundToInt().coerceIn(0, count - 1) }
                        onDragStart(bandIdx)

                        fun applyY(y: Float) {
                            val safeY = if (y.isFinite()) y else padY
                            val norm = 1f - ((safeY - padY) / usableH).coerceIn(0f, 1f)
                            val db = (norm * 30f - 15f).coerceIn(-15f, 15f)
                            onBandChange(bandIdx, db)
                        }

                        applyY(down.position.y)
                        down.consume()
                        do {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (change.pressed) {
                                applyY(change.position.y)
                                change.consume()
                            } else {
                                break
                            }
                        } while (true)
                        onDragEnd()
                    }
                },
        ) {
            Canvas(modifier = Modifier.fillMaxWidth().height(176.dp)) {
                val padX = 20.dp.toPx()
                val padY = 18.dp.toPx()
                val usableW = (size.width - padX * 2f).coerceAtLeast(1f)
                val usableH = (size.height - padY * 2f).coerceAtLeast(1f)
                val midY = padY + usableH / 2f

                // Grid lines: +15, +7.5, 0, -7.5, -15 dB
                listOf(0f, 0.25f, 0.5f, 0.75f, 1f).forEach { frac ->
                    val gy = padY + usableH * frac
                    drawLine(
                        color = if (frac == 0.5f) gridColor.copy(alpha = 0.85f) else gridColor.copy(alpha = 0.35f),
                        start = Offset(padX, gy),
                        end = Offset(size.width - padX, gy),
                        strokeWidth = if (frac == 0.5f) 1.5.dp.toPx() else 0.8.dp.toPx(),
                    )
                }

                val pts = currentBands.mapIndexed { idx, rawDb ->
                    val db = if (currentEnabled) rawDb else 0f
                    val x = padX + (usableW * idx / (currentBands.size - 1).coerceAtLeast(1))
                    val norm = ((db + 15f) / 30f).coerceIn(0f, 1f)
                    val y = padY + usableH * (1f - norm)
                    Offset(x, y)
                }

                if (pts.size >= 2) {
                    val linePath = Path().apply {
                        moveTo(pts.first().x, pts.first().y)
                        for (i in 0 until pts.lastIndex) {
                            val p0 = pts[i]
                            val p1 = pts[i + 1]
                            val cx = (p0.x + p1.x) * 0.5f
                            cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
                        }
                    }

                    val fillPath = Path().apply {
                        addPath(linePath)
                        lineTo(pts.last().x, midY)
                        lineTo(pts.first().x, midY)
                        close()
                    }

                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                primaryColor.copy(alpha = if (currentEnabled) 0.34f else 0.12f),
                                secondaryColor.copy(alpha = if (currentEnabled) 0.10f else 0.03f),
                            ),
                            startY = padY,
                            endY = padY + usableH,
                        ),
                    )
                    drawPath(
                        path = linePath,
                        color = if (currentEnabled) primaryColor else labelColor.copy(alpha = 0.55f),
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
                    )
                }

                // Draw vertical stems + draggable nodes
                pts.forEachIndexed { idx, p ->
                    val isSelected = idx == activeBandIndex
                    drawLine(
                        color = (if (isSelected) primaryColor else gridColor).copy(alpha = if (isSelected) 0.55f else 0.25f),
                        start = Offset(p.x, padY),
                        end = Offset(p.x, padY + usableH),
                        strokeWidth = if (isSelected) 1.5.dp.toPx() else 0.7.dp.toPx(),
                    )
                    if (isSelected) {
                        drawCircle(
                            color = primaryColor.copy(alpha = 0.24f),
                            radius = 15.dp.toPx(),
                            center = p,
                        )
                    }
                    drawCircle(
                        color = if (currentEnabled) primaryColor else labelColor,
                        radius = if (isSelected) 8.5.dp.toPx() else 6.2.dp.toPx(),
                        center = p,
                    )
                    drawCircle(
                        color = nodeBgColor,
                        radius = if (isSelected) 4.dp.toPx() else 2.8.dp.toPx(),
                        center = p,
                    )
                }
            }
        }

        // Frequency labels along bottom
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            EqualizerPresets.BandLabels.forEachIndexed { idx, label ->
                Text(
                    text = label,
                    fontSize = 10.sp,
                    fontWeight = if (idx == activeBandIndex) FontWeight.Bold else FontWeight.Medium,
                    color = if (idx == activeBandIndex) primaryColor else labelColor,
                    maxLines = 1,
                )
            }
        }
    }
}

/**
 * Compact live output level meter that collects [framesFlow] ONLY while EQ screen/sheet is open.
 */
@Composable
private fun CompactEqLevelMeter(
    framesFlow: StateFlow<VisualizerFrame>,
    isPlaying: Boolean,
    accentColor: Color,
    peakColor: Color,
) {
    val frame by framesFlow.collectAsStateWithLifecycle()
    val level = if (isPlaying) frame.energy.coerceIn(0f, 1f) else 0f
    val peak = if (isPlaying) maxOf(frame.bass, frame.energy).coerceIn(0f, 1f) else 0f
    val bgColor = MaterialTheme.colorScheme.surfaceContainerLowest

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(Icons.Rounded.GraphicEq, null, tint = accentColor, modifier = Modifier.size(16.dp))
        Canvas(
            modifier = Modifier
                .weight(1f)
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp)),
        ) {
            drawRoundRect(color = bgColor, cornerRadius = CornerRadius(4.dp.toPx()))
            if (level > 0.01f) {
                val fillW = size.width * level
                val barColor = if (peak > 0.88f) peakColor else accentColor
                drawRoundRect(
                    color = barColor,
                    size = Size(fillW, size.height),
                    cornerRadius = CornerRadius(4.dp.toPx()),
                )
            }
        }
        Text(
            text = if (isPlaying) "${(level.takeIf { it.isFinite() }?.coerceIn(0f, 1f)?.times(100f) ?: 0f).roundToInt()}%" else "IDLE",
            style = MaterialTheme.typography.labelSmall,
            color = if (peak > 0.88f) peakColor else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

@Composable
private fun EqLabeledSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    enabled: Boolean,
    onChange: (Float) -> Unit,
    onFinish: () -> Unit,
    isSupported: Boolean = true,
    description: String? = null,
    badge: String? = null,
    onReset: (() -> Unit)? = null,
    valueTextProvider: ((Float) -> String)? = null,
    directOnDrag: ((Float) -> Unit)? = null,
    directOnChange: ((Float) -> Unit)? = null,
) {
    var localVal by remember { mutableFloatStateOf(value) }
    var dragging by remember { mutableStateOf(false) }
    LaunchedEffect(value) {
        if (!dragging) localVal = value
    }
    val effectiveEnabled = enabled && isSupported
    val displayVal = if (directOnChange != null) localVal else value
    val shownText = when {
        !isSupported -> "Unsupported"
        valueTextProvider != null && dragging -> valueTextProvider(displayVal)
        else -> valueText
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (effectiveEnabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (badge != null && isSupported) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
                        ) {
                            Text(
                                text = badge,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                maxLines = 1,
                            )
                        }
                    }
                }
                if (description != null && isSupported) {
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        softWrap = true,
                    )
                }
            }
            Text(
                text = shownText,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = if (effectiveEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
            if (onReset != null && isSupported) {
                IconButton(onClick = onReset) {
                    Icon(
                        imageVector = Icons.Rounded.RestartAlt,
                        contentDescription = "Reset $label",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
        Slider(
            value = if (directOnChange != null) localVal else value,
            enabled = effectiveEnabled,
            onValueChange = { v ->
                if (directOnChange != null) {
                    dragging = true
                    localVal = v
                    directOnDrag?.invoke(v)
                } else {
                    onChange(v)
                }
            },
            onValueChangeFinished = {
                if (directOnChange != null) {
                    dragging = false
                    directOnChange(localVal)
                } else {
                    onFinish()
                }
            },
            valueRange = range,
        )
    }
}

@Composable
private fun EqToggleItem(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 6.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                softWrap = true,
            )
        }
        Spacer(Modifier.width(8.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
