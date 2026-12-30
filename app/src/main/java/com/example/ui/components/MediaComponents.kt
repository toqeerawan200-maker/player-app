package com.example.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.QueuePlayNext
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.RingVolume
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VideoSettings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import android.graphics.Bitmap
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.request.videoFrameMillis
import coil.size.Precision
import coil.size.Size
import com.example.R
import com.example.data.model.MediaFolder
import com.example.data.model.MediaItemData
import com.example.data.model.MediaKind
import com.example.data.repository.AudioArtworkRequest
import com.example.ui.theme.ListItemStyle
import com.example.ui.theme.LocalAppTheme
import com.example.ui.theme.themedCardDecoration
import com.example.ui.theme.themedCardBorder
import java.util.Locale

fun formatDuration(ms: Long): String {
    if (ms <= 0L) return "00:00"
    val totalSec = ms / 1000L
    val hours = totalSec / 3600L
    val minutes = (totalSec % 3600L) / 60L
    val seconds = totalSec % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}

fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return ""
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    val gb = mb / 1024.0
    return when {
        gb >= 1.0 -> String.format(Locale.US, "%.1f GB", gb)
        mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
        else -> String.format(Locale.US, "%.0f KB", kb)
    }
}

@Composable
fun MediaThumbnail(
    item: MediaItemData,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 12.dp,
    progressFraction: Float = 0f,
    showDurationBadge: Boolean = true,
    decodeWidthPx: Int = if (item.kind == MediaKind.VIDEO) 320 else 160,
    decodeHeightPx: Int = if (item.kind == MediaKind.VIDEO) 180 else 160,
) {
    val context = LocalContext.current
    val fallbackRes = if (item.kind == MediaKind.VIDEO) {
        R.drawable.img_video_placeholder_1797684160635
    } else {
        R.drawable.img_album_placeholder_1797684158465
    }
    val modelData: Any = if (item.kind == MediaKind.AUDIO) {
        AudioArtworkRequest(audioUri = item.uri, albumArtUri = item.albumArtUri)
    } else {
        item.uri
    }
    val safeW = decodeWidthPx.coerceIn(64, 480)
    val safeH = decodeHeightPx.coerceIn(64, 320)
    val cacheKey = remember(item.uri, item.albumArtUri, item.kind, safeW, safeH) {
        if (item.kind == MediaKind.AUDIO) "audio_art_${item.uri}_${safeW}x${safeH}"
        else "video_frame_${item.uri}_${safeW}x${safeH}"
    }

    val request = remember(modelData, item.kind, cacheKey, safeW, safeH) {
        ImageRequest.Builder(context)
            .data(modelData)
            .size(Size(safeW, safeH))
            .precision(Precision.INEXACT)
            .bitmapConfig(Bitmap.Config.RGB_565)
            .memoryCacheKey(cacheKey)
            .diskCacheKey(cacheKey)
            .placeholderMemoryCacheKey(cacheKey)
            .crossfade(false)
            .apply {
                if (item.kind == MediaKind.VIDEO) {
                    videoFrameMillis(1500)
                }
            }
            .build()
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    listOf(
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.34f),
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                    ),
                ),
                shape = RoundedCornerShape(cornerRadius),
            ),
    ) {
        AsyncImage(
            model = request,
            contentDescription = stringResource(R.string.cd_thumbnail),
            placeholder = painterResource(fallbackRes),
            error = painterResource(fallbackRes),
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )

        if (item.kind == MediaKind.VIDEO && (item.resolutionLabel != null || item.isHdr || item.isHidden)) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                item.resolutionLabel?.let { res ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color.Black.copy(alpha = 0.72f))
                            .padding(horizontal = 5.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = res,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                if (item.isHdr) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.92f))
                            .padding(horizontal = 5.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = item.hdrLabel ?: stringResource(R.string.label_hdr),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondary,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                if (item.isHidden) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color.Black.copy(alpha = 0.75f))
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = "•",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        } else if (item.isHidden) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(5.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.Black.copy(alpha = 0.72f))
                    .padding(horizontal = 4.dp, vertical = 1.dp),
            ) {
                Text(
                    text = stringResource(R.string.label_hidden),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }

        if (showDurationBadge && item.durationMs > 0L) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(Color.Black.copy(alpha = 0.72f))
                    .padding(horizontal = 5.dp, vertical = 2.dp),
            ) {
                Text(
                    text = formatDuration(item.durationMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                )
            }
        }

        if (progressFraction > 0.02f) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .height(3.5.dp)
                    .background(Color.Black.copy(alpha = 0.45f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progressFraction.coerceIn(0f, 1f))
                        .height(3.5.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primary,
                                    MaterialTheme.colorScheme.secondary,
                                ),
                            ),
                        ),
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun VideoListRow(
    item: MediaItemData,
    isFavorite: Boolean,
    progressFraction: Float,
    onPlay: () -> Unit,
    onPlayAsAudio: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onAddToQueue: () -> Unit,
    onEditVideo: (() -> Unit)? = null,
    onLockToVault: (() -> Unit)? = null,
    onMoveTo: (() -> Unit)? = null,
    onCopyTo: (() -> Unit)? = null,
    onShare: (() -> Unit)? = null,
    onShowInfo: (() -> Unit)? = null,
    onRename: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    onOpenFolder: (() -> Unit)? = null,
    onSubtitles: (() -> Unit)? = null,
    selected: Boolean = false,
    selectionMode: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val theme = LocalAppTheme.current
    val isDividerList = theme.listItemStyle == ListItemStyle.DIVIDER_LIST
    val isCompact = theme.listItemStyle == ListItemStyle.COMPACT
    val isLargeThumb = theme.listItemStyle == ListItemStyle.LARGE_THUMBNAIL_CARDS
    val cardShape = if (isDividerList) RoundedCornerShape(0.dp) else RoundedCornerShape(theme.shapes.cardCornerDp)
    val thumbCorner = theme.shapes.chipCornerDp.coerceIn(4.dp, 18.dp)

    Column(modifier = modifier.fillMaxWidth()) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = if (isDividerList) 0.dp else 12.dp,
                    vertical = if (isDividerList) 0.dp else theme.shapes.listVerticalGapDp / 2,
                )
                .clip(cardShape)
                .combinedClickable(
                    onClick = onPlay,
                    onLongClick = onLongClick,
                ),
            color = when {
                selected -> theme.colors.primaryContainer.copy(alpha = 0.55f)
                isDividerList -> Color.Transparent
                else -> com.example.ui.theme.themedCardContainerColor(theme)
            },
            contentColor = theme.colors.onSurface,
            shape = cardShape,
            border = if (isDividerList && !selected) null else themedCardBorder(theme, highlighted = selected || isFavorite),
            shadowElevation = if (isDividerList || theme.cardStyle == com.example.ui.theme.CardStyle.FLAT) 0.dp else theme.shapes.cardElevationDp,
        ) {
            val renderMoreButtonWithMenu: @Composable () -> Unit = {
                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.testTag("video_more_btn_${item.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = stringResource(R.string.cd_more_options),
                            tint = theme.colors.onSurfaceVariant,
                        )
                    }
                    val menuItemColors = MenuDefaults.itemColors(
                        textColor = theme.colors.onSurface,
                        leadingIconColor = theme.colors.onSurface,
                    )
                    val dividerColor = theme.colors.outlineVariant.copy(alpha = 0.65f)
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        containerColor = theme.colors.surfaceContainerHigh,
                        scrollState = rememberScrollState(),
                        modifier = Modifier.heightIn(max = 440.dp),
                    ) {
                        // Playback & Editing
                        MediaMenuItem("Play", Icons.Rounded.PlayArrow, menuItemColors) {
                            menuExpanded = false; onPlay()
                        }
                        MediaMenuItem("Play as Audio", Icons.Rounded.Headphones, menuItemColors) {
                            menuExpanded = false; onPlayAsAudio()
                        }
                        if (onEditVideo != null) {
                            MediaMenuItem("Edit Video", Icons.Rounded.VideoSettings, menuItemColors) {
                                menuExpanded = false; onEditVideo()
                            }
                        }
                        HorizontalDivider(color = dividerColor)
                        // Library & Vault
                        MediaMenuItem("Add to Playlist", Icons.AutoMirrored.Rounded.PlaylistAdd, menuItemColors) {
                            menuExpanded = false; onAddToPlaylist()
                        }
                        MediaMenuItem("Add to Queue", Icons.Rounded.QueueMusic, menuItemColors) {
                            menuExpanded = false; onAddToQueue()
                        }
                        MediaMenuItem(
                            label = if (isFavorite) "Remove Favourite" else "Favourite",
                            icon = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            colors = menuItemColors,
                        ) {
                            menuExpanded = false; onToggleFavorite()
                        }
                        if (onLockToVault != null) {
                            MediaMenuItem("Lock in Private Vault", Icons.Rounded.Lock, menuItemColors) {
                                menuExpanded = false; onLockToVault()
                            }
                        }
                        HorizontalDivider(color = dividerColor)
                        // File Management
                        if (onRename != null) {
                            MediaMenuItem(stringResource(R.string.label_rename), Icons.Rounded.Edit, menuItemColors) {
                                menuExpanded = false; onRename()
                            }
                        }
                        if (onMoveTo != null) {
                            MediaMenuItem("Move to…", Icons.AutoMirrored.Rounded.DriveFileMove, menuItemColors) {
                                menuExpanded = false; onMoveTo()
                            }
                        }
                        if (onCopyTo != null) {
                            MediaMenuItem("Copy to…", Icons.Rounded.ContentCopy, menuItemColors) {
                                menuExpanded = false; onCopyTo()
                            }
                        }
                        if (onShare != null) {
                            MediaMenuItem(stringResource(R.string.label_share), Icons.Rounded.Share, menuItemColors) {
                                menuExpanded = false; onShare()
                            }
                        }
                        if (onDelete != null) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "Delete (Recycle Bin)",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = theme.colors.error,
                                    )
                                },
                                leadingIcon = { Icon(Icons.Rounded.Delete, null, tint = theme.colors.error) },
                                colors = MenuDefaults.itemColors(
                                    textColor = theme.colors.error,
                                    leadingIconColor = theme.colors.error,
                                ),
                                onClick = { menuExpanded = false; onDelete() },
                            )
                        }
                        HorizontalDivider(color = dividerColor)
                        // Folder, Subtitles & Info
                        if (onOpenFolder != null) {
                            MediaMenuItem("Open Containing Folder", Icons.Rounded.FolderOpen, menuItemColors) {
                                menuExpanded = false; onOpenFolder()
                            }
                        }
                        if (onSubtitles != null) {
                            MediaMenuItem("Subtitles (Search / Attach)", Icons.Rounded.Subtitles, menuItemColors) {
                                menuExpanded = false; onSubtitles()
                            }
                        }
                        if (onShowInfo != null) {
                            MediaMenuItem("Info / Properties", Icons.Rounded.Info, menuItemColors) {
                                menuExpanded = false; onShowInfo()
                            }
                        }
                    }
                }
            }
            if (isLargeThumb) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                ) {
                    Box {
                        MediaThumbnail(
                            item = item,
                            cornerRadius = thumbCorner,
                            progressFraction = progressFraction,
                            decodeWidthPx = 420,
                            decodeHeightPx = 236,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f),
                        )
                        if (selectionMode) {
                            Icon(
                                imageVector = if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                contentDescription = if (selected) "Selected" else "Not selected",
                                tint = if (selected) theme.colors.primary else Color.White,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(10.dp)
                                    .size(26.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = theme.colors.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = item.artistOrFolder,
                                style = MaterialTheme.typography.bodySmall,
                                color = theme.colors.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (!selectionMode) {
                            renderMoreButtonWithMenu()
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            horizontal = if (isDividerList) 16.dp else 10.dp,
                            vertical = if (isCompact) 6.dp else 9.dp,
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (selectionMode) {
                        Icon(
                            imageVector = if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                            contentDescription = if (selected) "Selected" else "Not selected",
                            tint = if (selected) theme.colors.primary else theme.colors.onSurfaceVariant,
                            modifier = Modifier
                                .padding(end = 10.dp)
                                .size(24.dp),
                        )
                    }
                    MediaThumbnail(
                        item = item,
                        cornerRadius = thumbCorner,
                        progressFraction = progressFraction,
                        decodeWidthPx = 280,
                        decodeHeightPx = 158,
                        modifier = Modifier
                            .width(if (isCompact) 100.dp else 124.dp)
                            .aspectRatio(16f / 9f),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.title,
                            style = if (isCompact) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = theme.colors.onSurface,
                            maxLines = if (isCompact) 1 else 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (!selectionMode) {
                        renderMoreButtonWithMenu()
                    }
                }
            }
        }
        if (isDividerList) {
            HorizontalDivider(
                thickness = 0.6.dp,
                color = theme.cardBorderColor.copy(alpha = 0.45f),
                modifier = Modifier.padding(start = 148.dp, end = 16.dp),
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun VideoGridCard(
    item: MediaItemData,
    progressFraction: Float,
    onPlay: () -> Unit,
    selected: Boolean = false,
    selectionMode: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val theme = LocalAppTheme.current
    val cardShape = RoundedCornerShape(theme.shapes.cardCornerDp)
    val thumbCorner = theme.shapes.chipCornerDp.coerceIn(4.dp, 18.dp)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .combinedClickable(
                onClick = onPlay,
                onLongClick = onLongClick,
            ),
        color = com.example.ui.theme.themedCardContainerColor(theme, highlighted = selected),
        contentColor = theme.colors.onSurface,
        shape = cardShape,
        border = themedCardBorder(theme, highlighted = selected),
        tonalElevation = if (theme.cardStyle == com.example.ui.theme.CardStyle.ELEVATED) theme.shapes.cardElevationDp else 0.dp,
        shadowElevation = if (theme.cardStyle == com.example.ui.theme.CardStyle.FLAT) 0.dp else theme.shapes.cardElevationDp,
    ) {
        Column(modifier = Modifier.themedCardDecoration(theme, theme.shapes.cardCornerDp)) {
            Box {
                MediaThumbnail(
                    item = item,
                    cornerRadius = thumbCorner,
                    progressFraction = progressFraction,
                    decodeWidthPx = 384,
                    decodeHeightPx = 240,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 10f),
                )
                if (selectionMode) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.55f),
                        shape = CircleShape,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .size(26.dp),
                    ) {
                        Icon(
                            imageVector = if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                            contentDescription = if (selected) "Selected" else "Not selected",
                            tint = if (selected) theme.colors.primary else Color.White,
                            modifier = Modifier.padding(2.dp),
                        )
                    }
                }
            }
            Column(modifier = Modifier.padding(10.dp)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    color = theme.colors.onSurface,
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AudioTrackRow(
    item: MediaItemData,
    isCurrent: Boolean,
    isPlaying: Boolean,
    isFavorite: Boolean,
    onPlay: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onAddToQueue: () -> Unit,
    onPlayNext: (() -> Unit)? = null,
    onLockToVault: (() -> Unit)? = null,
    onEditAudio: (() -> Unit)? = null,
    onEditTags: (() -> Unit)? = null,
    onSetRingtone: (() -> Unit)? = null,
    onRename: (() -> Unit)? = null,
    onMoveTo: (() -> Unit)? = null,
    onCopyTo: (() -> Unit)? = null,
    onShare: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    onOpenFolder: (() -> Unit)? = null,
    onShowInfo: (() -> Unit)? = null,
    selected: Boolean = false,
    selectionMode: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val theme = LocalAppTheme.current
    val isDividerList = theme.listItemStyle == ListItemStyle.DIVIDER_LIST
    val isCompact = theme.listItemStyle == ListItemStyle.COMPACT
    val isLargeThumb = theme.listItemStyle == ListItemStyle.LARGE_THUMBNAIL_CARDS
    val cardShape = if (isDividerList) RoundedCornerShape(0.dp) else RoundedCornerShape(theme.shapes.cardCornerDp)
    val thumbCorner = theme.shapes.chipCornerDp.coerceIn(4.dp, 18.dp)

    Column(modifier = modifier.fillMaxWidth()) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = if (isDividerList) 0.dp else 12.dp,
                    vertical = if (isDividerList) 0.dp else theme.shapes.listVerticalGapDp / 2,
                )
                .clip(cardShape)
                .combinedClickable(
                    onClick = onPlay,
                    onLongClick = onLongClick,
                ),
            color = when {
                selected || isCurrent -> theme.colors.primaryContainer.copy(alpha = 0.50f)
                isDividerList -> Color.Transparent
                else -> com.example.ui.theme.themedCardContainerColor(theme)
            },
            contentColor = theme.colors.onSurface,
            shape = cardShape,
            border = if (isDividerList && !isCurrent && !selected) null else themedCardBorder(theme, highlighted = selected || isCurrent),
            shadowElevation = if (isDividerList || theme.cardStyle == com.example.ui.theme.CardStyle.FLAT) 0.dp else theme.shapes.cardElevationDp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = if (isDividerList) 16.dp else 12.dp,
                        vertical = when {
                            isCompact -> 6.dp
                            isLargeThumb -> 14.dp
                            else -> 10.dp
                        },
                    ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (selectionMode) {
                    Icon(
                        imageVector = if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                        contentDescription = if (selected) "Selected" else "Not selected",
                        tint = if (selected) theme.colors.primary else theme.colors.onSurfaceVariant,
                        modifier = Modifier
                            .padding(end = 10.dp)
                            .size(24.dp),
                    )
                }
                Box(
                    modifier = Modifier.size(
                        when {
                            isCompact -> 46.dp
                            isLargeThumb -> 76.dp
                            else -> 60.dp
                        },
                    ),
                ) {
                    MediaThumbnail(
                        item = item,
                        cornerRadius = thumbCorner,
                        showDurationBadge = !isCompact,
                        decodeWidthPx = if (isLargeThumb) 192 else 144,
                        decodeHeightPx = if (isLargeThumb) 192 else 144,
                        modifier = Modifier.fillMaxSize(),
                    )
                    if (isCurrent) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(thumbCorner))
                                .background(Color.Black.copy(alpha = 0.45f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            AnimatedWaveformBars(
                                isPlaying = isPlaying,
                                color = theme.colors.primary,
                            )
                        }
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.title,
                        style = if (isCompact) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (isCurrent) theme.colors.primary else theme.colors.onSurface,
                        maxLines = if (isCompact) 1 else 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (isLargeThumb) {
                        Text(
                            text = item.artistOrFolder,
                            style = MaterialTheme.typography.bodySmall,
                            color = theme.colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (!selectionMode) {
                    IconButton(onClick = onToggleFavorite) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = stringResource(R.string.cd_favorite),
                            tint = if (isFavorite) theme.colors.primary else theme.colors.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Box {
                        IconButton(
                            onClick = { menuExpanded = true },
                            modifier = Modifier.testTag("audio_more_btn_${item.id}"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = stringResource(R.string.cd_more_options),
                                tint = theme.colors.onSurfaceVariant,
                            )
                        }
                        val menuItemColors = MenuDefaults.itemColors(
                            textColor = theme.colors.onSurface,
                            leadingIconColor = theme.colors.onSurface,
                        )
                        val dividerColor = theme.colors.outlineVariant.copy(alpha = 0.65f)
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false },
                            containerColor = theme.colors.surfaceContainerHigh,
                            scrollState = rememberScrollState(),
                            modifier = Modifier.heightIn(max = 440.dp),
                        ) {
                            // Playback & Queue
                            MediaMenuItem("Play", Icons.Rounded.PlayArrow, menuItemColors) {
                                menuExpanded = false; onPlay()
                            }
                            MediaMenuItem("Add to Playlist", Icons.AutoMirrored.Rounded.PlaylistAdd, menuItemColors) {
                                menuExpanded = false; onAddToPlaylist()
                            }
                            MediaMenuItem("Add to Queue", Icons.Rounded.QueueMusic, menuItemColors) {
                                menuExpanded = false; onAddToQueue()
                            }
                            if (onPlayNext != null) {
                                MediaMenuItem("Play Next", Icons.Rounded.QueuePlayNext, menuItemColors) {
                                    menuExpanded = false; onPlayNext()
                                }
                            }
                            MediaMenuItem(
                                label = if (isFavorite) "Remove Favourite" else "Favourite",
                                icon = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                colors = menuItemColors,
                            ) {
                                menuExpanded = false; onToggleFavorite()
                            }
                            if (onLockToVault != null) {
                                MediaMenuItem("Lock in Private Vault", Icons.Rounded.Lock, menuItemColors) {
                                    menuExpanded = false; onLockToVault()
                                }
                            }
                            HorizontalDivider(color = dividerColor)
                            // Editing & Ringtone
                            if (onEditAudio != null) {
                                MediaMenuItem("Edit Audio", Icons.Rounded.Tune, menuItemColors) {
                                    menuExpanded = false; onEditAudio()
                                }
                            }
                            if (onEditTags != null) {
                                MediaMenuItem("Edit Tags", Icons.Rounded.Tag, menuItemColors) {
                                    menuExpanded = false; onEditTags()
                                }
                            }
                            if (onSetRingtone != null) {
                                MediaMenuItem("Set as Ringtone / Alarm", Icons.Rounded.RingVolume, menuItemColors) {
                                    menuExpanded = false; onSetRingtone()
                                }
                            }
                            HorizontalDivider(color = dividerColor)
                            // File Management
                            if (onRename != null) {
                                MediaMenuItem(stringResource(R.string.label_rename), Icons.Rounded.Edit, menuItemColors) {
                                    menuExpanded = false; onRename()
                                }
                            }
                            if (onMoveTo != null) {
                                MediaMenuItem("Move to…", Icons.AutoMirrored.Rounded.DriveFileMove, menuItemColors) {
                                    menuExpanded = false; onMoveTo()
                                }
                            }
                            if (onCopyTo != null) {
                                MediaMenuItem("Copy to…", Icons.Rounded.ContentCopy, menuItemColors) {
                                    menuExpanded = false; onCopyTo()
                                }
                            }
                            if (onShare != null) {
                                MediaMenuItem(stringResource(R.string.label_share), Icons.Rounded.Share, menuItemColors) {
                                    menuExpanded = false; onShare()
                                }
                            }
                            if (onDelete != null) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "Delete (Recycle Bin)",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = theme.colors.error,
                                        )
                                    },
                                    leadingIcon = { Icon(Icons.Rounded.Delete, null, tint = theme.colors.error) },
                                    colors = MenuDefaults.itemColors(
                                        textColor = theme.colors.error,
                                        leadingIconColor = theme.colors.error,
                                    ),
                                    onClick = { menuExpanded = false; onDelete() },
                                )
                            }
                            HorizontalDivider(color = dividerColor)
                            // Folder & Info
                            if (onOpenFolder != null) {
                                MediaMenuItem("Open Containing Folder", Icons.Rounded.FolderOpen, menuItemColors) {
                                    menuExpanded = false; onOpenFolder()
                                }
                            }
                            if (onShowInfo != null) {
                                MediaMenuItem("Info / Properties", Icons.Rounded.Info, menuItemColors) {
                                    menuExpanded = false; onShowInfo()
                                }
                            }
                        }
                    }
                }
            }
        }
        if (isDividerList) {
            HorizontalDivider(
                thickness = 0.6.dp,
                color = theme.cardBorderColor.copy(alpha = 0.45f),
                modifier = Modifier.padding(start = 78.dp, end = 16.dp),
            )
        }
    }
}

@Composable
private fun MediaMenuItem(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    colors: androidx.compose.material3.MenuItemColors,
    onClick: () -> Unit,
) {
    DropdownMenuItem(
        text = {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )
        },
        leadingIcon = { Icon(icon, contentDescription = null) },
        colors = colors,
        onClick = onClick,
    )
}

@Composable
fun FolderRow(
    folder: MediaFolder,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val theme = LocalAppTheme.current
    val cardShape = RoundedCornerShape(theme.shapes.cardCornerDp)
    val badgeCorner = theme.shapes.chipCornerDp.coerceIn(4.dp, 18.dp)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = theme.shapes.listVerticalGapDp / 2 + 1.dp)
            .clip(cardShape)
            .clickable(onClick = onClick),
        color = com.example.ui.theme.themedCardContainerColor(theme),
        contentColor = theme.colors.onSurface,
        shape = cardShape,
        border = themedCardBorder(theme),
        shadowElevation = if (theme.cardStyle == com.example.ui.theme.CardStyle.FLAT) 0.dp else theme.shapes.cardElevationDp,
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            com.example.ui.theme.ThemedIconBadge(
                icon = if (folder.kind == MediaKind.VIDEO) Icons.Rounded.Folder else Icons.Rounded.Audiotrack,
                badgeSize = 52.dp,
                iconSize = 27.dp,
                tint = theme.colors.primary,
            )
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = folder.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (folder.containsHidden) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            shape = RoundedCornerShape(6.dp),
                        ) {
                            Text(
                                text = "hidden",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun AnimatedWaveformBars(
    isPlaying: Boolean,
    color: Color,
    modifier: Modifier = Modifier,
) {
    // Static indicator inside list rows to avoid running infinite animations while scrolling
    val barHeights = if (isPlaying) {
        floatArrayOf(0.55f, 1.0f, 0.7f)
    } else {
        floatArrayOf(0.35f, 0.5f, 0.3f)
    }
    Row(
        modifier = modifier.height(18.dp),
        horizontalArrangement = Arrangement.spacedBy(2.5.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        for (i in barHeights.indices) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height((18f * barHeights[i]).dp)
                    .clip(CircleShape)
                    .background(color),
            )
        }
    }
}

@Composable
fun EmptyMediaState(
    title: String,
    subtitle: String,
    primaryLabel: String,
    onPrimaryClick: () -> Unit,
    secondaryLabel: String? = null,
    onSecondaryClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val theme = LocalAppTheme.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        com.example.ui.theme.ThemeVectorIllustration(
            style = theme.illustrationStyle,
            primaryColor = theme.colors.primary,
            secondaryColor = theme.accentSecondary,
            size = 136.dp,
        )
        Spacer(Modifier.height(18.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            color = theme.colors.onBackground,
            fontWeight = theme.typeTokens.headingWeight,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = theme.colors.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(
                onClick = onPrimaryClick,
                shape = com.example.ui.theme.themedButtonShape(theme),
                colors = ButtonDefaults.buttonColors(
                    containerColor = theme.colors.primary,
                    contentColor = theme.colors.onPrimary,
                ),
                modifier = Modifier.height(48.dp),
            ) {
                Icon(Icons.Rounded.MusicNote, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(primaryLabel)
            }
            if (secondaryLabel != null && onSecondaryClick != null) {
                OutlinedButton(
                    onClick = onSecondaryClick,
                    shape = com.example.ui.theme.themedButtonShape(theme),
                    modifier = Modifier.height(48.dp),
                ) {
                    Text(secondaryLabel)
                }
            }
        }
    }
}
