package com.example.ui.screens

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import com.example.ui.util.safeRoundToInt
import com.example.ui.util.safeRoundToLong
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CallSplit
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.Gif
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Rotate90DegreesCw
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.data.model.MediaItemData
import com.example.editor.CompressPreset
import com.example.editor.CropAspect
import com.example.editor.EditorExportState
import com.example.editor.ExportOutput
import com.example.editor.VideoColorParams
import com.example.editor.VideoEditSpec
import com.example.editor.VideoEditorEngine
import com.example.ui.components.formatDuration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt
import kotlin.math.roundToLong

private enum class VideoEditorTab(val label: String) {
    TRIM("Trim"),
    TRANSFORM("Transform"),
    CROP("Crop"),
    AUDIO("Audio"),
    COLOR("Color"),
    EXPORT("Merge & Export"),
}

@OptIn(UnstableApi::class)
@Composable
fun VideoEditorScreen(
    initialClips: List<MediaItemData>,
    allLibraryVideos: List<MediaItemData>,
    exportState: EditorExportState,
    onRunExport: (label: String, block: suspend (onProgress: (Float) -> Unit) -> Result<ExportOutput>) -> Unit,
    onCancelExport: () -> Unit,
    onResetExportState: () -> Unit,
    onPlayOutput: (ExportOutput) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val primary = initialClips.firstOrNull() ?: return
    val context = LocalContext.current
    val primaryUri = remember(primary.uri) { Uri.parse(primary.uri) }

    var activeTab by rememberSaveable { mutableStateOf(VideoEditorTab.TRIM) }
    var extraClips by remember {
        mutableStateOf(if (initialClips.size > 1) initialClips.drop(1) else emptyList())
    }
    var showAddClipPicker by remember { mutableStateOf(false) }

    var durationMs by remember(primary.uri) { mutableLongStateOf(primary.durationMs.coerceAtLeast(1000L)) }
    var videoWidth by remember(primary.uri) { mutableIntStateOf(primary.width) }
    var videoHeight by remember(primary.uri) { mutableIntStateOf(primary.height) }

    var trimStartMs by remember(primary.uri) { mutableLongStateOf(0L) }
    var trimEndMs by remember(primary.uri) { mutableLongStateOf(primary.durationMs.coerceAtLeast(1000L)) }
    var currentPosMs by remember(primary.uri) { mutableLongStateOf(0L) }
    var isPlaying by remember { mutableStateOf(false) }

    // Transform state
    var flipH by remember { mutableStateOf(false) }
    var flipV by remember { mutableStateOf(false) }
    var rotationDeg by remember { mutableIntStateOf(0) }
    var speed by remember { mutableFloatStateOf(1f) }

    // Crop state
    var cropAspect by remember { mutableStateOf(CropAspect.FREE) }
    var freeLeft by remember { mutableFloatStateOf(0f) }
    var freeRight by remember { mutableFloatStateOf(0f) }
    var freeTop by remember { mutableFloatStateOf(0f) }
    var freeBottom by remember { mutableFloatStateOf(0f) }

    // Audio state
    var volumePercent by remember { mutableIntStateOf(100) }
    var muteAudio by remember { mutableStateOf(false) }
    var fadeInMs by remember { mutableLongStateOf(0L) }
    var fadeOutMs by remember { mutableLongStateOf(0L) }

    // Color state
    var brightness by remember { mutableFloatStateOf(0f) }
    var contrast by remember { mutableFloatStateOf(0f) }
    var saturation by remember { mutableFloatStateOf(0f) }

    // Export options
    var compressPreset by remember { mutableStateOf<CompressPreset?>(null) }

    // Thumbnail strip (cached in VideoEditorEngine LruCache)
    var frames by remember(primary.uri) { mutableStateOf<List<Bitmap>>(emptyList()) }

    BackHandler {
        if (exportState is EditorExportState.Running) {
            onCancelExport()
        } else {
            onResetExportState()
            onBack()
        }
    }

    // Read accurate video dimensions/duration once on IO if missing
    LaunchedEffect(primary.uri) {
        withContext(Dispatchers.IO) {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, primaryUri)
                val dur = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
                val w = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull()
                val h = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull()
                if (dur != null && dur > 500L) {
                    durationMs = dur
                    if (trimEndMs <= 1000L || trimEndMs > dur) trimEndMs = dur
                }
                if (w != null && w > 0) videoWidth = w
                if (h != null && h > 0) videoHeight = h
            } catch (_: Throwable) {
            } finally {
                runCatching { retriever.release() }
            }
        }
        frames = VideoEditorEngine.loadVideoPreviewFrames(context, primaryUri, durationMs, count = 10)
    }

    // Dedicated preview ExoPlayer scoped to this screen only (crash-safe)
    val previewPlayer = remember(primary.uri) {
        runCatching {
            ExoPlayer.Builder(context).build().apply {
                setMediaItem(MediaItem.fromUri(primaryUri))
                repeatMode = Player.REPEAT_MODE_ONE
                prepare()
                playWhenReady = false
            }
        }.getOrNull()
    }

    DisposableEffect(previewPlayer) {
        val p = previewPlayer ?: return@DisposableEffect onDispose {}
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }
        }
        p.addListener(listener)
        onDispose {
            runCatching { p.removeListener(listener) }
            runCatching { p.release() }
        }
    }

    // Live apply speed / volume / mute to preview player
    LaunchedEffect(previewPlayer, speed, volumePercent, muteAudio) {
        val p = previewPlayer ?: return@LaunchedEffect
        val safeSpeed = if (speed.isFinite()) speed.coerceIn(0.25f, 4f) else 1f
        runCatching {
            p.playbackParameters = PlaybackParameters(safeSpeed)
            p.volume = if (muteAudio) 0f else (volumePercent / 100f).coerceIn(0f, 1f)
        }
    }

    // Lightweight position poll only while playing inside editor
    LaunchedEffect(previewPlayer, isPlaying, trimStartMs, trimEndMs) {
        val p = previewPlayer ?: return@LaunchedEffect
        while (isActive && isPlaying) {
            val pos = p.currentPosition.coerceAtLeast(0L)
            currentPosMs = pos
            if (trimEndMs > trimStartMs + 300L && pos >= trimEndMs) {
                p.seekTo(trimStartMs)
                currentPosMs = trimStartMs
            }
            delay(180L)
        }
    }

    val isRunning = exportState is EditorExportState.Running
    val colorFilterBrightnessOverlay = brightness.coerceIn(-0.5f, 0.5f)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .displayCutoutPadding()
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        // Top header bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = {
                    if (isRunning) onCancelExport()
                    onResetExportState()
                    onBack()
                },
                modifier = Modifier.testTag("video_editor_back_btn"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onBackground,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Video Editor",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = primary.title,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Button(
                onClick = {
                    val spec = VideoEditSpec(
                        sourceUri = primary.uri,
                        extraClipUris = extraClips.map { it.uri },
                        baseTitle = primary.title,
                        sourceWidth = videoWidth,
                        sourceHeight = videoHeight,
                        durationMs = durationMs,
                        trimStartMs = trimStartMs,
                        trimEndMs = trimEndMs,
                        flipHorizontal = flipH,
                        flipVertical = flipV,
                        rotationDegrees = rotationDeg,
                        cropAspect = cropAspect,
                        freeCropLeft = freeLeft,
                        freeCropRight = freeRight,
                        freeCropTop = freeTop,
                        freeCropBottom = freeBottom,
                        speed = speed,
                        volumePercent = volumePercent,
                        mute = muteAudio,
                        fadeInMs = fadeInMs,
                        fadeOutMs = fadeOutMs,
                        colorParams = VideoColorParams(brightness, contrast, saturation),
                        compressPreset = compressPreset,
                    )
                    onRunExport("Exporting Video") { onProgress ->
                        VideoEditorEngine.exportEditedVideo(context, spec, onProgress)
                    }
                },
                enabled = !isRunning,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("video_editor_export_btn"),
            ) {
                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Save", fontWeight = FontWeight.Bold)
            }
        }

        // Live preview area
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.42f)
                .background(Color.Black),
            contentAlignment = Alignment.Center,
        ) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                        player = previewPlayer
                        layoutParams = FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                        )
                    }
                },
                update = { view -> view.player = previewPlayer },
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = if (flipH) -1f else 1f
                        scaleY = if (flipV) -1f else 1f
                        rotationZ = rotationDeg.toFloat()
                    },
            )

            // Subtle visual brightness preview cue (full color grading is baked via Media3 Effects on export)
            if (kotlin.math.abs(colorFilterBrightnessOverlay) > 0.02f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            if (colorFilterBrightnessOverlay > 0f) Color.White.copy(alpha = colorFilterBrightnessOverlay * 0.35f)
                            else Color.Black.copy(alpha = -colorFilterBrightnessOverlay * 0.65f),
                        ),
                )
            }

            // Crop preview frame overlay when a crop is active
            if (cropAspect != CropAspect.FREE || freeLeft > 0f || freeRight > 0f || freeTop > 0f || freeBottom > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            start = (freeLeft * 120).dp,
                            end = (freeRight * 120).dp,
                            top = (freeTop * 80).dp,
                            bottom = (freeBottom * 80).dp,
                        )
                        .border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(4.dp)),
                )
                if (cropAspect != CropAspect.FREE) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp),
                    ) {
                        Text(
                            text = "Crop ${cropAspect.label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            // Center Play/Pause overlay button
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.55f),
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(56.dp)
                    .clickable {
                        val p = previewPlayer ?: return@clickable
                        if (p.isPlaying) {
                            p.pause()
                        } else {
                            if (p.currentPosition >= trimEndMs - 100L || p.currentPosition < trimStartMs) {
                                p.seekTo(trimStartMs)
                            }
                            p.play()
                        }
                    }
                    .testTag("video_editor_play_btn"),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = Color.White,
                        modifier = Modifier.size(32.dp),
                    )
                }
            }

            // Live timestamp badge
            Surface(
                color = Color.Black.copy(alpha = 0.65f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(10.dp),
            ) {
                Text(
                    text = "${formatDuration(currentPosMs)} / ${formatDuration(durationMs)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }

        // Cached thumbnail timeline with trim handles
        VideoTrimTimeline(
            frames = frames,
            durationMs = durationMs,
            trimStartMs = trimStartMs,
            trimEndMs = trimEndMs,
            currentPosMs = currentPosMs,
            onTrimStartChange = { newStart ->
                trimStartMs = newStart.coerceIn(0L, (trimEndMs - 300L).coerceAtLeast(0L))
                previewPlayer?.seekTo(trimStartMs)
                currentPosMs = trimStartMs
            },
            onTrimEndChange = { newEnd ->
                trimEndMs = newEnd.coerceIn((trimStartMs + 300L).coerceAtMost(durationMs), durationMs)
            },
            onSeek = { pos ->
                currentPosMs = pos.coerceIn(0L, durationMs)
                previewPlayer?.seekTo(currentPosMs)
            },
        )

        // Category tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            VideoEditorTab.entries.forEach { tab ->
                FilterChip(
                    selected = activeTab == tab,
                    onClick = { activeTab = tab },
                    label = { Text(tab.label, fontWeight = FontWeight.Bold) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("video_editor_tab_${tab.name.lowercase()}"),
                )
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

        // Control panel for active tab
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.58f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            when (activeTab) {
                VideoEditorTab.TRIM -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            "Start: ${formatDuration(trimStartMs)}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            "Selected: ${formatDuration((trimEndMs - trimStartMs).coerceAtLeast(0L))}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            "End: ${formatDuration(trimEndMs)}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                trimStartMs = currentPosMs.coerceAtMost((trimEndMs - 300L).coerceAtLeast(0L))
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        ) {
                            Text("Set Start Here", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = {
                                trimEndMs = currentPosMs.coerceAtLeast((trimStartMs + 300L).coerceAtMost(durationMs))
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        ) {
                            Text("Set End Here", fontWeight = FontWeight.Bold)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                onRunExport("Splitting Video") { onProgress ->
                                    VideoEditorEngine.splitAtPosition(
                                        context = context,
                                        sourceUri = primaryUri,
                                        baseTitle = primary.title,
                                        durationMs = durationMs,
                                        splitMs = currentPosMs.coerceIn(500L, (durationMs - 500L).coerceAtLeast(500L)),
                                        onProgress = onProgress,
                                    )
                                }
                            },
                            enabled = !isRunning && durationMs > 1500L,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        ) {
                            Icon(Icons.Rounded.CallSplit, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Split at Playhead", fontWeight = FontWeight.Bold)
                        }
                        TextButton(
                            onClick = {
                                trimStartMs = 0L
                                trimEndMs = durationMs
                            },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text("Reset", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                VideoEditorTab.TRANSFORM -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        FilterChip(
                            selected = flipH,
                            onClick = { flipH = !flipH },
                            label = { Text("Mirror H", fontWeight = FontWeight.Bold) },
                            leadingIcon = { Icon(Icons.Rounded.Flip, null, Modifier.size(18.dp)) },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        )
                        FilterChip(
                            selected = flipV,
                            onClick = { flipV = !flipV },
                            label = { Text("Flip V", fontWeight = FontWeight.Bold) },
                            leadingIcon = { Icon(Icons.Rounded.Flip, null, Modifier.size(18.dp).graphicsLayer { rotationZ = 90f }) },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        )
                    }
                    Text(
                        "Rotation: $rotationDeg°",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        listOf(0, 90, 180, 270).forEach { deg ->
                            FilterChip(
                                selected = rotationDeg == deg,
                                onClick = { rotationDeg = deg },
                                label = { Text("$deg°", fontWeight = FontWeight.Bold) },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            )
                        }
                    }
                    Text(
                        "Speed: ${"%.2f".format(speed)}×",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Slider(
                        value = speed,
                        onValueChange = { speed = (it * 4f).safeRoundToInt(4) / 4f },
                        valueRange = 0.25f..4.0f,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        listOf(0.25f, 0.5f, 1f, 1.5f, 2f, 3f, 4f).forEach { preset ->
                            FilterChip(
                                selected = kotlin.math.abs(speed - preset) < 0.05f,
                                onClick = { speed = preset },
                                label = { Text("${preset}×", fontWeight = FontWeight.Bold) },
                                modifier = Modifier.heightIn(min = 48.dp),
                            )
                        }
                    }
                }

                VideoEditorTab.CROP -> {
                    Text(
                        "Aspect Ratio",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CropAspect.entries.forEach { aspect ->
                            FilterChip(
                                selected = cropAspect == aspect,
                                onClick = {
                                    cropAspect = aspect
                                    if (aspect != CropAspect.FREE) {
                                        freeLeft = 0f; freeRight = 0f; freeTop = 0f; freeBottom = 0f
                                    }
                                },
                                label = { Text(aspect.label, fontWeight = FontWeight.Bold) },
                                modifier = Modifier.heightIn(min = 48.dp),
                            )
                        }
                    }
                    if (cropAspect == CropAspect.FREE) {
                        EditorSliderRow("Left Trim", "${(freeLeft * 100).safeRoundToInt(0)}%", freeLeft, 0f..0.40f) { freeLeft = it }
                        EditorSliderRow("Right Trim", "${(freeRight * 100).safeRoundToInt(0)}%", freeRight, 0f..0.40f) { freeRight = it }
                        EditorSliderRow("Top Trim", "${(freeTop * 100).safeRoundToInt(0)}%", freeTop, 0f..0.40f) { freeTop = it }
                        EditorSliderRow("Bottom Trim", "${(freeBottom * 100).safeRoundToInt(0)}%", freeBottom, 0f..0.40f) { freeBottom = it }
                    }
                }

                VideoEditorTab.AUDIO -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (muteAudio) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "Mute Audio Track",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                        }
                        Switch(checked = muteAudio, onCheckedChange = { muteAudio = it })
                    }
                    if (!muteAudio) {
                        EditorSliderRow("Volume Gain", "$volumePercent%", volumePercent.toFloat(), 0f..300f) {
                            volumePercent = it.safeRoundToInt(100)
                        }
                        EditorSliderRow("Fade In", "${fadeInMs / 1000f}s", fadeInMs.toFloat(), 0f..5000f) {
                            fadeInMs = it.safeRoundToLong(0L)
                        }
                        EditorSliderRow("Fade Out", "${fadeOutMs / 1000f}s", fadeOutMs.toFloat(), 0f..5000f) {
                            fadeOutMs = it.safeRoundToLong(0L)
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            onRunExport("Extracting Audio") { onProgress ->
                                VideoEditorEngine.extractAudio(context, primaryUri, primary.title, onProgress)
                            }
                        },
                        enabled = !isRunning,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) {
                        Icon(Icons.Rounded.Audiotrack, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Extract Audio (M4A / AAC)", fontWeight = FontWeight.Bold)
                    }
                    Text(
                        text = "Note: Android's native encoder exports AAC (.m4a) losslessly without extra codec licensing. MP3 encoding is not included natively.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                VideoEditorTab.COLOR -> {
                    EditorSliderRow("Brightness", "${(brightness * 100).safeRoundToInt(0)}%", brightness, -0.5f..0.5f) { brightness = it }
                    EditorSliderRow("Contrast", "${(contrast * 100).safeRoundToInt(0)}%", contrast, -0.5f..0.5f) { contrast = it }
                    EditorSliderRow("Saturation", "${(saturation * 100).safeRoundToInt(0)}%", saturation, -1.0f..1.0f) { saturation = it }
                    TextButton(
                        onClick = { brightness = 0f; contrast = 0f; saturation = 0f },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text("Reset Color Adjustments", fontWeight = FontWeight.Bold)
                    }
                    Text(
                        text = "Contrast and saturation are baked into the exported file using Media3 GPU shaders.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                VideoEditorTab.EXPORT -> {
                    Text(
                        "Merge Additional Clips (${extraClips.size + 1} total)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    extraClips.forEachIndexed { idx, clip ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    "${idx + 2}. ${clip.title}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(
                                    onClick = { extraClips = extraClips.filterIndexed { i, _ -> i != idx } },
                                ) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Remove clip", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = { showAddClipPicker = true },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) {
                        Icon(Icons.Rounded.Add, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Add Another Clip to Merge", fontWeight = FontWeight.Bold)
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    Text(
                        "Compression / Output Quality",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(
                            selected = compressPreset == null,
                            onClick = { compressPreset = null },
                            label = { Text("Original", fontWeight = FontWeight.Bold) },
                            modifier = Modifier.heightIn(min = 48.dp),
                        )
                        CompressPreset.entries.forEach { preset ->
                            FilterChip(
                                selected = compressPreset == preset,
                                onClick = { compressPreset = preset },
                                label = { Text(preset.label, fontWeight = FontWeight.Bold) },
                                modifier = Modifier.heightIn(min = 48.dp),
                            )
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    OutlinedButton(
                        onClick = {
                            onRunExport("Creating GIF") { onProgress ->
                                VideoEditorEngine.exportVideoToGif(
                                    context = context,
                                    sourceUri = primaryUri,
                                    baseTitle = primary.title,
                                    startMs = currentPosMs.coerceAtLeast(0L),
                                    durationMs = (trimEndMs - trimStartMs).coerceIn(1500L, 4000L),
                                    fps = 6,
                                    onProgress = onProgress,
                                )
                            }
                        },
                        enabled = !isRunning,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) {
                        Icon(Icons.Rounded.Gif, null, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Export Clip as Animated GIF", fontWeight = FontWeight.Bold)
                    }
                    Text(
                        text = "Outputs are saved to Movies/VeloPlay (or Pictures/VeloPlay for GIF). Original files are never overwritten.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Export Progress / Result Banner
        ExportStatusFooter(
            exportState = exportState,
            onCancel = onCancelExport,
            onPlayOutput = onPlayOutput,
            onDismiss = onResetExportState,
        )
    }

    if (showAddClipPicker) {
        val candidates = allLibraryVideos.filter { it.uri != primary.uri && extraClips.none { ex -> ex.uri == it.uri } }
        AlertDialog(
            onDismissRequest = { showAddClipPicker = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurface,
            title = { Text("Add Video Clip", fontWeight = FontWeight.Bold) },
            text = {
                if (candidates.isEmpty()) {
                    Text("No other videos available to merge.")
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                        items(candidates, key = { it.uri }) { candidate ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clickable {
                                        extraClips = extraClips + candidate
                                        showAddClipPicker = false
                                    }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = candidate.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = formatDuration(candidate.durationMs),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showAddClipPicker = false }) { Text("Close", fontWeight = FontWeight.Bold) }
            },
        )
    }
}

@Composable
private fun VideoTrimTimeline(
    frames: List<Bitmap>,
    durationMs: Long,
    trimStartMs: Long,
    trimEndMs: Long,
    currentPosMs: Long,
    onTrimStartChange: (Long) -> Unit,
    onTrimEndChange: (Long) -> Unit,
    onSeek: (Long) -> Unit,
) {
    val safeDur = durationMs.coerceAtLeast(1000L)
    val startFrac = com.example.ui.util.safeFraction(trimStartMs.coerceIn(0L, safeDur), safeDur)
    val endFrac = com.example.ui.util.safeFraction(trimEndMs.coerceIn(0L, safeDur), safeDur).coerceIn(startFrac, 1f)
    val playFrac = com.example.ui.util.safeFraction(currentPosMs.coerceIn(0L, safeDur), safeDur)
    val density = LocalDensity.current

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .height(58.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
    ) {
        val totalPx = with(density) { maxWidth.toPx() }.takeIf { it.isFinite() }?.coerceAtLeast(1f) ?: 1f
        val handleW = 14.dp
        val handleWPx = with(density) { handleW.toPx() }.takeIf { it.isFinite() }?.coerceAtLeast(1f) ?: 14f
        val halfHandlePx = handleWPx * 0.5f
        val maxOffsetPx = (totalPx - handleWPx).coerceAtLeast(0f).safeRoundToInt(0)

        // Cached thumbnail frames row
        Row(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(safeDur, totalPx) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        val frac = com.example.ui.util.safeFraction(change.position.x, totalPx)
                        onSeek((frac.toDouble() * safeDur.toDouble()).toLong().coerceIn(0L, safeDur))
                    }
                },
        ) {
            if (frames.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (durationMs <= 0L) "No video duration" else "Loading timeline frames…",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                frames.forEach { bmp ->
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                }
            }
        }

        // Dimmed outside regions
        if (startFrac > 0.001f) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(startFrac.coerceIn(0f, 1f))
                    .background(Color.Black.copy(alpha = 0.62f)),
            )
        }
        val rightDim = (1f - endFrac).coerceIn(0f, 1f)
        if (rightDim > 0.001f) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(rightDim)
                    .align(Alignment.CenterEnd)
                    .background(Color.Black.copy(alpha = 0.62f)),
            )
        }

        // Selected border frame
        Box(
            modifier = Modifier
                .offset {
                    val x = (startFrac * totalPx).safeRoundToInt(0)
                    IntOffset(x.coerceIn(0, totalPx.safeRoundToInt(0)), 0)
                }
                .fillMaxHeight()
                .width(maxWidth * (endFrac - startFrac).coerceIn(0.02f, 1f))
                .border(2.5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(4.dp)),
        )

        // Playhead line
        Box(
            modifier = Modifier
                .offset {
                    val x = (playFrac * totalPx).safeRoundToInt(0)
                    IntOffset(x.coerceIn(0, (totalPx - 3f).coerceAtLeast(0f).safeRoundToInt(0)), 0)
                }
                .fillMaxHeight()
                .width(2.5.dp)
                .background(Color.White),
        )

        // Left trim handle
        Box(
            modifier = Modifier
                .offset {
                    val x = ((startFrac * totalPx) - halfHandlePx).takeIf { it.isFinite() }?.roundToInt() ?: 0
                    IntOffset(x.coerceIn(0, maxOffsetPx), 0)
                }
                .fillMaxHeight()
                .width(handleW)
                .clip(RoundedCornerShape(4.dp))
                .background(MaterialTheme.colorScheme.primary)
                .pointerInput(safeDur, totalPx, trimStartMs) {
                    detectHorizontalDragGestures { change, dragAmount ->
                        change.consume()
                        val safeDrag = if (dragAmount.isFinite()) dragAmount else 0f
                        val deltaMs = ((safeDrag / totalPx) * safeDur).takeIf { it.isFinite() }?.toLong() ?: 0L
                        onTrimStartChange(trimStartMs + deltaMs)
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.width(2.dp).height(20.dp).background(MaterialTheme.colorScheme.onPrimary, CircleShape))
        }

        // Right trim handle
        Box(
            modifier = Modifier
                .offset {
                    val x = ((endFrac * totalPx) - halfHandlePx).takeIf { it.isFinite() }?.roundToInt() ?: maxOffsetPx
                    IntOffset(x.coerceIn(0, maxOffsetPx), 0)
                }
                .fillMaxHeight()
                .width(handleW)
                .clip(RoundedCornerShape(4.dp))
                .background(MaterialTheme.colorScheme.primary)
                .pointerInput(safeDur, totalPx, trimEndMs) {
                    detectHorizontalDragGestures { change, dragAmount ->
                        change.consume()
                        val safeDrag = if (dragAmount.isFinite()) dragAmount else 0f
                        val deltaMs = ((safeDrag / totalPx) * safeDur).takeIf { it.isFinite() }?.toLong() ?: 0L
                        onTrimEndChange(trimEndMs + deltaMs)
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.width(2.dp).height(20.dp).background(MaterialTheme.colorScheme.onPrimary, CircleShape))
        }
    }
}

@Composable
internal fun EditorSliderRow(
    label: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = valueLabel,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
        )
    }
}

@Composable
internal fun ExportStatusFooter(
    exportState: EditorExportState,
    onCancel: () -> Unit,
    onPlayOutput: (ExportOutput) -> Unit,
    onDismiss: () -> Unit,
) {
    when (exportState) {
        EditorExportState.Idle -> Unit
        is EditorExportState.Running -> {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                shape = RoundedCornerShape(14.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        val safeProg = exportState.progress.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0f
                        Text(
                            text = "${exportState.label}… ${(safeProg * 100f).toInt()}%",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(Modifier.height(4.dp))
                        LinearProgressIndicator(
                            progress = { safeProg },
                            modifier = Modifier.fillMaxWidth(),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    TextButton(onClick = onCancel, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Cancel", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        is EditorExportState.Success -> {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                shape = RoundedCornerShape(14.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Saved to ${exportState.output.relativeFolder}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            exportState.output.displayName,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    TextButton(onClick = { onPlayOutput(exportState.output) }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Play", fontWeight = FontWeight.Bold)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Dismiss")
                    }
                }
            }
        }
        is EditorExportState.Cancelled -> {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                shape = RoundedCornerShape(14.dp),
            ) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("${exportState.label} cancelled.", modifier = Modifier.weight(1f), fontWeight = FontWeight.Bold)
                    IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, contentDescription = "Dismiss") }
                }
            }
        }
        is EditorExportState.Error -> {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                shape = RoundedCornerShape(14.dp),
            ) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${exportState.label} failed", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(exportState.message, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, contentDescription = "Dismiss") }
                }
            }
        }
    }
}
