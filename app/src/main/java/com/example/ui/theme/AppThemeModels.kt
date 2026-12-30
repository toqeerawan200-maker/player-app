package com.example.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Identifiers for the 18 complete PLAYit-style theme skins shipped with VeloPlay.
 */
@Immutable
enum class AppThemeId(
    val displayName: String,
    val tagline: String,
    val category: AppThemeCategory,
    val supportsLightDarkVariant: Boolean,
    val isOccasion: Boolean = false,
) {
    // Islamic Collection
    MADINAH_EMERALD(
        displayName = "Madinah Emerald",
        tagline = "Deep green, gold accents & soft arabesque",
        category = AppThemeCategory.ISLAMIC,
        supportsLightDarkVariant = true,
    ),
    MAKKAH_NIGHT(
        displayName = "Makkah Night",
        tagline = "Pure black, sharp 4dp lines & minimal dome",
        category = AppThemeCategory.ISLAMIC,
        supportsLightDarkVariant = false,
    ),
    ANDALUS(
        displayName = "Andalus",
        tagline = "Warm ivory, turquoise, terracotta & Moorish star",
        category = AppThemeCategory.ISLAMIC,
        supportsLightDarkVariant = true,
    ),
    NOOR_LIGHT(
        displayName = "Noor Light",
        tagline = "Clean white, soft sage & airy pill shapes",
        category = AppThemeCategory.ISLAMIC,
        supportsLightDarkVariant = true,
    ),
    OTTOMAN_ROYAL(
        displayName = "Ottoman Royal",
        tagline = "Royal navy, gold & burgundy with serif headings",
        category = AppThemeCategory.ISLAMIC,
        supportsLightDarkVariant = false,
    ),
    QIBLA_GOLD(
        displayName = "Qibla Gold",
        tagline = "Warm obsidian, burnished brass & sharp lattice",
        category = AppThemeCategory.ISLAMIC,
        supportsLightDarkVariant = false,
    ),
    HIJAZ_SAND(
        displayName = "Hijaz Sand",
        tagline = "Desert sandstone, olive & compact outlines",
        category = AppThemeCategory.ISLAMIC,
        supportsLightDarkVariant = true,
    ),

    // Islamic Occasion Collection
    RAMADAN_NIGHTS(
        displayName = "Ramadan Nights",
        tagline = "Floating pill, ornate gold, serif & lanterns",
        category = AppThemeCategory.ISLAMIC,
        supportsLightDarkVariant = false,
        isOccasion = true,
    ),
    EID_UL_FITR(
        displayName = "Eid ul-Fitr",
        tagline = "Curved bar, large cards & bright festive shapes",
        category = AppThemeCategory.ISLAMIC,
        supportsLightDarkVariant = false,
        isOccasion = true,
    ),
    EID_UL_ADHA(
        displayName = "Eid ul-Adha",
        tagline = "Flat bar, outlined cards & bold sans",
        category = AppThemeCategory.ISLAMIC,
        supportsLightDarkVariant = false,
        isOccasion = true,
    ),
    HAJJ_ARAFAH(
        displayName = "Hajj & Arafah",
        tagline = "Pure white, sharp Kaaba black-gold geometry",
        category = AppThemeCategory.ISLAMIC,
        supportsLightDarkVariant = false,
        isOccasion = true,
    ),
    JUMUAH_MUBARAK(
        displayName = "Jumu'ah Mubarak",
        tagline = "Curved bar, soft sage & calm rounded cards",
        category = AppThemeCategory.ISLAMIC,
        supportsLightDarkVariant = false,
        isOccasion = true,
    ),
    LAYLAT_AL_QADR(
        displayName = "Laylat al-Qadr",
        tagline = "Midnight glass, glowing icons & tranquil stars",
        category = AppThemeCategory.ISLAMIC,
        supportsLightDarkVariant = false,
        isOccasion = true,
    ),

    // Modern Collection
    AMOLED_PURE(
        displayName = "AMOLED Pure",
        tagline = "True black, compact rows & mono precision",
        category = AppThemeCategory.MODERN,
        supportsLightDarkVariant = false,
    ),
    NEON_GLASS(
        displayName = "Neon Glass",
        tagline = "Static frosted glass & electric cyan glow",
        category = AppThemeCategory.MODERN,
        supportsLightDarkVariant = false,
    ),
    SUNSET(
        displayName = "Sunset",
        tagline = "Warm amber-plum glass & large art cards",
        category = AppThemeCategory.MODERN,
        supportsLightDarkVariant = false,
    ),
    OCEAN(
        displayName = "Ocean",
        tagline = "Curved cerulean bar, glass & calm waves",
        category = AppThemeCategory.MODERN,
        supportsLightDarkVariant = true,
    ),
    MATERIAL_YOU(
        displayName = "Material You",
        tagline = "System dynamic colors & clean M3 style",
        category = AppThemeCategory.MODERN,
        supportsLightDarkVariant = true,
    ),
}

@Immutable
enum class AppThemeCategory(val label: String) {
    ISLAMIC("Islamic Skins"),
    MODERN("Modern Skins"),
}

@Immutable
enum class NavBarStyle {
    /** Detached rounded pill hovering above bottom edge. */
    FLOATING_PILL,
    /** Edge-to-edge minimal flat bar with subtle top hairline. */
    FLAT_BAR,
    /** Sleek icon-only bar (and glowing NavigationRail on tablets) with active radial glow. */
    ICON_ONLY_GLOW,
    /** Sweeping arched/curved top bar with gentle center crest. */
    CURVED_TOP,
}

@Immutable
enum class TopBarStyle {
    CLEAN,
    ACCENT_BADGE,
    ORNATE_BORDER,
}

@Immutable
enum class TopBarLayoutStyle {
    /** Bold stacked editorial heading with generous vertical breathing room. */
    LARGE_TITLE,
    /** Balanced centered title flanked by leading emblem/back & trailing actions. */
    CENTERED,
    /** Compact tight single-line header for maximum content density. */
    MINIMAL,
}

@Immutable
enum class CardStyle {
    FLAT,
    OUTLINED,
    GLASS,
    ELEVATED,
    ORNATE,
}

@Immutable
enum class ListItemStyle {
    ROUNDED_CARDS,
    DIVIDER_LIST,
    COMPACT,
    LARGE_THUMBNAIL_CARDS,
}

@Immutable
enum class IconVisualStyle {
    FILLED,
    OUTLINED,
    DUOTONE,
}

@Immutable
enum class NowPlayingLayoutStyle {
    ART_CARD,
    DISC,
    MINIMAL,
    BLURRED_ART_CACHED,
}

@Immutable
enum class ControlShapeStyle {
    ROUND,
    SQUIRCLE,
    OUTLINED,
}

@Immutable
enum class SeekBarStyle {
    STANDARD,
    GRADIENT_GLOW,
    SLIM_MINIMAL,
}

@Immutable
enum class VideoControlStyle {
    CLASSIC_DARK,
    GLASS_PILL,
    GOLD_OUTLINE,
}

@Immutable
enum class ThemeIllustrationStyle {
    LANTERNS,
    CRESCENT_ARCH,
    KAABA_GEOMETRY,
    MINIMAL_RING,
    FESTIVE_STAR,
    GLASS_PRISM,
    WAVE_CREST,
    SUNSET_ORB,
    SAND_DUNE,
    BOTANICAL_ARCH,
    STARLIGHT,
    SYSTEM_BLOOM,
}

/**
 * Pure vector/geometric code-drawn wallpapers baked once into a cached bitmap.
 * No living beings, no Quranic verses, never animated.
 */
@Immutable
enum class AppWallpaperPattern {
    NONE,
    ARABESQUE,
    DOME_SILHOUETTE,
    STAR_HEXAGON,
    CRESCENT_STARS,
    WAVE_GEOMETRY,
    SUNSET_HORIZON,
    GEOMETRIC_DIAMOND,
    DESERT_DUNES,
    FANOUS_LANTERNS,
    FESTIVE_CRESCENT,
    ARABESQUE_BORDER,
    KAABA_GEOMETRIC,
    SOFT_LEAF_GEO,
    STARLIGHT_NIGHT,
    GRADIENT_ONLY,
}

@Immutable
data class AppThemeShapes(
    val cardCornerDp: Dp = 20.dp,
    val buttonCornerDp: Dp = 14.dp,
    val chipCornerDp: Dp = 12.dp,
    val bottomBarCornerDp: Dp = 26.dp,
    val sheetCornerDp: Dp = 26.dp,
    val seekThumbDp: Dp = 14.dp,
    val seekBarThicknessDp: Dp = 4.dp,
    val cardBorderWidthDp: Dp = 1.dp,
    val cardElevationDp: Dp = 0.dp,
    val listVerticalGapDp: Dp = 6.dp,
)

@Immutable
data class AppThemeTypographyTokens(
    val headingFamily: FontFamily = FontFamily.SansSerif,
    val bodyFamily: FontFamily = FontFamily.SansSerif,
    val headingWeight: FontWeight = FontWeight.Bold,
    val titleSizeSp: Float = 22f,
    val labelWeight: FontWeight = FontWeight.SemiBold,
)

/**
 * Complete structural style bundle so every screen changes geometry, layout,
 * typography, iconography, navigation chrome, player layout, and motion — not just colors.
 */
@Immutable
data class ThemeStyle(
    val navStyle: NavBarStyle,
    val cardStyle: CardStyle,
    val listStyle: ListItemStyle,
    val topBarLayoutStyle: TopBarLayoutStyle,
    val topBarAccentStyle: TopBarStyle,
    val iconStyle: IconVisualStyle,
    val nowPlayingLayout: NowPlayingLayoutStyle,
    val controlShapeStyle: ControlShapeStyle,
    val seekBarStyle: SeekBarStyle,
    val videoControlStyle: VideoControlStyle,
    val illustrationStyle: ThemeIllustrationStyle,
    val motionDurationMs: Int = 180,
)

/**
 * Complete self-contained design package provided via [LocalAppTheme].
 * Every screen, card, player, dialog, sheet, mini-player, and navigation bar reads from this.
 */
@Immutable
data class AppTheme(
    val id: AppThemeId,
    val name: String,
    val subtitle: String,
    val category: AppThemeCategory,
    val isLight: Boolean,
    val supportsLightDarkVariant: Boolean,
    val colors: ColorScheme,
    val accentSecondary: Color,
    val cardColor: Color,
    val cardBorderColor: Color,
    val navBarColor: Color,
    val topBarColor: Color,
    val seekActiveColor: Color,
    val seekSecondaryColor: Color,
    val iconTint: Color,
    val notificationAccentArgb: Int,
    val shapes: AppThemeShapes,
    val typeTokens: AppThemeTypographyTokens,
    val style: ThemeStyle,
    val wallpaperPattern: AppWallpaperPattern,
    val wallpaperAlpha: Float,
    val wallpaperTint: Color,
    val wallpaperSecondaryTint: Color,
    val splashTopColor: Color,
    val splashBottomColor: Color,
    val splashAccentColor: Color,
) {
    // Convenience aliases matching existing callers
    val navStyle: NavBarStyle get() = style.navStyle
    val topBarStyle: TopBarStyle get() = style.topBarAccentStyle
    val topBarLayoutStyle: TopBarLayoutStyle get() = style.topBarLayoutStyle
    val cardStyle: CardStyle get() = style.cardStyle
    val listItemStyle: ListItemStyle get() = style.listStyle
    val iconStyle: IconVisualStyle get() = style.iconStyle
    val nowPlayingLayout: NowPlayingLayoutStyle get() = style.nowPlayingLayout
    val controlShapeStyle: ControlShapeStyle get() = style.controlShapeStyle
    val seekBarStyle: SeekBarStyle get() = style.seekBarStyle
    val videoControlStyle: VideoControlStyle get() = style.videoControlStyle
    val illustrationStyle: ThemeIllustrationStyle get() = style.illustrationStyle
    val motionDurationMs: Int get() = style.motionDurationMs
}

val LocalAppTheme = staticCompositionLocalOf<AppTheme> {
    error("LocalAppTheme must be provided by VeloPlayTheme")
}
