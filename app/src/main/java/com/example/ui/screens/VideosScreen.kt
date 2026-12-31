package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.MediaItemData
import com.example.data.model.SortOption
import com.example.player.RecompDiagnostics
import com.example.ui.LibraryUiState
import com.example.ui.components.EmptyMediaState
import com.example.ui.components.FolderRow
import com.example.ui.components.MediaThumbnail
import com.example.ui.components.MultiSelectActionBar
import com.example.ui.components.NetworkStreamDialog
import com.example.ui.components.PermissionGateCard
import com.example.ui.components.SortOptionsSheet
import com.example.ui.components.VideoGridCard
import com.example.ui.components.VideoListRow

@Composable
fun VideosScreen(
    libraryState: LibraryUiState,
    favoriteUris: Set<String>,
    bottomContentPadding: androidx.compose.ui.unit.Dp,
    onRequestPermission: () -> Unit,
    onOpenFile: () -> Unit,
    onOpenStreamUrl: (String) -> Unit,
    onRescan: () -> Unit,
    onSearchChange: (String) -> Unit,
    onSortSelect: (SortOption) -> Unit,
    onToggleLayout: () -> Unit,
    onPlayQueue: (List<MediaItemData>, Int, Boolean) -> Unit,
    onToggleFavorite: (MediaItemData) -> Unit,
    onAddToPlaylist: (MediaItemData) -> Unit,
    onAddToQueue: (MediaItemData) -> Unit,
    onLockToVault: (MediaItemData) -> Unit,
    onEditVideo: (MediaItemData) -> Unit = {},
    onMoveTo: (MediaItemData) -> Unit = {},
    onCopyTo: (MediaItemData) -> Unit = {},
    onShare: (MediaItemData) -> Unit = {},
    onShowInfo: (MediaItemData) -> Unit = {},
    onRename: (MediaItemData) -> Unit = {},
    onDelete: (MediaItemData) -> Unit = {},
    onSubtitles: (MediaItemData) -> Unit = {},
    onMergeVideos: (List<MediaItemData>) -> Unit = {},
    onBatchMove: (List<MediaItemData>) -> Unit = {},
    onBatchCopy: (List<MediaItemData>) -> Unit = {},
    onBatchShare: (List<MediaItemData>) -> Unit = {},
    onBatchAddToPlaylist: (List<MediaItemData>) -> Unit = {},
    onBatchLockToVault: (List<MediaItemData>) -> Unit = {},
    onBatchDelete: (List<MediaItemData>) -> Unit = {},
    onOpenSettings: () -> Unit,
    onOpenVault: () -> Unit = {},
    safeModeEnabled: Boolean = false,
    onTurnSafeModeFeaturesBackOn: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    RecompDiagnostics.record("VideosScreen")
    var showFolders by rememberSaveable { mutableStateOf(false) }
    var activeFolderPath by rememberSaveable { mutableStateOf<String?>(null) }
    var showSearch by rememberSaveable { mutableStateOf(false) }
    var showSortSheet by rememberSaveable { mutableStateOf(false) }
    var showStreamDialog by rememberSaveable { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var selectedUris by remember { mutableStateOf<Set<String>>(emptySet()) }
    val selectionMode = selectedUris.isNotEmpty()

    if (selectionMode) {
        BackHandler { selectedUris = emptySet() }
    } else if (activeFolderPath != null) {
        BackHandler { activeFolderPath = null }
    }

    val activeFolder = remember(libraryState.videoFolders, activeFolderPath) {
        libraryState.videoFolders.firstOrNull { it.path == activeFolderPath }
    }
    val displayedVideos = activeFolder?.items ?: libraryState.videos
    val selectedItems = remember(displayedVideos, selectedUris) {
        displayedVideos.filter { selectedUris.contains(it.uri) }
    }

    fun toggleSelect(uri: String) {
        selectedUris = if (selectedUris.contains(uri)) selectedUris - uri else selectedUris + uri
    }

    Box(modifier = modifier.fillMaxSize()) {
    Column(modifier = Modifier.fillMaxSize()) {
        com.example.ui.theme.VeloSharedTopBar(
            title = activeFolder?.name ?: "VeloPlay",
            titleColor = if (activeFolder != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.primary,
            showLogo = activeFolder == null,
            onBack = if (activeFolder != null) ({ activeFolderPath = null }) else null,
            actions = {
                IconButton(
                    onClick = { showSearch = !showSearch },
                    modifier = Modifier.testTag("video_search_toggle"),
                ) {
                    Icon(
                        imageVector = if (showSearch) Icons.Rounded.Close else Icons.Rounded.Search,
                        contentDescription = stringResource(R.string.cd_search),
                    )
                }
                IconButton(
                    onClick = { showSortSheet = true },
                    modifier = Modifier.testTag("video_sort_btn"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Sort,
                        contentDescription = stringResource(R.string.cd_sort),
                    )
                }
                Box {
                    IconButton(
                        onClick = { showOverflowMenu = true },
                        modifier = Modifier.testTag("video_overflow_menu_btn"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = stringResource(R.string.cd_more_options),
                        )
                    }
                    val theme = com.example.ui.theme.LocalAppTheme.current
                    val menuColors = MenuDefaults.itemColors(
                        textColor = theme.colors.onSurface,
                        leadingIconColor = theme.colors.onSurface,
                    )
                    DropdownMenu(
                        expanded = showOverflowMenu,
                        onDismissRequest = { showOverflowMenu = false },
                        containerColor = theme.colors.surfaceContainerHigh,
                    ) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = if (libraryState.isVideoGrid) "List view" else "Grid view",
                                    fontWeight = FontWeight.Bold,
                                    color = theme.colors.onSurface,
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (libraryState.isVideoGrid) Icons.AutoMirrored.Rounded.ViewList else Icons.Rounded.GridView,
                                    contentDescription = null,
                                )
                            },
                            colors = menuColors,
                            onClick = {
                                showOverflowMenu = false
                                onToggleLayout()
                            },
                            modifier = Modifier.testTag("video_layout_toggle"),
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = "Open Video File",
                                    fontWeight = FontWeight.Bold,
                                    color = theme.colors.onSurface,
                                )
                            },
                            leadingIcon = { Icon(Icons.Rounded.FolderOpen, contentDescription = null) },
                            colors = menuColors,
                            onClick = {
                                showOverflowMenu = false
                                onOpenFile()
                            },
                            modifier = Modifier.testTag("video_open_file_btn"),
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = "Stream URL",
                                    fontWeight = FontWeight.Bold,
                                    color = theme.colors.onSurface,
                                )
                            },
                            leadingIcon = { Icon(Icons.Rounded.Link, contentDescription = null) },
                            colors = menuColors,
                            onClick = {
                                showOverflowMenu = false
                                showStreamDialog = true
                            },
                            modifier = Modifier.testTag("video_stream_btn"),
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = "Rescan Library",
                                    fontWeight = FontWeight.Bold,
                                    color = theme.colors.onSurface,
                                )
                            },
                            leadingIcon = { Icon(Icons.Rounded.Refresh, contentDescription = null) },
                            colors = menuColors,
                            onClick = {
                                showOverflowMenu = false
                                onRescan()
                            },
                            modifier = Modifier.testTag("video_rescan_btn"),
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = "Private Vault",
                                    fontWeight = FontWeight.Bold,
                                    color = theme.colors.onSurface,
                                )
                            },
                            leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
                            colors = menuColors,
                            onClick = {
                                showOverflowMenu = false
                                onOpenVault()
                            },
                            modifier = Modifier.testTag("video_open_vault_btn"),
                        )
                    }
                }
            },
        )

        AnimatedVisibility(visible = showSearch) {
            OutlinedTextField(
                value = libraryState.searchQuery,
                onValueChange = onSearchChange,
                singleLine = true,
                placeholder = { Text("Search videos or folders…", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                trailingIcon = {
                    if (libraryState.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Rounded.Close, stringResource(R.string.cd_clear_search))
                        }
                    }
                },
                shape = RoundedCornerShape(com.example.ui.theme.LocalAppTheme.current.shapes.cardCornerDp.coerceAtMost(18.dp)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .testTag("video_search_input"),
            )
        }

        if (activeFolder == null) {
            // Clean scrollable tab row so "Videos" and "Folders" are never squeezed or cut off
            com.example.ui.theme.ThemedScrollableTabRow(
                labels = listOf(
                    stringResource(R.string.nav_videos),
                    stringResource(R.string.label_folders),
                ),
                selectedIndex = if (showFolders) 1 else 0,
                onSelect = { idx -> showFolders = idx == 1 },
                testTags = listOf("videos_tab_videos", "videos_tab_folders"),
            )
        }

        if (libraryState.isScanning) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                LinearProgressIndicator(
                    modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = if (libraryState.scanCount > 0) "Scanning… ${libraryState.scanCount}" else "Scanning…",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }

        if (safeModeEnabled) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f),
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .testTag("home_safe_mode_banner"),
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "Safe Mode is active",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Disabled after a crash: Live Pill, Visualizer, Crossfade, Boost >100%, Voice Clarity, and Night Mode. Playback still works.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                    Spacer(Modifier.height(8.dp))
                    androidx.compose.material3.TextButton(
                        onClick = onTurnSafeModeFeaturesBackOn,
                        modifier = Modifier.testTag("safe_mode_restore_btn"),
                    ) {
                        Text(
                            text = "Turn features back on",
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }
            }
        }

        when {
            !libraryState.hasMediaPermission -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = bottomContentPadding),
                ) {
                    item {
                        PermissionGateCard(
                            onRequestPermission = onRequestPermission,
                            onOpenFile = onOpenFile,
                            showSettingsShortcut = true,
                        )
                    }
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            AssistChip(
                                onClick = { showStreamDialog = true },
                                label = { Text("Play Stream URL") },
                                leadingIcon = { Icon(Icons.Rounded.Link, null, Modifier.size(18.dp)) },
                            )
                        }
                    }
                }
            }

            showFolders && activeFolder == null -> {
                if (libraryState.videoFolders.isEmpty()) {
                    if (libraryState.isScanning) {
                        com.example.ui.theme.ThemedSkeletonList(
                            itemCount = 6,
                            isWideMedia = true,
                            modifier = Modifier.fillMaxSize().padding(top = 8.dp),
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = bottomContentPadding),
                        ) {
                            item(key = "videos_empty_folders", contentType = "empty_state") {
                                EmptyMediaState(
                                    title = stringResource(R.string.empty_videos_title),
                                    subtitle = stringResource(R.string.empty_videos_subtitle),
                                    primaryLabel = "Open Video",
                                    onPrimaryClick = onOpenFile,
                                    secondaryLabel = "Stream URL",
                                    onSecondaryClick = { showStreamDialog = true },
                                )
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = 6.dp, bottom = bottomContentPadding),
                    ) {
                        items(libraryState.videoFolders, key = { it.path }, contentType = { "video_folder" }) { folder ->
                            FolderRow(
                                folder = folder,
                                onClick = { activeFolderPath = folder.path },
                            )
                        }
                    }
                }
            }

            displayedVideos.isEmpty() -> {
                if (libraryState.isScanning) {
                    com.example.ui.theme.ThemedSkeletonList(
                        itemCount = 6,
                        isWideMedia = true,
                        modifier = Modifier.fillMaxSize().padding(top = 8.dp),
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = bottomContentPadding),
                    ) {
                        item(key = "videos_empty_list", contentType = "empty_state") {
                            EmptyMediaState(
                                title = stringResource(R.string.empty_videos_title),
                                subtitle = stringResource(R.string.empty_videos_subtitle),
                                primaryLabel = "Open Video",
                                onPrimaryClick = onOpenFile,
                                secondaryLabel = "Stream URL",
                                onSecondaryClick = { showStreamDialog = true },
                            )
                        }
                    }
                }
            }

            libraryState.isVideoGrid -> {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 160.dp),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 8.dp,
                        bottom = bottomContentPadding,
                    ),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    itemsIndexed(displayedVideos, key = { _, item -> item.uri }, contentType = { _, _ -> "video_grid_item" }) { idx, item ->
                        VideoGridCard(
                            item = item,
                            progressFraction = libraryState.videoProgressFractions[item.uri] ?: 0f,
                            selected = selectedUris.contains(item.uri),
                            selectionMode = selectionMode,
                            onPlay = {
                                if (selectionMode) toggleSelect(item.uri)
                                else onPlayQueue(displayedVideos, idx, true)
                            },
                            onLongClick = { toggleSelect(item.uri) },
                        )
                    }
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 4.dp, bottom = bottomContentPadding),
                ) {
                    if (activeFolder == null && libraryState.continueWatching.isNotEmpty() && libraryState.searchQuery.isBlank()) {
                        item(key = "continue_watching_section", contentType = "continue_watching_header") {
                            ContinueWatchingStrip(
                                items = libraryState.continueWatching,
                                progressFractions = libraryState.videoProgressFractions,
                                onPlay = { idx ->
                                    onPlayQueue(libraryState.continueWatching, idx, true)
                                },
                            )
                        }
                    }
                    itemsIndexed(displayedVideos, key = { _, item -> item.uri }, contentType = { _, _ -> "video_list_item" }) { idx, item ->
                        VideoListRow(
                            item = item,
                            isFavorite = favoriteUris.contains(item.uri),
                            progressFraction = libraryState.videoProgressFractions[item.uri] ?: 0f,
                            selected = selectedUris.contains(item.uri),
                            selectionMode = selectionMode,
                            onPlay = {
                                if (selectionMode) toggleSelect(item.uri)
                                else onPlayQueue(displayedVideos, idx, true)
                            },
                            onLongClick = { toggleSelect(item.uri) },
                            onPlayAsAudio = { onPlayQueue(displayedVideos, idx, false) },
                            onEditVideo = { onEditVideo(item) },
                            onToggleFavorite = { onToggleFavorite(item) },
                            onAddToPlaylist = { onAddToPlaylist(item) },
                            onAddToQueue = { onAddToQueue(item) },
                            onLockToVault = { onLockToVault(item) },
                            onMoveTo = { onMoveTo(item) },
                            onCopyTo = { onCopyTo(item) },
                            onShare = { onShare(item) },
                            onShowInfo = { onShowInfo(item) },
                            onRename = { onRename(item) },
                            onDelete = { onDelete(item) },
                            onOpenFolder = {
                                showFolders = true
                                activeFolderPath = item.folderPath
                            },
                            onSubtitles = { onSubtitles(item) },
                        )
                    }
                }
            }
        }
    }

    if (selectionMode && selectedItems.isNotEmpty()) {
        MultiSelectActionBar(
            selectedCount = selectedItems.size,
            onClear = { selectedUris = emptySet() },
            onMerge = {
                val chosen = selectedItems
                selectedUris = emptySet()
                onMergeVideos(chosen)
            },
            onMove = {
                val chosen = selectedItems
                selectedUris = emptySet()
                onBatchMove(chosen)
            },
            onCopy = {
                val chosen = selectedItems
                selectedUris = emptySet()
                onBatchCopy(chosen)
            },
            onShare = {
                val chosen = selectedItems
                selectedUris = emptySet()
                onBatchShare(chosen)
            },
            onAddToPlaylist = {
                val chosen = selectedItems
                selectedUris = emptySet()
                onBatchAddToPlaylist(chosen)
            },
            onLockToVault = {
                val chosen = selectedItems
                selectedUris = emptySet()
                onBatchLockToVault(chosen)
            },
            onDelete = {
                val chosen = selectedItems
                selectedUris = emptySet()
                onBatchDelete(chosen)
            },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = (bottomContentPadding - 16.dp).coerceAtLeast(8.dp)),
        )
    }
    }

    if (showSortSheet) {
        SortOptionsSheet(
            current = libraryState.sortOption,
            onSelect = onSortSelect,
            onDismiss = { showSortSheet = false },
        )
    }

    if (showStreamDialog) {
        NetworkStreamDialog(
            onDismiss = { showStreamDialog = false },
            onOpenUrl = { url ->
                showStreamDialog = false
                onOpenStreamUrl(url)
            },
        )
    }
}

@Composable
fun SegmentedPillPair(
    leftLabel: String,
    rightLabel: String,
    rightSelected: Boolean,
    onSelectLeft: () -> Unit,
    onSelectRight: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(14.dp),
    ) {
        Row(modifier = Modifier.padding(4.dp)) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (!rightSelected) MaterialTheme.colorScheme.primary else androidx.compose.ui.graphics.Color.Transparent)
                    .clickable(onClick = onSelectLeft)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = leftLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (!rightSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (rightSelected) MaterialTheme.colorScheme.primary else androidx.compose.ui.graphics.Color.Transparent)
                    .clickable(onClick = onSelectRight)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = rightLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (rightSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun ContinueWatchingStrip(
    items: List<MediaItemData>,
    progressFractions: Map<String, Float>,
    onPlay: (Int) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 10.dp),
    ) {
        Text(
            text = stringResource(R.string.label_continue_watching),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            itemsIndexed(items, key = { _, item -> "cw_${item.uri}" }, contentType = { _, _ -> "continue_watching" }) { idx, item ->
                val frac = progressFractions[item.uri] ?: 0f
                Surface(
                    onClick = { onPlay(idx) },
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.width(156.dp),
                ) {
                    Column {
                        MediaThumbnail(
                            item = item,
                            progressFraction = frac,
                            cornerRadius = 14.dp,
                            showDurationBadge = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(92.dp),
                        )
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        }
    }
}
