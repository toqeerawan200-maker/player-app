package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeMute
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalAppTheme
import com.example.ui.util.finiteOr
import com.example.ui.util.safeFraction
import com.example.ui.util.safeRoundToInt

/**
 * App-wide hardware volume pill shown whenever the user presses hardware volume keys
 * (KEYCODE_VOLUME_UP / DOWN / MUTE) while the app is open on ANY screen, playing or not.
 *
 * - ZERO hardcoded colors: every color, border, corner radius, gradient, and font token
 *   comes strictly from [LocalAppTheme] / [MaterialTheme.colorScheme].
 * - Styled in the compact rounded pill family of [SpeedOverlayPill], clearly distinct from
 *   the touch-gesture volume/brightness indicator.
 * - Uses a distinct secondary layout ([isAudioPlayer] = true) with segmented EQ bars,
 *   circular icon badge, and theme secondary accent while the Audio Player is open.
 */
@Composable
fun AppVolumePill(
    visible: Boolean,
    systemVolume: Int,
    maxSystemVolume: Int,
    isMuted: Boolean,
    volumeBoostPercent: Int,
    isAudioPlayer: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val safeMax = maxSystemVolume.coerceAtLeast(1)
    val safeVol = systemVolume.coerceIn(0, safeMax)
    val sysPercent = if (isMuted || safeVol <= 0) {
        0
    } else {
        (safeFraction(safeVol, safeMax) * 100f).safeRoundToInt(0).coerceIn(0, 100)
    }
    val safeBoost = volumeBoostPercent.coerceIn(0, 300)
    val effectivePercent = when {
        isMuted || sysPercent == 0 -> 0
        safeBoost > 100 && sysPercent >= 100 -> safeBoost.coerceIn(100, 300)
        else -> ((sysPercent * safeBoost) / 100f).safeRoundToInt(sysPercent).coerceIn(0, 300)
    }
    val isBoostActive = !isMuted && effectivePercent > 100
    val fillFraction = safeFraction(
        effectivePercent.toFloat(),
        if (isBoostActive) 300f else 100f,
    ).finiteOr(0f).coerceIn(0f, 1f)

    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(
            initialOffsetY = { -it / 2 },
            animationSpec = tween(160),
        ) + fadeIn(tween(150)),
        exit = slideOutVertically(
            targetOffsetY = { -it / 2 },
            animationSpec = tween(180),
        ) + fadeOut(tween(180)),
        modifier = modifier.testTag(if (isAudioPlayer) "app_audio_volume_pill" else "app_volume_pill"),
    ) {
        if (isAudioPlayer) {
            AudioStyleVolumePill(
                sysPercent = sysPercent,
                effectivePercent = effectivePercent,
                isMuted = isMuted || sysPercent == 0,
                isBoost = isBoostActive,
                fillFraction = fillFraction,
            )
        } else {
            StandardStyleVolumePill(
                sysPercent = sysPercent,
                effectivePercent = effectivePercent,
                isMuted = isMuted || sysPercent == 0,
                isBoost = isBoostActive,
                fillFraction = fillFraction,
            )
        }
    }
}

/**
 * Compact SpeedOverlayPill-inspired volume pill for Videos, Library, Settings, and all screens.
 * Driven purely by [LocalAppTheme] tokens (no hardcoded colors).
 */
@Composable
private fun StandardStyleVolumePill(
    sysPercent: Int,
    effectivePercent: Int,
    isMuted: Boolean,
    isBoost: Boolean,
    fillFraction: Float,
) {
    val theme = LocalAppTheme.current
    val cs = theme.colors

    val accentColor by animateColorAsState(
        targetValue = when {
            isMuted -> cs.error
            isBoost -> cs.tertiary
            else -> cs.primary
        },
        animationSpec = tween(120),
        label = "app_vol_accent",
    )
    val animatedFill by animateFloatAsState(
        targetValue = fillFraction,
        animationSpec = tween(90),
        label = "app_vol_fill",
    )
    val trackColor = cs.onSurface.copy(alpha = 0.16f)
    val secondaryFill = if (isBoost) cs.primary else theme.seekSecondaryColor
    val primaryFill = if (isMuted) cs.error else if (isBoost) cs.tertiary else theme.seekActiveColor

    val icon = when {
        isMuted -> Icons.AutoMirrored.Rounded.VolumeOff
        isBoost -> Icons.Rounded.Bolt
        sysPercent < 25 -> Icons.AutoMirrored.Rounded.VolumeMute
        sysPercent < 60 -> Icons.AutoMirrored.Rounded.VolumeDown
        else -> Icons.AutoMirrored.Rounded.VolumeUp
    }

    val statusText = when {
        isMuted -> "MUTED"
        isBoost -> "BOOST $effectivePercent%"
        else -> "VOLUME"
    }

    val cornerDp = theme.shapes.bottomBarCornerDp.coerceIn(10.dp, 26.dp)
    val borderW = (theme.shapes.cardBorderWidthDp + 0.2.dp).coerceIn(1.dp, 1.8.dp)

    Surface(
        color = cs.surfaceContainerHigh.copy(alpha = 0.94f),
        contentColor = cs.onSurface,
        shape = RoundedCornerShape(cornerDp),
        border = BorderStroke(borderW, accentColor.copy(alpha = 0.72f)),
        shadowElevation = 8.dp,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = if (isMuted) "Muted" else "Volume $effectivePercent%",
                    tint = accentColor,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelMedium,
                    fontFamily = theme.typeTokens.bodyFamily,
                    color = accentColor,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                )
                Spacer(Modifier.width(2.dp))
                Text(
                    text = "$effectivePercent%",
                    style = MaterialTheme.typography.labelLarge,
                    fontFamily = theme.typeTokens.headingFamily,
                    color = cs.onSurface,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                    textAlign = TextAlign.End,
                    modifier = Modifier
                        .widthIn(min = 38.dp)
                        .testTag("app_volume_pill_percent"),
                )
            }
            Spacer(Modifier.height(7.dp))
            Box(
                modifier = Modifier
                    .width(156.dp)
                    .height(6.dp)
                    .drawBehind {
                        val h = size.height.coerceAtLeast(3f)
                        val w = size.width.coerceAtLeast(1f)
                        val r = CornerRadius(h * 0.5f, h * 0.5f)
                        drawRoundRect(
                            color = trackColor,
                            topLeft = Offset.Zero,
                            size = Size(w, h),
                            cornerRadius = r,
                        )
                        val fw = (w * animatedFill.finiteOr(0f).coerceIn(0f, 1f)).coerceIn(0f, w)
                        if (fw > 2f) {
                            drawRoundRect(
                                brush = Brush.horizontalGradient(
                                    colors = listOf(secondaryFill, primaryFill),
                                    startX = 0f,
                                    endX = fw,
                                ),
                                topLeft = Offset.Zero,
                                size = Size(fw, h),
                                cornerRadius = r,
                            )
                        }
                        if (isBoost) {
                            val markX = w * (1f / 3f)
                            drawLine(
                                color = cs.onSurface.copy(alpha = 0.72f),
                                start = Offset(markX, 0f),
                                end = Offset(markX, h),
                                strokeWidth = 1.5.dp.toPx(),
                            )
                        }
                    },
            )
        }
    }
}

/**
 * Distinct Audio-Player volume pill with circular theme icon badge, serif/theme heading
 * percentage, and 10 segmented equalizer-style bars driven strictly by [LocalAppTheme].
 */
@Composable
private fun AudioStyleVolumePill(
    sysPercent: Int,
    effectivePercent: Int,
    isMuted: Boolean,
    isBoost: Boolean,
    fillFraction: Float,
) {
    val theme = LocalAppTheme.current
    val cs = theme.colors

    val badgeBg by animateColorAsState(
        targetValue = when {
            isMuted -> cs.error
            isBoost -> cs.tertiary
            else -> theme.accentSecondary
        },
        animationSpec = tween(120),
        label = "audio_vol_badge_bg",
    )
    val badgeFg = when {
        isMuted -> cs.onError
        isBoost -> cs.onTertiary
        else -> cs.onSecondary
    }
    val icon = when {
        isMuted -> Icons.AutoMirrored.Rounded.VolumeOff
        isBoost -> Icons.Rounded.Bolt
        sysPercent < 25 -> Icons.AutoMirrored.Rounded.VolumeMute
        sysPercent < 60 -> Icons.AutoMirrored.Rounded.VolumeDown
        else -> Icons.Rounded.GraphicEq
    }

    val barCount = 10
    val litCount = if (isMuted) 0 else (fillFraction * barCount).safeRoundToInt(0).coerceIn(1, barCount)
    val cornerDp = theme.shapes.cardCornerDp.coerceIn(12.dp, 26.dp)
    val borderColor = if (isMuted) cs.error.copy(alpha = 0.78f) else theme.accentSecondary.copy(alpha = 0.75f)

    Surface(
        color = theme.cardColor.copy(alpha = 0.96f),
        contentColor = cs.onSurface,
        shape = RoundedCornerShape(cornerDp),
        border = BorderStroke(1.5.dp, borderColor),
        shadowElevation = 10.dp,
    ) {
        Row(
            modifier = Modifier.padding(start = 10.dp, end = 16.dp, top = 9.dp, bottom = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(badgeBg),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = if (isMuted) "Muted" else "Audio Volume $effectivePercent%",
                    tint = badgeFg,
                    modifier = Modifier.size(18.dp),
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = when {
                            isMuted -> "AUDIO MUTED"
                            isBoost -> "AUDIO BOOST"
                            else -> "AUDIO VOLUME"
                        },
                        fontSize = 10.sp,
                        fontFamily = theme.typeTokens.bodyFamily,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isMuted) cs.error else theme.accentSecondary,
                        maxLines = 1,
                        softWrap = false,
                    )
                    Text(
                        text = "$effectivePercent%",
                        fontSize = 15.sp,
                        fontFamily = theme.typeTokens.headingFamily,
                        fontWeight = theme.typeTokens.headingWeight,
                        color = cs.onSurface,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.testTag("app_volume_pill_percent"),
                    )
                }

                // Segmented equalizer-bar level meter (distinct from video horizontal track)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.Bottom,
                    modifier = Modifier.height(14.dp),
                ) {
                    for (i in 1..barCount) {
                        val active = i <= litCount
                        val barColor by animateColorAsState(
                            targetValue = when {
                                !active -> cs.onSurface.copy(alpha = 0.14f)
                                isBoost && i > 4 -> cs.tertiary
                                i > 7 -> theme.accentSecondary
                                else -> cs.primary
                            },
                            animationSpec = tween(90),
                            label = "audio_eq_bar_$i",
                        )
                        val barHeight = (5f + (i * 0.9f)).dp
                        Box(
                            modifier = Modifier
                                .width(6.dp)
                                .height(barHeight)
                                .clip(RoundedCornerShape(3.dp))
                                .background(barColor),
                        )
                    }
                }
            }
        }
    }
}
