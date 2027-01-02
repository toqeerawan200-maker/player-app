package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.editor.AudioOutputFormat
import com.example.editor.AudioTimelineState
import com.example.editor.EditorExportState
import com.example.editor.ExportOutput
import com.example.ui.components.formatDuration
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Interactive full-width waveform display with:
 * - Bright selected region and dimmed unselected regions
 * - Draggable start & end handles (48.dp touch targets)
 * - Full-height straight vertical playhead line
 * - Optional dashed split marker line
 * - Single tap anywhere to seek playhead
 * - Progressive loading & error/retry states
 */
@Composable
internal fun AudioWaveformEditorBox(
    peaks: List<Float>,
    timeline: AudioTimelineState,
    selStartMs: Long,
    selEndMs: Long,
    playheadMs: Long,
    isLoading: Boolean,
    loadProgress: Float,
    loadError: String?,
    onRetryLoad: () -> Unit,
    onSeekPlayhead: (Long) -> Unit,
    onSelectionChange: (startMs: Long, endMs: Long) -> Unit,
    onSelectionDragStart: () -> Unit,
    onSelectionDragEnd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val totalMs = timeline.rawDurationMs.coerceAtLeast(1L)

    val latestTotalMs by rememberUpdatedState(totalMs)
    val latestStartMs by rememberUpdatedState(selStartMs)
    val latestEndMs by rememberUpdatedState(selEndMs)
    val latestOnSeek by rememberUpdatedState(onSeekPlayhead)
    val latestOnSelectionChange by rememberUpdatedState(onSelectionChange)
    val latestOnDragStart by rememberUpdatedState(onSelectionDragStart)
    val latestOnDragEnd by rememberUpdatedState(onSelectionDragEnd)

    val minSelectionMs = 100L.coerceAtMost(totalMs)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("audio_waveform_card"),
        shape = RoundedCornerShape(20.dp),
        color = colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = 0.7f)),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 12.dp),
        ) {
            val handleVisualWidth = 14.dp
            val handleTouchWidth = 48.dp
            val insetPx = with(density) { (handleVisualWidth / 2).toPx() }
            val boxWidthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
            val usableWidthPx = (boxWidthPx - insetPx * 2f).coerceAtLeast(1f)

            val startFrac = (selStartMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)
            val endFrac = (selEndMs.toFloat() / totalMs.toFloat()).coerceIn(startFrac, 1f)
            val playFrac = (playheadMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)
            val splitFrac = timeline.splitTimelineMs?.let {
                (it.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)
            }

            // Main waveform drawing + tap-to-seek
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = handleVisualWidth / 2)
                    .pointerInput(usableWidthPx) {
                        detectTapGestures { offset ->
                            val frac = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                            val targetMs = (frac * latestTotalMs).toLong().coerceIn(0L, latestTotalMs)
                            latestOnSeek(targetMs)
                        }
                    }
                    .semantics {
                        contentDescription = "آڈیو ویو فارم، ٹیپ کر کے پلے ہیڈ منتقل کریں"
                    },
            ) {
                val w = size.width
                val h = size.height
                val centerY = h / 2f
                val maxBarH = (h * 0.76f).coerceAtLeast(12f)

                val selStartX = startFrac * w
                val selEndX = endFrac * w
                val playX = playFrac * w

                // Subtle center baseline
                drawLine(
                    color = colorScheme.outlineVariant.copy(alpha = 0.45f),
                    start = Offset(0f, centerY),
                    end = Offset(w, centerY),
                    strokeWidth = 1.dp.toPx(),
                )

                // Bright tint inside selected range
                if (selEndX > selStartX) {
                    drawRoundRect(
                        color = colorScheme.primary.copy(alpha = 0.14f),
                        topLeft = Offset(selStartX, 4.dp.toPx()),
                        size = Size((selEndX - selStartX).coerceAtLeast(1f), h - 8.dp.toPx()),
                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                    )
                }

                // Dimmed outer overlays
                if (selStartX > 0f) {
                    drawRect(
                        color = colorScheme.surface.copy(alpha = 0.50f),
                        topLeft = Offset.Zero,
                        size = Size(selStartX, h),
                    )
                }
                if (selEndX < w) {
                    drawRect(
                        color = colorScheme.surface.copy(alpha = 0.50f),
                        topLeft = Offset(selEndX, 0f),
                        size = Size(w - selEndX, h),
                    )
                }

                // Waveform bars
                if (peaks.isNotEmpty()) {
                    val count = peaks.size
                    val step = w / count.toFloat()
                    val barW = (step * 0.62f).coerceIn(1.5.dp.toPx(), 5.dp.toPx())
                    val corner = CornerRadius(barW / 2f, barW / 2f)

                    for (i in 0 until count) {
                        val barCenterX = i * step + step / 2f
                        val amp = peaks[i].coerceIn(0.04f, 1f)
                        val barH = (amp * maxBarH).coerceAtLeast(4.dp.toPx())
                        val insideSelection = barCenterX in selStartX..selEndX
                        val barColor = if (insideSelection) {
                            colorScheme.primary
                        } else {
                            colorScheme.onSurfaceVariant.copy(alpha = 0.28f)
                        }
                        drawRoundRect(
                            color = barColor,
                            topLeft = Offset(barCenterX - barW / 2f, centerY - barH / 2f),
                            size = Size(barW, barH),
                            cornerRadius = corner,
                        )
                    }
                }

                // Selection top & bottom frame borders
                if (selEndX > selStartX) {
                    val frameStroke = 2.dp.toPx()
                    drawLine(
                        color = colorScheme.primary,
                        start = Offset(selStartX, 4.dp.toPx()),
                        end = Offset(selEndX, 4.dp.toPx()),
                        strokeWidth = frameStroke,
                    )
                    drawLine(
                        color = colorScheme.primary,
                        start = Offset(selStartX, h - 4.dp.toPx()),
                        end = Offset(selEndX, h - 4.dp.toPx()),
                        strokeWidth = frameStroke,
                    )
                }

                // Optional Split marker (vertical dashed line)
                if (splitFrac != null) {
                    val splitX = splitFrac * w
                    drawLine(
                        color = colorScheme.tertiary,
                        start = Offset(splitX, 0f),
                        end = Offset(splitX, h),
                        strokeWidth = 2.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f),
                    )
                }

                // Playhead vertical straight line spanning the entire waveform
                drawLine(
                    color = colorScheme.secondary,
                    start = Offset(playX, 0f),
                    end = Offset(playX, h),
                    strokeWidth = 2.5.dp.toPx(),
                )
                val triSize = 7.dp.toPx()
                val topTri = Path().apply {
                    moveTo(playX - triSize, 0f)
                    lineTo(playX + triSize, 0f)
                    lineTo(playX, triSize * 1.15f)
                    close()
                }
                drawPath(path = topTri, color = colorScheme.secondary)
                drawCircle(
                    color = colorScheme.secondary,
                    radius = 4.dp.toPx(),
                    center = Offset(playX, h - 4.dp.toPx()),
                )
            }

            // Left handle (Start)
            val startCenterX = insetPx + startFrac * usableWidthPx
            val touchHalfPx = with(density) { (handleTouchWidth / 2).toPx() }
            Box(
                modifier = Modifier
                    .offset { IntOffset((startCenterX - touchHalfPx).roundToInt(), 0) }
                    .width(handleTouchWidth)
                    .fillMaxHeight()
                    .pointerInput(usableWidthPx) {
                        var dragStartMs = 0L
                        var dragPxAccum = 0f
                        detectHorizontalDragGestures(
                            onDragStart = {
                                dragStartMs = latestStartMs
                                dragPxAccum = 0f
                                latestOnDragStart()
                            },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                dragPxAccum += dragAmount
                                val deltaMs = ((dragPxAccum / usableWidthPx) * latestTotalMs).toLong()
                                val maxStart = (latestEndMs - minSelectionMs).coerceAtLeast(0L)
                                val nextStart = (dragStartMs + deltaMs).coerceIn(0L, maxStart)
                                latestOnSelectionChange(nextStart, latestEndMs)
                            },
                            onDragEnd = { latestOnDragEnd() },
                            onDragCancel = { latestOnDragEnd() },
                        )
                    }
                    .testTag("audio_handle_start")
                    .semantics { contentDescription = "شروع کا ہینڈل" },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .width(handleVisualWidth)
                        .fillMaxHeight()
                        .padding(vertical = 2.dp)
                        .clip(RoundedCornerShape(topStart = 8.dp, bottomStart = 8.dp, topEnd = 3.dp, bottomEnd = 3.dp))
                        .background(colorScheme.primary),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .width(2.5.dp)
                            .height(28.dp)
                            .clip(CircleShape)
                            .background(colorScheme.onPrimary),
                    )
                }
            }

            // Right handle (End)
            val endCenterX = insetPx + endFrac * usableWidthPx
            Box(
                modifier = Modifier
                    .offset { IntOffset((endCenterX - touchHalfPx).roundToInt(), 0) }
                    .width(handleTouchWidth)
                    .fillMaxHeight()
                    .pointerInput(usableWidthPx) {
                        var dragEndMs = 0L
                        var dragPxAccum = 0f
                        detectHorizontalDragGestures(
                            onDragStart = {
                                dragEndMs = latestEndMs
                                dragPxAccum = 0f
                                latestOnDragStart()
                            },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                dragPxAccum += dragAmount
                                val deltaMs = ((dragPxAccum / usableWidthPx) * latestTotalMs).toLong()
                                val minEnd = (latestStartMs + minSelectionMs).coerceAtMost(latestTotalMs)
                                val nextEnd = (dragEndMs + deltaMs).coerceIn(minEnd, latestTotalMs)
                                latestOnSelectionChange(latestStartMs, nextEnd)
                            },
                            onDragEnd = { latestOnDragEnd() },
                            onDragCancel = { latestOnDragEnd() },
                        )
                    }
                    .testTag("audio_handle_end")
                    .semantics { contentDescription = "آخر کا ہینڈل" },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .width(handleVisualWidth)
                        .fillMaxHeight()
                        .padding(vertical = 2.dp)
                        .clip(RoundedCornerShape(topEnd = 8.dp, bottomEnd = 8.dp, topStart = 3.dp, bottomStart = 3.dp))
                        .background(colorScheme.primary),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .width(2.5.dp)
                            .height(28.dp)
                            .clip(CircleShape)
                            .background(colorScheme.onPrimary),
                    )
                }
            }

            // Subtle active-edit indicator badges at top of waveform
            val badges = remember(timeline) {
                buildList {
                    if (timeline.segments.any { it.reversed }) add("الٹ (Reversed)")
                    if (timeline.segments.any { it.muted }) add("خاموش حصہ")
                    if (timeline.segments.any { it.fadeInMs > 0L || it.fadeOutMs > 0L }) add("Fade")
                    if (timeline.normalize) add("Normalized")
                    if (timeline.volumePercent != 100) add("آواز ${timeline.volumePercent}%")
                    if (abs(timeline.speed - 1f) >= 0.01f) {
                        add("رفتار ${String.format("%.1f", timeline.speed)}×")
                    }
                    timeline.splitTimelineMs?.let { add("Split ${formatDuration(it)}") }
                }
            }
            if (badges.isNotEmpty() && !isLoading && loadError == null) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(start = 18.dp, top = 6.dp, end = 18.dp)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    badges.forEach { label ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = colorScheme.secondaryContainer.copy(alpha = 0.92f),
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }

            // Streaming decode progress bar overlay
            if (isLoading) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 8.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = colorScheme.surfaceContainerHighest.copy(alpha = 0.94f),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "ویو فارم تیار ہو رہا ہے ${(loadProgress * 100f).roundToInt().coerceIn(0, 100)}%",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colorScheme.onSurface,
                        )
                        LinearProgressIndicator(
                            progress = { loadProgress.coerceIn(0.02f, 1f) },
                            modifier = Modifier
                                .width(180.dp)
                                .height(4.dp)
                                .clip(CircleShape),
                        )
                    }
                }
            }

            // Error overlay with Retry
            if (loadError != null) {
                Surface(
                    modifier = Modifier.align(Alignment.Center),
                    shape = RoundedCornerShape(16.dp),
                    color = colorScheme.errorContainer,
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = colorScheme.onErrorContainer,
                        )
                        Text(
                            text = loadError,
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onErrorContainer,
                            textAlign = TextAlign.Center,
                        )
                        OutlinedButton(
                            onClick = onRetryLoad,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("دوبارہ کوشش کریں", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Single crisp scrollable tool button.
 * Visually dimmed when [enabled] == false, yet still tappable so the user
 * ALWAYS sees the exact reason below (zero silent buttons).
 */
@Composable
internal fun AudioToolChip(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    enabled: Boolean,
    testTag: String,
    onClick: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val bgColor = when {
        selected && enabled -> colorScheme.primaryContainer
        !enabled -> colorScheme.surfaceContainerLowest
        else -> colorScheme.surfaceContainerHigh
    }
    val fgColor = when {
        selected && enabled -> colorScheme.onPrimaryContainer
        !enabled -> colorScheme.onSurface.copy(alpha = 0.42f)
        else -> colorScheme.onSurface
    }
    val border = when {
        selected && enabled -> BorderStroke(1.5.dp, colorScheme.primary)
        !enabled -> BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = 0.4f))
        else -> BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = 0.7f))
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = bgColor,
        border = border,
        modifier = Modifier
            .heightIn(min = 52.dp)
            .alpha(if (enabled) 1f else 0.72f)
            .testTag(testTag)
            .semantics {
                stateDescription = if (enabled) "فعال" else "اس وقت غیر فعال — وجہ دیکھنے کے لیے ٹیپ کریں"
            },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fgColor,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = fgColor,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

/**
 * Save dialog with:
 * - Pre-filled editable file name
 * - Format picker (M4A working, WAV working, MP3 dimmed with explicit Urdu reason)
 * - Destination folder readout (Music/VeloPlay/)
 * - Clear Split 2-file notice or memory-limit notice
 */
@Composable
internal fun AudioSaveDialog(
    initialFileName: String,
    isExtractClip: Boolean,
    willSplitTwoFiles: Boolean,
    exportRawDurationMs: Long,
    onDismiss: () -> Unit,
    onConfirmSave: (fileName: String, format: AudioOutputFormat) -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    var fileName by remember(initialFileName) { mutableStateOf(initialFileName) }
    var selectedFormat by remember { mutableStateOf(AudioOutputFormat.M4A_AAC) }
    var mp3InfoVisible by remember { mutableStateOf(false) }

    val exceedsMemoryCap = exportRawDurationMs > 275_000L

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.AudioFile,
                contentDescription = null,
                tint = colorScheme.primary,
            )
        },
        title = {
            Text(
                text = if (isExtractClip) "کلپ محفوظ کریں" else "آڈیو محفوظ کریں",
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = fileName,
                    onValueChange = { fileName = it },
                    label = { Text("فائل کا نام") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("audio_save_name_input"),
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "فارمیٹ منتخب کریں",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.onSurface,
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(
                            selected = selectedFormat == AudioOutputFormat.M4A_AAC,
                            onClick = {
                                selectedFormat = AudioOutputFormat.M4A_AAC
                                mp3InfoVisible = false
                            },
                            label = { Text("M4A (AAC)", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("format_m4a"),
                        )
                        FilterChip(
                            selected = selectedFormat == AudioOutputFormat.WAV_PCM,
                            onClick = {
                                selectedFormat = AudioOutputFormat.WAV_PCM
                                mp3InfoVisible = false
                            },
                            label = { Text("WAV (PCM)", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("format_wav"),
                        )
                        Surface(
                            onClick = { mp3InfoVisible = true },
                            shape = RoundedCornerShape(10.dp),
                            color = colorScheme.surfaceContainerLowest,
                            border = BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .alpha(0.65f)
                                .testTag("format_mp3_unavailable"),
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "MP3 (دستیاب نہیں)",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }

                    AnimatedVisibility(visible = mp3InfoVisible) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = colorScheme.errorContainer.copy(alpha = 0.7f),
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Info,
                                    contentDescription = null,
                                    tint = colorScheme.onErrorContainer,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = "اینڈرائیڈ میں بلٹ اِن MP3 اینکوڈر دستیاب نہیں ہے؛ براہِ کرم M4A یا WAV منتخب کریں۔",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colorScheme.onErrorContainer,
                                )
                            }
                        }
                    }
                }

                // Destination folder
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colorScheme.surfaceContainerHighest,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Folder,
                            contentDescription = null,
                            tint = colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Column {
                            Text(
                                text = "مقام: Music/VeloPlay/",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = colorScheme.onSurface,
                            )
                            Text(
                                text = if (willSplitTwoFiles) {
                                    "2 فائلیں بنیں گی: ${fileName.trim().ifBlank { "VeloAudio" }}_part1.${selectedFormat.ext} اور _part2.${selectedFormat.ext}"
                                } else {
                                    "اصل فائل محفوظ رہے گی، نئی فائل بنے گی۔"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                if (exceedsMemoryCap) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = colorScheme.errorContainer,
                    ) {
                        Text(
                            text = "منتخب دورانیہ (${formatDuration(exportRawDurationMs)}) اس آلے کی میموری حد (تقریباً 4:35) سے زیادہ ہے۔ پہلے Keep Selection سے چھوٹا حصہ منتخب کریں۔",
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onErrorContainer,
                            modifier = Modifier.padding(10.dp),
                        )
                    }
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("منسوخ", fontWeight = FontWeight.Bold)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmed = fileName.trim().ifBlank { "VeloAudio" }
                    onConfirmSave(trimmed, selectedFormat)
                },
                enabled = !exceedsMemoryCap && exportRawDurationMs >= 100L,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("audio_save_confirm_button"),
            ) {
                Text("محفوظ کریں", fontWeight = FontWeight.Bold)
            }
        },
    )
}

/**
 * Local export status bar showing Running / Success (with exact path & both Split names) /
 * Error (with exact failure reason) / Cancelled.
 */
@Composable
internal fun AudioExportStatusBar(
    exportState: EditorExportState,
    onCancel: () -> Unit,
    onPlayOutput: (ExportOutput) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    when (exportState) {
        is EditorExportState.Idle -> Unit
        is EditorExportState.Running -> {
            Surface(
                modifier = modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                shape = RoundedCornerShape(14.dp),
                color = colorScheme.secondaryContainer,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "${exportState.label} • ${(exportState.progress * 100f).roundToInt().coerceIn(0, 100)}%",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = colorScheme.onSecondaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        LinearProgressIndicator(
                            progress = { exportState.progress.coerceIn(0.02f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(CircleShape),
                        )
                    }
                    TextButton(
                        onClick = onCancel,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text("منسوخ", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        is EditorExportState.Success -> {
            val out = exportState.output
            val pathSummary = if (out.extraOutputs.size >= 2) {
                "${out.relativeFolder}/${out.extraOutputs.joinToString("  •  ")}"
            } else {
                "${out.relativeFolder}/${out.displayName}"
            }
            Surface(
                modifier = modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .testTag("audio_export_success_bar"),
                shape = RoundedCornerShape(14.dp),
                color = colorScheme.primaryContainer,
            ) {
                Row(
                    modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = colorScheme.primary,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "محفوظ ہو گیا",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = colorScheme.onPrimaryContainer,
                        )
                        Text(
                            text = pathSummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onPrimaryContainer.copy(alpha = 0.88f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(
                        onClick = { onPlayOutput(out) },
                        modifier = Modifier.testTag("audio_export_play_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "محفوظ شدہ فائل چلائیں",
                            tint = colorScheme.onPrimaryContainer,
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "بند کریں",
                            tint = colorScheme.onPrimaryContainer,
                        )
                    }
                }
            }
        }
        is EditorExportState.Error -> {
            Surface(
                modifier = modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .testTag("audio_export_error_bar"),
                shape = RoundedCornerShape(14.dp),
                color = colorScheme.errorContainer,
            ) {
                Row(
                    modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = colorScheme.onErrorContainer,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "محفوظ نہ ہو سکا",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = colorScheme.onErrorContainer,
                        )
                        Text(
                            text = "وجہ: ${exportState.message}",
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onErrorContainer.copy(alpha = 0.9f),
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "بند کریں",
                            tint = colorScheme.onErrorContainer,
                        )
                    }
                }
            }
        }
        is EditorExportState.Cancelled -> {
            Surface(
                modifier = modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                shape = RoundedCornerShape(14.dp),
                color = colorScheme.surfaceContainerHighest,
            ) {
                Row(
                    modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "محفوظ کرنا منسوخ کر دیا گیا",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "بند کریں",
                            tint = colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
