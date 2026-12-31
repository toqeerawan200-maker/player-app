package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material.icons.rounded.VolumeDown
import androidx.compose.material.icons.rounded.VolumeMute
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.util.finiteOr
import com.example.ui.util.safeFraction
import com.example.ui.util.safeRoundToInt

/**
 * Slim vertical centre-screen indicator with NO background box or border card.
 * Features gradient fill, soft glow via drawBehind, smooth animated fill,
 * subtle pulse when boost >100% is active, dynamic icons, and fade-in 150ms / fade-out 800ms.
 */
@Composable
fun VerticalCentreLevelBar(
    icon: ImageVector,
    fraction: Float,
    percentText: String,
    accentColor: Color,
    isBoost: Boolean = false,
    boostThresholdFraction: Float? = null,
    contentDescription: String? = null,
    modifier: Modifier = Modifier,
) {
    val safeTarget = fraction.finiteOr(0f).coerceIn(0f, 1f)
    val animatedFrac by animateFloatAsState(
        targetValue = safeTarget,
        animationSpec = tween(durationMillis = 90),
        label = "hud_level_fill",
    )

    val boostPulse = if (isBoost) {
        val transition = rememberInfiniteTransition(label = "hud_boost_pulse")
        transition.animateFloat(
            initialValue = 1.0f,
            targetValue = 1.08f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 480, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "hud_boost_scale",
        ).value
    } else {
        1.0f
    }

    val textShadow = Shadow(
        color = Color.Black.copy(alpha = 0.88f),
        offset = Offset(0f, 1.5f),
        blurRadius = 6f,
    )
    val topGradColor = if (isBoost) accentColor else accentColor.copy(alpha = 0.92f)
    val bottomGradColor = accentColor.copy(alpha = 0.62f)

    Column(
        modifier = modifier
            .padding(vertical = 8.dp)
            .testTag("vertical_centre_level_bar"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (isBoost) accentColor else Color.White,
            modifier = Modifier
                .size(26.dp)
                .graphicsLayer {
                    scaleX = boostPulse
                    scaleY = boostPulse
                },
        )

        // Slim vertical rounded track with soft ambient glow — NO card/box behind it
        Box(
            modifier = Modifier
                .width(10.dp)
                .height(152.dp)
                .drawBehind {
                    val glowPad = if (isBoost) 12.dp.toPx() else 8.dp.toPx()
                    drawRoundRect(
                        color = accentColor.copy(alpha = if (isBoost) 0.28f else 0.16f),
                        topLeft = Offset(-glowPad * 0.5f, -glowPad * 0.5f),
                        size = Size(size.width + glowPad, size.height + glowPad),
                        cornerRadius = CornerRadius(size.width + glowPad, size.width + glowPad),
                    )
                }
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.26f)),
            contentAlignment = Alignment.BottomCenter,
        ) {
            val fillFrac = animatedFrac.finiteOr(0f).coerceIn(0f, 1f)
            if (fillFrac > 0.005f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(fillFrac)
                        .clip(CircleShape)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(topGradColor, bottomGradColor),
                            ),
                        ),
                )
            }
            if (boostThresholdFraction != null && boostThresholdFraction in 0.05f..0.95f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(boostThresholdFraction),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp)
                            .background(Color.White.copy(alpha = 0.90f)),
                    )
                }
            }
        }

        Text(
            text = percentText,
            style = TextStyle(
                color = if (isBoost) accentColor else Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                shadow = textShadow,
            ),
            maxLines = 1,
            softWrap = false,
            modifier = Modifier
                .graphicsLayer {
                    scaleX = if (isBoost) boostPulse else 1f
                    scaleY = if (isBoost) boostPulse else 1f
                }
                .testTag("custom_volume_percent"),
        )
    }
}

/**
 * Slim vertical centre volume HUD replacing the old horizontal box popup.
 * Fade in 150ms, fade out 800ms. Boost >100% switches accent color with a subtle pulse.
 */
@Composable
fun CustomVolumeHud(
    visible: Boolean,
    systemVolume: Int,
    maxSystemVolume: Int,
    isMuted: Boolean,
    volumeBoostPercent: Int,
    onVolumeChange: (Int) -> Unit,
    onBoostChange: (Int) -> Unit,
    onToggleMute: () -> Unit,
    onBoostDrag: ((Int) -> Unit)? = null,
    onBoostCommit: ((Int) -> Unit)? = null,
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
    val barFraction = safeFraction(effectivePercent.toFloat(), if (isBoostActive) 300f else 100f)

    val colorScheme = MaterialTheme.colorScheme
    val accentColor = when {
        isMuted || sysPercent == 0 -> colorScheme.error
        effectivePercent >= 201 -> colorScheme.error
        isBoostActive -> colorScheme.secondary
        else -> colorScheme.primary
    }
    val icon = when {
        isMuted || sysPercent == 0 -> Icons.Rounded.VolumeOff
        isBoostActive -> Icons.Rounded.Bolt
        sysPercent < 25 -> Icons.Rounded.VolumeMute
        sysPercent < 60 -> Icons.Rounded.VolumeDown
        else -> Icons.Rounded.VolumeUp
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(150)),
        exit = fadeOut(tween(800)),
        modifier = modifier.testTag("custom_volume_hud"),
    ) {
        VerticalCentreLevelBar(
            icon = icon,
            fraction = barFraction,
            percentText = "$effectivePercent%",
            accentColor = accentColor,
            isBoost = isBoostActive,
            boostThresholdFraction = if (isBoostActive) 1f / 3f else null,
            contentDescription = if (isMuted) "Muted" else "Volume $effectivePercent%",
        )
    }
}

/**
 * Convenience wrapper for brightness using the exact same slim vertical centre bar style,
 * with dynamic icon (moon / low sun / high sun).
 */
@Composable
fun VerticalBrightnessBar(
    brightness: Float,
    modifier: Modifier = Modifier,
) {
    val safe = brightness.finiteOr(0.5f).coerceIn(0f, 1f)
    val pct = (safe * 100f).safeRoundToInt(50).coerceIn(0, 100)
    val icon = when {
        safe < 0.22f -> Icons.Rounded.Bedtime
        safe < 0.65f -> Icons.Rounded.BrightnessMedium
        else -> Icons.Rounded.BrightnessHigh
    }
    val accent = when {
        safe < 0.22f -> Color(0xFFFFB74D)
        else -> MaterialTheme.colorScheme.tertiary
    }
    VerticalCentreLevelBar(
        icon = icon,
        fraction = safe,
        percentText = "$pct%",
        accentColor = accent,
        isBoost = false,
        contentDescription = "Brightness $pct%",
        modifier = modifier,
    )
}
