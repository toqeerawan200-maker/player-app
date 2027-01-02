package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect
import android.net.Uri
import android.os.Build
import android.view.TextureView
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.CallSplit
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.GifBox
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.RotateLeft
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Start
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.example.data.model.MediaItemData
import com.example.editor.CompressPreset
import com.example.editor.CropAspect
import com.example.editor.EditorExportState
import com.example.editor.ExportOutput
import com.example.editor.VideoEditorEngine
import com.example.editor.VideoEditorSnapshot
import com.example.editor.VideoTimelineOps
import com.example.editor.VideoTimelineState
import com.example.ui.components.formatDuration
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class VideoToolItem(
    val label: String,
    val icon: ImageVector,
    val description: String,
    val testTag: String,
) {
    TRIM(
        label = "Trim",
        icon = Icons.Rounded.Crop,
        description = "Trim: شروع اور آخر کے باہر کا حصہ ہٹا کر صرف منتخب حصہ رکھتا ہے۔",
        testTag = "vtool_trim",
    ),
    CUT_MIDDLE(
        label = "Cut Middle",
        icon = Icons.Rounded.ContentCut,
        description = "Cut Middle: انتخاب کا درمیانی حصہ ہٹا کر بائیں اور دائیں حصوں کو جوڑتا ہے۔",
        testTag = "vtool_cut_middle",
    ),
    SPLIT(
        label = "Split at Playhead",
        icon = Icons.AutoMirrored.Rounded.CallSplit,
        description = "Split at Playhead: پلے ہیڈ پر تقسیم کا نشان لگاتا ہے؛ Save پر 2 الگ ویڈیوز بنیں گی۔",
        testTag = "vtool_split",
    ),
    SET_START(
        label = "Set Start",
        icon = Icons.Rounded.Start,
        description = "Set Start: پلے ہیڈ کے مقام کو شروع کی حد بناتا ہے۔",
        testTag = "vtool_set_start",
    ),
    SET_END(
        label = "Set End",
        icon = Icons.Rounded.Start,
        description = "Set End: پلے ہیڈ کے مقام کو آخر کی حد بناتا ہے۔",
        testTag = "vtool_set_end",
    ),
    ROTATE(
        label = "Rotate",
        icon = Icons.Rounded.RotateRight,
        description = "Rotate: ویڈیو کو 90 ڈگری بائیں یا دائیں گھماتا ہے۔",
        testTag = "vtool_rotate",
    ),
    MIRROR(
        label = "Mirror",
        icon = Icons.Rounded.Flip,
        description = "Mirror: ویڈیو کو افقی (بائیں/دائیں) یا عمودی (اوپر/نیچے) الٹتا ہے۔",
        testTag = "vtool_mirror",
    ),
    CROP(
        label = "Crop",
        icon = Icons.Rounded.Crop,
        description = "Crop: 9:16، 16:9، 1:1 یا آزاد فریم کاٹنے کے لیے، لائیو پیش نظارہ کے ساتھ۔",
        testTag = "vtool_crop",
    ),
    SPEED(
        label = "Speed",
        icon = Icons.Rounded.Speed,
        description = "Speed: ویڈیو کی رفتار 0.5× سے 2.0× تک بدلتا ہے۔",
        testTag = "vtool_speed",
    ),
    COLOR(
        label = "Color",
        icon = Icons.Rounded.Tune,
        description = "Color: Brightness، Contrast اور Saturation کے لائیو سلائیڈرز۔",
        testTag = "vtool_color",
    ),
    MUTE(
        label = "Mute",
        icon = Icons.AutoMirrored.Rounded.VolumeOff,
        description = "Mute: ویڈیو کی آواز بند یا بحال کرتا ہے۔",
        testTag = "vtool_mute",
    ),
    EXTRACT_AUDIO(
        label = "Extract Audio",
        icon = Icons.Rounded.Audiotrack,
        description = "Extract Audio: اصل ویڈیو کی آواز الگ M4A فائل میں Music/VeloPlay/ پر محفوظ کرتا ہے۔",
        testTag = "vtool_extract_audio",
    ),
    COMPRESS(
        label = "Compress",
        icon = Icons.Rounded.Compress,
        description = "Compress: فائل کا سائز کم کرنے کے لیے کم (480p)، درمیانی (720p) یا زیادہ (1080p) معیار چنیں۔",
        testTag = "vtool_compress",
    ),
    GIF(
        label = "GIF",
        icon = Icons.Rounded.GifBox,
        description = "GIF: منتخب حصے (زیادہ سے زیادہ 6 سیکنڈ) کو Pictures/VeloPlay/ میں GIF بناتا ہے۔",
        testTag = "vtool_gif",
    ),
    FRAME_CAPTURE(
        label = "Frame Capture",
        icon = Icons.Rounded.CameraAlt,
        description = "Frame Capture: پلے ہیڈ کی موجودہ تصویر PNG میں Pictures/VeloPlay/ پر محفوظ کرتا ہے۔",
        testTag = "vtool_frame_capture",
    ),
}

private val EditorCropPresets = listOf(
    CropAspect.FREE to "آزاد",
    CropAspect.VERTICAL_9_16 to "9:16",
    CropAspect.LANDSCAPE_16_9 to "16:9",
    CropAspect.SQUARE to "1:1",
)

@OptIn(UnstableApi::class)
@Composable
fun VideoEditorScreen(
    initialClips: List<MediaItemData>,
    @Suppress("UNUSED_PARAMETER") allLibraryVideos: List<MediaItemData>,
    exportState: EditorExportState,
    onRunExport: (label: String, block: suspend (onProgress: (Float) -> Unit) -> Result<ExportOutput>) -> Unit,
    onCancelExport: () -> Unit,
    onResetExportState: () -> Unit,
    onPlayOutput: (ExportOutput) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val colorScheme = MaterialTheme.colorScheme
    val primary = remember(initialClips) { initialClips.firstOrNull() }

    if (primary == null) {
        BackHandler { onBack() }
        Surface(modifier = modifier.fillMaxSize(), color = colorScheme.background) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "کوئی ویڈیو منتخب نہیں کی گئی۔",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(16.dp))
                Button(onClick = onBack, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("واپس جائیں", fontWeight = FontWeight.Bold)
                }
            }
        }
        return
    }

    val primaryUri = remember(primary.uri) { Uri.parse(primary.uri) }
    val baseTitle = remember(primary.title) {
        primary.title.substringBeforeLast('.').ifBlank { "VeloVideo" }
    }
    val supportsLiveColorEffect = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    // Non-destructive timeline state
    val initialDur = primary.durationMs.coerceAtLeast(1000L)
    var timeline by remember(primaryUri) {
        mutableStateOf(
            VideoTimelineState.initial(
                sourceDurationMs = initialDur,
                sourceWidth = primary.width,
                sourceHeight = primary.height,
            ),
        )
    }
    var selStartMs by remember(primaryUri) { mutableLongStateOf(0L) }
    var selEndMs by remember(primaryUri) { mutableLongStateOf(initialDur) }
    var playheadMs by remember(primaryUri) { mutableLongStateOf(0L) }

    // Undo / Redo stacks
    val undoStack = remember(primaryUri) { mutableStateListOf<VideoEditorSnapshot>() }
    val redoStack = remember(primaryUri) { mutableStateListOf<VideoEditorSnapshot>() }
    var pendingDragSnapshot by remember { mutableStateOf<VideoEditorSnapshot?>(null) }
    var pendingSliderSnapshot by remember { mutableStateOf<VideoEditorSnapshot?>(null) }

    // UI states
    var activePanel by remember { mutableStateOf<VideoToolItem?>(null) }
    var selectedToolInfo by remember { mutableStateOf<String?>(null) }
    var resultMessage by remember { mutableStateOf("ویڈیو تیار ہے — ٹول منتخب کریں یا ہینڈلز کھینچیں۔") }
    var resultIsError by remember { mutableStateOf(false) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var frames by remember(primaryUri) { mutableStateOf<List<Bitmap>>(emptyList()) }

    // Live ExoPlayer preview
    var isPlaying by remember { mutableStateOf(false) }
    var currentSegmentIdx by remember { mutableIntStateOf(-1) }
    val previewPlayer = remember(primaryUri) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(primaryUri))
            repeatMode = Player.REPEAT_MODE_OFF
            prepare()
        }
    }

    fun snapshot(): VideoEditorSnapshot = VideoEditorSnapshot(
        timeline = timeline,
        selStartMs = selStartMs,
        selEndMs = selEndMs,
        playheadMs = playheadMs,
    )

    fun pushUndo(snap: VideoEditorSnapshot = snapshot()) {
        if (undoStack.size >= 40) undoStack.removeAt(0)
        undoStack.add(snap)
        redoStack.clear()
    }

    fun applySnapshot(snap: VideoEditorSnapshot) {
        timeline = snap.timeline
        val maxDur = snap.timeline.rawDurationMs.coerceAtLeast(0L)
        selStartMs = snap.selStartMs.coerceIn(0L, maxDur)
        selEndMs = snap.selEndMs.coerceIn(selStartMs, maxDur)
        playheadMs = snap.playheadMs.coerceIn(0L, maxDur)
        currentSegmentIdx = -1
        val pt = VideoTimelineOps.mapTimelineMsToSource(snap.timeline, playheadMs)
        if (pt != null) previewPlayer.seekTo(pt.sourcePosMs)
    }

    fun seekToTimelineMs(targetRawMs: Long) {
        val total = timeline.rawDurationMs.coerceAtLeast(0L)
        val clamped = targetRawMs.coerceIn(0L, total)
        playheadMs = clamped
        val pt = VideoTimelineOps.mapTimelineMsToSource(timeline, clamped) ?: return
        currentSegmentIdx = pt.segmentIndex
        previewPlayer.seekTo(pt.sourcePosMs)
    }

    fun syncPlayerParams() {
        val safeSpeed = if (timeline.speed.isFinite()) timeline.speed.coerceIn(0.5f, 2.0f) else 1f
        previewPlayer.playbackParameters = PlaybackParameters(safeSpeed, 1.0f)
        previewPlayer.volume = if (timeline.mute) 0f else 1f
    }

    LaunchedEffect(timeline.speed, timeline.mute) {
        syncPlayerParams()
    }

    // Listen to ExoPlayer readiness for accurate duration & dimensions
    DisposableEffect(previewPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    val realDur = previewPlayer.duration
                    if (realDur > 0L && !timeline.hasEdits && abs(realDur - timeline.sourceDurationMs) > 500L) {
                        timeline = VideoTimelineState.initial(
                            sourceDurationMs = realDur,
                            sourceWidth = timeline.sourceWidth,
                            sourceHeight = timeline.sourceHeight,
                        )
                        selStartMs = 0L
                        selEndMs = realDur
                    }
                }
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0 &&
                    (timeline.sourceWidth != videoSize.width || timeline.sourceHeight != videoSize.height)
                ) {
                    timeline = timeline.copy(
                        sourceWidth = videoSize.width,
                        sourceHeight = videoSize.height,
                    )
                }
            }
        }
        previewPlayer.addListener(listener)
        onDispose {
            previewPlayer.removeListener(listener)
            previewPlayer.release()
        }
    }

    // Load cached thumbnail strip asynchronously
    LaunchedEffect(primaryUri, timeline.sourceDurationMs) {
        val loaded = VideoEditorEngine.loadVideoPreviewFrames(
            context = context,
            uri = primaryUri,
            durationMs = timeline.sourceDurationMs.coerceAtLeast(1000L),
            count = 10,
        )
        if (loaded.isNotEmpty()) frames = loaded
    }

    // Drive smooth playhead & automatic segment jumping across Cut Middle gaps
    LaunchedEffect(isPlaying, timeline) {
        if (!isPlaying) return@LaunchedEffect
        var lastTick = System.currentTimeMillis()
        while (isPlaying) {
            delay(40L)
            val now = System.currentTimeMillis()
            val dt = (now - lastTick).coerceIn(0L, 120L)
            lastTick = now

            val safeSpeed = if (timeline.speed.isFinite()) timeline.speed.coerceIn(0.5f, 2.0f) else 1f
            val nextPlayhead = playheadMs + (dt * safeSpeed).toLong()
            val total = timeline.rawDurationMs
            if (nextPlayhead >= total) {
                previewPlayer.pause()
                playheadMs = 0L
                seekToTimelineMs(0L)
                break
            }
            playheadMs = nextPlayhead
            val pt = VideoTimelineOps.mapTimelineMsToSource(timeline, nextPlayhead) ?: continue
            if (pt.segmentIndex != currentSegmentIdx) {
                currentSegmentIdx = pt.segmentIndex
                previewPlayer.seekTo(pt.sourcePosMs)
            }
        }
    }

    BackHandler {
        previewPlayer.pause()
        if (exportState is EditorExportState.Running) {
            onCancelExport()
        }
        onBack()
    }

    // Tool availability rules (zero silent buttons: disabled reason is ALWAYS shown)
    val totalRawMs = timeline.rawDurationMs
    val selDurationMs = (selEndMs - selStartMs).coerceAtLeast(0L)
    val hasValidSelection = selDurationMs >= 300L
    val isWholeSelected = selStartMs <= 100L && selEndMs >= totalRawMs - 100L
    val canSplitHere = playheadMs >= 500L && totalRawMs - playheadMs >= 500L
    val canSetStartHere = playheadMs < selEndMs - 300L && playheadMs >= 0L
    val canSetEndHere = playheadMs > selStartMs + 300L && playheadMs <= totalRawMs
    val isExportRunning = exportState is EditorExportState.Running

    fun toolDisabledReason(tool: VideoToolItem): String? = when (tool) {
        VideoToolItem.TRIM -> when {
            !hasValidSelection -> "Trim: کم از کم 0.3 سیکنڈ منتخب کریں۔"
            isWholeSelected -> "Trim: پوری ویڈیو پہلے سے منتخب ہے؛ ہینڈلز اندر کھینچیں۔"
            else -> null
        }
        VideoToolItem.CUT_MIDDLE -> when {
            !hasValidSelection -> "Cut Middle: کم از کم 0.3 سیکنڈ کا حصہ منتخب کریں۔"
            isWholeSelected -> "Cut Middle: پوری ویڈیو نہیں کاٹ سکتے؛ درمیانی حصہ منتخب کریں۔"
            else -> null
        }
        VideoToolItem.SPLIT -> if (!canSplitHere) {
            "Split at Playhead: پلے ہیڈ کو شروع اور آخر سے کم از کم 0.5 سیکنڈ دور رکھیں۔"
        } else null
        VideoToolItem.SET_START -> if (!canSetStartHere) {
            "Set Start: پلے ہیڈ آخر کی حد (${formatDuration(selEndMs)}) سے کم از کم 0.3 سیکنڈ پہلے رکھیں۔"
        } else null
        VideoToolItem.SET_END -> if (!canSetEndHere) {
            "Set End: پلے ہیڈ شروع کی حد (${formatDuration(selStartMs)}) سے کم از کم 0.3 سیکنڈ بعد رکھیں۔"
        } else null
        VideoToolItem.ROTATE,
        VideoToolItem.MIRROR,
        VideoToolItem.CROP,
        VideoToolItem.SPEED,
        VideoToolItem.COLOR,
        VideoToolItem.MUTE,
        VideoToolItem.COMPRESS,
        -> if (totalRawMs < 200L) "ویڈیو کا دورانیہ بہت چھوٹا ہے۔" else null
        VideoToolItem.EXTRACT_AUDIO -> if (isExportRunning) "ایک کام پہلے سے جاری ہے؛ مکمل ہونے کا انتظار کریں۔" else null
        VideoToolItem.GIF -> when {
            isExportRunning -> "ایک کام پہلے سے جاری ہے؛ مکمل ہونے کا انتظار کریں۔"
            selDurationMs < 500L -> "GIF: کم از کم 0.5 سیکنڈ کا حصہ منتخب کریں۔"
            else -> null
        }
        VideoToolItem.FRAME_CAPTURE -> if (isExportRunning) "ایک کام پہلے سے جاری ہے؛ مکمل ہونے کا انتظار کریں۔" else null
    }

    fun handleToolClick(tool: VideoToolItem) {
        val reason = toolDisabledReason(tool)
        if (reason != null) {
            selectedToolInfo = reason
            resultMessage = reason
            resultIsError = true
            return
        }
        selectedToolInfo = tool.description
        resultIsError = false

        when (tool) {
            VideoToolItem.TRIM -> {
                val before = formatDuration(timeline.effectiveDurationMs)
                val updated = VideoTimelineOps.trimToSelection(timeline, selStartMs, selEndMs) ?: return
                pushUndo()
                previewPlayer.pause()
                timeline = updated
                selStartMs = 0L
                selEndMs = updated.rawDurationMs
                playheadMs = 0L
                seekToTimelineMs(0L)
                val after = formatDuration(updated.effectiveDurationMs)
                resultMessage = "ویڈیو $before سے $after ہو گئی"
                activePanel = null
            }
            VideoToolItem.CUT_MIDDLE -> {
                val before = formatDuration(timeline.effectiveDurationMs)
                val oldS = selStartMs
                val oldE = selEndMs
                val updated = VideoTimelineOps.cutMiddle(timeline, oldS, oldE) ?: return
                pushUndo()
                previewPlayer.pause()
                timeline = updated
                selStartMs = 0L
                selEndMs = updated.rawDurationMs
                playheadMs = oldS.coerceIn(0L, updated.rawDurationMs)
                seekToTimelineMs(playheadMs)
                val after = formatDuration(updated.effectiveDurationMs)
                resultMessage = "درمیانی حصہ (${formatDuration(oldS)}–${formatDuration(oldE)}) ہٹا دیا گیا — ویڈیو $before سے $after ہو گئی"
                activePanel = null
            }
            VideoToolItem.SPLIT -> {
                pushUndo()
                val alreadyHere = timeline.splitTimelineMs?.let { abs(it - playheadMs) < 200L } == true
                if (alreadyHere) {
                    timeline = timeline.copy(splitTimelineMs = null)
                    resultMessage = "Split نشان ہٹا دیا گیا"
                } else {
                    timeline = timeline.copy(splitTimelineMs = playheadMs)
                    resultMessage = "Split نشان ${formatDuration(playheadMs)} پر لگا — Save پر 2 الگ ویڈیوز بنیں گی"
                }
                activePanel = null
            }
            VideoToolItem.SET_START -> {
                pushUndo()
                selStartMs = playheadMs.coerceIn(0L, (selEndMs - 300L).coerceAtLeast(0L))
                resultMessage = "شروع کی حد ${formatDuration(selStartMs)} مقرر کی گئی"
                activePanel = null
            }
            VideoToolItem.SET_END -> {
                pushUndo()
                selEndMs = playheadMs.coerceIn((selStartMs + 300L).coerceAtMost(totalRawMs), totalRawMs)
                resultMessage = "آخر کی حد ${formatDuration(selEndMs)} مقرر کی گئی"
                activePanel = null
            }
            VideoToolItem.ROTATE -> {
                activePanel = if (activePanel == VideoToolItem.ROTATE) null else VideoToolItem.ROTATE
            }
            VideoToolItem.MIRROR -> {
                activePanel = if (activePanel == VideoToolItem.MIRROR) null else VideoToolItem.MIRROR
            }
            VideoToolItem.CROP -> {
                activePanel = if (activePanel == VideoToolItem.CROP) null else VideoToolItem.CROP
            }
            VideoToolItem.SPEED -> {
                activePanel = if (activePanel == VideoToolItem.SPEED) null else VideoToolItem.SPEED
            }
            VideoToolItem.COLOR -> {
                activePanel = if (activePanel == VideoToolItem.COLOR) null else VideoToolItem.COLOR
            }
            VideoToolItem.MUTE -> {
                pushUndo()
                val nextMute = !timeline.mute
                timeline = timeline.copy(mute = nextMute)
                resultMessage = if (nextMute) "ویڈیو کی آواز بند (Mute) کر دی گئی" else "ویڈیو کی آواز بحال کر دی گئی"
                activePanel = null
            }
            VideoToolItem.EXTRACT_AUDIO -> {
                previewPlayer.pause()
                resultMessage = "اصل ویڈیو کی آڈیو M4A میں نکالی جا رہی ہے..."
                onRunExport("آڈیو نکالا جا رہا ہے") { onProgress ->
                    VideoEditorEngine.extractAudio(context, primaryUri, baseTitle, onProgress)
                }
                activePanel = null
            }
            VideoToolItem.COMPRESS -> {
                activePanel = if (activePanel == VideoToolItem.COMPRESS) null else VideoToolItem.COMPRESS
            }
            VideoToolItem.GIF -> {
                previewPlayer.pause()
                val startSrc = VideoTimelineOps.mapTimelineMsToSource(timeline, selStartMs)?.sourcePosMs ?: selStartMs
                val gifDur = selDurationMs.coerceIn(500L, 6000L)
                resultMessage = if (selDurationMs > 6000L) {
                    "GIF حد 6 سیکنڈ ہے؛ انتخاب کے پہلے 6 سیکنڈ کی GIF بن رہی ہے..."
                } else {
                    "منتخب حصے (${formatDuration(gifDur)}) کی GIF بن رہی ہے..."
                }
                onRunExport("GIF بن رہی ہے") { onProgress ->
                    VideoEditorEngine.exportVideoToGif(context, primaryUri, baseTitle, startSrc, gifDur, fps = 6, onProgress)
                }
                activePanel = null
            }
            VideoToolItem.FRAME_CAPTURE -> {
                previewPlayer.pause()
                val srcPos = VideoTimelineOps.mapTimelineMsToSource(timeline, playheadMs)?.sourcePosMs ?: playheadMs
                resultMessage = "${formatDuration(playheadMs)} کی تصویر محفوظ کی جا رہی ہے..."
                onRunExport("تصویر محفوظ ہو رہی ہے") { onProgress ->
                    VideoEditorEngine.captureFramePng(context, primaryUri, baseTitle, srcPos, onProgress)
                }
                activePanel = null
            }
        }
    }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .displayCutoutPadding(),
        ) {
            // 1. TOP BAR: Back, File name, Undo, Redo, Save
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                IconButton(
                    onClick = {
                        previewPlayer.pause()
                        onBack()
                    },
                    modifier = Modifier.testTag("video_editor_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "واپس",
                    )
                }

                Text(
                    text = primary.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 4.dp),
                )

                IconButton(
                    onClick = {
                        if (undoStack.isNotEmpty()) {
                            redoStack.add(snapshot())
                            val prev = undoStack.removeAt(undoStack.lastIndex)
                            previewPlayer.pause()
                            applySnapshot(prev)
                            resultMessage = "پچھلی تبدیلی واپس کی گئی (Undo)"
                            resultIsError = false
                        }
                    },
                    enabled = undoStack.isNotEmpty(),
                    modifier = Modifier.testTag("video_editor_undo_button"),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo")
                }

                IconButton(
                    onClick = {
                        if (redoStack.isNotEmpty()) {
                            undoStack.add(snapshot())
                            val next = redoStack.removeAt(redoStack.lastIndex)
                            previewPlayer.pause()
                            applySnapshot(next)
                            resultMessage = "تبدیلی دوبارہ لاگو کی گئی (Redo)"
                            resultIsError = false
                        }
                    },
                    enabled = redoStack.isNotEmpty(),
                    modifier = Modifier.testTag("video_editor_redo_button"),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Redo, contentDescription = "Redo")
                }

                Button(
                    onClick = {
                        previewPlayer.pause()
                        showSaveDialog = true
                    },
                    enabled = totalRawMs >= 200L && !isExportRunning,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .padding(start = 2.dp, end = 4.dp)
                        .testTag("video_editor_save_button"),
                ) {
                    Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Save", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                }
            }

            HorizontalDivider(color = colorScheme.outlineVariant.copy(alpha = 0.5f))

            // 2. PREVIEW (Video with live Rotate, Mirror, Crop, Color grading)
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(colorScheme.scrim),
                contentAlignment = Alignment.Center,
            ) {
                val baseW = timeline.sourceWidth.takeIf { it > 0 }?.toFloat() ?: 16f
                val baseH = timeline.sourceHeight.takeIf { it > 0 }?.toFloat() ?: 9f
                val baseRatio = (baseW / baseH).coerceIn(0.35f, 3.0f)

                val containerRatio = (maxWidth.value / maxHeight.value.coerceAtLeast(1f)).coerceAtLeast(0.1f)
                val baseFitW = if (baseRatio > containerRatio) maxWidth else maxHeight * baseRatio
                val baseFitH = if (baseRatio > containerRatio) maxWidth / baseRatio else maxHeight

                val effRot = timeline.normalizedRotation
                val rotScale = if (effRot == 90 || effRot == 270) {
                    val scaleX = maxWidth.value / baseFitH.value.coerceAtLeast(1f)
                    val scaleY = maxHeight.value / baseFitW.value.coerceAtLeast(1f)
                    minOf(scaleX, scaleY).coerceIn(0.35f, 1.8f)
                } else 1f

                Box(
                    modifier = Modifier
                        .size(baseFitW, baseFitH)
                        .graphicsLayer {
                            scaleX = (if (timeline.flipHorizontal) -1f else 1f) * rotScale
                            scaleY = (if (timeline.flipVertical) -1f else 1f) * rotScale
                            rotationZ = effRot.toFloat()
                        },
                ) {
                    AndroidView(
                        factory = { ctx ->
                            TextureView(ctx).apply {
                                layoutParams = FrameLayout.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                )
                                previewPlayer.setVideoTextureView(this)
                            }
                        },
                        update = { tv ->
                            previewPlayer.setVideoTextureView(tv)
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                if (timeline.hasColorEdits) {
                                    val cm = ColorMatrix().apply {
                                        setSaturation((1f + timeline.saturation).coerceIn(0f, 2f))
                                    }
                                    val c = (1f + timeline.contrast).coerceIn(0.4f, 1.8f)
                                    val t = (timeline.brightness * 180f) + (128f * (1f - c))
                                    val bc = ColorMatrix(
                                        floatArrayOf(
                                            c, 0f, 0f, 0f, t,
                                            0f, c, 0f, 0f, t,
                                            0f, 0f, c, 0f, t,
                                            0f, 0f, 0f, 1f, 0f,
                                        ),
                                    )
                                    cm.postConcat(bc)
                                    tv.setRenderEffect(
                                        RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(cm)),
                                    )
                                } else {
                                    tv.setRenderEffect(null)
                                }
                            }
                        },
                        onRelease = { tv ->
                            runCatching { previewPlayer.clearVideoTextureView(tv) }
                        },
                        modifier = Modifier.fillMaxSize(),
                    )

                    // Fallback tint on API < 31 where RenderEffect is unavailable
                    if (!supportsLiveColorEffect && abs(timeline.brightness) > 0.02f) {
                        val tintColor = if (timeline.brightness > 0f) {
                            colorScheme.onPrimary.copy(alpha = (timeline.brightness * 0.45f).coerceIn(0f, 0.35f))
                        } else {
                            colorScheme.scrim.copy(alpha = (-timeline.brightness * 0.9f).coerceIn(0f, 0.55f))
                        }
                        Box(Modifier.fillMaxSize().background(tintColor))
                    }

                    // Live Crop preview overlay with dimmed outside mask
                    if (timeline.cropAspect != CropAspect.FREE || timeline.hasFreeCrop) {
                        val leftFrac: Float
                        val rightFrac: Float
                        val topFrac: Float
                        val bottomFrac: Float
                        if (timeline.cropAspect != CropAspect.FREE && timeline.cropAspect.ratio > 0f) {
                            val tgt = if (effRot == 90 || effRot == 270) {
                                1f / timeline.cropAspect.ratio
                            } else {
                                timeline.cropAspect.ratio
                            }
                            if (baseRatio > tgt) {
                                val keep = (tgt / baseRatio).coerceIn(0.2f, 1f)
                                val inset = (1f - keep) * 0.5f
                                leftFrac = inset; rightFrac = inset; topFrac = 0f; bottomFrac = 0f
                            } else {
                                val keep = (baseRatio / tgt).coerceIn(0.2f, 1f)
                                val inset = (1f - keep) * 0.5f
                                leftFrac = 0f; rightFrac = 0f; topFrac = inset; bottomFrac = inset
                            }
                        } else {
                            leftFrac = timeline.freeCropLeft.coerceIn(0f, 0.40f)
                            rightFrac = timeline.freeCropRight.coerceIn(0f, 0.40f)
                            topFrac = timeline.freeCropTop.coerceIn(0f, 0.40f)
                            bottomFrac = timeline.freeCropBottom.coerceIn(0f, 0.40f)
                        }
                        val padStart = baseFitW * leftFrac
                        val padEnd = baseFitW * rightFrac
                        val padTop = baseFitH * topFrac
                        val padBottom = baseFitH * bottomFrac
                        val maskColor = colorScheme.scrim.copy(alpha = 0.62f)

                        if (padStart.value > 0.5f) {
                            Box(Modifier.align(Alignment.CenterStart).fillMaxHeight().width(padStart).background(maskColor))
                        }
                        if (padEnd.value > 0.5f) {
                            Box(Modifier.align(Alignment.CenterEnd).fillMaxHeight().width(padEnd).background(maskColor))
                        }
                        if (padTop.value > 0.5f) {
                            Box(Modifier.align(Alignment.TopCenter).padding(start = padStart, end = padEnd).fillMaxWidth().height(padTop).background(maskColor))
                        }
                        if (padBottom.value > 0.5f) {
                            Box(Modifier.align(Alignment.BottomCenter).padding(start = padStart, end = padEnd).fillMaxWidth().height(padBottom).background(maskColor))
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(start = padStart, end = padEnd, top = padTop, bottom = padBottom)
                                .border(2.dp, colorScheme.primary, RoundedCornerShape(2.dp)),
                        )
                    }
                }
            }

            // Play/Pause + Time (Current / Total) + Reset
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                FilledIconButton(
                    onClick = {
                        if (isPlaying) {
                            previewPlayer.pause()
                        } else {
                            if (playheadMs >= timeline.rawDurationMs - 100L) {
                                seekToTimelineMs(0L)
                            } else {
                                seekToTimelineMs(playheadMs)
                            }
                            syncPlayerParams()
                            previewPlayer.play()
                        }
                    },
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = colorScheme.primary,
                        contentColor = colorScheme.onPrimary,
                    ),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("video_editor_play_pause_button"),
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "روکیں" else "چلائیں",
                        modifier = Modifier.size(26.dp),
                    )
                }

                val safeSpeed = if (timeline.speed.isFinite()) timeline.speed.coerceIn(0.5f, 2.0f) else 1f
                val shownNow = (playheadMs / safeSpeed).toLong()
                Text(
                    text = "${formatDuration(shownNow)} / ${formatDuration(timeline.effectiveDurationMs)}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = colorScheme.onBackground,
                    modifier = Modifier.weight(1f),
                )

                if (timeline.hasEdits) {
                    TextButton(
                        onClick = {
                            pushUndo()
                            previewPlayer.pause()
                            val reset = VideoTimelineState.initial(
                                sourceDurationMs = timeline.sourceDurationMs,
                                sourceWidth = timeline.sourceWidth,
                                sourceHeight = timeline.sourceHeight,
                            )
                            timeline = reset
                            selStartMs = 0L
                            selEndMs = reset.rawDurationMs
                            playheadMs = 0L
                            seekToTimelineMs(0L)
                            activePanel = null
                            resultMessage = "سب تبدیلیاں ہٹا کر پہلی حالت میں لایا گیا (Reset)"
                            resultIsError = false
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("video_editor_reset_button"),
                    ) {
                        Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Reset", fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            // 3. TIMELINE (Frame strip, dual draggable handles, playhead)
            VideoTimelineBar(
                frames = frames,
                timeline = timeline,
                selStartMs = selStartMs,
                selEndMs = selEndMs,
                playheadMs = playheadMs,
                onSeekPlayhead = { target -> seekToTimelineMs(target) },
                onSelectionDragStart = { pendingDragSnapshot = snapshot() },
                onSelectionChange = { newS, newE ->
                    selStartMs = newS
                    selEndMs = newE
                },
                onSelectionDragEnd = {
                    pendingDragSnapshot?.let { prev ->
                        if (prev.selStartMs != selStartMs || prev.selEndMs != selEndMs) {
                            pushUndo(prev)
                        }
                    }
                    pendingDragSnapshot = null
                },
                modifier = Modifier.padding(horizontal = 12.dp),
            )

            Spacer(Modifier.height(6.dp))

            // 4. SELECTION TIME ROW (Always visible: Start, End, Duration)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                shape = RoundedCornerShape(12.dp),
                color = colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = 0.5f)),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "${formatDuration(selStartMs)} سے ${formatDuration(selEndMs)}، دورانیہ ${formatDuration(selDurationMs)}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (timeline.hasEdits) {
                        Text(
                            text = "اصل ${formatDuration(timeline.sourceDurationMs)}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = colorScheme.primary,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            // 5. RESULT BAR + TOOL DESCRIPTION / DISABLED REASON
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .testTag("video_editor_result_bar"),
                shape = RoundedCornerShape(12.dp),
                color = if (resultIsError) {
                    colorScheme.errorContainer.copy(alpha = 0.80f)
                } else {
                    colorScheme.surfaceContainerHigh
                },
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = if (resultIsError) colorScheme.onErrorContainer else colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = resultMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (resultIsError) colorScheme.onErrorContainer else colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    selectedToolInfo?.takeIf { it != resultMessage }?.let { info ->
                        Text(
                            text = info,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (resultIsError) colorScheme.onErrorContainer.copy(alpha = 0.9f) else colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            // Export Status Bar (Running / Success / Error / Cancelled)
            VideoExportStatusBar(
                exportState = exportState,
                onCancel = onCancelExport,
                onPlayOutput = { out ->
                    previewPlayer.pause()
                    onPlayOutput(out)
                },
                onDismiss = onResetExportState,
            )

            // Compact Inline Active Tool Controls
            AnimatedVisibility(visible = activePanel != null) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, colorScheme.primary.copy(alpha = 0.35f)),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        when (activePanel) {
                            VideoToolItem.ROTATE -> {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            pushUndo()
                                            val next = (timeline.normalizedRotation + 270) % 360
                                            timeline = timeline.copy(rotationDegrees = next)
                                            resultMessage = "ویڈیو 90° بائیں گھمائی گئی (موجودہ زاویہ: $next°)"
                                            resultIsError = false
                                        },
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                    ) {
                                        Icon(Icons.Rounded.RotateLeft, null, Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("90° بائیں", fontWeight = FontWeight.Bold)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            pushUndo()
                                            val next = (timeline.normalizedRotation + 90) % 360
                                            timeline = timeline.copy(rotationDegrees = next)
                                            resultMessage = "ویڈیو 90° دائیں گھمائی گئی (موجودہ زاویہ: $next°)"
                                            resultIsError = false
                                        },
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                    ) {
                                        Icon(Icons.Rounded.RotateRight, null, Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("90° دائیں", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                            VideoToolItem.MIRROR -> {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    FilterChip(
                                        selected = timeline.flipHorizontal,
                                        onClick = {
                                            pushUndo()
                                            val next = !timeline.flipHorizontal
                                            timeline = timeline.copy(flipHorizontal = next)
                                            resultMessage = if (next) "افقی آئینہ (Horizontal Mirror) فعال" else "افقی آئینہ بند"
                                            resultIsError = false
                                        },
                                        label = { Text("افقی آئینہ", fontWeight = FontWeight.Bold) },
                                        leadingIcon = { Icon(Icons.Rounded.Flip, null, Modifier.size(18.dp)) },
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                    )
                                    FilterChip(
                                        selected = timeline.flipVertical,
                                        onClick = {
                                            pushUndo()
                                            val next = !timeline.flipVertical
                                            timeline = timeline.copy(flipVertical = next)
                                            resultMessage = if (next) "عمودی آئینہ (Vertical Mirror) فعال" else "عمودی آئینہ بند"
                                            resultIsError = false
                                        },
                                        label = { Text("عمودی آئینہ", fontWeight = FontWeight.Bold) },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Rounded.Flip,
                                                null,
                                                Modifier.size(18.dp).graphicsLayer { rotationZ = 90f },
                                            )
                                        },
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                    )
                                }
                            }
                            VideoToolItem.CROP -> {
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    EditorCropPresets.forEach { (aspect, label) ->
                                        FilterChip(
                                            selected = timeline.cropAspect == aspect,
                                            onClick = {
                                                pushUndo()
                                                timeline = timeline.copy(cropAspect = aspect)
                                                resultMessage = "Crop فریم $label منتخب کیا گیا"
                                                resultIsError = false
                                            },
                                            label = { Text(label, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false) },
                                            modifier = Modifier.heightIn(min = 48.dp),
                                        )
                                    }
                                }
                                if (timeline.cropAspect == CropAspect.FREE) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        CompactLabeledSlider(
                                            label = "بائیں ${(timeline.freeCropLeft * 100).roundToInt()}%",
                                            value = timeline.freeCropLeft,
                                            range = 0f..0.40f,
                                            onValueChange = {
                                                if (pendingSliderSnapshot == null) pendingSliderSnapshot = snapshot()
                                                timeline = timeline.copy(freeCropLeft = it)
                                            },
                                            onValueChangeFinished = {
                                                pendingSliderSnapshot?.let { pushUndo(it) }
                                                pendingSliderSnapshot = null
                                                resultMessage = "آزاد Crop اپڈیٹ ہو گیا"
                                            },
                                            modifier = Modifier.weight(1f),
                                        )
                                        CompactLabeledSlider(
                                            label = "دائیں ${(timeline.freeCropRight * 100).roundToInt()}%",
                                            value = timeline.freeCropRight,
                                            range = 0f..0.40f,
                                            onValueChange = {
                                                if (pendingSliderSnapshot == null) pendingSliderSnapshot = snapshot()
                                                timeline = timeline.copy(freeCropRight = it)
                                            },
                                            onValueChangeFinished = {
                                                pendingSliderSnapshot?.let { pushUndo(it) }
                                                pendingSliderSnapshot = null
                                                resultMessage = "آزاد Crop اپڈیٹ ہو گیا"
                                            },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        CompactLabeledSlider(
                                            label = "اوپر ${(timeline.freeCropTop * 100).roundToInt()}%",
                                            value = timeline.freeCropTop,
                                            range = 0f..0.40f,
                                            onValueChange = {
                                                if (pendingSliderSnapshot == null) pendingSliderSnapshot = snapshot()
                                                timeline = timeline.copy(freeCropTop = it)
                                            },
                                            onValueChangeFinished = {
                                                pendingSliderSnapshot?.let { pushUndo(it) }
                                                pendingSliderSnapshot = null
                                                resultMessage = "آزاد Crop اپڈیٹ ہو گیا"
                                            },
                                            modifier = Modifier.weight(1f),
                                        )
                                        CompactLabeledSlider(
                                            label = "نیچے ${(timeline.freeCropBottom * 100).roundToInt()}%",
                                            value = timeline.freeCropBottom,
                                            range = 0f..0.40f,
                                            onValueChange = {
                                                if (pendingSliderSnapshot == null) pendingSliderSnapshot = snapshot()
                                                timeline = timeline.copy(freeCropBottom = it)
                                            },
                                            onValueChangeFinished = {
                                                pendingSliderSnapshot?.let { pushUndo(it) }
                                                pendingSliderSnapshot = null
                                                resultMessage = "آزاد Crop اپڈیٹ ہو گیا"
                                            },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            }
                            VideoToolItem.SPEED -> {
                                CompactLabeledSlider(
                                    label = "رفتار ${String.format("%.2f", timeline.speed)}× • نیا دورانیہ ${formatDuration(timeline.effectiveDurationMs)}",
                                    value = timeline.speed.coerceIn(0.5f, 2.0f),
                                    range = 0.5f..2.0f,
                                    onValueChange = { v ->
                                        if (pendingSliderSnapshot == null) pendingSliderSnapshot = snapshot()
                                        val snapped = ((v * 20f).roundToInt() / 20f).coerceIn(0.5f, 2.0f)
                                        timeline = timeline.copy(speed = snapped)
                                    },
                                    onValueChangeFinished = {
                                        pendingSliderSnapshot?.let { pushUndo(it) }
                                        pendingSliderSnapshot = null
                                        resultMessage = "رفتار ${String.format("%.2f", timeline.speed)}× پر سیٹ کی گئی"
                                        resultIsError = false
                                    },
                                )
                            }
                            VideoToolItem.COLOR -> {
                                CompactLabeledSlider(
                                    label = "Brightness ${(timeline.brightness * 100).roundToInt()}%",
                                    value = timeline.brightness,
                                    range = -0.5f..0.5f,
                                    onValueChange = {
                                        if (pendingSliderSnapshot == null) pendingSliderSnapshot = snapshot()
                                        timeline = timeline.copy(brightness = it)
                                    },
                                    onValueChangeFinished = {
                                        pendingSliderSnapshot?.let { pushUndo(it) }
                                        pendingSliderSnapshot = null
                                        resultMessage = "رنگ کی ترتیبات اپڈیٹ ہو گئیں"
                                    },
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    CompactLabeledSlider(
                                        label = "Contrast ${(timeline.contrast * 100).roundToInt()}%",
                                        value = timeline.contrast,
                                        range = -0.5f..0.5f,
                                        onValueChange = {
                                            if (pendingSliderSnapshot == null) pendingSliderSnapshot = snapshot()
                                            timeline = timeline.copy(contrast = it)
                                        },
                                        onValueChangeFinished = {
                                            pendingSliderSnapshot?.let { pushUndo(it) }
                                            pendingSliderSnapshot = null
                                            resultMessage = "رنگ کی ترتیبات اپڈیٹ ہو گئیں"
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                    CompactLabeledSlider(
                                        label = "Saturation ${(timeline.saturation * 100).roundToInt()}%",
                                        value = timeline.saturation,
                                        range = -1.0f..1.0f,
                                        onValueChange = {
                                            if (pendingSliderSnapshot == null) pendingSliderSnapshot = snapshot()
                                            timeline = timeline.copy(saturation = it)
                                        },
                                        onValueChangeFinished = {
                                            pendingSliderSnapshot?.let { pushUndo(it) }
                                            pendingSliderSnapshot = null
                                            resultMessage = "رنگ کی ترتیبات اپڈیٹ ہو گئیں"
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                if (!supportsLiveColorEffect) {
                                    Text(
                                        text = "اس اینڈرائیڈ ورژن پر Contrast/Saturation کا لائیو اثر محدود ہے؛ مکمل رنگ تبدیلی Save فائل میں لاگو ہوگی۔",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            VideoToolItem.COMPRESS -> {
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    FilterChip(
                                        selected = timeline.compressPreset == null,
                                        onClick = {
                                            pushUndo()
                                            timeline = timeline.copy(compressPreset = null)
                                            resultMessage = "اصل معیار منتخب کیا گیا"
                                        },
                                        label = { Text("اصل", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false) },
                                        modifier = Modifier.heightIn(min = 48.dp),
                                    )
                                    FilterChip(
                                        selected = timeline.compressPreset == CompressPreset.SMALL,
                                        onClick = {
                                            pushUndo()
                                            timeline = timeline.copy(compressPreset = CompressPreset.SMALL)
                                            resultMessage = "کم معیار (480p) منتخب — چھوٹا فائل سائز"
                                        },
                                        label = { Text("کم (480p)", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false) },
                                        modifier = Modifier.heightIn(min = 48.dp),
                                    )
                                    FilterChip(
                                        selected = timeline.compressPreset == CompressPreset.MEDIUM,
                                        onClick = {
                                            pushUndo()
                                            timeline = timeline.copy(compressPreset = CompressPreset.MEDIUM)
                                            resultMessage = "درمیانی معیار (720p) منتخب"
                                        },
                                        label = { Text("درمیانی (720p)", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false) },
                                        modifier = Modifier.heightIn(min = 48.dp),
                                    )
                                    FilterChip(
                                        selected = timeline.compressPreset == CompressPreset.HIGH,
                                        onClick = {
                                            pushUndo()
                                            timeline = timeline.copy(compressPreset = CompressPreset.HIGH)
                                            resultMessage = "زیادہ معیار (1080p) منتخب"
                                        },
                                        label = { Text("زیادہ (1080p)", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false) },
                                        modifier = Modifier.heightIn(min = 48.dp),
                                    )
                                }
                            }
                            else -> Unit
                        }
                    }
                }
            }

            Spacer(Modifier.height(4.dp))
            HorizontalDivider(color = colorScheme.outlineVariant.copy(alpha = 0.5f))

            // 6. BOTTOM HORIZONTAL SCROLLABLE TOOL ROW (zero clipped tools)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                VideoToolItem.entries.forEach { tool ->
                    val enabled = toolDisabledReason(tool) == null
                    val selected = when (tool) {
                        VideoToolItem.SPLIT -> timeline.splitTimelineMs != null
                        VideoToolItem.ROTATE -> activePanel == VideoToolItem.ROTATE || timeline.normalizedRotation != 0
                        VideoToolItem.MIRROR -> activePanel == VideoToolItem.MIRROR || timeline.flipHorizontal || timeline.flipVertical
                        VideoToolItem.CROP -> activePanel == VideoToolItem.CROP || timeline.cropAspect != CropAspect.FREE || timeline.hasFreeCrop
                        VideoToolItem.SPEED -> activePanel == VideoToolItem.SPEED || abs(timeline.speed - 1f) >= 0.02f
                        VideoToolItem.COLOR -> activePanel == VideoToolItem.COLOR || timeline.hasColorEdits
                        VideoToolItem.MUTE -> timeline.mute
                        VideoToolItem.COMPRESS -> activePanel == VideoToolItem.COMPRESS || timeline.compressPreset != null
                        else -> false
                    }
                    val icon = if (tool == VideoToolItem.MUTE && !timeline.mute) {
                        Icons.AutoMirrored.Rounded.VolumeUp
                    } else tool.icon
                    VideoToolChip(
                        label = tool.label,
                        icon = icon,
                        selected = selected,
                        enabled = enabled,
                        testTag = tool.testTag,
                        onClick = { handleToolClick(tool) },
                    )
                }
            }
        }
    }

    if (showSaveDialog) {
        val splitMark = timeline.splitTimelineMs
        val willSplit = splitMark != null && splitMark in 500L..(timeline.rawDurationMs - 500L)
        VideoSaveDialog(
            initialFileName = "${baseTitle}_edited",
            willSplitTwoFiles = willSplit,
            timeline = timeline,
            onDismiss = { showSaveDialog = false },
            onConfirmSave = { chosenName ->
                showSaveDialog = false
                val label = if (willSplit) "2 ویڈیوز محفوظ ہو رہی ہیں" else "ویڈیو محفوظ ہو رہی ہے"
                onRunExport(label) { onProgress ->
                    VideoEditorEngine.exportVideoTimeline(
                        context = context,
                        sourceUri = primaryUri,
                        timeline = timeline,
                        customFileName = chosenName,
                        onProgress = onProgress,
                    )
                }
            },
        )
    }
}

@Composable
private fun CompactLabeledSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
            valueRange = range,
        )
    }
}
