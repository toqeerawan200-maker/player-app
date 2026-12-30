package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.MediaItemData
import com.example.editor.CompressPreset
import com.example.editor.CropAspect
import com.example.editor.EditorExportState
import com.example.editor.ExportOutput
import com.example.editor.VideoEditorEngine
import com.example.editor.VideoToolKind
import com.example.ui.components.formatDuration
import com.example.ui.components.formatFileSize
import com.example.ui.theme.LocalAppTheme
import com.example.ui.theme.ThemedTopBarAccentRule
import com.example.ui.theme.themedCardBorder
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * Lazy full-screen Video Editor supporting all 13 VideoToolKind operations.
 * Heavy frame extraction and Media3 Transformer encoding run only while this screen is open
 * and the user actively triggers Save. Originals are never modified; outputs go to Movies/VeloPlay,
 * Pictures/VeloPlay, or Music/VeloPlay via MediaStore.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VideoToolScreen(
    tool: VideoToolKind,
    videos: List<MediaItemData>,
    exportState: EditorExportState,
    onStartExport: (label: String, task: suspend (onProgress: (Float) -> Unit) -> Result<ExportOutput>) -> Unit,
    onCancelExport: () -> Unit,
    onResetExport: () -> Unit,
    onPlayOutput: (ExportOutput) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val activeTheme = LocalAppTheme.current
    val isRunning = exportState is EditorExportState.Running

    var selectedVideoUri by rememberSaveable(tool) { mutableStateOf(videos.firstOrNull()?.uri) }
    val selectedVideo = remember(videos, selectedVideoUri) {
        videos.firstOrNull { it.uri == selectedVideoUri } ?: videos.firstOrNull()
    }
    var showPicker by rememberSaveable(tool) { mutableStateOf(false) }

    // Multi-select state for MERGE
    val mergeUris = remember(tool) { mutableStateListOf<String>() }
    LaunchedEffect(videos, tool) {
        if (tool == VideoToolKind.MERGE && mergeUris.isEmpty() && videos.size >= 2) {
            mergeUris.add(videos[0].uri)
            mergeUris.add(videos[1].uri)
        }
    }

    // Per-tool parameters
    val durMs = (selectedVideo?.durationMs ?: 10_000L).coerceAtLeast(1000L)
    var trimRangeStart by remember(selectedVideo?.uri, tool) { mutableFloatStateOf(0f) }
    var trimRangeEnd by remember(selectedVideo?.uri, tool) { mutableFloatStateOf(1f) }
    var fastKeyframeCut by rememberSaveable(tool) { mutableStateOf(true) }

    var splitParts by rememberSaveable(tool) { mutableIntStateOf(2) }
    var flipH by rememberSaveable(tool) { mutableStateOf(true) }
    var flipV by rememberSaveable(tool) { mutableStateOf(false) }
    var rotateDeg by rememberSaveable(tool) { mutableIntStateOf(90) }
    var cropAspect by rememberSaveable(tool) { mutableStateOf(CropAspect.SQUARE) }
    var speedFactor by rememberSaveable(tool) { mutableFloatStateOf(1.5f) }
    var compressPreset by rememberSaveable(tool) { mutableStateOf(CompressPreset.MEDIUM) }
    var volumePercent by rememberSaveable(tool) { mutableIntStateOf(150) }

    var gifStartMs by remember(selectedVideo?.uri, tool) { mutableLongStateOf(0L) }
    var gifDurationSec by rememberSaveable(tool) { mutableIntStateOf(3) }
    var gifFps by rememberSaveable(tool) { mutableIntStateOf(6) }

    var capturePosMs by remember(selectedVideo?.uri, tool) { mutableLongStateOf((durMs / 3L).coerceAtLeast(0L)) }

    // Preview bitmaps (recycled cleanly on disposal/change)
    var stripFrames by remember { mutableStateOf<List<Bitmap>>(emptyList()) }
    var singleFrame by remember { mutableStateOf<Bitmap?>(null) }
    var loadingPreview by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
            stripFrames.forEach { runCatching { it.recycle() } }
            singleFrame?.let { runCatching { it.recycle() } }
        }
    }

    LaunchedEffect(selectedVideo?.uri, tool) {
        val vid = selectedVideo ?: return@LaunchedEffect
        val parsedUri = runCatching { Uri.parse(vid.uri) }.getOrNull() ?: return@LaunchedEffect
        loadingPreview = true
        if (tool == VideoToolKind.TRIM || tool == VideoToolKind.SPLIT || tool == VideoToolKind.TO_GIF) {
            val loaded = VideoEditorEngine.loadVideoPreviewFrames(context, parsedUri, vid.durationMs, count = 8)
            stripFrames.forEach { runCatching { it.recycle() } }
            stripFrames = loaded
        } else {
            val frame = VideoEditorEngine.loadSingleFrame(context, parsedUri, capturePosMs.coerceIn(0L, durMs))
            singleFrame?.let { runCatching { it.recycle() } }
            singleFrame = frame
        }
        loadingPreview = false
    }

    // Debounced frame scrub preview for CAPTURE_FRAME
    LaunchedEffect(capturePosMs, selectedVideo?.uri, tool) {
        if (tool != VideoToolKind.CAPTURE_FRAME) return@LaunchedEffect
        val vid = selectedVideo ?: return@LaunchedEffect
        val parsedUri = runCatching { Uri.parse(vid.uri) }.getOrNull() ?: return@LaunchedEffect
        delay(180L)
        val frame = VideoEditorEngine.loadSingleFrame(context, parsedUri, capturePosMs)
        if (frame != null) {
            singleFrame?.let { runCatching { it.recycle() } }
            singleFrame = frame
        }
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
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("video_tool_back_btn"),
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
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.padding(end = 8.dp),
                    ) {
                        Text(
                            text = badge,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }
            ThemedTopBarAccentRule()

            if (videos.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(32.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VideoFile,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(48.dp),
                        )
                        Text("No videos found in library", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Grant media access or add a video file to start editing.",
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
                // Source Video Selector (single or merge summary)
                item(key = "source_picker") {
                    if (tool != VideoToolKind.MERGE) {
                        Surface(
                            color = activeTheme.cardColor,
                            shape = RoundedCornerShape(activeTheme.shapes.cardCornerDp),
                            border = themedCardBorder(activeTheme),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(activeTheme.shapes.cardCornerDp))
                                .clickable(enabled = !isRunning) { showPicker = !showPicker }
                                .testTag("video_tool_select_source"),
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
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        Icons.Rounded.VideoFile,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = selectedVideo?.title ?: "Choose a video",
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val meta = buildString {
                                        selectedVideo?.let {
                                            append(formatDuration(it.durationMs))
                                            if (it.sizeBytes > 0L) append(" • ${formatFileSize(it.sizeBytes)}")
                                            it.resolutionLabel?.let { r -> append(" • $r") }
                                        }
                                    }
                                    Text(
                                        text = meta,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                            "Select 2 or more videos to merge (${mergeUris.size} selected)",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }

                // Inline picker list
                if (showPicker || tool == VideoToolKind.MERGE) {
                    items(videos.take(40), key = { "pick_${it.uri}" }, contentType = { "video_pick" }) { vid ->
                        val isSelected = if (tool == VideoToolKind.MERGE) {
                            mergeUris.contains(vid.uri)
                        } else {
                            vid.uri == selectedVideo?.uri
                        }
                        Surface(
                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f) else activeTheme.cardColor,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(enabled = !isRunning) {
                                    if (tool == VideoToolKind.MERGE) {
                                        if (mergeUris.contains(vid.uri)) mergeUris.remove(vid.uri)
                                        else mergeUris.add(vid.uri)
                                    } else {
                                        selectedVideoUri = vid.uri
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
                                if (tool == VideoToolKind.MERGE) {
                                    Checkbox(
                                        checked = isSelected,
                                        onCheckedChange = { checked ->
                                            if (checked) {
                                                if (!mergeUris.contains(vid.uri)) mergeUris.add(vid.uri)
                                            } else {
                                                mergeUris.remove(vid.uri)
                                            }
                                        },
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        vid.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        "${formatDuration(vid.durationMs)} • ${formatFileSize(vid.sizeBytes)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (tool == VideoToolKind.MERGE && isSelected) {
                                    Text(
                                        "#${mergeUris.indexOf(vid.uri) + 1}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    }
                }

                // Live Visual Preview Card
                if (tool != VideoToolKind.MERGE && tool != VideoToolKind.EXTRACT_AUDIO) {
                    item(key = "preview") {
                        Surface(
                            color = activeTheme.cardColor,
                            shape = RoundedCornerShape(activeTheme.shapes.cardCornerDp),
                            border = themedCardBorder(activeTheme),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    "Preview",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.secondary,
                                )
                                if (tool == VideoToolKind.TRIM || tool == VideoToolKind.SPLIT || tool == VideoToolKind.TO_GIF) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(72.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(MaterialTheme.colorScheme.surfaceVariant),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (loadingPreview) {
                                            CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                                        } else if (stripFrames.isNotEmpty()) {
                                            Row(modifier = Modifier.fillMaxSize()) {
                                                stripFrames.forEach { bmp ->
                                                    Image(
                                                        bitmap = bmp.asImageBitmap(),
                                                        contentDescription = "Video frame preview",
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .fillMaxHeight(),
                                                    )
                                                }
                                            }
                                            // Highlight selected window
                                            if (tool == VideoToolKind.TRIM) {
                                                Row(modifier = Modifier.fillMaxSize()) {
                                                    if (trimRangeStart > 0.01f) {
                                                        Box(
                                                            modifier = Modifier
                                                                .weight(trimRangeStart)
                                                                .fillMaxHeight()
                                                                .background(Color.Black.copy(alpha = 0.55f)),
                                                        )
                                                    }
                                                    Box(
                                                        modifier = Modifier
                                                            .weight((trimRangeEnd - trimRangeStart).coerceAtLeast(0.02f))
                                                            .fillMaxHeight()
                                                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                                                    )
                                                    if (trimRangeEnd < 0.99f) {
                                                        Box(
                                                            modifier = Modifier
                                                                .weight(1f - trimRangeEnd)
                                                                .fillMaxHeight()
                                                                .background(Color.Black.copy(alpha = 0.55f)),
                                                        )
                                                    }
                                                }
                                            }
                                        } else {
                                            Text("Preview unavailable", style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(16f / 9f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(MaterialTheme.colorScheme.surfaceVariant),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        val bmp = singleFrame
                                        if (loadingPreview && bmp == null) {
                                            CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.dp)
                                        } else if (bmp != null) {
                                            Image(
                                                bitmap = bmp.asImageBitmap(),
                                                contentDescription = "Selected video frame",
                                                contentScale = ContentScale.Fit,
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .graphicsLayer {
                                                        if (tool == VideoToolKind.MIRROR) {
                                                            scaleX = if (flipH) -1f else 1f
                                                            scaleY = if (flipV) -1f else 1f
                                                        }
                                                        if (tool == VideoToolKind.ROTATE) {
                                                            rotationZ = rotateDeg.toFloat()
                                                        }
                                                    },
                                            )
                                        } else {
                                            Text("Could not decode frame", style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Tool-Specific Controls
                item(key = "controls") {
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
                                VideoToolKind.TRIM -> {
                                    val startMs = (trimRangeStart * durMs).toLong()
                                    val endMs = (trimRangeEnd * durMs).toLong().coerceAtLeast(startMs + 250L)
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("Start: ${formatDuration(startMs)}", style = MaterialTheme.typography.labelLarge)
                                        Text("Keep: ${formatDuration(endMs - startMs)}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                        Text("End: ${formatDuration(endMs)}", style = MaterialTheme.typography.labelLarge)
                                    }
                                    RangeSlider(
                                        value = trimRangeStart..trimRangeEnd,
                                        onValueChange = { range ->
                                            if (range.endInclusive - range.start >= 0.02f) {
                                                trimRangeStart = range.start
                                                trimRangeEnd = range.endInclusive
                                            }
                                        },
                                        enabled = !isRunning,
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Fast keyframe cut", style = MaterialTheme.typography.titleSmall)
                                            Text(
                                                if (fastKeyframeCut) "Instant copy without re-encoding (nearest keyframe)"
                                                else "Frame-accurate re-encode via Media3",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Switch(
                                            checked = fastKeyframeCut,
                                            onCheckedChange = { fastKeyframeCut = it },
                                            enabled = !isRunning,
                                        )
                                    }
                                }

                                VideoToolKind.SPLIT -> {
                                    Text("Number of equal parts", style = MaterialTheme.typography.titleSmall)
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        listOf(2, 3, 4, 5, 6).forEach { count ->
                                            FilterChip(
                                                selected = splitParts == count,
                                                onClick = { splitParts = count },
                                                enabled = !isRunning,
                                                label = { Text("$count parts") },
                                            )
                                        }
                                    }
                                    Text(
                                        "Each part ≈ ${formatDuration(durMs / splitParts)}. Saved in Movies/VeloPlay.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }

                                VideoToolKind.MERGE -> {
                                    Text(
                                        "Clips are normalized to 720p and joined in selection order via Media3 Transformer.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }

                                VideoToolKind.MIRROR -> {
                                    Text("Flip direction", style = MaterialTheme.typography.titleSmall)
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        FilterChip(
                                            selected = flipH,
                                            onClick = { flipH = !flipH },
                                            enabled = !isRunning,
                                            leadingIcon = { Icon(Icons.Rounded.Flip, null, Modifier.size(18.dp)) },
                                            label = { Text("Horizontal") },
                                        )
                                        FilterChip(
                                            selected = flipV,
                                            onClick = { flipV = !flipV },
                                            enabled = !isRunning,
                                            label = { Text("Vertical") },
                                        )
                                    }
                                }

                                VideoToolKind.ROTATE -> {
                                    Text("Rotation angle (clockwise)", style = MaterialTheme.typography.titleSmall)
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        listOf(90, 180, 270).forEach { deg ->
                                            FilterChip(
                                                selected = rotateDeg == deg,
                                                onClick = { rotateDeg = deg },
                                                enabled = !isRunning,
                                                leadingIcon = { Icon(Icons.Rounded.RotateRight, null, Modifier.size(18.dp)) },
                                                label = { Text("${deg}°") },
                                            )
                                        }
                                    }
                                }

                                VideoToolKind.CROP -> {
                                    Text("Target aspect ratio (center crop)", style = MaterialTheme.typography.titleSmall)
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        CropAspect.entries.forEach { aspect ->
                                            FilterChip(
                                                selected = cropAspect == aspect,
                                                onClick = { cropAspect = aspect },
                                                enabled = !isRunning,
                                                label = { Text(aspect.label) },
                                            )
                                        }
                                    }
                                }

                                VideoToolKind.SPEED -> {
                                    Text(
                                        "Playback speed: ${"%.2f".format(speedFactor)}×",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Slider(
                                        value = speedFactor,
                                        onValueChange = { speedFactor = ((it * 20f).roundToInt() / 20f).coerceIn(0.25f, 4f) },
                                        valueRange = 0.25f..4.0f,
                                        enabled = !isRunning,
                                    )
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        listOf(0.25f, 0.5f, 0.75f, 1.25f, 1.5f, 2f, 3f, 4f).forEach { preset ->
                                            FilterChip(
                                                selected = kotlin.math.abs(speedFactor - preset) < 0.03f,
                                                onClick = { speedFactor = preset },
                                                enabled = !isRunning,
                                                label = { Text("${preset}×") },
                                            )
                                        }
                                    }
                                }

                                VideoToolKind.MUTE -> {
                                    Text(
                                        "Removes the audio track completely while keeping the video stream. Output saves to Movies/VeloPlay.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }

                                VideoToolKind.EXTRACT_AUDIO -> {
                                    Text(
                                        "Extracts the audio track into Music/VeloPlay as M4A (AAC). MP3 encoding is not included because Android has no built-in MP3 encoder.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }

                                VideoToolKind.COMPRESS -> {
                                    Text("Quality preset", style = MaterialTheme.typography.titleSmall)
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        CompressPreset.entries.forEach { preset ->
                                            FilterChip(
                                                selected = compressPreset == preset,
                                                onClick = { compressPreset = preset },
                                                enabled = !isRunning,
                                                label = { Text(preset.label) },
                                            )
                                        }
                                    }
                                    Text(
                                        "Re-encodes H.264 video at ~${compressPreset.videoBitrate / 1000} kbps.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }

                                VideoToolKind.VOLUME -> {
                                    Text(
                                        "Volume gain: $volumePercent%",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Slider(
                                        value = volumePercent.toFloat(),
                                        onValueChange = { volumePercent = it.roundToInt().coerceIn(0, 300) },
                                        valueRange = 0f..300f,
                                        enabled = !isRunning,
                                    )
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        listOf(50, 100, 150, 200, 300).forEach { pct ->
                                            FilterChip(
                                                selected = volumePercent == pct,
                                                onClick = { volumePercent = pct },
                                                enabled = !isRunning,
                                                label = { Text("$pct%") },
                                            )
                                        }
                                    }
                                }

                                VideoToolKind.TO_GIF -> {
                                    Text("Start time: ${formatDuration(gifStartMs)}", style = MaterialTheme.typography.labelLarge)
                                    Slider(
                                        value = gifStartMs.toFloat().coerceIn(0f, durMs.toFloat()),
                                        onValueChange = { gifStartMs = it.toLong().coerceIn(0L, (durMs - 1000L).coerceAtLeast(0L)) },
                                        valueRange = 0f..durMs.toFloat(),
                                        enabled = !isRunning,
                                    )
                                    Text("Clip duration: ${gifDurationSec}s", style = MaterialTheme.typography.labelLarge)
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        listOf(2, 3, 4, 5, 6).forEach { sec ->
                                            FilterChip(
                                                selected = gifDurationSec == sec,
                                                onClick = { gifDurationSec = sec },
                                                enabled = !isRunning,
                                                label = { Text("${sec}s") },
                                            )
                                        }
                                    }
                                    Text("Frame rate: $gifFps fps", style = MaterialTheme.typography.labelLarge)
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        listOf(4, 6, 8).forEach { fps ->
                                            FilterChip(
                                                selected = gifFps == fps,
                                                onClick = { gifFps = fps },
                                                enabled = !isRunning,
                                                label = { Text("$fps fps") },
                                            )
                                        }
                                    }
                                }

                                VideoToolKind.CAPTURE_FRAME -> {
                                    Text(
                                        "Frame timestamp: ${formatDuration(capturePosMs)}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Slider(
                                        value = capturePosMs.toFloat().coerceIn(0f, durMs.toFloat()),
                                        onValueChange = { capturePosMs = it.toLong().coerceIn(0L, durMs) },
                                        valueRange = 0f..durMs.toFloat(),
                                        enabled = !isRunning,
                                    )
                                    Text(
                                        "Saves a full-resolution PNG frame to Pictures/VeloPlay.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }

                // Export Status Card (Progress / Success / Cancelled / Error)
                if (exportState !is EditorExportState.Idle) {
                    item(key = "export_status") {
                        ExportStatusCard(
                            state = exportState,
                            onCancel = onCancelExport,
                            onPlay = onPlayOutput,
                            onDismiss = onResetExport,
                        )
                    }
                }

                // Primary Save Button
                item(key = "save_cta") {
                    val canSave = !isRunning && when (tool) {
                        VideoToolKind.MERGE -> mergeUris.size >= 2
                        VideoToolKind.MIRROR -> (flipH || flipV) && selectedVideo != null
                        else -> selectedVideo != null
                    }
                    Button(
                        enabled = canSave,
                        onClick = {
                            val vid = selectedVideo
                            when (tool) {
                                VideoToolKind.TRIM -> if (vid != null) {
                                    val sMs = (trimRangeStart * durMs).toLong()
                                    val eMs = (trimRangeEnd * durMs).toLong().coerceAtLeast(sMs + 250L)
                                    onStartExport("Trimming ${vid.title}") { onP ->
                                        VideoEditorEngine.trimFastOrAccurate(
                                            context, Uri.parse(vid.uri), vid.title, sMs, eMs, fastKeyframeCut, onP,
                                        )
                                    }
                                }
                                VideoToolKind.SPLIT -> if (vid != null) {
                                    onStartExport("Splitting ${vid.title}") { onP ->
                                        VideoEditorEngine.splitIntoParts(
                                            context, Uri.parse(vid.uri), vid.title, durMs, splitParts, onP,
                                        )
                                    }
                                }
                                VideoToolKind.MERGE -> {
                                    val uris = mergeUris.map { Uri.parse(it) }
                                    val base = videos.firstOrNull { it.uri == mergeUris.firstOrNull() }?.title ?: "Merged"
                                    onStartExport("Merging ${uris.size} videos") { onP ->
                                        VideoEditorEngine.mergeVideos(context, uris, base, onP)
                                    }
                                }
                                VideoToolKind.MIRROR -> if (vid != null) {
                                    onStartExport("Mirroring ${vid.title}") { onP ->
                                        VideoEditorEngine.transformVideo(
                                            context, Uri.parse(vid.uri), vid.title, "mirror",
                                            videoEffects = VideoEditorEngine.mirrorEffect(flipH, flipV),
                                            onProgress = onP,
                                        )
                                    }
                                }
                                VideoToolKind.ROTATE -> if (vid != null) {
                                    onStartExport("Rotating ${vid.title}") { onP ->
                                        VideoEditorEngine.transformVideo(
                                            context, Uri.parse(vid.uri), vid.title, "rot$rotateDeg",
                                            videoEffects = VideoEditorEngine.rotateEffect(rotateDeg.toFloat()),
                                            onProgress = onP,
                                        )
                                    }
                                }
                                VideoToolKind.CROP -> if (vid != null) {
                                    onStartExport("Cropping ${vid.title}") { onP ->
                                        VideoEditorEngine.transformVideo(
                                            context, Uri.parse(vid.uri), vid.title, "crop",
                                            videoEffects = VideoEditorEngine.cropEffect(vid.width, vid.height, cropAspect),
                                            onProgress = onP,
                                        )
                                    }
                                }
                                VideoToolKind.SPEED -> if (vid != null) {
                                    val (audioFx, videoFx) = VideoEditorEngine.speedEffects(speedFactor)
                                    onStartExport("Changing speed of ${vid.title}") { onP ->
                                        VideoEditorEngine.transformVideo(
                                            context, Uri.parse(vid.uri), vid.title, "speed",
                                            videoEffects = videoFx,
                                            audioProcessors = audioFx,
                                            onProgress = onP,
                                        )
                                    }
                                }
                                VideoToolKind.MUTE -> if (vid != null) {
                                    onStartExport("Muting ${vid.title}") { onP ->
                                        VideoEditorEngine.transformVideo(
                                            context, Uri.parse(vid.uri), vid.title, "muted",
                                            removeAudio = true,
                                            onProgress = onP,
                                        )
                                    }
                                }
                                VideoToolKind.EXTRACT_AUDIO -> if (vid != null) {
                                    onStartExport("Extracting audio from ${vid.title}") { onP ->
                                        VideoEditorEngine.extractAudio(context, Uri.parse(vid.uri), vid.title, onP)
                                    }
                                }
                                VideoToolKind.COMPRESS -> if (vid != null) {
                                    onStartExport("Compressing ${vid.title}") { onP ->
                                        VideoEditorEngine.transformVideo(
                                            context, Uri.parse(vid.uri), vid.title, "compressed",
                                            videoEffects = listOf(androidx.media3.effect.Presentation.createForHeight(compressPreset.heightPx)),
                                            videoBitrate = compressPreset.videoBitrate,
                                            onProgress = onP,
                                        )
                                    }
                                }
                                VideoToolKind.VOLUME -> if (vid != null) {
                                    val gain = volumePercent / 100f
                                    onStartExport("Adjusting volume of ${vid.title}") { onP ->
                                        VideoEditorEngine.transformVideo(
                                            context, Uri.parse(vid.uri), vid.title, "vol$volumePercent",
                                            audioProcessors = listOf(VideoEditorEngine.volumeAudioProcessor(gain)),
                                            onProgress = onP,
                                        )
                                    }
                                }
                                VideoToolKind.TO_GIF -> if (vid != null) {
                                    onStartExport("Creating GIF from ${vid.title}") { onP ->
                                        VideoEditorEngine.exportVideoToGif(
                                            context, Uri.parse(vid.uri), vid.title,
                                            startMs = gifStartMs,
                                            durationMs = gifDurationSec * 1000L,
                                            fps = gifFps,
                                            onProgress = onP,
                                        )
                                    }
                                }
                                VideoToolKind.CAPTURE_FRAME -> if (vid != null) {
                                    onStartExport("Capturing frame from ${vid.title}") { onP ->
                                        VideoEditorEngine.captureFramePng(
                                            context, Uri.parse(vid.uri), vid.title, capturePosMs, onP,
                                        )
                                    }
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("video_tool_save_btn"),
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (isRunning) "Exporting…" else "Save Copy to Gallery",
                            style = MaterialTheme.typography.titleSmall,
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Original file is never modified.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
internal fun ExportStatusCard(
    state: EditorExportState,
    onCancel: () -> Unit,
    onPlay: (ExportOutput) -> Unit,
    onDismiss: () -> Unit,
) {
    val activeTheme = LocalAppTheme.current
    Surface(
        color = when (state) {
            is EditorExportState.Error -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f)
            is EditorExportState.Success -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
            else -> activeTheme.cardColor
        },
        shape = RoundedCornerShape(activeTheme.shapes.cardCornerDp),
        border = themedCardBorder(activeTheme),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            when (state) {
                is EditorExportState.Running -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = state.label,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "${(state.progress * 100).toInt().coerceIn(0, 100)}%",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    if (state.indeterminate) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    } else {
                        LinearProgressIndicator(
                            progress = { state.progress.coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    OutlinedButton(
                        onClick = onCancel,
                        modifier = Modifier
                            .align(Alignment.End)
                            .testTag("editor_cancel_export_btn"),
                    ) {
                        Icon(Icons.Rounded.Close, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Cancel Export")
                    }
                }
                is EditorExportState.Success -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Rounded.CheckCircle, null, tint = MaterialTheme.colorScheme.primary)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Saved successfully", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = state.output.displayName,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = buildString {
                                    append(state.output.relativeFolder)
                                    if (state.output.sizeBytes > 0L) append(" • ${formatFileSize(state.output.sizeBytes)}")
                                    if (state.output.extraOutputs.size > 1) append(" • ${state.output.extraOutputs.size} files")
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.FolderOpen, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Done")
                        }
                        if (!state.output.mimeType.startsWith("image/")) {
                            Button(onClick = { onPlay(state.output) }, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Rounded.PlayArrow, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Play")
                            }
                        }
                    }
                }
                is EditorExportState.Cancelled -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Export cancelled", style = MaterialTheme.typography.titleSmall)
                        OutlinedButton(onClick = onDismiss) { Text("Dismiss") }
                    }
                }
                is EditorExportState.Error -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Rounded.ErrorOutline, null, tint = MaterialTheme.colorScheme.error)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Export failed", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.error)
                            Text(state.message, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    OutlinedButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) {
                        Text("Dismiss")
                    }
                }
                EditorExportState.Idle -> Unit
            }
        }
    }
}
