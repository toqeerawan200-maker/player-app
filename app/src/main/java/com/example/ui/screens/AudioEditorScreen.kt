package com.example.ui.screens

import android.media.MediaPlayer
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.CallSplit
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RingVolume
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.data.model.MediaItemData
import com.example.editor.AudioEditList
import com.example.editor.AudioEditorEngine
import com.example.editor.AudioEqParams
import com.example.editor.AudioEqPreset
import com.example.editor.AudioOutputFormat
import com.example.editor.AudioTimeRange
import com.example.editor.EditorExportState
import com.example.editor.ExportOutput
import com.example.editor.RingtoneTarget
import com.example.ui.components.formatDuration
import com.example.ui.util.finiteOr
import com.example.ui.util.safeFraction
import com.example.ui.util.safeRoundToInt
import com.example.ui.util.safeRoundToLong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs

private enum class AudioEditorTab(val label: String) {
    EDIT("Edit"),
    EFFECTS("Effects"),
    EQ_TEMPO("EQ & Tempo"),
    EXPORT("Merge & Export"),
}

@Composable
fun AudioEditorScreen(
    initialTracks: List<MediaItemData>,
    allLibraryAudio: List<MediaItemData>,
    exportState: EditorExportState,
    onRunExport: (label: String, block: suspend (onProgress: (Float) -> Unit) -> Result<ExportOutput>) -> Unit,
    onCancelExport: () -> Unit,
    onResetExportState: () -> Unit,
    onPlayOutput: (ExportOutput) -> Unit,
    onAssignRingtoneOutput: (ExportOutput, RingtoneTarget) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val primary = initialTracks.firstOrNull() ?: run {
        LaunchedEffect(Unit) { onBack() }
        return
    }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var activeTab by rememberSaveable { mutableStateOf(AudioEditorTab.EDIT) }
    var isDecoding by remember(primary.uri) { mutableStateOf(true) }
    var decodeProgress by remember(primary.uri) { mutableFloatStateOf(0f) }
    var decodeJob by remember(primary.uri) { mutableStateOf<Job?>(null) }
    var loadError by remember(primary.uri) { mutableStateOf<String?>(null) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var retryTick by remember { mutableLongStateOf(0L) }

    // Memory-safe peaks only (a few KB even for 2-hour audio files)
    var peaks by remember(primary.uri) { mutableStateOf<List<Float>>(emptyList()) }
    var sourceDurationMs by remember(primary.uri) { mutableLongStateOf(primary.durationMs.coerceAtLeast(0L)) }

    // Non-destructive edit list + tiny undo/redo stacks (zero PCM retained in RAM!)
    var editList by remember(primary.uri) {
        mutableStateOf(
            AudioEditList(
                sourceDurationMs = primary.durationMs.coerceAtLeast(0L),
                trimStartMs = 0L,
                trimEndMs = primary.durationMs.coerceAtLeast(0L),
            ),
        )
    }
    val undoStack = remember(primary.uri) { mutableStateListOf<AudioEditList>() }
    val redoStack = remember(primary.uri) { mutableStateListOf<AudioEditList>() }

    // Selection & zoom state
    var selStartMs by remember(primary.uri) { mutableLongStateOf(0L) }
    var selEndMs by remember(primary.uri) { mutableLongStateOf(primary.durationMs.coerceAtLeast(0L)) }
    var zoomFactor by remember { mutableFloatStateOf(1f) }
    var playheadMs by remember { mutableLongStateOf(0L) }

    // Effects UI draft state
    var fadeInMs by remember { mutableLongStateOf(800L) }
    var fadeOutMs by remember { mutableLongStateOf(1200L) }
    var gainPercent by remember { mutableFloatStateOf(100f) }

    // EQ & Tempo UI draft state
    var eqBassDb by remember { mutableFloatStateOf(0f) }
    var eqMidDb by remember { mutableFloatStateOf(0f) }
    var eqTrebleDb by remember { mutableFloatStateOf(0f) }
    var speed by remember { mutableFloatStateOf(1f) }
    var pitch by remember { mutableFloatStateOf(1f) }

    // Export settings
    var outputFormat by remember { mutableStateOf(AudioOutputFormat.M4A_AAC) }
    var showMergePicker by remember { mutableStateOf(false) }

    // Lightweight streaming MediaPlayer preview (zero temp WAV files!)
    var previewPlayer by remember { mutableStateOf<MediaPlayer?>(null) }
    var isPreviewPlaying by remember { mutableStateOf(false) }

    fun stopPreview() {
        runCatching { previewPlayer?.stop() }
        runCatching { previewPlayer?.release() }
        previewPlayer = null
        isPreviewPlaying = false
    }

    fun cancelDecodeAndExit() {
        runCatching { decodeJob?.cancel() }
        decodeJob = null
        stopPreview()
        if (exportState is EditorExportState.Running) {
            onCancelExport()
        }
        onResetExportState()
        onBack()
    }

    fun pushEdit(next: AudioEditList, label: String) {
        undoStack.add(editList)
        if (undoStack.size > 32) undoStack.removeAt(0)
        redoStack.clear()
        editList = next
        statusMessage = label
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { decodeJob?.cancel() }
            stopPreview()
        }
    }

    BackHandler { cancelDecodeAndExit() }

    // Streaming disk-cached waveform extraction — never holds full PCM in memory
    LaunchedEffect(primary.uri, retryTick) {
        decodeJob?.cancel()
        isDecoding = true
        decodeProgress = 0f
        loadError = null
        peaks = emptyList()

        val job = launch {
            try {
                val parsedUri = runCatching { Uri.parse(primary.uri) }.getOrNull()
                    ?: throw IllegalArgumentException("Invalid audio file URI.")
                val res = AudioEditorEngine.decodeWaveformPeaksStreaming(
                    context = context,
                    sourceUri = parsedUri,
                    knownDurationMs = primary.durationMs.coerceAtLeast(0L),
                    barCount = 240,
                    onProgress = { p -> decodeProgress = p.finiteOr(0f).coerceIn(0f, 1f) },
                    onPartialPeaks = { partial ->
                        if (partial.isNotEmpty()) peaks = partial
                    },
                )
                res.onSuccess { result ->
                    val dur = result.durationMs.coerceAtLeast(0L)
                    sourceDurationMs = dur
                    peaks = result.peaks
                    editList = AudioEditList(
                        sourceDurationMs = dur,
                        trimStartMs = 0L,
                        trimEndMs = dur,
                    )
                    selStartMs = 0L
                    selEndMs = dur
                    playheadMs = 0L
                    decodeProgress = 1f
                    isDecoding = false
                    if (dur <= 0L) {
                        statusMessage = "Duration unavailable — timeline locked"
                    } else if (result.fromCache) {
                        statusMessage = "Loaded cached waveform"
                    }
                }.onFailure { err ->
                    if (err is CancellationException) throw err
                    loadError = err.localizedMessage?.takeIf { it.isNotBlank() }
                        ?: "Unsupported or corrupt audio file."
                    isDecoding = false
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                loadError = t.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "Could not open audio file safely."
                isDecoding = false
            }
        }
        decodeJob = job
    }

    // Preview playhead poll only while playing
    LaunchedEffect(isPreviewPlaying, selStartMs, selEndMs) {
        while (isActive && isPreviewPlaying) {
            val mp = previewPlayer ?: break
            val cur = runCatching { mp.currentPosition.toLong() }.getOrDefault(0L)
            playheadMs = cur.coerceIn(0L, sourceDurationMs.coerceAtLeast(0L))
            if (selEndMs > selStartMs + 100L && cur >= selEndMs) {
                stopPreview()
                playheadMs = selStartMs
                break
            }
            delay(80L)
        }
    }

    fun togglePlaySelection() {
        if (isDecoding || sourceDurationMs <= 0L) return
        if (isPreviewPlaying) {
            stopPreview()
            return
        }
        runCatching {
            stopPreview()
            val mp = MediaPlayer().apply {
                setDataSource(context, Uri.parse(primary.uri))
                setOnCompletionListener {
                    isPreviewPlaying = false
                    playheadMs = selStartMs
                }
                setOnErrorListener { _, _, _ ->
                    isPreviewPlaying = false
                    statusMessage = "Preview playback error"
                    true
                }
                prepare()
                val startTarget = selStartMs.coerceIn(0L, sourceDurationMs).toInt()
                seekTo(startTarget)
                start()
            }
            previewPlayer = mp
            playheadMs = selStartMs
            isPreviewPlaying = true
        }.onFailure { err ->
            stopPreview()
            statusMessage = err.localizedMessage ?: "Preview failed"
        }
    }

    val isRunning = exportState is EditorExportState.Running
    val safeDurMs = sourceDurationMs.coerceAtLeast(0L)
    val editingEnabled = !isDecoding && loadError == null && safeDurMs > 0L && !isRunning
    val displayDecodePct = (decodeProgress.finiteOr(0f).coerceIn(0f, 1f) * 100f).safeRoundToInt(0)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .displayCutoutPadding()
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        // Header bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = { cancelDecodeAndExit() },
                modifier = Modifier.testTag("audio_editor_back_btn"),
            ) {
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onBackground,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Audio Editor",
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
            IconButton(
                onClick = {
                    val prev = undoStack.removeLastOrNull() ?: return@IconButton
                    redoStack.add(editList)
                    editList = prev
                    selStartMs = prev.trimStartMs.coerceIn(0L, safeDurMs)
                    selEndMs = prev.trimEndMs.coerceIn(selStartMs, safeDurMs)
                    statusMessage = "Undone"
                },
                enabled = editingEnabled && undoStack.isNotEmpty(),
            ) {
                Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo")
            }
            IconButton(
                onClick = {
                    val next = redoStack.removeLastOrNull() ?: return@IconButton
                    undoStack.add(editList)
                    editList = next
                    selStartMs = next.trimStartMs.coerceIn(0L, safeDurMs)
                    selEndMs = next.trimEndMs.coerceIn(selStartMs, safeDurMs)
                    statusMessage = "Redone"
                },
                enabled = editingEnabled && redoStack.isNotEmpty(),
            ) {
                Icon(Icons.AutoMirrored.Rounded.Redo, contentDescription = "Redo")
            }
            Button(
                onClick = {
                    val snapshot = editList
                    onRunExport("Exporting Audio") { onProgress ->
                        AudioEditorEngine.exportEditList(
                            context = context,
                            sourceUri = Uri.parse(primary.uri),
                            baseTitle = primary.title,
                            editList = snapshot,
                            format = outputFormat,
                            onProgress = onProgress,
                        )
                    }
                },
                enabled = editingEnabled,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("audio_editor_export_btn"),
            ) {
                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Save", fontWeight = FontWeight.Bold)
            }
        }

        // Waveform panel: STRICTLY progress state while decoding (NO handles, NO selection, NO zoom)
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            contentColor = MaterialTheme.colorScheme.onSurface,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .height(176.dp),
        ) {
            when {
                isDecoding -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 24.dp, vertical = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            text = "Decoding waveform… $displayDecodePct%",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(Modifier.height(12.dp))
                        LinearProgressIndicator(
                            progress = { decodeProgress.finiteOr(0f).coerceIn(0f, 1f) },
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp)),
                        )
                        Spacer(Modifier.height(12.dp))
                        TextButton(
                            onClick = { cancelDecodeAndExit() },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Cancel", fontWeight = FontWeight.Bold)
                        }
                    }
                }
                loadError != null -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(28.dp),
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = loadError ?: "Unable to open audio",
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { retryTick++ },
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Icon(Icons.Rounded.Refresh, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Retry", fontWeight = FontWeight.Bold)
                            }
                            TextButton(
                                onClick = { cancelDecodeAndExit() },
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Text("Back to List", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                peaks.isEmpty() || safeDurMs <= 0L -> {
                    Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = "No audio waveform data available for this file.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
                else -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        WaveformCanvasTimeline(
                            peaks = peaks,
                            durationMs = safeDurMs,
                            selStartMs = selStartMs.coerceIn(0L, safeDurMs),
                            selEndMs = selEndMs.coerceIn(selStartMs.coerceIn(0L, safeDurMs), safeDurMs),
                            deletedRanges = editList.deletedRanges,
                            silencedRanges = editList.silencedRanges,
                            playheadMs = playheadMs.coerceIn(0L, safeDurMs),
                            zoomFactor = zoomFactor,
                            onSelStartChange = {
                                val maxStart = (selEndMs - 100L).coerceAtLeast(0L)
                                selStartMs = it.coerceIn(0L, maxStart)
                            },
                            onSelEndChange = {
                                val minEnd = (selStartMs + 100L).coerceAtMost(safeDurMs)
                                selEndMs = it.coerceIn(minEnd, safeDurMs)
                            },
                            onTapPosition = { playheadMs = it.coerceIn(0L, safeDurMs) },
                            modifier = Modifier.weight(1f),
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${formatDuration(selStartMs)} – ${formatDuration(selEndMs)}  (${formatDuration((selEndMs - selStartMs).coerceAtLeast(0L))})",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(
                                onClick = { zoomFactor = (zoomFactor - 1f).coerceAtLeast(1f) },
                                enabled = zoomFactor > 1f,
                            ) {
                                Icon(Icons.Rounded.ZoomOut, contentDescription = "Zoom out")
                            }
                            Text(
                                text = "${zoomFactor.safeRoundToInt(1)}×",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            IconButton(
                                onClick = { zoomFactor = (zoomFactor + 1f).coerceAtMost(12f) },
                                enabled = zoomFactor < 12f,
                            ) {
                                Icon(Icons.Rounded.ZoomIn, contentDescription = "Zoom in")
                            }
                        }
                    }
                }
            }
        }

        // Transport bar (Play Selection + non-destructive edit summary)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Button(
                onClick = { togglePlaySelection() },
                enabled = editingEnabled,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("audio_editor_preview_btn"),
            ) {
                Icon(
                    imageVector = if (isPreviewPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(if (isPreviewPlaying) "Stop" else "Play Selection", fontWeight = FontWeight.Bold)
            }
            Text(
                text = when {
                    isDecoding -> "Analyzing audio ($displayDecodePct%)"
                    statusMessage != null -> statusMessage!!
                    editList.hasEdits -> "Edited: ${formatDuration(editList.effectiveDurationMs)}"
                    else -> "Total: ${formatDuration(safeDurMs)}"
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (editList.hasEdits && !isDecoding) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }

        // Category tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AudioEditorTab.entries.forEach { tab ->
                FilterChip(
                    selected = activeTab == tab,
                    onClick = { activeTab = tab },
                    enabled = editingEnabled,
                    label = { Text(tab.label, fontWeight = FontWeight.Bold) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("audio_editor_tab_${tab.name.lowercase()}"),
                )
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

        // Tab content (all actions operate on lightweight non-destructive AudioEditList)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            when (activeTab) {
                AudioEditorTab.EDIT -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        ToolActionButton(Icons.Rounded.Crop, "Trim", Modifier.weight(1f), enabled = editingEnabled) {
                            pushEdit(
                                editList.copy(
                                    trimStartMs = selStartMs.coerceIn(0L, safeDurMs),
                                    trimEndMs = selEndMs.coerceIn((selStartMs + 100L).coerceAtMost(safeDurMs), safeDurMs),
                                ),
                                "Trim range updated",
                            )
                        }
                        ToolActionButton(Icons.Rounded.Delete, "Cut Range", Modifier.weight(1f), enabled = editingEnabled && selEndMs > selStartMs + 100L) {
                            pushEdit(
                                editList.copy(
                                    deletedRanges = editList.deletedRanges + AudioTimeRange(selStartMs, selEndMs),
                                ),
                                "Marked range for removal",
                            )
                        }
                        ToolActionButton(Icons.Rounded.VolumeOff, "Silence", Modifier.weight(1f), enabled = editingEnabled && selEndMs > selStartMs + 100L) {
                            pushEdit(
                                editList.copy(
                                    silencedRanges = editList.silencedRanges + AudioTimeRange(selStartMs, selEndMs),
                                ),
                                "Marked range as silence",
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            val splitAt = selStartMs.coerceIn(300L, (safeDurMs - 300L).coerceAtLeast(300L))
                            onRunExport("Splitting Audio (Part 1)") { onProgress ->
                                AudioEditorEngine.trimOrFadeOrGainAudio(
                                    context = context,
                                    sourceUri = Uri.parse(primary.uri),
                                    baseTitle = primary.title,
                                    suffix = "part1",
                                    startMs = 0L,
                                    endMs = splitAt,
                                    outputFormat = outputFormat,
                                    onProgress = onProgress,
                                )
                            }
                        },
                        enabled = editingEnabled && safeDurMs > 1200L,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) {
                        Icon(Icons.Rounded.CallSplit, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Split & Save Part 1 at Start Handle", fontWeight = FontWeight.Bold)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(
                            onClick = {
                                selStartMs = 0L
                                selEndMs = safeDurMs
                            },
                            enabled = editingEnabled,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text("Select All", fontWeight = FontWeight.Bold)
                        }
                        if (editList.hasEdits) {
                            TextButton(
                                onClick = {
                                    pushEdit(
                                        AudioEditList(sourceDurationMs = safeDurMs, trimStartMs = 0L, trimEndMs = safeDurMs),
                                        "Edits cleared",
                                    )
                                    selStartMs = 0L
                                    selEndMs = safeDurMs
                                },
                                enabled = editingEnabled,
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Text("Reset Edits", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }

                AudioEditorTab.EFFECTS -> {
                    EditorSliderRow("Fade In", "${"%.1f".format(fadeInMs / 1000f)}s", fadeInMs.toFloat(), 0f..5000f) {
                        fadeInMs = it.safeRoundToLong(0L)
                    }
                    EditorSliderRow("Fade Out", "${"%.1f".format(fadeOutMs / 1000f)}s", fadeOutMs.toFloat(), 0f..5000f) {
                        fadeOutMs = it.safeRoundToLong(0L)
                    }
                    OutlinedButton(
                        onClick = {
                            pushEdit(
                                editList.copy(fadeInMs = fadeInMs, fadeOutMs = fadeOutMs),
                                "Fade queued (${fadeInMs / 1000f}s / ${fadeOutMs / 1000f}s)",
                            )
                        },
                        enabled = editingEnabled,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) {
                        Text("Apply Fade In / Out", fontWeight = FontWeight.Bold)
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    EditorSliderRow("Volume / Gain", "${gainPercent.safeRoundToInt(100)}%", gainPercent.finiteOr(100f), 10f..300f) {
                        gainPercent = it.finiteOr(100f)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = {
                                pushEdit(
                                    editList.copy(gainMultiplier = (gainPercent / 100f).coerceIn(0.1f, 3f), normalize = false),
                                    "Gain set to ${gainPercent.safeRoundToInt(100)}%",
                                )
                            },
                            enabled = editingEnabled,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        ) {
                            Text("Apply Gain", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = {
                                pushEdit(
                                    editList.copy(normalize = !editList.normalize),
                                    if (!editList.normalize) "Normalize ON" else "Normalize OFF",
                                )
                            },
                            enabled = editingEnabled,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        ) {
                            Text(if (editList.normalize) "Normalize ✓" else "Normalize", fontWeight = FontWeight.Bold)
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            pushEdit(
                                editList.copy(reverse = !editList.reverse),
                                if (!editList.reverse) "Reverse ON" else "Reverse OFF",
                            )
                        },
                        enabled = editingEnabled,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) {
                        Icon(Icons.Rounded.SwapHoriz, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (editList.reverse) "Reverse Audio ✓" else "Reverse Audio", fontWeight = FontWeight.Bold)
                    }
                }

                AudioEditorTab.EQ_TEMPO -> {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AudioEqPreset.entries.forEach { preset ->
                            FilterChip(
                                selected = abs(eqBassDb - preset.params.bassDb) < 0.2f &&
                                    abs(eqMidDb - preset.params.midDb) < 0.2f &&
                                    abs(eqTrebleDb - preset.params.trebleDb) < 0.2f,
                                onClick = {
                                    eqBassDb = preset.params.bassDb
                                    eqMidDb = preset.params.midDb
                                    eqTrebleDb = preset.params.trebleDb
                                },
                                enabled = editingEnabled,
                                label = { Text(preset.label, fontWeight = FontWeight.Bold) },
                                modifier = Modifier.heightIn(min = 48.dp),
                            )
                        }
                    }
                    EditorSliderRow("Bass (120 Hz)", "${"%+.1f".format(eqBassDb)} dB", eqBassDb.finiteOr(0f), -12f..12f) {
                        eqBassDb = it.finiteOr(0f)
                    }
                    EditorSliderRow("Mid (1 kHz)", "${"%+.1f".format(eqMidDb)} dB", eqMidDb.finiteOr(0f), -12f..12f) {
                        eqMidDb = it.finiteOr(0f)
                    }
                    EditorSliderRow("Treble (6 kHz)", "${"%+.1f".format(eqTrebleDb)} dB", eqTrebleDb.finiteOr(0f), -12f..12f) {
                        eqTrebleDb = it.finiteOr(0f)
                    }
                    OutlinedButton(
                        onClick = {
                            val params = AudioEqParams(eqBassDb, eqMidDb, eqTrebleDb)
                            pushEdit(editList.copy(eqParams = params), "EQ queued for export")
                        },
                        enabled = editingEnabled,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) {
                        Icon(Icons.Rounded.GraphicEq, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Apply Equalizer", fontWeight = FontWeight.Bold)
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    EditorSliderRow("Speed", "${"%.2f".format(speed)}×", speed.finiteOr(1f), 0.5f..2.0f) {
                        speed = ((it.finiteOr(1f) * 20f).safeRoundToInt(20) / 20f).coerceIn(0.5f, 2.0f)
                    }
                    EditorSliderRow("Pitch", "${"%.2f".format(pitch)}×", pitch.finiteOr(1f), 0.5f..2.0f) {
                        pitch = ((it.finiteOr(1f) * 20f).safeRoundToInt(20) / 20f).coerceIn(0.5f, 2.0f)
                    }
                    OutlinedButton(
                        onClick = {
                            pushEdit(editList.copy(speed = speed, pitch = pitch), "Tempo ${"%.2f".format(speed)}× / Pitch ${"%.2f".format(pitch)}×")
                        },
                        enabled = editingEnabled,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) {
                        Text("Apply Speed & Pitch", fontWeight = FontWeight.Bold)
                    }
                }

                AudioEditorTab.EXPORT -> {
                    OutlinedButton(
                        onClick = { showMergePicker = true },
                        enabled = editingEnabled,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) {
                        Icon(Icons.Rounded.Add, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Merge With Another Audio File", fontWeight = FontWeight.Bold)
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    Text(
                        "Output Format",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AudioOutputFormat.entries.forEach { fmt ->
                            FilterChip(
                                selected = outputFormat == fmt,
                                onClick = { outputFormat = fmt },
                                enabled = editingEnabled,
                                label = { Text(fmt.label, fontWeight = FontWeight.Bold) },
                                modifier = Modifier.heightIn(min = 48.dp),
                            )
                        }
                    }
                    Text(
                        text = "Edits stay non-destructive until export, so long files open fast and use minimal memory.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    Text(
                        "Ringtone Maker (Save & Set Default)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        RingtoneExportChip(Icons.Rounded.RingVolume, "Ringtone", Modifier.weight(1f), editingEnabled) {
                            exportRingtoneSelection(RingtoneTarget.RINGTONE, primary, editList, selStartMs, selEndMs, outputFormat, context, onRunExport, onAssignRingtoneOutput)
                        }
                        RingtoneExportChip(Icons.Rounded.NotificationsActive, "Notify", Modifier.weight(1f), editingEnabled) {
                            exportRingtoneSelection(RingtoneTarget.NOTIFICATION, primary, editList, selStartMs, selEndMs, outputFormat, context, onRunExport, onAssignRingtoneOutput)
                        }
                        RingtoneExportChip(Icons.Rounded.Alarm, "Alarm", Modifier.weight(1f), editingEnabled) {
                            exportRingtoneSelection(RingtoneTarget.ALARM, primary, editList, selStartMs, selEndMs, outputFormat, context, onRunExport, onAssignRingtoneOutput)
                        }
                    }
                }
            }
        }

        ExportStatusFooter(
            exportState = exportState,
            onCancel = onCancelExport,
            onPlayOutput = onPlayOutput,
            onDismiss = onResetExportState,
        )
    }

    if (showMergePicker) {
        val candidates = allLibraryAudio.filter { it.uri != primary.uri }
        AlertDialog(
            onDismissRequest = { showMergePicker = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurface,
            title = { Text("Pick Track to Merge", fontWeight = FontWeight.Bold) },
            text = {
                if (candidates.isEmpty()) {
                    Text("No other audio tracks found.")
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                        items(candidates, key = { it.uri }) { candidate ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clickable {
                                        showMergePicker = false
                                        onRunExport("Merging Audio") { onProgress ->
                                            AudioEditorEngine.mergeAudioTracks(
                                                context = context,
                                                uris = listOf(Uri.parse(primary.uri), Uri.parse(candidate.uri)),
                                                baseTitle = "${primary.title}_merged",
                                                outputFormat = outputFormat,
                                                onProgress = onProgress,
                                            )
                                        }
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
                TextButton(onClick = { showMergePicker = false }) { Text("Close", fontWeight = FontWeight.Bold) }
            },
        )
    }
}

private fun exportRingtoneSelection(
    target: RingtoneTarget,
    primary: MediaItemData,
    editList: AudioEditList,
    selStartMs: Long,
    selEndMs: Long,
    outputFormat: AudioOutputFormat,
    context: android.content.Context,
    onRunExport: (label: String, block: suspend (onProgress: (Float) -> Unit) -> Result<ExportOutput>) -> Unit,
    onAssignRingtoneOutput: (ExportOutput, RingtoneTarget) -> Unit,
) {
    val trimmed = if (selEndMs > selStartMs + 250L) {
        editList.copy(trimStartMs = selStartMs, trimEndMs = selEndMs)
    } else editList
    onRunExport("Saving ${target.label}") { onProgress ->
        AudioEditorEngine.exportEditList(
            context = context,
            sourceUri = Uri.parse(primary.uri),
            baseTitle = primary.title,
            editList = trimmed,
            format = outputFormat,
            ringtoneTarget = target,
            onProgress = onProgress,
        ).also { res ->
            res.onSuccess { out -> onAssignRingtoneOutput(out, target) }
        }
    }
}

@Composable
private fun WaveformCanvasTimeline(
    peaks: List<Float>,
    durationMs: Long,
    selStartMs: Long,
    selEndMs: Long,
    deletedRanges: List<AudioTimeRange>,
    silencedRanges: List<AudioTimeRange>,
    playheadMs: Long,
    zoomFactor: Float,
    onSelStartChange: (Long) -> Unit,
    onSelEndChange: (Long) -> Unit,
    onTapPosition: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (peaks.isEmpty() || durationMs <= 0L) return
    val primaryColor = MaterialTheme.colorScheme.primary
    val inactiveColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
    val selectionBg = primaryColor.copy(alpha = 0.16f)
    val deletedBg = MaterialTheme.colorScheme.error.copy(alpha = 0.25f)
    val silencedBg = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.22f)
    val onPrimary = MaterialTheme.colorScheme.onPrimary

    val safeDur = durationMs.coerceAtLeast(1L)
    val startFrac = safeFraction(selStartMs.coerceIn(0L, safeDur), safeDur)
    val endFrac = safeFraction(selEndMs.coerceIn(0L, safeDur), safeDur).coerceIn(startFrac, 1f)
    val playFrac = safeFraction(playheadMs.coerceIn(0L, safeDur), safeDur)
    val safeZoom = zoomFactor.finiteOr(1f).coerceIn(1f, 12f)
    val density = LocalDensity.current
    val scrollState = rememberScrollState()

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 8.dp)
            .horizontalScroll(scrollState),
    ) {
        val safeMaxWidth = if (maxWidth.value.isFinite() && maxWidth.value > 0f) maxWidth else 320.dp
        val totalWidthDp = safeMaxWidth * safeZoom
        val totalPx = with(density) { totalWidthDp.toPx() }.finiteOr(1f).coerceAtLeast(1f)
        val handleW = 14.dp
        val handleWPx = with(density) { handleW.toPx() }.finiteOr(14f).coerceAtLeast(1f)
        val halfHandlePx = handleWPx * 0.5f
        val maxOffsetPx = (totalPx - handleWPx).coerceAtLeast(0f).safeRoundToInt(0)

        Box(
            modifier = Modifier
                .width(totalWidthDp)
                .fillMaxHeight()
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(safeDur, totalPx) {
                        detectTapGestures { offset ->
                            val frac = safeFraction(offset.x.finiteOr(0f), totalPx)
                            onTapPosition((frac.toDouble() * safeDur.toDouble()).toLong().coerceIn(0L, safeDur))
                        }
                    },
            ) {
                if (peaks.isEmpty() || size.width <= 1f || size.height <= 1f) return@Canvas
                val w = size.width.finiteOr(1f)
                val h = size.height.finiteOr(1f)

                // Selection highlight band
                val selLeft = (startFrac * w).finiteOr(0f).coerceIn(0f, w)
                val selWidth = ((endFrac - startFrac) * w).finiteOr(2f).coerceAtLeast(2f)
                drawRect(
                    color = selectionBg,
                    topLeft = Offset(selLeft, 0f),
                    size = Size(selWidth.coerceAtMost(w - selLeft), h),
                )

                // Marked deleted ranges
                for (r in deletedRanges) {
                    val f1 = safeFraction(r.startMs, safeDur)
                    val f2 = safeFraction(r.endMs, safeDur)
                    if (f2 > f1) {
                        drawRect(
                            color = deletedBg,
                            topLeft = Offset(f1 * w, 0f),
                            size = Size(((f2 - f1) * w).coerceAtLeast(2f), h),
                        )
                    }
                }
                // Marked silenced ranges
                for (r in silencedRanges) {
                    val f1 = safeFraction(r.startMs, safeDur)
                    val f2 = safeFraction(r.endMs, safeDur)
                    if (f2 > f1) {
                        drawRect(
                            color = silencedBg,
                            topLeft = Offset(f1 * w, 0f),
                            size = Size(((f2 - f1) * w).coerceAtLeast(2f), h),
                        )
                    }
                }

                val count = peaks.size.coerceAtLeast(1)
                val slotW = (w / count.toFloat()).finiteOr(2f).coerceAtLeast(0.5f)
                val barW = (slotW * 0.62f).coerceAtLeast(1.5f)
                val centerY = h * 0.5f
                val maxHalfH = (h * 0.44f).coerceAtLeast(1f)
                for (i in 0 until count) {
                    val frac = safeFraction(i, count)
                    val inSelection = frac in startFrac..endFrac
                    val peak = peaks[i].finiteOr(0.05f).coerceIn(0.05f, 1f)
                    val halfH = (peak * maxHalfH).coerceAtLeast(1f)
                    val barX = (i * slotW + (slotW - barW) * 0.5f).finiteOr(0f)
                    drawRoundRect(
                        color = if (inSelection) primaryColor else inactiveColor,
                        topLeft = Offset(barX, (centerY - halfH).coerceAtLeast(0f)),
                        size = Size(barW, (halfH * 2f).coerceAtMost(h)),
                        cornerRadius = CornerRadius(barW * 0.5f, barW * 0.5f),
                    )
                }
                // Playhead line
                val playX = (playFrac * w).finiteOr(0f).coerceIn(0f, w)
                drawLine(
                    color = Color.White,
                    start = Offset(playX, 0f),
                    end = Offset(playX, h),
                    strokeWidth = 3f,
                )
            }

            // Left handle
            Box(
                modifier = Modifier
                    .offset {
                        val x = ((startFrac * totalPx) - halfHandlePx).safeRoundToInt(0)
                        IntOffset(x.coerceIn(0, maxOffsetPx), 0)
                    }
                    .fillMaxHeight()
                    .width(handleW)
                    .clip(RoundedCornerShape(4.dp))
                    .background(primaryColor)
                    .pointerInput(safeDur, totalPx, selStartMs) {
                        detectHorizontalDragGestures { change, drag ->
                            change.consume()
                            val safeDrag = drag.finiteOr(0f)
                            val deltaMs = ((safeDrag / totalPx) * safeDur).finiteOr(0f).toLong()
                            onSelStartChange(selStartMs + deltaMs)
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.width(2.dp).height(24.dp).background(onPrimary, CircleShape))
            }

            // Right handle
            Box(
                modifier = Modifier
                    .offset {
                        val x = ((endFrac * totalPx) - halfHandlePx).safeRoundToInt(maxOffsetPx)
                        IntOffset(x.coerceIn(0, maxOffsetPx), 0)
                    }
                    .fillMaxHeight()
                    .width(handleW)
                    .clip(RoundedCornerShape(4.dp))
                    .background(primaryColor)
                    .pointerInput(safeDur, totalPx, selEndMs) {
                        detectHorizontalDragGestures { change, drag ->
                            change.consume()
                            val safeDrag = drag.finiteOr(0f)
                            val deltaMs = ((safeDrag / totalPx) * safeDur).finiteOr(0f).toLong()
                            onSelEndChange(selEndMs + deltaMs)
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.width(2.dp).height(24.dp).background(onPrimary, CircleShape))
            }
        }
    }
}

@Composable
private fun ToolActionButton(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = 52.dp),
        shape = RoundedCornerShape(12.dp),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, contentDescription = label, modifier = Modifier.size(18.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

@Composable
private fun RingtoneExportChip(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = 56.dp),
        shape = RoundedCornerShape(12.dp),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, contentDescription = label, modifier = Modifier.size(18.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}
