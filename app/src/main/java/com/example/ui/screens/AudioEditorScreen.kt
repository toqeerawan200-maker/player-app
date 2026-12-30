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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.displayCutoutPadding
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
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RingVolume
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.data.model.MediaItemData
import com.example.editor.AudioEditorEngine
import com.example.editor.AudioEqParams
import com.example.editor.AudioEqPreset
import com.example.editor.AudioOutputFormat
import com.example.editor.DecodedPcm
import com.example.editor.EditorExportState
import com.example.editor.ExportOutput
import com.example.editor.RingtoneTarget
import com.example.ui.components.formatDuration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt
import kotlin.math.roundToLong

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
    val primary = initialTracks.firstOrNull() ?: return
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var activeTab by rememberSaveable { mutableStateOf(AudioEditorTab.EDIT) }
    var isLoading by remember(primary.uri) { mutableStateOf(true) }
    var isProcessing by remember { mutableStateOf(false) }
    var loadError by remember(primary.uri) { mutableStateOf<String?>(null) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    var pcm by remember(primary.uri) { mutableStateOf<DecodedPcm?>(null) }
    var peaks by remember(primary.uri) { mutableStateOf<List<Float>>(emptyList()) }
    var clipboardSamples by remember { mutableStateOf<ShortArray?>(null) }

    // Bounded undo/redo history stacks (max 6 snapshots to protect heap)
    val undoStack = remember(primary.uri) { mutableStateListOf<DecodedPcm>() }
    val redoStack = remember(primary.uri) { mutableStateListOf<DecodedPcm>() }

    // Selection & zoom state
    var selStartMs by remember(primary.uri) { mutableLongStateOf(0L) }
    var selEndMs by remember(primary.uri) { mutableLongStateOf(primary.durationMs.coerceAtLeast(1000L)) }
    var zoomFactor by remember { mutableFloatStateOf(1f) }
    var playheadMs by remember { mutableLongStateOf(0L) }

    // Preview playback state
    var previewPlayer by remember { mutableStateOf<MediaPlayer?>(null) }
    var previewFile by remember { mutableStateOf<File?>(null) }
    var isPreviewPlaying by remember { mutableStateOf(false) }

    // Effects parameters
    var fadeInMs by remember { mutableLongStateOf(800L) }
    var fadeOutMs by remember { mutableLongStateOf(1200L) }
    var gainPercent by remember { mutableFloatStateOf(100f) }

    // EQ & Tempo parameters
    var eqBassDb by remember { mutableFloatStateOf(0f) }
    var eqMidDb by remember { mutableFloatStateOf(0f) }
    var eqTrebleDb by remember { mutableFloatStateOf(0f) }
    var speed by remember { mutableFloatStateOf(1f) }
    var pitch by remember { mutableFloatStateOf(1f) }

    // Export settings
    var outputFormat by remember { mutableStateOf(AudioOutputFormat.M4A_AAC) }
    var showMergePicker by remember { mutableStateOf(false) }

    fun stopPreview() {
        runCatching { previewPlayer?.stop() }
        runCatching { previewPlayer?.release() }
        previewPlayer = null
        isPreviewPlaying = false
        previewFile?.let { runCatching { it.delete() } }
        previewFile = null
    }

    DisposableEffect(Unit) {
        onDispose { stopPreview() }
    }

    BackHandler {
        stopPreview()
        if (exportState is EditorExportState.Running) {
            onCancelExport()
        } else {
            onResetExportState()
            onBack()
        }
    }

    suspend fun setNewPcmWithPeaks(next: DecodedPcm, pushUndo: Boolean) {
        val current = pcm
        if (pushUndo && current != null) {
            undoStack.add(current)
            if (undoStack.size > 6) undoStack.removeAt(0)
            redoStack.clear()
        }
        val barCount = (140 * zoomFactor).roundToInt().coerceIn(120, 480)
        val computedPeaks = withContext(Dispatchers.Default) {
            AudioEditorEngine.computeWaveformPeaks(next.samples, barCount)
        }
        pcm = next
        peaks = computedPeaks
        selStartMs = selStartMs.coerceIn(0L, next.durationMs)
        selEndMs = selEndMs.coerceIn(selStartMs, next.durationMs)
        if (selEndMs <= selStartMs) {
            selStartMs = 0L
            selEndMs = next.durationMs
        }
    }

    // Initial decode (plus merge if multiple initialTracks passed from multi-select)
    LaunchedEffect(initialTracks.map { it.uri }) {
        isLoading = true
        loadError = null
        val firstRes = AudioEditorEngine.decodeEditablePcm(context, Uri.parse(primary.uri))
        firstRes.onSuccess { decodedFirst ->
            var currentBuf = decodedFirst
            if (initialTracks.size > 1) {
                for (extra in initialTracks.drop(1)) {
                    val exRes = AudioEditorEngine.decodeEditablePcm(context, Uri.parse(extra.uri), maxSamples = 8_000_000)
                    exRes.onSuccess { exBuf ->
                        currentBuf = withContext(Dispatchers.Default) {
                            AudioEditorEngine.mergePcm(currentBuf, exBuf)
                        }
                    }
                }
            }
            val barCount = 160
            val initialPeaks = withContext(Dispatchers.Default) {
                AudioEditorEngine.computeWaveformPeaks(currentBuf.samples, barCount)
            }
            pcm = currentBuf
            peaks = initialPeaks
            selStartMs = 0L
            selEndMs = currentBuf.durationMs
            isLoading = false
        }.onFailure { err ->
            loadError = err.localizedMessage ?: "Unsupported or corrupt audio file."
            isLoading = false
        }
    }

    // Recompute waveform resolution cleanly when zoom changes
    LaunchedEffect(zoomFactor, pcm?.samples?.size) {
        val current = pcm ?: return@LaunchedEffect
        val targetBars = (140 * zoomFactor).roundToInt().coerceIn(120, 480)
        if (peaks.size != targetBars) {
            peaks = withContext(Dispatchers.Default) {
                AudioEditorEngine.computeWaveformPeaks(current.samples, targetBars)
            }
        }
    }

    // Preview playhead poll only while playing
    LaunchedEffect(isPreviewPlaying) {
        while (isActive && isPreviewPlaying) {
            val mp = previewPlayer ?: break
            val cur = runCatching { mp.currentPosition.toLong() }.getOrDefault(0L)
            playheadMs = selStartMs + cur
            delay(80L)
        }
    }

    fun applyEdit(label: String, transform: suspend (DecodedPcm) -> DecodedPcm) {
        val current = pcm ?: return
        if (isProcessing) return
        stopPreview()
        scope.launch {
            isProcessing = true
            statusMessage = label
            try {
                val updated = withContext(Dispatchers.Default) { transform(current) }
                setNewPcmWithPeaks(updated, pushUndo = true)
                statusMessage = null
            } catch (t: Throwable) {
                statusMessage = t.localizedMessage ?: "Edit failed"
            } finally {
                isProcessing = false
            }
        }
    }

    fun togglePlaySelection() {
        val current = pcm ?: return
        if (isPreviewPlaying) {
            stopPreview()
            return
        }
        scope.launch {
            isProcessing = true
            try {
                val wav = AudioEditorEngine.writeTempPreviewWav(context, current, selStartMs, selEndMs)
                stopPreview()
                previewFile = wav
                val mp = MediaPlayer().apply {
                    setDataSource(wav.absolutePath)
                    setOnCompletionListener {
                        isPreviewPlaying = false
                        playheadMs = selStartMs
                    }
                    prepare()
                    start()
                }
                previewPlayer = mp
                playheadMs = selStartMs
                isPreviewPlaying = true
            } catch (t: Throwable) {
                statusMessage = t.localizedMessage ?: "Preview failed"
            } finally {
                isProcessing = false
            }
        }
    }

    val isRunning = exportState is EditorExportState.Running
    val curDurMs = pcm?.durationMs ?: primary.durationMs.coerceAtLeast(1000L)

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
                onClick = {
                    stopPreview()
                    if (isRunning) onCancelExport()
                    onResetExportState()
                    onBack()
                },
                modifier = Modifier.testTag("audio_editor_back_btn"),
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = MaterialTheme.colorScheme.onBackground)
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
                    val cur = pcm
                    if (cur != null) redoStack.add(cur)
                    stopPreview()
                    scope.launch { setNewPcmWithPeaks(prev, pushUndo = false) }
                },
                enabled = undoStack.isNotEmpty() && !isProcessing,
            ) {
                Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo")
            }
            IconButton(
                onClick = {
                    val next = redoStack.removeLastOrNull() ?: return@IconButton
                    val cur = pcm
                    if (cur != null) undoStack.add(cur)
                    stopPreview()
                    scope.launch { setNewPcmWithPeaks(next, pushUndo = false) }
                },
                enabled = redoStack.isNotEmpty() && !isProcessing,
            ) {
                Icon(Icons.AutoMirrored.Rounded.Redo, contentDescription = "Redo")
            }
            Button(
                onClick = {
                    val buf = pcm ?: return@Button
                    onRunExport("Exporting Audio") { onProgress ->
                        AudioEditorEngine.exportPcmToFile(
                            context = context,
                            pcm = buf,
                            baseTitle = primary.title,
                            suffix = "edited",
                            format = outputFormat,
                            onProgress = onProgress,
                        )
                    }
                },
                enabled = pcm != null && !isRunning && !isProcessing,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("audio_editor_export_btn"),
            ) {
                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Save", fontWeight = FontWeight.Bold)
            }
        }

        // Waveform editor canvas
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .height(176.dp),
        ) {
            when {
                isLoading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.height(10.dp))
                            Text(
                                "Decoding waveform…",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                loadError != null -> {
                    Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = loadError ?: "Unable to open audio",
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                else -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        WaveformCanvasTimeline(
                            peaks = peaks,
                            durationMs = curDurMs,
                            selStartMs = selStartMs,
                            selEndMs = selEndMs,
                            playheadMs = playheadMs,
                            zoomFactor = zoomFactor,
                            onSelStartChange = { selStartMs = it.coerceIn(0L, (selEndMs - 100L).coerceAtLeast(0L)) },
                            onSelEndChange = { selEndMs = it.coerceIn((selStartMs + 100L).coerceAtMost(curDurMs), curDurMs) },
                            onTapPosition = { playheadMs = it.coerceIn(0L, curDurMs) },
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
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(
                                onClick = { zoomFactor = (zoomFactor - 1f).coerceAtLeast(1f) },
                                enabled = zoomFactor > 1f,
                            ) {
                                Icon(Icons.Rounded.ZoomOut, contentDescription = "Zoom out")
                            }
                            Text(
                                text = "${zoomFactor.toInt()}×",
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

        // Transport bar (Play Selection + status)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Button(
                onClick = { togglePlaySelection() },
                enabled = pcm != null && !isProcessing,
                modifier = Modifier.heightIn(min = 48.dp).testTag("audio_editor_preview_btn"),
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
                text = statusMessage ?: "Total: ${formatDuration(curDurMs)}",
                style = MaterialTheme.typography.bodySmall,
                color = if (isProcessing) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            if (isProcessing) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            }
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
                    label = { Text(tab.label, fontWeight = FontWeight.Bold) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("audio_editor_tab_${tab.name.lowercase()}"),
                )
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

        // Tab content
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
                        ToolActionButton(Icons.Rounded.ContentCut, "Cut", Modifier.weight(1f), enabled = pcm != null && !isProcessing) {
                            applyEdit("Cutting…") { buf ->
                                clipboardSamples = AudioEditorEngine.copySelection(buf, selStartMs, selEndMs)
                                AudioEditorEngine.deleteSelection(buf, selStartMs, selEndMs)
                            }
                        }
                        ToolActionButton(Icons.Rounded.ContentCopy, "Copy", Modifier.weight(1f), enabled = pcm != null && !isProcessing) {
                            val buf = pcm ?: return@ToolActionButton
                            clipboardSamples = AudioEditorEngine.copySelection(buf, selStartMs, selEndMs)
                            statusMessage = "Copied selection"
                        }
                        ToolActionButton(
                            Icons.Rounded.ContentPaste,
                            "Paste",
                            Modifier.weight(1f),
                            enabled = pcm != null && clipboardSamples != null && clipboardSamples!!.isNotEmpty() && !isProcessing,
                        ) {
                            val clip = clipboardSamples ?: return@ToolActionButton
                            applyEdit("Pasting…") { buf -> AudioEditorEngine.pasteAt(buf, clip, selStartMs) }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        ToolActionButton(Icons.Rounded.Crop, "Trim", Modifier.weight(1f), enabled = pcm != null && !isProcessing) {
                            applyEdit("Trimming…") { buf -> AudioEditorEngine.trimToSelection(buf, selStartMs, selEndMs) }
                        }
                        ToolActionButton(Icons.Rounded.Delete, "Delete", Modifier.weight(1f), enabled = pcm != null && !isProcessing) {
                            applyEdit("Deleting…") { buf -> AudioEditorEngine.deleteSelection(buf, selStartMs, selEndMs) }
                        }
                        ToolActionButton(Icons.Rounded.VolumeOff, "Silence", Modifier.weight(1f), enabled = pcm != null && !isProcessing) {
                            applyEdit("Silencing…") { buf -> AudioEditorEngine.silenceSelection(buf, selStartMs, selEndMs) }
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            val buf = pcm ?: return@OutlinedButton
                            onRunExport("Splitting Audio") { onProgress ->
                                AudioEditorEngine.splitPcmAtMs(
                                    context = context,
                                    pcm = buf,
                                    baseTitle = primary.title,
                                    splitMs = selStartMs.coerceIn(300L, (buf.durationMs - 300L).coerceAtLeast(300L)),
                                    format = outputFormat,
                                    onProgress = onProgress,
                                )
                            }
                        },
                        enabled = pcm != null && !isRunning && !isProcessing && curDurMs > 1200L,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) {
                        Icon(Icons.Rounded.CallSplit, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Split & Export 2 Parts at Start Handle", fontWeight = FontWeight.Bold)
                    }
                    TextButton(
                        onClick = {
                            selStartMs = 0L
                            selEndMs = curDurMs
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text("Select All", fontWeight = FontWeight.Bold)
                    }
                }

                AudioEditorTab.EFFECTS -> {
                    EditorSliderRow("Fade In", "${fadeInMs / 1000f}s", fadeInMs.toFloat(), 0f..5000f) { fadeInMs = it.roundToLong() }
                    EditorSliderRow("Fade Out", "${fadeOutMs / 1000f}s", fadeOutMs.toFloat(), 0f..5000f) { fadeOutMs = it.roundToLong() }
                    OutlinedButton(
                        onClick = { applyEdit("Applying Fade…") { buf -> AudioEditorEngine.applyFade(buf, fadeInMs, fadeOutMs) } },
                        enabled = pcm != null && !isProcessing,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) {
                        Text("Apply Fade In / Out", fontWeight = FontWeight.Bold)
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    EditorSliderRow("Volume / Gain", "${gainPercent.roundToInt()}%", gainPercent, 10f..300f) { gainPercent = it }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { applyEdit("Applying Gain…") { buf -> AudioEditorEngine.applyGain(buf, gainPercent / 100f) } },
                            enabled = pcm != null && !isProcessing,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        ) {
                            Text("Apply Gain", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = { applyEdit("Normalizing…") { buf -> AudioEditorEngine.normalize(buf) } },
                            enabled = pcm != null && !isProcessing,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        ) {
                            Text("Normalize", fontWeight = FontWeight.Bold)
                        }
                    }
                    OutlinedButton(
                        onClick = { applyEdit("Reversing…") { buf -> AudioEditorEngine.reverse(buf) } },
                        enabled = pcm != null && !isProcessing,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) {
                        Icon(Icons.Rounded.SwapHoriz, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Reverse Audio", fontWeight = FontWeight.Bold)
                    }
                }

                AudioEditorTab.EQ_TEMPO -> {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AudioEqPreset.entries.forEach { preset ->
                            FilterChip(
                                selected = kotlin.math.abs(eqBassDb - preset.params.bassDb) < 0.2f &&
                                    kotlin.math.abs(eqMidDb - preset.params.midDb) < 0.2f &&
                                    kotlin.math.abs(eqTrebleDb - preset.params.trebleDb) < 0.2f,
                                onClick = {
                                    eqBassDb = preset.params.bassDb
                                    eqMidDb = preset.params.midDb
                                    eqTrebleDb = preset.params.trebleDb
                                },
                                label = { Text(preset.label, fontWeight = FontWeight.Bold) },
                                modifier = Modifier.heightIn(min = 48.dp),
                            )
                        }
                    }
                    EditorSliderRow("Bass (120 Hz)", "${"%+.1f".format(eqBassDb)} dB", eqBassDb, -12f..12f) { eqBassDb = it }
                    EditorSliderRow("Mid (1 kHz)", "${"%+.1f".format(eqMidDb)} dB", eqMidDb, -12f..12f) { eqMidDb = it }
                    EditorSliderRow("Treble (6 kHz)", "${"%+.1f".format(eqTrebleDb)} dB", eqTrebleDb, -12f..12f) { eqTrebleDb = it }
                    OutlinedButton(
                        onClick = {
                            val params = AudioEqParams(eqBassDb, eqMidDb, eqTrebleDb)
                            applyEdit("Applying EQ…") { buf -> AudioEditorEngine.applyThreeBandEq(buf, params) }
                        },
                        enabled = pcm != null && !isProcessing,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) {
                        Icon(Icons.Rounded.GraphicEq, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Apply Equalizer", fontWeight = FontWeight.Bold)
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    EditorSliderRow("Speed", "${"%.2f".format(speed)}×", speed, 0.5f..2.0f) { speed = (it * 20f).roundToInt() / 20f }
                    EditorSliderRow("Pitch", "${"%.2f".format(pitch)}×", pitch, 0.5f..2.0f) { pitch = (it * 20f).roundToInt() / 20f }
                    OutlinedButton(
                        onClick = {
                            val current = pcm ?: return@OutlinedButton
                            stopPreview()
                            scope.launch {
                                isProcessing = true
                                statusMessage = "Applying speed & pitch…"
                                AudioEditorEngine.applySpeedPitchToPcm(context, current, speed, pitch)
                                    .onSuccess { updated ->
                                        setNewPcmWithPeaks(updated, pushUndo = true)
                                        statusMessage = null
                                    }
                                    .onFailure { statusMessage = it.localizedMessage ?: "Tempo change failed" }
                                isProcessing = false
                            }
                        },
                        enabled = pcm != null && !isProcessing,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) {
                        Text("Apply Speed & Pitch", fontWeight = FontWeight.Bold)
                    }
                }

                AudioEditorTab.EXPORT -> {
                    OutlinedButton(
                        onClick = { showMergePicker = true },
                        enabled = pcm != null && !isProcessing,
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
                                label = { Text(fmt.label, fontWeight = FontWeight.Bold) },
                                modifier = Modifier.heightIn(min = 48.dp),
                            )
                        }
                    }
                    Text(
                        text = "Android's built-in MediaCodec supports AAC (.m4a) and lossless WAV natively. MP3 encoding is not available without a native LAME library.",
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
                        RingtoneExportChip(Icons.Rounded.RingVolume, "Ringtone", Modifier.weight(1f), !isRunning && pcm != null) {
                            exportAsRingtone(RingtoneTarget.RINGTONE, primary, pcm, outputFormat, context, selStartMs, selEndMs, onRunExport, onAssignRingtoneOutput)
                        }
                        RingtoneExportChip(Icons.Rounded.NotificationsActive, "Notify", Modifier.weight(1f), !isRunning && pcm != null) {
                            exportAsRingtone(RingtoneTarget.NOTIFICATION, primary, pcm, outputFormat, context, selStartMs, selEndMs, onRunExport, onAssignRingtoneOutput)
                        }
                        RingtoneExportChip(Icons.Rounded.Alarm, "Alarm", Modifier.weight(1f), !isRunning && pcm != null) {
                            exportAsRingtone(RingtoneTarget.ALARM, primary, pcm, outputFormat, context, selStartMs, selEndMs, onRunExport, onAssignRingtoneOutput)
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
            title = { Text("Pick Track to Append", fontWeight = FontWeight.Bold) },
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
                                        val current = pcm ?: return@clickable
                                        stopPreview()
                                        scope.launch {
                                            isProcessing = true
                                            statusMessage = "Merging ${candidate.title}…"
                                            AudioEditorEngine.decodeEditablePcm(context, Uri.parse(candidate.uri), maxSamples = 8_000_000)
                                                .onSuccess { second ->
                                                    val merged = withContext(Dispatchers.Default) {
                                                        AudioEditorEngine.mergePcm(current, second)
                                                    }
                                                    setNewPcmWithPeaks(merged, pushUndo = true)
                                                    statusMessage = null
                                                }
                                                .onFailure { statusMessage = it.localizedMessage ?: "Merge failed" }
                                            isProcessing = false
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

private fun exportAsRingtone(
    target: RingtoneTarget,
    primary: MediaItemData,
    pcm: DecodedPcm?,
    outputFormat: AudioOutputFormat,
    context: android.content.Context,
    selStartMs: Long,
    selEndMs: Long,
    onRunExport: (label: String, block: suspend (onProgress: (Float) -> Unit) -> Result<ExportOutput>) -> Unit,
    onAssignRingtoneOutput: (ExportOutput, RingtoneTarget) -> Unit,
) {
    val buf = pcm ?: return
    val slice = if (selEndMs > selStartMs + 250L && (selStartMs > 0L || selEndMs < buf.durationMs)) {
        AudioEditorEngine.trimToSelection(buf, selStartMs, selEndMs)
    } else buf
    onRunExport("Saving ${target.label}") { onProgress ->
        AudioEditorEngine.exportPcmToFile(
            context = context,
            pcm = slice,
            baseTitle = primary.title,
            suffix = target.name.lowercase(),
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
    playheadMs: Long,
    zoomFactor: Float,
    onSelStartChange: (Long) -> Unit,
    onSelEndChange: (Long) -> Unit,
    onTapPosition: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val inactiveColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
    val selectionBg = primaryColor.copy(alpha = 0.16f)
    val onPrimary = MaterialTheme.colorScheme.onPrimary
    val safeDur = durationMs.coerceAtLeast(1000L)
    val startFrac = (selStartMs.toFloat() / safeDur).coerceIn(0f, 1f)
    val endFrac = (selEndMs.toFloat() / safeDur).coerceIn(startFrac, 1f)
    val playFrac = (playheadMs.toFloat() / safeDur).coerceIn(0f, 1f)
    val density = LocalDensity.current
    val scrollState = rememberScrollState()

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 8.dp)
            .horizontalScroll(scrollState),
    ) {
        val totalWidthDp = (maxWidth * zoomFactor.coerceIn(1f, 12f))
        val totalPx = with(density) { totalWidthDp.toPx().coerceAtLeast(1f) }
        val handleW = 14.dp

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
                            val frac = (offset.x / totalPx).coerceIn(0f, 1f)
                            onTapPosition((frac * safeDur).toLong())
                        }
                    },
            ) {
                if (peaks.isEmpty()) return@Canvas
                // Selection highlight band
                drawRect(
                    color = selectionBg,
                    topLeft = Offset(startFrac * size.width, 0f),
                    size = Size(((endFrac - startFrac) * size.width).coerceAtLeast(2f), size.height),
                )
                val count = peaks.size
                val slotW = size.width / count.toFloat()
                val barW = (slotW * 0.62f).coerceAtLeast(2f)
                val centerY = size.height / 2f
                val maxHalfH = size.height * 0.44f
                for (i in 0 until count) {
                    val frac = i.toFloat() / count.toFloat()
                    val inSelection = frac in startFrac..endFrac
                    val halfH = (peaks[i].coerceIn(0.05f, 1f) * maxHalfH)
                    drawRoundRect(
                        color = if (inSelection) primaryColor else inactiveColor,
                        topLeft = Offset(i * slotW + (slotW - barW) / 2f, centerY - halfH),
                        size = Size(barW, halfH * 2f),
                        cornerRadius = CornerRadius(barW / 2f, barW / 2f),
                    )
                }
                // Playhead line
                val playX = (playFrac * size.width).coerceIn(0f, size.width)
                drawLine(
                    color = Color.White,
                    start = Offset(playX, 0f),
                    end = Offset(playX, size.height),
                    strokeWidth = 3f,
                )
            }

            // Left handle
            Box(
                modifier = Modifier
                    .offset { IntOffset(((startFrac * totalPx) - with(density) { (handleW / 2).toPx() }).roundToInt().coerceIn(0, totalPx.roundToInt()), 0) }
                    .fillMaxHeight()
                    .width(handleW)
                    .clip(RoundedCornerShape(4.dp))
                    .background(primaryColor)
                    .pointerInput(safeDur, totalPx, selStartMs) {
                        detectHorizontalDragGestures { change, drag ->
                            change.consume()
                            val deltaMs = ((drag / totalPx) * safeDur).toLong()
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
                    .offset { IntOffset(((endFrac * totalPx) - with(density) { (handleW / 2).toPx() }).roundToInt().coerceIn(0, (totalPx - with(density) { handleW.toPx() }).roundToInt()), 0) }
                    .fillMaxHeight()
                    .width(handleW)
                    .clip(RoundedCornerShape(4.dp))
                    .background(primaryColor)
                    .pointerInput(safeDur, totalPx, selEndMs) {
                        detectHorizontalDragGestures { change, drag ->
                            change.consume()
                            val deltaMs = ((drag / totalPx) * safeDur).toLong()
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
