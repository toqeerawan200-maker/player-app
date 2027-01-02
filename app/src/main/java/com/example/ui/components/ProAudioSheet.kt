package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.SurroundSound
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import com.example.ui.util.safeRoundToInt
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.EqualizerPreset
import com.example.data.model.EqualizerPresets
import com.example.data.model.EqualizerUiState
import com.example.data.model.ReverbPreset
import kotlin.math.roundToInt

/**
 * Shared 300% Turbo Volume Boost + 10-Band High Equalizer DSP rack composable.
 * Uses local slider dragging state so dragging never recomposes global screens,
 * sending live values through [onBoostDrag]/[onEqDrag] and persisting only on
 * [onValueChangeFinished].
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VolumeBoostCard(
    boostPercent: Int,
    isMuted: Boolean,
    onBoostChange: (Int) -> Unit,
    onToggleMute: () -> Unit,
    onPersistEqNow: () -> Unit = {},
    onBoostDrag: ((Int) -> Unit)? = null,
    onBoostCommit: ((Int) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    var isDragging by remember { mutableStateOf(false) }
    var localBoost by remember { mutableIntStateOf(boostPercent) }
    LaunchedEffect(boostPercent) {
        if (!isDragging) localBoost = boostPercent
    }

    val displayBoost = if (isDragging) localBoost else boostPercent
    val isHighBoost = displayBoost > 150
    val isMaxBoost = displayBoost >= 250
    val colorScheme = MaterialTheme.colorScheme
    val accentColor = when {
        isHighBoost -> colorScheme.error
        displayBoost > 100 -> colorScheme.tertiary
        else -> colorScheme.secondary
    }
    val onAccentColor = when {
        isHighBoost -> colorScheme.onError
        displayBoost > 100 -> colorScheme.onTertiary
        else -> colorScheme.onSecondary
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(
            width = if (displayBoost > 100) 1.5.dp else 1.dp,
            color = if (displayBoost > 100) accentColor.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outlineVariant,
        ),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(accentColor.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.Rounded.Bolt,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(26.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("300% Volume Boost", style = MaterialTheme.typography.titleLarge)
                        if (displayBoost > 100) {
                            Spacer(Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(accentColor)
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    text = if (isHighBoost) "WARNING" else "TURBO",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = onAccentColor,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                    Text(
                        text = when {
                            isMuted -> "Muted • صرف پلے بیک میں"
                            isMaxBoost -> "Extreme DSP + Soft Limiter • صرف پلے بیک میں"
                            isHighBoost -> "Above 150% • Soft limiter فعال • صرف پلے بیک میں"
                            displayBoost > 100 -> "PCM Gain + Loudness فعال • صرف پلے بیک میں"
                            else -> "Normal 0–100% output • صرف پلے بیک میں"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isHighBoost) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = onToggleMute,
                    modifier = Modifier.testTag("boost_mute_btn"),
                ) {
                    Icon(
                        imageVector = if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = "Toggle mute",
                        tint = if (isMuted) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (isMuted) "0%" else "$displayBoost%",
                    style = MaterialTheme.typography.displaySmall,
                    color = accentColor,
                )
                Spacer(Modifier.width(12.dp))
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(14.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLowest),
                ) {
                    val frac = if (isMuted) 0f else (displayBoost / 300f).coerceIn(0f, 1f)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(14.dp)
                            .graphicsLayer {
                                scaleX = frac
                                transformOrigin = TransformOrigin(0f, 0.5f)
                            }
                            .clip(RoundedCornerShape(7.dp))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.secondary,
                                        MaterialTheme.colorScheme.tertiary,
                                        colorScheme.primary,
                                        colorScheme.error,
                                    ),
                                ),
                            ),
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            Slider(
                value = displayBoost.toFloat(),
                onValueChange = { raw ->
                    val next = raw.safeRoundToInt(100).coerceIn(0, 300)
                    isDragging = true
                    localBoost = next
                    if (onBoostDrag != null) {
                        onBoostDrag(next)
                    } else {
                        onBoostChange(next)
                    }
                },
                onValueChangeFinished = {
                    val finalVal = localBoost
                    isDragging = false
                    if (onBoostCommit != null) {
                        onBoostCommit(finalVal)
                    } else {
                        onBoostChange(finalVal)
                        onPersistEqNow()
                    }
                },
                valueRange = 0f..300f,
                colors = SliderDefaults.colors(
                    thumbColor = accentColor,
                    activeTrackColor = accentColor,
                    inactiveTrackColor = MaterialTheme.colorScheme.outlineVariant,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("volume_boost_slider"),
            )

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf(100, 150, 200, 250, 300).forEach { target ->
                    val selected = displayBoost == target && !isMuted
                    FilterChip(
                        selected = selected,
                        onClick = {
                            localBoost = target
                            isDragging = false
                            if (onBoostCommit != null) {
                                onBoostCommit(target)
                            } else {
                                onBoostChange(target)
                                onPersistEqNow()
                            }
                        },
                        label = {
                            Text(
                                text = if (target == 300) "300% MAX" else "$target%",
                                fontWeight = if (target >= 250) FontWeight.Bold else FontWeight.Medium,
                            )
                        },
                        modifier = Modifier
                            .heightIn(min = 44.dp)
                            .testTag("boost_chip_$target"),
                    )
                }
            }
        }
    }
}

@Composable
fun HighEqualizerCard(
    eqState: EqualizerUiState,
    skipSilence: Boolean,
    pitch: Float,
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
    onPersistEqNow: () -> Unit = {},
    onEqDrag: ((EqualizerUiState) -> Unit)? = null,
    onEqCommit: ((EqualizerUiState) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    // Local draft state keeps 10-band EQ / bass / surround / preamp / pitch drags silky 60fps
    var isDraggingEq by remember { mutableStateOf(false) }
    var draftEq by remember { mutableStateOf(eqState) }
    LaunchedEffect(eqState) {
        if (!isDraggingEq) draftEq = eqState
    }

    var isDraggingPitch by remember { mutableStateOf(false) }
    var draftPitch by remember { mutableFloatStateOf(pitch) }
    LaunchedEffect(pitch) {
        if (!isDraggingPitch) draftPitch = pitch
    }

    val activeEq = if (isDraggingEq) draftEq else eqState
    val activePitch = if (isDraggingPitch) draftPitch else pitch

    fun emitDrag(next: EqualizerUiState) {
        isDraggingEq = true
        draftEq = next
        onEqDrag?.invoke(next)
    }

    fun finishDrag(fallback: () -> Unit) {
        val finalState = draftEq
        isDraggingEq = false
        if (onEqCommit != null) {
            onEqCommit(finalState)
        } else {
            fallback()
            onPersistEqNow()
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.Equalizer,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("10-Band High EQ", style = MaterialTheme.typography.titleLarge)
                    Text(
                        if (activeEq.enabled) "Preset: ${activeEq.presetName} • ±15 dB Pro Range" else "Bypassed",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (activeEq.enabled) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = {
                    isDraggingEq = false
                    onResetEq()
                }) {
                    Icon(Icons.Rounded.RestartAlt, contentDescription = "Reset Equalizer")
                }
                Switch(
                    checked = activeEq.enabled,
                    onCheckedChange = { enabled ->
                        isDraggingEq = false
                        onToggleEq(enabled)
                    },
                    modifier = Modifier.testTag("eq_enable_switch"),
                )
            }

            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                EqualizerPresets.All.forEach { preset ->
                    val selected = activeEq.presetName == preset.name && activeEq.enabled
                    FilterChip(
                        selected = selected,
                        onClick = {
                            isDraggingEq = false
                            onSelectPreset(preset)
                        },
                        label = { Text(preset.name) },
                        modifier = Modifier.heightIn(min = 44.dp),
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            val curvePrimary = MaterialTheme.colorScheme.primary
            val curveSecondary = MaterialTheme.colorScheme.secondary
            val nodeHaloColor = MaterialTheme.colorScheme.surface
            val gridLine = MaterialTheme.colorScheme.outlineVariant
            val cachedCurvePath = remember { Path() }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(82.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    val midY = size.height / 2f
                    drawLine(
                        color = gridLine,
                        start = Offset(0f, midY),
                        end = Offset(size.width, midY),
                        strokeWidth = 1.5f,
                    )
                    val levels = if (activeEq.bandLevelsDb.size == EqualizerPresets.BandCount) {
                        activeEq.bandLevelsDb
                    } else List(EqualizerPresets.BandCount) { 0f }

                    val stepX = size.width / (levels.size - 1).coerceAtLeast(1)
                    val points = levels.mapIndexed { idx, db ->
                        val norm = if (activeEq.enabled) (db / 15f).coerceIn(-1f, 1f) else 0f
                        Offset(idx * stepX, midY - norm * (size.height * 0.44f))
                    }

                    points.forEach { pt ->
                        drawLine(
                            brush = Brush.verticalGradient(listOf(curveSecondary, curvePrimary)),
                            start = Offset(pt.x, size.height),
                            end = pt,
                            strokeWidth = 8f,
                            cap = StrokeCap.Round,
                            alpha = 0.25f,
                        )
                    }

                    cachedCurvePath.reset()
                    cachedCurvePath.moveTo(points.first().x, points.first().y)
                    for (i in 0 until points.lastIndex) {
                        val p0 = points[i]
                        val p1 = points[i + 1]
                        val cx = (p0.x + p1.x) / 2f
                        cachedCurvePath.cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
                    }
                    drawPath(
                        path = cachedCurvePath,
                        brush = Brush.horizontalGradient(listOf(curveSecondary, curvePrimary)),
                        style = Stroke(width = 5f, cap = StrokeCap.Round),
                    )
                    points.forEach { pt ->
                        drawCircle(color = nodeHaloColor, radius = 5f, center = pt)
                        drawCircle(color = curvePrimary, radius = 3f, center = pt)
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            EqualizerPresets.BandLabels.forEachIndexed { idx, freq ->
                val levelDb = activeEq.bandLevelsDb.getOrElse(idx) { 0f }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (freq.endsWith("k")) freq else "${freq}Hz",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.width(46.dp),
                    )
                    Slider(
                        value = levelDb,
                        onValueChange = { value ->
                            val updatedBands = activeEq.bandLevelsDb.toMutableList().apply {
                                if (idx in indices) set(idx, value.coerceIn(-15f, 15f))
                            }
                            if (onEqDrag != null) {
                                emitDrag(activeEq.copy(enabled = true, presetName = "Custom", bandLevelsDb = updatedBands))
                            } else {
                                isDraggingEq = true
                                draftEq = activeEq.copy(enabled = true, presetName = "Custom", bandLevelsDb = updatedBands)
                                onUpdateBand(idx, value)
                            }
                        },
                        onValueChangeFinished = {
                            finishDrag {
                                onUpdateBand(idx, draftEq.bandLevelsDb.getOrElse(idx) { 0f })
                            }
                        },
                        valueRange = -15f..15f,
                        colors = SliderDefaults.colors(
                            thumbColor = if (activeEq.enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                            activeTrackColor = if (activeEq.enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                        ),
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "%+d dB".format(levelDb.safeRoundToInt(0)),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (activeEq.enabled && levelDb != 0f) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.width(46.dp),
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            Row(modifier = Modifier.fillMaxWidth()) {
                Text("Preamp Gain", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                Text(
                    "%+.1f dB".format(activeEq.preampDb),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.tertiary,
                )
            }
            Slider(
                value = activeEq.preampDb,
                onValueChange = { value ->
                    val clamped = value.coerceIn(-12f, 12f)
                    if (onEqDrag != null) {
                        emitDrag(activeEq.copy(enabled = true, presetName = "Custom", preampDb = clamped))
                    } else {
                        isDraggingEq = true
                        draftEq = activeEq.copy(enabled = true, presetName = "Custom", preampDb = clamped)
                        onUpdatePreamp(clamped)
                    }
                },
                onValueChangeFinished = {
                    finishDrag { onUpdatePreamp(draftEq.preampDb) }
                },
                valueRange = -12f..12f,
                colors = SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.tertiary,
                    activeTrackColor = MaterialTheme.colorScheme.tertiary,
                ),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Text("Bass Boost", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                        Text(
                            if (activeEq.bassBoostSupported) "${activeEq.bassBoost / 10}%" else "N/A",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Slider(
                        value = activeEq.bassBoost.toFloat(),
                        enabled = activeEq.bassBoostSupported,
                        onValueChange = { value ->
                            val clamped = value.safeRoundToInt(0).coerceIn(0, 1000)
                            if (onEqDrag != null) {
                                emitDrag(activeEq.copy(enabled = true, presetName = "Custom", bassBoost = clamped))
                            } else {
                                isDraggingEq = true
                                draftEq = activeEq.copy(enabled = true, presetName = "Custom", bassBoost = clamped)
                                onUpdateBass(clamped)
                            }
                        },
                        onValueChangeFinished = {
                            finishDrag { onUpdateBass(draftEq.bassBoost) }
                        },
                        valueRange = 0f..1000f,
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                    if (!activeEq.bassBoostSupported) {
                        Text("Not supported", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Text("3D Surround", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                        Text(
                            if (activeEq.virtualizerSupported) "${activeEq.virtualizer / 10}%" else "N/A",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                    Slider(
                        value = activeEq.virtualizer.toFloat(),
                        enabled = activeEq.virtualizerSupported,
                        onValueChange = { value ->
                            val clamped = value.safeRoundToInt(0).coerceIn(0, 1000)
                            if (onEqDrag != null) {
                                emitDrag(activeEq.copy(enabled = true, presetName = "Custom", virtualizer = clamped))
                            } else {
                                isDraggingEq = true
                                draftEq = activeEq.copy(enabled = true, presetName = "Custom", virtualizer = clamped)
                                onUpdateVirtualizer(clamped)
                            }
                        },
                        onValueChangeFinished = {
                            finishDrag { onUpdateVirtualizer(draftEq.virtualizer) }
                        },
                        valueRange = 0f..1000f,
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.secondary,
                            activeTrackColor = MaterialTheme.colorScheme.secondary,
                        ),
                    )
                    if (!activeEq.virtualizerSupported) {
                        Text("Not supported", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.SurroundSound, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Reverb Space", style = MaterialTheme.typography.labelLarge)
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ReverbPreset.entries.forEach { preset ->
                    FilterChip(
                        selected = activeEq.reverbPreset == preset && activeEq.enabled,
                        onClick = {
                            isDraggingEq = false
                            onSelectReverb(preset)
                        },
                        label = { Text(preset.label) },
                        modifier = Modifier.heightIn(min = 42.dp),
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            ProToggleRow(
                title = "Voice Clarity / Dialogue Boost",
                subtitle = "Cuts muddy bass rumble & sharpens speech/vocals",
                checked = activeEq.voiceClarity,
                onCheckedChange = {
                    isDraggingEq = false
                    onToggleVoiceClarity(it)
                },
            )
            ProToggleRow(
                title = "Night Mode (Dynamic Limiter)",
                subtitle = "Tames loud explosions & lifts quiet whispers",
                checked = activeEq.nightMode,
                onCheckedChange = {
                    isDraggingEq = false
                    onToggleNightMode(it)
                },
            )
            ProToggleRow(
                title = "Skip Silence",
                subtitle = "Automatically skip dead air in podcasts & lectures",
                checked = skipSilence,
                onCheckedChange = onToggleSkipSilence,
            )

            Spacer(Modifier.height(10.dp))

            Row(modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.GraphicEq, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Audio Pitch", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                Text("%.2fx".format(activePitch), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
            Slider(
                value = activePitch,
                onValueChange = { value ->
                    isDraggingPitch = true
                    draftPitch = value.coerceIn(0.5f, 2.0f)
                },
                onValueChangeFinished = {
                    val finalPitch = draftPitch
                    isDraggingPitch = false
                    onPitchChange(finalPitch)
                },
                valueRange = 0.5f..2.0f,
            )
        }
    }
}

@Composable
private fun ProToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProAudioBottomSheet(
    eqState: EqualizerUiState,
    isMuted: Boolean,
    skipSilence: Boolean,
    pitch: Float,
    customPresets: List<com.example.data.model.CustomEqPreset> = emptyList(),
    isPlaying: Boolean = true,
    visualizerFramesFlow: kotlinx.coroutines.flow.StateFlow<com.example.player.VisualizerFrame>? = null,
    outputDeviceLabel: String = "Phone Speaker",
    onBoostChange: (Int) -> Unit,
    onToggleMute: () -> Unit,
    onToggleEq: (Boolean) -> Unit,
    onSetCompareBypass: (Boolean) -> Unit = {},
    onSelectPreset: (EqualizerPreset) -> Unit,
    onApplyCustomPreset: (com.example.data.model.CustomEqPreset) -> Unit = {},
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
    onPersistEqNow: () -> Unit = {},
    onBoostDrag: ((Int) -> Unit)? = null,
    onBoostCommit: ((Int) -> Unit)? = null,
    onEqDrag: ((EqualizerUiState) -> Unit)? = null,
    onEqCommit: ((EqualizerUiState) -> Unit)? = null,
    onSetMeterActive: ((Boolean) -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val theme = com.example.ui.theme.LocalAppTheme.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = theme.colors.surface,
        contentColor = theme.colors.onSurface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Equalizer & 300% Boost",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = theme.colors.onSurface,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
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
