package com.example.ui.screens

import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.MediaItemData
import com.example.data.model.MediaTagOverride
import com.example.editor.AudioEditorEngine
import com.example.editor.AudioOutputFormat
import com.example.editor.AudioToolKind
import com.example.editor.EditorExportState
import com.example.editor.ExportOutput
import com.example.editor.RingtoneTarget
import com.example.ui.components.formatDuration
import com.example.ui.components.formatFileSize
import com.example.ui.theme.LocalAppTheme
import com.example.ui.theme.ThemedTopBarAccentRule
import com.example.ui.theme.themedCardBorder
import kotlin.math.roundToInt

/**
 * Lazy full-screen Audio Editor supporting all 9 AudioToolKind tools.
 * Waveform decoding and PCM/AAC exports execute only when the user opens a tool
 * and taps Save. Originals are never overwritten.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AudioToolScreen(
    tool: AudioToolKind,
    tracks: List<MediaItemData>,
    mediaTagsMap: Map<String, MediaTagOverride>,
    exportState: EditorExportState,
    onSaveTag: (MediaTagOverride) -> Unit,
    onStartExport: (label: String, task: suspend (onProgress: (Float) -> Unit) -> Result<ExportOutput>) -> Unit,
    onCancelExport: () -> Unit,
    onResetExport: () -> Unit,
    onPlayOutput: (ExportOutput) -> Unit,
    onShowMessage: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val activeTheme = LocalAppTheme.current
    val isRunning = exportState is EditorExportState.Running

    var selectedUri by rememberSaveable(tool) { mutableStateOf(tracks.firstOrNull()?.uri) }
    val selectedTrack = remember(tracks, selectedUri) {
        tracks.firstOrNull { it.uri == selectedUri } ?: tracks.firstOrNull()
    }
    var showPicker by rememberSaveable(tool) { mutableStateOf(false) }

    val mergeUris = remember(tool) { mutableStateListOf<String>() }
    LaunchedEffect(tracks, tool) {
        if (tool == AudioToolKind.MERGE && mergeUris.isEmpty() && tracks.size >= 2) {
            mergeUris.add(tracks[0].uri)
            mergeUris.add(tracks[1].uri)
        }
    }

    val durMs = (selectedTrack?.durationMs ?: 30_000L).coerceAtLeast(1000L)
    var rangeStart by remember(selectedTrack?.uri, tool) { mutableFloatStateOf(0f) }
    var rangeEnd by remember(selectedTrack?.uri, tool) { mutableFloatStateOf(1f) }
    var outputFormat by rememberSaveable(tool) { mutableStateOf(AudioOutputFormat.M4A_AAC) }
    var ringtoneTarget by rememberSaveable(tool) { mutableStateOf(RingtoneTarget.RINGTONE) }

    var fadeInSec by rememberSaveable(tool) { mutableFloatStateOf(2f) }
    var fadeOutSec by rememberSaveable(tool) { mutableFloatStateOf(3f) }
    var volumePercent by rememberSaveable(tool) { mutableIntStateOf(130) }
    var normalizePeak by rememberSaveable(tool) { mutableStateOf(true) }
    var speedFactor by rememberSaveable(tool) { mutableFloatStateOf(1.25f) }
    var pitchFactor by rememberSaveable(tool) { mutableFloatStateOf(1.0f) }

    var silenceDb by rememberSaveable(tool) { mutableFloatStateOf(-34f) }
    var minSilenceSec by rememberSaveable(tool) { mutableFloatStateOf(0.8f) }

    // Tag editor state (Room DB override)
    val existingTag = selectedTrack?.let { mediaTagsMap[it.uri] }
    var tagTitle by remember(selectedTrack?.uri, existingTag) { mutableStateOf(existingTag?.title ?: selectedTrack?.title.orEmpty()) }
    var tagArtist by remember(selectedTrack?.uri, existingTag) { mutableStateOf(existingTag?.artist ?: selectedTrack?.artistOrFolder.orEmpty()) }
    var tagAlbum by remember(selectedTrack?.uri, existingTag) { mutableStateOf(existingTag?.album ?: selectedTrack?.albumName.orEmpty()) }
    var tagLyrics by remember(selectedTrack?.uri, existingTag) { mutableStateOf(existingTag?.lyrics.orEmpty()) }

    // Real waveform bars for trim / ringtone / fade
    var waveformBars by remember { mutableStateOf<List<Float>>(emptyList()) }
    var loadingWave by remember { mutableStateOf(false) }

    LaunchedEffect(selectedTrack?.uri, tool) {
        if (tool != AudioToolKind.TRIM && tool != AudioToolKind.RINGTONE && tool != AudioToolKind.FADE) return@LaunchedEffect
        val track = selectedTrack ?: return@LaunchedEffect
        val parsed = runCatching { Uri.parse(track.uri) }.getOrNull() ?: return@LaunchedEffect
        loadingWave = true
        waveformBars = AudioEditorEngine.loadWaveformBars(context, parsed, barCount = 72)
        loadingWave = false
    }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = modifier.fillMaxSize(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .displayCutoutPadding()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("audio_tool_back_btn"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tool.title,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = tool.subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                tool.badge?.let { badge ->
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.padding(end = 8.dp),
                    ) {
                        Text(
                            text = badge,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }
            ThemedTopBarAccentRule()

            if (tracks.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(32.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AudioFile,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(48.dp),
                        )
                        Text("No audio tracks found", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Grant media access or add audio files to start editing.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                return@Column
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item(key = "audio_source_picker") {
                    if (tool != AudioToolKind.MERGE) {
                        Surface(
                            color = activeTheme.cardColor,
                            shape = RoundedCornerShape(activeTheme.shapes.cardCornerDp),
                            border = themedCardBorder(activeTheme),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(activeTheme.shapes.cardCornerDp))
                                .clickable(enabled = !isRunning) { showPicker = !showPicker }
                                .testTag("audio_tool_select_source"),
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.secondaryContainer),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        Icons.Rounded.AudioFile,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = selectedTrack?.title ?: "Choose an audio track",
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${selectedTrack?.artistOrFolder.orEmpty()} • ${formatDuration(durMs)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Text(
                                    text = if (showPicker) "Hide" else "Change",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    } else {
                        Text(
                            "Select 2 or more audio tracks to merge (${mergeUris.size} selected)",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }

                if (showPicker || tool == AudioToolKind.MERGE) {
                    items(tracks.take(40), key = { "apick_${it.uri}" }, contentType = { "audio_pick" }) { track ->
                        val isSelected = if (tool == AudioToolKind.MERGE) {
                            mergeUris.contains(track.uri)
                        } else {
                            track.uri == selectedTrack?.uri
                        }
                        Surface(
                            color = if (isSelected) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f) else activeTheme.cardColor,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(enabled = !isRunning) {
                                    if (tool == AudioToolKind.MERGE) {
                                        if (mergeUris.contains(track.uri)) mergeUris.remove(track.uri)
                                        else mergeUris.add(track.uri)
                                    } else {
                                        selectedUri = track.uri
                                        showPicker = false
                                        onResetExport()
                                    }
                                },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                if (tool == AudioToolKind.MERGE) {
                                    Checkbox(
                                        checked = isSelected,
                                        onCheckedChange = { checked ->
                                            if (checked) {
                                                if (!mergeUris.contains(track.uri)) mergeUris.add(track.uri)
                                            } else {
                                                mergeUris.remove(track.uri)
                                            }
                                        },
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        track.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        "${formatDuration(track.durationMs)} • ${formatFileSize(track.sizeBytes)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (tool == AudioToolKind.MERGE && isSelected) {
                                    Text(
                                        "#${mergeUris.indexOf(track.uri) + 1}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    }
                }

                // Real waveform canvas for Trim, Ringtone, Fade
                if (tool == AudioToolKind.TRIM || tool == AudioToolKind.RINGTONE || tool == AudioToolKind.FADE) {
                    item(key = "waveform") {
                        Surface(
                            color = activeTheme.cardColor,
                            shape = RoundedCornerShape(activeTheme.shapes.cardCornerDp),
                            border = themedCardBorder(activeTheme),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                val startMs = (rangeStart * durMs).toLong()
                                val endMs = (rangeEnd * durMs).toLong().coerceAtLeast(startMs + 300L)
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Start: ${formatDuration(startMs)}", style = MaterialTheme.typography.labelLarge)
                                    Text("Keep: ${formatDuration(endMs - startMs)}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                    Text("End: ${formatDuration(endMs)}", style = MaterialTheme.typography.labelLarge)
                                }
                                val activeColor = MaterialTheme.colorScheme.primary
                                val inactiveColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.30f)
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(84.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (loadingWave) {
                                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                                    } else {
                                        Canvas(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(horizontal = 8.dp, vertical = 10.dp),
                                        ) {
                                            val bars = waveformBars.ifEmpty { List(48) { 0.4f } }
                                            val step = size.width / bars.size.coerceAtLeast(1)
                                            val barW = (step * 0.62f).coerceAtLeast(2f)
                                            bars.forEachIndexed { idx, amp ->
                                                val frac = idx.toFloat() / bars.size.coerceAtLeast(1)
                                                val h = (amp * size.height).coerceAtLeast(4f)
                                                val top = (size.height - h) / 2f
                                                val inside = frac in rangeStart..rangeEnd
                                                drawRoundRect(
                                                    color = if (inside) activeColor else inactiveColor,
                                                    topLeft = Offset(idx * step + (step - barW) / 2f, top),
                                                    size = Size(barW, h),
                                                    cornerRadius = CornerRadius(barW / 2f, barW / 2f),
                                                )
                                            }
                                        }
                                    }
                                }
                                RangeSlider(
                                    value = rangeStart..rangeEnd,
                                    onValueChange = { r ->
                                        if (r.endInclusive - r.start >= 0.02f) {
                                            rangeStart = r.start
                                            rangeEnd = r.endInclusive
                                        }
                                    },
                                    enabled = !isRunning,
                                )
                            }
                        }
                    }
                }

                // Controls card
                item(key = "audio_controls") {
                    Surface(
                        color = activeTheme.cardColor,
                        shape = RoundedCornerShape(activeTheme.shapes.cardCornerDp),
                        border = themedCardBorder(activeTheme),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            when (tool) {
                                AudioToolKind.TRIM -> {
                                    Text("Output format", style = MaterialTheme.typography.titleSmall)
                                    FormatChipsRow(outputFormat, !isRunning) { outputFormat = it }
                                }
                                AudioToolKind.RINGTONE -> {
                                    Text("Save as", style = MaterialTheme.typography.titleSmall)
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        RingtoneTarget.entries.forEach { target ->
                                            FilterChip(
                                                selected = ringtoneTarget == target,
                                                onClick = { ringtoneTarget = target },
                                                enabled = !isRunning,
                                                label = { Text(target.label) },
                                            )
                                        }
                                    }
                                    Text(
                                        "Saved in ${ringtoneTarget.mediaSubfolder}/VeloPlay as M4A (AAC).",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                AudioToolKind.MERGE -> {
                                    Text("Output format", style = MaterialTheme.typography.titleSmall)
                                    FormatChipsRow(outputFormat, !isRunning) { outputFormat = it }
                                }
                                AudioToolKind.FADE -> {
                                    Text("Fade In: ${"%.1f".format(fadeInSec)}s", style = MaterialTheme.typography.labelLarge)
                                    Slider(
                                        value = fadeInSec,
                                        onValueChange = { fadeInSec = ((it * 2f).roundToInt() / 2f).coerceIn(0f, 10f) },
                                        valueRange = 0f..10f,
                                        enabled = !isRunning,
                                    )
                                    Text("Fade Out: ${"%.1f".format(fadeOutSec)}s", style = MaterialTheme.typography.labelLarge)
                                    Slider(
                                        value = fadeOutSec,
                                        onValueChange = { fadeOutSec = ((it * 2f).roundToInt() / 2f).coerceIn(0f, 10f) },
                                        valueRange = 0f..10f,
                                        enabled = !isRunning,
                                    )
                                }
                                AudioToolKind.VOLUME_NORMALIZE -> {
                                    Text(
                                        "Gain: $volumePercent%",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Slider(
                                        value = volumePercent.toFloat(),
                                        onValueChange = { volumePercent = it.roundToInt().coerceIn(10, 300) },
                                        valueRange = 10f..300f,
                                        enabled = !isRunning,
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Peak Normalize (-1 dBFS)", style = MaterialTheme.typography.titleSmall)
                                            Text(
                                                "Balances quiet recordings without clipping",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Switch(
                                            checked = normalizePeak,
                                            onCheckedChange = { normalizePeak = it },
                                            enabled = !isRunning,
                                        )
                                    }
                                }
                                AudioToolKind.SPEED_PITCH -> {
                                    Text(
                                        "Speed: ${"%.2f".format(speedFactor)}×",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Slider(
                                        value = speedFactor,
                                        onValueChange = { speedFactor = ((it * 20f).roundToInt() / 20f).coerceIn(0.5f, 2f) },
                                        valueRange = 0.5f..2.0f,
                                        enabled = !isRunning,
                                    )
                                    Text(
                                        "Pitch: ${"%.2f".format(pitchFactor)}×",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.secondary,
                                    )
                                    Slider(
                                        value = pitchFactor,
                                        onValueChange = { pitchFactor = ((it * 20f).roundToInt() / 20f).coerceIn(0.5f, 2f) },
                                        valueRange = 0.5f..2.0f,
                                        enabled = !isRunning,
                                    )
                                }
                                AudioToolKind.CONVERT -> {
                                    Text("Target format", style = MaterialTheme.typography.titleSmall)
                                    FormatChipsRow(outputFormat, !isRunning) { outputFormat = it }
                                    Text(
                                        "Note: MP3 encoding is not included because Android has no built-in MP3 encoder.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                AudioToolKind.EDIT_TAGS -> {
                                    Text(
                                        "Updates tags & lyrics inside VeloPlay's local library database (does not rewrite raw ID3 bytes on disk).",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    OutlinedTextField(
                                        value = tagTitle,
                                        onValueChange = { tagTitle = it },
                                        label = { Text("Title") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    OutlinedTextField(
                                        value = tagArtist,
                                        onValueChange = { tagArtist = it },
                                        label = { Text("Artist") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    OutlinedTextField(
                                        value = tagAlbum,
                                        onValueChange = { tagAlbum = it },
                                        label = { Text("Album") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    OutlinedTextField(
                                        value = tagLyrics,
                                        onValueChange = { tagLyrics = it },
                                        label = { Text("Lyrics / Notes") },
                                        minLines = 3,
                                        maxLines = 6,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                                AudioToolKind.SPLIT_SILENCE -> {
                                    Text(
                                        "Silence threshold: ${silenceDb.toInt()} dB",
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                    Slider(
                                        value = silenceDb,
                                        onValueChange = { silenceDb = it.roundToInt().toFloat().coerceIn(-45f, -20f) },
                                        valueRange = -45f..-20f,
                                        enabled = !isRunning,
                                    )
                                    Text(
                                        "Minimum silent gap: ${"%.1f".format(minSilenceSec)}s",
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                    Slider(
                                        value = minSilenceSec,
                                        onValueChange = { minSilenceSec = ((it * 10f).roundToInt() / 10f).coerceIn(0.4f, 2f) },
                                        valueRange = 0.4f..2.0f,
                                        enabled = !isRunning,
                                    )
                                    Text(
                                        "Exports up to 8 detected segments into Music/VeloPlay.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }

                // Export Status Card + optional Set Default Ringtone button
                if (exportState !is EditorExportState.Idle && tool != AudioToolKind.EDIT_TAGS) {
                    item(key = "audio_export_status") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            ExportStatusCard(
                                state = exportState,
                                onCancel = onCancelExport,
                                onPlay = onPlayOutput,
                                onDismiss = onResetExport,
                            )
                            if (tool == AudioToolKind.RINGTONE && exportState is EditorExportState.Success) {
                                OutlinedButton(
                                    onClick = {
                                        val outUri = runCatching { Uri.parse(exportState.output.uri) }.getOrNull()
                                        if (outUri == null) {
                                            onShowMessage("Invalid output URI")
                                            return@OutlinedButton
                                        }
                                        if (!Settings.System.canWrite(context)) {
                                            runCatching {
                                                val intent = Intent(
                                                    Settings.ACTION_MANAGE_WRITE_SETTINGS,
                                                    Uri.parse("package:${context.packageName}"),
                                                )
                                                context.startActivity(intent)
                                            }
                                            onShowMessage("Allow 'Modify system settings' then tap Set as Default again.")
                                        } else {
                                            val type = when (ringtoneTarget) {
                                                RingtoneTarget.RINGTONE -> RingtoneManager.TYPE_RINGTONE
                                                RingtoneTarget.NOTIFICATION -> RingtoneManager.TYPE_NOTIFICATION
                                                RingtoneTarget.ALARM -> RingtoneManager.TYPE_ALARM
                                            }
                                            val ok = runCatching {
                                                RingtoneManager.setActualDefaultRingtoneUri(context, type, outUri)
                                            }.isSuccess
                                            onShowMessage(
                                                if (ok) "Set as default ${ringtoneTarget.label.lowercase()}"
                                                else "Could not set default ringtone on this device",
                                            )
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("set_default_ringtone_btn"),
                                ) {
                                    Icon(Icons.Rounded.NotificationsActive, null, Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Set as Default ${ringtoneTarget.label}")
                                }
                            }
                        }
                    }
                }

                // Primary Action Button
                item(key = "audio_save_cta") {
                    val canSave = !isRunning && when (tool) {
                        AudioToolKind.MERGE -> mergeUris.size >= 2
                        else -> selectedTrack != null
                    }
                    Button(
                        enabled = canSave,
                        onClick = {
                            val track = selectedTrack
                            when (tool) {
                                AudioToolKind.TRIM -> if (track != null) {
                                    val sMs = (rangeStart * durMs).toLong()
                                    val eMs = (rangeEnd * durMs).toLong().coerceAtLeast(sMs + 300L)
                                    onStartExport("Trimming ${track.title}") { onP ->
                                        AudioEditorEngine.trimOrFadeOrGainAudio(
                                            context, Uri.parse(track.uri), track.title, "trim",
                                            sMs, eMs, outputFormat = outputFormat, onProgress = onP,
                                        )
                                    }
                                }
                                AudioToolKind.RINGTONE -> if (track != null) {
                                    val sMs = (rangeStart * durMs).toLong()
                                    val eMs = (rangeEnd * durMs).toLong().coerceAtLeast(sMs + 500L)
                                    onStartExport("Creating ${ringtoneTarget.label}") { onP ->
                                        AudioEditorEngine.trimOrFadeOrGainAudio(
                                            context, Uri.parse(track.uri), track.title, ringtoneTarget.label.lowercase(),
                                            sMs, eMs, fadeInMs = 300L, fadeOutMs = 600L,
                                            outputFormat = AudioOutputFormat.M4A_AAC,
                                            ringtoneTarget = ringtoneTarget,
                                            onProgress = onP,
                                        )
                                    }
                                }
                                AudioToolKind.MERGE -> {
                                    val uris = mergeUris.map { Uri.parse(it) }
                                    val base = tracks.firstOrNull { it.uri == mergeUris.firstOrNull() }?.title ?: "Merged"
                                    onStartExport("Merging ${uris.size} tracks") { onP ->
                                        AudioEditorEngine.mergeAudioTracks(context, uris, base, outputFormat, onP)
                                    }
                                }
                                AudioToolKind.FADE -> if (track != null) {
                                    val sMs = (rangeStart * durMs).toLong()
                                    val eMs = (rangeEnd * durMs).toLong().coerceAtLeast(sMs + 500L)
                                    onStartExport("Applying fades to ${track.title}") { onP ->
                                        AudioEditorEngine.trimOrFadeOrGainAudio(
                                            context, Uri.parse(track.uri), track.title, "fade",
                                            sMs, eMs,
                                            fadeInMs = (fadeInSec * 1000L).toLong(),
                                            fadeOutMs = (fadeOutSec * 1000L).toLong(),
                                            outputFormat = AudioOutputFormat.M4A_AAC,
                                            onProgress = onP,
                                        )
                                    }
                                }
                                AudioToolKind.VOLUME_NORMALIZE -> if (track != null) {
                                    onStartExport("Adjusting gain of ${track.title}") { onP ->
                                        AudioEditorEngine.trimOrFadeOrGainAudio(
                                            context, Uri.parse(track.uri), track.title, "gain",
                                            0L, durMs,
                                            gainMultiplier = volumePercent / 100f,
                                            normalize = normalizePeak,
                                            outputFormat = AudioOutputFormat.M4A_AAC,
                                            onProgress = onP,
                                        )
                                    }
                                }
                                AudioToolKind.SPEED_PITCH -> if (track != null) {
                                    onStartExport("Processing tempo for ${track.title}") { onP ->
                                        AudioEditorEngine.changeSpeedAndPitch(
                                            context, Uri.parse(track.uri), track.title, speedFactor, pitchFactor, onP,
                                        )
                                    }
                                }
                                AudioToolKind.CONVERT -> if (track != null) {
                                    onStartExport("Converting ${track.title}") { onP ->
                                        AudioEditorEngine.trimOrFadeOrGainAudio(
                                            context, Uri.parse(track.uri), track.title, "conv",
                                            0L, durMs,
                                            outputFormat = outputFormat,
                                            onProgress = onP,
                                        )
                                    }
                                }
                                AudioToolKind.EDIT_TAGS -> if (track != null) {
                                    onSaveTag(
                                        MediaTagOverride(
                                            uri = track.uri,
                                            title = tagTitle.trim().ifBlank { track.title },
                                            artist = tagArtist.trim(),
                                            album = tagAlbum.trim(),
                                            lyrics = tagLyrics.trim(),
                                        ),
                                    )
                                    onShowMessage("Tags & lyrics saved to library")
                                }
                                AudioToolKind.SPLIT_SILENCE -> if (track != null) {
                                    onStartExport("Splitting ${track.title} by silence") { onP ->
                                        AudioEditorEngine.splitBySilence(
                                            context, Uri.parse(track.uri), track.title,
                                            silenceThresholdDb = silenceDb,
                                            minSilenceMs = (minSilenceSec * 1000L).toLong(),
                                            onProgress = onP,
                                        )
                                    }
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("audio_tool_save_btn"),
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = when {
                                tool == AudioToolKind.EDIT_TAGS -> "Save Tags"
                                isRunning -> "Exporting…"
                                else -> "Save Copy to Library"
                            },
                            style = MaterialTheme.typography.titleSmall,
                        )
                    }
                    if (tool != AudioToolKind.EDIT_TAGS) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Original audio file is never modified.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FormatChipsRow(
    selected: AudioOutputFormat,
    enabled: Boolean,
    onSelect: (AudioOutputFormat) -> Unit,
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        AudioOutputFormat.entries.forEach { fmt ->
            FilterChip(
                selected = selected == fmt,
                onClick = { onSelect(fmt) },
                enabled = enabled,
                label = { Text(fmt.label) },
            )
        }
    }
}
