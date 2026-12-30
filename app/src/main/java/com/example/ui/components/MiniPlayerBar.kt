package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.MediaItemData
import com.example.data.model.MediaKind
import com.example.player.PlaybackPositionState
import com.example.player.RecompDiagnostics
import com.example.player.VisualizerFrame
import com.example.ui.theme.ControlShapeStyle
import com.example.ui.theme.LocalAppTheme
import com.example.ui.theme.NavBarStyle
import com.example.ui.theme.themedCardBorder
import com.example.ui.theme.themedControlShape
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlin.math.abs

@Composable
fun MiniPlayerBar(
    item: MediaItemData?,
    isPlaying: Boolean,
    isAudioOnlyMode: Boolean,
    visualizerEnabled: Boolean,
    visualizerFramesFlow: StateFlow<VisualizerFrame>,
    positionStateFlow: StateFlow<PlaybackPositionState>,
    isScreenOn: Boolean,
    onExpand: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    RecompDiagnostics.record("MiniPlayerBar")
    val activeItem = item ?: return
    val theme = LocalAppTheme.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val viewConfig = LocalViewConfiguration.current

    val currentOnExpand by rememberUpdatedState(onExpand)
    val currentOnDismiss by rememberUpdatedState(onDismiss)

    val offsetX = remember(activeItem.uri) { Animatable(0f) }
    val offsetY = remember(activeItem.uri) { Animatable(0f) }
    var barWidthPx by remember { mutableFloatStateOf(900f) }

    val cardCorner = when (theme.navStyle) {
        NavBarStyle.FLOATING_PILL -> theme.shapes.cardCornerDp.coerceIn(16.dp, 28.dp)
        NavBarStyle.CURVED_TOP -> theme.shapes.cardCornerDp.coerceIn(16.dp, 26.dp)
        NavBarStyle.ICON_ONLY_GLOW -> theme.shapes.cardCornerDp.coerceIn(14.dp, 24.dp)
        NavBarStyle.FLAT_BAR -> theme.shapes.cardCornerDp.coerceIn(4.dp, 18.dp)
    }
    val cardShape = RoundedCornerShape(cardCorner)
    val horizontalPad = if (theme.navStyle == NavBarStyle.FLAT_BAR) 8.dp else 12.dp
    val border = themedCardBorder(theme) ?: if (theme.navStyle == NavBarStyle.ICON_ONLY_GLOW) {
        BorderStroke(1.dp, theme.colors.primary.copy(alpha = 0.34f))
    } else null

    val dismissProgress = (abs(offsetX.value) / (barWidthPx * 0.34f).coerceAtLeast(1f)).coerceIn(0f, 1f)
    val expandLiftProgress = ((-offsetY.value) / 140f).coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .onSizeChanged { if (it.width > 0) barWidthPx = it.width.toFloat() }
            .padding(horizontal = horizontalPad, vertical = 6.dp),
    ) {
        // Subtle themed swipe-to-dismiss reveal layer underneath
        if (abs(offsetX.value) > 8f) {
            val alignEnd = offsetX.value < 0f
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clip(cardShape)
                    .background(
                        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f + dismissProgress * 0.55f),
                    )
                    .padding(horizontal = 20.dp),
                contentAlignment = if (alignEnd) Alignment.CenterEnd else Alignment.CenterStart,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.6f + dismissProgress * 0.4f),
                        modifier = Modifier.size(20.dp),
                    )
                    if (dismissProgress > 0.35f) {
                        Text(
                            text = "Dismiss",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }
            }
        }

        // Subtle themed swipe-up-to-expand indicator behind bottom edge
        if (offsetY.value < -8f) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clip(cardShape)
                    .background(theme.colors.primary.copy(alpha = 0.08f + expandLiftProgress * 0.14f)),
                contentAlignment = Alignment.BottomCenter,
            ) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowUp,
                    contentDescription = null,
                    tint = theme.colors.primary.copy(alpha = 0.55f + expandLiftProgress * 0.45f),
                    modifier = Modifier.padding(bottom = 2.dp).size(18.dp),
                )
            }
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    translationX = offsetX.value
                    translationY = offsetY.value
                    alpha = (1f - dismissProgress * 0.55f).coerceIn(0.25f, 1f)
                    rotationZ = ((offsetX.value / barWidthPx.coerceAtLeast(1f)) * 2.2f).coerceIn(-2.2f, 2.2f)
                    val liftScale = 1f + expandLiftProgress * 0.018f
                    scaleX = liftScale
                    scaleY = liftScale
                }
                .pointerInput(activeItem.uri) {
                    val slop = viewConfig.touchSlop
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        var totalX = 0f
                        var totalY = 0f
                        var axis = 0 // 0=undecided, 1=horizontal(dismiss), 2=vertical-up(expand)
                        var cancelled = false
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull() ?: break
                            if (!change.pressed) break
                            val delta = change.positionChange()
                            totalX += delta.x
                            totalY += delta.y
                            if (axis == 0) {
                                if (abs(totalX) > slop && abs(totalX) > abs(totalY) * 1.15f) {
                                    axis = 1
                                } else if (totalY < -slop && abs(totalY) > abs(totalX) * 1.2f) {
                                    axis = 2
                                }
                            }
                            if (axis == 1) {
                                change.consume()
                                val targetX = offsetX.value + delta.x
                                scope.launch { offsetX.snapTo(targetX) }
                            } else if (axis == 2) {
                                change.consume()
                                val clampedY = (offsetY.value + delta.y).coerceIn(-160f, 0f)
                                scope.launch { offsetY.snapTo(clampedY) }
                            }
                        }
                        if (!cancelled) {
                            when (axis) {
                                1 -> {
                                    val threshold = barWidthPx * 0.34f
                                    if (abs(offsetX.value) >= threshold) {
                                        val direction = if (offsetX.value >= 0f) 1f else -1f
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        scope.launch {
                                            offsetX.animateTo(
                                                targetValue = direction * barWidthPx * 1.15f,
                                                animationSpec = tween(durationMillis = 200),
                                            )
                                            currentOnDismiss()
                                        }
                                    } else {
                                        scope.launch {
                                            offsetX.animateTo(
                                                targetValue = 0f,
                                                animationSpec = spring(
                                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                                    stiffness = Spring.StiffnessMedium,
                                                ),
                                            )
                                        }
                                    }
                                }
                                2 -> {
                                    val shouldExpand = offsetY.value <= -70f
                                    scope.launch {
                                        offsetY.animateTo(
                                            targetValue = 0f,
                                            animationSpec = spring(
                                                dampingRatio = 0.8f,
                                                stiffness = Spring.StiffnessMedium,
                                            ),
                                        )
                                    }
                                    if (shouldExpand) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        currentOnExpand()
                                    }
                                }
                            }
                        }
                    }
                }
                .clip(cardShape)
                .clickable(onClick = onExpand)
                .testTag("mini_player_bar"),
            color = theme.cardColor.copy(alpha = 0.96f),
            shape = cardShape,
            tonalElevation = if (theme.navStyle == NavBarStyle.FLAT_BAR) 4.dp else 8.dp,
            shadowElevation = theme.shapes.cardElevationDp,
            border = border,
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AnimatedContent(
                        targetState = activeItem,
                        transitionSpec = {
                            (fadeIn(tween(200)) + slideInHorizontally(tween(220)) { it / 5 })
                                .togetherWith(fadeOut(tween(160)) + slideOutHorizontally(tween(180)) { -it / 5 })
                                .using(SizeTransform(clip = false))
                        },
                        label = "mini_player_item_transition",
                        modifier = Modifier.weight(1f),
                    ) { shownItem ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            MediaThumbnail(
                                item = shownItem,
                                cornerRadius = 10.dp,
                                showDurationBadge = false,
                                modifier = Modifier.size(44.dp),
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = shownItem.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = buildString {
                                        if (isAudioOnlyMode && shownItem.kind == MediaKind.VIDEO) {
                                            append("Background Audio • ")
                                        }
                                        append(shownItem.artistOrFolder)
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    if (visualizerEnabled && isPlaying && isScreenOn) {
                        Spacer(Modifier.width(6.dp))
                        LiveMiniWaveform(
                            framesFlow = visualizerFramesFlow,
                            isPlaying = isPlaying,
                            primaryColor = MaterialTheme.colorScheme.primary,
                            secondaryColor = MaterialTheme.colorScheme.secondary,
                            barCount = 8,
                            isScreenOn = isScreenOn,
                            modifier = Modifier
                                .width(34.dp)
                                .height(18.dp),
                        )
                    }
                    val playShape = themedControlShape(theme)
                    val isOutlinedControl = theme.controlShapeStyle == ControlShapeStyle.OUTLINED
                    IconButton(
                        onClick = onTogglePlayPause,
                        modifier = Modifier.testTag("mini_play_pause_btn"),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(playShape)
                                .background(
                                    if (isOutlinedControl) theme.colors.primary.copy(alpha = 0.12f)
                                    else theme.colors.primary.copy(alpha = 0.18f),
                                ),
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = stringResource(R.string.cd_play_pause),
                                tint = theme.colors.primary,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                    IconButton(
                        onClick = onNext,
                        modifier = Modifier.testTag("mini_next_btn"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = stringResource(R.string.cd_next),
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    IconButton(
                        onClick = {
                            scope.launch {
                                offsetX.animateTo(
                                    targetValue = barWidthPx * 1.15f,
                                    animationSpec = tween(durationMillis = 190),
                                )
                                currentOnDismiss()
                            }
                        },
                        modifier = Modifier.testTag("mini_close_btn"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cd_close),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                // Isolated leaf progress bar: only this layer invalidates on position ticks
                MiniPlayerProgressLeaf(positionStateFlow = positionStateFlow)
            }
        }
    }
}

@Composable
private fun MiniPlayerProgressLeaf(
    positionStateFlow: StateFlow<PlaybackPositionState>,
) {
    val pos by positionStateFlow.collectAsStateWithLifecycle()
    val progress = pos.progressFraction
    val theme = LocalAppTheme.current
    val thickness = theme.shapes.seekBarThicknessDp.coerceIn(2.dp, 5.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(thickness)
            .background(theme.cardBorderColor.copy(alpha = 0.6f)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(thickness)
                .graphicsLayer {
                    scaleX = progress
                    transformOrigin = TransformOrigin(0f, 0.5f)
                }
                .background(
                    if (theme.seekBarStyle == com.example.ui.theme.SeekBarStyle.GRADIENT_GLOW) {
                        Brush.horizontalGradient(listOf(theme.seekActiveColor, theme.seekSecondaryColor))
                    } else {
                        Brush.horizontalGradient(listOf(theme.seekActiveColor, theme.seekActiveColor))
                    },
                ),
        )
    }
}
