package com.example.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Pure vector-only Canvas illustration tailored to each theme's [ThemeIllustrationStyle].
 * Zero raster assets, zero living beings, zero Quranic verses, zero continuous animations.
 */
@Composable
fun ThemeVectorIllustration(
    style: ThemeIllustrationStyle,
    primaryColor: Color,
    secondaryColor: Color,
    size: Dp = 120.dp,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w / 2f
        val cy = h / 2f
        val stroke = Stroke(width = (w * 0.022f).coerceIn(1.5f, 4f), cap = StrokeCap.Round)
        val thinStroke = Stroke(width = (w * 0.014f).coerceIn(1f, 2.5f), cap = StrokeCap.Round)

        // Subtle static radial backdrop glow
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(primaryColor.copy(alpha = 0.22f), Color.Transparent),
                center = Offset(cx, cy),
                radius = w * 0.50f,
            ),
            radius = w * 0.50f,
            center = Offset(cx, cy),
        )

        when (style) {
            ThemeIllustrationStyle.LANTERNS -> {
                //Hanging twin geometric fanous lanterns + delicate crescent
                drawLine(secondaryColor.copy(alpha = 0.7f), Offset(cx - w * 0.16f, h * 0.08f), Offset(cx - w * 0.16f, h * 0.30f), thinStroke.width)
                drawLine(primaryColor.copy(alpha = 0.8f), Offset(cx + w * 0.16f, h * 0.08f), Offset(cx + w * 0.16f, h * 0.42f), thinStroke.width)
                drawFanous(cx - w * 0.16f, h * 0.45f, w * 0.12f, primaryColor, secondaryColor, stroke)
                drawFanous(cx + w * 0.16f, h * 0.58f, w * 0.15f, primaryColor, secondaryColor, stroke)
                drawStar(cx, h * 0.20f, w * 0.055f, w * 0.024f, primaryColor)
            }

            ThemeIllustrationStyle.CRESCENT_ARCH -> {
                val arch = Path().apply {
                    moveTo(w * 0.22f, h * 0.84f)
                    lineTo(w * 0.22f, h * 0.46f)
                    cubicTo(w * 0.22f, h * 0.22f, w * 0.46f, h * 0.16f, cx, h * 0.10f)
                    cubicTo(w * 0.54f, h * 0.16f, w * 0.78f, h * 0.22f, w * 0.78f, h * 0.46f)
                    lineTo(w * 0.78f, h * 0.84f)
                    close()
                }
                drawPath(arch, color = primaryColor.copy(alpha = 0.14f))
                drawPath(arch, color = primaryColor, style = stroke)
                drawCircle(primaryColor, radius = w * 0.14f, center = Offset(cx, h * 0.50f), style = stroke)
                drawCircle(secondaryColor.copy(alpha = 0.85f), radius = w * 0.055f, center = Offset(cx, h * 0.50f))
                drawStar(cx, h * 0.26f, w * 0.05f, w * 0.022f, secondaryColor)
            }

            ThemeIllustrationStyle.KAABA_GEOMETRY -> {
                val s = w * 0.56f
                val left = cx - s / 2f
                val top = cy - s / 2f
                drawRect(primaryColor.copy(alpha = 0.12f), Offset(left, top), Size(s, s))
                drawRect(primaryColor, Offset(left, top), Size(s, s), style = stroke)
                drawRect(secondaryColor.copy(alpha = 0.85f), Offset(left, top + s * 0.22f), Size(s, s * 0.12f))
                drawLine(primaryColor, Offset(left - w * 0.08f, cy), Offset(left + s + w * 0.08f, cy), thinStroke.width)
                val inner = s * 0.44f
                drawRect(
                    secondaryColor.copy(alpha = 0.65f),
                    Offset(cx - inner / 2f, cy - inner / 2f + s * 0.14f),
                    Size(inner, inner * 0.6f),
                    style = thinStroke,
                )
            }

            ThemeIllustrationStyle.MINIMAL_RING -> {
                drawCircle(primaryColor, radius = w * 0.34f, center = Offset(cx, cy), style = stroke)
                drawCircle(secondaryColor.copy(alpha = 0.5f), radius = w * 0.24f, center = Offset(cx, cy), style = thinStroke)
                drawLine(primaryColor, Offset(cx - w * 0.10f, cy), Offset(cx + w * 0.10f, cy), stroke.width)
                drawLine(primaryColor, Offset(cx, cy - w * 0.10f), Offset(cx, cy + w * 0.10f), stroke.width)
            }

            ThemeIllustrationStyle.FESTIVE_STAR -> {
                drawStar(cx, cy, w * 0.38f, w * 0.18f, primaryColor.copy(alpha = 0.16f), filled = true)
                drawStar(cx, cy, w * 0.38f, w * 0.18f, primaryColor, filled = false, stroke = stroke)
                drawStar(cx, cy, w * 0.21f, w * 0.10f, secondaryColor, filled = false, stroke = thinStroke)
                drawCircle(secondaryColor, radius = w * 0.055f, center = Offset(cx, cy))
            }

            ThemeIllustrationStyle.GLASS_PRISM -> {
                val p1 = Path().apply {
                    moveTo(cx, h * 0.14f)
                    lineTo(w * 0.84f, h * 0.78f)
                    lineTo(w * 0.16f, h * 0.78f)
                    close()
                }
                drawPath(p1, Brush.linearGradient(listOf(primaryColor.copy(alpha = 0.32f), secondaryColor.copy(alpha = 0.16f))))
                drawPath(p1, color = primaryColor, style = stroke)
                drawLine(secondaryColor.copy(alpha = 0.85f), Offset(cx, h * 0.14f), Offset(cx, h * 0.78f), thinStroke.width)
                drawCircle(secondaryColor, radius = w * 0.045f, center = Offset(cx, h * 0.56f))
            }

            ThemeIllustrationStyle.WAVE_CREST -> {
                for (i in 0..2) {
                    val baseY = h * (0.42f + i * 0.14f)
                    val p = Path().apply {
                        moveTo(w * 0.12f, baseY)
                        cubicTo(w * 0.32f, baseY - h * 0.14f, w * 0.68f, baseY + h * 0.14f, w * 0.88f, baseY)
                    }
                    drawPath(p, color = if (i % 2 == 0) primaryColor else secondaryColor, style = stroke)
                }
                drawCircle(secondaryColor.copy(alpha = 0.8f), radius = w * 0.065f, center = Offset(w * 0.72f, h * 0.24f), style = thinStroke)
            }

            ThemeIllustrationStyle.SUNSET_ORB -> {
                drawCircle(
                    brush = Brush.verticalGradient(listOf(primaryColor, secondaryColor)),
                    radius = w * 0.28f,
                    center = Offset(cx, h * 0.44f),
                )
                for (i in 0..2) {
                    val y = h * (0.64f + i * 0.085f)
                    val pad = w * (0.12f + i * 0.08f)
                    drawLine(
                        color = if (i == 0) primaryColor else secondaryColor.copy(alpha = 0.75f - i * 0.18f),
                        start = Offset(pad, y),
                        end = Offset(w - pad, y),
                        strokeWidth = stroke.width * 1.15f,
                        cap = StrokeCap.Round,
                    )
                }
            }

            ThemeIllustrationStyle.SAND_DUNE -> {
                val back = Path().apply {
                    moveTo(w * 0.08f, h * 0.78f)
                    cubicTo(w * 0.30f, h * 0.40f, w * 0.56f, h * 0.46f, w * 0.92f, h * 0.78f)
                    close()
                }
                drawPath(back, secondaryColor.copy(alpha = 0.20f))
                drawPath(back, secondaryColor, style = thinStroke)
                val front = Path().apply {
                    moveTo(w * 0.16f, h * 0.82f)
                    cubicTo(w * 0.44f, h * 0.48f, w * 0.72f, h * 0.54f, w * 0.94f, h * 0.82f)
                    close()
                }
                drawPath(front, primaryColor.copy(alpha = 0.18f))
                drawPath(front, primaryColor, style = stroke)
                drawCircle(secondaryColor, radius = w * 0.08f, center = Offset(w * 0.72f, h * 0.28f), style = thinStroke)
            }

            ThemeIllustrationStyle.BOTANICAL_ARCH -> {
                val leaf = Path().apply {
                    moveTo(cx, h * 0.14f)
                    cubicTo(w * 0.80f, h * 0.30f, w * 0.80f, h * 0.68f, cx, h * 0.86f)
                    cubicTo(w * 0.20f, h * 0.68f, w * 0.20f, h * 0.30f, cx, h * 0.14f)
                    close()
                }
                drawPath(leaf, primaryColor.copy(alpha = 0.14f))
                drawPath(leaf, primaryColor, style = stroke)
                drawLine(secondaryColor, Offset(cx, h * 0.24f), Offset(cx, h * 0.82f), thinStroke.width)
                drawLine(secondaryColor.copy(alpha = 0.7f), Offset(cx, h * 0.46f), Offset(w * 0.64f, h * 0.36f), thinStroke.width)
                drawLine(secondaryColor.copy(alpha = 0.7f), Offset(cx, h * 0.58f), Offset(w * 0.36f, h * 0.48f), thinStroke.width)
            }

            ThemeIllustrationStyle.STARLIGHT -> {
                val pts = listOf(
                    Offset(w * 0.22f, h * 0.34f),
                    Offset(w * 0.48f, h * 0.20f),
                    Offset(w * 0.74f, h * 0.32f),
                    Offset(w * 0.64f, h * 0.64f),
                    Offset(w * 0.34f, h * 0.70f),
                )
                for (i in 0 until pts.lastIndex) {
                    drawLine(primaryColor.copy(alpha = 0.42f), pts[i], pts[i + 1], thinStroke.width)
                }
                pts.forEachIndexed { idx, p ->
                    if (idx % 2 == 0) {
                        drawStar(p.x, p.y, w * 0.068f, w * 0.028f, secondaryColor)
                    } else {
                        drawCircle(primaryColor, radius = w * 0.028f, center = p)
                    }
                }
            }

            ThemeIllustrationStyle.SYSTEM_BLOOM -> {
                drawRoundRect(
                    color = primaryColor.copy(alpha = 0.20f),
                    topLeft = Offset(w * 0.22f, h * 0.22f),
                    size = Size(w * 0.56f, h * 0.56f),
                    cornerRadius = CornerRadius(w * 0.16f, w * 0.16f),
                )
                drawRoundRect(
                    color = primaryColor,
                    topLeft = Offset(w * 0.22f, h * 0.22f),
                    size = Size(w * 0.56f, h * 0.56f),
                    cornerRadius = CornerRadius(w * 0.16f, w * 0.16f),
                    style = stroke,
                )
                drawCircle(secondaryColor, radius = w * 0.14f, center = Offset(cx, cy))
            }
        }
    }
}

private fun DrawScope.drawFanous(
    cx: Float,
    cy: Float,
    r: Float,
    primary: Color,
    secondary: Color,
    stroke: Stroke,
) {
    val body = Path().apply {
        moveTo(cx, cy - r * 1.35f)
        lineTo(cx + r * 0.65f, cy - r * 0.70f)
        lineTo(cx + r * 0.85f, cy + r * 0.55f)
        lineTo(cx + r * 0.42f, cy + r * 1.10f)
        lineTo(cx - r * 0.42f, cy + r * 1.10f)
        lineTo(cx - r * 0.85f, cy + r * 0.55f)
        lineTo(cx - r * 0.65f, cy - r * 0.70f)
        close()
    }
    drawPath(body, color = primary.copy(alpha = 0.18f))
    drawPath(body, color = primary, style = stroke)
    drawCircle(secondary, radius = r * 0.24f, center = Offset(cx, cy))
}

private fun DrawScope.drawStar(
    cx: Float,
    cy: Float,
    outerR: Float,
    innerR: Float,
    color: Color,
    filled: Boolean = true,
    stroke: Stroke? = null,
) {
    val p = Path()
    for (i in 0 until 16) {
        val r = if (i % 2 == 0) outerR else innerR
        val a = i * PI / 8.0 - PI / 2.0
        val x = cx + (r * cos(a)).toFloat()
        val y = cy + (r * sin(a)).toFloat()
        if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
    }
    p.close()
    if (filled) drawPath(p, color = color) else drawPath(p, color = color, style = stroke ?: Stroke(2f))
}

/**
 * Polished vector-illustrated empty state honoring the active theme's typography, shapes,
 * colors, and [ThemeIllustrationStyle].
 */
@Composable
fun ThemedEmptyState(
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val theme = LocalAppTheme.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 28.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(contentAlignment = Alignment.Center) {
            ThemeVectorIllustration(
                style = theme.illustrationStyle,
                primaryColor = theme.colors.primary,
                secondaryColor = theme.accentSecondary,
                size = 128.dp,
            )
        }
        Spacer(Modifier.height(14.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            color = theme.colors.onBackground,
            fontWeight = theme.typeTokens.headingWeight,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = theme.colors.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (!actionLabel.isNullOrBlank() && onAction != null) {
            Spacer(Modifier.height(18.dp))
            Button(
                onClick = onAction,
                shape = themedButtonShape(theme),
                colors = ButtonDefaults.buttonColors(
                    containerColor = theme.colors.primary,
                    contentColor = theme.colors.onPrimary,
                ),
            ) {
                Text(actionLabel, fontWeight = FontWeight.Bold)
            }
        }
    }
}
