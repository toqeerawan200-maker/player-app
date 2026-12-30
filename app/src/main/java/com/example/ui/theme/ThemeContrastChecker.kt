package com.example.ui.theme

import android.content.Context
import android.util.Log
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import com.example.BuildConfig
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * Debug-only WCAG 2.1 contrast checker for every [AppTheme] color pair.
 * Logs any pair with contrast ratio below 4.5:1 to Logcat under tag [TAG].
 */
object ThemeContrastChecker {
    private const val TAG = "ContrastCheck"
    private const val MIN_RATIO = 4.5

    @Volatile
    private var alreadyChecked = false

    fun checkAllThemesIfDebug(context: Context) {
        if (!BuildConfig.DEBUG || alreadyChecked) return
        alreadyChecked = true
        for (id in AppThemeId.entries) {
            val variants = if (id == AppThemeId.MADINAH_EMERALD ||
                id == AppThemeId.ANDALUS ||
                id == AppThemeId.NOOR_LIGHT ||
                id == AppThemeId.HIJAZ_SAND ||
                id == AppThemeId.OCEAN ||
                id == AppThemeId.MATERIAL_YOU
            ) {
                listOf(false, true)
            } else {
                listOf(false)
            }
            for (followSystem in variants) {
                val theme = resolveAppTheme(
                    id = id,
                    context = context,
                    systemDark = !followSystem,
                    followSystemLightDark = followSystem,
                    useArabicScript = false,
                )
                val modeLabel = if (theme.isLight) "light" else "dark"
                checkTheme(theme, modeLabel)
            }
        }
    }

    private fun checkTheme(theme: AppTheme, modeLabel: String) {
        val c = theme.colors
        val bg = c.background
        val cardBg = theme.cardColor.compositeOver(bg)
        val navBg = theme.navBarColor.compositeOver(bg)
        val pairs = listOf(
            Triple("onBackground/background", c.onBackground, bg),
            Triple("onSurface/surface", c.onSurface, c.surface),
            Triple("onSurface/cardColor", c.onSurface, cardBg),
            Triple("onSurfaceVariant/cardColor", c.onSurfaceVariant, cardBg),
            Triple("onSurfaceVariant/surface", c.onSurfaceVariant, c.surface),
            Triple("onSurfaceVariant/background", c.onSurfaceVariant, bg),
            Triple("onSurface/navBarColor", c.onSurface, navBg),
            Triple("onPrimary/primary", c.onPrimary, c.primary),
            Triple("onSecondary/secondary", c.onSecondary, c.secondary),
            Triple("onTertiary/tertiary", c.onTertiary, c.tertiary),
            Triple("onPrimaryContainer/primaryContainer", c.onPrimaryContainer, c.primaryContainer),
            Triple("onSecondaryContainer/secondaryContainer", c.onSecondaryContainer, c.secondaryContainer),
            Triple("onError/error", c.onError, c.error),
        )
        for ((name, fg, background) in pairs) {
            val effectiveFg = fg.compositeOver(background)
            val ratio = contrastRatio(effectiveFg, background)
            if (ratio < MIN_RATIO) {
                Log.w(
                    TAG,
                    "${theme.id.name} ($modeLabel) low contrast $name = ${"%.2f".format(ratio)}:1 (< 4.5:1)",
                )
            }
        }
    }

    fun contrastRatio(foreground: Color, background: Color): Double {
        val l1 = relativeLuminance(foreground)
        val l2 = relativeLuminance(background)
        return (max(l1, l2) + 0.05) / (min(l1, l2) + 0.05)
    }

    private fun relativeLuminance(color: Color): Double {
        fun channel(v: Float): Double {
            val d = v.toDouble().coerceIn(0.0, 1.0)
            return if (d <= 0.03928) d / 12.92 else ((d + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * channel(color.red) +
            0.7152 * channel(color.green) +
            0.0722 * channel(color.blue)
    }
}
