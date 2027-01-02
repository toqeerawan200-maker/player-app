package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.editor.CropAspect
import com.example.editor.EditorExportState
import com.example.editor.ExportOutput
import com.example.editor.VideoTimelineState
import com.example.ui.components.formatDuration
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Interactive video frame-strip timeline with:
 * - Real decoded thumbnail strip (or clean themed fallback while loading)
 * - Bright selected window & dimmed outside masks
 * - Two draggable handles (start, end) with 48.dp touch targets
 * - Optional dashed Split marker line
 * - Straight full-height vertical playhead line
 * - Single tap anywhere to seek playhead
 */
@Composable
internal fun VideoTimelineBar(
    frames: List<Bitmap>,
    timeline: VideoTimelineState,
    selStartMs: Long,
    selEndMs: Long,
    playheadMs: Long,
    onSeekPlayhead: (Long) -> Unit,
    onSelectionDragStart: () -> Unit,
    onSelectionChange: (startMs: Long, endMs: Long) -> Unit,
    onSelectionDragEnd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val totalMs = timeline.rawDurationMs.coerceAtLeast(1L)
    val minSelectionMs = 300L.coerceAtMost(totalMs)

    val latestTotalMs by rememberUpdatedState(totalMs)
    val latestStartMs by rememberUpdatedState(selStartMs)
    val latestEndMs by rememberUpdatedState(selEndMs)
    val latestOnSeek by rememberUpdatedState(onSeekPlayhead)
    val latestOnDragStart by rememberUpdatedState(onSelectionDragStart)
    val latestOnSelectionChange by rememberUpdatedState(onSelectionChange)
    val latestOnDragEnd by rememberUpdatedState(onSelectionDragEnd)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        // Optional subtle active-edit badges row
        val badges = remember(timeline) {
            buildList {
                if (timeline.segments.size > 1) add("${timeline.segments.size} حصے جڑے")
                if (timeline.normalizedRotation != 0) add("گھماؤ ${timeline.normalizedRotation}°")
                if (timeline.flipHorizontal) add("افقی آئینہ")
                if (timeline.flipVertical) add("عمودی آئینہ")
                if (timeline.cropAspect != CropAspect.FREE) add("Crop ${timeline.cropAspect.label}")
                else if (timeline.hasFreeCrop) add("آزاد Crop")
                if (abs(timeline.speed - 1f) >= 0.02f) add("رفتار ${String.format("%.2f", timeline.speed)}×")
                if (timeline.hasColorEdits) add("رنگ ایڈٹ")
                if (timeline.mute) add("خاموش")
                timeline.compressPreset?.let { add("${it.heightPx}p") }
                timeline.splitTimelineMs?.let { add("Split ${formatDuration(it)}") }
            }
        }
        if (badges.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                badges.forEach { badge ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = colorScheme.secondaryContainer,
                    ) {
                        Text(
                            text = badge,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(74.dp)
                .testTag("video_timeline_bar"),
            shape = RoundedCornerShape(14.dp),
            color = colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = 0.7f)),
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val handleVisualWidth = 14.dp
                val handleTouchWidth = 48.dp
                val insetPx = with(density) { (handleVisualWidth / 2).toPx() }
                val touchHalfPx = with(density) { (handleTouchWidth / 2).toPx() }
                val boxWidthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
                val usableWidthPx = (boxWidthPx - insetPx * 2f).coerceAtLeast(1f)

                val startFrac = (selStartMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)
                val endFrac = (selEndMs.toFloat() / totalMs.toFloat()).coerceIn(startFrac, 1f)
                val playFrac = (playheadMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)
                val splitFrac = timeline.splitTimelineMs?.let {
                    (it.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)
                }

                // Frame strip background
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = handleVisualWidth / 2, vertical = 5.dp)
                        .clip(RoundedCornerShape(8.dp)),
                ) {
                    if (frames.isNotEmpty()) {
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
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(colorScheme.surfaceContainerHighest),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "فریم پٹی لوڈ ہو رہی ہے...",
                                style = MaterialTheme.typography.labelSmall,
                                color = colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                // Dimmed outer overlays, selection border, split marker, playhead, and tap-to-seek
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = handleVisualWidth / 2)
                        .pointerInput(usableWidthPx) {
                            detectTapGestures { offset ->
                                val frac = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                val target = (frac * latestTotalMs).toLong().coerceIn(0L, latestTotalMs)
                                latestOnSeek(target)
                            }
                        }
                        .semantics {
                            contentDescription = "ویڈیو ٹائم لائن، ٹیپ کر کے پلے ہیڈ منتقل کریں"
                        },
                ) {
                    val w = size.width
                    val h = size.height
                    val selStartX = startFrac * w
                    val selEndX = endFrac * w
                    val playX = playFrac * w

                    if (selStartX > 0f) {
                        drawRect(
                            color = colorScheme.scrim.copy(alpha = 0.62f),
                            topLeft = Offset(0f, 5.dp.toPx()),
                            size = androidx.compose.ui.geometry.Size(selStartX, h - 10.dp.toPx()),
                        )
                    }
                    if (selEndX < w) {
                        drawRect(
                            color = colorScheme.scrim.copy(alpha = 0.62f),
                            topLeft = Offset(selEndX, 5.dp.toPx()),
                            size = androidx.compose.ui.geometry.Size(w - selEndX, h - 10.dp.toPx()),
                        )
                    }

                    if (selEndX > selStartX) {
                        val stroke = 2.5.dp.toPx()
                        drawLine(
                            color = colorScheme.primary,
                            start = Offset(selStartX, 5.dp.toPx()),
                            end = Offset(selEndX, 5.dp.toPx()),
                            strokeWidth = stroke,
                        )
                        drawLine(
                            color = colorScheme.primary,
                            start = Offset(selStartX, h - 5.dp.toPx()),
                            end = Offset(selEndX, h - 5.dp.toPx()),
                            strokeWidth = stroke,
                        )
                    }

                    if (splitFrac != null) {
                        val splitX = splitFrac * w
                        drawLine(
                            color = colorScheme.tertiary,
                            start = Offset(splitX, 0f),
                            end = Offset(splitX, h),
                            strokeWidth = 2.5.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f),
                        )
                    }

                    drawLine(
                        color = colorScheme.secondary,
                        start = Offset(playX, 0f),
                        end = Offset(playX, h),
                        strokeWidth = 2.5.dp.toPx(),
                    )
                    val tri = 6.dp.toPx()
                    val head = Path().apply {
                        moveTo(playX - tri, 0f)
                        lineTo(playX + tri, 0f)
                        lineTo(playX, tri * 1.15f)
                        close()
                    }
                    drawPath(path = head, color = colorScheme.secondary)
                    drawCircle(
                        color = colorScheme.secondary,
                        radius = 3.5.dp.toPx(),
                        center = Offset(playX, h - 3.5.dp.toPx()),
                    )
                }

                // Left handle (Start)
                val startCenterX = insetPx + startFrac * usableWidthPx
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
                                    latestOnSelectionChange((dragStartMs + deltaMs).coerceIn(0L, maxStart), latestEndMs)
                                },
                                onDragEnd = { latestOnDragEnd() },
                                onDragCancel = { latestOnDragEnd() },
                            )
                        }
                        .testTag("video_handle_start")
                        .semantics { contentDescription = "شروع کا ہینڈل" },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .width(handleVisualWidth)
                            .fillMaxHeight()
                            .padding(vertical = 3.dp)
                            .clip(RoundedCornerShape(topStart = 8.dp, bottomStart = 8.dp, topEnd = 3.dp, bottomEnd = 3.dp))
                            .background(colorScheme.primary),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .width(2.5.dp)
                                .height(22.dp)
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
                                    latestOnSelectionChange(latestStartMs, (dragEndMs + deltaMs).coerceIn(minEnd, latestTotalMs))
                                },
                                onDragEnd = { latestOnDragEnd() },
                                onDragCancel = { latestOnDragEnd() },
                            )
                        }
                        .testTag("video_handle_end")
                        .semantics { contentDescription = "آخر کا ہینڈل" },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .width(handleVisualWidth)
                            .fillMaxHeight()
                            .padding(vertical = 3.dp)
                            .clip(RoundedCornerShape(topEnd = 8.dp, bottomEnd = 8.dp, topStart = 3.dp, bottomStart = 3.dp))
                            .background(colorScheme.primary),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .width(2.5.dp)
                                .height(22.dp)
                                .clip(CircleShape)
                                .background(colorScheme.onPrimary),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Scrollable video editor tool button.
 * Remains tappable when disabled/dimmed so tapping always displays the exact Urdu reason below.
 */
@Composable
internal fun VideoToolChip(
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

@Composable
internal fun VideoSaveDialog(
    initialFileName: String,
    willSplitTwoFiles: Boolean,
    timeline: VideoTimelineState,
    onDismiss: () -> Unit,
    onConfirmSave: (fileName: String) -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    var fileName by remember(initialFileName) { mutableStateOf(initialFileName) }
    val qualityLabel = timeline.compressPreset?.let { "${it.heightPx}p" } ?: "اصل معیار"

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.Movie,
                contentDescription = null,
                tint = colorScheme.primary,
            )
        },
        title = {
            Text(text = "ویڈیو محفوظ کریں", fontWeight = FontWeight.Bold)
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
                        .testTag("video_save_name_input"),
                )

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
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "فارمیٹ: MP4 (H.264 / AAC) • $qualityLabel",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = colorScheme.onSurface,
                            )
                            Text(
                                text = "مقام: Movies/VeloPlay/",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = colorScheme.primary,
                            )
                            Text(
                                text = if (willSplitTwoFiles) {
                                    "2 الگ ویڈیوز بنیں گی: ${fileName.trim().ifBlank { "VeloVideo" }}_part1.mp4 اور _part2.mp4"
                                } else {
                                    "دورانیہ: ${formatDuration(timeline.effectiveDurationMs)} • اصل فائل محفوظ رہے گی۔"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("منسوخ", fontWeight = FontWeight.Bold)
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmSave(fileName.trim().ifBlank { "VeloVideo" }) },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("video_save_confirm_button"),
            ) {
                Text("محفوظ کریں", fontWeight = FontWeight.Bold)
            }
        },
    )
}

@Composable
internal fun VideoExportStatusBar(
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
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                shape = RoundedCornerShape(14.dp),
                color = colorScheme.secondaryContainer,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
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
                    TextButton(onClick = onCancel, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("منسوخ", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        is EditorExportState.Success -> {
            val out = exportState.output
            val pathText = if (out.extraOutputs.size >= 2) {
                "${out.relativeFolder}/${out.extraOutputs.joinToString("  •  ")}"
            } else {
                "${out.relativeFolder}/${out.displayName}"
            }
            val isPlayable = out.mimeType.startsWith("video/") || out.mimeType.startsWith("audio/")
            Surface(
                modifier = modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp)
                    .testTag("video_export_success_bar"),
                shape = RoundedCornerShape(14.dp),
                color = colorScheme.primaryContainer,
            ) {
                Row(
                    modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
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
                            text = pathText,
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onPrimaryContainer.copy(alpha = 0.9f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (isPlayable) {
                        IconButton(
                            onClick = { onPlayOutput(out) },
                            modifier = Modifier.testTag("video_export_play_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = "محفوظ فائل چلائیں",
                                tint = colorScheme.onPrimaryContainer,
                            )
                        }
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
                    .padding(horizontal = 12.dp, vertical = 4.dp)
                    .testTag("video_export_error_bar"),
                shape = RoundedCornerShape(14.dp),
                color = colorScheme.errorContainer,
            ) {
                Row(
                    modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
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
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                shape = RoundedCornerShape(14.dp),
                color = colorScheme.surfaceContainerHighest,
            ) {
                Row(
                    modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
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
