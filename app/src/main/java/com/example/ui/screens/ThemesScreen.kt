package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Brightness4
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AppTheme
import com.example.ui.theme.AppThemeCategory
import com.example.ui.theme.AppThemeId
import com.example.ui.theme.AppWallpaperPattern
import com.example.ui.theme.CardStyle
import com.example.ui.theme.ControlShapeStyle
import com.example.ui.theme.LocalAppTheme
import com.example.ui.theme.NavBarStyle
import com.example.ui.theme.ThemedTopBarAccentRule
import com.example.ui.theme.resolveAppTheme
import com.example.ui.theme.themedCardBorder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun ThemesScreen(
    selectedThemeId: AppThemeId,
    followSystemLightDark: Boolean,
    autoIslamicThemeEnabled: Boolean,
    onSelectTheme: (AppThemeId) -> Unit,
    onToggleFollowSystemLightDark: (Boolean) -> Unit,
    onToggleAutoIslamicTheme: (Boolean) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    val activeTheme = LocalAppTheme.current
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()

    val islamicThemes = remember(context, systemDark, followSystemLightDark) {
        AppThemeId.entries
            .filter { it.category == AppThemeCategory.ISLAMIC && !it.isOccasion }
            .map { id ->
                resolveAppTheme(
                    id = id,
                    context = context,
                    systemDark = systemDark,
                    followSystemLightDark = followSystemLightDark,
                    useArabicScript = false,
                )
            }
    }

    val occasionThemes = remember(context, systemDark, followSystemLightDark) {
        AppThemeId.entries
            .filter { it.isOccasion }
            .map { id ->
                resolveAppTheme(
                    id = id,
                    context = context,
                    systemDark = systemDark,
                    followSystemLightDark = followSystemLightDark,
                    useArabicScript = false,
                )
            }
    }

    val modernThemes = remember(context, systemDark, followSystemLightDark) {
        AppThemeId.entries
            .filter { it.category == AppThemeCategory.MODERN }
            .map { id ->
                resolveAppTheme(
                    id = id,
                    context = context,
                    systemDark = systemDark,
                    followSystemLightDark = followSystemLightDark,
                    useArabicScript = false,
                )
            }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(activeTheme.colors.background)
            .displayCutoutPadding()
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        // Top Bar
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(horizontal = 8.dp, vertical = 6.dp),
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("themes_back_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = activeTheme.colors.onBackground,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Themes",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = activeTheme.colors.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "Active: ${activeTheme.name}",
                    style = MaterialTheme.typography.bodySmall,
                    color = activeTheme.colors.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Surface(
                shape = CircleShape,
                color = activeTheme.colors.primaryContainer,
                modifier = Modifier.padding(end = 8.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Palette,
                        contentDescription = null,
                        tint = activeTheme.colors.onPrimaryContainer,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "${AppThemeId.entries.size} Skins",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = activeTheme.colors.onPrimaryContainer,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }

        ThemedTopBarAccentRule()

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 160.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            // Live Theme Preview Hero Banner showing the active skin's full design tokens
            item(span = { GridItemSpan(maxLineSpan) }, key = "live_theme_preview") {
                LiveThemePreviewBanner(theme = activeTheme)
            }

            // Optional follow-system light/dark toggle for dual-variant skins
            if (selectedThemeId.supportsLightDarkVariant) {
                item(span = { GridItemSpan(maxLineSpan) }, key = "follow_system_card") {
                    Surface(
                        shape = RoundedCornerShape(activeTheme.shapes.cardCornerDp),
                        color = activeTheme.cardColor,
                        contentColor = activeTheme.colors.onSurface,
                        border = themedCardBorder(activeTheme),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onToggleFollowSystemLightDark(!followSystemLightDark) }
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                                .testTag("theme_follow_system_row"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Brightness4,
                                contentDescription = null,
                                tint = activeTheme.colors.primary,
                                modifier = Modifier.size(22.dp),
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Follow System Light / Dark",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = activeTheme.colors.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "Switches ${activeTheme.name} to match system appearance",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = activeTheme.colors.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Switch(
                                checked = followSystemLightDark,
                                onCheckedChange = onToggleFollowSystemLightDark,
                                modifier = Modifier.testTag("theme_follow_system_switch"),
                            )
                        }
                    }
                }
            }

            // Optional auto-suggest theme based on Islamic (Umm al-Qura) calendar (default OFF)
            item(span = { GridItemSpan(maxLineSpan) }, key = "auto_islamic_theme_card") {
                Surface(
                    shape = RoundedCornerShape(activeTheme.shapes.cardCornerDp),
                    color = activeTheme.cardColor,
                    contentColor = activeTheme.colors.onSurface,
                    border = themedCardBorder(activeTheme),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onToggleAutoIslamicTheme(!autoIslamicThemeEnabled) }
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                            .testTag("theme_auto_islamic_row"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = activeTheme.colors.primary,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Auto theme by Islamic date",
                                style = MaterialTheme.typography.titleSmall,
                                color = activeTheme.colors.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "Suggests matching skin on Ramadan, Eid, Hajj & Jumu'ah",
                                style = MaterialTheme.typography.bodySmall,
                                color = activeTheme.colors.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Switch(
                            checked = autoIslamicThemeEnabled,
                            onCheckedChange = onToggleAutoIslamicTheme,
                            modifier = Modifier.testTag("theme_auto_islamic_switch"),
                        )
                    }
                }
            }

            // Islamic Occasion Collection Header
            item(span = { GridItemSpan(maxLineSpan) }, key = "header_islamic_occasions") {
                ThemeSectionHeader(
                    title = "Islamic Occasions",
                    subtitle = "Seasonal skins for Ramadan, Eid, Hajj, Jumu'ah & Laylat al-Qadr",
                    accentColor = activeTheme.accentSecondary,
                )
            }

            items(
                items = occasionThemes,
                key = { it.id.name },
                contentType = { "theme_card" },
            ) { skin ->
                ThemePreviewCard(
                    previewTheme = skin,
                    isSelected = skin.id == selectedThemeId,
                    onClick = { onSelectTheme(skin.id) },
                )
            }

            // Islamic Collection Header
            item(span = { GridItemSpan(maxLineSpan) }, key = "header_islamic") {
                Spacer(Modifier.height(4.dp))
                ThemeSectionHeader(
                    title = AppThemeCategory.ISLAMIC.label,
                    subtitle = "Geometric heritage, calm palettes & gold detailing",
                    accentColor = activeTheme.colors.primary,
                )
            }

            items(
                items = islamicThemes,
                key = { it.id.name },
                contentType = { "theme_card" },
            ) { skin ->
                ThemePreviewCard(
                    previewTheme = skin,
                    isSelected = skin.id == selectedThemeId,
                    onClick = { onSelectTheme(skin.id) },
                )
            }

            // Modern Collection Header
            item(span = { GridItemSpan(maxLineSpan) }, key = "header_modern") {
                Spacer(Modifier.height(4.dp))
                ThemeSectionHeader(
                    title = AppThemeCategory.MODERN.label,
                    subtitle = "Clean contrast, glass cards, horizons & Material You",
                    accentColor = activeTheme.colors.primary,
                )
            }

            items(
                items = modernThemes,
                key = { it.id.name },
                contentType = { "theme_card" },
            ) { skin ->
                ThemePreviewCard(
                    previewTheme = skin,
                    isSelected = skin.id == selectedThemeId,
                    onClick = { onSelectTheme(skin.id) },
                )
            }
        }
    }
}

@Composable
private fun ThemeSectionHeader(
    title: String,
    subtitle: String,
    accentColor: Color,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 2.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.AutoAwesome,
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ThemePreviewCard(
    previewTheme: AppTheme,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val activeTheme = LocalAppTheme.current
    val cardShape = RoundedCornerShape(previewTheme.shapes.cardCornerDp.coerceAtMost(24.dp))
    val border = if (isSelected) {
        BorderStroke(2.2.dp, activeTheme.colors.primary)
    } else {
        themedCardBorder(previewTheme)
    }

    Surface(
        shape = cardShape,
        color = activeTheme.cardColor,
        contentColor = activeTheme.colors.onSurface,
        border = border,
        shadowElevation = if (isSelected) 4.dp else 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .clickable(onClick = onClick)
            .testTag("theme_card_${previewTheme.id.name.lowercase()}"),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Live Mini App Screen Preview
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp)
                    .background(previewTheme.colors.background),
            ) {
                // Static miniature geometric wallpaper swatch
                MiniWallpaperCanvas(
                    theme = previewTheme,
                    modifier = Modifier.fillMaxSize(),
                )

                Column(
                    verticalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(10.dp),
                ) {
                    // Mini Top Bar
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Box(
                            modifier = Modifier
                                .width(52.dp)
                                .height(8.dp)
                                .clip(CircleShape)
                                .background(previewTheme.colors.onBackground.copy(alpha = 0.85f)),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(previewTheme.colors.primary),
                            )
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(previewTheme.accentSecondary),
                            )
                        }
                    }

                    // Mini Content Card + Mini Player Strip
                    Surface(
                        shape = RoundedCornerShape((previewTheme.shapes.cardCornerDp * 0.65f).coerceIn(6.dp, 14.dp)),
                        color = previewTheme.cardColor,
                        contentColor = previewTheme.colors.onSurface,
                        border = when (previewTheme.cardStyle) {
                            CardStyle.ORNATE -> BorderStroke(1.dp, previewTheme.accentSecondary.copy(alpha = 0.7f))
                            CardStyle.GLASS -> BorderStroke(1.dp, previewTheme.colors.primary.copy(alpha = 0.55f))
                            CardStyle.OUTLINED -> BorderStroke(0.9.dp, previewTheme.cardBorderColor)
                            else -> null
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
                        ) {
                            // Mini album/video thumb
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(
                                        Brush.linearGradient(
                                            listOf(
                                                previewTheme.colors.primary,
                                                previewTheme.accentSecondary,
                                            ),
                                        ),
                                    ),
                            )
                            Spacer(Modifier.width(7.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.78f)
                                        .height(6.dp)
                                        .clip(CircleShape)
                                        .background(previewTheme.colors.onSurface.copy(alpha = 0.85f)),
                                )
                                Spacer(Modifier.height(4.dp))
                                // Mini seek bar
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(3.dp)
                                        .clip(CircleShape)
                                        .background(previewTheme.colors.outlineVariant.copy(alpha = 0.45f)),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(0.6f)
                                            .height(3.dp)
                                            .clip(CircleShape)
                                            .background(
                                                Brush.horizontalGradient(
                                                    listOf(
                                                        previewTheme.seekActiveColor,
                                                        previewTheme.seekSecondaryColor,
                                                    ),
                                                ),
                                            ),
                                    )
                                }
                            }
                            Spacer(Modifier.width(6.dp))
                            // Mini Play Control reflecting controlShapeStyle
                            val controlShape = when (previewTheme.controlShapeStyle) {
                                ControlShapeStyle.ROUND -> CircleShape
                                ControlShapeStyle.SQUIRCLE -> RoundedCornerShape(7.dp)
                                ControlShapeStyle.OUTLINED -> CircleShape
                            }
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(controlShape)
                                    .then(
                                        if (previewTheme.controlShapeStyle == ControlShapeStyle.OUTLINED) {
                                            Modifier.border(1.2.dp, previewTheme.colors.primary, controlShape)
                                        } else {
                                            Modifier.background(previewTheme.colors.primary)
                                        },
                                    ),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    tint = if (previewTheme.controlShapeStyle == ControlShapeStyle.OUTLINED) {
                                        previewTheme.colors.primary
                                    } else {
                                        previewTheme.colors.onPrimary
                                    },
                                    modifier = Modifier.size(13.dp),
                                )
                            }
                        }
                    }

                    // Mini Bottom Navigation Bar reflecting navStyle
                    when (previewTheme.navStyle) {
                        NavBarStyle.FLOATING_PILL -> {
                            Surface(
                                shape = CircleShape,
                                color = previewTheme.navBarColor,
                                contentColor = previewTheme.colors.onSurface,
                                border = BorderStroke(0.7.dp, previewTheme.cardBorderColor.copy(alpha = 0.7f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(18.dp),
                            ) {
                                MiniNavDots(previewTheme, pillHighlight = true)
                            }
                        }
                        NavBarStyle.FLAT_BAR -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(18.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(previewTheme.navBarColor),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(0.8.dp)
                                        .background(previewTheme.cardBorderColor),
                                )
                                MiniNavDots(previewTheme, pillHighlight = false)
                            }
                        }
                        NavBarStyle.CURVED_TOP -> {
                            Surface(
                                shape = com.example.ui.theme.CurvedTopBarShape(14f),
                                color = previewTheme.navBarColor,
                                contentColor = previewTheme.colors.onSurface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(20.dp),
                            ) {
                                MiniNavDots(previewTheme, pillHighlight = true)
                            }
                        }
                        NavBarStyle.ICON_ONLY_GLOW -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(18.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(previewTheme.navBarColor),
                            ) {
                                MiniNavDots(previewTheme, glowHighlight = true)
                            }
                        }
                    }
                }

                // Active Checkmark Badge
                if (isSelected) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(activeTheme.colors.primary),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Active theme",
                            tint = activeTheme.colors.onPrimary,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                }
            }

            // Card Footer Label
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = previewTheme.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        fontFamily = previewTheme.typeTokens.headingFamily,
                        color = activeTheme.colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (previewTheme.supportsLightDarkVariant) {
                        Text(
                            text = "L/D",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = activeTheme.colors.primary,
                            modifier = Modifier
                                .padding(start = 6.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(activeTheme.colors.primaryContainer.copy(alpha = 0.7f))
                                .padding(horizontal = 5.dp, vertical = 2.dp),
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = previewTheme.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = activeTheme.colors.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 14.sp,
                )
            }
        }
    }
}

@Composable
private fun MiniNavDots(
    theme: AppTheme,
    pillHighlight: Boolean = false,
    glowHighlight: Boolean = false,
) {
    Row(
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxSize(),
    ) {
        repeat(4) { index ->
            val selected = index == 0
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(width = if (selected && pillHighlight) 20.dp else 12.dp, height = 11.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            selected && pillHighlight -> theme.colors.primaryContainer
                            selected && glowHighlight -> theme.colors.primary.copy(alpha = 0.25f)
                            else -> Color.Transparent
                        },
                    ),
            ) {
                Box(
                    modifier = Modifier
                        .size(if (selected) 5.5.dp else 4.5.dp)
                        .clip(CircleShape)
                        .background(
                            if (selected) theme.colors.primary
                            else theme.colors.onSurfaceVariant.copy(alpha = 0.5f),
                        ),
                )
            }
        }
    }
}

@Composable
private fun MiniWallpaperCanvas(
    theme: AppTheme,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val tint = theme.wallpaperTint
        val secondary = theme.wallpaperSecondaryTint
        val alpha = (theme.wallpaperAlpha * 2.1f).coerceIn(0.08f, 0.34f)

        // Subtle base gradient sweep
        drawRect(
            brush = Brush.verticalGradient(
                listOf(
                    theme.splashTopColor.copy(alpha = if (theme.isLight) 0.14f else 0.42f),
                    theme.colors.background,
                ),
            ),
        )

        when (theme.wallpaperPattern) {
            AppWallpaperPattern.ARABESQUE, AppWallpaperPattern.STAR_HEXAGON -> {
                val cx = w * 0.78f
                val cy = h * 0.26f
                val r = w * 0.28f
                val path = Path()
                for (i in 0 until 16) {
                    val rad = if (i % 2 == 0) r else r * 0.56f
                    val a = i * (PI / 8.0)
                    val x = cx + cos(a).toFloat() * rad
                    val y = cy + sin(a).toFloat() * rad
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
                drawPath(path, tint.copy(alpha = alpha), style = Stroke(width = 1.6f))
                drawCircle(secondary.copy(alpha = alpha * 0.7f), radius = r * 0.35f, center = Offset(cx, cy), style = Stroke(1.2f))
            }
            AppWallpaperPattern.DOME_SILHOUETTE -> {
                val path = Path().apply {
                    moveTo(w * 0.55f, h)
                    lineTo(w * 0.55f, h * 0.55f)
                    quadraticTo(w * 0.72f, h * 0.12f, w * 0.89f, h * 0.55f)
                    lineTo(w * 0.89f, h)
                    close()
                }
                drawPath(path, tint.copy(alpha = alpha * 0.85f))
            }
            AppWallpaperPattern.CRESCENT_STARS -> {
                val center = Offset(w * 0.78f, h * 0.25f)
                drawCircle(tint.copy(alpha = alpha * 0.9f), radius = w * 0.22f, center = center, style = Stroke(1.6f))
                drawCircle(secondary.copy(alpha = alpha * 0.7f), radius = w * 0.12f, center = Offset(w * 0.22f, h * 0.3f), style = Stroke(1.2f))
            }
            AppWallpaperPattern.WAVE_GEOMETRY -> {
                for (i in 0..2) {
                    val yBase = h * (0.25f + i * 0.22f)
                    val wave = Path().apply {
                        moveTo(0f, yBase)
                        cubicTo(w * 0.3f, yBase - 14f, w * 0.65f, yBase + 14f, w, yBase - 6f)
                    }
                    drawPath(wave, tint.copy(alpha = alpha * (1f - i * 0.2f)), style = Stroke(1.6f))
                }
            }
            AppWallpaperPattern.SUNSET_HORIZON -> {
                drawRect(
                    brush = Brush.verticalGradient(
                        listOf(
                            secondary.copy(alpha = 0.28f),
                            tint.copy(alpha = 0.18f),
                            Color.Transparent,
                        ),
                    ),
                )
                drawRoundRect(
                    color = secondary.copy(alpha = 0.28f),
                    topLeft = Offset(w * 0.58f, h * 0.14f),
                    size = Size(w * 0.28f, w * 0.28f),
                    cornerRadius = CornerRadius(999f, 999f),
                )
            }
            AppWallpaperPattern.GEOMETRIC_DIAMOND -> {
                val cx = w * 0.78f
                val cy = h * 0.28f
                val d = w * 0.19f
                val path = Path().apply {
                    moveTo(cx, cy - d)
                    lineTo(cx + d, cy)
                    lineTo(cx, cy + d)
                    lineTo(cx - d, cy)
                    close()
                }
                drawPath(path, tint.copy(alpha = alpha), style = Stroke(width = 1.6f))
                drawCircle(secondary.copy(alpha = alpha * 0.7f), radius = d * 0.35f, center = Offset(cx, cy), style = Stroke(1.2f))
            }
            AppWallpaperPattern.DESERT_DUNES -> {
                val dune1 = Path().apply {
                    moveTo(0f, h * 0.80f)
                    quadraticTo(w * 0.35f, h * 0.56f, w, h * 0.76f)
                    lineTo(w, h)
                    lineTo(0f, h)
                    close()
                }
                drawPath(dune1, tint.copy(alpha = alpha * 0.75f))
                val dune2 = Path().apply {
                    moveTo(0f, h * 0.90f)
                    quadraticTo(w * 0.68f, h * 0.68f, w, h * 0.88f)
                    lineTo(w, h)
                    lineTo(0f, h)
                    close()
                }
                drawPath(dune2, secondary.copy(alpha = alpha * 0.65f))
            }
            AppWallpaperPattern.FANOUS_LANTERNS -> {
                val lx = w * 0.28f
                val ly = h * 0.32f
                val lr = w * 0.08f
                drawLine(secondary.copy(alpha = alpha), Offset(lx, 0f), Offset(lx, ly - lr), strokeWidth = 1.2f)
                val lamp = Path().apply {
                    moveTo(lx, ly - lr)
                    lineTo(lx + lr * 0.7f, ly)
                    lineTo(lx + lr * 0.45f, ly + lr * 1.1f)
                    lineTo(lx - lr * 0.45f, ly + lr * 1.1f)
                    lineTo(lx - lr * 0.7f, ly)
                    close()
                }
                drawPath(lamp, tint.copy(alpha = alpha * 0.9f))
                drawCircle(tint.copy(alpha = alpha * 0.4f), radius = lr * 1.9f, center = Offset(lx, ly + lr * 0.2f))
                drawCircle(tint.copy(alpha = alpha * 0.95f), radius = w * 0.12f, center = Offset(w * 0.78f, h * 0.26f), style = Stroke(1.8f))
            }
            AppWallpaperPattern.FESTIVE_CRESCENT -> {
                drawCircle(tint.copy(alpha = alpha * 0.85f), radius = w * 0.14f, center = Offset(w * 0.78f, h * 0.26f), style = Stroke(1.8f))
                drawCircle(secondary.copy(alpha = alpha * 0.65f), radius = w * 0.08f, center = Offset(w * 0.24f, h * 0.34f), style = Stroke(1.4f))
                drawCircle(tint.copy(alpha = alpha * 0.55f), radius = w * 0.05f, center = Offset(w * 0.50f, h * 0.22f))
            }
            AppWallpaperPattern.ARABESQUE_BORDER -> {
                drawRoundRect(
                    color = tint.copy(alpha = alpha * 0.8f),
                    topLeft = Offset(8f, 8f),
                    size = Size(w - 16f, h - 16f),
                    cornerRadius = CornerRadius(12f, 12f),
                    style = Stroke(1.3f),
                )
                val cx = w * 0.74f
                val cy = h * 0.32f
                val d = w * 0.14f
                val star = Path().apply {
                    for (i in 0 until 16) {
                        val rad = if (i % 2 == 0) d else d * 0.48f
                        val a = i * (PI / 8.0)
                        val px = cx + cos(a).toFloat() * rad
                        val py = cy + sin(a).toFloat() * rad
                        if (i == 0) moveTo(px, py) else lineTo(px, py)
                    }
                    close()
                }
                drawPath(star, tint.copy(alpha = alpha * 0.85f), style = Stroke(1.2f))
            }
            AppWallpaperPattern.KAABA_GEOMETRIC -> {
                drawRect(
                    color = secondary.copy(alpha = alpha * 0.85f),
                    topLeft = Offset(0f, h * 0.24f),
                    size = Size(w, 6f),
                )
                drawRect(
                    color = tint.copy(alpha = alpha * 0.55f),
                    topLeft = Offset(w * 0.62f, h * 0.48f),
                    size = Size(w * 0.22f, w * 0.22f),
                    style = Stroke(1.4f),
                )
            }
            AppWallpaperPattern.SOFT_LEAF_GEO -> {
                for (i in 0..2) {
                    val x0 = w * (0.18f + i * 0.32f)
                    val y0 = h * 0.34f
                    val arch = Path().apply {
                        moveTo(x0 - w * 0.16f, y0 + 12f)
                        quadraticTo(x0, y0 - 18f, x0 + w * 0.16f, y0 + 12f)
                    }
                    drawPath(arch, tint.copy(alpha = alpha * 0.75f), style = Stroke(1.4f))
                }
            }
            AppWallpaperPattern.STARLIGHT_NIGHT -> {
                drawCircle(tint.copy(alpha = alpha * 0.9f), radius = w * 0.11f, center = Offset(w * 0.76f, h * 0.26f), style = Stroke(1.7f))
                listOf(0.20f to 0.22f, 0.42f to 0.16f, 0.32f to 0.36f, 0.56f to 0.30f, 0.84f to 0.44f).forEachIndexed { idx, (fx, fy) ->
                    drawCircle(secondary.copy(alpha = alpha * 0.9f), radius = if (idx % 2 == 0) 2.6f else 1.8f, center = Offset(w * fx, h * fy))
                }
            }
            AppWallpaperPattern.GRADIENT_ONLY, AppWallpaperPattern.NONE -> Unit
        }
    }
}

@Composable
private fun LiveThemePreviewBanner(theme: AppTheme) {
    val shape = RoundedCornerShape(theme.shapes.cardCornerDp.coerceAtMost(24.dp))
    Surface(
        shape = shape,
        color = theme.colors.background,
        border = themedCardBorder(theme, highlighted = true),
        shadowElevation = theme.shapes.cardElevationDp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("live_theme_preview_card"),
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            MiniWallpaperCanvas(
                theme = theme,
                modifier = Modifier.matchParentSize(),
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "LIVE THEME PREVIEW",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp,
                            color = theme.colors.primary,
                        )
                        Text(
                            text = theme.name,
                            style = MaterialTheme.typography.titleLarge,
                            fontFamily = theme.typeTokens.headingFamily,
                            fontWeight = FontWeight.Bold,
                            color = theme.colors.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = theme.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = theme.colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(theme.shapes.buttonCornerDp),
                        color = theme.colors.primaryContainer,
                    ) {
                        Text(
                            text = "${theme.navStyle.name.replace('_', ' ')}",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = theme.colors.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            maxLines = 1,
                        )
                    }
                }

                // Color token swatch strip + control style summary
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    listOf(
                        theme.colors.primary,
                        theme.accentSecondary,
                        theme.colors.surfaceContainerHigh,
                        theme.cardBorderColor,
                    ).forEach { swatch ->
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(swatch)
                                .border(1.dp, theme.colors.onSurface.copy(alpha = 0.25f), CircleShape),
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = "${theme.navStyle.name.replace('_', ' ')} • ${theme.cardStyle.name} • ${theme.listItemStyle.name.replace('_', ' ')}",
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = theme.colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
