package com.example.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.MediaItemData
import com.example.data.model.MediaKind
import com.example.player.PlaybackPositionState
import com.example.player.VisualizerFrame
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow

/**
 * Dynamic-Island-style In-App Live Notch Media Pill anchored near the status bar / camera punch-hole.
 * Reads fast visualizer and position flows strictly inside leaf composables and uses
 * [graphicsLayer] for disc rotation and progress scaling.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LiveNotchMediaPill(
    item: MediaItemData?,
    isPlaying: Boolean,
    isAudioOnlyMode: Boolean,
    isCrossfading: Boolean,
    visualizerFramesFlow: StateFlow<VisualizerFrame>,
    positionStateFlow: StateFlow<PlaybackPositionState>,
    isScreenOn: Boolean,
    onOpenNowPlaying: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeItem = item ?: return
    val haptics = LocalHapticFeedback.current
    var expanded by remember(activeItem.uri) { mutableStateOf(false) }

    LaunchedEffect(expanded, isPlaying) {
        if (expanded) {
            delay(8000L)
            expanded = false
        }
    }

    val colorScheme = MaterialTheme.colorScheme
    val pillShape = RoundedCornerShape(if (expanded) 24.dp else 999.dp)
    val accentPrimary = colorScheme.primary
    val accentSecondary = colorScheme.secondary

    Surface(
        shape = pillShape,
        color = colorScheme.surfaceContainerHigh.copy(alpha = 0.96f),
        contentColor = colorScheme.onSurface,
        shadowElevation = 10.dp,
        border = BorderStroke(
            width = 1.dp,
            brush = Brush.horizontalGradient(
                listOf(
                    accentPrimary.copy(alpha = if (isPlaying) 0.72f else 0.35f),
                    accentSecondary.copy(alpha = if (isPlaying) 0.65f else 0.3f),
                ),
            ),
        ),
        modifier = modifier
            .widthIn(min = 188.dp, max = if (expanded) 360.dp else 258.dp)
            .animateContentSize(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            )
            .clip(pillShape)
            .combinedClickable(
                onClick = {
                    if (expanded) {
                        expanded = false
                        onOpenNowPlaying()
                    } else {
                        onOpenNowPlaying()
                    }
                },
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    expanded = !expanded
                },
            )
            .testTag("live_notch_media_pill"),
    ) {
        if (!expanded) {
            Row(
                modifier = Modifier
                    .padding(start = 7.dp, end = 8.dp, top = 5.dp, bottom = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .border(1.5.dp, accentPrimary, CircleShape)
                        .padding(1.5.dp),
                ) {
                    SpinningPillThumbnail(
                        item = activeItem,
                        isSpinning = isPlaying && isScreenOn,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f, fill = false)) {
                    Text(
                        text = activeItem.title,
                        style = MaterialTheme.typography.labelMedium,
                        color = colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (isCrossfading) {
                        Text(
                            text = "Crossfading…",
                            style = MaterialTheme.typography.labelSmall,
                            color = accentPrimary,
                            maxLines = 1,
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                LiveMiniWaveform(
                    framesFlow = visualizerFramesFlow,
                    isPlaying = isPlaying,
                    primaryColor = accentPrimary,
                    secondaryColor = accentSecondary,
                    barCount = 6,
                    isScreenOn = isScreenOn,
                    modifier = Modifier
                        .width(28.dp)
                        .height(16.dp),
                )
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(28.dp)
                        .clip(CircleShape)
                        .clickable { expanded = true },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Expand Live Pill controls",
                        tint = colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MediaThumbnail(
                        item = activeItem,
                        cornerRadius = 12.dp,
                        showDurationBadge = false,
                        modifier = Modifier.size(44.dp),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = activeItem.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = buildString {
                                if (isAudioOnlyMode && activeItem.kind == MediaKind.VIDEO) {
                                    append("Background • ")
                                }
                                if (isCrossfading) {
                                    append("Crossfading • ")
                                }
                                append(activeItem.artistOrFolder)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = accentSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(onClick = { expanded = false }) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowUp,
                            contentDescription = "Collapse pill",
                            tint = colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                LiveMiniWaveform(
                    framesFlow = visualizerFramesFlow,
                    isPlaying = isPlaying,
                    primaryColor = accentPrimary,
                    secondaryColor = accentSecondary,
                    barCount = 24,
                    isScreenOn = isScreenOn,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(22.dp),
                )
                Spacer(Modifier.height(6.dp))

                PillProgressLeaf(
                    positionStateFlow = positionStateFlow,
                    accentPrimary = accentPrimary,
                    accentSecondary = accentSecondary,
                )

                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, "Stop playback", tint = colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = onPrevious) {
                            Icon(Icons.Rounded.SkipPrevious, "Previous", tint = colorScheme.onSurface, modifier = Modifier.size(26.dp))
                        }
                        Surface(
                            onClick = onTogglePlayPause,
                            shape = CircleShape,
                            color = accentPrimary,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("live_pill_play_pause_btn"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = "Play or pause",
                                    tint = colorScheme.onPrimary,
                                    modifier = Modifier.size(26.dp),
                                )
                            }
                        }
                        IconButton(onClick = onNext) {
                            Icon(Icons.Rounded.SkipNext, "Next", tint = colorScheme.onSurface, modifier = Modifier.size(26.dp))
                        }
                    }
                    IconButton(
                        onClick = {
                            expanded = false
                            onOpenNowPlaying()
                        },
                        modifier = Modifier.testTag("live_pill_open_now_playing_btn"),
                    ) {
                        Icon(Icons.Rounded.OpenInFull, "Open Now Playing", tint = accentPrimary, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun SpinningPillThumbnail(
    item: MediaItemData,
    isSpinning: Boolean,
) {
    val angle = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(isSpinning) {
        if (!isSpinning) return@LaunchedEffect
        var lastNanos = 0L
        while (true) {
            withFrameNanos { now ->
                if (lastNanos != 0L) {
                    val dtSec = ((now - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    angle.floatValue = (angle.floatValue + dtSec * (360f / 14f)) % 360f
                }
                lastNanos = now
            }
        }
    }
    MediaThumbnail(
        item = item,
        cornerRadius = 99.dp,
        showDurationBadge = false,
        modifier = Modifier
            .size(25.dp)
            .graphicsLayer { rotationZ = angle.floatValue },
    )
}

@Composable
private fun PillProgressLeaf(
    positionStateFlow: StateFlow<PlaybackPositionState>,
    accentPrimary: androidx.compose.ui.graphics.Color,
    accentSecondary: androidx.compose.ui.graphics.Color,
) {
    val pos by positionStateFlow.collectAsStateWithLifecycle()
    val progress = pos.progressFraction
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(3.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .graphicsLayer {
                    scaleX = progress
                    transformOrigin = TransformOrigin(0f, 0.5f)
                }
                .clip(CircleShape)
                .background(Brush.horizontalGradient(listOf(accentPrimary, accentSecondary))),
        )
    }
}
