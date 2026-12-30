package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path as AndroidPath
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.AppWallpaperPattern
import com.example.ui.theme.LocalAppTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

fun appLogoDrawableRes(): Int = R.drawable.ic_veloplay_mark

/**
 * Lightweight geometric Islamic 8-point star (Khatam) lattice drawn via drawWithCache.
 */
@Composable
fun IslamicPatternOverlay(
    color: Color = MaterialTheme.colorScheme.primary,
    alpha: Float = 0.06f,
    spacingDp: Float = 72f,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                val step = spacingDp.dp.toPx()
                val radius = step * 0.34f
                val innerRadius = radius * 0.48f
                val stroke = Stroke(width = 1.dp.toPx())
                val drawColor = color.copy(alpha = alpha)
                val innerColor = drawColor.copy(alpha = drawColor.alpha * 0.72f)
                val starPath = Path().apply {
                    val points = 16
                    for (i in 0 until points) {
                        val r = if (i % 2 == 0) radius else innerRadius
                        val angle = (i * 2.0 * PI / points) - PI / 2.0
                        val px = (r * cos(angle)).toFloat()
                        val py = (r * sin(angle)).toFloat()
                        if (i == 0) moveTo(px, py) else lineTo(px, py)
                    }
                    close()
                }
                val innerCircleRadius = innerRadius * 0.45f

                onDrawBehind {
                    var y = 0f
                    var row = 0
                    while (y < size.height + step) {
                        val offsetX = if (row % 2 == 1) step / 2f else 0f
                        var x = -offsetX
                        while (x < size.width + step) {
                            translate(left = x, top = y) {
                                drawPath(starPath, color = drawColor, style = stroke)
                                drawCircle(
                                    color = innerColor,
                                    radius = innerCircleRadius,
                                    center = Offset.Zero,
                                    style = stroke,
                                )
                            }
                            x += step
                        }
                        y += step * 0.85f
                        row++
                    }
                }
            },
    )
}

/**
 * One-shot cached code-drawn wallpaper backdrop driven strictly by the active [AppTheme].
 * Pure geometric / architectural motifs only — zero living beings, zero Quranic verses, never animated.
 */
@Composable
fun VeloAtmosphereBackground(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val theme = LocalAppTheme.current
    val colors = theme.colors
    val density = LocalDensity.current
    val pattern = theme.wallpaperPattern

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        if (pattern != AppWallpaperPattern.NONE) {
            val targetW = with(density) { (maxWidth.toPx() * 0.50f).toInt().coerceIn(260, 520) }
            val targetH = with(density) { (maxHeight.toPx() * 0.50f).toInt().coerceIn(400, 920) }
            val bgTop = colors.surfaceContainerHigh.toArgb()
            val bgMid = colors.background.toArgb()
            val bgBot = colors.surfaceContainerLowest.toArgb()
            val tintArgb = theme.wallpaperTint.toArgb()
            val secondaryArgb = theme.wallpaperSecondaryTint.toArgb()
            val intensity = theme.wallpaperAlpha

            val cachedBitmap: ImageBitmap = remember(
                theme.id,
                theme.isLight,
                targetW,
                targetH,
                pattern,
                intensity,
                tintArgb,
                secondaryArgb,
                bgTop,
                bgMid,
                bgBot,
            ) {
                renderThemeWallpaperBitmap(
                    width = targetW,
                    height = targetH,
                    pattern = pattern,
                    intensity = intensity.coerceIn(0.02f, 0.12f),
                    bgTopArgb = bgTop,
                    bgMidArgb = bgMid,
                    bgBotArgb = bgBot,
                    tintArgb = tintArgb,
                    secondaryArgb = secondaryArgb,
                ).asImageBitmap()
            }

            Image(
                bitmap = cachedBitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        content()
    }
}

private fun renderThemeWallpaperBitmap(
    width: Int,
    height: Int,
    pattern: AppWallpaperPattern,
    intensity: Float,
    bgTopArgb: Int,
    bgMidArgb: Int,
    bgBotArgb: Int,
    tintArgb: Int,
    secondaryArgb: Int,
): Bitmap {
    val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bmp)
    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    if (pattern == AppWallpaperPattern.SUNSET_HORIZON) {
        bgPaint.shader = LinearGradient(
            0f, 0f, 0f, height.toFloat(),
            intArrayOf(
                blendAlpha(tintArgb, 0.30f, bgTopArgb),
                blendAlpha(secondaryArgb, 0.16f, bgMidArgb),
                bgMidArgb,
                bgBotArgb,
            ),
            floatArrayOf(0f, 0.32f, 0.68f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)
    } else {
        bgPaint.shader = LinearGradient(
            0f, 0f, 0f, height.toFloat(),
            intArrayOf(
                blendAlpha(bgTopArgb, 0.55f, bgMidArgb),
                bgMidArgb,
                bgMidArgb,
                bgBotArgb,
            ),
            floatArrayOf(0f, 0.28f, 0.78f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)
    }

    // Soft baked corner lighting
    val auraPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    auraPaint.shader = RadialGradient(
        width * 0.86f, height * 0.08f, width * 0.92f,
        intArrayOf(
            withAlpha(tintArgb, (intensity * 1.40f).coerceIn(0.03f, 0.25f)),
            withAlpha(secondaryArgb, (intensity * 0.65f).coerceIn(0.02f, 0.14f)),
            0x00000000,
        ),
        floatArrayOf(0f, 0.55f, 1f),
        Shader.TileMode.CLAMP,
    )
    canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), auraPaint)

    auraPaint.shader = RadialGradient(
        width * 0.10f, height * 0.86f, width * 0.82f,
        intArrayOf(
            withAlpha(secondaryArgb, (intensity * 0.95f).coerceIn(0.02f, 0.16f)),
            0x00000000,
        ),
        floatArrayOf(0f, 1f),
        Shader.TileMode.CLAMP,
    )
    canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), auraPaint)

    val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.25f
        color = withAlpha(tintArgb, intensity)
    }
    val softLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 0.9f
        color = withAlpha(secondaryArgb, intensity * 0.72f)
    }
    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = withAlpha(tintArgb, (intensity * 0.70f).coerceIn(0.02f, 0.22f))
    }

    when (pattern) {
        AppWallpaperPattern.NONE, AppWallpaperPattern.GRADIENT_ONLY -> Unit

        AppWallpaperPattern.STAR_HEXAGON -> {
            val step = (width / 6.2f).coerceIn(48f, 96f)
            val outerR = step * 0.36f
            val innerR = outerR * 0.48f
            val hexR = step * 0.46f
            val star = AndroidPath().apply {
                for (i in 0 until 16) {
                    val r = if (i % 2 == 0) outerR else innerR
                    val a = i * PI / 8.0 - PI / 2.0
                    val x = (r * cos(a)).toFloat()
                    val y = (r * sin(a)).toFloat()
                    if (i == 0) moveTo(x, y) else lineTo(x, y)
                }
                close()
            }
            val hex = AndroidPath().apply {
                for (i in 0 until 6) {
                    val a = i * PI / 3.0
                    val x = (hexR * cos(a)).toFloat()
                    val y = (hexR * sin(a)).toFloat()
                    if (i == 0) moveTo(x, y) else lineTo(x, y)
                }
                close()
            }
            var y = 0f
            var row = 0
            while (y < height + step) {
                val ox = if (row % 2 == 1) step / 2f else 0f
                var x = -ox
                while (x < width + step) {
                    canvas.save()
                    canvas.translate(x, y)
                    canvas.drawPath(hex, softLinePaint)
                    canvas.drawPath(star, linePaint)
                    canvas.drawCircle(0f, 0f, innerR * 0.42f, softLinePaint)
                    canvas.restore()
                    x += step
                }
                y += step * 0.86f
                row++
            }
        }

        AppWallpaperPattern.ARABESQUE -> {
            val step = (width / 5.5f).coerceIn(54f, 108f)
            val r = step * 0.42f
            val path = AndroidPath()
            var y = 0f
            var row = 0
            while (y < height + step) {
                val ox = if (row % 2 == 1) step / 2f else 0f
                var x = -ox
                while (x < width + step) {
                    canvas.save()
                    canvas.translate(x, y)
                    for (k in 0 until 4) {
                        canvas.save()
                        canvas.rotate(k * 90f)
                        path.reset()
                        path.moveTo(0f, -r)
                        path.cubicTo(r * 0.55f, -r * 0.45f, r * 0.55f, r * 0.45f, 0f, r)
                        canvas.drawPath(path, linePaint)
                        canvas.restore()
                    }
                    canvas.drawCircle(0f, 0f, r * 0.22f, softLinePaint)
                    canvas.restore()
                    x += step
                }
                y += step * 0.88f
                row++
            }
        }

        AppWallpaperPattern.DOME_SILHOUETTE -> {
            val baseY = height.toFloat()
            val horizonY = height * 0.84f
            val silPath = AndroidPath().apply {
                moveTo(0f, baseY)
                lineTo(0f, horizonY + 18f)
                val m1x = width * 0.14f
                lineTo(m1x - 10f, horizonY + 18f)
                lineTo(m1x - 8f, horizonY - 82f)
                quadTo(m1x, horizonY - 108f, m1x + 8f, horizonY - 82f)
                lineTo(m1x + 10f, horizonY + 18f)
                val d1x = width * 0.28f
                lineTo(d1x - 32f, horizonY + 12f)
                quadTo(d1x, horizonY - 38f, d1x + 32f, horizonY + 12f)
                val cx = width * 0.50f
                lineTo(cx - 64f, horizonY + 6f)
                cubicTo(cx - 62f, horizonY - 58f, cx - 18f, horizonY - 76f, cx, horizonY - 94f)
                cubicTo(cx + 18f, horizonY - 76f, cx + 62f, horizonY - 58f, cx + 64f, horizonY + 6f)
                val d2x = width * 0.72f
                lineTo(d2x - 32f, horizonY + 12f)
                quadTo(d2x, horizonY - 38f, d2x + 32f, horizonY + 12f)
                val m2x = width * 0.86f
                lineTo(m2x - 10f, horizonY + 18f)
                lineTo(m2x - 8f, horizonY - 82f)
                quadTo(m2x, horizonY - 108f, m2x + 8f, horizonY - 82f)
                lineTo(m2x + 10f, horizonY + 18f)
                lineTo(width.toFloat(), horizonY + 18f)
                lineTo(width.toFloat(), baseY)
                close()
            }
            canvas.drawPath(silPath, fillPaint)
            canvas.drawPath(silPath, linePaint)
            val borderStep = (width / 8f).coerceIn(32f, 64f)
            var bx = borderStep / 2f
            while (bx < width + borderStep) {
                canvas.drawCircle(bx, borderStep * 0.7f, borderStep * 0.20f, softLinePaint)
                bx += borderStep
            }
        }

        AppWallpaperPattern.CRESCENT_STARS -> {
            val cx = width * 0.78f
            val cy = height * 0.19f
            val cr = width * 0.14f
            val crescentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = withAlpha(tintArgb, (intensity * 1.15f).coerceIn(0.03f, 0.26f))
            }
            val outer = AndroidPath().apply { addCircle(cx, cy, cr, AndroidPath.Direction.CW) }
            val cutout = AndroidPath().apply { addCircle(cx + cr * 0.34f, cy - cr * 0.14f, cr * 0.82f, AndroidPath.Direction.CW) }
            outer.op(cutout, AndroidPath.Op.DIFFERENCE)
            canvas.drawPath(outer, crescentPaint)

            val starCoords = listOf(
                0.18f to 0.14f, 0.34f to 0.24f, 0.56f to 0.12f,
                0.14f to 0.38f, 0.44f to 0.42f, 0.84f to 0.40f,
                0.22f to 0.62f, 0.68f to 0.58f, 0.52f to 0.78f,
                0.82f to 0.74f, 0.16f to 0.84f,
            )
            starCoords.forEachIndexed { idx, (fx, fy) ->
                val sr = if (idx % 3 == 0) 8.5f else 5f
                drawEightPointStar(canvas, width * fx, height * fy, sr, sr * 0.42f, softLinePaint)
            }
        }

        AppWallpaperPattern.WAVE_GEOMETRY -> {
            val waveCount = 7
            val path = AndroidPath()
            for (i in 0 until waveCount) {
                val baseY = height * (0.28f + i * 0.105f)
                val amp = 14f + (i % 3) * 6f
                path.reset()
                path.moveTo(0f, baseY)
                val segW = width / 3f
                path.cubicTo(segW * 0.5f, baseY - amp, segW, baseY + amp, segW * 1.5f, baseY)
                path.cubicTo(segW * 2.0f, baseY - amp, segW * 2.5f, baseY + amp, width.toFloat(), baseY - amp * 0.4f)
                canvas.drawPath(path, if (i % 2 == 0) linePaint else softLinePaint)
            }
        }

        AppWallpaperPattern.SUNSET_HORIZON -> {
            // Static glowing low sun orb + soft layered geometric horizon bands
            val cx = width * 0.5f
            val cy = height * 0.34f
            val sunR = width * 0.24f
            val sunPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    cx, cy, sunR * 1.5f,
                    intArrayOf(
                        withAlpha(tintArgb, 0.26f),
                        withAlpha(secondaryArgb, 0.10f),
                        0x00000000,
                    ),
                    floatArrayOf(0f, 0.52f, 1f),
                    Shader.TileMode.CLAMP,
                )
            }
            canvas.drawCircle(cx, cy, sunR * 1.5f, sunPaint)
            val arcPath = AndroidPath()
            for (i in 0 until 4) {
                val hy = height * (0.76f + i * 0.06f)
                arcPath.reset()
                arcPath.moveTo(0f, hy + 18f)
                arcPath.quadTo(width * 0.5f, hy - 22f, width.toFloat(), hy + 14f)
                arcPath.lineTo(width.toFloat(), height.toFloat())
                arcPath.lineTo(0f, height.toFloat())
                arcPath.close()
                val bandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.FILL
                    color = withAlpha(if (i % 2 == 0) secondaryArgb else tintArgb, 0.045f + i * 0.015f)
                }
                canvas.drawPath(arcPath, bandPaint)
            }
        }

        AppWallpaperPattern.GEOMETRIC_DIAMOND -> {
            val step = (width / 5.4f).coerceIn(48f, 92f)
            val half = step * 0.44f
            val diamond = AndroidPath().apply {
                moveTo(0f, -half)
                lineTo(half, 0f)
                lineTo(0f, half)
                lineTo(-half, 0f)
                close()
            }
            var y = 0f
            var row = 0
            while (y < height + step) {
                val ox = if (row % 2 == 1) step / 2f else 0f
                var x = -ox
                while (x < width + step) {
                    canvas.save()
                    canvas.translate(x, y)
                    canvas.drawPath(diamond, linePaint)
                    canvas.drawCircle(0f, 0f, half * 0.24f, softLinePaint)
                    canvas.restore()
                    x += step
                }
                y += step * 0.78f
                row++
            }
        }

        AppWallpaperPattern.DESERT_DUNES -> {
            val dunePath = AndroidPath()
            for (i in 0 until 4) {
                val baseY = height * (0.64f + i * 0.085f)
                dunePath.reset()
                dunePath.moveTo(0f, baseY + 26f)
                val peakX = width * if (i % 2 == 0) 0.36f else 0.68f
                dunePath.cubicTo(
                    peakX - width * 0.22f, baseY - 38f,
                    peakX + width * 0.22f, baseY - 32f,
                    width.toFloat(), baseY + 18f,
                )
                dunePath.lineTo(width.toFloat(), height.toFloat())
                dunePath.lineTo(0f, height.toFloat())
                dunePath.close()
                val dunePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.FILL
                    color = withAlpha(
                        if (i % 2 == 0) tintArgb else secondaryArgb,
                        (intensity * (0.45f + i * 0.14f)).coerceIn(0.03f, 0.16f),
                    )
                }
                canvas.drawPath(dunePath, dunePaint)
                canvas.drawPath(dunePath, softLinePaint)
            }
            val arcStep = (width / 7f).coerceIn(36f, 70f)
            canvas.drawCircle(width * 0.80f, height * 0.17f, arcStep * 0.72f, softLinePaint)
        }

        AppWallpaperPattern.FANOUS_LANTERNS -> {
            // Static soft crescent glow + hanging geometric fanous lanterns (top area only)
            val cx = width * 0.78f
            val cy = height * 0.16f
            val cr = width * 0.11f
            val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    cx, cy, cr * 2.2f,
                    intArrayOf(withAlpha(tintArgb, 0.22f), withAlpha(secondaryArgb, 0.08f), 0x00000000),
                    floatArrayOf(0f, 0.5f, 1f),
                    Shader.TileMode.CLAMP,
                )
            }
            canvas.drawCircle(cx, cy, cr * 2.2f, glowPaint)
            val outer = AndroidPath().apply { addCircle(cx, cy, cr, AndroidPath.Direction.CW) }
            val cut = AndroidPath().apply { addCircle(cx + cr * 0.34f, cy - cr * 0.16f, cr * 0.80f, AndroidPath.Direction.CW) }
            outer.op(cut, AndroidPath.Op.DIFFERENCE)
            canvas.drawPath(outer, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = withAlpha(tintArgb, (intensity * 1.35f).coerceIn(0.04f, 0.28f))
            })

            // Hanging lanterns on thin cords
            val lanterns = listOf(
                Triple(width * 0.16f, height * 0.13f, width * 0.042f),
                Triple(width * 0.31f, height * 0.20f, width * 0.056f),
                Triple(width * 0.52f, height * 0.10f, width * 0.036f),
            )
            lanterns.forEach { (lx, ly, lr) ->
                canvas.drawLine(lx, 0f, lx, ly - lr * 1.25f, softLinePaint)
                val lampGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        lx, ly, lr * 2.6f,
                        intArrayOf(withAlpha(tintArgb, 0.20f), 0x00000000),
                        floatArrayOf(0f, 1f),
                        Shader.TileMode.CLAMP,
                    )
                }
                canvas.drawCircle(lx, ly, lr * 2.6f, lampGlow)
                val body = AndroidPath().apply {
                    moveTo(lx, ly - lr * 1.25f)
                    lineTo(lx + lr * 0.55f, ly - lr * 0.7f)
                    lineTo(lx + lr * 0.75f, ly + lr * 0.45f)
                    lineTo(lx + lr * 0.42f, ly + lr * 1.05f)
                    lineTo(lx - lr * 0.42f, ly + lr * 1.05f)
                    lineTo(lx - lr * 0.75f, ly + lr * 0.45f)
                    lineTo(lx - lr * 0.55f, ly - lr * 0.7f)
                    close()
                }
                canvas.drawPath(body, fillPaint)
                canvas.drawPath(body, linePaint)
                canvas.drawLine(lx - lr * 0.6f, ly - lr * 0.25f, lx + lr * 0.6f, ly - lr * 0.25f, softLinePaint)
                canvas.drawLine(lx - lr * 0.6f, ly + lr * 0.45f, lx + lr * 0.6f, ly + lr * 0.45f, softLinePaint)
            }
            listOf(0.12f to 0.42f, 0.44f to 0.34f, 0.84f to 0.38f, 0.24f to 0.70f, 0.74f to 0.68f, 0.50f to 0.84f).forEachIndexed { idx, (fx, fy) ->
                val sr = if (idx % 2 == 0) 6.5f else 4.2f
                drawEightPointStar(canvas, width * fx, height * fy, sr, sr * 0.42f, softLinePaint)
            }
        }

        AppWallpaperPattern.FESTIVE_CRESCENT -> {
            // Bright festive geometric rosettes + clean crescent accent
            val cx = width * 0.80f
            val cy = height * 0.16f
            val cr = width * 0.13f
            val outer = AndroidPath().apply { addCircle(cx, cy, cr, AndroidPath.Direction.CW) }
            val cut = AndroidPath().apply { addCircle(cx + cr * 0.36f, cy - cr * 0.12f, cr * 0.82f, AndroidPath.Direction.CW) }
            outer.op(cut, AndroidPath.Op.DIFFERENCE)
            canvas.drawPath(outer, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = withAlpha(tintArgb, (intensity * 1.4f).coerceIn(0.05f, 0.24f))
            })
            val step = (width / 4.8f).coerceIn(58f, 110f)
            var y = step * 0.8f
            var row = 0
            while (y < height + step) {
                val ox = if (row % 2 == 1) step * 0.5f else 0f
                var x = -ox
                while (x < width + step) {
                    drawEightPointStar(canvas, x, y, step * 0.24f, step * 0.12f, softLinePaint)
                    canvas.drawCircle(x, y, step * 0.06f, fillPaint)
                    x += step
                }
                y += step * 0.92f
                row++
            }
        }

        AppWallpaperPattern.ARABESQUE_BORDER -> {
            // Calm geometric arabesque borders on top & bottom + subtle diamond center lattice
            val margin = 18f
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 1.4f
                color = withAlpha(tintArgb, (intensity * 1.15f).coerceIn(0.04f, 0.26f))
            }
            canvas.drawRoundRect(margin, margin, width - margin, height - margin, 24f, 24f, borderPaint)
            canvas.drawRoundRect(margin + 7f, margin + 7f, width - margin - 7f, height - margin - 7f, 20f, 20f, softLinePaint)
            val cornerSize = 26f
            listOf(
                margin + 7f to margin + 7f,
                width - margin - 7f to margin + 7f,
                margin + 7f to height - margin - 7f,
                width - margin - 7f to height - margin - 7f,
            ).forEach { (kx, ky) ->
                drawEightPointStar(canvas, kx, ky, cornerSize * 0.55f, cornerSize * 0.26f, borderPaint)
            }
            val step = (width / 5.2f).coerceIn(52f, 98f)
            val r = step * 0.28f
            var y = height * 0.22f
            var row = 0
            while (y < height * 0.85f) {
                val ox = if (row % 2 == 1) step / 2f else 0f
                var x = margin + step * 0.5f - ox
                while (x < width - margin) {
                    canvas.drawCircle(x, y, r, softLinePaint)
                    drawEightPointStar(canvas, x, y, r * 0.72f, r * 0.34f, linePaint)
                    x += step
                }
                y += step * 0.90f
                row++
            }
        }

        AppWallpaperPattern.KAABA_GEOMETRIC -> {
            // Minimal abstract black-and-gold architectural geometry: nested squares & horizontal kiswah-inspired band
            val bandY = height * 0.20f
            val bandH = 14f
            canvas.drawRect(0f, bandY, width.toFloat(), bandY + bandH, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = withAlpha(secondaryArgb, (intensity * 1.45f).coerceIn(0.06f, 0.26f))
            })
            val goldLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 1.2f
                color = withAlpha(secondaryArgb, (intensity * 1.6f).coerceIn(0.06f, 0.30f))
            }
            canvas.drawLine(0f, bandY - 3f, width.toFloat(), bandY - 3f, goldLine)
            canvas.drawLine(0f, bandY + bandH + 3f, width.toFloat(), bandY + bandH + 3f, goldLine)
            val step = (width / 4.2f).coerceIn(60f, 110f)
            var bx = step * 0.5f
            while (bx < width + step) {
                val d = 5.5f
                val diamond = AndroidPath().apply {
                    moveTo(bx, bandY + bandH / 2f - d)
                    lineTo(bx + d, bandY + bandH / 2f)
                    lineTo(bx, bandY + bandH / 2f + d)
                    lineTo(bx - d, bandY + bandH / 2f)
                    close()
                }
                canvas.drawPath(diamond, goldLine)
                bx += step * 0.45f
            }
            // Subtle bottom nested square lattice
            val sqSize = (width / 3.6f).coerceIn(72f, 130f)
            val sqCx = width * 0.5f
            val sqCy = height * 0.78f
            for (k in 0..2) {
                val half = sqSize * (0.45f + k * 0.26f)
                canvas.save()
                canvas.translate(sqCx, sqCy)
                if (k == 1) canvas.rotate(45f)
                canvas.drawRect(-half, -half, half, half, if (k == 0) goldLine else softLinePaint)
                canvas.restore()
            }
        }

        AppWallpaperPattern.SOFT_LEAF_GEO -> {
            // Serene repeating minimal petal/arch geometry — clean, calm, spacious
            val step = (width / 4.8f).coerceIn(58f, 108f)
            val path = AndroidPath()
            var y = step * 0.5f
            var row = 0
            while (y < height + step) {
                val ox = if (row % 2 == 1) step * 0.5f else 0f
                var x = -ox
                while (x < width + step) {
                    val r = step * 0.42f
                    path.reset()
                    path.moveTo(x - r, y + r * 0.35f)
                    path.quadTo(x, y - r * 0.75f, x + r, y + r * 0.35f)
                    canvas.drawPath(path, if ((row) % 2 == 0) softLinePaint else linePaint)
                    canvas.drawCircle(x, y + r * 0.06f, 2.4f, fillPaint)
                    x += step
                }
                y += step * 0.72f
                row++
            }
        }

        AppWallpaperPattern.STARLIGHT_NIGHT -> {
            // Tranquil midnight sky with subtle crescent and calm pin-point star constellation
            val cx = width * 0.76f
            val cy = height * 0.17f
            val cr = width * 0.105f
            val halo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    cx, cy, cr * 2.8f,
                    intArrayOf(withAlpha(tintArgb, 0.18f), withAlpha(secondaryArgb, 0.08f), 0x00000000),
                    floatArrayOf(0f, 0.45f, 1f),
                    Shader.TileMode.CLAMP,
                )
            }
            canvas.drawCircle(cx, cy, cr * 2.8f, halo)
            val outer = AndroidPath().apply { addCircle(cx, cy, cr, AndroidPath.Direction.CW) }
            val cut = AndroidPath().apply { addCircle(cx + cr * 0.36f, cy - cr * 0.12f, cr * 0.84f, AndroidPath.Direction.CW) }
            outer.op(cut, AndroidPath.Op.DIFFERENCE)
            canvas.drawPath(outer, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = withAlpha(tintArgb, (intensity * 1.45f).coerceIn(0.05f, 0.30f))
            })
            val starFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = withAlpha(secondaryArgb, (intensity * 1.4f).coerceIn(0.08f, 0.32f))
            }
            val pts = listOf(
                0.14f to 0.10f, 0.30f to 0.15f, 0.48f to 0.08f, 0.62f to 0.24f,
                0.10f to 0.28f, 0.26f to 0.36f, 0.42f to 0.30f, 0.86f to 0.34f,
                0.18f to 0.50f, 0.56f to 0.48f, 0.78f to 0.54f, 0.34f to 0.64f,
                0.12f to 0.74f, 0.66f to 0.72f, 0.88f to 0.78f, 0.48f to 0.86f,
                0.22f to 0.90f, 0.74f to 0.92f,
            )
            pts.forEachIndexed { idx, (fx, fy) ->
                val sx = width * fx
                val sy = height * fy
                if (idx % 4 == 0) {
                    drawEightPointStar(canvas, sx, sy, 6.2f, 2.2f, softLinePaint)
                } else {
                    canvas.drawCircle(sx, sy, if (idx % 3 == 0) 2.2f else 1.4f, starFill)
                }
            }
        }
    }

    return bmp
}

private fun drawEightPointStar(
    canvas: AndroidCanvas,
    cx: Float,
    cy: Float,
    outerR: Float,
    innerR: Float,
    paint: Paint,
) {
    val p = AndroidPath()
    for (i in 0 until 16) {
        val r = if (i % 2 == 0) outerR else innerR
        val a = i * PI / 8.0 - PI / 2.0
        val x = cx + (r * cos(a)).toFloat()
        val y = cy + (r * sin(a)).toFloat()
        if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
    }
    p.close()
    canvas.drawPath(p, paint)
}

private fun withAlpha(argb: Int, alpha: Float): Int {
    val a = (alpha.coerceIn(0f, 1f) * 255f).toInt()
    return (a shl 24) or (argb and 0x00FFFFFF)
}

private fun blendAlpha(src: Int, alpha: Float, dst: Int): Int {
    val t = alpha.coerceIn(0f, 1f)
    val sr = (src ushr 16) and 0xFF
    val sg = (src ushr 8) and 0xFF
    val sb = src and 0xFF
    val dr = (dst ushr 16) and 0xFF
    val dg = (dst ushr 8) and 0xFF
    val db = dst and 0xFF
    val r = (sr * t + dr * (1f - t)).toInt()
    val g = (sg * t + dg * (1f - t)).toInt()
    val b = (sb * t + db * (1f - t)).toInt()
    return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
}

/**
 * Theme-driven Splash Screen displaying the new VeloPlay vector emblem. Auto-dismissed by VeloPlayRoot.
 */
@Composable
fun BrandSplashScreen(
    modifier: Modifier = Modifier,
) {
    val theme = LocalAppTheme.current
    var started by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { started = true }

    val scale by animateFloatAsState(
        targetValue = if (started) 1f else 0.84f,
        animationSpec = tween(durationMillis = (theme.motionDurationMs * 2).coerceIn(280, 460), easing = FastOutSlowInEasing),
        label = "splash_scale",
    )
    val contentAlpha by animateFloatAsState(
        targetValue = if (started) 1f else 0f,
        animationSpec = tween(durationMillis = theme.motionDurationMs.coerceIn(180, 360)),
        label = "splash_alpha",
    )

    val topLum = (0.299f * theme.splashTopColor.red +
        0.587f * theme.splashTopColor.green +
        0.114f * theme.splashTopColor.blue)
    val titleColor = if (topLum > 0.58f) theme.colors.onBackground else Color.White
    val frameShape = RoundedCornerShape(theme.shapes.cardCornerDp.coerceIn(8.dp, 32.dp))

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        theme.splashTopColor,
                        theme.splashBottomColor,
                    ),
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .scale(scale)
                .alpha(contentAlpha),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(138.dp)
                    .clip(frameShape)
                    .background(theme.splashBottomColor.copy(alpha = 0.28f))
                    .border(
                        width = theme.shapes.cardBorderWidthDp.coerceAtLeast(1.2.dp),
                        color = theme.splashAccentColor.copy(alpha = 0.65f),
                        shape = frameShape,
                    ),
            ) {
                com.example.ui.theme.ThemeVectorIllustration(
                    style = theme.illustrationStyle,
                    primaryColor = theme.splashAccentColor,
                    secondaryColor = titleColor.copy(alpha = 0.72f),
                    size = 112.dp,
                )
            }
            Spacer(Modifier.height(22.dp))
            Text(
                text = "VeloPlay",
                style = MaterialTheme.typography.displaySmall,
                color = titleColor,
                fontWeight = theme.typeTokens.headingWeight,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = theme.name,
                style = MaterialTheme.typography.titleSmall,
                color = theme.splashAccentColor,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "HD Video & Audio Player",
                style = MaterialTheme.typography.labelSmall,
                color = titleColor.copy(alpha = 0.72f),
            )
        }
    }
}
