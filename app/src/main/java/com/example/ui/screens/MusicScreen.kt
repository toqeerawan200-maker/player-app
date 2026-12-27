package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.MediaItemData
import com.example.player.RecompDiagnostics
import com.example.ui.LibraryUiState
import com.example.ui.components.AudioTrackRow
import com.example.ui.components.EmptyMediaState
import com.example.ui.components.FolderRow
import com.example.ui.components.PermissionGateCard

@Composable
fun MusicScreen(
    libraryState: LibraryUiState,
    currentItemUri: String?,
    isPlaying: Boolean,
    sleepTimerActive: Boolean,
    favoriteUris: Set<String>,
    bottomContentPadding: Dp,
    onRequestPermission: () -> Unit,
    onOpenFile: () -> Unit,
    onSearchChange: (String) -> Unit,
    onPlayQueue: (List<MediaItemData>, Int) -> Unit,
    onToggleFavorite: (MediaItemData) -> Unit,
    onAddToPlaylist: (MediaItemData) -> Unit,
    onAddToQueue: (MediaItemData) -> Unit,
    onLockToVault: (MediaItemData) -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    RecompDiagnostics.record("MusicScreen")
    var showFolders by rememberSaveable { mutableStateOf(false) }
    var activeFolderPath by rememberSaveable { mutableStateOf<String?>(null) }
    var showSearch by rememberSaveable { mutableStateOf(false) }

    if (activeFolderPath != null) {
        BackHandler { activeFolderPath = null }
    }

    val activeFolder = remember(libraryState.audioFolders, activeFolderPath) {
        libraryState.audioFolders.firstOrNull { it.path == activeFolderPath }
    }
    val displayedTracks = activeFolder?.items ?: libraryState.audioTracks

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (activeFolder != null) {
                IconButton(onClick = { activeFolderPath = null }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(activeFolder.name, style = MaterialTheme.typography.headlineSmall, maxLines = 1)
                    Text(
                        "${activeFolder.count} track${if (activeFolder.count != 1) "s" else ""}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Music", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "${libraryState.audioTracks.size} track${if (libraryState.audioTracks.size != 1) "s" else ""} • ${libraryState.normalAudioFolderCount} folder${if (libraryState.normalAudioFolderCount != 1) "s" else ""}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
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
            IconButton(
                onClick = onOpenFile,
                modifier = Modifier.testTag("music_open_file_btn"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.FolderOpen,
                    contentDescription = stringResource(R.string.cd_open_file),
                    tint = MaterialTheme.colorScheme.secondary,
                )
            }
            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier.testTag("music_open_settings_btn"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = "Open Settings",
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }

        AnimatedVisibility(visible = showSearch) {
            OutlinedTextField(
                value = libraryState.searchQuery,
                onValueChange = onSearchChange,
                singleLine = true,
                placeholder = { Text("Search songs, artists, folders…") },
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                trailingIcon = {
                    if (libraryState.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Rounded.Close, stringResource(R.string.cd_clear_search))
                        }
                    }
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
            )
        }

        if (libraryState.isScanning) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
            )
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
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = bottomContentPadding),
                ) {
                    if (activeFolder == null) {
                        // Segmented Tracks/Folders + Equalizer/Sleep Timer chips
                        item(key = "music_controls_row", contentType = "music_controls_row") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                SegmentedPillPair(
                                    leftLabel = "Tracks",
                                    rightLabel = "Folders",
                                    rightSelected = showFolders,
                                    onSelectLeft = { showFolders = false },
                                    onSelectRight = { showFolders = true },
                                )
                                Spacer(Modifier.weight(1f))
                                AssistChip(
                                    onClick = onOpenEqualizer,
                                    label = { Text("EQ") },
                                    leadingIcon = { Icon(Icons.Rounded.Equalizer, null, Modifier.size(18.dp)) },
                                    modifier = Modifier.testTag("music_eq_chip"),
                                )
                                IconButton(onClick = onOpenSleepTimer) {
                                    Icon(
                                        imageVector = Icons.Rounded.Bedtime,
                                        contentDescription = stringResource(R.string.action_sleep_timer),
                                        tint = if (sleepTimerActive) {
                                            MaterialTheme.colorScheme.secondary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                    )
                                }
                            }
                        }
                    }

                    if (showFolders && activeFolder == null) {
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
                    } else if (displayedTracks.isEmpty()) {
                        item(key = "music_empty_tracks", contentType = "empty_state") {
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
                        itemsIndexed(displayedTracks, key = { _, item -> item.uri }, contentType = { _, _ -> "audio_track_item" }) { idx, item ->
                            val isCurrent = currentItemUri == item.uri
                            AudioTrackRow(
                                item = item,
                                isCurrent = isCurrent,
                                isPlaying = isCurrent && isPlaying,
                                isFavorite = favoriteUris.contains(item.uri),
                                onPlay = { onPlayQueue(displayedTracks, idx) },
                                onToggleFavorite = { onToggleFavorite(item) },
                                onAddToPlaylist = { onAddToPlaylist(item) },
                                onAddToQueue = { onAddToQueue(item) },
                                onLockToVault = { onLockToVault(item) },
                            )
                        }
                    }
                }
            }
        }
    }
}
