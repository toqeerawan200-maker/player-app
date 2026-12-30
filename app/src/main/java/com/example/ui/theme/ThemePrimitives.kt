package com.example.ui.theme

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Immutable
data class ThemedNavItem(
    val id: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val selected: Boolean,
    val testTag: String,
    val onClick: () -> Unit,
)

/**
 * Custom smooth arched top edge shape used by [NavBarStyle.CURVED_TOP].
 */
class CurvedTopBarShape(private val archHeightPx: Float = 26f) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val arch = (archHeightPx * (density.density / 2.5f)).coerceIn(10f, size.height * 0.42f)
        val path = Path().apply {
            moveTo(0f, arch)
            cubicTo(
                size.width * 0.22f, -arch * 0.25f,
                size.width * 0.78f, -arch * 0.25f,
                size.width, arch,
            )
            lineTo(size.width, size.height)
            lineTo(0f, size.height)
            close()
        }
        return Outline.Generic(path)
    }
}

/**
 * Primary player control button shape based on the active [AppTheme].
 */
fun themedControlShape(theme: AppTheme): Shape = when (theme.controlShapeStyle) {
    ControlShapeStyle.ROUND -> CircleShape
    ControlShapeStyle.SQUIRCLE -> RoundedCornerShape(
        theme.shapes.buttonCornerDp.coerceIn(6.dp, 18.dp),
    )
    ControlShapeStyle.OUTLINED -> if (theme.shapes.buttonCornerDp <= 8.dp) {
        RoundedCornerShape(theme.shapes.buttonCornerDp)
    } else {
        CircleShape
    }
}

fun themedCardShape(theme: AppTheme): Shape = RoundedCornerShape(theme.shapes.cardCornerDp)
fun themedButtonShape(theme: AppTheme): Shape = RoundedCornerShape(theme.shapes.buttonCornerDp)
fun themedChipShape(theme: AppTheme): Shape = RoundedCornerShape(theme.shapes.chipCornerDp)
fun themedSheetShape(theme: AppTheme): Shape = RoundedCornerShape(
    topStart = theme.shapes.sheetCornerDp,
    topEnd = theme.shapes.sheetCornerDp,
)

/**
 * Returns the card border stroke for a theme card, emphasizing ornate/glass/outlined states.
 */
fun themedCardBorder(theme: AppTheme, highlighted: Boolean = false): BorderStroke? = when {
    highlighted -> BorderStroke(
        width = (theme.shapes.cardBorderWidthDp + 0.6.dp),
        color = theme.colors.primary,
    )
    theme.cardStyle == CardStyle.ORNATE -> BorderStroke(
        width = theme.shapes.cardBorderWidthDp.coerceAtLeast(1.dp),
        brush = Brush.linearGradient(
            listOf(
                theme.colors.primary.copy(alpha = 0.72f),
                theme.accentSecondary.copy(alpha = 0.45f),
                theme.colors.primary.copy(alpha = 0.72f),
            ),
        ),
    )
    theme.cardStyle == CardStyle.GLASS -> BorderStroke(
        width = theme.shapes.cardBorderWidthDp.coerceAtLeast(0.9.dp),
        brush = Brush.verticalGradient(
            listOf(
                (if (theme.isLight) Color.White else theme.colors.primary).copy(alpha = 0.56f),
                theme.cardBorderColor.copy(alpha = 0.24f),
            ),
        ),
    )
    theme.cardStyle == CardStyle.OUTLINED -> BorderStroke(
        width = theme.shapes.cardBorderWidthDp,
        color = theme.cardBorderColor,
    )
    theme.cardStyle == CardStyle.FLAT -> if (theme.shapes.cardCornerDp <= 8.dp) {
        BorderStroke(theme.shapes.cardBorderWidthDp, theme.cardBorderColor.copy(alpha = 0.55f))
    } else {
        null
    }
    theme.cardStyle == CardStyle.ELEVATED -> BorderStroke(
        width = theme.shapes.cardBorderWidthDp,
        color = theme.cardBorderColor.copy(alpha = 0.38f),
    )
    else -> null
}

/**
 * Surface fill color honoring CardStyle (static frosted glass vs elevated vs flat vs ornate).
 */
fun themedCardContainerColor(theme: AppTheme, highlighted: Boolean = false): Color = when {
    highlighted -> theme.colors.primaryContainer.copy(alpha = if (theme.isLight) 0.86f else 0.72f)
    theme.cardStyle == CardStyle.GLASS -> theme.cardColor.copy(alpha = if (theme.isLight) 0.86f else 0.76f)
    theme.cardStyle == CardStyle.FLAT -> theme.cardColor.copy(alpha = if (theme.isLight) 0.94f else 0.90f)
    theme.cardStyle == CardStyle.OUTLINED -> theme.colors.surface.copy(alpha = if (theme.isLight) 0.92f else 0.84f)
    else -> theme.cardColor
}

/**
 * Modifier adding subtle ornate corner diamonds or static glass specular sheen (zero live blur).
 */
fun Modifier.themedCardDecoration(theme: AppTheme, cornerDp: Dp = theme.shapes.cardCornerDp): Modifier =
    when (theme.cardStyle) {
        CardStyle.ORNATE -> this.drawWithCache {
            val accent = theme.colors.primary.copy(alpha = 0.52f)
            val d = 3.2.dp.toPx()
            val inset = 8.dp.toPx().coerceAtLeast(cornerDp.toPx() * 0.42f)
            val diamond = Path()
            onDrawWithContent {
                drawContent()
                val pts = listOf(
                    Offset(inset, inset),
                    Offset(size.width - inset, inset),
                    Offset(inset, size.height - inset),
                    Offset(size.width - inset, size.height - inset),
                )
                for (p in pts) {
                    diamond.reset()
                    diamond.moveTo(p.x, p.y - d)
                    diamond.lineTo(p.x + d, p.y)
                    diamond.lineTo(p.x, p.y + d)
                    diamond.lineTo(p.x - d, p.y)
                    diamond.close()
                    drawPath(diamond, color = accent)
                }
            }
        }
        CardStyle.GLASS -> this.drawWithCache {
            val sheenBrush = Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = if (theme.isLight) 0.34f else 0.14f),
                    Color.Transparent,
                ),
                startY = 0f,
                endY = size.height * 0.52f,
            )
            val r = CornerRadius(cornerDp.toPx(), cornerDp.toPx())
            onDrawWithContent {
                drawRoundRect(brush = sheenBrush, cornerRadius = r)
                drawContent()
            }
        }
        else -> this
    }

/**
 * Reusable theme-driven card container with optional press-scale feedback, ornate corners,
 * static glass sheen, outline border, or soft elevation — zero blur, cheap GPU draw.
 */
@Composable
fun ThemedSurfaceCard(
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    cornerDp: Dp? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val theme = LocalAppTheme.current
    val resolvedCorner = cornerDp ?: theme.shapes.cardCornerDp
    val shape = RoundedCornerShape(resolvedCorner)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (onClick != null && pressed) 0.985f else 1f,
        animationSpec = tween(durationMillis = (theme.motionDurationMs / 2).coerceIn(60, 120)),
        label = "card_press",
    )
    val elevation = when (theme.cardStyle) {
        CardStyle.ELEVATED -> theme.shapes.cardElevationDp.coerceAtLeast(2.dp)
        CardStyle.ORNATE -> theme.shapes.cardElevationDp
        else -> 0.dp
    }

    Surface(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = androidx.compose.material3.ripple(),
                        onClick = onClick,
                    )
                } else {
                    Modifier
                },
            ),
        shape = shape,
        color = themedCardContainerColor(theme, highlighted),
        contentColor = theme.colors.onSurface,
        border = themedCardBorder(theme, highlighted),
        shadowElevation = elevation,
        tonalElevation = if (theme.cardStyle == CardStyle.ELEVATED) 2.dp else 0.dp,
    ) {
        Column(
            modifier = Modifier.themedCardDecoration(theme, resolvedCorner),
            content = content,
        )
    }
}

/**
 * Icon wrapper adapting visually to [IconVisualStyle]: FILLED, OUTLINED, or DUOTONE badge.
 */
@Composable
fun ThemedIconBadge(
    icon: ImageVector,
    selectedIcon: ImageVector = icon,
    selected: Boolean = false,
    contentDescription: String? = null,
    tint: Color? = null,
    badgeSize: Dp = 36.dp,
    iconSize: Dp = 20.dp,
    modifier: Modifier = Modifier,
) {
    val theme = LocalAppTheme.current
    val resolvedTint = tint ?: if (selected) theme.colors.primary else theme.iconTint
    val glyph = if (selected && theme.iconStyle == IconVisualStyle.FILLED) selectedIcon else icon
    when (theme.iconStyle) {
        IconVisualStyle.DUOTONE -> {
            val shape = if (theme.shapes.chipCornerDp >= 20.dp) CircleShape else RoundedCornerShape(theme.shapes.chipCornerDp)
            Box(
                contentAlignment = Alignment.Center,
                modifier = modifier
                    .size(badgeSize)
                    .clip(shape)
                    .background(resolvedTint.copy(alpha = if (selected) 0.22f else 0.13f))
                    .border(
                        width = if (selected) 1.dp else 0.6.dp,
                        color = resolvedTint.copy(alpha = if (selected) 0.45f else 0.20f),
                        shape = shape,
                    ),
            ) {
                Icon(glyph, contentDescription = contentDescription, tint = resolvedTint, modifier = Modifier.size(iconSize))
            }
        }
        IconVisualStyle.OUTLINED -> {
            val shape = RoundedCornerShape(theme.shapes.chipCornerDp.coerceAtMost(14.dp))
            Box(
                contentAlignment = Alignment.Center,
                modifier = modifier
                    .size(badgeSize)
                    .clip(shape)
                    .border(
                        width = 1.dp,
                        color = resolvedTint.copy(alpha = if (selected) 0.72f else 0.34f),
                        shape = shape,
                    ),
            ) {
                Icon(glyph, contentDescription = contentDescription, tint = resolvedTint, modifier = Modifier.size(iconSize))
            }
        }
        IconVisualStyle.FILLED -> {
            val shape = if (theme.shapes.buttonCornerDp >= 20.dp) CircleShape else RoundedCornerShape(theme.shapes.chipCornerDp)
            Box(
                contentAlignment = Alignment.Center,
                modifier = modifier
                    .size(badgeSize)
                    .clip(shape)
                    .background(if (selected) theme.colors.primary else resolvedTint.copy(alpha = 0.14f)),
            ) {
                Icon(
                    glyph,
                    contentDescription = contentDescription,
                    tint = if (selected) theme.colors.onPrimary else resolvedTint,
                    modifier = Modifier.size(iconSize),
                )
            }
        }
    }
}

/**
 * Shared primary header bar used by Videos, Music, Settings, Eq, and Tools.
 * Guarantees:
 * - Identical app logo at start (or back arrow in drill-down)
 * - Left/start-aligned single-line title next to the logo (never shifted right or centered)
 * - Solid theme surface backing so nothing scrolls or bleeds behind the header
 * - Safe sizing across 320dp, font scale 1.0/1.3/2.0, Bold text, RTL, and landscape
 */
@Composable
fun VeloSharedTopBar(
    title: String,
    subtitle: String? = null,
    showLogo: Boolean = true,
    onBack: (() -> Unit)? = null,
    titleColor: Color? = null,
    applyStatusBarsPadding: Boolean = false,
    actions: @Composable RowScope.() -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val theme = LocalAppTheme.current
    val resolvedTitleColor = titleColor ?: theme.colors.onSurface
    val logoShape = RoundedCornerShape(theme.shapes.chipCornerDp.coerceAtMost(12.dp))

    Surface(
        color = theme.colors.surface.copy(alpha = 0.96f),
        contentColor = theme.colors.onSurface,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = modifier
            .fillMaxWidth()
            .then(if (applyStatusBarsPadding) Modifier.statusBarsPadding() else Modifier),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .padding(start = if (onBack != null) 4.dp else 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                when {
                    onBack != null -> {
                        androidx.compose.material3.IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("topbar_back_btn"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = androidx.compose.ui.res.stringResource(com.example.R.string.cd_back),
                                tint = theme.colors.onSurface,
                            )
                        }
                    }
                    showLogo -> {
                        androidx.compose.foundation.Image(
                            painter = androidx.compose.ui.res.painterResource(com.example.R.drawable.ic_veloplay_mark),
                            contentDescription = "VeloPlay",
                            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                            modifier = Modifier
                                .size(32.dp)
                                .clip(logoShape)
                                .border(
                                    width = 1.dp,
                                    color = theme.colors.primary.copy(alpha = 0.55f),
                                    shape = logoShape,
                                ),
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.Start,
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = theme.typeTokens.headingWeight,
                        color = resolvedTitleColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Start,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Spacer(Modifier.height(1.dp))
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = theme.colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Start,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    content = actions,
                )
            }
            ThemedTopBarAccentRule()
            HorizontalDivider(
                thickness = 0.6.dp,
                color = theme.cardBorderColor.copy(alpha = 0.42f),
            )
        }
    }
}

/**
 * Theme-driven top app bar with solid themed backing so content never draws behind it.
 * Uses start-aligned title placement when leading/trailing widths differ so titles never shift awkwardly.
 */
@Composable
fun ThemedTopBar(
    title: String,
    subtitle: String? = null,
    leadingContent: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    titleColor: Color? = null,
    applyStatusBarsPadding: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val theme = LocalAppTheme.current
    val resolvedTitleColor = titleColor ?: theme.colors.onSurface

    Surface(
        color = theme.colors.surface.copy(alpha = 0.96f),
        contentColor = theme.colors.onSurface,
        modifier = modifier
            .fillMaxWidth()
            .then(if (applyStatusBarsPadding) Modifier.statusBarsPadding() else Modifier),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            when (theme.topBarLayoutStyle) {
                TopBarLayoutStyle.LARGE_TITLE -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (leadingContent != null) {
                            leadingContent()
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.Start,
                        ) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = theme.typeTokens.headingWeight,
                                color = resolvedTitleColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Start,
                            )
                            if (!subtitle.isNullOrBlank()) {
                                Spacer(Modifier.height(1.dp))
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = theme.colors.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            content = actions,
                        )
                    }
                }

                TopBarLayoutStyle.CENTERED, TopBarLayoutStyle.MINIMAL -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = if (theme.topBarLayoutStyle == TopBarLayoutStyle.MINIMAL) 52.dp else 56.dp)
                            .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (leadingContent != null) {
                            leadingContent()
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.Start,
                        ) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = theme.typeTokens.headingWeight,
                                color = resolvedTitleColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Start,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            if (!subtitle.isNullOrBlank()) {
                                Spacer(Modifier.height(1.dp))
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = theme.colors.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Start,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            content = actions,
                        )
                    }
                }
            }
            ThemedTopBarAccentRule()
            HorizontalDivider(
                thickness = 0.6.dp,
                color = theme.cardBorderColor.copy(alpha = 0.42f),
            )
        }
    }
}

/**
 * Scrollable, RTL-safe single-line tab strip with solid themed surface backing so tabs
 * remain crisp and separated from both the top bar and any background wallpaper artwork.
 */
@Composable
fun ThemedScrollableTabRow(
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    leadingIcons: List<ImageVector?>? = null,
    testTags: List<String>? = null,
    modifier: Modifier = Modifier,
) {
    val theme = LocalAppTheme.current
    val listState = rememberLazyListState()
    val safeSelected = selectedIndex.coerceIn(0, (labels.size - 1).coerceAtLeast(0))

    LaunchedEffect(safeSelected, labels.size) {
        if (labels.isNotEmpty()) {
            listState.animateScrollToItem((safeSelected - 1).coerceAtLeast(0))
        }
    }

    Surface(
        color = theme.colors.surface.copy(alpha = 0.94f),
        contentColor = theme.colors.onSurface,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            LazyRow(
                state = listState,
                modifier = Modifier.fillMaxWidth(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 8.dp,
                    bottom = 8.dp,
                ),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                itemsIndexed(labels) { index, label ->
                    val selected = index == safeSelected
                    val icon = leadingIcons?.getOrNull(index)
                    val tag = testTags?.getOrNull(index)
                    FilterChip(
                        selected = selected,
                        onClick = { onSelect(index) },
                        shape = RoundedCornerShape(theme.shapes.chipCornerDp),
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = theme.colors.surfaceContainerHigh,
                            labelColor = theme.colors.onSurface,
                            iconColor = theme.colors.onSurfaceVariant,
                            selectedContainerColor = theme.colors.primary,
                            selectedLabelColor = theme.colors.onPrimary,
                            selectedLeadingIconColor = theme.colors.onPrimary,
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = theme.cardBorderColor.copy(alpha = 0.78f),
                            selectedBorderColor = theme.colors.primary,
                            borderWidth = 1.dp,
                        ),
                        leadingIcon = if (icon != null) {
                            {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        } else null,
                        label = {
                            Text(
                                text = label,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .heightIn(min = 48.dp)
                            .then(if (tag != null) Modifier.testTag(tag) else Modifier),
                    )
                }
            }
            HorizontalDivider(
                thickness = 0.6.dp,
                color = theme.cardBorderColor.copy(alpha = 0.36f),
            )
        }
    }
}

/**
 * Theme-driven bottom navigation bar supporting 4 distinct visual layouts:
 * - [NavBarStyle.FLOATING_PILL]: detached floating rounded capsule
 * - [NavBarStyle.FLAT_BAR]: crisp edge-to-edge bar with hairline divider
 * - [NavBarStyle.ICON_ONLY_GLOW]: sleek dark/tinted bar with active radial glow halo
 * - [NavBarStyle.CURVED_TOP]: sweeping curved arch top edge with soft primary crest
 */
@Composable
fun ThemedBottomNavBar(
    items: List<ThemedNavItem>,
    showLabels: Boolean,
    modifier: Modifier = Modifier,
) {
    val theme = LocalAppTheme.current
    val useFilledGlyph: (Boolean) -> Boolean = { selected ->
        when (theme.iconStyle) {
            IconVisualStyle.FILLED -> selected
            IconVisualStyle.OUTLINED -> false
            IconVisualStyle.DUOTONE -> selected
        }
    }

    when (theme.navStyle) {
        NavBarStyle.FLOATING_PILL -> {
            Box(
                modifier = modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(theme.shapes.bottomBarCornerDp),
                    color = theme.navBarColor,
                    contentColor = theme.colors.onSurface,
                    tonalElevation = 8.dp,
                    shadowElevation = 10.dp,
                    border = BorderStroke(1.dp, theme.cardBorderColor.copy(alpha = 0.65f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceAround,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        items.forEach { item ->
                            val tint = if (item.selected) theme.colors.primary else theme.colors.onSurfaceVariant
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 50.dp)
                                    .clip(RoundedCornerShape((theme.shapes.bottomBarCornerDp - 6.dp).coerceAtLeast(6.dp)))
                                    .background(
                                        if (item.selected) theme.colors.primaryContainer.copy(alpha = 0.72f)
                                        else Color.Transparent,
                                    )
                                    .clickable(onClick = item.onClick)
                                    .padding(vertical = 6.dp, horizontal = 2.dp)
                                    .testTag(item.testTag),
                            ) {
                                Icon(
                                    imageVector = if (useFilledGlyph(item.selected)) item.selectedIcon else item.unselectedIcon,
                                    contentDescription = item.label,
                                    tint = tint,
                                    modifier = Modifier.size(22.dp),
                                )
                                if (showLabels) {
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = item.label,
                                        fontSize = 10.sp,
                                        fontWeight = if (item.selected) FontWeight.Bold else FontWeight.Medium,
                                        color = tint,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        NavBarStyle.CURVED_TOP -> {
            val curvedShape = remember { CurvedTopBarShape(28f) }
            Surface(
                modifier = modifier.fillMaxWidth(),
                shape = curvedShape,
                color = theme.navBarColor,
                contentColor = theme.colors.onSurface,
                shadowElevation = 10.dp,
                tonalElevation = 6.dp,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .drawBehind {
                            val arch = (28f * (density / 2.5f)).coerceIn(10f, size.height * 0.42f)
                            val strokePath = Path().apply {
                                moveTo(0f, arch)
                                cubicTo(
                                    size.width * 0.22f, -arch * 0.25f,
                                    size.width * 0.78f, -arch * 0.25f,
                                    size.width, arch,
                                )
                            }
                            drawPath(
                                path = strokePath,
                                brush = Brush.horizontalGradient(
                                    listOf(
                                        Color.Transparent,
                                        theme.colors.primary.copy(alpha = 0.72f),
                                        theme.accentSecondary.copy(alpha = 0.65f),
                                        Color.Transparent,
                                    ),
                                ),
                                style = Stroke(width = 1.6.dp.toPx()),
                            )
                        },
                ) {
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceAround,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        items.forEach { item ->
                            val tint = if (item.selected) theme.colors.primary else theme.colors.onSurfaceVariant
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 50.dp)
                                    .clip(RoundedCornerShape(theme.shapes.chipCornerDp))
                                    .clickable(onClick = item.onClick)
                                    .padding(vertical = 4.dp, horizontal = 2.dp)
                                    .testTag(item.testTag),
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(width = 40.dp, height = 28.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (item.selected) theme.colors.primaryContainer.copy(alpha = 0.85f)
                                            else Color.Transparent,
                                        ),
                                ) {
                                    Icon(
                                        imageVector = if (useFilledGlyph(item.selected)) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.label,
                                        tint = tint,
                                        modifier = Modifier.size(21.dp),
                                    )
                                }
                                if (showLabels) {
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = item.label,
                                        fontSize = 10.sp,
                                        fontWeight = if (item.selected) FontWeight.Bold else FontWeight.Medium,
                                        color = tint,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        NavBarStyle.FLAT_BAR -> {
            Column(
                modifier = modifier
                    .fillMaxWidth()
                    .background(theme.navBarColor),
            ) {
                HorizontalDivider(
                    thickness = theme.shapes.cardBorderWidthDp.coerceAtMost(1.dp),
                    color = theme.cardBorderColor.copy(alpha = 0.78f),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceAround,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    items.forEach { item ->
                        val tint = if (item.selected) theme.colors.primary else theme.colors.onSurfaceVariant
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 52.dp)
                                .clip(RoundedCornerShape(theme.shapes.buttonCornerDp.coerceAtMost(12.dp)))
                                .clickable(onClick = item.onClick)
                                .padding(vertical = 6.dp)
                                .testTag(item.testTag),
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(if (theme.shapes.cardCornerDp <= 8.dp) 20.dp else 26.dp)
                                    .height(2.5.dp)
                                    .clip(RoundedCornerShape(if (theme.shapes.cardCornerDp <= 8.dp) 1.dp else 2.dp))
                                    .background(if (item.selected) theme.colors.primary else Color.Transparent),
                            )
                            Spacer(Modifier.height(4.dp))
                            Icon(
                                imageVector = if (useFilledGlyph(item.selected)) item.selectedIcon else item.unselectedIcon,
                                contentDescription = item.label,
                                tint = tint,
                                modifier = Modifier.size(22.dp),
                            )
                            if (showLabels) {
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = item.label,
                                    fontSize = 10.sp,
                                    fontWeight = if (item.selected) FontWeight.Bold else FontWeight.Medium,
                                    color = tint,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }

        NavBarStyle.ICON_ONLY_GLOW -> {
            Column(
                modifier = modifier
                    .fillMaxWidth()
                    .background(theme.navBarColor),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color.Transparent,
                                    theme.colors.primary.copy(alpha = 0.72f),
                                    theme.accentSecondary.copy(alpha = 0.60f),
                                    Color.Transparent,
                                ),
                            ),
                        ),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceAround,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    items.forEach { item ->
                        val tint = if (item.selected) theme.colors.primary else theme.colors.onSurfaceVariant.copy(alpha = 0.80f)
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 50.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable(onClick = item.onClick)
                                .testTag(item.testTag),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .then(
                                        if (item.selected) {
                                            Modifier
                                                .background(
                                                    Brush.radialGradient(
                                                        listOf(
                                                            theme.colors.primary.copy(alpha = 0.30f),
                                                            Color.Transparent,
                                                        ),
                                                    ),
                                                )
                                                .border(
                                                    width = 1.dp,
                                                    color = theme.colors.primary.copy(alpha = 0.58f),
                                                    shape = CircleShape,
                                                )
                                        } else {
                                            Modifier
                                        },
                                    ),
                            ) {
                                Icon(
                                    imageVector = if (useFilledGlyph(item.selected)) item.selectedIcon else item.unselectedIcon,
                                    contentDescription = item.label,
                                    tint = tint,
                                    modifier = Modifier.size(23.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Wide-screen NavigationRail honoring the active [NavBarStyle] (including glow halo for ICON_ONLY_GLOW).
 */
@Composable
fun ThemedNavigationRail(
    items: List<ThemedNavItem>,
    showLabels: Boolean,
    modifier: Modifier = Modifier,
) {
    val theme = LocalAppTheme.current
    NavigationRail(
        containerColor = theme.navBarColor,
        contentColor = theme.colors.onSurface,
        modifier = modifier,
    ) {
        Spacer(Modifier.height(12.dp))
        items.forEach { item ->
            val tint = if (item.selected) theme.colors.primary else theme.colors.onSurfaceVariant
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .padding(vertical = 4.dp, horizontal = 6.dp)
                    .minimumInteractiveComponentSize()
                    .heightIn(min = 50.dp)
                    .widthIn(min = 56.dp, max = 80.dp)
                    .clip(RoundedCornerShape(theme.shapes.chipCornerDp))
                    .then(
                        if (item.selected && theme.navStyle == NavBarStyle.ICON_ONLY_GLOW) {
                            Modifier
                                .background(
                                    Brush.radialGradient(
                                        listOf(
                                            theme.colors.primary.copy(alpha = 0.30f),
                                            Color.Transparent,
                                        ),
                                    ),
                                )
                                .border(1.dp, theme.colors.primary.copy(alpha = 0.55f), RoundedCornerShape(theme.shapes.chipCornerDp))
                        } else if (item.selected && theme.navStyle != NavBarStyle.FLAT_BAR) {
                            Modifier.background(theme.colors.primaryContainer.copy(alpha = 0.72f))
                        } else {
                            Modifier
                        },
                    )
                    .clickable(onClick = item.onClick)
                    .padding(vertical = 8.dp)
                    .testTag(item.testTag),
            ) {
                Icon(
                    imageVector = if (item.selected && theme.iconStyle != IconVisualStyle.OUTLINED) item.selectedIcon else item.unselectedIcon,
                    contentDescription = item.label,
                    tint = tint,
                    modifier = Modifier.size(22.dp),
                )
                if (showLabels && theme.navStyle != NavBarStyle.ICON_ONLY_GLOW) {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = item.label,
                        fontSize = 10.sp,
                        fontWeight = if (item.selected) FontWeight.Bold else FontWeight.Medium,
                        color = tint,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * Reusable theme-styled top section divider accent for ORNATE_BORDER / ACCENT_BADGE headers.
 */
@Composable
fun ThemedTopBarAccentRule(modifier: Modifier = Modifier) {
    val theme = LocalAppTheme.current
    when (theme.topBarStyle) {
        TopBarStyle.ORNATE_BORDER -> {
            Box(
                modifier = modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .height(1.2.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                Color.Transparent,
                                theme.colors.primary.copy(alpha = 0.72f),
                                theme.accentSecondary.copy(alpha = 0.60f),
                                Color.Transparent,
                            ),
                        ),
                    ),
            )
        }
        TopBarStyle.ACCENT_BADGE -> {
            Box(
                modifier = modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .height(1.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                theme.colors.primary.copy(alpha = 0.50f),
                                theme.accentSecondary.copy(alpha = 0.22f),
                                Color.Transparent,
                            ),
                        ),
                    ),
            )
        }
        TopBarStyle.CLEAN -> Unit
    }
}

/**
 * Cheap non-animated progress/seek track reflecting [SeekBarStyle], [AppThemeShapes.seekBarThicknessDp],
 * and [AppThemeShapes.seekThumbDp].
 */
@Composable
fun ThemedLinearProgressTrack(
    progress: Float,
    modifier: Modifier = Modifier,
) {
    val theme = LocalAppTheme.current
    val clamped = progress.coerceIn(0f, 1f)
    val trackHeight = theme.shapes.seekBarThicknessDp
    Canvas(modifier = modifier.fillMaxWidth().height(trackHeight.coerceAtLeast(2.dp))) {
        val y = size.height / 2f
        val r = size.height / 2f
        drawLine(
            color = theme.cardBorderColor.copy(alpha = 0.55f),
            start = Offset(0f, y),
            end = Offset(size.width, y),
            strokeWidth = size.height,
            cap = StrokeCap.Round,
        )
        if (clamped > 0f) {
            val endX = (size.width * clamped).coerceAtLeast(r)
            if (theme.seekBarStyle == SeekBarStyle.GRADIENT_GLOW) {
                drawLine(
                    brush = Brush.horizontalGradient(listOf(theme.seekActiveColor, theme.seekSecondaryColor)),
                    start = Offset(0f, y),
                    end = Offset(endX, y),
                    strokeWidth = size.height,
                    cap = StrokeCap.Round,
                )
            } else {
                drawLine(
                    color = theme.seekActiveColor,
                    start = Offset(0f, y),
                    end = Offset(endX, y),
                    strokeWidth = size.height,
                    cap = StrokeCap.Round,
                )
            }
        }
    }
}

/**
 * Cheap static skeleton placeholder cards matching the active [ListItemStyle] and corner radii.
 * Zero infinite animations so scrolling and cold-start stay fast.
 */
@Composable
fun ThemedSkeletonList(
    itemCount: Int = 5,
    isWideMedia: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val theme = LocalAppTheme.current
    val skeletonTone = theme.colors.onSurface.copy(alpha = if (theme.isLight) 0.08f else 0.11f)
    val thumbShape = RoundedCornerShape(theme.shapes.chipCornerDp.coerceAtMost(14.dp))
    val isLarge = theme.listItemStyle == ListItemStyle.LARGE_THUMBNAIL_CARDS
    val isCompact = theme.listItemStyle == ListItemStyle.COMPACT

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = if (theme.listItemStyle == ListItemStyle.DIVIDER_LIST) 0.dp else 12.dp),
        verticalArrangement = Arrangement.spacedBy(theme.shapes.listVerticalGapDp.coerceAtLeast(4.dp)),
    ) {
        repeat(itemCount.coerceIn(1, 8)) {
            ThemedSurfaceCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = if (theme.listItemStyle == ListItemStyle.DIVIDER_LIST) 12.dp else 0.dp),
            ) {
                if (isLarge && isWideMedia) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(152.dp)
                                .clip(thumbShape)
                                .background(skeletonTone),
                        )
                        Spacer(Modifier.height(10.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.68f)
                                .height(16.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(skeletonTone),
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = if (isCompact) 7.dp else 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(
                                    width = if (isWideMedia) (if (isCompact) 92.dp else 116.dp) else (if (isCompact) 44.dp else 56.dp),
                                    height = if (isWideMedia) (if (isCompact) 52.dp else 66.dp) else (if (isCompact) 44.dp else 56.dp),
                                )
                                .clip(thumbShape)
                                .background(skeletonTone),
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.76f)
                                    .height(14.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(skeletonTone),
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.42f)
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(skeletonTone.copy(alpha = skeletonTone.alpha * 0.72f)),
                            )
                        }
                    }
                }
            }
        }
    }
}
