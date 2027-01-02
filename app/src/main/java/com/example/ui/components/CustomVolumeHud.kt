package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeMute
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AppTheme
import com.example.ui.theme.AppThemeId
import com.example.ui.theme.LocalAppTheme
import com.example.ui.util.finiteOr
import com.example.ui.util.safeFraction
import com.example.ui.util.safeRoundToInt

@Immutable
private data class ThemeLevelIndicatorStyle(
    val panelColor: Color,
    val panelCorner: Dp,
    val borderColor: Color,
    val borderWidth: Dp,
    val trackColor: Color,
    val trackThickness: Dp,
    val trackCornerRatio: Float, // 0.5f = capsule pill, smaller = sharper architectural bar
    val fillTop: Color,
    val fillBottom: Color,
    val glowColor: Color,
    val glowSpreadDp: Dp,
    val glowAlpha: Float,
    val thumbColor: Color,
    val thumbCoreColor: Color,
    val iconTint: Color,
    val textColor: Color,
    val emblemIcon: ImageVector? = null,
)

private fun resolveThemeIndicatorStyle(
    theme: AppTheme,
    accentOverride: Color?,
    isBoost: Boolean,
): ThemeLevelIndicatorStyle {
    val primary = accentOverride ?: theme.colors.primary
    val secondary = theme.accentSecondary
    val boostTop = Color(0xFFFFB74D)
    val boostBottom = Color(0xFFFF7043)

    val base = when (theme.id) {
        AppThemeId.RAMADAN_NIGHTS -> ThemeLevelIndicatorStyle(
            panelColor = Color(0xFF141022).copy(alpha = 0.75f),
            panelCorner = 24.dp,
            borderColor = Color(0xFFF6C453).copy(alpha = 0.50f),
            borderWidth = 1.dp,
            trackColor = Color(0xFFF6C453).copy(alpha = 0.18f),
            trackThickness = 8.dp,
            trackCornerRatio = 0.5f,
            fillTop = Color(0xFFFFDF80),
            fillBottom = Color(0xFFD4942A),
            glowColor = Color(0xFFF6C453),
            glowSpreadDp = 7.dp,
            glowAlpha = 0.28f,
            thumbColor = Color(0xFFFFF3C4),
            thumbCoreColor = Color(0xFFD4942A),
            iconTint = Color(0xFFFFDF80),
            textColor = Color(0xFFFFF6DC),
            emblemIcon = Icons.Rounded.NightsStay,
        )
        AppThemeId.MADINAH_EMERALD -> ThemeLevelIndicatorStyle(
            panelColor = Color(0xFF061E18).copy(alpha = 0.74f),
            panelCorner = 22.dp,
            borderColor = Color(0xFF34D399).copy(alpha = 0.42f),
            borderWidth = 1.dp,
            trackColor = Color.White.copy(alpha = 0.20f),
            trackThickness = 8.dp,
            trackCornerRatio = 0.5f,
            fillTop = Color(0xFF5EEAD4),
            fillBottom = Color(0xFF059669),
            glowColor = Color(0xFF10B981),
            glowSpreadDp = 6.dp,
            glowAlpha = 0.26f,
            thumbColor = Color(0xFFECFDF5),
            thumbCoreColor = Color(0xFF059669),
            iconTint = Color(0xFF6EE7B7),
            textColor = Color.White,
        )
        AppThemeId.AMOLED_PURE -> ThemeLevelIndicatorStyle(
            panelColor = Color.Black.copy(alpha = 0.74f),
            panelCorner = 18.dp,
            borderColor = Color.White.copy(alpha = 0.26f),
            borderWidth = 0.8.dp,
            trackColor = Color.White.copy(alpha = 0.22f),
            trackThickness = 4.5.dp,
            trackCornerRatio = 0.5f,
            fillTop = Color.White,
            fillBottom = Color.White.copy(alpha = 0.82f),
            glowColor = Color.White,
            glowSpreadDp = 2.dp,
            glowAlpha = 0.12f,
            thumbColor = Color.White,
            thumbCoreColor = Color.Black,
            iconTint = Color.White,
            textColor = Color.White,
        )
        AppThemeId.NEON_GLASS -> ThemeLevelIndicatorStyle(
            panelColor = Color(0xFF071626).copy(alpha = 0.73f),
            panelCorner = 20.dp,
            borderColor = Color(0xFF22D3EE).copy(alpha = 0.55f),
            borderWidth = 1.dp,
            trackColor = Color(0xFF22D3EE).copy(alpha = 0.18f),
            trackThickness = 7.dp,
            trackCornerRatio = 0.5f,
            fillTop = Color(0xFF67E8F9),
            fillBottom = Color(0xFF06B6D4),
            glowColor = Color(0xFF00F0FF),
            glowSpreadDp = 9.dp,
            glowAlpha = 0.38f,
            thumbColor = Color(0xFFECFEFF),
            thumbCoreColor = Color(0xFF06B6D4),
            iconTint = Color(0xFF67E8F9),
            textColor = Color(0xFFECFEFF),
        )
        AppThemeId.MAKKAH_NIGHT -> ThemeLevelIndicatorStyle(
            panelColor = Color(0xFF09090B).copy(alpha = 0.75f),
            panelCorner = 6.dp,
            borderColor = Color(0xFFD4AF37).copy(alpha = 0.46f),
            borderWidth = 1.dp,
            trackColor = Color.White.copy(alpha = 0.20f),
            trackThickness = 5.5.dp,
            trackCornerRatio = 0.15f,
            fillTop = Color(0xFFE5C158),
            fillBottom = Color(0xFF9C7A1F),
            glowColor = Color(0xFFD4AF37),
            glowSpreadDp = 4.dp,
            glowAlpha = 0.20f,
            thumbColor = Color(0xFFFFF5D1),
            thumbCoreColor = Color(0xFF9C7A1F),
            iconTint = Color(0xFFE5C158),
            textColor = Color.White,
        )
        AppThemeId.OTTOMAN_ROYAL -> ThemeLevelIndicatorStyle(
            panelColor = Color(0xFF0B1528).copy(alpha = 0.74f),
            panelCorner = 18.dp,
            borderColor = Color(0xFFE0B450).copy(alpha = 0.48f),
            borderWidth = 1.dp,
            trackColor = Color.White.copy(alpha = 0.18f),
            trackThickness = 7.5.dp,
            trackCornerRatio = 0.45f,
            fillTop = Color(0xFFEBC86D),
            fillBottom = Color(0xFF9B2C3B),
            glowColor = Color(0xFFE0B450),
            glowSpreadDp = 5.dp,
            glowAlpha = 0.24f,
            thumbColor = Color(0xFFFFF4D6),
            thumbCoreColor = Color(0xFF9B2C3B),
            iconTint = Color(0xFFEBC86D),
            textColor = Color(0xFFFFF8E8),
        )
        AppThemeId.QIBLA_GOLD -> ThemeLevelIndicatorStyle(
            panelColor = Color(0xFF14110B).copy(alpha = 0.75f),
            panelCorner = 12.dp,
            borderColor = Color(0xFFD9A441).copy(alpha = 0.50f),
            borderWidth = 1.dp,
            trackColor = Color(0xFFD9A441).copy(alpha = 0.20f),
            trackThickness = 6.5.dp,
            trackCornerRatio = 0.25f,
            fillTop = Color(0xFFF3C86A),
            fillBottom = Color(0xFFB37A1E),
            glowColor = Color(0xFFD9A441),
            glowSpreadDp = 6.dp,
            glowAlpha = 0.26f,
            thumbColor = Color(0xFFFFF1C9),
            thumbCoreColor = Color(0xFFB37A1E),
            iconTint = Color(0xFFF3C86A),
            textColor = Color.White,
        )
        AppThemeId.LAYLAT_AL_QADR -> ThemeLevelIndicatorStyle(
            panelColor = Color(0xFF0B1028).copy(alpha = 0.75f),
            panelCorner = 24.dp,
            borderColor = Color(0xFFA78BFA).copy(alpha = 0.50f),
            borderWidth = 1.dp,
            trackColor = Color(0xFFC4B5FD).copy(alpha = 0.20f),
            trackThickness = 7.dp,
            trackCornerRatio = 0.5f,
            fillTop = Color(0xFFE0E7FF),
            fillBottom = Color(0xFF7C3AED),
            glowColor = Color(0xFFA78BFA),
            glowSpreadDp = 8.dp,
            glowAlpha = 0.34f,
            thumbColor = Color.White,
            thumbCoreColor = Color(0xFF7C3AED),
            iconTint = Color(0xFFD8B4FE),
            textColor = Color.White,
            emblemIcon = Icons.Rounded.NightsStay,
        )
        AppThemeId.ANDALUS -> ThemeLevelIndicatorStyle(
            panelColor = Color(0xFF1A1412).copy(alpha = 0.73f),
            panelCorner = 22.dp,
            borderColor = Color(0xFF2DD4BF).copy(alpha = 0.46f),
            borderWidth = 1.dp,
            trackColor = Color.White.copy(alpha = 0.20f),
            trackThickness = 7.5.dp,
            trackCornerRatio = 0.5f,
            fillTop = Color(0xFF2DD4BF),
            fillBottom = Color(0xFFD97757),
            glowColor = Color(0xFF2DD4BF),
            glowSpreadDp = 5.dp,
            glowAlpha = 0.22f,
            thumbColor = Color(0xFFFFF7ED),
            thumbCoreColor = Color(0xFFD97757),
            iconTint = Color(0xFF5EEAD4),
            textColor = Color.White,
        )
        AppThemeId.SUNSET -> ThemeLevelIndicatorStyle(
            panelColor = Color(0xFF1E0F1D).copy(alpha = 0.73f),
            panelCorner = 24.dp,
            borderColor = Color(0xFFFB923C).copy(alpha = 0.46f),
            borderWidth = 1.dp,
            trackColor = Color.White.copy(alpha = 0.18f),
            trackThickness = 8.dp,
            trackCornerRatio = 0.5f,
            fillTop = Color(0xFFFBBF24),
            fillBottom = Color(0xFFDB2777),
            glowColor = Color(0xFFFB7185),
            glowSpreadDp = 7.dp,
            glowAlpha = 0.28f,
            thumbColor = Color(0xFFFFFBEB),
            thumbCoreColor = Color(0xFFDB2777),
            iconTint = Color(0xFFFDBA74),
            textColor = Color.White,
        )
        AppThemeId.OCEAN -> ThemeLevelIndicatorStyle(
            panelColor = Color(0xFF061B2A).copy(alpha = 0.73f),
            panelCorner = 24.dp,
            borderColor = Color(0xFF38BDF8).copy(alpha = 0.46f),
            borderWidth = 1.dp,
            trackColor = Color.White.copy(alpha = 0.20f),
            trackThickness = 8.dp,
            trackCornerRatio = 0.5f,
            fillTop = Color(0xFF7DD3FC),
            fillBottom = Color(0xFF0284C7),
            glowColor = Color(0xFF38BDF8),
            glowSpreadDp = 6.dp,
            glowAlpha = 0.26f,
            thumbColor = Color(0xFFF0F9FF),
            thumbCoreColor = Color(0xFF0284C7),
            iconTint = Color(0xFF7DD3FC),
            textColor = Color.White,
        )
        AppThemeId.HAJJ_ARAFAH -> ThemeLevelIndicatorStyle(
            panelColor = Color(0xFF101012).copy(alpha = 0.74f),
            panelCorner = 8.dp,
            borderColor = Color(0xFFEAB308).copy(alpha = 0.45f),
            borderWidth = 1.dp,
            trackColor = Color.White.copy(alpha = 0.22f),
            trackThickness = 6.dp,
            trackCornerRatio = 0.2f,
            fillTop = Color(0xFFFDE047),
            fillBottom = Color.White,
            glowColor = Color(0xFFEAB308),
            glowSpreadDp = 4.dp,
            glowAlpha = 0.18f,
            thumbColor = Color.White,
            thumbCoreColor = Color(0xFFCA8A04),
            iconTint = Color(0xFFFDE047),
            textColor = Color.White,
        )
        AppThemeId.EID_UL_FITR -> ThemeLevelIndicatorStyle(
            panelColor = Color(0xFF0E1D24).copy(alpha = 0.72f),
            panelCorner = 26.dp,
            borderColor = secondary.copy(alpha = 0.48f),
            borderWidth = 1.dp,
            trackColor = Color.White.copy(alpha = 0.20f),
            trackThickness = 8.5.dp,
            trackCornerRatio = 0.5f,
            fillTop = Color(0xFF5EEAD4),
            fillBottom = secondary,
            glowColor = primary,
            glowSpreadDp = 6.dp,
            glowAlpha = 0.26f,
            thumbColor = Color.White,
            thumbCoreColor = primary,
            iconTint = Color(0xFF99F6E4),
            textColor = Color.White,
        )
        AppThemeId.EID_UL_ADHA -> ThemeLevelIndicatorStyle(
            panelColor = Color(0xFF181410).copy(alpha = 0.74f),
            panelCorner = 14.dp,
            borderColor = primary.copy(alpha = 0.45f),
            borderWidth = 1.dp,
            trackColor = Color.White.copy(alpha = 0.20f),
            trackThickness = 7.dp,
            trackCornerRatio = 0.3f,
            fillTop = primary,
            fillBottom = secondary,
            glowColor = primary,
            glowSpreadDp = 5.dp,
            glowAlpha = 0.22f,
            thumbColor = Color.White,
            thumbCoreColor = primary,
            iconTint = Color.White,
            textColor = Color.White,
        )
        AppThemeId.JUMUAH_MUBARAK,
        AppThemeId.NOOR_LIGHT,
        AppThemeId.HIJAZ_SAND,
        AppThemeId.MATERIAL_YOU,
        -> ThemeLevelIndicatorStyle(
            panelColor = Color.Black.copy(alpha = 0.72f),
            panelCorner = 22.dp,
            borderColor = primary.copy(alpha = 0.42f),
            borderWidth = 1.dp,
            trackColor = Color.White.copy(alpha = 0.22f),
            trackThickness = 7.dp,
            trackCornerRatio = 0.5f,
            fillTop = primary.copy(alpha = 0.98f),
            fillBottom = secondary.copy(alpha = 0.85f),
            glowColor = primary,
            glowSpreadDp = 5.dp,
            glowAlpha = 0.22f,
            thumbColor = Color.White,
            thumbCoreColor = primary,
            iconTint = Color.White,
            textColor = Color.White,
        )
    }

    return if (isBoost) {
        base.copy(
            borderColor = boostTop.copy(alpha = 0.72f),
            fillTop = boostTop,
            fillBottom = boostBottom,
            glowColor = boostTop,
            glowAlpha = (base.glowAlpha + 0.14f).coerceAtMost(0.45f),
            iconTint = boostTop,
            textColor = boostTop,
        )
    } else if (accentOverride != null) {
        base.copy(
            borderColor = accentOverride.copy(alpha = 0.50f),
            fillTop = accentOverride,
            glowColor = accentOverride,
            iconTint = accentOverride,
        )
    } else {
        base
    }
}

/**
 * Centered translucent level indicator panel shared by:
 * - Hardware volume buttons (center of player)
 * - Player volume gesture (center of player)
 * - Player brightness gesture (center of player)
 *
 * Uses a ~36-42% translucent blur-free surface with zero heavy shadow so the video shows through,
 * plus per-theme track shape, gradient fill, glow, and emblem icon.
 */
@Composable
fun VerticalCentreLevelBar(
    icon: ImageVector,
    fraction: Float,
    percentText: String,
    accentColor: Color,
    isBoost: Boolean = false,
    isInteracting: Boolean = false,
    horizontal: Boolean = false,
    boostThresholdFraction: Float? = null,
    contentDescription: String? = null,
    useThemeEmblem: Boolean = true,
    slimMode: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val activeTheme = LocalAppTheme.current
    val style = remember(activeTheme.id, accentColor, isBoost) {
        resolveThemeIndicatorStyle(
            theme = activeTheme,
            accentOverride = accentColor.takeIf { it != activeTheme.colors.primary },
            isBoost = isBoost,
        )
    }

    val safeTarget = fraction.finiteOr(0f).coerceIn(0f, 1f)
    val animatedFrac by animateFloatAsState(
        targetValue = safeTarget,
        animationSpec = tween(durationMillis = if (slimMode) 65 else 80, easing = FastOutSlowInEasing),
        label = "hud_level_fill",
    )
    val thumbDiameterDp by animateDpAsState(
        targetValue = if (isInteracting) {
            (style.trackThickness + 6.dp).coerceIn(11.dp, 16.dp)
        } else {
            (style.trackThickness + 3.dp).coerceIn(9.dp, 13.dp)
        },
        animationSpec = tween(durationMillis = 100),
        label = "hud_thumb_size",
    )

    val boostPulse = if (isBoost) {
        val transition = rememberInfiniteTransition(label = "hud_boost_pulse")
        transition.animateFloat(
            initialValue = 1.0f,
            targetValue = 1.07f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 460, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "hud_boost_scale",
        ).value
    } else {
        1.0f
    }

    val glowColor = style.glowColor.copy(
        alpha = if (isInteracting) style.glowAlpha else (style.glowAlpha * 0.75f),
    )

    Surface(
        shape = RoundedCornerShape(if (slimMode) 24.dp else style.panelCorner),
        color = if (slimMode) style.panelColor.copy(alpha = 0.73f) else style.panelColor,
        contentColor = style.textColor,
        shadowElevation = 0.dp,
        border = BorderStroke(width = style.borderWidth, color = style.borderColor),
        modifier = modifier.testTag("vertical_centre_level_bar"),
    ) {
        if (horizontal) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = style.iconTint,
                    modifier = Modifier
                        .size(20.dp)
                        .graphicsLayer {
                            scaleX = boostPulse
                            scaleY = boostPulse
                        },
                )
                Box(
                    modifier = Modifier
                        .width(136.dp)
                        .height(20.dp)
                        .drawBehind {
                            val trackH = style.trackThickness.toPx().coerceAtLeast(3f)
                            val usableW = (size.width - thumbDiameterDp.toPx()).coerceAtLeast(1f)
                            val startX = (size.width - usableW) * 0.5f
                            val topY = (size.height - trackH) * 0.5f
                            val cy = size.height * 0.5f
                            val cornerR = (trackH * style.trackCornerRatio).coerceAtLeast(1f)
                            val corner = CornerRadius(cornerR, cornerR)
                            val fillFrac = animatedFrac.finiteOr(0f).coerceIn(0f, 1f)
                            val fillW = (usableW * fillFrac).coerceIn(0f, usableW)

                            drawRoundRect(
                                color = style.trackColor,
                                topLeft = Offset(startX, topY),
                                size = Size(usableW, trackH),
                                cornerRadius = corner,
                            )

                            if (fillW > 2f) {
                                val glowPad = style.glowSpreadDp.toPx()
                                if (style.glowAlpha > 0.01f) {
                                    drawRoundRect(
                                        color = glowColor,
                                        topLeft = Offset(startX - glowPad * 0.35f, topY - glowPad * 0.5f),
                                        size = Size(fillW + glowPad * 0.7f, trackH + glowPad),
                                        cornerRadius = CornerRadius(trackH + glowPad, trackH + glowPad),
                                    )
                                }
                                drawRoundRect(
                                    brush = Brush.horizontalGradient(
                                        colors = listOf(style.fillBottom, style.fillTop),
                                        startX = startX,
                                        endX = startX + fillW,
                                    ),
                                    topLeft = Offset(startX, topY),
                                    size = Size(fillW, trackH),
                                    cornerRadius = corner,
                                )
                            }

                            if (boostThresholdFraction != null && boostThresholdFraction in 0.05f..0.95f) {
                                val tx = startX + usableW * boostThresholdFraction
                                drawLine(
                                    color = Color.White.copy(alpha = 0.85f),
                                    start = Offset(tx, topY - 2f),
                                    end = Offset(tx, topY + trackH + 2f),
                                    strokeWidth = 1.5.dp.toPx(),
                                )
                            }

                            val thumbX = (startX + fillW).coerceIn(startX, startX + usableW)
                            val thumbR = (thumbDiameterDp.toPx() * 0.5f).coerceAtLeast(4f)
                            if (style.glowAlpha > 0.01f) {
                                drawCircle(
                                    color = glowColor,
                                    radius = thumbR * 1.4f,
                                    center = Offset(thumbX, cy),
                                )
                            }
                            drawCircle(
                                color = style.thumbColor,
                                radius = thumbR,
                                center = Offset(thumbX, cy),
                            )
                            drawCircle(
                                color = style.thumbCoreColor,
                                radius = thumbR * 0.42f,
                                center = Offset(thumbX, cy),
                            )
                        },
                )
                Text(
                    text = percentText,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = style.textColor,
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
        } else {
            Column(
                modifier = if (slimMode) {
                    Modifier
                        .width(48.dp)
                        .padding(horizontal = 4.dp, vertical = 10.dp)
                } else {
                    Modifier
                        .widthIn(min = 66.dp)
                        .padding(horizontal = 12.dp, vertical = 12.dp)
                },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(if (slimMode) 6.dp else 8.dp),
            ) {
                if (useThemeEmblem && style.emblemIcon != null) {
                    Icon(
                        imageVector = style.emblemIcon,
                        contentDescription = null,
                        tint = style.iconTint.copy(alpha = 0.88f),
                        modifier = Modifier.size(if (slimMode) 10.dp else 12.dp),
                    )
                }
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = style.iconTint,
                    modifier = Modifier
                        .size(if (slimMode) 18.dp else 21.dp)
                        .graphicsLayer {
                            scaleX = boostPulse
                            scaleY = boostPulse
                        },
                )

                Box(
                    modifier = Modifier
                        .width(if (slimMode) 18.dp else 22.dp)
                        .height(if (slimMode) 124.dp else 132.dp)
                        .drawBehind {
                            val trackW = style.trackThickness.toPx().coerceAtLeast(3f)
                            val usableH = (size.height - thumbDiameterDp.toPx()).coerceAtLeast(1f)
                            val topPad = (size.height - usableH) * 0.5f
                            val leftX = (size.width - trackW) * 0.5f
                            val cx = size.width * 0.5f
                            val cornerR = (trackW * style.trackCornerRatio).coerceAtLeast(1f)
                            val corner = CornerRadius(cornerR, cornerR)
                            val fillFrac = animatedFrac.finiteOr(0f).coerceIn(0f, 1f)
                            val fillH = (usableH * fillFrac).coerceIn(0f, usableH)
                            val bottomY = topPad + usableH
                            val fillTopY = bottomY - fillH

                            drawRoundRect(
                                color = style.trackColor,
                                topLeft = Offset(leftX, topPad),
                                size = Size(trackW, usableH),
                                cornerRadius = corner,
                            )

                            if (fillH > 2f) {
                                val glowPad = style.glowSpreadDp.toPx()
                                if (style.glowAlpha > 0.01f) {
                                    drawRoundRect(
                                        color = glowColor,
                                        topLeft = Offset(leftX - glowPad * 0.5f, fillTopY - glowPad * 0.3f),
                                        size = Size(trackW + glowPad, fillH + glowPad * 0.6f),
                                        cornerRadius = CornerRadius(trackW + glowPad, trackW + glowPad),
                                    )
                                }
                                drawRoundRect(
                                    brush = Brush.verticalGradient(
                                        colors = listOf(style.fillTop, style.fillBottom),
                                        startY = fillTopY,
                                        endY = bottomY,
                                    ),
                                    topLeft = Offset(leftX, fillTopY),
                                    size = Size(trackW, fillH),
                                    cornerRadius = corner,
                                )
                            }

                            if (boostThresholdFraction != null && boostThresholdFraction in 0.05f..0.95f) {
                                val ty = bottomY - usableH * boostThresholdFraction
                                drawLine(
                                    color = Color.White.copy(alpha = 0.85f),
                                    start = Offset(leftX - 2f, ty),
                                    end = Offset(leftX + trackW + 2f, ty),
                                    strokeWidth = 1.5.dp.toPx(),
                                )
                            }

                            val thumbY = fillTopY.coerceIn(topPad, bottomY)
                            val thumbR = (thumbDiameterDp.toPx() * 0.5f).coerceAtLeast(4f)
                            if (style.glowAlpha > 0.01f) {
                                drawCircle(
                                    color = glowColor,
                                    radius = thumbR * 1.4f,
                                    center = Offset(cx, thumbY),
                                )
                            }
                            drawCircle(
                                color = style.thumbColor,
                                radius = thumbR,
                                center = Offset(cx, thumbY),
                            )
                            drawCircle(
                                color = style.thumbCoreColor,
                                radius = thumbR * 0.42f,
                                center = Offset(cx, thumbY),
                            )
                        },
                )

                Text(
                    text = percentText,
                    fontSize = if (slimMode) {
                        if (percentText.length >= 4) 10.sp else 11.sp
                    } else 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = style.textColor,
                    maxLines = 1,
                    softWrap = false,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .graphicsLayer {
                            scaleX = if (isBoost) boostPulse else 1f
                            scaleY = if (isBoost) boostPulse else 1f
                        }
                        .testTag("custom_volume_percent"),
                )
            }
        }
    }
}

/**
 * Hardware volume button HUD panel:
 * - Centered horizontally and vertically on the player video area
 * - Translucent blur-free theme-specific surface (35–42% opacity, no heavy shadow)
 * - Fades in over 150ms and out ~800ms after the last change.
 */
@Composable
fun CustomVolumeHud(
    visible: Boolean,
    systemVolume: Int,
    maxSystemVolume: Int,
    isMuted: Boolean,
    volumeBoostPercent: Int,
    horizontal: Boolean = false,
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
        isBoostActive -> Color(0xFFFFB74D)
        else -> colorScheme.primary
    }
    val icon = when {
        isMuted || sysPercent == 0 -> Icons.AutoMirrored.Rounded.VolumeOff
        isBoostActive -> Icons.Rounded.Bolt
        sysPercent < 25 -> Icons.AutoMirrored.Rounded.VolumeMute
        sysPercent < 60 -> Icons.AutoMirrored.Rounded.VolumeDown
        else -> Icons.AutoMirrored.Rounded.VolumeUp
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(150)),
        exit = fadeOut(tween(160)),
        modifier = modifier.testTag("custom_volume_hud"),
    ) {
        VerticalCentreLevelBar(
            icon = icon,
            fraction = barFraction,
            percentText = "$effectivePercent%",
            accentColor = accentColor,
            isBoost = isBoostActive,
            isInteracting = visible,
            horizontal = horizontal,
            boostThresholdFraction = if (isBoostActive) 1f / 3f else null,
            contentDescription = if (isMuted) "Muted" else "Volume $effectivePercent%",
        )
    }
}

/**
 * Centered translucent brightness swipe indicator matching the active theme's volume indicator style.
 */
@Composable
fun VerticalBrightnessBar(
    brightness: Float,
    isInteracting: Boolean = true,
    slimMode: Boolean = false,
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
        safe < 0.22f -> com.example.ui.theme.WarmAmber
        else -> MaterialTheme.colorScheme.primary
    }
    VerticalCentreLevelBar(
        icon = icon,
        fraction = safe,
        percentText = "$pct%",
        accentColor = accent,
        isBoost = false,
        isInteracting = isInteracting,
        slimMode = slimMode,
        contentDescription = "Brightness $pct%",
        modifier = modifier,
    )
}

/**
 * STYLE 2 — Distinct horizontal glass capsule volume indicator used strictly for
 * player right-edge volume drag gestures (bottom-centre above the seek bar).
 * Features a circular speaker badge, horizontal gradient bar with glow & thumb, and bold percentage.
 * Intentionally distinct from [CustomVolumeHud] (centered vertical hardware-button panel).
 */
@Composable
fun GestureVolumeCapsule(
    volumePercent: Int,
    modifier: Modifier = Modifier,
) {
    val safePct = volumePercent.coerceIn(0, 300)
    val isMuted = safePct <= 0
    val isBoost = safePct > 100
    val maxScale = if (isBoost) 300f else 100f
    val targetFrac = safeFraction(safePct.toFloat(), maxScale)
    val animatedFrac by animateFloatAsState(
        targetValue = targetFrac,
        animationSpec = tween(durationMillis = 75),
        label = "gesture_capsule_fill",
    )

    val activeTheme = LocalAppTheme.current
    val style = remember(activeTheme.id, isBoost, isMuted) {
        resolveThemeIndicatorStyle(
            theme = activeTheme,
            accentOverride = when {
                isMuted -> activeTheme.colors.error
                safePct >= 201 -> activeTheme.colors.error
                isBoost -> Color(0xFFFFB74D)
                else -> null
            },
            isBoost = isBoost,
        )
    }

    val icon = when {
        isMuted -> Icons.AutoMirrored.Rounded.VolumeOff
        isBoost -> Icons.Rounded.Bolt
        safePct < 25 -> Icons.AutoMirrored.Rounded.VolumeMute
        safePct < 60 -> Icons.AutoMirrored.Rounded.VolumeDown
        else -> Icons.AutoMirrored.Rounded.VolumeUp
    }
    val badgeColor = when {
        isMuted -> activeTheme.colors.error.copy(alpha = 0.85f)
        isBoost -> Color(0xFFFF9800).copy(alpha = 0.90f)
        else -> style.fillTop.copy(alpha = 0.92f)
    }

    Surface(
        shape = RoundedCornerShape(30.dp),
        color = style.panelColor,
        contentColor = Color.White,
        shadowElevation = 0.dp,
        border = BorderStroke(1.dp, style.borderColor.copy(alpha = 0.55f)),
        modifier = modifier.testTag("gesture_volume_capsule"),
    ) {
        Row(
            modifier = Modifier.padding(start = 7.dp, end = 14.dp, top = 7.dp, bottom = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(badgeColor),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = if (isMuted) "Muted" else "Volume $safePct%",
                    tint = Color.White,
                    modifier = Modifier.size(19.dp),
                )
            }

            Box(
                modifier = Modifier
                    .width(136.dp)
                    .height(22.dp)
                    .drawBehind {
                        val trackH = 8.dp.toPx().coerceAtLeast(4f)
                        val thumbR = 6.5.dp.toPx().coerceAtLeast(5f)
                        val usableW = (size.width - thumbR * 2f).coerceAtLeast(1f)
                        val startX = thumbR
                        val topY = (size.height - trackH) * 0.5f
                        val cy = size.height * 0.5f
                        val corner = CornerRadius(trackH * 0.5f, trackH * 0.5f)
                        val fillW = (usableW * animatedFrac.finiteOr(0f).coerceIn(0f, 1f)).coerceIn(0f, usableW)

                        drawRoundRect(
                            color = Color.White.copy(alpha = 0.22f),
                            topLeft = Offset(startX, topY),
                            size = Size(usableW, trackH),
                            cornerRadius = corner,
                        )

                        if (fillW > 2f) {
                            val glowPad = 4.dp.toPx()
                            drawRoundRect(
                                color = style.glowColor.copy(alpha = style.glowAlpha.coerceAtLeast(0.20f)),
                                topLeft = Offset(startX - glowPad * 0.3f, topY - glowPad * 0.45f),
                                size = Size(fillW + glowPad * 0.6f, trackH + glowPad * 0.9f),
                                cornerRadius = CornerRadius(trackH + glowPad, trackH + glowPad),
                            )
                            drawRoundRect(
                                brush = Brush.horizontalGradient(
                                    colors = listOf(style.fillBottom, style.fillTop),
                                    startX = startX,
                                    endX = startX + fillW,
                                ),
                                topLeft = Offset(startX, topY),
                                size = Size(fillW, trackH),
                                cornerRadius = corner,
                            )
                        }

                        if (isBoost) {
                            val tx = startX + usableW * (1f / 3f)
                            drawLine(
                                color = Color.White.copy(alpha = 0.90f),
                                start = Offset(tx, topY - 2f),
                                end = Offset(tx, topY + trackH + 2f),
                                strokeWidth = 1.8.dp.toPx(),
                            )
                        }

                        val thumbX = (startX + fillW).coerceIn(startX, startX + usableW)
                        drawCircle(
                            color = Color.White,
                            radius = thumbR,
                            center = Offset(thumbX, cy),
                        )
                        drawCircle(
                            color = style.thumbCoreColor,
                            radius = thumbR * 0.40f,
                            center = Offset(thumbX, cy),
                        )
                    },
            )

            Text(
                text = "$safePct%",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = if (isBoost) Color(0xFFFFB74D) else Color.White,
                maxLines = 1,
                softWrap = false,
                textAlign = TextAlign.End,
                modifier = Modifier
                    .widthIn(min = 42.dp)
                    .testTag("gesture_volume_percent"),
            )
        }
    }
}

