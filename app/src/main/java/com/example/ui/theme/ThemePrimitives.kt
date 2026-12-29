package com.example.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
 * Returns the primary player control button shape based on the active [AppTheme].
 */
fun themedControlShape(theme: AppTheme): Shape = when (theme.controlShapeStyle) {
    ControlShapeStyle.ROUND -> CircleShape
    ControlShapeStyle.SQUIRCLE -> RoundedCornerShape(18.dp)
    ControlShapeStyle.OUTLINED -> CircleShape
}

/**
 * Returns the card border stroke for a theme card, emphasizing ornate/selected states.
 */
fun themedCardBorder(theme: AppTheme, highlighted: Boolean = false): BorderStroke? = when {
    highlighted -> BorderStroke(
        width = (theme.shapes.cardBorderWidthDp + 0.5.dp),
        color = theme.colors.primary,
    )
    theme.cardStyle == CardStyle.ORNATE -> BorderStroke(
        width = theme.shapes.cardBorderWidthDp,
        brush = Brush.linearGradient(
            listOf(
                theme.cardBorderColor,
                theme.accentSecondary.copy(alpha = 0.65f),
                theme.cardBorderColor,
            ),
        ),
    )
    theme.cardStyle == CardStyle.GLASS -> BorderStroke(
        width = theme.shapes.cardBorderWidthDp,
        brush = Brush.linearGradient(
            listOf(
                theme.colors.primary.copy(alpha = 0.52f),
                theme.cardBorderColor.copy(alpha = 0.35f),
            ),
        ),
    )
    theme.cardStyle == CardStyle.OUTLINED || theme.cardStyle == CardStyle.FLAT -> BorderStroke(
        width = theme.shapes.cardBorderWidthDp,
        color = theme.cardBorderColor,
    )
    theme.cardStyle == CardStyle.ELEVATED -> BorderStroke(
        width = theme.shapes.cardBorderWidthDp,
        color = theme.cardBorderColor.copy(alpha = 0.55f),
    )
    else -> null
}

/**
 * Theme-driven bottom navigation bar supporting 3 distinct visual layouts:
 * - [NavBarStyle.FLOATING_PILL]: detached floating rounded capsule
 * - [NavBarStyle.FLAT_BAR]: crisp edge-to-edge bar with hairline divider
 * - [NavBarStyle.ICON_ONLY_GLOW]: sleek dark/tinted bar with active radial glow dot
 */
@Composable
fun ThemedBottomNavBar(
    items: List<ThemedNavItem>,
    showLabels: Boolean,
    modifier: Modifier = Modifier,
) {
    val theme = LocalAppTheme.current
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
                                    .clip(RoundedCornerShape(theme.shapes.bottomBarCornerDp - 6.dp))
                                    .background(
                                        if (item.selected) theme.colors.primaryContainer.copy(alpha = 0.72f)
                                        else Color.Transparent,
                                    )
                                    .clickable(onClick = item.onClick)
                                    .padding(vertical = 6.dp, horizontal = 2.dp)
                                    .testTag(item.testTag),
                            ) {
                                Icon(
                                    imageVector = if (item.selected) item.selectedIcon else item.unselectedIcon,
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

        NavBarStyle.FLAT_BAR -> {
            Column(
                modifier = modifier
                    .fillMaxWidth()
                    .background(theme.navBarColor),
            ) {
                HorizontalDivider(
                    thickness = 0.8.dp,
                    color = theme.cardBorderColor.copy(alpha = 0.75f),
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
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(onClick = item.onClick)
                                .padding(vertical = 6.dp)
                                .testTag(item.testTag),
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(24.dp)
                                    .height(2.5.dp)
                                    .clip(CircleShape)
                                    .background(if (item.selected) theme.colors.primary else Color.Transparent),
                            )
                            Spacer(Modifier.height(4.dp))
                            Icon(
                                imageVector = if (item.selected) item.selectedIcon else item.unselectedIcon,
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
                                    theme.colors.primary.copy(alpha = 0.65f),
                                    theme.accentSecondary.copy(alpha = 0.55f),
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
                        val tint = if (item.selected) theme.colors.primary else theme.colors.onSurfaceVariant.copy(alpha = 0.78f)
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
                                                            theme.colors.primary.copy(alpha = 0.28f),
                                                            Color.Transparent,
                                                        ),
                                                    ),
                                                )
                                                .border(
                                                    width = 1.dp,
                                                    color = theme.colors.primary.copy(alpha = 0.55f),
                                                    shape = CircleShape,
                                                )
                                        } else {
                                            Modifier
                                        },
                                    ),
                            ) {
                                Icon(
                                    imageVector = if (item.selected) item.selectedIcon else item.unselectedIcon,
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
                    .height(1.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                Color.Transparent,
                                theme.colors.primary.copy(alpha = 0.65f),
                                theme.accentSecondary.copy(alpha = 0.55f),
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
                                theme.colors.primary.copy(alpha = 0.45f),
                                theme.accentSecondary.copy(alpha = 0.20f),
                                Color.Transparent,
                            ),
                        ),
                    ),
            )
        }
        TopBarStyle.CLEAN -> Unit
    }
}
