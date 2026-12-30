package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.MediaItemData
import com.example.data.model.MediaKind
import com.example.data.model.PlaylistSummary
import com.example.player.RecompDiagnostics
import com.example.ui.AudioGroupSummary
import com.example.ui.LibraryUiState
import com.example.ui.MusicTopTab
import com.example.ui.components.AudioTrackRow
import com.example.ui.components.CreatePlaylistDialog
import com.example.ui.components.EmptyMediaState
import com.example.ui.components.FolderRow
import com.example.ui.components.MediaThumbnail
import com.example.ui.components.MultiSelectActionBar
import com.example.ui.components.PermissionGateCard
import com.example.ui.components.formatDuration
import kotlinx.coroutines.flow.Flow

@Composable
fun MusicScreen(
    libraryState: LibraryUiState,
    selectedTab: MusicTopTab,
    currentItemUri: String?,
    isPlaying: Boolean,
    sleepTimerActive: Boolean,
    favorites: List<MediaItemData>,
    favoriteUris: Set<String>,
    recentlyPlayed: List<MediaItemData>,
    playlists: List<PlaylistSummary>,
    lockedMedia: List<MediaItemData>,
    hasVaultPin: Boolean,
    isVaultUnlocked: Boolean,
    bottomContentPadding: Dp,
    observePlaylistItems: (Long) -> Flow<List<MediaItemData>>,
    onSelectTab: (MusicTopTab) -> Unit,
    onRequestPermission: () -> Unit,
    onOpenFile: () -> Unit,
    onSearchChange: (String) -> Unit,
    onPlayQueue: (List<MediaItemData>, Int) -> Unit,
    onToggleFavorite: (MediaItemData) -> Unit,
    onAddToPlaylist: (MediaItemData) -> Unit,
    onAddToQueue: (MediaItemData) -> Unit,
    onPlayNext: (MediaItemData) -> Unit = {},
    onLockToVault: (MediaItemData) -> Unit,
    onEditAudio: (MediaItemData) -> Unit = {},
    onEditTags: (MediaItemData) -> Unit = {},
    onSetRingtone: (MediaItemData) -> Unit = {},
    onRename: (MediaItemData) -> Unit = {},
    onMoveTo: (MediaItemData) -> Unit = {},
    onCopyTo: (MediaItemData) -> Unit = {},
    onShare: (MediaItemData) -> Unit = {},
    onDelete: (MediaItemData) -> Unit = {},
    onShowInfo: (MediaItemData) -> Unit = {},
    onMergeAudio: (List<MediaItemData>) -> Unit = {},
    onBatchMove: (List<MediaItemData>) -> Unit = {},
    onBatchCopy: (List<MediaItemData>) -> Unit = {},
    onBatchShare: (List<MediaItemData>) -> Unit = {},
    onBatchAddToPlaylist: (List<MediaItemData>) -> Unit = {},
    onBatchLockToVault: (List<MediaItemData>) -> Unit = {},
    onBatchDelete: (List<MediaItemData>) -> Unit = {},
    onCreatePlaylist: (String) -> Unit,
    onDeletePlaylist: (Long) -> Unit,
    onRemoveFromPlaylist: (Long, String) -> Unit,
    onRequestVaultAuth: () -> Unit,
    onLockVault: () -> Unit,
    onUnlockMedia: (String) -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    RecompDiagnostics.record("MusicScreen")
    var activeFolderPath by rememberSaveable { mutableStateOf<String?>(null) }
    var activeAlbumKey by rememberSaveable { mutableStateOf<String?>(null) }
    var activeArtistKey by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedPlaylistId by rememberSaveable { mutableStateOf<Long?>(null) }
    var showSearch by rememberSaveable { mutableStateOf(false) }
    var showCreatePlaylistDialog by rememberSaveable { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var selectedUris by remember { mutableStateOf<Set<String>>(emptySet()) }
    val selectionMode = selectedUris.isNotEmpty()

    fun toggleSelect(uri: String) {
        selectedUris = if (selectedUris.contains(uri)) selectedUris - uri else selectedUris + uri
    }

    val activeFolder = remember(libraryState.audioFolders, activeFolderPath, selectedTab) {
        if (selectedTab == MusicTopTab.FOLDERS) {
            libraryState.audioFolders.firstOrNull { it.path == activeFolderPath }
        } else null
    }
    val activeAlbum = remember(libraryState.audioAlbums, activeAlbumKey, selectedTab) {
        if (selectedTab == MusicTopTab.ALBUMS) {
            libraryState.audioAlbums.firstOrNull { it.key == activeAlbumKey }
        } else null
    }
    val activeArtist = remember(libraryState.audioArtists, activeArtistKey, selectedTab) {
        if (selectedTab == MusicTopTab.ARTISTS) {
            libraryState.audioArtists.firstOrNull { it.key == activeArtistKey }
        } else null
    }
    val selectedPlaylist = remember(playlists, selectedPlaylistId, selectedTab) {
        if (selectedTab == MusicTopTab.PLAYLISTS) {
            playlists.firstOrNull { it.id == selectedPlaylistId }
        } else null
    }

    val hasDetailOpen = activeFolder != null || activeAlbum != null || activeArtist != null || selectedPlaylist != null
    if (selectionMode) {
        BackHandler { selectedUris = emptySet() }
    } else if (hasDetailOpen) {
        BackHandler {
            when {
                activeFolder != null -> activeFolderPath = null
                activeAlbum != null -> activeAlbumKey = null
                activeArtist != null -> activeArtistKey = null
                selectedPlaylist != null -> selectedPlaylistId = null
            }
        }
    }

    // Dedicated Playlist Detail view
    if (selectedPlaylist != null) {
        val playlistItemsFlow = remember(selectedPlaylist.id) { observePlaylistItems(selectedPlaylist.id) }
        val items by playlistItemsFlow.collectAsStateWithLifecycle(initialValue = emptyList())

        Column(modifier = modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                IconButton(onClick = { selectedPlaylistId = null }) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.cd_back))
                }
                Text(
                    text = selectedPlaylist.name,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (items.isNotEmpty()) {
                    Button(
                        onClick = { onPlayQueue(items, 0) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .padding(end = 6.dp),
                    ) {
                        Icon(Icons.Rounded.PlayArrow, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Play All", maxLines = 1, softWrap = false)
                    }
                }
            }

            if (items.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "This playlist is empty. Add videos or tracks from the menu on any item.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = bottomContentPadding),
                ) {
                    itemsIndexed(items, key = { _, it -> it.uri }, contentType = { _, _ -> "playlist_item" }) { idx, item ->
                        MusicSavedItemRow(
                            item = item,
                            onPlay = { onPlayQueue(items, idx) },
                            onRemove = { onRemoveFromPlaylist(selectedPlaylist.id, item.uri) },
                        )
                    }
                }
            }
        }
        return
    }

    val activeDetailTitle = activeFolder?.name ?: activeAlbum?.name ?: activeArtist?.name
    val activeDetailCount = activeFolder?.count ?: activeAlbum?.count ?: activeArtist?.count ?: 0
    val activeDetailTracks = activeFolder?.items ?: activeAlbum?.items ?: activeArtist?.items
    val currentPool = activeDetailTracks ?: libraryState.audioTracks
    val selectedItems = remember(currentPool, selectedUris) {
        currentPool.filter { selectedUris.contains(it.uri) }
    }

    Box(modifier = modifier.fillMaxSize()) {
    Column(modifier = Modifier.fillMaxSize()) {
        com.example.ui.theme.VeloSharedTopBar(
            title = activeDetailTitle ?: "Music",
            showLogo = activeDetailTitle == null,
            onBack = if (activeDetailTitle != null) {
                {
                    when {
                        activeFolder != null -> activeFolderPath = null
                        activeAlbum != null -> activeAlbumKey = null
                        activeArtist != null -> activeArtistKey = null
                    }
                }
            } else null,
            actions = {
                if (selectedTab == MusicTopTab.PLAYLISTS && activeDetailTitle == null) {
                    IconButton(
                        onClick = { showCreatePlaylistDialog = true },
                        modifier = Modifier.testTag("create_playlist_btn"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "New playlist",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                } else if (selectedTab == MusicTopTab.VAULT && isVaultUnlocked) {
                    IconButton(onClick = onLockVault) {
                        Icon(Icons.Rounded.Lock, contentDescription = "Lock vault", tint = MaterialTheme.colorScheme.primary)
                    }
                }
                IconButton(
                    onClick = { showSearch = !showSearch },
                    modifier = Modifier.testTag("music_search_toggle"),
                ) {
                    Icon(
                        imageVector = if (showSearch) Icons.Rounded.Close else Icons.Rounded.Search,
                        contentDescription = stringResource(R.string.cd_search),
                    )
                }
                Box {
                    IconButton(
                        onClick = { showOverflowMenu = true },
                        modifier = Modifier.testTag("music_overflow_menu_btn"),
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
                            text = { Text("Open Audio File", fontWeight = FontWeight.Bold, color = theme.colors.onSurface) },
                            leadingIcon = { Icon(Icons.Rounded.FolderOpen, null) },
                            colors = menuColors,
                            onClick = {
                                showOverflowMenu = false
                                onOpenFile()
                            },
                            modifier = Modifier.testTag("music_open_file_btn"),
                        )
                        DropdownMenuItem(
                            text = { Text("New Playlist", fontWeight = FontWeight.Bold, color = theme.colors.onSurface) },
                            leadingIcon = { Icon(Icons.Rounded.Add, null) },
                            colors = menuColors,
                            onClick = {
                                showOverflowMenu = false
                                showCreatePlaylistDialog = true
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Equalizer & Boost", fontWeight = FontWeight.Bold, color = theme.colors.onSurface) },
                            leadingIcon = { Icon(Icons.Rounded.Equalizer, null) },
                            colors = menuColors,
                            onClick = {
                                showOverflowMenu = false
                                onOpenEqualizer()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Sleep Timer", fontWeight = FontWeight.Bold, color = theme.colors.onSurface) },
                            leadingIcon = { Icon(Icons.Rounded.Bedtime, null) },
                            colors = menuColors,
                            onClick = {
                                showOverflowMenu = false
                                onOpenSleepTimer()
                            },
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
                placeholder = { Text("Search songs, albums, artists, folders…", maxLines = 1, overflow = TextOverflow.Ellipsis) },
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
                    .padding(horizontal = 16.dp, vertical = 6.dp),
            )
        }

        // Scrollable Music Top Tabs with auto-scroll to active tab
        if (activeDetailTitle == null) {
            val allTabs = MusicTopTab.entries
            com.example.ui.theme.ThemedScrollableTabRow(
                labels = allTabs.map { it.label },
                selectedIndex = allTabs.indexOf(selectedTab).coerceAtLeast(0),
                onSelect = { idx ->
                    val tab = allTabs[idx]
                    activeFolderPath = null
                    activeAlbumKey = null
                    activeArtistKey = null
                    selectedPlaylistId = null
                    onSelectTab(tab)
                },
                leadingIcons = allTabs.map { if (it == MusicTopTab.VAULT) Icons.Rounded.Lock else null },
                testTags = allTabs.map { "music_tab_${it.name.lowercase()}" },
            )
        }

        if (libraryState.isScanning) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }

        // Drill-down track list for Folder / Album / Artist
        if (activeDetailTracks != null) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = bottomContentPadding),
            ) {
                if (activeDetailTracks.isEmpty()) {
                    item(key = "detail_empty", contentType = "empty_state") {
                        EmptyMediaState(
                            title = stringResource(R.string.empty_audio_title),
                            subtitle = stringResource(R.string.empty_audio_subtitle),
                            primaryLabel = "Open Audio",
                            onPrimaryClick = onOpenFile,
                            secondaryLabel = "Equalizer",
                            onSecondaryClick = onOpenEqualizer,
                        )
                    }
                } else {
                    itemsIndexed(activeDetailTracks, key = { _, item -> item.uri }, contentType = { _, _ -> "audio_track_item" }) { idx, item ->
                        val isCurrent = currentItemUri == item.uri
                        AudioTrackRow(
                            item = item,
                            isCurrent = isCurrent,
                            isPlaying = isCurrent && isPlaying,
                            isFavorite = favoriteUris.contains(item.uri),
                            selected = selectedUris.contains(item.uri),
                            selectionMode = selectionMode,
                            onPlay = {
                                if (selectionMode) toggleSelect(item.uri)
                                else onPlayQueue(activeDetailTracks, idx)
                            },
                            onLongClick = { toggleSelect(item.uri) },
                            onToggleFavorite = { onToggleFavorite(item) },
                            onAddToPlaylist = { onAddToPlaylist(item) },
                            onAddToQueue = { onAddToQueue(item) },
                            onPlayNext = { onPlayNext(item) },
                            onLockToVault = { onLockToVault(item) },
                            onEditAudio = { onEditAudio(item) },
                            onEditTags = { onEditTags(item) },
                            onSetRingtone = { onSetRingtone(item) },
                            onRename = { onRename(item) },
                            onMoveTo = { onMoveTo(item) },
                            onCopyTo = { onCopyTo(item) },
                            onShare = { onShare(item) },
                            onDelete = { onDelete(item) },
                            onOpenFolder = {
                                activeAlbumKey = null
                                activeArtistKey = null
                                selectedPlaylistId = null
                                onSelectTab(MusicTopTab.FOLDERS)
                                activeFolderPath = item.folderPath
                            },
                            onShowInfo = { onShowInfo(item) },
                        )
                    }
                }
            }
        } else {

        val needsPermission = !libraryState.hasMediaPermission && selectedTab in setOf(
            MusicTopTab.SONGS, MusicTopTab.ALBUMS, MusicTopTab.ARTISTS, MusicTopTab.FOLDERS,
        )

        if (needsPermission) {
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
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 10.dp, bottom = bottomContentPadding),
            ) {
                when (selectedTab) {
                    MusicTopTab.SONGS -> {
                        item(key = "music_quick_actions", contentType = "music_quick_actions") {
                            val quickTheme = com.example.ui.theme.LocalAppTheme.current
                            val pillShape = RoundedCornerShape(quickTheme.shapes.chipCornerDp.coerceAtLeast(12.dp))
                            val chipColors = androidx.compose.material3.AssistChipDefaults.assistChipColors(
                                containerColor = quickTheme.colors.surfaceContainerHigh,
                                labelColor = quickTheme.colors.onSurface,
                                leadingIconContentColor = quickTheme.colors.primary,
                            )
                            val chipBorder = androidx.compose.material3.AssistChipDefaults.assistChipBorder(
                                enabled = true,
                                borderColor = quickTheme.cardBorderColor.copy(alpha = 0.72f),
                                borderWidth = 1.dp,
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (libraryState.audioTracks.isNotEmpty()) {
                                    AssistChip(
                                        onClick = { onPlayQueue(libraryState.audioTracks, 0) },
                                        label = { Text("Play All", fontWeight = FontWeight.SemiBold, maxLines = 1) },
                                        leadingIcon = { Icon(Icons.Rounded.PlayArrow, null, Modifier.size(18.dp)) },
                                        colors = chipColors,
                                        border = chipBorder,
                                        shape = pillShape,
                                    )
                                }
                                Spacer(Modifier.weight(1f))
                                AssistChip(
                                    onClick = onOpenEqualizer,
                                    label = { Text("EQ", fontWeight = FontWeight.SemiBold, maxLines = 1) },
                                    leadingIcon = { Icon(Icons.Rounded.Equalizer, null, Modifier.size(18.dp)) },
                                    colors = chipColors,
                                    border = chipBorder,
                                    shape = pillShape,
                                    modifier = Modifier.testTag("music_eq_chip"),
                                )
                                Surface(
                                    onClick = onOpenSleepTimer,
                                    shape = pillShape,
                                    color = if (sleepTimerActive) quickTheme.colors.secondaryContainer else quickTheme.colors.surfaceContainerHigh,
                                    contentColor = if (sleepTimerActive) quickTheme.colors.onSecondaryContainer else quickTheme.colors.onSurface,
                                    border = androidx.compose.foundation.BorderStroke(
                                        1.dp,
                                        if (sleepTimerActive) quickTheme.colors.secondary.copy(alpha = 0.75f)
                                        else quickTheme.cardBorderColor.copy(alpha = 0.72f),
                                    ),
                                    modifier = Modifier.size(48.dp).testTag("music_sleep_btn"),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.Bedtime,
                                            contentDescription = stringResource(R.string.action_sleep_timer),
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }
                            }
                        }

                        if (libraryState.audioTracks.isEmpty()) {
                            if (libraryState.isScanning) {
                                item(key = "music_skeleton_songs", contentType = "skeleton") {
                                    com.example.ui.theme.ThemedSkeletonList(
                                        itemCount = 7,
                                        isWideMedia = false,
                                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                                    )
                                }
                            } else {
                                item(key = "music_empty_songs", contentType = "empty_state") {
                                    EmptyMediaState(
                                        title = stringResource(R.string.empty_audio_title),
                                        subtitle = stringResource(R.string.empty_audio_subtitle),
                                        primaryLabel = "Open Audio",
                                        onPrimaryClick = onOpenFile,
                                        secondaryLabel = "Equalizer",
                                        onSecondaryClick = onOpenEqualizer,
                                    )
                                }
                            }
                        } else {
                            itemsIndexed(libraryState.audioTracks, key = { _, item -> item.uri }, contentType = { _, _ -> "audio_track_item" }) { idx, item ->
                                val isCurrent = currentItemUri == item.uri
                                AudioTrackRow(
                                    item = item,
                                    isCurrent = isCurrent,
                                    isPlaying = isCurrent && isPlaying,
                                    isFavorite = favoriteUris.contains(item.uri),
                                    selected = selectedUris.contains(item.uri),
                                    selectionMode = selectionMode,
                                    onPlay = {
                                        if (selectionMode) toggleSelect(item.uri)
                                        else onPlayQueue(libraryState.audioTracks, idx)
                                    },
                                    onLongClick = { toggleSelect(item.uri) },
                                    onToggleFavorite = { onToggleFavorite(item) },
                                    onAddToPlaylist = { onAddToPlaylist(item) },
                                    onAddToQueue = { onAddToQueue(item) },
                                    onPlayNext = { onPlayNext(item) },
                                    onLockToVault = { onLockToVault(item) },
                                    onEditAudio = { onEditAudio(item) },
                                    onEditTags = { onEditTags(item) },
                                    onSetRingtone = { onSetRingtone(item) },
                                    onRename = { onRename(item) },
                                    onMoveTo = { onMoveTo(item) },
                                    onCopyTo = { onCopyTo(item) },
                                    onShare = { onShare(item) },
                                    onDelete = { onDelete(item) },
                                    onOpenFolder = {
                                        activeAlbumKey = null
                                        activeArtistKey = null
                                        selectedPlaylistId = null
                                        onSelectTab(MusicTopTab.FOLDERS)
                                        activeFolderPath = item.folderPath
                                    },
                                    onShowInfo = { onShowInfo(item) },
                                )
                            }
                        }
                    }

                    MusicTopTab.ALBUMS -> {
                        if (libraryState.audioAlbums.isEmpty()) {
                            item(key = "music_empty_albums", contentType = "empty_state") {
                                EmptyMusicCard(
                                    icon = { Icon(Icons.Rounded.Album, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(40.dp)) },
                                    title = "No Albums Found",
                                    subtitle = "Albums from your visible music library will appear here.",
                                )
                            }
                        } else {
                            items(libraryState.audioAlbums, key = { it.key }, contentType = { "audio_album" }) { album ->
                                AudioGroupRow(
                                    group = album,
                                    fallbackIcon = Icons.Rounded.Album,
                                    onClick = { activeAlbumKey = album.key },
                                )
                            }
                        }
                    }

                    MusicTopTab.ARTISTS -> {
                        if (libraryState.audioArtists.isEmpty()) {
                            item(key = "music_empty_artists", contentType = "empty_state") {
                                EmptyMusicCard(
                                    icon = { Icon(Icons.Rounded.Person, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(40.dp)) },
                                    title = "No Artists Found",
                                    subtitle = "Artists from your visible music library will appear here.",
                                )
                            }
                        } else {
                            items(libraryState.audioArtists, key = { it.key }, contentType = { "audio_artist" }) { artist ->
                                AudioGroupRow(
                                    group = artist,
                                    fallbackIcon = Icons.Rounded.Person,
                                    onClick = { activeArtistKey = artist.key },
                                )
                            }
                        }
                    }

                    MusicTopTab.FOLDERS -> {
                        if (libraryState.audioFolders.isEmpty()) {
                            item(key = "music_empty_folders", contentType = "empty_state") {
                                EmptyMediaState(
                                    title = stringResource(R.string.empty_audio_title),
                                    subtitle = stringResource(R.string.empty_audio_subtitle),
                                    primaryLabel = "Open Audio",
                                    onPrimaryClick = onOpenFile,
                                    secondaryLabel = "Equalizer",
                                    onSecondaryClick = onOpenEqualizer,
                                )
                            }
                        } else {
                            items(libraryState.audioFolders, key = { it.path }, contentType = { "audio_folder" }) { folder ->
                                FolderRow(
                                    folder = folder,
                                    onClick = { activeFolderPath = folder.path },
                                )
                            }
                        }
                    }

                    MusicTopTab.PLAYLISTS -> {
                        item(key = "playlists_header_action") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.End,
                            ) {
                                Button(
                                    onClick = { showCreatePlaylistDialog = true },
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                ) {
                                    Icon(Icons.Rounded.Add, null, Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("New Playlist")
                                }
                            }
                        }
                        if (playlists.isEmpty()) {
                            item {
                                EmptyMusicCard(
                                    icon = { Icon(Icons.Rounded.QueueMusic, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(40.dp)) },
                                    title = stringResource(R.string.empty_playlists_title),
                                    subtitle = stringResource(R.string.empty_playlists_subtitle),
                                )
                            }
                        } else {
                            items(playlists, key = { it.id }, contentType = { "playlist_summary" }) { pl ->
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 5.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable { selectedPlaylistId = pl.id },
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                    shape = RoundedCornerShape(16.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(52.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(
                                                    Brush.linearGradient(
                                                        listOf(
                                                            MaterialTheme.colorScheme.primaryContainer,
                                                            MaterialTheme.colorScheme.secondaryContainer,
                                                        ),
                                                    ),
                                                ),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(Icons.Rounded.QueueMusic, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(26.dp))
                                        }
                                        Spacer(Modifier.width(14.dp))
                                        Text(
                                            text = pl.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        IconButton(onClick = { onDeletePlaylist(pl.id) }) {
                                            Icon(Icons.Rounded.DeleteOutline, stringResource(R.string.cd_delete), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    MusicTopTab.RECENT -> {
                        if (recentlyPlayed.isEmpty()) {
                            item {
                                EmptyMusicCard(
                                    icon = { Icon(Icons.Rounded.PlayArrow, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(40.dp)) },
                                    title = stringResource(R.string.label_recently_played),
                                    subtitle = "Videos and tracks you play will appear here for quick replay.",
                                )
                            }
                        } else {
                            itemsIndexed(recentlyPlayed, key = { _, it -> "recent_${it.uri}" }, contentType = { _, _ -> "recent_item" }) { idx, item ->
                                MusicSavedItemRow(
                                    item = item,
                                    onPlay = { onPlayQueue(recentlyPlayed, idx) },
                                    onRemove = { onToggleFavorite(item) },
                                    removeIcon = Icons.Rounded.Favorite,
                                    removeContentDescription = stringResource(R.string.cd_favorite),
                                )
                            }
                        }
                    }

                    MusicTopTab.FAVOURITES -> {
                        if (favorites.isEmpty()) {
                            item {
                                EmptyMusicCard(
                                    icon = { Icon(Icons.Rounded.Favorite, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(40.dp)) },
                                    title = stringResource(R.string.empty_favorites_title),
                                    subtitle = stringResource(R.string.empty_favorites_subtitle),
                                )
                            }
                        } else {
                            item {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.End,
                                ) {
                                    Button(onClick = { onPlayQueue(favorites, 0) }) {
                                        Icon(Icons.Rounded.PlayArrow, null, Modifier.size(18.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Play All Favourites")
                                    }
                                }
                            }
                            itemsIndexed(favorites, key = { _, it -> it.uri }, contentType = { _, _ -> "favorite_item" }) { idx, item ->
                                MusicSavedItemRow(
                                    item = item,
                                    onPlay = { onPlayQueue(favorites, idx) },
                                    onRemove = { onToggleFavorite(item) },
                                )
                            }
                        }
                    }

                    MusicTopTab.VAULT -> {
                        if (!isVaultUnlocked) {
                            item {
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                    shape = RoundedCornerShape(22.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(28.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                    ) {
                                        Icon(
                                            Icons.Rounded.Shield,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(48.dp),
                                        )
                                        Spacer(Modifier.height(12.dp))
                                        Text("Private Vault Locked", style = MaterialTheme.typography.headlineSmall)
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = if (hasVaultPin) {
                                                "${lockedMedia.size} protected file${if (lockedMedia.size != 1) "s" else ""}. Unlock with your PIN or Biometrics."
                                            } else {
                                                "Create a 4-digit PIN to hide private videos and audio from the main library."
                                            },
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center,
                                        )
                                        Spacer(Modifier.height(18.dp))
                                        Button(
                                            onClick = onRequestVaultAuth,
                                            modifier = Modifier
                                                .height(48.dp)
                                                .testTag("vault_unlock_btn"),
                                        ) {
                                            Icon(Icons.Rounded.LockOpen, null, Modifier.size(18.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text(if (hasVaultPin) "Unlock Vault" else "Set Vault PIN")
                                        }
                                    }
                                }
                            }
                        } else if (lockedMedia.isEmpty()) {
                            item {
                                EmptyMusicCard(
                                    icon = { Icon(Icons.Rounded.LockOpen, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(40.dp)) },
                                    title = "Vault is Empty",
                                    subtitle = "Use the ⋮ menu on any video or track and choose \"Lock in Private Vault\" to move it here.",
                                )
                            }
                        } else {
                            item {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.End,
                                ) {
                                    OutlinedButton(onClick = onLockVault) {
                                        Icon(Icons.Rounded.Lock, null, Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Lock Vault")
                                    }
                                }
                            }
                            itemsIndexed(lockedMedia, key = { _, it -> it.uri }, contentType = { _, _ -> "vault_item" }) { idx, item ->
                                MusicSavedItemRow(
                                    item = item,
                                    removeIcon = Icons.Rounded.LockOpen,
                                    removeContentDescription = "Unlock from vault",
                                    onPlay = { onPlayQueue(lockedMedia, idx) },
                                    onRemove = { onUnlockMedia(item.uri) },
                                )
                            }
                        }
                    }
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
                onMergeAudio(chosen)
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

    if (showCreatePlaylistDialog) {
        CreatePlaylistDialog(
            onDismiss = { showCreatePlaylistDialog = false },
            onCreate = { name ->
                showCreatePlaylistDialog = false
                onCreatePlaylist(name)
            },
        )
    }
}

@Composable
private fun AudioGroupRow(
    group: AudioGroupSummary,
    fallbackIcon: ImageVector,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = fallbackIcon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(26.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Text(
            text = group.name,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun EmptyMusicCard(
    icon: @Composable () -> Unit,
    title: String,
    subtitle: String,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            icon()
            Spacer(Modifier.height(10.dp))
            Text(title, style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(4.dp))
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun MusicSavedItemRow(
    item: MediaItemData,
    onPlay: () -> Unit,
    onRemove: () -> Unit,
    removeIcon: ImageVector = Icons.Rounded.DeleteOutline,
    removeContentDescription: String? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onPlay)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MediaThumbnail(
            item = item,
            cornerRadius = 10.dp,
            showDurationBadge = true,
            modifier = Modifier.size(60.dp),
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = item.title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = onRemove) {
            Icon(
                removeIcon,
                contentDescription = removeContentDescription ?: stringResource(R.string.cd_delete),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
