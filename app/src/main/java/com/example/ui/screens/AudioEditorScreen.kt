package com.example.ui.screens

import android.media.MediaPlayer
import android.media.PlaybackParams
import android.media.audiofx.LoudnessEnhancer
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.CallSplit
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.MediaItemData
import com.example.editor.AudioEditorEngine
import com.example.editor.AudioEditorSnapshot
import com.example.editor.AudioTimelineOps
import com.example.editor.AudioTimelineState
import com.example.editor.EditorExportState
import com.example.editor.ExportOutput
import com.example.editor.RingtoneTarget
import com.example.ui.components.formatDuration
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class AudioEditorTool(
    val label: String,
    val icon: ImageVector,
    val description: String,
    val testTag: String,
) {
    KEEP_SELECTION(
        label = "Keep Selection",
        icon = Icons.Rounded.Crop,
        description = "Keep Selection: صرف منتخب حصہ رکھتا ہے اور باقی ہٹا دیتا ہے۔",
        testTag = "tool_keep_selection",
    ),
    CUT_MIDDLE(
        label = "Cut Middle",
        icon = Icons.Rounded.ContentCut,
        description = "Cut Middle: انتخاب کا حصہ ہٹا کر بائیں اور دائیں حصوں کو جوڑ دیتا ہے۔",
        testTag = "tool_cut_middle",
    ),
    DELETE_START(
        label = "Delete Start",
        icon = Icons.Rounded.DeleteSweep,
        description = "Delete Start: 00:00 سے پلے ہیڈ (سفید/دوسری لائن) تک شروع کا حصہ ہٹا دیتا ہے۔",
        testTag = "tool_delete_start",
    ),
    DELETE_END(
        label = "Delete End",
        icon = Icons.Rounded.DeleteSweep,
        description = "Delete End: پلے ہیڈ سے آخر تک کا حصہ ہٹا دیتا ہے۔",
        testTag = "tool_delete_end",
    ),
    SPLIT(
        label = "Split at Playhead",
        icon = Icons.AutoMirrored.Rounded.CallSplit,
        description = "Split at Playhead: پلے ہیڈ پر تقسیم کا نشان لگاتا ہے؛ Save پر 2 الگ فائلیں محفوظ ہوں گی۔",
        testTag = "tool_split",
    ),
    FADE(
        label = "Fade In / Out",
        icon = Icons.Rounded.GraphicEq,
        description = "Fade In / Out: انتخاب کے شروع یا آخر میں آواز دھیرے بڑھاتا یا کم کرتا ہے۔",
        testTag = "tool_fade",
    ),
    VOLUME(
        label = "Volume",
        icon = Icons.AutoMirrored.Rounded.VolumeUp,
        description = "Volume: آواز کی سطح 0% سے 200% تک لائیو پیش نظارہ کے ساتھ بدلتا ہے۔",
        testTag = "tool_volume",
    ),
    SPEED(
        label = "Speed",
        icon = Icons.Rounded.Speed,
        description = "Speed: پِچ بدلے بغیر رفتار 0.5× سے 2.0× تک بدلتا ہے۔",
        testTag = "tool_speed",
    ),
    REVERSE(
        label = "Reverse",
        icon = Icons.Rounded.SwapHoriz,
        description = "Reverse: منتخب حصے کو الٹ دیتا ہے (پیش نظارہ سیدھا چلتا ہے، Save میں الٹ محفوظ ہوگا)۔",
        testTag = "tool_reverse",
    ),
    NORMALIZE(
        label = "Normalize",
        icon = Icons.Rounded.Equalizer,
        description = "Normalize: پوری آڈیو کی بلند آواز کو متوازن اور صاف سطح پر لاتا ہے۔",
        testTag = "tool_normalize",
    ),
    MUTE(
        label = "Mute Selection",
        icon = Icons.AutoMirrored.Rounded.VolumeOff,
        description = "Mute Selection: منتخب حصے کو خاموش (یا دوبارہ بحال) کرتا ہے۔",
        testTag = "tool_mute",
    ),
    EXTRACT_CLIP(
        label = "Extract Clip",
        icon = Icons.Rounded.FileDownload,
        description = "Extract Clip: صرف منتخب حصے کو نئی الگ فائل کے طور پر محفوظ کرتا ہے۔",
        testTag = "tool_extract_clip",
    ),
}

@Composable
fun AudioEditorScreen(
    initialTracks: List<MediaItemData>,
    @Suppress("UNUSED_PARAMETER") allLibraryAudio: List<MediaItemData>,
    exportState: EditorExportState,
    onRunExport: (label: String, block: suspend (onProgress: (Float) -> Unit) -> Result<ExportOutput>) -> Unit,
    onCancelExport: () -> Unit,
    onResetExportState: () -> Unit,
    onPlayOutput: (ExportOutput) -> Unit,
    @Suppress("UNUSED_PARAMETER") onAssignRingtoneOutput: (ExportOutput, RingtoneTarget) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val colorScheme = MaterialTheme.colorScheme
    val sourceTrack = remember(initialTracks) { initialTracks.firstOrNull() }

    if (sourceTrack == null) {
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
                    text = "کوئی آڈیو فائل منتخب نہیں کی گئی۔",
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

    val sourceUri = remember(sourceTrack.uri) { Uri.parse(sourceTrack.uri) }
    val baseTitle = remember(sourceTrack.title) {
        sourceTrack.title.substringBeforeLast('.').ifBlank { "VeloAudio" }
    }

    // Waveform loading state
    var sourcePeaks by remember(sourceUri) { mutableStateOf<List<Float>>(emptyList()) }
    var isLoadingWaveform by remember(sourceUri) { mutableStateOf(true) }
    var loadProgress by remember(sourceUri) { mutableFloatStateOf(0f) }
    var loadError by remember(sourceUri) { mutableStateOf<String?>(null) }
    var loadAttempt by remember(sourceUri) { mutableIntStateOf(0) }

    // Non-destructive timeline state + selection + playhead
    val initialDur = sourceTrack.durationMs.coerceAtLeast(0L)
    var timeline by remember(sourceUri) { mutableStateOf(AudioTimelineState.initial(initialDur)) }
    var selStartMs by remember(sourceUri) { mutableLongStateOf(0L) }
    var selEndMs by remember(sourceUri) { mutableLongStateOf(initialDur) }
    var playheadMs by remember(sourceUri) { mutableLongStateOf(0L) }

    // Undo / Redo stacks (zero PCM in RAM)
    val undoStack = remember(sourceUri) { mutableStateListOf<AudioEditorSnapshot>() }
    val redoStack = remember(sourceUri) { mutableStateListOf<AudioEditorSnapshot>() }
    var pendingDragSnapshot by remember { mutableStateOf<AudioEditorSnapshot?>(null) }
    var pendingSliderSnapshot by remember { mutableStateOf<AudioEditorSnapshot?>(null) }

    // UI feedback & tool panels
    var activeToolPanel by remember { mutableStateOf<AudioEditorTool?>(null) }
    var selectedToolInfo by remember { mutableStateOf<String?>(null) }
    var resultMessage by remember { mutableStateOf("آڈیو تیار ہے — کوئی بھی ٹول منتخب کریں یا ہینڈل کھینچیں۔") }
    var resultIsError by remember { mutableStateOf(false) }

    // Fade slider display state (mirrors selection)
    var fadeInMs by remember { mutableLongStateOf(0L) }
    var fadeOutMs by remember { mutableLongStateOf(0L) }

    // Save dialog state
    var showSaveDialog by remember { mutableStateOf(false) }
    var saveDialogExtractOnly by remember { mutableStateOf(false) }

    // Audio preview player state
    var mediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }
    var loudnessEnhancer by remember { mutableStateOf<LoudnessEnhancer?>(null) }
    var boostSupported by remember { mutableStateOf<Boolean?>(null) }
    var isPlaying by remember { mutableStateOf(false) }
    var currentSegmentIdx by remember { mutableIntStateOf(-1) }
    var playbackError by remember { mutableStateOf<String?>(null) }

    fun snapshot(): AudioEditorSnapshot = AudioEditorSnapshot(
        timeline = timeline,
        selStartMs = selStartMs,
        selEndMs = selEndMs,
        playheadMs = playheadMs,
    )

    fun pushUndo(snap: AudioEditorSnapshot = snapshot()) {
        if (undoStack.size >= 40) undoStack.removeAt(0)
        undoStack.add(snap)
        redoStack.clear()
    }

    fun applySnapshot(snap: AudioEditorSnapshot) {
        timeline = snap.timeline
        val maxDur = snap.timeline.rawDurationMs.coerceAtLeast(0L)
        selStartMs = snap.selStartMs.coerceIn(0L, maxDur)
        selEndMs = snap.selEndMs.coerceIn(selStartMs, maxDur)
        playheadMs = snap.playheadMs.coerceIn(0L, maxDur)
        currentSegmentIdx = -1
    }

    fun stopPlayback(resetError: Boolean = false) {
        runCatching {
            mediaPlayer?.let { mp ->
                if (mp.isPlaying) mp.pause()
            }
        }
        isPlaying = false
        currentSegmentIdx = -1
        if (resetError) playbackError = null
    }

    fun releasePlayer() {
        isPlaying = false
        runCatching { loudnessEnhancer?.release() }
        loudnessEnhancer = null
        runCatching { mediaPlayer?.release() }
        mediaPlayer = null
    }

    fun applyAudioFxToPlayer(mp: MediaPlayer, segMuted: Boolean, fadeGain: Float) {
        val volRatio = (timeline.volumePercent / 100f).coerceIn(0f, 2f)
        val baseGain = if (segMuted) 0f else (volRatio.coerceAtMost(1f) * fadeGain).coerceIn(0f, 1f)
        runCatching { mp.setVolume(baseGain, baseGain) }

        if (timeline.volumePercent > 100 && !segMuted) {
            val targetMb = ((timeline.volumePercent - 100) * 14).coerceIn(0, 1400)
            if (loudnessEnhancer == null && boostSupported != false) {
                runCatching {
                    LoudnessEnhancer(mp.audioSessionId).apply {
                        setTargetGain(targetMb)
                        enabled = true
                    }
                }.onSuccess {
                    loudnessEnhancer = it
                    boostSupported = true
                }.onFailure {
                    boostSupported = false
                }
            } else {
                loudnessEnhancer?.let { enh ->
                    runCatching {
                        enh.setTargetGain(targetMb)
                        enh.enabled = true
                    }
                }
            }
        } else {
            loudnessEnhancer?.let { enh ->
                runCatching {
                    enh.setTargetGain(0)
                    enh.enabled = false
                }
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            runCatching {
                val safeSpeed = if (timeline.speed.isFinite()) timeline.speed.coerceIn(0.5f, 2.0f) else 1f
                val params = PlaybackParams().setSpeed(safeSpeed).setPitch(1.0f)
                mp.playbackParams = params
            }
        }
    }

    fun seekPlayerToTimelineMs(targetRawMs: Long) {
        val total = timeline.rawDurationMs.coerceAtLeast(0L)
        val clamped = targetRawMs.coerceIn(0L, total)
        playheadMs = clamped
        val mp = mediaPlayer ?: return
        val pt = AudioTimelineOps.mapTimelineMsToSource(timeline, clamped) ?: return
        currentSegmentIdx = pt.segmentIndex
        runCatching { mp.seekTo(pt.sourcePosMs.toInt()) }
        applyAudioFxToPlayer(mp, pt.segment.muted, 1f)
    }

    fun ensurePlayerPreparedAndPlay() {
        if (timeline.segments.isEmpty() || timeline.rawDurationMs < 50L) {
            resultMessage = "چلانے کے لیے کوئی آڈیو حصہ موجود نہیں ہے۔"
            resultIsError = true
            return
        }
        playbackError = null
        val startAt = if (playheadMs >= timeline.rawDurationMs - 80L) 0L else playheadMs
        playheadMs = startAt
        val existing = mediaPlayer
        if (existing != null) {
            val pt = AudioTimelineOps.mapTimelineMsToSource(timeline, startAt)
            if (pt != null) {
                currentSegmentIdx = pt.segmentIndex
                runCatching {
                    existing.seekTo(pt.sourcePosMs.toInt())
                    applyAudioFxToPlayer(existing, pt.segment.muted, 1f)
                    existing.start()
                    isPlaying = true
                }.onFailure { err ->
                    playbackError = err.message ?: "پیش نظارہ چلانے میں مسئلہ۔"
                    resultMessage = "چلانا ناکام رہا: ${playbackError}"
                    resultIsError = true
                    stopPlayback()
                }
            }
            return
        }

        val mp = MediaPlayer()
        mediaPlayer = mp
        runCatching {
            mp.setDataSource(context, sourceUri)
            mp.setOnPreparedListener { prepared ->
                if (mediaPlayer !== prepared) {
                    runCatching { prepared.release() }
                    return@setOnPreparedListener
                }
                val pt = AudioTimelineOps.mapTimelineMsToSource(timeline, startAt)
                if (pt != null) {
                    currentSegmentIdx = pt.segmentIndex
                    runCatching { prepared.seekTo(pt.sourcePosMs.toInt()) }
                    applyAudioFxToPlayer(prepared, pt.segment.muted, 1f)
                }
                runCatching {
                    prepared.start()
                    isPlaying = true
                }.onFailure { err ->
                    playbackError = err.message ?: "پیش نظارہ چلانے میں مسئلہ۔"
                    resultMessage = "چلانا ناکام رہا: $playbackError"
                    resultIsError = true
                    isPlaying = false
                }
            }
            mp.setOnErrorListener { _, what, extra ->
                if (mediaPlayer === mp) {
                    playbackError = "آڈیو پلیئر خرابی ($what/$extra)"
                    resultMessage = "پیش نظارہ ناکام رہا: $playbackError"
                    resultIsError = true
                    releasePlayer()
                }
                true
            }
            mp.prepareAsync()
        }.onFailure { err ->
            if (mediaPlayer === mp) mediaPlayer = null
            runCatching { mp.release() }
            playbackError = err.message ?: "اس فائل کا پیش نظارہ نہیں چل سکا۔"
            resultMessage = "پیش نظارہ ناکام رہا: $playbackError"
            resultIsError = true
            isPlaying = false
        }
    }

    // Stream waveform peaks on IO thread
    LaunchedEffect(sourceUri, loadAttempt) {
        isLoadingWaveform = true
        loadError = null
        loadProgress = 0.02f
        val res = AudioEditorEngine.decodeWaveformPeaksStreaming(
            context = context,
            sourceUri = sourceUri,
            knownDurationMs = sourceTrack.durationMs,
            barCount = 240,
            onProgress = { p -> loadProgress = p.coerceIn(0f, 1f) },
            onPartialPeaks = { partial -> sourcePeaks = partial },
        )
        res.onSuccess { result ->
            sourcePeaks = result.peaks
            val resolvedDur = if (result.durationMs > 0L) result.durationMs else sourceTrack.durationMs
            if (resolvedDur > 0L && (!timeline.hasEdits && abs(resolvedDur - timeline.sourceDurationMs) > 500L)) {
                timeline = AudioTimelineState.initial(resolvedDur)
                selStartMs = 0L
                selEndMs = resolvedDur
            }
            loadProgress = 1f
            isLoadingWaveform = false
        }.onFailure { err ->
            loadError = "ویو فارم پڑھنے میں مسئلہ: ${err.message ?: "نامعلوم خرابی"}"
            isLoadingWaveform = false
        }
    }

    // Drive smooth playhead & multi-segment jumping during playback
    LaunchedEffect(isPlaying, timeline) {
        if (!isPlaying) return@LaunchedEffect
        var lastTickMs = System.currentTimeMillis()
        while (isPlaying) {
            delay(40L)
            val now = System.currentTimeMillis()
            val dt = (now - lastTickMs).coerceIn(0L, 120L)
            lastTickMs = now

            val mp = mediaPlayer ?: run {
                isPlaying = false
                break
            }
            val safeSpeed = if (timeline.speed.isFinite()) timeline.speed.coerceIn(0.5f, 2.0f) else 1f
            val nextPlayhead = playheadMs + (dt * safeSpeed).toLong()
            val total = timeline.rawDurationMs
            if (nextPlayhead >= total) {
                playheadMs = 0L
                stopPlayback()
                runCatching { mp.seekTo(0) }
                break
            }
            playheadMs = nextPlayhead
            val pt = AudioTimelineOps.mapTimelineMsToSource(timeline, nextPlayhead) ?: continue
            val seg = pt.segment
            val offsetInSeg = (nextPlayhead - pt.timelineSegStartMs).coerceAtLeast(0L)
            val remInSeg = (seg.durationMs - offsetInSeg).coerceAtLeast(0L)
            var fadeGain = 1f
            if (seg.fadeInMs > 0L && offsetInSeg < seg.fadeInMs) {
                fadeGain *= (offsetInSeg.toFloat() / seg.fadeInMs.toFloat()).coerceIn(0f, 1f)
            }
            if (seg.fadeOutMs > 0L && remInSeg < seg.fadeOutMs) {
                fadeGain *= (remInSeg.toFloat() / seg.fadeOutMs.toFloat()).coerceIn(0f, 1f)
            }
            if (pt.segmentIndex != currentSegmentIdx) {
                currentSegmentIdx = pt.segmentIndex
                runCatching { mp.seekTo(pt.sourcePosMs.toInt()) }
            }
            applyAudioFxToPlayer(mp, seg.muted, fadeGain)
            if (!mp.isPlaying) {
                runCatching { mp.start() }
            }
        }
    }

    // Re-compute rendered waveform peaks instantaneously whenever timeline changes
    val renderedPeaks = remember(timeline, sourcePeaks) {
        AudioTimelineOps.renderWaveformPeaks(timeline, sourcePeaks, barCount = 160)
    }

    // Clean up player when leaving screen
    DisposableEffect(Unit) {
        onDispose {
            releasePlayer()
        }
    }

    BackHandler {
        releasePlayer()
        if (exportState is EditorExportState.Running) {
            onCancelExport()
        }
        onBack()
    }

    // Tool availability rules (zero silent buttons: disabled reason is ALWAYS shown when tapped)
    val totalRawMs = timeline.rawDurationMs
    val selDurationMs = (selEndMs - selStartMs).coerceAtLeast(0L)
    val hasValidSelection = selDurationMs >= 100L
    val isWholeSelected = selStartMs <= 50L && selEndMs >= totalRawMs - 50L
    val hasPlayheadLeft = playheadMs >= 100L && totalRawMs - playheadMs >= 200L
    val hasPlayheadRight = playheadMs >= 200L && totalRawMs - playheadMs >= 100L
    val canSplitHere = playheadMs >= 300L && totalRawMs - playheadMs >= 300L

    fun toolDisabledReason(tool: AudioEditorTool): String? = when (tool) {
        AudioEditorTool.KEEP_SELECTION -> when {
            !hasValidSelection -> "Keep Selection: پہلے ویو فارم ہینڈلز سے کم از کم 0.1 سیکنڈ منتخب کریں۔"
            isWholeSelected -> "Keep Selection: پورا آڈیو پہلے سے منتخب ہے؛ ہینڈلز اندر کھینچیں۔"
            else -> null
        }
        AudioEditorTool.CUT_MIDDLE -> when {
            !hasValidSelection -> "Cut Middle: کاٹنے کے لیے کم از کم 0.1 سیکنڈ منتخب کریں۔"
            isWholeSelected -> "Cut Middle: پورا آڈیو نہیں کاٹ سکتے؛ ہینڈلز سے درمیانی حصہ منتخب کریں۔"
            else -> null
        }
        AudioEditorTool.DELETE_START -> if (!hasPlayheadLeft) {
            "Delete Start: ویو فارم پر ٹیپ کر کے پلے ہیڈ کو 00:00 سے آگے رکھیں۔"
        } else null
        AudioEditorTool.DELETE_END -> if (!hasPlayheadRight) {
            "Delete End: ویو فارم پر ٹیپ کر کے پلے ہیڈ کو آخر سے پہلے رکھیں۔"
        } else null
        AudioEditorTool.SPLIT -> if (!canSplitHere) {
            "Split at Playhead: پلے ہیڈ کو شروع اور آخر سے کم از کم 0.3 سیکنڈ دور رکھیں۔"
        } else null
        AudioEditorTool.FADE -> if (!hasValidSelection) {
            "Fade In / Out: کم از کم 0.1 سیکنڈ منتخب کریں۔"
        } else null
        AudioEditorTool.VOLUME -> if (totalRawMs < 50L) "Volume: آڈیو خالی ہے۔" else null
        AudioEditorTool.SPEED -> if (totalRawMs < 50L) "Speed: آڈیو خالی ہے۔" else null
        AudioEditorTool.REVERSE -> if (!hasValidSelection) {
            "Reverse: الٹنے کے لیے کم از کم 0.1 سیکنڈ منتخب کریں۔"
        } else null
        AudioEditorTool.NORMALIZE -> if (totalRawMs < 50L) "Normalize: آڈیو خالی ہے۔" else null
        AudioEditorTool.MUTE -> if (!hasValidSelection) {
            "Mute Selection: خاموش کرنے کے لیے کم از کم 0.1 سیکنڈ منتخب کریں۔"
        } else null
        AudioEditorTool.EXTRACT_CLIP -> if (!hasValidSelection) {
            "Extract Clip: الگ فائل بنانے کے لیے کم از کم 0.1 سیکنڈ منتخب کریں۔"
        } else null
    }

    fun handleToolClick(tool: AudioEditorTool) {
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
            AudioEditorTool.KEEP_SELECTION -> {
                val oldStart = selStartMs
                val oldEnd = selEndMs
                val updated = AudioTimelineOps.keepSelection(timeline, oldStart, oldEnd) ?: return
                pushUndo()
                stopPlayback()
                timeline = updated
                selStartMs = 0L
                selEndMs = updated.rawDurationMs
                playheadMs = 0L
                resultMessage = "${formatDuration(oldStart)} سے ${formatDuration(oldEnd)} رکھا گیا"
                activeToolPanel = null
            }
            AudioEditorTool.CUT_MIDDLE -> {
                val oldStart = selStartMs
                val oldEnd = selEndMs
                val updated = AudioTimelineOps.cutMiddle(timeline, oldStart, oldEnd) ?: return
                pushUndo()
                stopPlayback()
                timeline = updated
                selStartMs = 0L
                selEndMs = updated.rawDurationMs
                playheadMs = oldStart.coerceIn(0L, updated.rawDurationMs)
                resultMessage = "درمیانی حصہ (${formatDuration(oldStart)} سے ${formatDuration(oldEnd)}) ہٹا دیا گیا"
                activeToolPanel = null
            }
            AudioEditorTool.DELETE_START -> {
                val cut = playheadMs
                val updated = AudioTimelineOps.deleteStart(timeline, cut) ?: return
                pushUndo()
                stopPlayback()
                timeline = updated
                selStartMs = 0L
                selEndMs = updated.rawDurationMs
                playheadMs = 0L
                resultMessage = "00:00 سے ${formatDuration(cut)} تک کا حصہ ہٹایا گیا"
                activeToolPanel = null
            }
            AudioEditorTool.DELETE_END -> {
                val cut = playheadMs
                val oldTotal = timeline.rawDurationMs
                val updated = AudioTimelineOps.deleteEnd(timeline, cut) ?: return
                pushUndo()
                stopPlayback()
                timeline = updated
                selStartMs = 0L
                selEndMs = updated.rawDurationMs
                playheadMs = updated.rawDurationMs
                resultMessage = "${formatDuration(cut)} سے ${formatDuration(oldTotal)} تک کا حصہ ہٹایا گیا"
                activeToolPanel = null
            }
            AudioEditorTool.SPLIT -> {
                pushUndo()
                val alreadyHere = timeline.splitTimelineMs?.let { abs(it - playheadMs) < 120L } == true
                if (alreadyHere) {
                    timeline = timeline.copy(splitTimelineMs = null)
                    resultMessage = "Split نشان ہٹا دیا گیا"
                } else {
                    timeline = timeline.copy(splitTimelineMs = playheadMs)
                    resultMessage = "Split نشان ${formatDuration(playheadMs)} پر لگا — Save پر 2 فائلیں بنیں گی"
                }
                activeToolPanel = null
            }
            AudioEditorTool.FADE -> {
                activeToolPanel = if (activeToolPanel == AudioEditorTool.FADE) null else AudioEditorTool.FADE
                resultMessage = "Fade سلائیڈر سے شروع یا آخر کی آواز دھیرے کریں"
            }
            AudioEditorTool.VOLUME -> {
                activeToolPanel = if (activeToolPanel == AudioEditorTool.VOLUME) null else AudioEditorTool.VOLUME
                resultMessage = "Volume سلائیڈر سے 0% سے 200% تک آواز بدلیں"
            }
            AudioEditorTool.SPEED -> {
                activeToolPanel = if (activeToolPanel == AudioEditorTool.SPEED) null else AudioEditorTool.SPEED
                resultMessage = "Speed سلائیڈر سے رفتار 0.5× سے 2.0× تک بدلیں (پِچ نہیں بدلے گی)"
            }
            AudioEditorTool.REVERSE -> {
                val updated = AudioTimelineOps.reverseSelection(timeline, selStartMs, selEndMs) ?: return
                pushUndo()
                timeline = updated
                resultMessage = "${formatDuration(selStartMs)} سے ${formatDuration(selEndMs)} الٹ دیا گیا (پیش نظارہ سیدھا، Save میں الٹ)"
                activeToolPanel = null
            }
            AudioEditorTool.NORMALIZE -> {
                pushUndo()
                val next = !timeline.normalize
                timeline = timeline.copy(normalize = next)
                resultMessage = if (next) "آواز کو متوازن (Normalize) کیا گیا" else "Normalize بند کیا گیا"
                activeToolPanel = null
            }
            AudioEditorTool.MUTE -> {
                val res = AudioTimelineOps.toggleMuteSelection(timeline, selStartMs, selEndMs) ?: return
                pushUndo()
                timeline = res.first
                resultMessage = if (res.second) {
                    "${formatDuration(selStartMs)} سے ${formatDuration(selEndMs)} خاموش کیا گیا"
                } else {
                    "${formatDuration(selStartMs)} سے ${formatDuration(selEndMs)} کی آواز بحال کی گئی"
                }
                activeToolPanel = null
            }
            AudioEditorTool.EXTRACT_CLIP -> {
                stopPlayback()
                saveDialogExtractOnly = true
                showSaveDialog = true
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
                        releasePlayer()
                        onBack()
                    },
                    modifier = Modifier.testTag("audio_editor_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "واپس",
                    )
                }

                Text(
                    text = sourceTrack.title,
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
                            stopPlayback()
                            applySnapshot(prev)
                            resultMessage = "پچھلی تبدیلی واپس کی گئی (Undo)"
                            resultIsError = false
                        }
                    },
                    enabled = undoStack.isNotEmpty(),
                    modifier = Modifier.testTag("audio_editor_undo_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Undo,
                        contentDescription = "Undo",
                    )
                }

                IconButton(
                    onClick = {
                        if (redoStack.isNotEmpty()) {
                            undoStack.add(snapshot())
                            val next = redoStack.removeAt(redoStack.lastIndex)
                            stopPlayback()
                            applySnapshot(next)
                            resultMessage = "تبدیلی دوبارہ لاگو کی گئی (Redo)"
                            resultIsError = false
                        }
                    },
                    enabled = redoStack.isNotEmpty(),
                    modifier = Modifier.testTag("audio_editor_redo_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Redo,
                        contentDescription = "Redo",
                    )
                }

                Button(
                    onClick = {
                        stopPlayback()
                        saveDialogExtractOnly = false
                        showSaveDialog = true
                    },
                    enabled = totalRawMs >= 100L && exportState !is EditorExportState.Running,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .padding(start = 2.dp, end = 4.dp)
                        .testTag("audio_editor_save_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Save,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Save", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                }
            }

            HorizontalDivider(color = colorScheme.outlineVariant.copy(alpha = 0.5f))

            // 2. WAVEFORM (full width, generous space, two draggable handles, straight playhead)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                AudioWaveformEditorBox(
                    peaks = renderedPeaks,
                    timeline = timeline,
                    selStartMs = selStartMs,
                    selEndMs = selEndMs,
                    playheadMs = playheadMs,
                    isLoading = isLoadingWaveform,
                    loadProgress = loadProgress,
                    loadError = loadError,
                    onRetryLoad = { loadAttempt += 1 },
                    onSeekPlayhead = { target ->
                        seekPlayerToTimelineMs(target)
                    },
                    onSelectionDragStart = {
                        pendingDragSnapshot = snapshot()
                    },
                    onSelectionChange = { newStart, newEnd ->
                        selStartMs = newStart
                        selEndMs = newEnd
                    },
                    onSelectionDragEnd = {
                        pendingDragSnapshot?.let { prev ->
                            if (prev.selStartMs != selStartMs || prev.selEndMs != selEndMs) {
                                pushUndo(prev)
                            }
                        }
                        pendingDragSnapshot = null
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }

            // 3. TIME ROW: Start, End, Duration always visible
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                shape = RoundedCornerShape(14.dp),
                color = colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = 0.5f)),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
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
                            text = "کل ${formatDuration(timeline.effectiveDurationMs)}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = colorScheme.primary,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            // 4. PLAY BAR: Play/Pause + live playhead readout + Reset when edited
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                FilledIconButton(
                    onClick = {
                        if (isPlaying) {
                            stopPlayback()
                        } else {
                            ensurePlayerPreparedAndPlay()
                        }
                    },
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = colorScheme.primary,
                        contentColor = colorScheme.onPrimary,
                    ),
                    modifier = Modifier
                        .size(52.dp)
                        .testTag("audio_editor_play_pause_button"),
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "روکیں" else "چلائیں",
                        modifier = Modifier.size(28.dp),
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    val safeSpeed = if (timeline.speed.isFinite()) timeline.speed.coerceIn(0.5f, 2.0f) else 1f
                    val shownPlayhead = (playheadMs / safeSpeed).toLong()
                    Text(
                        text = "${formatDuration(shownPlayhead)} / ${formatDuration(timeline.effectiveDurationMs)}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.onBackground,
                    )
                    Text(
                        text = "ویو فارم پر کہیں بھی ٹیپ کر کے پلے ہیڈ لے جائیں",
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (timeline.hasEdits) {
                    TextButton(
                        onClick = {
                            pushUndo()
                            stopPlayback()
                            val reset = AudioTimelineState.initial(timeline.sourceDurationMs)
                            timeline = reset
                            selStartMs = 0L
                            selEndMs = reset.rawDurationMs
                            playheadMs = 0L
                            fadeInMs = 0L
                            fadeOutMs = 0L
                            activeToolPanel = null
                            resultMessage = "سب تبدیلیاں ہٹا کر پہلی حالت میں لایا گیا (Reset)"
                            resultIsError = false
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("audio_editor_reset_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RestartAlt,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Reset", fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            // 5. RESULT BAR (نتیجہ کی پٹی) + Tool description line
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .testTag("audio_editor_result_bar"),
                shape = RoundedCornerShape(14.dp),
                color = if (resultIsError) {
                    colorScheme.errorContainer.copy(alpha = 0.78f)
                } else {
                    colorScheme.surfaceContainerHigh
                },
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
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

            // Export status bar (Running / Success / Error / Cancelled)
            AudioExportStatusBar(
                exportState = exportState,
                onCancel = onCancelExport,
                onPlayOutput = { out ->
                    releasePlayer()
                    onPlayOutput(out)
                },
                onDismiss = onResetExportState,
            )

            // Compact inline controls ONLY for Fade, Volume, Speed
            AnimatedVisibility(visible = activeToolPanel != null) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, colorScheme.primary.copy(alpha = 0.35f)),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        when (activeToolPanel) {
                            AudioEditorTool.FADE -> {
                                val maxFadeMs = (selDurationMs / 2L).coerceIn(500L, 5000L)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text("Fade In", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                    Text("${String.format("%.1f", fadeInMs / 1000f)}s", color = colorScheme.primary, fontWeight = FontWeight.Bold)
                                }
                                Slider(
                                    value = fadeInMs.coerceIn(0L, maxFadeMs).toFloat(),
                                    onValueChange = { v ->
                                        if (pendingSliderSnapshot == null) pendingSliderSnapshot = snapshot()
                                        fadeInMs = v.toLong()
                                        AudioTimelineOps.applyFadeToSelection(
                                            timeline,
                                            selStartMs,
                                            selEndMs,
                                            fadeInMs,
                                            fadeOutMs,
                                        )?.let { timeline = it }
                                    },
                                    onValueChangeFinished = {
                                        pendingSliderSnapshot?.let { pushUndo(it) }
                                        pendingSliderSnapshot = null
                                        resultMessage = "Fade In ${String.format("%.1f", fadeInMs / 1000f)}s اور Fade Out ${String.format("%.1f", fadeOutMs / 1000f)}s لاگو ہوا"
                                        resultIsError = false
                                    },
                                    valueRange = 0f..maxFadeMs.toFloat(),
                                    modifier = Modifier.testTag("slider_fade_in"),
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text("Fade Out", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                    Text("${String.format("%.1f", fadeOutMs / 1000f)}s", color = colorScheme.primary, fontWeight = FontWeight.Bold)
                                }
                                Slider(
                                    value = fadeOutMs.coerceIn(0L, maxFadeMs).toFloat(),
                                    onValueChange = { v ->
                                        if (pendingSliderSnapshot == null) pendingSliderSnapshot = snapshot()
                                        fadeOutMs = v.toLong()
                                        AudioTimelineOps.applyFadeToSelection(
                                            timeline,
                                            selStartMs,
                                            selEndMs,
                                            fadeInMs,
                                            fadeOutMs,
                                        )?.let { timeline = it }
                                    },
                                    onValueChangeFinished = {
                                        pendingSliderSnapshot?.let { pushUndo(it) }
                                        pendingSliderSnapshot = null
                                        resultMessage = "Fade In ${String.format("%.1f", fadeInMs / 1000f)}s اور Fade Out ${String.format("%.1f", fadeOutMs / 1000f)}s لاگو ہوا"
                                        resultIsError = false
                                    },
                                    valueRange = 0f..maxFadeMs.toFloat(),
                                    modifier = Modifier.testTag("slider_fade_out"),
                                )
                            }
                            AudioEditorTool.VOLUME -> {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text("Volume (آواز)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                    Text("${timeline.volumePercent}%", color = colorScheme.primary, fontWeight = FontWeight.Bold)
                                }
                                Slider(
                                    value = timeline.volumePercent.toFloat(),
                                    onValueChange = { v ->
                                        if (pendingSliderSnapshot == null) pendingSliderSnapshot = snapshot()
                                        timeline = timeline.copy(volumePercent = v.roundToInt().coerceIn(0, 200))
                                        mediaPlayer?.let { mp -> applyAudioFxToPlayer(mp, false, 1f) }
                                    },
                                    onValueChangeFinished = {
                                        pendingSliderSnapshot?.let { pushUndo(it) }
                                        pendingSliderSnapshot = null
                                        resultMessage = "آواز ${timeline.volumePercent}% پر سیٹ کی گئی"
                                        resultIsError = false
                                    },
                                    valueRange = 0f..200f,
                                    modifier = Modifier.testTag("slider_volume"),
                                )
                                if (timeline.volumePercent > 100 && boostSupported == false) {
                                    Text(
                                        text = "اس آلے پر 100% سے اوپر کا لائیو بوسٹ دستیاب نہیں، لیکن Save فائل میں مکمل لاگو ہوگا۔",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colorScheme.error,
                                    )
                                }
                            }
                            AudioEditorTool.SPEED -> {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text("Speed (پِچ محفوظ)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = "${String.format("%.2f", timeline.speed)}× • دورانیہ ${formatDuration(timeline.effectiveDurationMs)}",
                                        color = colorScheme.primary,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                Slider(
                                    value = timeline.speed.coerceIn(0.5f, 2.0f),
                                    onValueChange = { v ->
                                        if (pendingSliderSnapshot == null) pendingSliderSnapshot = snapshot()
                                        val snapped = (v * 20f).roundToInt() / 20f
                                        timeline = timeline.copy(speed = snapped.coerceIn(0.5f, 2.0f))
                                        mediaPlayer?.let { mp -> applyAudioFxToPlayer(mp, false, 1f) }
                                    },
                                    onValueChangeFinished = {
                                        pendingSliderSnapshot?.let { pushUndo(it) }
                                        pendingSliderSnapshot = null
                                        resultMessage = "رفتار ${String.format("%.2f", timeline.speed)}× (نیا دورانیہ ${formatDuration(timeline.effectiveDurationMs)})"
                                        resultIsError = false
                                    },
                                    valueRange = 0.5f..2.0f,
                                    modifier = Modifier.testTag("slider_speed"),
                                )
                            }
                            else -> Unit
                        }
                    }
                }
            }

            Spacer(Modifier.height(6.dp))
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
                AudioEditorTool.entries.forEach { tool ->
                    val enabled = toolDisabledReason(tool) == null
                    val selected = when (tool) {
                        AudioEditorTool.FADE -> activeToolPanel == AudioEditorTool.FADE
                        AudioEditorTool.VOLUME -> activeToolPanel == AudioEditorTool.VOLUME || timeline.volumePercent != 100
                        AudioEditorTool.SPEED -> activeToolPanel == AudioEditorTool.SPEED || abs(timeline.speed - 1f) >= 0.01f
                        AudioEditorTool.NORMALIZE -> timeline.normalize
                        AudioEditorTool.SPLIT -> timeline.splitTimelineMs != null
                        else -> false
                    }
                    AudioToolChip(
                        label = tool.label,
                        icon = tool.icon,
                        selected = selected,
                        enabled = enabled,
                        testTag = tool.testTag,
                        onClick = { handleToolClick(tool) },
                    )
                }
            }
        }
    }

    // Save Dialog (also reused by Extract Clip)
    if (showSaveDialog) {
        val exportTimeline = remember(saveDialogExtractOnly, timeline, selStartMs, selEndMs) {
            if (saveDialogExtractOnly) {
                AudioTimelineOps.keepSelection(timeline, selStartMs, selEndMs) ?: timeline
            } else {
                timeline
            }
        }
        val splitMark = exportTimeline.splitTimelineMs
        val willSplit = !saveDialogExtractOnly &&
            splitMark != null &&
            splitMark in 300L..(exportTimeline.rawDurationMs - 300L)
        val suggestedName = if (saveDialogExtractOnly) "${baseTitle}_clip" else "${baseTitle}_edited"

        AudioSaveDialog(
            initialFileName = suggestedName,
            isExtractClip = saveDialogExtractOnly,
            willSplitTwoFiles = willSplit,
            exportRawDurationMs = exportTimeline.rawDurationMs,
            onDismiss = { showSaveDialog = false },
            onConfirmSave = { chosenName, format ->
                showSaveDialog = false
                val label = when {
                    saveDialogExtractOnly -> "کلپ محفوظ ہو رہا ہے"
                    willSplit -> "2 فائلیں محفوظ ہو رہی ہیں"
                    else -> "آڈیو محفوظ ہو رہا ہے"
                }
                onRunExport(label) { onProgress ->
                    AudioEditorEngine.exportTimeline(
                        context = context,
                        sourceUri = sourceUri,
                        timeline = exportTimeline,
                        customFileName = chosenName,
                        format = format,
                        isExtractClip = saveDialogExtractOnly,
                        onProgress = onProgress,
                    )
                }
            },
        )
    }
}
