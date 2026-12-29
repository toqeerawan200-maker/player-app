package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallSplit
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.FileCopy
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.Gif
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.JoinFull
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.model.MediaItemData
import com.example.editor.AudioToolKind
import com.example.editor.VideoToolKind
import com.example.player.AudioConversionResult
import com.example.player.RecompDiagnostics
import com.example.ui.ConversionUiState
import com.example.ui.components.VideoToAudioConverterCard
import com.example.ui.components.formatDuration
import com.example.ui.theme.LocalAppTheme
import com.example.ui.theme.ThemedTopBarAccentRule
import com.example.ui.theme.themedCardBorder
import kotlin.math.roundToInt

private data class ToolTile(
    val id: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val tint: Color,
    val container: Color,
    val badge: String? = null,
    val onClick: () -> Unit,
)

/**
 * Grouped Tools Hub: VIDEO TOOLS, AUDIO TOOLS, and UTILITIES.
 * Opening any editor lazily initializes its own lightweight screen; nothing runs while browsing.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToolsScreen(
    videos: List<MediaItemData>,
    conversionState: ConversionUiState,
    sleepTimerRemainingSec: Int,
    sleepAtEndOfTrack: Boolean,
    playbackSpeed: Float,
    pitch: Float,
    subtitleDelayMs: Long,
    abLoopStartMs: Long?,
    abLoopEndMs: Long?,
    hasActiveMedia: Boolean,
    recycleBinCount: Int,
    lockedVaultCount: Int,
    bottomContentPadding: Dp,
    onOpenVideoTool: (VideoToolKind) -> Unit = {},
    onOpenAudioTool: (AudioToolKind) -> Unit = {},
    onStartConvertVideo: (MediaItemData) -> Unit,
    onPickVideoToConvert: () -> Unit,
    onCancelConversion: () -> Unit,
    onResetConversion: () -> Unit,
    onPlayConvertedAudio: (AudioConversionResult) -> Unit,
    onOpenSleepTimer: () -> Unit,
    onSpeedChange: (Float) -> Unit,
    onPitchChange: (Float) -> Unit,
    onOpenEqualizer: () -> Unit,
    onPickSubtitleFile: () -> Unit,
    onSubtitleDelayChange: (Long) -> Unit,
    onSetAbLoopPoint: () -> Unit,
    onClearAbLoop: () -> Unit,
    onOpenDuplicatesFinder: () -> Unit,
    onOpenRecycleBin: () -> Unit,
    onOpenVault: () -> Unit,
    onOpenNetworkStream: () -> Unit,
    onImportM3u: () -> Unit,
    onExportM3u: () -> Unit,
    onOpenCarMode: () -> Unit,
    onCleanCache: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenThemes: () -> Unit = {},
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    RecompDiagnostics.record("ToolsScreen")
    var showSpeedPitchSheet by rememberSaveable { mutableStateOf(false) }
    var showSubtitleToolsSheet by rememberSaveable { mutableStateOf(false) }
    var showConverterCard by rememberSaveable { mutableStateOf(false) }

    val sleepSubtitle = when {
        sleepTimerRemainingSec > 0 -> "%02d:%02d left".format(sleepTimerRemainingSec / 60, sleepTimerRemainingSec % 60)
        sleepAtEndOfTrack -> "End of track"
        else -> "Auto-pause timer"
    }

    val abSubtitle = when {
        abLoopStartMs != null && abLoopEndMs != null -> "${formatDuration(abLoopStartMs)} – ${formatDuration(abLoopEndMs)}"
        abLoopStartMs != null -> "A set: ${formatDuration(abLoopStartMs)}"
        hasActiveMedia -> "Tap to mark A / B"
        else -> "Play media first"
    }

    val activeTheme = LocalAppTheme.current
    val primary = MaterialTheme.colorScheme.primary
    val primaryBox = MaterialTheme.colorScheme.primaryContainer
    val secondary = MaterialTheme.colorScheme.secondary
    val secondaryBox = MaterialTheme.colorScheme.secondaryContainer
    val tertiary = MaterialTheme.colorScheme.tertiary
    val tertiaryBox = MaterialTheme.colorScheme.tertiaryContainer

    val videoTools = VideoToolKind.entries.map { kind ->
        val icon = when (kind) {
            VideoToolKind.TRIM -> Icons.Rounded.ContentCut
            VideoToolKind.SPLIT -> Icons.AutoMirrored.Rounded.CallSplit
            VideoToolKind.MERGE -> Icons.Rounded.JoinFull
            VideoToolKind.MIRROR -> Icons.Rounded.Flip
            VideoToolKind.ROTATE -> Icons.Rounded.RotateRight
            VideoToolKind.CROP -> Icons.Rounded.Crop
            VideoToolKind.SPEED -> Icons.Rounded.Speed
            VideoToolKind.MUTE -> Icons.AutoMirrored.Rounded.VolumeOff
            VideoToolKind.EXTRACT_AUDIO -> Icons.Rounded.AudioFile
            VideoToolKind.COMPRESS -> Icons.Rounded.Compress
            VideoToolKind.VOLUME -> Icons.AutoMirrored.Rounded.VolumeUp
            VideoToolKind.TO_GIF -> Icons.Rounded.Gif
            VideoToolKind.CAPTURE_FRAME -> Icons.Rounded.PhotoCamera
        }
        ToolTile(
            id = "video_${kind.name.lowercase()}",
            title = kind.title,
            subtitle = kind.subtitle,
            icon = icon,
            tint = primary,
            container = primaryBox,
            badge = kind.badge,
            onClick = { onOpenVideoTool(kind) },
        )
    }

    val audioTools = AudioToolKind.entries.map { kind ->
        val icon = when (kind) {
            AudioToolKind.TRIM -> Icons.Rounded.ContentCut
            AudioToolKind.RINGTONE -> Icons.Rounded.NotificationsActive
            AudioToolKind.MERGE -> Icons.Rounded.JoinFull
            AudioToolKind.FADE -> Icons.Rounded.GraphicEq
            AudioToolKind.VOLUME_NORMALIZE -> Icons.AutoMirrored.Rounded.VolumeUp
            AudioToolKind.SPEED_PITCH -> Icons.Rounded.Speed
            AudioToolKind.CONVERT -> Icons.Rounded.SwapHoriz
            AudioToolKind.EDIT_TAGS -> Icons.Rounded.EditNote
            AudioToolKind.SPLIT_SILENCE -> Icons.AutoMirrored.Rounded.CallSplit
        }
        ToolTile(
            id = "audio_${kind.name.lowercase()}",
            title = kind.title,
            subtitle = kind.subtitle,
            icon = icon,
            tint = secondary,
            container = secondaryBox,
            badge = kind.badge,
            onClick = { onOpenAudioTool(kind) },
        )
    }

    val utilities = listOf(
        ToolTile(
            id = "themes",
            title = "Themes",
            subtitle = activeTheme.name,
            icon = Icons.Rounded.Palette,
            tint = primary,
            container = primaryBox,
            onClick = onOpenThemes,
        ),
        ToolTile(
            id = "video_to_audio_quick",
            title = "Quick Extract",
            subtitle = "M4A inline converter",
            icon = Icons.Rounded.AudioFile,
            tint = primary,
            container = primaryBox,
            onClick = { showConverterCard = !showConverterCard },
        ),
        ToolTile(
            id = "sleep_timer",
            title = "Sleep Timer",
            subtitle = sleepSubtitle,
            icon = Icons.Rounded.Bedtime,
            tint = secondary,
            container = secondaryBox,
            onClick = onOpenSleepTimer,
        ),
        ToolTile(
            id = "speed_pitch_live",
            title = "Live Speed/Pitch",
            subtitle = "${"%.2f".format(playbackSpeed)}x • ${"%.2f".format(pitch)}x",
            icon = Icons.Rounded.Speed,
            tint = tertiary,
            container = tertiaryBox,
            onClick = { showSpeedPitchSheet = true },
        ),
        ToolTile(
            id = "equalizer",
            title = "Equalizer",
            subtitle = "10-band & 300% boost",
            icon = Icons.Rounded.Equalizer,
            tint = primary,
            container = primaryBox,
            onClick = onOpenEqualizer,
        ),
        ToolTile(
            id = "subtitles",
            title = "Subtitle Tools",
            subtitle = if (subtitleDelayMs == 0L) "Load & sync delay" else "Delay: ${if (subtitleDelayMs > 0) "+" else ""}${subtitleDelayMs} ms",
            icon = Icons.Rounded.ClosedCaption,
            tint = secondary,
            container = secondaryBox,
            onClick = { showSubtitleToolsSheet = true },
        ),
        ToolTile(
            id = "ab_repeat",
            title = "A-B Repeat",
            subtitle = abSubtitle,
            icon = Icons.Rounded.Repeat,
            tint = tertiary,
            container = tertiaryBox,
            onClick = {
                if (abLoopStartMs != null && abLoopEndMs != null) {
                    onClearAbLoop()
                } else {
                    onSetAbLoopPoint()
                }
            },
        ),
        ToolTile(
            id = "duplicates",
            title = "Duplicates Finder",
            subtitle = "Scan library copies",
            icon = Icons.Rounded.FileCopy,
            tint = primary,
            container = primaryBox,
            onClick = onOpenDuplicatesFinder,
        ),
        ToolTile(
            id = "recycle_bin",
            title = "Recycle Bin",
            subtitle = if (recycleBinCount > 0) "$recycleBinCount deleted item${if (recycleBinCount != 1) "s" else ""}" else "Empty",
            icon = Icons.Rounded.DeleteSweep,
            tint = MaterialTheme.colorScheme.error,
            container = MaterialTheme.colorScheme.errorContainer,
            onClick = onOpenRecycleBin,
        ),
        ToolTile(
            id = "vault",
            title = "Private Vault",
            subtitle = if (lockedVaultCount > 0) "$lockedVaultCount locked" else "PIN & biometrics",
            icon = Icons.Rounded.Lock,
            tint = secondary,
            container = secondaryBox,
            onClick = onOpenVault,
        ),
        ToolTile(
            id = "network_stream",
            title = "Network Stream",
            subtitle = "Open HLS / HTTP URL",
            icon = Icons.Rounded.Link,
            tint = tertiary,
            container = tertiaryBox,
            onClick = onOpenNetworkStream,
        ),
        ToolTile(
            id = "m3u_import",
            title = "Import M3U",
            subtitle = "Load playlist file",
            icon = Icons.Rounded.FileDownload,
            tint = primary,
            container = primaryBox,
            onClick = onImportM3u,
        ),
        ToolTile(
            id = "m3u_export",
            title = "Export M3U",
            subtitle = "Save playlists",
            icon = Icons.Rounded.FileUpload,
            tint = secondary,
            container = secondaryBox,
            onClick = onExportM3u,
        ),
        ToolTile(
            id = "car_mode",
            title = "Car Mode",
            subtitle = "Big touch controls",
            icon = Icons.Rounded.DirectionsCar,
            tint = tertiary,
            container = tertiaryBox,
            onClick = onOpenCarMode,
        ),
        ToolTile(
            id = "storage_cleaner",
            title = "Storage Cleaner",
            subtitle = "Clear thumb cache",
            icon = Icons.Rounded.CleaningServices,
            tint = primary,
            container = primaryBox,
            onClick = onCleanCache,
        ),
        ToolTile(
            id = "history",
            title = "History",
            subtitle = "Recently watched & played",
            icon = Icons.Rounded.History,
            tint = secondary,
            container = secondaryBox,
            onClick = onOpenHistory,
        ),
    )

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 156.dp),
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 12.dp,
            bottom = bottomContentPadding,
        ),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "tools_header", span = { GridItemSpan(maxLineSpan) }, contentType = "header") {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Tools", style = MaterialTheme.typography.headlineMedium)
                        Text(
                            "${videoTools.size} video • ${audioTools.size} audio • ${utilities.size} utilities",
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
                ThemedTopBarAccentRule()
            }
        }

        if (showConverterCard || conversionState !is ConversionUiState.Idle) {
            item(key = "inline_converter", span = { GridItemSpan(maxLineSpan) }, contentType = "converter") {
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
        }

        item(key = "hdr_video_tools", span = { GridItemSpan(maxLineSpan) }, contentType = "section_header") {
            ToolSectionHeader("VIDEO TOOLS", "${videoTools.size} tools • saves to Movies/VeloPlay")
        }
        items(videoTools, key = { it.id }, contentType = { "tool_tile" }) { tool ->
            ToolTileCard(tool)
        }

        item(key = "hdr_audio_tools", span = { GridItemSpan(maxLineSpan) }, contentType = "section_header") {
            ToolSectionHeader("AUDIO TOOLS", "${audioTools.size} tools • saves to Music/VeloPlay")
        }
        items(audioTools, key = { it.id }, contentType = { "tool_tile" }) { tool ->
            ToolTileCard(tool)
        }

        item(key = "hdr_utilities", span = { GridItemSpan(maxLineSpan) }, contentType = "section_header") {
            ToolSectionHeader("UTILITIES", "${utilities.size} quick actions")
        }
        items(utilities, key = { it.id }, contentType = { "tool_tile" }) { tool ->
            ToolTileCard(tool)
        }
    }

    if (showSpeedPitchSheet) {
        ModalBottomSheet(onDismissRequest = { showSpeedPitchSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Live Playback Speed & Pitch", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Speed: ${"%.2f".format(playbackSpeed)}x",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                Slider(
                    value = playbackSpeed.coerceIn(0.25f, 4.0f),
                    onValueChange = { onSpeedChange(((it * 20f).roundToInt() / 20f).coerceIn(0.25f, 4.0f)) },
                    valueRange = 0.25f..4.0f,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(0.5f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { preset ->
                        FilterChip(
                            selected = kotlin.math.abs(playbackSpeed - preset) < 0.03f,
                            onClick = { onSpeedChange(preset) },
                            label = { Text("${preset}x", maxLines = 1) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                Text(
                    "Pitch: ${"%.2f".format(pitch)}x",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.secondary,
                )
                Slider(
                    value = pitch.coerceIn(0.5f, 2.0f),
                    onValueChange = { onPitchChange(((it * 20f).roundToInt() / 20f).coerceIn(0.5f, 2.0f)) },
                    valueRange = 0.5f..2.0f,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            onSpeedChange(1.0f)
                            onPitchChange(1.0f)
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Reset")
                    }
                    Button(
                        onClick = { showSpeedPitchSheet = false },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Done")
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showSubtitleToolsSheet) {
        ModalBottomSheet(onDismissRequest = { showSubtitleToolsSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Subtitle Tools", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Load an external .SRT / .VTT / .ASS file or adjust subtitle sync delay.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(
                    onClick = {
                        showSubtitleToolsSheet = false
                        onPickSubtitleFile()
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Rounded.ClosedCaption, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Load External Subtitle")
                }
                Text(
                    "Subtitle Delay: ${if (subtitleDelayMs > 0) "+" else ""}$subtitleDelayMs ms",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                Slider(
                    value = subtitleDelayMs.coerceIn(-10_000L, 10_000L).toFloat(),
                    onValueChange = { onSubtitleDelayChange((it / 100f).roundToInt() * 100L) },
                    valueRange = -10_000f..10_000f,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = { onSubtitleDelayChange((subtitleDelayMs - 500L).coerceAtLeast(-30_000L)) },
                        modifier = Modifier.weight(1f),
                    ) { Text("-0.5s") }
                    OutlinedButton(
                        onClick = { onSubtitleDelayChange(0L) },
                        modifier = Modifier.weight(1f),
                    ) { Text("0 ms") }
                    OutlinedButton(
                        onClick = { onSubtitleDelayChange((subtitleDelayMs + 500L).coerceAtMost(30_000L)) },
                        modifier = Modifier.weight(1f),
                    ) { Text("+0.5s") }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun ToolSectionHeader(title: String, subtitle: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ToolTileCard(tool: ToolTile) {
    val activeTheme = LocalAppTheme.current
    Surface(
        color = activeTheme.cardColor,
        shape = RoundedCornerShape(activeTheme.shapes.cardCornerDp),
        border = themedCardBorder(activeTheme),
        shadowElevation = activeTheme.shapes.cardElevationDp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(activeTheme.shapes.cardCornerDp))
            .clickable(onClick = tool.onClick)
            .testTag("tool_tile_${tool.id}"),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(tool.container),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = tool.icon,
                        contentDescription = null,
                        tint = tool.tint,
                        modifier = Modifier.size(22.dp),
                    )
                }
                tool.badge?.let { badge ->
                    Surface(
                        color = tool.container,
                        shape = RoundedCornerShape(6.dp),
                    ) {
                        Text(
                            text = badge,
                            style = MaterialTheme.typography.labelSmall,
                            color = tool.tint,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = tool.title,
                    style = MaterialTheme.typography.titleSmall,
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
        }
    }
}
