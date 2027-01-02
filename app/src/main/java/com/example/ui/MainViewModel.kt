package com.example.ui

import android.content.Context
import android.media.AudioManager
import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.example.AppContainer
import com.example.BuildConfig
import com.example.VeloPlayApp
import com.example.data.local.PlaybackProgressEntity
import com.example.data.model.AppLogoOption
import com.example.data.model.AudioPlayerStyle
import com.example.data.model.DecoderMode
import com.example.data.model.EqualizerPreset
import com.example.data.model.EqualizerPresets
import com.example.data.model.EqualizerUiState
import com.example.data.model.HudStyle
import com.example.data.model.MediaFolder
import com.example.data.model.MediaItemData
import com.example.data.model.MediaKind
import com.example.data.model.MediaTagOverride
import com.example.data.model.PlaybackPreferences
import com.example.data.model.PlaylistSummary
import com.example.data.model.ReverbPreset
import com.example.data.model.SortOption
import com.example.data.model.SubtitleSettings
import com.example.data.model.ThemeMode
import com.example.data.model.VisualizerStyle
import com.example.player.AudioConversionResult
import com.example.player.DiagnosticsHelper
import com.example.player.DiagnosticsSnapshot
import com.example.player.PlaybackUiState
import com.example.player.VideoToAudioConverter
import com.example.player.VisualizerFrame
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import com.example.data.model.AccentColor
import com.example.data.model.AppLanguage
import com.example.data.model.FontSizeScale
import com.example.data.model.HdrMode
import com.example.data.model.WallpaperColorTint
import com.example.data.model.WallpaperPattern
import com.example.data.repository.HiddenMediaScanner
import com.example.data.local.PlaybackHistoryEntity
import com.example.data.local.RecycleBinEntity
import com.example.data.local.StreamHistoryEntity
import com.example.player.DuplicateFinder
import com.example.player.DuplicateGroup
import com.example.player.M3uPlaylistHelper
import com.example.player.PlaybackPositionState
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class AppTab {
    VIDEOS,
    MUSIC,
    SETTINGS,
}

enum class MusicTopTab(val label: String) {
    SONGS("Songs"),
    ALBUMS("Albums"),
    ARTISTS("Artists"),
    FOLDERS("Folders"),
    PLAYLISTS("Playlists"),
    RECENT("Recent"),
    FAVOURITES("Favourites"),
}

@Immutable
data class AudioGroupSummary(
    val key: String,
    val name: String,
    val subtitle: String,
    val items: List<MediaItemData>,
) {
    val count: Int get() = items.size
    val previewUri: String? get() = items.firstOrNull()?.uri
    val previewArtUri: String? get() = items.firstOrNull { !it.albumArtUri.isNullOrBlank() }?.albumArtUri
}

@Immutable
data class RootPlaybackSlice(
    val currentItem: MediaItemData? = null,
    val isPlaying: Boolean = false,
    val isAudioOnlyMode: Boolean = false,
    val isVideoSurfaceOpen: Boolean = false,
    val isFloatingPopupOpen: Boolean = false,
    val isAudioSheetOpen: Boolean = false,
    val errorMessage: String? = null,
) {
    val hasActiveMedia: Boolean get() = currentItem != null
}

@Immutable
data class RootChromePrefs(
    val showTabLabels: Boolean = true,
    val customVolumeHudEnabled: Boolean = true,
    val shakeToSkipEnabled: Boolean = false,
    val appThemeId: String = "OTTOMAN_ROYAL",
    val autoIslamicThemeEnabled: Boolean = false,
    val dismissedIslamicSuggestionKey: String = "",
)

@Immutable
data class LibraryUiState(
    val videos: List<MediaItemData> = emptyList(),
    val videoFolders: List<MediaFolder> = emptyList(),
    val normalVideoFolderCount: Int = 0,
    val audioTracks: List<MediaItemData> = emptyList(),
    val audioFolders: List<MediaFolder> = emptyList(),
    val audioAlbums: List<AudioGroupSummary> = emptyList(),
    val audioArtists: List<AudioGroupSummary> = emptyList(),
    val normalAudioFolderCount: Int = 0,
    val continueWatching: List<MediaItemData> = emptyList(),
    val recentlyPlayed: List<MediaItemData> = emptyList(),
    val videoProgressFractions: Map<String, Float> = emptyMap(),
    val isScanning: Boolean = false,
    val scanCount: Int = 0,
    val hasMediaPermission: Boolean = false,
    val searchQuery: String = "",
    val sortOption: SortOption = SortOption.DATE_DESC,
    val isVideoGrid: Boolean = false,
)

@Immutable
data class CustomVolumeHudState(
    val visible: Boolean = false,
    val systemVolume: Int = 0,
    val maxSystemVolume: Int = 15,
    val isMuted: Boolean = false,
)

sealed interface ConversionUiState {
    data object Idle : ConversionUiState
    data class Converting(val sourceTitle: String, val progress: Float) : ConversionUiState
    data class Success(val sourceTitle: String, val result: AudioConversionResult) : ConversionUiState
    data class Error(val sourceTitle: String, val message: String) : ConversionUiState
}

sealed interface SelfTestState {
    data object Idle : SelfTestState
    data class Running(val trackTitle: String) : SelfTestState
    data class Success(val message: String) : SelfTestState
    data class Error(val message: String) : SelfTestState
}

@OptIn(kotlinx.coroutines.FlowPreview::class)
class MainViewModel(private val container: AppContainer) : ViewModel() {

    private val repo = container.libraryRepository
    val playerController = container.playerController

    private val _selectedTab = MutableStateFlow(AppTab.VIDEOS)
    val selectedTab: StateFlow<AppTab> = _selectedTab.asStateFlow()

    private val _selectedMusicTab = MutableStateFlow(MusicTopTab.SONGS)
    val selectedMusicTab: StateFlow<MusicTopTab> = _selectedMusicTab.asStateFlow()

    private val _rawVideos = MutableStateFlow<List<MediaItemData>>(emptyList())
    private val _rawAudio = MutableStateFlow<List<MediaItemData>>(emptyList())
    private val _hiddenVideos = MutableStateFlow<List<MediaItemData>>(emptyList())
    private val _hiddenAudio = MutableStateFlow<List<MediaItemData>>(emptyList())
    private val _isScanning = MutableStateFlow(false)
    private val _hasPermission = MutableStateFlow(false)
    private val _searchQuery = MutableStateFlow("")
    private val _sortOption = MutableStateFlow(SortOption.DATE_DESC)
    private val _isVideoGrid = MutableStateFlow(false)

    private val _isVaultUnlocked = MutableStateFlow(false)
    val isVaultUnlocked: StateFlow<Boolean> = _isVaultUnlocked.asStateFlow()

    private val _volumeHudState = MutableStateFlow(CustomVolumeHudState())
    val volumeHudState: StateFlow<CustomVolumeHudState> = _volumeHudState.asStateFlow()
    private var volumeHudHideJob: Job? = null
    private var preMuteSystemVolume: Int = 1

    val playbackState: StateFlow<PlaybackUiState> = playerController.uiState
    val positionState: StateFlow<PlaybackPositionState> = playerController.positionState

    // Slow stable slice collected by VeloPlayRoot so fast playback/position changes never recompose the root tree
    val rootPlaybackSlice: StateFlow<RootPlaybackSlice> = playbackState
        .map { state ->
            RootPlaybackSlice(
                currentItem = state.currentItem,
                isPlaying = state.isPlaying,
                isAudioOnlyMode = state.isAudioOnlyMode,
                isVideoSurfaceOpen = state.isVideoSurfaceOpen,
                isFloatingPopupOpen = state.isFloatingPopupOpen,
                isAudioSheetOpen = state.isAudioSheetOpen,
                errorMessage = state.errorMessage,
            )
        }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), RootPlaybackSlice())

    val themeMode: StateFlow<ThemeMode> = repo.themeMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ThemeMode.DARK)

    val subtitleDefaults: StateFlow<SubtitleSettings> = repo.subtitleSettings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SubtitleSettings())

    val resumeEnabled: StateFlow<Boolean> = repo.resumeEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val defaultSpeed: StateFlow<Float> = repo.defaultSpeed
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 1.0f)

    val doubleTapSeekSec: StateFlow<Int> = repo.doubleTapSeekSec
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 10)

    val longPressSpeed: StateFlow<Float> = repo.longPressSpeed
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 2.0f)

    val useTextureView: StateFlow<Boolean> = repo.useTextureView
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val audioPlayerStyle: StateFlow<AudioPlayerStyle> = repo.audioPlayerStyle
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AudioPlayerStyle.ALBUM_ART_CARD)

    val visualizerEnabled: StateFlow<Boolean> = repo.visualizerEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val visualizerStyle: StateFlow<VisualizerStyle> = repo.visualizerStyle
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), VisualizerStyle.RADIAL)

    val visualizerSensitivity: StateFlow<Float> = repo.visualizerSensitivity
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 1.15f)

    val playbackPreferences: StateFlow<PlaybackPreferences> = repo.playbackPreferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PlaybackPreferences())

    val rootChromePrefs: StateFlow<RootChromePrefs> = playbackPreferences
        .map { prefs ->
            RootChromePrefs(
                showTabLabels = prefs.showTabLabels,
                customVolumeHudEnabled = prefs.customVolumeHudEnabled,
                shakeToSkipEnabled = prefs.shakeToSkipEnabled,
                appThemeId = prefs.appThemeId,
                autoIslamicThemeEnabled = prefs.autoIslamicThemeEnabled,
                dismissedIslamicSuggestionKey = prefs.dismissedIslamicSuggestionKey,
            )
        }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), RootChromePrefs())

    val visualizerFrames: StateFlow<VisualizerFrame> = playerController.visualizerFrames

    val hasAppLockPin: StateFlow<Boolean> = repo.hasAppLockPin
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val appLockBiometricEnabled: StateFlow<Boolean> = repo.appLockBiometricEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    private val _isAppLocked = MutableStateFlow(false)
    val isAppLocked: StateFlow<Boolean> = _isAppLocked.asStateFlow()

    val hasVaultPin: StateFlow<Boolean> = repo.hasVaultPin
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val vaultBiometricEnabled: StateFlow<Boolean> = repo.vaultBiometricEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val vaultFlagSecureEnabled: StateFlow<Boolean> = repo.vaultFlagSecureEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val vaultAutoLockSeconds: StateFlow<Int> = repo.vaultAutoLockSeconds
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val vaultFirstNoticeDismissed: StateFlow<Boolean> = repo.vaultFirstNoticeDismissed
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val vaultStorage: com.example.vault.VaultStorageManager
        get() = container.vaultStorage

    val vaultIndex: StateFlow<com.example.vault.VaultIndex> = container.vaultStorage.indexFlow
    val vaultProgress: StateFlow<com.example.vault.VaultProgressState> = container.vaultStorage.progressFlow

    @Volatile
    var isPickingVaultFiles: Boolean = false
    private var vaultBackgroundedAtMs: Long = 0L
    private var lastExternalVaultDocLaunchMs: Long = 0L

    val safeModeEnabled: StateFlow<Boolean> = repo.safeModeEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    private val _liveEqualizerState = MutableStateFlow(EqualizerUiState())
    val equalizerState: StateFlow<EqualizerUiState> = combine(
        _liveEqualizerState,
        container.audioFxEngine.effectSupportFlow,
    ) { eq, sup ->
        eq.copy(
            hardwareSupported = sup.equalizer,
            bassBoostSupported = sup.bassBoost,
            virtualizerSupported = sup.virtualizer,
            loudnessSupported = sup.loudnessEnhancer,
            // Reverb runs via Media3 BoostAudioProcessor Schroeder DSP so it is supported on all devices.
            reverbSupported = true,
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, EqualizerUiState())
    val customEqPresets: StateFlow<List<com.example.data.model.CustomEqPreset>> = repo.customEqPresets
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val perMediaEqMemory: StateFlow<Map<String, String>> = repo.perMediaEqMemory
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())
    val volumeBoostPercentFlow: StateFlow<Int> = _liveEqualizerState
        .map { it.volumeBoostPercent }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 100)
    private val eqAudioApplyFlow = MutableSharedFlow<EqualizerUiState>(
        replay = 0,
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    private var eqPersistJob: Job? = null
    @Volatile
    private var lastLocalEqMutationMs: Long = 0L
    @Volatile
    private var eqBypassActive: Boolean = false
    private var lastAppliedEqMediaKey: String? = null

    private val _scanCount = MutableStateFlow(0)
    private val _thumbnailCacheBytes = MutableStateFlow(0L)
    val thumbnailCacheBytes: StateFlow<Long> = _thumbnailCacheBytes.asStateFlow()

    private val _conversionState = MutableStateFlow<ConversionUiState>(ConversionUiState.Idle)
    val conversionState: StateFlow<ConversionUiState> = _conversionState.asStateFlow()
    private var conversionJob: Job? = null

    private val _selfTestState = MutableStateFlow<SelfTestState>(SelfTestState.Idle)
    val selfTestState: StateFlow<SelfTestState> = _selfTestState.asStateFlow()
    private var selfTestJob: Job? = null
    private var scanJob: Job? = null

    val favorites: StateFlow<List<MediaItemData>> = repo.favorites
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favoriteUris: StateFlow<Set<String>> = repo.favoriteUris
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    val lockedMedia: StateFlow<List<MediaItemData>> = repo.lockedMedia
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val lockedUris: StateFlow<Set<String>> = repo.lockedUris
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    val mediaTagsMap: StateFlow<Map<String, MediaTagOverride>> = repo.mediaTagsMap
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val playlists: StateFlow<List<PlaylistSummary>> = repo.playlistSummaries
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val progressMap: StateFlow<Map<String, PlaybackProgressEntity>> = repo.progressMap
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    // Run filtering, vault hiding, tag overrides, sorting, folder grouping & Continue Watching off the main thread.
    // Hidden media is strictly isolated to Folders view (only when Show hidden files & folders is ON)
    // and never appears in main Tracks/Videos, search results, Recents, Continue Watching, or library counts.
    val libraryState: StateFlow<LibraryUiState> = combine(
        combine(
            combine(_rawVideos, _rawAudio, _hiddenVideos, _hiddenAudio) { v, a, hv, ha ->
                MediaSplit(v, a, hv, ha)
            },
            _isScanning,
            _hasPermission,
            _scanCount,
            playbackPreferences.map { it.showHiddenFiles }.distinctUntilChanged(),
        ) { split, scanning, perm, count, showHidden ->
            RawMediaSnapshot(split.videos, split.audio, split.hiddenVideos, split.hiddenAudio, scanning, perm, count, showHidden)
        },
        combine(_searchQuery, _sortOption, _isVideoGrid) { q, s, g -> Triple(q, s, g) },
        combine(
            lockedUris,
            repo.recycleBinItems.map { list -> list.mapTo(HashSet<String>()) { it.uri } }.distinctUntilChanged(),
        ) { locked, recycled -> locked + recycled },
        mediaTagsMap,
        progressMap,
    ) { snapshot, (query, sort, isGrid), hiddenOrVaultUris, tags, progress ->
        val visibleVideos = snapshot.videos
            .filterNot { it.isHidden || hiddenOrVaultUris.contains(it.uri) }
            .map { item -> tags[item.uri]?.let { t -> item.copy(title = t.title.ifBlank { item.title }, artistOrFolder = t.artist.ifBlank { item.artistOrFolder }) } ?: item }
        val visibleAudio = snapshot.audio
            .filterNot { it.isHidden || hiddenOrVaultUris.contains(it.uri) }
            .map { item ->
                tags[item.uri]?.let { t ->
                    item.copy(
                        title = t.title.ifBlank { item.title },
                        artistOrFolder = t.artist.ifBlank { item.artistOrFolder },
                        albumName = t.album.ifBlank { item.albumName },
                    )
                } ?: item
            }

        val filteredVideos = applyFilterAndSort(visibleVideos, query, sort)
        val filteredAudio = applyFilterAndSort(visibleAudio, query, sort)

        val audioAlbums = filteredAudio
            .groupBy { it.albumName.trim().ifBlank { "Unknown Album" } }
            .map { (album, list) ->
                val leadArtist = list.firstOrNull()?.artistOrFolder?.takeIf { it.isNotBlank() } ?: "Unknown Artist"
                AudioGroupSummary(
                    key = "album_$album",
                    name = album,
                    subtitle = "$leadArtist • ${list.size} song${if (list.size != 1) "s" else ""}",
                    items = list,
                )
            }
            .sortedBy { it.name.lowercase() }

        val audioArtists = filteredAudio
            .groupBy { it.artistOrFolder.trim().ifBlank { "Unknown Artist" } }
            .map { (artist, list) ->
                val albumCount = list.map { it.albumName.trim().ifBlank { "Unknown Album" } }.distinct().size
                AudioGroupSummary(
                    key = "artist_$artist",
                    name = artist,
                    subtitle = "$albumCount album${if (albumCount != 1) "s" else ""} • ${list.size} song${if (list.size != 1) "s" else ""}",
                    items = list,
                )
            }
            .sortedBy { it.name.lowercase() }

        val normalVideoFolders = repo.scanner.groupByFolder(visibleVideos, MediaKind.VIDEO)
        val normalAudioFolders = repo.scanner.groupByFolder(visibleAudio, MediaKind.AUDIO)

        val videoFolders = if (snapshot.showHidden) {
            val hiddenVis = snapshot.hiddenVideos
                .filterNot { hiddenOrVaultUris.contains(it.uri) }
                .map { item ->
                    val tagged = tags[item.uri]?.let { t -> item.copy(title = t.title.ifBlank { item.title }, artistOrFolder = t.artist.ifBlank { item.artistOrFolder }) } ?: item
                    tagged.copy(isHidden = true)
                }
            val hiddenFolders = repo.scanner.groupByFolder(hiddenVis, MediaKind.VIDEO)
                .map { it.copy(containsHidden = true) }
            (normalVideoFolders + hiddenFolders).sortedBy { it.name.lowercase() }
        } else {
            normalVideoFolders
        }

        val audioFolders = if (snapshot.showHidden) {
            val hiddenVis = snapshot.hiddenAudio
                .filterNot { hiddenOrVaultUris.contains(it.uri) }
                .map { item ->
                    val tagged = tags[item.uri]?.let { t -> item.copy(title = t.title.ifBlank { item.title }, artistOrFolder = t.artist.ifBlank { item.artistOrFolder }) } ?: item
                    tagged.copy(isHidden = true)
                }
            val hiddenFolders = repo.scanner.groupByFolder(hiddenVis, MediaKind.AUDIO)
                .map { it.copy(containsHidden = true) }
            (normalAudioFolders + hiddenFolders).sortedBy { it.name.lowercase() }
        } else {
            normalAudioFolders
        }

        val videoByUri = visibleVideos.associateBy { it.uri }
        val audioByUri = visibleAudio.associateBy { it.uri }
        val sortedProgress = progress.values.sortedByDescending { it.updatedAt }
        val continueWatching = sortedProgress
            .mapNotNull { prog ->
                val v = videoByUri[prog.uri] ?: return@mapNotNull null
                if (prog.durationMs > 0L && prog.positionMs in (prog.durationMs * 0.03).toLong()..(prog.durationMs * 0.95).toLong()) v
                else null
            }
            .take(15)
        val recentlyPlayed = sortedProgress
            .mapNotNull { prog -> videoByUri[prog.uri] ?: audioByUri[prog.uri] }
            .take(20)

        val progressFractions = HashMap<String, Float>(progress.size)
        for ((uri, prog) in progress) {
            if (prog.durationMs > 0L) {
                progressFractions[uri] = (prog.positionMs.toFloat() / prog.durationMs.toFloat()).coerceIn(0f, 1f)
            }
        }

        LibraryUiState(
            videos = filteredVideos,
            videoFolders = videoFolders,
            normalVideoFolderCount = normalVideoFolders.size,
            audioTracks = filteredAudio,
            audioFolders = audioFolders,
            audioAlbums = audioAlbums,
            audioArtists = audioArtists,
            normalAudioFolderCount = normalAudioFolders.size,
            continueWatching = continueWatching,
            recentlyPlayed = recentlyPlayed,
            videoProgressFractions = progressFractions,
            isScanning = snapshot.isScanning,
            scanCount = snapshot.scanCount,
            hasMediaPermission = snapshot.hasPermission,
            searchQuery = query,
            sortOption = sort,
            isVideoGrid = isGrid,
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), LibraryUiState())

    @Volatile
    var isRequestingPermission: Boolean = false

    @Volatile
    var hasShownSplash: Boolean = false

    private val _pendingPlaylistItem = MutableStateFlow<MediaItemData?>(null)
    val pendingPlaylistItem: StateFlow<MediaItemData?> = _pendingPlaylistItem.asStateFlow()

    private val _pendingPlaylistItems = MutableStateFlow<List<MediaItemData>>(emptyList())
    val pendingPlaylistItems: StateFlow<List<MediaItemData>> = _pendingPlaylistItems.asStateFlow()

    val recycleBinItems: StateFlow<List<RecycleBinEntity>> = repo.recycleBinItems
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val playbackHistory: StateFlow<List<PlaybackHistoryEntity>> = repo.playbackHistory
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val streamHistory: StateFlow<List<StreamHistoryEntity>> = repo.streamHistory
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _duplicateGroups = MutableStateFlow<List<DuplicateGroup>>(emptyList())
    val duplicateGroups: StateFlow<List<DuplicateGroup>> = _duplicateGroups.asStateFlow()

    init {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val appLockOn = repo.playbackPreferences.first().appLockEnabled
                val pinExists = repo.hasAppLockPin.first()
                if (appLockOn && pinExists) {
                    _isAppLocked.value = true
                }
            }
        }
        playerController.onPlaybackItemStarted = { item ->
            viewModelScope.launch(Dispatchers.IO) {
                if (repo.playbackPreferences.first().historyEnabled) {
                    runCatching { repo.recordHistory(item) }
                }
            }
        }
        playerController.onLookupSavedSpeed = { uri ->
            runCatching { repo.getVideoTrackPrefs(uri)?.speed }.getOrNull()
        }
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { repo.purgeExpiredRecycleBin() }
            runCatching {
                val crashTs = VeloPlayApp.lastCrashTimestampMs(container.appContext)
                val lastGoodTs = repo.getLastSuccessfulPlaybackMs()
                if (crashTs > 0L && crashTs > lastGoodTs) {
                    applySafeModeEnabled()
                }
            }
        }
        viewModelScope.launch {
            repo.visualizerEnabled.collect { enabled ->
                container.audioFxEngine.setVisualizerEnabled(enabled)
            }
        }
        viewModelScope.launch {
            repo.equalizerState.collect { persisted ->
                // Ignore stale disk emissions right after a user drag/tap so sliders stay instant
                if (System.currentTimeMillis() - lastLocalEqMutationMs > 600L) {
                    _liveEqualizerState.value = persisted
                    container.audioFxEngine.applyState(persisted)
                }
            }
        }
        viewModelScope.launch(Dispatchers.Default) {
            eqAudioApplyFlow
                .debounce(30L)
                .collect { state ->
                    if (!eqBypassActive) {
                        runCatching { container.audioFxEngine.applyState(state) }
                    }
                }
        }
        viewModelScope.launch {
            playbackState
                .map { it.currentItem }
                .distinctUntilChanged { old, new -> old?.uri == new?.uri }
                .collect { item ->
                    val currentEq = _liveEqualizerState.value
                    if (!currentEq.perMediaMemoryEnabled || item == null) return@collect
                    val songKey = "s:${item.uri}"
                    val folderKey = if (item.folderPath.isNotBlank()) "f:${item.folderPath}" else null
                    val key = if (perMediaEqMemory.value.containsKey(songKey)) songKey else folderKey
                    if (key == null || key == lastAppliedEqMediaKey) return@collect
                    val saved = perMediaEqMemory.value[key] ?: return@collect
                    lastAppliedEqMediaKey = key
                    val preset = EqualizerPresets.All.firstOrNull { it.name == saved }
                    if (preset != null) {
                        val next = currentEq.copy(
                            enabled = true,
                            presetName = preset.name,
                            bandLevelsDb = preset.levelsDb,
                            bassBoost = preset.bassBoost,
                            virtualizer = preset.virtualizer,
                            preampDb = preset.preampDb,
                            reverbPreset = preset.reverbPreset,
                        )
                        _liveEqualizerState.value = next
                        eqAudioApplyFlow.tryEmit(next)
                    } else {
                        val customBands = saved.split(",").mapNotNull { it.toFloatOrNull() }
                        if (customBands.size == EqualizerPresets.BandCount) {
                            val next = currentEq.copy(enabled = true, presetName = "Memory", bandLevelsDb = customBands)
                            _liveEqualizerState.value = next
                            eqAudioApplyFlow.tryEmit(next)
                        }
                    }
                }
        }
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { repo.migrateLegacyGreenDefaultIfNeeded() }
            _thumbnailCacheBytes.value = VeloPlayApp.getThumbnailCacheBytes(container.appContext)
        }
        viewModelScope.launch {
            repo.playbackPreferences.collect { prefs ->
                container.audioFxEngine.setReplayGainEnabled(prefs.replayGainEnabled)
                VeloPlayApp.setSlowMainThreadLoggingEnabled(prefs.slowMainThreadLogEnabled)
            }
        }
    }

    fun selectTab(tab: AppTab) {
        _selectedTab.value = tab
    }

    fun selectMusicTab(tab: MusicTopTab) {
        _selectedMusicTab.value = tab
    }

    private val _isVaultScreenOpen = MutableStateFlow(false)
    val isVaultScreenOpen: StateFlow<Boolean> = _isVaultScreenOpen.asStateFlow()

    val vaultLastError: StateFlow<String?> = container.vaultStorage.lastError

    fun openVaultScreen() {
        _isVaultScreenOpen.value = true
        ensureVaultLoaded()
    }

    fun closeVaultScreen() {
        _isVaultScreenOpen.value = false
        _isVaultUnlocked.value = false
        viewModelScope.launch(Dispatchers.IO) {
            container.vaultStorage.cleanTempDecryptedFiles()
        }
    }

    fun retryLoadVault() {
        container.vaultStorage.clearError()
        viewModelScope.launch {
            container.vaultStorage.ensureLoaded(forceRetry = true)
        }
    }

    fun onPermissionStatusChanged(granted: Boolean) {
        isRequestingPermission = false
        _hasPermission.value = granted
        if (granted && _rawVideos.value.isEmpty() && _rawAudio.value.isEmpty()) {
            scanMedia()
        }
    }

    fun scanMedia(forceIncludeHiddenOverride: Boolean? = null) {
        if (forceIncludeHiddenOverride == null && _isScanning.value) return
        scanJob?.cancel()
        val includeHidden = forceIncludeHiddenOverride ?: playbackPreferences.value.showHiddenFiles
        val safTrees = playbackPreferences.value.safTreeUris
        scanJob = viewModelScope.launch {
            _isScanning.value = true
            _scanCount.value = 0
            try {
                val videoMap = LinkedHashMap<String, MediaItemData>(256)
                val audioMap = LinkedHashMap<String, MediaItemData>(256)
                val hiddenVideoMap = LinkedHashMap<String, MediaItemData>(64)
                val hiddenAudioMap = LinkedHashMap<String, MediaItemData>(64)
                val lock = Any()
                if (forceIncludeHiddenOverride != null) {
                    _rawVideos.value = emptyList()
                    _rawAudio.value = emptyList()
                    _hiddenVideos.value = emptyList()
                    _hiddenAudio.value = emptyList()
                }
                if (!includeHidden) {
                    _hiddenVideos.value = emptyList()
                    _hiddenAudio.value = emptyList()
                }
                val seenVideoSigs = HashSet<String>()
                val seenAudioSigs = HashSet<String>()
                fun emitVideos(chunk: List<MediaItemData>, forceHidden: Boolean = false) {
                    synchronized(lock) {
                        var normalChanged = false
                        var hiddenChanged = false
                        for (item in chunk) {
                            val key = HiddenMediaScanner.normalizedDedupKey(item)
                            val sig = HiddenMediaScanner.contentSignatureKey(item)
                            if (forceHidden || item.isHidden) {
                                if (includeHidden && !hiddenVideoMap.containsKey(key) && (sig == null || seenVideoSigs.add(sig))) {
                                    hiddenVideoMap[key] = item.copy(isHidden = true)
                                    hiddenChanged = true
                                }
                            } else if (!videoMap.containsKey(key) && (sig == null || seenVideoSigs.add(sig))) {
                                videoMap[key] = item
                                normalChanged = true
                            }
                        }
                        if (normalChanged) _rawVideos.value = videoMap.values.toList()
                        if (hiddenChanged) _hiddenVideos.value = hiddenVideoMap.values.toList()
                        _scanCount.value = videoMap.size + audioMap.size
                    }
                }
                fun emitAudio(chunk: List<MediaItemData>, forceHidden: Boolean = false) {
                    synchronized(lock) {
                        var normalChanged = false
                        var hiddenChanged = false
                        for (item in chunk) {
                            val key = HiddenMediaScanner.normalizedDedupKey(item)
                            val sig = HiddenMediaScanner.contentSignatureKey(item)
                            if (forceHidden || item.isHidden) {
                                if (includeHidden && !hiddenAudioMap.containsKey(key) && (sig == null || seenAudioSigs.add(sig))) {
                                    hiddenAudioMap[key] = item.copy(isHidden = true)
                                    hiddenChanged = true
                                }
                            } else if (!audioMap.containsKey(key) && (sig == null || seenAudioSigs.add(sig))) {
                                audioMap[key] = item
                                normalChanged = true
                            }
                        }
                        if (normalChanged) _rawAudio.value = audioMap.values.toList()
                        if (hiddenChanged) _hiddenAudio.value = hiddenAudioMap.values.toList()
                        _scanCount.value = videoMap.size + audioMap.size
                    }
                }

                val videosJob = async(Dispatchers.IO) {
                    runCatching {
                        repo.scanner.scanVideosChunked(batchSize = 50, includeHiddenFiles = includeHidden) { chunk ->
                            emitVideos(chunk)
                        }
                    }.onFailure { err -> if (err is CancellationException) throw err }
                }
                val audioJob = async(Dispatchers.IO) {
                    runCatching {
                        repo.scanner.scanAudioChunked(batchSize = 50, includeHiddenFiles = includeHidden) { chunk ->
                            emitAudio(chunk)
                        }
                    }.onFailure { err -> if (err is CancellationException) throw err }
                }
                videosJob.await()
                audioJob.await()

                // Option A: All Files Access hidden folder scan (.nomedia & dot-folders)
                if (includeHidden) {
                    runCatching {
                        HiddenMediaScanner.scanAllFilesHiddenChunked(
                            context = container.appContext,
                            onVideoChunk = { emitVideos(it, forceHidden = true) },
                            onAudioChunk = { emitAudio(it, forceHidden = true) },
                        )
                    }.onFailure { err -> if (err is CancellationException) throw err }
                }

                // Option B: User-selected SAF folders (kept for backward compatibility)
                if (safTrees.isNotEmpty()) {
                    runCatching {
                        HiddenMediaScanner.scanSafTreesChunked(
                            context = container.appContext,
                            treeUris = safTrees,
                            onVideoChunk = { emitVideos(it) },
                            onAudioChunk = { emitAudio(it) },
                        )
                    }.onFailure { err -> if (err is CancellationException) throw err }
                }
            } catch (ce: CancellationException) {
                throw ce
            } finally {
                _isScanning.value = false
            }
        }
    }

    fun cancelScan() {
        scanJob?.cancel()
        scanJob = null
        _isScanning.value = false
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun updateSortOption(option: SortOption) {
        _sortOption.value = option
    }

    fun toggleVideoLayout() {
        _isVideoGrid.update { !it }
    }

    fun openExternalUri(uri: Uri, forceKind: MediaKind? = null) {
        viewModelScope.launch {
            val item = withContext(Dispatchers.IO) {
                repo.scanner.buildExternalMediaItem(uri, forceKind)
            }
            playerController.playSingle(item)
        }
    }

    fun openSubtitleUri(uri: Uri) {
        viewModelScope.launch {
            val displayName = withContext(Dispatchers.IO) {
                repo.scanner.resolveDocumentDisplayName(uri)
            }
            playerController.attachExternalSubtitle(uri, displayName)
        }
    }

    fun openStreamUrl(rawUrl: String) {
        val clean = rawUrl.trim()
        if (clean.isBlank()) return
        val uri = Uri.parse(clean)
        val lower = clean.lowercase()
        val kind = if (lower.endsWith(".mp3") || lower.endsWith(".m4a") || lower.endsWith(".aac") ||
            lower.endsWith(".flac") || lower.endsWith(".ogg") || lower.endsWith(".wav")
        ) {
            MediaKind.AUDIO
        } else {
            MediaKind.VIDEO
        }
        val title = uri.lastPathSegment?.substringBeforeLast('.')?.takeIf { it.isNotBlank() } ?: "Live Stream"
        val item = MediaItemData(
            id = clean.hashCode().toLong(),
            uri = clean,
            title = title,
            artistOrFolder = uri.host ?: "Network Stream",
            folderName = "Streams",
            folderPath = "network",
            mimeType = if (lower.endsWith(".m3u8")) "application/x-mpegURL" else if (kind == MediaKind.VIDEO) "video/*" else "audio/*",
            kind = kind,
            durationMs = 0L,
            sizeBytes = 0L,
            dateAddedSec = System.currentTimeMillis() / 1000L,
            isExternal = true,
        )
        playerController.playSingle(item)
    }

    fun toggleFavorite(item: MediaItemData) {
        val currentlyFav = favoriteUris.value.contains(item.uri)
        viewModelScope.launch {
            repo.toggleFavorite(item, currentlyFav)
        }
    }

    fun lockMedia(item: MediaItemData) {
        viewModelScope.launch {
            repo.lockMedia(item)
        }
    }

    fun lockMultipleMedia(items: List<MediaItemData>) {
        if (items.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            items.forEach { repo.lockMedia(it) }
        }
    }

    fun unlockMedia(uri: String) {
        viewModelScope.launch {
            repo.unlockMedia(uri)
        }
    }

    fun saveMediaTag(tag: MediaTagOverride) {
        viewModelScope.launch {
            repo.saveMediaTag(tag)
            playerController.applyTagOverrideToCurrent(tag.uri, tag.title, tag.artist)
        }
    }

    fun setVaultUnlocked(unlocked: Boolean) {
        _isVaultUnlocked.value = unlocked
        if (!unlocked) {
            _isVaultScreenOpen.value = false
            viewModelScope.launch(Dispatchers.IO) {
                container.vaultStorage.cleanTempDecryptedFiles()
            }
        }
    }

    suspend fun setVaultPin(pin: String) {
        repo.setVaultPin(pin)
        _isVaultUnlocked.value = true
    }

    suspend fun verifyVaultPin(pin: String): Boolean {
        val ok = repo.verifyVaultPin(pin)
        if (ok) _isVaultUnlocked.value = true
        return ok
    }

    fun clearVaultPin() {
        viewModelScope.launch {
            repo.clearVaultPin()
            _isVaultUnlocked.value = false
        }
    }

    fun setVaultBiometricEnabled(enabled: Boolean) {
        viewModelScope.launch { repo.setVaultBiometricEnabled(enabled) }
    }

    fun setVaultFlagSecureEnabled(enabled: Boolean) {
        viewModelScope.launch { repo.setVaultFlagSecureEnabled(enabled) }
    }

    fun setVaultAutoLockSeconds(seconds: Int) {
        viewModelScope.launch { repo.setVaultAutoLockSeconds(seconds) }
    }

    fun dismissVaultFirstNotice() {
        viewModelScope.launch { repo.setVaultFirstNoticeDismissed(true) }
    }

    suspend fun getVaultLockoutRemainingMs(): Long = repo.getVaultLockoutRemainingMs()

    fun ensureVaultLoaded() {
        viewModelScope.launch {
            container.vaultStorage.ensureLoaded()
        }
    }

    fun unlockApp() {
        _isAppLocked.value = false
    }

    suspend fun setAppLockPin(pin: String) {
        repo.setAppLockPin(pin)
    }

    suspend fun verifyAppLockPin(pin: String): Boolean {
        val ok = repo.verifyAppLockPin(pin)
        if (ok) _isAppLocked.value = false
        return ok
    }

    suspend fun getAppLockLockoutRemainingMs(): Long = repo.getAppLockLockoutRemainingMs()

    fun setAppLockEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repo.setAppLockEnabled(enabled)
            if (!enabled) _isAppLocked.value = false
        }
    }

    fun setAppLockBiometricEnabled(enabled: Boolean) {
        viewModelScope.launch { repo.setAppLockBiometricEnabled(enabled) }
    }

    fun clearAppLockPin() {
        viewModelScope.launch {
            repo.clearAppLockPin()
            _isAppLocked.value = false
        }
    }

    fun setAppFlagSecureEnabled(enabled: Boolean) {
        viewModelScope.launch { repo.setAppFlagSecureEnabled(enabled) }
    }

    fun setHistoryEnabled(enabled: Boolean) {
        viewModelScope.launch { repo.setHistoryEnabled(enabled) }
    }

    fun onAppBackgrounded() {
        vaultBackgroundedAtMs = System.currentTimeMillis()
    }

    fun onAppForegrounded() {
        if (isPickingVaultFiles || isRequestingPermission) return
        val bgAt = vaultBackgroundedAtMs
        if (bgAt > 0L) {
            viewModelScope.launch(Dispatchers.IO) {
                val appLockOn = runCatching { repo.playbackPreferences.first().appLockEnabled }.getOrDefault(false)
                val pinExists = runCatching { repo.hasAppLockPin.first() }.getOrDefault(false)
                if (appLockOn && pinExists) {
                    _isAppLocked.value = true
                }
            }
        }
        if (bgAt > 0L && _isVaultUnlocked.value) {
            val timeoutMs = vaultAutoLockSeconds.value.coerceAtLeast(0) * 1000L
            val elapsed = System.currentTimeMillis() - bgAt
            if (elapsed >= timeoutMs) {
                _isVaultUnlocked.value = false
            }
        }
        vaultBackgroundedAtMs = 0L
        // Scrub temporary decrypted documents when returning from external viewers
        if (lastExternalVaultDocLaunchMs > 0L && (System.currentTimeMillis() - lastExternalVaultDocLaunchMs) > 2500L) {
            lastExternalVaultDocLaunchMs = 0L
            viewModelScope.launch(Dispatchers.IO) {
                container.vaultStorage.cleanTempDecryptedFiles()
            }
        }
    }

    fun markVaultExternalDocLaunched() {
        lastExternalVaultDocLaunchMs = System.currentTimeMillis()
    }

    fun playVaultMedia(entry: com.example.vault.VaultEntry, allPlayable: List<com.example.vault.VaultEntry>) {
        val kind = if (entry.mediaType == com.example.vault.VaultMediaType.VIDEO) MediaKind.VIDEO else MediaKind.AUDIO
        val queueItems = allPlayable
            .filter { it.mediaType == entry.mediaType }
            .map { e ->
                MediaItemData(
                    id = ("vault_${e.id}").hashCode().toLong(),
                    title = e.displayName,
                    artistOrFolder = "Private Vault",
                    uri = e.vaultUriString,
                    kind = kind,
                    durationMs = e.durationMs,
                    sizeBytes = e.sizeBytes,
                    width = e.width,
                    height = e.height,
                    mimeType = e.mimeType,
                    folderName = "Private Vault",
                    folderPath = "vault",
                    dateAddedSec = e.addedAtMs / 1000L,
                )
            }
        val idx = queueItems.indexOfFirst { it.uri == entry.vaultUriString }.coerceAtLeast(0)
        if (queueItems.isNotEmpty()) {
            playerController.playQueue(
                items = queueItems,
                startIndex = idx,
                openVideoFullscreen = (kind == MediaKind.VIDEO),
                openAudioSheet = (kind == MediaKind.AUDIO),
            )
        }
    }

    /**
     * Encrypts and moves/copies a library MediaItemData straight into the encrypted Vault storage.
     */
    fun lockMediaIntoEncryptedVault(item: MediaItemData, onResult: (String) -> Unit = {}) {
        viewModelScope.launch {
            val uri = runCatching { Uri.parse(item.uri) }.getOrNull()
            if (uri != null && (uri.scheme == "content" || uri.scheme == "file")) {
                val type = if (item.kind == MediaKind.VIDEO) {
                    com.example.vault.VaultMediaType.VIDEO
                } else {
                    com.example.vault.VaultMediaType.AUDIO
                }
                val (added, res) = container.vaultStorage.importUris(listOf(uri), defaultType = type)
                if (added.isNotEmpty()) {
                    repo.lockMedia(item)
                    onResult("Encrypted & moved to Private Vault")
                } else {
                    onResult(
                        (res as? com.example.vault.VaultOperationResult.Failure)?.message
                            ?: "Could not encrypt file into Vault",
                    )
                }
            } else {
                repo.lockMedia(item)
                onResult("Locked in Private Vault")
            }
        }
    }

    fun requestAddToPlaylist(item: MediaItemData) {
        _pendingPlaylistItem.value = item
        _pendingPlaylistItems.value = listOf(item)
    }

    fun requestAddMultipleToPlaylist(items: List<MediaItemData>) {
        if (items.isEmpty()) return
        _pendingPlaylistItem.value = items.first()
        _pendingPlaylistItems.value = items
    }

    fun dismissAddToPlaylist() {
        _pendingPlaylistItem.value = null
        _pendingPlaylistItems.value = emptyList()
    }

    fun createPlaylist(name: String, initialItem: MediaItemData? = null) {
        viewModelScope.launch {
            val id = repo.createPlaylist(name)
            if (id > 0L) {
                val pending = _pendingPlaylistItems.value
                when {
                    pending.isNotEmpty() -> {
                        pending.forEach { repo.addToPlaylist(id, it) }
                        _pendingPlaylistItem.value = null
                        _pendingPlaylistItems.value = emptyList()
                    }
                    initialItem != null -> repo.addToPlaylist(id, initialItem)
                }
            }
        }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch { repo.deletePlaylist(playlistId) }
    }

    fun addItemToPlaylist(playlistId: Long, item: MediaItemData) {
        viewModelScope.launch {
            val pending = _pendingPlaylistItems.value
            if (pending.size > 1) {
                pending.forEach { repo.addToPlaylist(playlistId, it) }
            } else {
                repo.addToPlaylist(playlistId, item)
            }
            _pendingPlaylistItem.value = null
            _pendingPlaylistItems.value = emptyList()
        }
    }

    fun addItemsToPlaylist(playlistId: Long, items: List<MediaItemData>) {
        if (items.isEmpty()) return
        viewModelScope.launch {
            items.forEach { repo.addToPlaylist(playlistId, it) }
            _pendingPlaylistItem.value = null
            _pendingPlaylistItems.value = emptyList()
        }
    }

    fun removeItemFromPlaylist(playlistId: Long, uri: String) {
        viewModelScope.launch { repo.removeFromPlaylist(playlistId, uri) }
    }

    fun observePlaylistItems(playlistId: Long): Flow<List<MediaItemData>> {
        return repo.observePlaylistItems(playlistId)
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { repo.setThemeMode(mode) }
    }

    fun setResumeEnabled(enabled: Boolean) {
        viewModelScope.launch { repo.setResumeEnabled(enabled) }
    }

    fun setDefaultSpeed(speed: Float) {
        viewModelScope.launch {
            repo.setDefaultSpeed(speed)
            playerController.setPlaybackSpeed(speed)
        }
    }

    fun setDoubleTapSeekSec(sec: Int) {
        viewModelScope.launch { repo.setDoubleTapSeekSec(sec) }
    }

    fun setLongPressSpeed(speed: Float) {
        viewModelScope.launch { repo.setLongPressSpeed(speed) }
    }

    fun setUseTextureView(useTexture: Boolean) {
        viewModelScope.launch { repo.setUseTextureView(useTexture) }
    }

    fun setAudioPlayerStyle(style: AudioPlayerStyle) {
        viewModelScope.launch { repo.setAudioPlayerStyle(style) }
    }

    fun setVisualizerEnabled(enabled: Boolean) {
        container.audioFxEngine.setVisualizerEnabled(enabled)
        viewModelScope.launch { repo.setVisualizerEnabled(enabled) }
    }

    fun setVisualizerStyle(style: VisualizerStyle) {
        viewModelScope.launch { repo.setVisualizerStyle(style) }
    }

    fun setVisualizerSensitivity(sensitivity: Float) {
        viewModelScope.launch { repo.setVisualizerSensitivity(sensitivity) }
    }

    fun setPlayWithOtherApps(enabled: Boolean) {
        viewModelScope.launch { repo.setPlayWithOtherApps(enabled) }
    }

    fun setGaplessPlayback(enabled: Boolean) {
        viewModelScope.launch { repo.setGaplessPlayback(enabled) }
    }

    fun setCrossfadeEnabled(enabled: Boolean) {
        viewModelScope.launch { repo.setCrossfadeEnabled(enabled) }
    }

    fun setCrossfadeDurationSec(seconds: Int) {
        viewModelScope.launch { repo.setCrossfadeDurationSec(seconds) }
    }

    fun setCustomVolumeHudEnabled(enabled: Boolean) {
        viewModelScope.launch { repo.setCustomVolumeHudEnabled(enabled) }
        if (!enabled) {
            volumeHudHideJob?.cancel()
            _volumeHudState.update { it.copy(visible = false) }
        }
    }

    fun setShowClockInFullscreen(enabled: Boolean) {
        viewModelScope.launch { repo.setShowClockInFullscreen(enabled) }
    }

    fun setShowHiddenFiles(enabled: Boolean) {
        viewModelScope.launch {
            repo.setShowHiddenFiles(enabled)
            if (_hasPermission.value) {
                scanMedia(forceIncludeHiddenOverride = enabled)
            }
        }
    }

    fun setDecoderMode(mode: DecoderMode) {
        viewModelScope.launch { repo.setDecoderMode(mode) }
    }

    fun cycleDecoderMode() {
        val next = when (playbackPreferences.value.decoderMode) {
            DecoderMode.AUTO -> DecoderMode.SOFTWARE
            DecoderMode.SOFTWARE -> DecoderMode.HARDWARE
            DecoderMode.HARDWARE -> DecoderMode.AUTO
        }
        setDecoderMode(next)
    }

    fun setHudStyle(style: HudStyle) {
        viewModelScope.launch { repo.setHudStyle(style) }
    }

    fun setWallpaperPattern(pattern: WallpaperPattern) {
        viewModelScope.launch { repo.setWallpaperPattern(pattern) }
    }

    fun setWallpaperIntensity(intensity: Float) {
        viewModelScope.launch { repo.setWallpaperIntensity(intensity.coerceIn(0.02f, 0.25f)) }
    }

    fun setWallpaperColorTint(tint: WallpaperColorTint) {
        viewModelScope.launch { repo.setWallpaperColorTint(tint) }
    }

    fun setGestureBrightnessEnabled(enabled: Boolean) {
        viewModelScope.launch { repo.setGestureBrightnessEnabled(enabled) }
    }

    fun setGestureVolumeEnabled(enabled: Boolean) {
        viewModelScope.launch { repo.setGestureVolumeEnabled(enabled) }
    }

    fun setGestureSeekEnabled(enabled: Boolean) {
        viewModelScope.launch { repo.setGestureSeekEnabled(enabled) }
    }

    fun setGesturePinchZoomEnabled(enabled: Boolean) {
        viewModelScope.launch { repo.setGesturePinchZoomEnabled(enabled) }
    }

    fun setGestureDoubleTapCenterPlayPause(enabled: Boolean) {
        viewModelScope.launch { repo.setGestureDoubleTapCenterPlayPause(enabled) }
    }

    fun setGestureDoubleTapSeekEnabled(enabled: Boolean) {
        viewModelScope.launch { repo.setGestureDoubleTapSeekEnabled(enabled) }
    }

    fun setGestureLongPressSpeedEnabled(enabled: Boolean) {
        viewModelScope.launch { repo.setGestureLongPressSpeedEnabled(enabled) }
    }

    fun setGestureCenterSwipeEnabled(enabled: Boolean) {
        viewModelScope.launch { repo.setGestureCenterSwipeEnabled(enabled) }
    }

    fun setGestureTripleTapEnabled(enabled: Boolean) {
        viewModelScope.launch { repo.setGestureTripleTapEnabled(enabled) }
    }

    fun setGestureTwoFingerSpeedEnabled(enabled: Boolean) {
        viewModelScope.launch { repo.setGestureTwoFingerSpeedEnabled(enabled) }
    }

    fun setGestureTwoFingerMuteEnabled(enabled: Boolean) {
        viewModelScope.launch { repo.setGestureTwoFingerMuteEnabled(enabled) }
    }

    fun setGestureSwipeDownMinimizeEnabled(enabled: Boolean) {
        viewModelScope.launch { repo.setGestureSwipeDownMinimizeEnabled(enabled) }
    }

    fun setGestureAudioSwipeEnabled(enabled: Boolean) {
        viewModelScope.launch { repo.setGestureAudioSwipeEnabled(enabled) }
    }

    fun setGestureAudioLongPressQueueEnabled(enabled: Boolean) {
        viewModelScope.launch { repo.setGestureAudioLongPressQueueEnabled(enabled) }
    }

    fun observeVideoBookmarks(uri: String) = repo.observeBookmarks(uri)

    fun addVideoBookmark(uri: String, positionMs: Long, label: String) {
        if (uri.isBlank()) return
        viewModelScope.launch { repo.addBookmark(uri, positionMs, label) }
    }

    fun deleteVideoBookmark(id: Long) {
        viewModelScope.launch { repo.deleteBookmark(id) }
    }

    fun setGestureSensitivity(sensitivity: Float) {
        viewModelScope.launch { repo.setGestureSensitivity(sensitivity.coerceIn(0.5f, 2.0f)) }
    }

    fun setRememberBrightness(enabled: Boolean) {
        viewModelScope.launch { repo.setRememberBrightness(enabled) }
    }

    fun setSavedBrightness(brightness: Float) {
        viewModelScope.launch { repo.setSavedBrightness(brightness) }
    }

    fun setVideoNightModeEnabled(enabled: Boolean) {
        viewModelScope.launch { repo.setVideoNightModeEnabled(enabled) }
    }

    fun setVideoNightModeIntensity(intensity: Float) {
        viewModelScope.launch { repo.setVideoNightModeIntensity(intensity.coerceIn(0f, 1f)) }
    }

    fun setVideoNightModeGesture(gesture: com.example.data.model.VideoNightModeGesture) {
        viewModelScope.launch { repo.setVideoNightModeGesture(gesture) }
    }

    fun commitVideoNightMode(enabled: Boolean, intensity: Float) {
        viewModelScope.launch {
            repo.setVideoNightModeEnabled(enabled)
            repo.setVideoNightModeIntensity(intensity.coerceIn(0f, 1f))
        }
    }

    fun setAppThemeId(themeId: com.example.ui.theme.AppThemeId) {
        viewModelScope.launch { repo.setAppThemeId(themeId.name) }
    }

    fun setThemeFollowSystemLightDark(follow: Boolean) {
        viewModelScope.launch { repo.setThemeFollowSystemLightDark(follow) }
    }

    fun setAutoIslamicThemeEnabled(enabled: Boolean) {
        viewModelScope.launch { repo.setAutoIslamicThemeEnabled(enabled) }
    }

    fun dismissIslamicThemeSuggestion(key: String) {
        viewModelScope.launch { repo.setDismissedIslamicSuggestionKey(key) }
    }

    fun setAppLogoOption(option: AppLogoOption) {
        viewModelScope.launch { repo.setAppLogoOption(option) }
    }

    fun setAccentColor(color: AccentColor) {
        viewModelScope.launch { repo.setAccentColor(color) }
    }

    fun setDynamicColorEnabled(enabled: Boolean) {
        viewModelScope.launch { repo.setDynamicColorEnabled(enabled) }
    }

    fun setFontSizeScale(scale: FontSizeScale) {
        viewModelScope.launch { repo.setFontSizeScale(scale) }
    }

    fun setBoldTextEnabled(enabled: Boolean) {
        viewModelScope.launch { repo.setBoldTextEnabled(enabled) }
    }

    fun setShowTabLabels(enabled: Boolean) {
        viewModelScope.launch { repo.setShowTabLabels(enabled) }
    }

    fun setAppLanguage(language: AppLanguage) {
        viewModelScope.launch { repo.setAppLanguage(language) }
    }

    fun setHdrMode(mode: HdrMode) {
        viewModelScope.launch { repo.setHdrMode(mode) }
    }

    fun setReplayGainEnabled(enabled: Boolean) {
        container.audioFxEngine.setReplayGainEnabled(enabled)
        viewModelScope.launch { repo.setReplayGainEnabled(enabled) }
    }

    fun setBackgroundAudioEnabled(enabled: Boolean) {
        viewModelScope.launch { repo.setBackgroundAudioEnabled(enabled) }
    }

    fun addSafTreeUri(uriString: String) {
        viewModelScope.launch {
            repo.addSafTreeUri(uriString)
            scanMedia(forceIncludeHiddenOverride = playbackPreferences.value.showHiddenFiles)
        }
    }

    fun removeSafTreeUri(uriString: String) {
        viewModelScope.launch {
            repo.removeSafTreeUri(uriString)
            scanMedia(forceIncludeHiddenOverride = playbackPreferences.value.showHiddenFiles)
        }
    }

    fun setVisualizerVisible(visible: Boolean) {
        container.audioFxEngine.setVisualizerVisible(visible)
    }

    fun setDeveloperOptionsUnlocked(unlocked: Boolean) {
        viewModelScope.launch { repo.setDeveloperOptionsUnlocked(unlocked) }
    }

    fun setSlowMainThreadLogEnabled(enabled: Boolean) {
        VeloPlayApp.setSlowMainThreadLoggingEnabled(enabled)
        viewModelScope.launch { repo.setSlowMainThreadLogEnabled(enabled) }
    }

    fun setNextEpisodeAutoPlay(enabled: Boolean) {
        viewModelScope.launch { repo.setNextEpisodeAutoPlay(enabled) }
    }

    fun setShakeToSkipEnabled(enabled: Boolean) {
        viewModelScope.launch { repo.setShakeToSkipEnabled(enabled) }
    }

    fun setAutoResumeOnHeadsetReconnect(enabled: Boolean) {
        viewModelScope.launch { repo.setAutoResumeOnHeadsetReconnect(enabled) }
    }

    fun playStreamUrl(url: String, title: String) {
        val cleanUrl = url.trim()
        if (cleanUrl.isBlank()) return
        val lower = cleanUrl.lowercase()
        val isAudio = lower.endsWith(".mp3") || lower.endsWith(".aac") || lower.endsWith(".ogg") ||
            lower.endsWith(".flac") || lower.endsWith(".m4a") || lower.endsWith(".wav")
        val item = MediaItemData(
            id = cleanUrl.hashCode().toLong(),
            uri = cleanUrl,
            title = title.trim().ifBlank { "Network Stream" },
            artistOrFolder = "Network Stream",
            folderName = "Streams",
            folderPath = "stream",
            mimeType = when {
                lower.endsWith(".m3u8") -> "application/x-mpegURL"
                isAudio -> "audio/*"
                else -> "video/*"
            },
            kind = if (isAudio) MediaKind.AUDIO else MediaKind.VIDEO,
            durationMs = 0L,
            sizeBytes = 0L,
            dateAddedSec = System.currentTimeMillis() / 1000L,
            isExternal = true,
        )
        viewModelScope.launch(Dispatchers.IO) {
            if (repo.playbackPreferences.first().historyEnabled) {
                runCatching { repo.recordStreamHistory(cleanUrl, item.title) }
            }
        }
        playerController.playSingle(item, asAudio = isAudio)
    }

    fun deleteStreamHistory(url: String) {
        viewModelScope.launch(Dispatchers.IO) { repo.deleteStreamHistory(url) }
    }

    fun moveToRecycleBin(item: MediaItemData) {
        viewModelScope.launch(Dispatchers.IO) { repo.moveToRecycleBin(item) }
    }

    fun moveMultipleToRecycleBin(items: List<MediaItemData>) {
        if (items.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            items.forEach { repo.moveToRecycleBin(it) }
        }
    }

    fun restoreFromRecycleBin(uri: String) {
        viewModelScope.launch(Dispatchers.IO) { repo.restoreFromRecycleBin(uri) }
    }

    fun emptyRecycleBin() {
        viewModelScope.launch(Dispatchers.IO) { repo.emptyRecycleBin() }
    }

    fun clearHistory() {
        viewModelScope.launch(Dispatchers.IO) {
            repo.clearHistory()
            repo.clearStreamHistory()
        }
    }

    fun clearHistoryAndCache(context: Context, onCleared: (Long) -> Unit = {}) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { repo.clearHistory() }
            runCatching { repo.clearStreamHistory() }
            val before = VeloPlayApp.getCacheBreakdown(context).totalBytes
            val freed = VeloPlayApp.clearAllAppCache(context)
            runCatching { com.example.editor.MediaOutputStore.cleanupTempFiles(context) }
            val after = VeloPlayApp.getCacheBreakdown(context)
            _cacheBreakdown.value = after
            _thumbnailCacheBytes.value = after.totalBytes
            withContext(Dispatchers.Main) {
                onCleared(maxOf(freed, (before - after.totalBytes).coerceAtLeast(0L)))
            }
        }
    }

    fun playUriFromLibrary(uri: String) {
        val match = _rawVideos.value.firstOrNull { it.uri == uri }
            ?: _rawAudio.value.firstOrNull { it.uri == uri }
        if (match != null) {
            playerController.playSingle(match)
        } else {
            runCatching { Uri.parse(uri) }.getOrNull()?.let { openExternalUri(it) }
        }
    }

    fun runDuplicateScan(onDone: (Int) -> Unit = {}) {
        viewModelScope.launch {
            val all = _rawVideos.value + _rawAudio.value
            val groups = DuplicateFinder.findDuplicates(all)
            _duplicateGroups.value = groups
            onDone(groups.size)
        }
    }

    fun importM3u(context: Context, uri: Uri, onResult: (String) -> Unit) {
        viewModelScope.launch {
            val res = M3uPlaylistHelper.importFromUri(context, uri)
            res.onSuccess { items ->
                if (items.isEmpty()) {
                    onResult("No playable items found in playlist.")
                } else {
                    val plId = withContext(Dispatchers.IO) {
                        val id = repo.createPlaylist("Imported M3U")
                        if (id > 0L) items.forEach { repo.addToPlaylist(id, it) }
                        id
                    }
                    onResult(if (plId > 0L) "Imported ${items.size} items to playlist." else "Import finished.")
                }
            }.onFailure {
                onResult("Could not read playlist file.")
            }
        }
    }

    fun exportM3u(context: Context, uri: Uri, onResult: (String) -> Unit) {
        viewModelScope.launch {
            val items = _rawAudio.value + _rawVideos.value
            val res = M3uPlaylistHelper.exportToUri(context, uri, items)
            res.onSuccess { count -> onResult("Exported $count items to M3U.") }
                .onFailure { onResult("Could not export playlist.") }
        }
    }

    private val _cacheBreakdown = MutableStateFlow(VeloPlayApp.CacheBreakdown())
    val cacheBreakdown: StateFlow<VeloPlayApp.CacheBreakdown> = _cacheBreakdown.asStateFlow()

    fun clearThumbnailCache(context: Context, onCleared: (Long) -> Unit = {}) {
        viewModelScope.launch(Dispatchers.IO) {
            val before = VeloPlayApp.getCacheBreakdown(context).totalBytes
            val freed = VeloPlayApp.clearAllAppCache(context)
            runCatching { com.example.editor.MediaOutputStore.cleanupTempFiles(context) }
            val after = VeloPlayApp.getCacheBreakdown(context)
            _cacheBreakdown.value = after
            _thumbnailCacheBytes.value = after.totalBytes
            withContext(Dispatchers.Main) { onCleared(maxOf(freed, (before - after.totalBytes).coerceAtLeast(0L))) }
        }
    }

    fun refreshThumbnailCacheSize(context: Context) {
        viewModelScope.launch(Dispatchers.IO) {
            val breakdown = VeloPlayApp.getCacheBreakdown(context)
            _cacheBreakdown.value = breakdown
            _thumbnailCacheBytes.value = breakdown.totalBytes
        }
    }

    fun pruneOrphanLibraryEntries(context: Context, onDone: (Int) -> Unit = {}) {
        viewModelScope.launch {
            val removed = runCatching { repo.pruneOrphanDatabaseEntries(context) }.getOrDefault(0)
            onDone(removed)
        }
    }

    fun resetSettingsToDefaults() {
        viewModelScope.launch {
            repo.resetSettingsToDefaults()
            resetEqualizer()
        }
    }

    fun startVideoToAudioConversion(context: Context, item: MediaItemData) {
        conversionJob?.cancel()
        val uri = runCatching { Uri.parse(item.uri) }.getOrNull() ?: return
        _conversionState.value = ConversionUiState.Converting(item.title, 0f)
        conversionJob = viewModelScope.launch {
            try {
                val res = VideoToAudioConverter.extractAudio(
                    context = context.applicationContext,
                    sourceUri = uri,
                    baseTitle = item.title,
                    onProgress = { frac ->
                        _conversionState.value = ConversionUiState.Converting(item.title, frac)
                    },
                )
                res.onSuccess { audioResult ->
                    _conversionState.value = ConversionUiState.Success(item.title, audioResult)
                    if (_hasPermission.value) scanMedia()
                }.onFailure { err ->
                    _conversionState.value = ConversionUiState.Error(
                        item.title,
                        err.localizedMessage ?: "Extraction failed.",
                    )
                }
            } catch (_: CancellationException) {
                _conversionState.value = ConversionUiState.Idle
            }
        }
    }

    fun cancelConversion() {
        conversionJob?.cancel()
        conversionJob = null
        _conversionState.value = ConversionUiState.Idle
    }

    fun resetConversionState() {
        _conversionState.value = ConversionUiState.Idle
    }

    fun onHardwareVolumeKey(context: Context, delta: Int) {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val current = am.getStreamVolume(AudioManager.STREAM_MUSIC).coerceIn(0, max)
        val boost = equalizerState.value.volumeBoostPercent

        val hasActiveMedia = playbackState.value.currentItem != null
        if (hasActiveMedia && delta > 0 && current >= max) {
            // Smoothly step into 100%-300% DSP boost when system volume is already maxed during playback
            setVolumeBoostPercent((boost + 10).coerceAtMost(300))
            showVolumeHud(max, max, isMuted = false)
            return
        }
        if (hasActiveMedia && delta < 0 && boost > 100) {
            setVolumeBoostPercent((boost - 10).coerceAtLeast(100))
            showVolumeHud(current, max, isMuted = false)
            return
        }

        val target = (current + delta).coerceIn(0, max)
        runCatching { am.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0) }
        if (target > 0 && playbackState.value.isMuted) {
            playerController.toggleMute()
        }
        showVolumeHud(target, max, isMuted = target == 0)
    }

    fun setCustomSystemVolume(context: Context, level: Int) {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val target = level.coerceIn(0, max)
        runCatching { am.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0) }
        if (target > 0 && playbackState.value.isMuted) {
            playerController.toggleMute()
        }
        showVolumeHud(target, max, isMuted = target == 0)
    }

    fun toggleCustomVolumeMute(context: Context) {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val current = am.getStreamVolume(AudioManager.STREAM_MUSIC).coerceIn(0, max)
        val currentlyMuted = playbackState.value.isMuted || current == 0
        if (!currentlyMuted) {
            preMuteSystemVolume = current.coerceAtLeast(1)
            runCatching { am.setStreamVolume(AudioManager.STREAM_MUSIC, 0, 0) }
            if (!playbackState.value.isMuted) playerController.toggleMute()
            showVolumeHud(0, max, isMuted = true)
        } else {
            val restore = preMuteSystemVolume.coerceIn(1, max)
            runCatching { am.setStreamVolume(AudioManager.STREAM_MUSIC, restore, 0) }
            if (playbackState.value.isMuted) playerController.toggleMute()
            showVolumeHud(restore, max, isMuted = false)
        }
    }

    private fun showVolumeHud(volume: Int, max: Int, isMuted: Boolean) {
        _volumeHudState.value = CustomVolumeHudState(
            visible = true,
            systemVolume = volume,
            maxSystemVolume = max,
            isMuted = isMuted,
        )
        volumeHudHideJob?.cancel()
        volumeHudHideJob = viewModelScope.launch {
            delay(1500L)
            _volumeHudState.update { it.copy(visible = false) }
        }
    }

    fun audioFocusStatusLabel(): String = container.audioFocusManager.statusLabel()

    fun setSafeMode(enabled: Boolean) {
        viewModelScope.launch {
            if (enabled) {
                applySafeModeEnabled()
            } else {
                turnFeaturesBackOnInternal()
            }
        }
    }

    fun turnFeaturesBackOn() {
        viewModelScope.launch {
            turnFeaturesBackOnInternal()
        }
    }

    private suspend fun applySafeModeEnabled() {
        repo.enableSafeModeAndDisableHeavyFeatures()
        container.audioFxEngine.setVisualizerEnabled(false)
        val currentEq = _liveEqualizerState.value
        val safeEq = currentEq.copy(
            voiceClarity = false,
            nightMode = false,
            volumeBoostPercent = currentEq.volumeBoostPercent.coerceAtMost(100),
        )
        lastLocalEqMutationMs = System.currentTimeMillis()
        _liveEqualizerState.value = safeEq
        runCatching { container.audioFxEngine.applyState(safeEq) }
    }

    private suspend fun turnFeaturesBackOnInternal() {
        VeloPlayApp.clearLastCrash(container.appContext)
        repo.disableSafeModeAndRestoreDefaults(System.currentTimeMillis())
        container.audioFxEngine.setVisualizerEnabled(true)
    }

    fun collectDiagnostics(context: Context): DiagnosticsSnapshot {
        val currentLib = libraryState.value
        return DiagnosticsHelper.collectSnapshot(
            context = context,
            videoCount = currentLib.videos.size,
            audioCount = currentLib.audioTracks.size,
            safeModeEnabled = safeModeEnabled.value,
        )
    }

    fun runPlaybackSelfTest(context: Context) {
        selfTestJob?.cancel()
        val target = _rawAudio.value.firstOrNull() ?: libraryState.value.audioTracks.firstOrNull()
        if (target == null) {
            _selfTestState.value = SelfTestState.Error("No audio items found in library to test.")
            return
        }
        _selfTestState.value = SelfTestState.Running(target.title)
        selfTestJob = viewModelScope.launch(Dispatchers.Main) {
            var testPlayer: ExoPlayer? = null
            try {
                val uri = Uri.parse(target.uri)
                val player = ExoPlayer.Builder(context.applicationContext).build()
                testPlayer = player
                val outcome = CompletableDeferred<Throwable?>()
                player.addListener(object : Player.Listener {
                    override fun onPlayerError(error: PlaybackException) {
                        if (!outcome.isCompleted) outcome.complete(error)
                    }
                    override fun onPlaybackStateChanged(playbackState: Int) {
                        if (playbackState == Player.STATE_READY && !outcome.isCompleted) {
                            outcome.complete(null)
                        }
                    }
                })
                player.setMediaItem(MediaItem.fromUri(uri))
                player.prepare()
                player.playWhenReady = true

                // Wait up to 3 seconds for playback start / error, then keep playing briefly to verify audio pipeline
                val startTime = System.currentTimeMillis()
                while (!outcome.isCompleted && System.currentTimeMillis() - startTime < 3_000L) {
                    delay(100L)
                }
                val err = if (outcome.isCompleted) outcome.await() else null
                if (err != null) {
                    _selfTestState.value = SelfTestState.Error(
                        "Failed on \"${target.title}\": ${err.javaClass.simpleName}: ${err.localizedMessage ?: err.message ?: "unknown"}",
                    )
                } else {
                    val remaining = (3_000L - (System.currentTimeMillis() - startTime)).coerceAtLeast(0L)
                    if (remaining > 0L) delay(remaining)
                    if (outcome.isCompleted) {
                        val lateErr = outcome.await()
                        if (lateErr != null) {
                            _selfTestState.value = SelfTestState.Error(
                                "Failed on \"${target.title}\": ${lateErr.javaClass.simpleName}: ${lateErr.localizedMessage ?: lateErr.message ?: "unknown"}",
                            )
                            return@launch
                        }
                    }
                    _selfTestState.value = SelfTestState.Success(
                        "Passed: \"${target.title}\" played cleanly for 3 seconds (Media3 OK).",
                    )
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                _selfTestState.value = SelfTestState.Error(
                    "Exception on \"${target.title}\": ${t.javaClass.simpleName}: ${t.localizedMessage ?: t.message ?: "unknown"}",
                )
            } finally {
                runCatching { testPlayer?.stop() }
                runCatching { testPlayer?.release() }
            }
        }
    }

    override fun onCleared() {
        scanJob?.cancel()
        selfTestJob?.cancel()
        conversionJob?.cancel()
        eqPersistJob?.cancel()
        super.onCleared()
    }

    fun setScreenOn(screenOn: Boolean) {
        container.audioFxEngine.setScreenOn(screenOn)
        playerController.setUiVisible(screenOn)
    }

    fun setUiVisible(visible: Boolean) {
        playerController.setUiVisible(visible)
    }

    private fun commitEqualizerState(next: EqualizerUiState, immediatePersist: Boolean = false) {
        lastLocalEqMutationMs = System.currentTimeMillis()
        _liveEqualizerState.value = next
        // Instant lock-free PCM DSP update + debounced (~30ms) hardware AudioFX apply on background thread
        container.audioFxEngine.applySoftParamsImmediate(next)
        eqAudioApplyFlow.tryEmit(next)
        if (immediatePersist) {
            eqPersistJob?.cancel()
            eqPersistJob = viewModelScope.launch(Dispatchers.IO) { repo.saveEqualizer(next) }
        }
    }

    /**
     * Live slider drag hook: updates software PCM DSP immediately (zero latency) and sends
     * hardware FX updates via the conflated/debounced background flow.
     */
    fun dragEqualizerState(next: EqualizerUiState) {
        lastLocalEqMutationMs = System.currentTimeMillis()
        if (!eqBypassActive) {
            container.audioFxEngine.applySoftParamsImmediate(next)
        }
        eqAudioApplyFlow.tryEmit(next)
    }

    /**
     * Persists the final slider value once the user releases the thumb (onValueChangeFinished).
     */
    fun commitDraggedEqualizerState(next: EqualizerUiState) {
        commitEqualizerState(next, immediatePersist = true)
    }

    fun dragVolumeBoostPercent(percent: Int) {
        val clamped = percent.coerceIn(0, 300)
        lastLocalEqMutationMs = System.currentTimeMillis()
        container.audioFxEngine.boostProcessor.boostPercent = clamped
        eqAudioApplyFlow.tryEmit(_liveEqualizerState.value.copy(volumeBoostPercent = clamped))
    }

    fun commitVolumeBoostPercent(percent: Int) {
        val clamped = percent.coerceIn(0, 300)
        commitEqualizerState(_liveEqualizerState.value.copy(volumeBoostPercent = clamped), immediatePersist = true)
    }

    fun persistEqualizerNow() {
        val current = _liveEqualizerState.value
        eqPersistJob?.cancel()
        eqPersistJob = viewModelScope.launch(Dispatchers.IO) { repo.saveEqualizer(current) }
    }

    fun setEqualizerEnabled(enabled: Boolean) {
        eqBypassActive = false
        commitEqualizerState(_liveEqualizerState.value.copy(enabled = enabled), immediatePersist = true)
    }

    fun selectEqualizerPreset(preset: EqualizerPreset) {
        eqBypassActive = false
        val next = _liveEqualizerState.value.copy(
            enabled = true,
            presetName = preset.name,
            bandLevelsDb = preset.levelsDb,
            bassBoost = preset.bassBoost,
            virtualizer = preset.virtualizer,
            preampDb = preset.preampDb,
            reverbPreset = preset.reverbPreset,
        )
        commitEqualizerState(next, immediatePersist = true)
        saveCurrentEqToMediaMemory(next)
    }

    fun updateEqualizerBand(bandIndex: Int, dbValue: Float) {
        val current = _liveEqualizerState.value
        val updatedBands = current.bandLevelsDb.toMutableList().apply {
            if (bandIndex in indices) set(bandIndex, dbValue.coerceIn(-15f, 15f))
        }
        commitEqualizerState(current.copy(enabled = true, presetName = "Custom", bandLevelsDb = updatedBands))
    }

    fun updateBassBoost(strength: Int) {
        val current = _liveEqualizerState.value
        commitEqualizerState(current.copy(enabled = true, presetName = "Custom", bassBoost = strength.coerceIn(0, 1000)))
    }

    fun updateVirtualizer(strength: Int) {
        val current = _liveEqualizerState.value
        commitEqualizerState(current.copy(enabled = true, presetName = "Custom", virtualizer = strength.coerceIn(0, 1000)))
    }

    fun updatePreampDb(db: Float) {
        val current = _liveEqualizerState.value
        commitEqualizerState(current.copy(enabled = true, presetName = "Custom", preampDb = db.coerceIn(-12f, 12f)))
    }

    fun updateReverbPreset(preset: ReverbPreset) {
        val current = _liveEqualizerState.value
        val nextStrength = if (preset != ReverbPreset.NONE && current.reverbStrength <= 0) 550 else current.reverbStrength
        commitEqualizerState(
            current.copy(enabled = true, reverbPreset = preset, reverbStrength = nextStrength),
            immediatePersist = true,
        )
    }

    fun updateReverbStrength(strength: Int) {
        val current = _liveEqualizerState.value
        commitEqualizerState(
            current.copy(enabled = true, reverbStrength = strength.coerceIn(0, 1000)),
            immediatePersist = true,
        )
    }

    fun toggleVoiceClarity(enabled: Boolean) {
        commitEqualizerState(_liveEqualizerState.value.copy(voiceClarity = enabled), immediatePersist = true)
    }

    fun toggleNightMode(enabled: Boolean) {
        commitEqualizerState(_liveEqualizerState.value.copy(nightMode = enabled), immediatePersist = true)
    }

    fun setVolumeBoostPercent(percent: Int) {
        val clamped = percent.coerceIn(0, 300)
        commitEqualizerState(_liveEqualizerState.value.copy(volumeBoostPercent = clamped))
    }

    fun resetEqualizer() {
        val current = _liveEqualizerState.value
        val next = EqualizerUiState(
            enabled = true,
            presetName = "Flat",
            bandLevelsDb = List(EqualizerPresets.BandCount) { 0f },
            volumeBoostPercent = 100,
            perMediaMemoryEnabled = current.perMediaMemoryEnabled,
        )
        eqBypassActive = false
        commitEqualizerState(next, immediatePersist = true)
    }

    fun setEqCompareBypass(bypass: Boolean) {
        eqBypassActive = bypass
        if (bypass) {
            // Apply temporary flat bypass directly to engine without touching saved state
            val flat = _liveEqualizerState.value.copy(
                enabled = false,
                volumeBoostPercent = 100,
                loudnessEnhancerGainMb = 0,
                bassBoost = 0,
                virtualizer = 0,
                preampDb = 0f,
                stereoBalance = 0f,
                monoEnabled = false,
                vocalReduceEnabled = false,
                reverbPreset = ReverbPreset.NONE,
                reverbStrength = 0,
            )
            container.audioFxEngine.applyState(flat)
        } else {
            container.audioFxEngine.applyState(_liveEqualizerState.value)
        }
    }

    fun updateStereoBalance(balance: Float) {
        val current = _liveEqualizerState.value
        commitEqualizerState(current.copy(stereoBalance = balance.coerceIn(-1f, 1f)))
    }

    fun toggleMonoAudio(enabled: Boolean) {
        commitEqualizerState(_liveEqualizerState.value.copy(monoEnabled = enabled), immediatePersist = true)
    }

    fun toggleVocalReduce(enabled: Boolean) {
        commitEqualizerState(_liveEqualizerState.value.copy(vocalReduceEnabled = enabled), immediatePersist = true)
    }

    fun updateLoudnessGainMb(gainMb: Int) {
        val current = _liveEqualizerState.value
        commitEqualizerState(current.copy(loudnessEnhancerGainMb = gainMb.coerceIn(0, 1200)))
    }

    fun togglePerMediaEqMemory(enabled: Boolean) {
        val next = _liveEqualizerState.value.copy(perMediaMemoryEnabled = enabled)
        commitEqualizerState(next, immediatePersist = true)
        if (enabled) saveCurrentEqToMediaMemory(next)
    }

    fun saveCurrentEqToMediaMemory(state: EqualizerUiState = _liveEqualizerState.value) {
        if (!state.perMediaMemoryEnabled) return
        val item = playbackState.value.currentItem ?: return
        val value = if (EqualizerPresets.All.any { it.name == state.presetName }) {
            state.presetName
        } else {
            state.bandLevelsDb.joinToString(",")
        }
        viewModelScope.launch(Dispatchers.IO) {
            repo.savePerMediaEqMemoryEntry("s:${item.uri}", value)
            if (item.folderPath.isNotBlank()) {
                repo.savePerMediaEqMemoryEntry("f:${item.folderPath}", value)
            }
        }
    }

    fun saveCustomEqPreset(name: String) {
        val clean = name.trim().take(28)
        if (clean.isEmpty()) return
        val s = _liveEqualizerState.value
        val newPreset = com.example.data.model.CustomEqPreset(
            id = "ceq_${System.currentTimeMillis()}",
            name = clean,
            bandLevelsDb = s.bandLevelsDb,
            bassBoost = s.bassBoost,
            virtualizer = s.virtualizer,
            preampDb = s.preampDb,
            reverbPreset = s.reverbPreset,
            reverbStrength = s.reverbStrength,
            loudnessEnhancerGainMb = s.loudnessEnhancerGainMb,
            stereoBalance = s.stereoBalance,
            monoEnabled = s.monoEnabled,
            vocalReduceEnabled = s.vocalReduceEnabled,
        )
        val updated = (customEqPresets.value.filterNot { it.name.equals(clean, ignoreCase = true) } + newPreset).takeLast(40)
        viewModelScope.launch(Dispatchers.IO) { repo.saveCustomEqPresets(updated) }
        commitEqualizerState(s.copy(presetName = clean), immediatePersist = true)
    }

    fun renameCustomEqPreset(id: String, newName: String) {
        val clean = newName.trim().take(28)
        if (clean.isEmpty()) return
        val updated = customEqPresets.value.map { if (it.id == id) it.copy(name = clean) else it }
        viewModelScope.launch(Dispatchers.IO) { repo.saveCustomEqPresets(updated) }
        if (_liveEqualizerState.value.presetName == customEqPresets.value.firstOrNull { it.id == id }?.name) {
            commitEqualizerState(_liveEqualizerState.value.copy(presetName = clean), immediatePersist = true)
        }
    }

    fun deleteCustomEqPreset(id: String) {
        val updated = customEqPresets.value.filterNot { it.id == id }
        viewModelScope.launch(Dispatchers.IO) { repo.saveCustomEqPresets(updated) }
    }

    fun applyCustomEqPreset(preset: com.example.data.model.CustomEqPreset) {
        val next = _liveEqualizerState.value.copy(
            enabled = true,
            presetName = preset.name,
            bandLevelsDb = preset.bandLevelsDb,
            bassBoost = preset.bassBoost,
            virtualizer = preset.virtualizer,
            preampDb = preset.preampDb,
            reverbPreset = preset.reverbPreset,
            reverbStrength = preset.reverbStrength,
            loudnessEnhancerGainMb = preset.loudnessEnhancerGainMb,
            stereoBalance = preset.stereoBalance,
            monoEnabled = preset.monoEnabled,
            vocalReduceEnabled = preset.vocalReduceEnabled,
        )
        eqBypassActive = false
        commitEqualizerState(next, immediatePersist = true)
        saveCurrentEqToMediaMemory(next)
    }

    fun getCurrentAudioOutputLabel(): String {
        return runCatching {
            val am = container.appContext.getSystemService(android.content.Context.AUDIO_SERVICE) as android.media.AudioManager
            val devices = am.getDevices(android.media.AudioManager.GET_DEVICES_OUTPUTS)
            val bt = devices.firstOrNull {
                it.type == android.media.AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                    it.type == android.media.AudioDeviceInfo.TYPE_BLE_HEADSET ||
                    it.type == android.media.AudioDeviceInfo.TYPE_HEARING_AID
            }
            val wired = devices.firstOrNull {
                it.type == android.media.AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                    it.type == android.media.AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                    it.type == android.media.AudioDeviceInfo.TYPE_USB_HEADSET
            }
            when {
                bt != null -> bt.productName?.toString()?.takeIf { it.isNotBlank() } ?: "Bluetooth"
                wired != null -> "Headphones"
                else -> "Phone Speaker"
            }
        }.getOrDefault("Speaker")
    }

    private fun applyFilterAndSort(
        items: List<MediaItemData>,
        query: String,
        sort: SortOption,
    ): List<MediaItemData> {
        val q = query.trim().lowercase()
        val filtered = if (q.isEmpty()) items else items.filter {
            it.title.lowercase().contains(q) ||
                it.artistOrFolder.lowercase().contains(q) ||
                it.folderName.lowercase().contains(q)
        }
        return when (sort) {
            SortOption.DATE_DESC -> filtered.sortedByDescending { it.dateAddedSec }
            SortOption.DATE_ASC -> filtered.sortedBy { it.dateAddedSec }
            SortOption.NAME_ASC -> filtered.sortedBy { it.title.lowercase() }
            SortOption.DURATION_DESC -> filtered.sortedByDescending { it.durationMs }
            SortOption.SIZE_DESC -> filtered.sortedByDescending { it.sizeBytes }
        }
    }

    private data class MediaSplit(
        val videos: List<MediaItemData>,
        val audio: List<MediaItemData>,
        val hiddenVideos: List<MediaItemData>,
        val hiddenAudio: List<MediaItemData>,
    )

    private data class RawMediaSnapshot(
        val videos: List<MediaItemData>,
        val audio: List<MediaItemData>,
        val hiddenVideos: List<MediaItemData>,
        val hiddenAudio: List<MediaItemData>,
        val isScanning: Boolean,
        val hasPermission: Boolean,
        val scanCount: Int,
        val showHidden: Boolean,
    )

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(container) as T
        }
    }
}
