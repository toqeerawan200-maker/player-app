package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalAppTheme
import com.example.ui.util.finiteOr
import com.example.ui.util.safeFraction
import com.example.ui.util.safeRoundToInt

/**
 * Shared upgraded Seek Bar / Timeline for BOTH Video Player and Audio Player.
 * - Bold readable time labels ABOVE the bar with generous spacing
 * - Thicker rounded track (6dp idle -> 10dp dragging)
 * - Visible round thumb (18dp idle -> 24dp dragging) with theme-aware subtle glow
 * - Lighter buffered segment
 * - Floating time bubble above thumb while dragging
 * - Optional A-B / bookmark tick markers
 * - >= 48dp touch height and 100% NaN/zero-duration safe
 */
@Composable
fun VeloSeekBar(
    positionMs: Long,
    durationMs: Long,
    bufferedFraction: Float = 0f,
    labelColor: Color = Color.White,
    trackColorOverride: Color? = null,
    activeColorOverride: Color? = null,
    abStartMs: Long? = null,
    abEndMs: Long? = null,
    bookmarkPositionsMs: List<Long> = emptyList(),
    waveformBars: List<Float>? = null,
    onSeekTo: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val theme = LocalAppTheme.current
    val activeColor = activeColorOverride ?: theme.seekActiveColor
    val secondaryActiveColor = activeColorOverride ?: theme.seekSecondaryColor
    val glowColor = activeColor.copy(alpha = 0.40f)
    val inactiveTrack = trackColorOverride ?: labelColor.copy(alpha = 0.24f)
    val bufferColor = labelColor.copy(alpha = 0.44f)
    val markerColor = MaterialTheme.colorScheme.secondary

    val safeDuration = durationMs.coerceAtLeast(0L)
    val canSeek = safeDuration > 0L

    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }

    val displayFraction = if (isDragging) {
        dragFraction.finiteOr(0f).coerceIn(0f, 1f)
    } else {
        safeFraction(positionMs.coerceAtLeast(0L), safeDuration)
    }
    val displayPosMs = if (isDragging && canSeek) {
        (displayFraction.toDouble() * safeDuration.toDouble()).toLong().coerceIn(0L, safeDuration)
    } else {
        positionMs.coerceAtLeast(0L)
    }
    val safeBuffered = bufferedFraction.finiteOr(0f).coerceIn(0f, 1f)

    val trackHeightDp by animateDpAsState(
        targetValue = if (isDragging) 9.dp else 6.dp,
        animationSpec = tween(110),
        label = "velo_seek_track_h",
    )
    val thumbDiameterDp by animateDpAsState(
        targetValue = if (isDragging) 23.dp else 17.dp,
        animationSpec = tween(110),
        label = "velo_seek_thumb_d",
    )

    Column(modifier = modifier.fillMaxWidth()) {
        // Bold readable time labels ABOVE the bar (never overlapped or clipped)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = formatDuration(displayPosMs),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = labelColor,
                maxLines = 1,
                softWrap = false,
            )
            if (abStartMs != null) {
                val abText = if (abEndMs != null) {
                    "A ${formatDuration(abStartMs)}–B ${formatDuration(abEndMs)}"
                } else {
                    "A ${formatDuration(abStartMs)}–…"
                }
                Text(
                    text = abText,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = markerColor,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
            } else {
                Spacer(Modifier.weight(1f))
            }
            if (abStartMs != null) {
                Spacer(Modifier.weight(0.01f))
            }
            Text(
                text = formatDuration(safeDuration),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = labelColor.copy(alpha = 0.88f),
                maxLines = 1,
                softWrap = false,
            )
        }

        // Interactive bar area (>= 48dp touch target) + floating time bubble above thumb
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .pointerInput(canSeek, safeDuration) {
                    if (!canSeek) return@pointerInput
                    detectTapGestures { offset ->
                        val frac = safeFraction(offset.x.finiteOr(0f), size.width.toFloat().coerceAtLeast(1f))
                        val target = (frac.toDouble() * safeDuration.toDouble()).toLong().coerceIn(0L, safeDuration)
                        onSeekTo(target)
                    }
                }
                .pointerInput(canSeek, safeDuration) {
                    if (!canSeek) return@pointerInput
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            isDragging = true
                            dragFraction = safeFraction(offset.x.finiteOr(0f), size.width.toFloat().coerceAtLeast(1f))
                        },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            dragFraction = safeFraction(change.position.x.finiteOr(0f), size.width.toFloat().coerceAtLeast(1f))
                        },
                        onDragEnd = {
                            val target = (dragFraction.finiteOr(0f).toDouble() * safeDuration.toDouble())
                                .toLong()
                                .coerceIn(0L, safeDuration)
                            isDragging = false
                            onSeekTo(target)
                        },
                        onDragCancel = { isDragging = false },
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            val density = LocalDensity.current
            val widthPx = with(density) { maxWidth.toPx() }.finiteOr(1f).coerceAtLeast(1f)
            val bubbleW = 72.dp
            val bubbleWPx = with(density) { bubbleW.toPx() }.finiteOr(72f)

            // Floating time bubble above thumb while dragging (clears the bold labels row completely)
            androidx.compose.animation.AnimatedVisibility(
                visible = isDragging && canSeek,
                enter = fadeIn(tween(90)),
                exit = fadeOut(tween(150)),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset {
                        val center = (displayFraction * widthPx).finiteOr(0f)
                        val left = (center - bubbleWPx * 0.5f).coerceIn(0f, (widthPx - bubbleWPx).coerceAtLeast(0f))
                        IntOffset(left.safeRoundToInt(0), with(density) { (-56).dp.roundToPx() })
                    },
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xE60B0E14),
                    contentColor = Color.White,
                    shadowElevation = 8.dp,
                    border = androidx.compose.foundation.BorderStroke(1.dp, activeColor.copy(alpha = 0.65f)),
                    modifier = Modifier.width(bubbleW),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                    ) {
                        Text(
                            text = formatDuration(displayPosMs),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }

            // Custom Canvas track, buffered segment, bookmark/A-B ticks, and glowing thumb
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(36.dp),
            ) {
                val w = size.width.finiteOr(1f).coerceAtLeast(1f)
                val h = size.height.finiteOr(1f).coerceAtLeast(1f)
                val padX = (thumbDiameterDp.toPx() * 0.5f).coerceAtLeast(6f)
                val usableW = (w - padX * 2f).coerceAtLeast(1f)
                val trackH = trackHeightDp.toPx().coerceAtLeast(4f)
                val topY = (h - trackH) * 0.5f
                val corner = CornerRadius(trackH * 0.5f, trackH * 0.5f)
                val cy = h * 0.5f

                val useWaveform = !waveformBars.isNullOrEmpty() && waveformBars.size >= 8
                if (useWaveform) {
                    val bars = waveformBars!!
                    val count = bars.size.coerceAtMost(80)
                    val step = usableW / count.coerceAtLeast(1).toFloat()
                    val barW = (step * 0.58f).coerceAtLeast(2f)
                    val maxBarH = (h * 0.78f).coerceAtLeast(trackH)
                    for (i in 0 until count) {
                        val frac = i.toFloat() / (count - 1).coerceAtLeast(1).toFloat()
                        val srcIdx = (frac * (bars.size - 1)).safeRoundToInt(0).coerceIn(0, bars.lastIndex)
                        val amp = bars[srcIdx].finiteOr(0.18f).coerceIn(0.12f, 1f)
                        val bh = (amp * maxBarH).coerceAtLeast(4f)
                        val bx = padX + i * step + (step - barW) * 0.5f
                        val by = (h - bh) * 0.5f
                        val barColor = when {
                            frac <= displayFraction -> activeColor
                            frac <= safeBuffered -> bufferColor
                            else -> inactiveTrack
                        }
                        drawRoundRect(
                            color = barColor,
                            topLeft = Offset(bx, by),
                            size = Size(barW, bh),
                            cornerRadius = CornerRadius(barW * 0.5f, barW * 0.5f),
                        )
                    }
                } else {
                    // Base inactive track
                    drawRoundRect(
                        color = inactiveTrack,
                        topLeft = Offset(padX, topY),
                        size = Size(usableW, trackH),
                        cornerRadius = corner,
                    )

                    // Buffered segment (lighter)
                    if (safeBuffered > 0.005f) {
                        drawRoundRect(
                            color = bufferColor,
                            topLeft = Offset(padX, topY),
                            size = Size((usableW * safeBuffered).coerceIn(0f, usableW), trackH),
                            cornerRadius = corner,
                        )
                    }

                    // Active progress fill with theme gradient
                    val activeW = (usableW * displayFraction).coerceIn(0f, usableW)
                    if (activeW > 1f) {
                        drawRoundRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(secondaryActiveColor.copy(alpha = 0.88f), activeColor),
                                startX = padX,
                                endX = padX + activeW,
                            ),
                            topLeft = Offset(padX, topY),
                            size = Size(activeW, trackH),
                            cornerRadius = corner,
                        )
                    }
                }

                val activeW = (usableW * displayFraction).coerceIn(0f, usableW)

                // Highlighted A-B repeat range + pill caps and distinct gold/white bookmark pins
                if (canSeek) {
                    if (abStartMs != null && abEndMs != null && abEndMs > abStartMs) {
                        val ax = padX + usableW * safeFraction(abStartMs, safeDuration)
                        val bx = padX + usableW * safeFraction(abEndMs, safeDuration)
                        val rangeW = (bx - ax).coerceAtLeast(2f)
                        drawRoundRect(
                            color = markerColor.copy(alpha = 0.34f),
                            topLeft = Offset(ax, topY - 2f),
                            size = Size(rangeW, trackH + 4f),
                            cornerRadius = corner,
                        )
                    }
                    abStartMs?.let { a ->
                        val ax = padX + usableW * safeFraction(a, safeDuration)
                        drawRoundRect(
                            color = markerColor,
                            topLeft = Offset(ax - 2.5f, topY - 6f),
                            size = Size(5f, trackH + 12f),
                            cornerRadius = CornerRadius(2.5f, 2.5f),
                        )
                    }
                    abEndMs?.let { b ->
                        val bx = padX + usableW * safeFraction(b, safeDuration)
                        drawRoundRect(
                            color = markerColor,
                            topLeft = Offset(bx - 2.5f, topY - 6f),
                            size = Size(5f, trackH + 12f),
                            cornerRadius = CornerRadius(2.5f, 2.5f),
                        )
                    }
                    for (bm in bookmarkPositionsMs) {
                        val tx = padX + usableW * safeFraction(bm, safeDuration)
                        // Visible bookmark marker: crisp amber/white pin above track + thin tick
                        drawLine(
                            color = Color.White.copy(alpha = 0.88f),
                            start = Offset(tx, topY - 4f),
                            end = Offset(tx, topY + trackH + 4f),
                            strokeWidth = 2.5f,
                        )
                        drawCircle(
                            color = Color(0xFFFFD54F),
                            radius = 4.dp.toPx(),
                            center = Offset(tx, topY - 6.dp.toPx()),
                        )
                        drawCircle(
                            color = Color.White,
                            radius = 1.6.dp.toPx(),
                            center = Offset(tx, topY - 6.dp.toPx()),
                        )
                    }
                }

                // Thumb with subtle theme glow
                val thumbX = (padX + activeW).coerceIn(padX, padX + usableW)
                val thumbR = (thumbDiameterDp.toPx() * 0.5f).coerceAtLeast(6f)
                drawCircle(
                    color = glowColor,
                    radius = thumbR * if (isDragging) 1.55f else 1.35f,
                    center = Offset(thumbX, cy),
                )
                drawCircle(
                    color = activeColor,
                    radius = thumbR,
                    center = Offset(thumbX, cy),
                )
                drawCircle(
                    color = Color.White,
                    radius = thumbR * 0.36f,
                    center = Offset(thumbX, cy),
                )
            }
        }
    }
}
