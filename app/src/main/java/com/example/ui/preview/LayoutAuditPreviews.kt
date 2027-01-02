package com.example.ui.preview

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AppThemeId
import com.example.ui.theme.LocalAppTheme
import com.example.ui.theme.ThemedLinearProgressTrack
import com.example.ui.theme.ThemedScrollableTabRow
import com.example.ui.theme.ThemedSurfaceCard
import com.example.ui.theme.ThemedTopBar
import com.example.ui.theme.VeloPlayTheme
import com.example.ui.theme.themedControlShape

/**
 * Systematic layout-audit @Preview matrix covering:
 * - Widths: 320dp, 360dp, 411dp, landscape (720dp)
 * - Font scales: 1.0, 1.3, 2.0
 * - Bold text enabled
 * - RTL layout direction (Urdu / Arabic)
 * - Centered, Large Title, and Minimal top bars
 */
@Composable
private fun PreviewShell(
    themeId: AppThemeId = AppThemeId.RAMADAN_NIGHTS,
    fontScale: Float = 1.0f,
    boldText: Boolean = false,
    rtl: Boolean = false,
    content: @Composable () -> Unit,
) {
    val baseDensity = LocalDensity.current
    val layoutDir = if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    CompositionLocalProvider(
        LocalDensity provides Density(baseDensity.density, fontScale = fontScale),
        LocalLayoutDirection provides layoutDir,
    ) {
        VeloPlayTheme(
            appThemeId = themeId,
            boldTextEnabled = boldText,
        ) {
            Surface(color = LocalAppTheme.current.colors.background) {
                content()
            }
        }
    }
}

@Composable
private fun PreviewTopBarSample() {
    ThemedTopBar(
        title = "VeloPlay",
        subtitle = "14 videos • 48 songs",
        leadingContent = {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(LocalAppTheme.current.colors.primary),
            )
        },
        actions = {
            IconButton(onClick = {}) {
                Icon(Icons.Rounded.Search, contentDescription = "Search")
            }
            IconButton(onClick = {}) {
                Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = "Sort")
            }
            IconButton(onClick = {}) {
                Icon(Icons.Rounded.MoreVert, contentDescription = "More")
            }
        },
    )
}

@Composable
private fun PreviewTabRowSample() {
    ThemedScrollableTabRow(
        labels = listOf("Videos", "Folders", "Songs", "Albums", "Artists", "Playlists", "Recent", "Vault"),
        selectedIndex = 1,
        onSelect = {},
        leadingIcons = listOf(null, null, null, null, null, null, null, Icons.Rounded.Lock),
    )
}

@Composable
private fun PreviewListItemSample() {
    val theme = LocalAppTheme.current
    ThemedSurfaceCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(width = 112.dp, height = 64.dp)
                    .clip(RoundedCornerShape(theme.shapes.chipCornerDp.coerceAtMost(14.dp)))
                    .background(theme.colors.primaryContainer),
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Long Media File Title That Should Ellipsize Cleanly Without Clipping",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = theme.colors.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Downloads • 1080p • 12:34",
                    style = MaterialTheme.typography.bodySmall,
                    color = theme.colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = {}) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = "More",
                    tint = theme.colors.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun PreviewSettingsRowSample() {
    val theme = LocalAppTheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable {}
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "Show bottom navigation tab labels on all themes",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = theme.colors.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(10.dp))
        Switch(checked = true, onCheckedChange = {})
    }
}

@Composable
private fun PreviewPlayerControlsSample() {
    val theme = LocalAppTheme.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ThemedLinearProgressTrack(progress = 0.42f)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = {}, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous")
            }
            Surface(
                onClick = {},
                shape = themedControlShape(theme),
                color = theme.colors.primary,
                modifier = Modifier.size(64.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Pause,
                        contentDescription = "Pause",
                        tint = theme.colors.onPrimary,
                        modifier = Modifier.size(34.dp),
                    )
                }
            }
            IconButton(onClick = {}, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Rounded.SkipNext, contentDescription = "Next")
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("01:42", style = MaterialTheme.typography.labelSmall, color = theme.colors.onSurfaceVariant, maxLines = 1, softWrap = false)
            Text("04:08", style = MaterialTheme.typography.labelSmall, color = theme.colors.onSurfaceVariant, maxLines = 1, softWrap = false)
        }
    }
}

@Composable
private fun AuditCardColumn() {
    Column(modifier = Modifier.fillMaxWidth()) {
        PreviewTopBarSample()
        PreviewTabRowSample()
        PreviewListItemSample()
        PreviewSettingsRowSample()
        PreviewPlayerControlsSample()
    }
}

// --- Width matrix: 320dp, 360dp, 411dp ---

@Preview(name = "Audit 320dp • Centered (Ramadan Nights)", widthDp = 320, showBackground = true)
@Composable
private fun PreviewAudit320Centered() {
    PreviewShell(themeId = AppThemeId.RAMADAN_NIGHTS) { AuditCardColumn() }
}

@Preview(name = "Audit 360dp • Large Title (Eid ul-Fitr)", widthDp = 360, showBackground = true)
@Composable
private fun PreviewAudit360LargeTitle() {
    PreviewShell(themeId = AppThemeId.EID_UL_FITR) { AuditCardColumn() }
}

@Preview(name = "Audit 411dp • Minimal (AMOLED Pure)", widthDp = 411, showBackground = true)
@Composable
private fun PreviewAudit411Minimal() {
    PreviewShell(themeId = AppThemeId.AMOLED_PURE) { AuditCardColumn() }
}

// --- Accessibility matrix: fontScale 1.3, 2.0 + Bold text ---

@Preview(name = "Audit 360dp • Font 1.3x + Bold", widthDp = 360, fontScale = 1.3f, showBackground = true)
@Composable
private fun PreviewAuditFont13Bold() {
    PreviewShell(themeId = AppThemeId.MADINAH_EMERALD, fontScale = 1.3f, boldText = true) {
        AuditCardColumn()
    }
}

@Preview(name = "Audit 320dp • Font 2.0x + Bold", widthDp = 320, fontScale = 2.0f, showBackground = true)
@Composable
private fun PreviewAuditFont20Bold() {
    PreviewShell(themeId = AppThemeId.MAKKAH_NIGHT, fontScale = 2.0f, boldText = true) {
        AuditCardColumn()
    }
}

// --- RTL (Urdu / Arabic) & Landscape ---

@Preview(name = "Audit 360dp • RTL Urdu/Arabic (Qibla Gold)", widthDp = 360, showBackground = true)
@Composable
private fun PreviewAuditRtl() {
    PreviewShell(themeId = AppThemeId.QIBLA_GOLD, rtl = true) {
        Column(modifier = Modifier.fillMaxWidth()) {
            ThemedTopBar(
                title = "VeloPlay",
                subtitle = "14 videos • 48 tracks",
                leadingContent = {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(LocalAppTheme.current.colors.primary),
                    )
                },
                actions = {
                    IconButton(onClick = {}) { Icon(Icons.Rounded.Search, "Search") }
                    IconButton(onClick = {}) { Icon(Icons.Rounded.MoreVert, "More") }
                },
            )
            PreviewTabRowSample()
            PreviewListItemSample()
            PreviewSettingsRowSample()
            PreviewPlayerControlsSample()
        }
    }
}

@Preview(name = "Audit Landscape 720dp • Neon Glass", widthDp = 720, heightDp = 360, showBackground = true)
@Composable
private fun PreviewAuditLandscape() {
    PreviewShell(themeId = AppThemeId.NEON_GLASS) { AuditCardColumn() }
}

@Preview(name = "TopBar Compact Compare • Centered + 3 Actions", widthDp = 320, showBackground = true)
@Composable
private fun PreviewTopBarCenteredNarrow() {
    PreviewShell(themeId = AppThemeId.ANDALUS) {
        PreviewTopBarSample()
    }
}

@Preview(name = "Player Controls • Outlined 320dp", widthDp = 320, showBackground = true)
@Composable
private fun PreviewPlayerControlsOutlined() {
    PreviewShell(themeId = AppThemeId.EID_UL_ADHA) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(Icons.Rounded.PlayArrow, null, tint = LocalAppTheme.current.colors.primary)
                Text(
                    "Very Long Audio Track Title For 320dp Ellipsis Verification",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
            PreviewPlayerControlsSample()
        }
    }
}
