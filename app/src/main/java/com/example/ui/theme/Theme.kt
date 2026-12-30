package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.data.model.AppLanguage
import com.example.data.model.FontSizeScale
import com.example.player.LocaleHelper

val VeloShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp),
)

@Composable
fun VeloPlayTheme(
    appThemeId: AppThemeId = AppThemeId.MADINAH_EMERALD,
    followSystemLightDark: Boolean = false,
    fontSizeScale: FontSizeScale = FontSizeScale.DEFAULT,
    boldTextEnabled: Boolean = true,
    appLanguage: AppLanguage = AppLanguage.SYSTEM,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val baseContext = LocalContext.current
    val localizedContext = remember(baseContext, appLanguage) {
        LocaleHelper.wrapContext(baseContext, appLanguage)
    }
    val layoutDirection = if (LocaleHelper.isRtlLanguage(appLanguage)) {
        LayoutDirection.Rtl
    } else {
        LayoutDirection.Ltr
    }
    val useArabicScript = LocaleHelper.isArabicScript(appLanguage)

    val appTheme = remember(appThemeId, localizedContext, systemDark, followSystemLightDark, useArabicScript) {
        resolveAppTheme(
            id = appThemeId,
            context = localizedContext,
            systemDark = systemDark,
            followSystemLightDark = followSystemLightDark,
            useArabicScript = useArabicScript,
        )
    }

    val shapes = remember(appTheme.shapes) {
        val s = appTheme.shapes
        Shapes(
            extraSmall = RoundedCornerShape(s.chipCornerDp.coerceAtMost(24.dp)),
            small = RoundedCornerShape(s.buttonCornerDp),
            medium = RoundedCornerShape(s.cardCornerDp),
            large = RoundedCornerShape(s.sheetCornerDp),
            extraLarge = RoundedCornerShape((s.sheetCornerDp + 4.dp).coerceAtMost(36.dp)),
        )
    }

    val typography = remember(fontSizeScale, boldTextEnabled, useArabicScript, appTheme.typeTokens) {
        buildVeloTypography(
            fontScale = fontSizeScale,
            boldText = boldTextEnabled,
            useArabicScript = useArabicScript,
            headingFamilyOverride = appTheme.typeTokens.headingFamily,
            bodyFamilyOverride = appTheme.typeTokens.bodyFamily,
            headingWeightOverride = appTheme.typeTokens.headingWeight,
            titleSizeSpOverride = appTheme.typeTokens.titleSizeSp,
            labelWeightOverride = appTheme.typeTokens.labelWeight,
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = appTheme.isLight
            insetsController.isAppearanceLightNavigationBars = appTheme.isLight
        }
        LaunchedEffect(Unit) {
            ThemeContrastChecker.checkAllThemesIfDebug(baseContext.applicationContext)
        }
    }

    CompositionLocalProvider(
        LocalContext provides localizedContext,
        LocalLayoutDirection provides layoutDirection,
        LocalAppTheme provides appTheme,
    ) {
        MaterialTheme(
            colorScheme = appTheme.colors,
            typography = typography,
            shapes = shapes,
        ) {
            CompositionLocalProvider(
                LocalContentColor provides appTheme.colors.onBackground,
                content = content,
            )
        }
    }
}
