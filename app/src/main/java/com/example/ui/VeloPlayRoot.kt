package com.example.ui

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Equalizer
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.QueueMusic
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.VeloPlayApp
import com.example.data.model.AudioTapMode
import com.example.data.model.MediaItemData
import com.example.data.model.MediaKind
import com.example.data.model.VisualizerStyle
import com.example.data.repository.HiddenMediaScanner
import com.example.player.MediaFileOperations
import com.example.player.RecompDiagnostics
import com.example.player.ShakeToSkipDetector
import com.example.ui.components.AddToPlaylistSheet
import com.example.ui.components.BrandSplashScreen
import com.example.ui.components.CustomVolumeHud
import com.example.ui.components.FloatingVideoPopup
import com.example.ui.components.LiveNotchMediaPill
import com.example.ui.components.LyricsTagEditorSheet
import com.example.ui.components.MediaInfoDialog
import com.example.ui.components.MediaPermissionHelper
import com.example.ui.components.MiniPlayerBar
import com.example.ui.components.ProAudioBottomSheet
import com.example.ui.components.QueueBottomSheet
import com.example.ui.components.RenameMediaDialog
import com.example.ui.components.SleepTimerSheet
import com.example.ui.components.VaultPinDialog
import com.example.ui.components.VeloAtmosphereBackground
import com.example.ui.components.formatFileSize
import com.example.ui.screens.AudioPlayerSheet
import com.example.ui.screens.CarModeScreen
import com.example.ui.screens.DuplicateFilesDialog
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.MusicScreen
import com.example.ui.screens.NetworkStreamDialog
import com.example.ui.screens.PlaybackHistoryDialog
import com.example.ui.screens.RecycleBinDialog
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.ToolsScreen
import com.example.ui.screens.VideoPlayerScreen
import com.example.ui.screens.VideosScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun VeloPlayRoot(
    viewModel: MainViewModel,
    inPipMode: Boolean,
    onEnterPip: () -> Unit,
) {
    RecompDiagnostics.record("VeloPlayRoot")
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val clipboardManager = LocalClipboardManager.current

    // ONLY 6 slow StateFlows are collected at VeloPlayRoot.
    // Fast-changing state (positionMs, bufferedPositionMs, visualizerFrames, full playbackState)
    // is NEVER collected here; it is scoped to leaf composables or dedicated overlay/tab hosts.
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val rootPlayback by viewModel.rootPlaybackSlice.collectAsStateWithLifecycle()
    val rootChrome by viewModel.rootChromePrefs.collectAsStateWithLifecycle()
    val visualizerEnabled by viewModel.visualizerEnabled.collectAsStateWithLifecycle()
    val safeModeEnabled by viewModel.safeModeEnabled.collectAsStateWithLifecycle()
    val pendingPlaylistItem by viewModel.pendingPlaylistItem.collectAsStateWithLifecycle()

    var showSplash by rememberSaveable { mutableStateOf(!viewModel.hasShownSplash) }
    var showQueueSheet by rememberSaveable { mutableStateOf(false) }
    var showSleepSheet by rememberSaveable { mutableStateOf(false) }
    var showProAudioSheet by rememberSaveable { mutableStateOf(false) }
    var showLyricsEditor by rememberSaveable { mutableStateOf(false) }
    var showVaultPinDialog by rememberSaveable { mutableStateOf(false) }
    var vaultDialogSetupMode by rememberSaveable { mutableStateOf(false) }
    var showNetworkStreamDialog by rememberSaveable { mutableStateOf(false) }
    var showRecycleBinDialog by rememberSaveable { mutableStateOf(false) }
    var showHistoryDialog by rememberSaveable { mutableStateOf(false) }
    var showDuplicateDialog by rememberSaveable { mutableStateOf(false) }
    var showCarMode by rememberSaveable { mutableStateOf(false) }
    var pendingHiddenAccessRescan by rememberSaveable { mutableStateOf(false) }
    var mediaInfoItem by remember { mutableStateOf<MediaItemData?>(null) }
    var renameTargetItem by remember { mutableStateOf<MediaItemData?>(null) }
    var pendingRenameUri by remember { mutableStateOf<Uri?>(null) }
    var pendingRenameDisplayName by remember { mutableStateOf<String?>(null) }
    var crashReportText by remember { mutableStateOf<String?>(null) }
    var anrReportText by remember { mutableStateOf<String?>(null) }

    // Track screen-on state so ticker & FFT analyzer throttle/stop immediately when screen turns off.
    var isScreenOn by remember {
        mutableStateOf(
            runCatching {
                context.getSystemService(PowerManager::class.java)?.isInteractive ?: true
            }.getOrDefault(true),
        )
    }
    var isAppForeground by remember {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
    }

    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                when (intent?.action) {
                    Intent.ACTION_SCREEN_OFF -> isScreenOn = false
                    Intent.ACTION_SCREEN_ON -> isScreenOn = true
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
        }
        runCatching { context.registerReceiver(receiver, filter) }
        onDispose { runCatching { context.unregisterReceiver(receiver) } }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> isAppForeground = true
                Lifecycle.Event.ON_STOP -> isAppForeground = false
                Lifecycle.Event.ON_RESUME -> {
                    viewModel.onPermissionStatusChanged(MediaPermissionHelper.hasMediaAccess(context))
                    if (pendingHiddenAccessRescan) {
                        pendingHiddenAccessRescan = false
                        if (HiddenMediaScanner.hasAllFilesAccess(context)) {
                            viewModel.scanMedia(forceIncludeHiddenOverride = true)
                        }
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(isScreenOn) {
        viewModel.setScreenOn(isScreenOn)
    }
    LaunchedEffect(isScreenOn, isAppForeground) {
        viewModel.setUiVisible(isScreenOn && isAppForeground)
    }

    val showVideoFullscreen = rootPlayback.isVideoSurfaceOpen && rootPlayback.hasActiveMedia
    val showFloatingPopup = rootPlayback.isFloatingPopupOpen && rootPlayback.hasActiveMedia && !showVideoFullscreen && !inPipMode
    val showAudioSheet = rootPlayback.isAudioSheetOpen && rootPlayback.hasActiveMedia && !showVideoFullscreen
    val showMiniPlayer = rootPlayback.hasActiveMedia && !showVideoFullscreen && !showAudioSheet && !showFloatingPopup && !inPipMode
    val showLiveNotchPill = rootChrome.livePillEnabled && rootPlayback.hasActiveMedia && !showVideoFullscreen && !showAudioSheet && !inPipMode

    // Only run PCM DFT when screen is on, app is in foreground, audio is playing,
    // and a visualizer-capable surface is actually visible.
    val isVisualizerSurfaceVisible = showAudioSheet ||
        selectedTab == AppTab.TOOLS ||
        selectedTab == AppTab.SETTINGS
    LaunchedEffect(isScreenOn, isAppForeground, rootPlayback.isPlaying, isVisualizerSurfaceVisible) {
        viewModel.setVisualizerVisible(
            isScreenOn && isAppForeground && rootPlayback.isPlaying && isVisualizerSurfaceVisible,
        )
    }

    AnrEventObserver(
        context = context,
        onNewAnrReport = { loaded -> anrReportText = loaded },
    )

    if (rootChrome.shakeToSkipEnabled && rootPlayback.isPlaying) {
        ShakeToSkipEffect(
            context = context,
            onSkipNext = { viewModel.playerController.next() },
        )
    }

    LaunchedEffect(Unit) {
        val loaded = withContext(Dispatchers.IO) {
            VeloPlayApp.readLastCrash(context) to VeloPlayApp.readLastAnr(context)
        }
        crashReportText = loaded.first
        anrReportText = loaded.second
        if (!viewModel.hasShownSplash) {
            delay(1000L)
            viewModel.hasShownSplash = true
        }
        showSplash = false
    }

    LaunchedEffect(rootPlayback.errorMessage) {
        val msg = rootPlayback.errorMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.playerController.dismissError()
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        viewModel.isRequestingPermission = false
        val granted = MediaPermissionHelper.hasMediaAccess(context)
        viewModel.onPermissionStatusChanged(granted)
    }

    val openMediaLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            viewModel.openExternalUri(uri)
        }
    }

    val openSubtitleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            viewModel.openSubtitleUri(uri)
            coroutineScope.launch {
                snackbarHostState.showSnackbar("Subtitle track loaded (.srt/.ass/.vtt)")
            }
        }
    }

    val importM3uLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            viewModel.importM3u(context, uri) { msg ->
                coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
            }
        }
    }

    val exportM3uLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("audio/x-mpegurl"),
    ) { uri ->
        if (uri != null) {
            viewModel.exportM3u(context, uri) { msg ->
                coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
            }
        }
    }

    val pickVideoToConvertLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            val item = MediaItemData(
                id = uri.toString().hashCode().toLong(),
                uri = uri.toString(),
                title = uri.lastPathSegment?.substringAfterLast('/')?.substringBeforeLast('.') ?: "Converted Video",
                artistOrFolder = "Selected File",
                folderName = "Files",
                folderPath = "external",
                mimeType = "video/*",
                kind = MediaKind.VIDEO,
                durationMs = 0L,
                sizeBytes = 0L,
                dateAddedSec = System.currentTimeMillis() / 1000L,
                isExternal = true,
            )
            viewModel.startVideoToAudioConversion(context, item)
        }
    }

    val deleteConfirmLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            viewModel.scanMedia()
            coroutineScope.launch { snackbarHostState.showSnackbar("Deleted") }
        }
    }

    val renameConfirmLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        val uri = pendingRenameUri
        val name = pendingRenameDisplayName
        pendingRenameUri = null
        pendingRenameDisplayName = null
        if (result.resultCode == Activity.RESULT_OK && uri != null && name != null) {
            val ok = MediaFileOperations.applyConfirmedRename(context, uri, name)
            if (ok) {
                viewModel.scanMedia()
                coroutineScope.launch { snackbarHostState.showSnackbar("Renamed") }
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.onPermissionStatusChanged(MediaPermissionHelper.hasMediaAccess(context))
    }

    // Pressing system Back from Music / Playlists / Tools / Settings returns to Videos instead of closing the app.
    BackHandler(enabled = selectedTab != AppTab.VIDEOS && !showVideoFullscreen && !showAudioSheet && !showQueueSheet && !showSleepSheet && !showProAudioSheet && !showLyricsEditor && !showVaultPinDialog) {
        viewModel.selectTab(AppTab.VIDEOS)
    }

    val bottomPaddingForLists = if (showMiniPlayer) 104.dp else 24.dp

    VeloAtmosphereBackground {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 840.dp

            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    if (!useRail && !showVideoFullscreen && !inPipMode) {
                        Column(modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)) {
                            AnimatedVisibility(visible = showMiniPlayer) {
                                MiniPlayerBar(
                                    item = rootPlayback.currentItem,
                                    isPlaying = rootPlayback.isPlaying,
                                    isAudioOnlyMode = rootPlayback.isAudioOnlyMode,
                                    visualizerEnabled = visualizerEnabled,
                                    visualizerFramesFlow = viewModel.visualizerFrames,
                                    positionStateFlow = viewModel.positionState,
                                    isScreenOn = isScreenOn,
                                    onExpand = {
                                        if (rootPlayback.currentItem?.kind == MediaKind.VIDEO && !rootPlayback.isAudioOnlyMode) {
                                            viewModel.playerController.openVideoSurface()
                                        } else {
                                            viewModel.playerController.openAudioSheet()
                                        }
                                    },
                                    onTogglePlayPause = { viewModel.playerController.togglePlayPause() },
                                    onNext = { viewModel.playerController.next() },
                                    onDismiss = { viewModel.playerController.stopAndDismiss() },
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(
                                                Color.Transparent,
                                                MaterialTheme.colorScheme.primary.copy(alpha = 0.52f),
                                                MaterialTheme.colorScheme.secondary.copy(alpha = 0.42f),
                                                Color.Transparent,
                                            ),
                                        ),
                                    ),
                            )
                            val showLabels = rootChrome.showTabLabels
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.94f),
                                tonalElevation = 8.dp,
                                windowInsets = WindowInsets(0, 0, 0, 0),
                            ) {
                                NavigationBarItem(
                                    selected = selectedTab == AppTab.VIDEOS,
                                    onClick = { viewModel.selectTab(AppTab.VIDEOS) },
                                    icon = {
                                        Icon(
                                            if (selectedTab == AppTab.VIDEOS) Icons.Rounded.VideoLibrary else Icons.Outlined.VideoLibrary,
                                            contentDescription = stringResource(R.string.nav_videos),
                                        )
                                    },
                                    label = if (showLabels) { { Text(stringResource(R.string.nav_videos)) } } else null,
                                    alwaysShowLabel = showLabels,
                                    modifier = Modifier.testTag("nav_tab_videos"),
                                )
                                NavigationBarItem(
                                    selected = selectedTab == AppTab.MUSIC,
                                    onClick = { viewModel.selectTab(AppTab.MUSIC) },
                                    icon = {
                                        Icon(
                                            if (selectedTab == AppTab.MUSIC) Icons.Rounded.LibraryMusic else Icons.Outlined.LibraryMusic,
                                            contentDescription = stringResource(R.string.nav_music),
                                        )
                                    },
                                    label = if (showLabels) { { Text(stringResource(R.string.nav_music)) } } else null,
                                    alwaysShowLabel = showLabels,
                                    modifier = Modifier.testTag("nav_tab_music"),
                                )
                                NavigationBarItem(
                                    selected = selectedTab == AppTab.LIBRARY,
                                    onClick = { viewModel.selectTab(AppTab.LIBRARY) },
                                    icon = {
                                        Icon(
                                            if (selectedTab == AppTab.LIBRARY) Icons.Rounded.QueueMusic else Icons.Outlined.QueueMusic,
                                            contentDescription = stringResource(R.string.nav_playlists),
                                        )
                                    },
                                    label = if (showLabels) { { Text(stringResource(R.string.nav_playlists)) } } else null,
                                    alwaysShowLabel = showLabels,
                                    modifier = Modifier.testTag("nav_tab_library"),
                                )
                                NavigationBarItem(
                                    selected = selectedTab == AppTab.TOOLS,
                                    onClick = { viewModel.selectTab(AppTab.TOOLS) },
                                    icon = {
                                        Icon(
                                            if (selectedTab == AppTab.TOOLS) Icons.Rounded.Equalizer else Icons.Outlined.Equalizer,
                                            contentDescription = stringResource(R.string.nav_tools),
                                        )
                                    },
                                    label = if (showLabels) { { Text(stringResource(R.string.nav_tools)) } } else null,
                                    alwaysShowLabel = showLabels,
                                    modifier = Modifier.testTag("nav_tab_tools"),
                                )
                                NavigationBarItem(
                                    selected = selectedTab == AppTab.SETTINGS,
                                    onClick = { viewModel.selectTab(AppTab.SETTINGS) },
                                    icon = {
                                        Icon(
                                            if (selectedTab == AppTab.SETTINGS) Icons.Rounded.Settings else Icons.Outlined.Settings,
                                            contentDescription = stringResource(R.string.nav_settings),
                                        )
                                    },
                                    label = if (showLabels) { { Text(stringResource(R.string.nav_settings)) } } else null,
                                    alwaysShowLabel = showLabels,
                                    modifier = Modifier.testTag("nav_tab_settings"),
                                )
                            }
                        }
                    }
                },
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    if (useRail && !showVideoFullscreen && !inPipMode) {
                        NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                            NavigationRailItem(
                                selected = selectedTab == AppTab.VIDEOS,
                                onClick = { viewModel.selectTab(AppTab.VIDEOS) },
                                icon = { Icon(Icons.Rounded.VideoLibrary, null) },
                                label = { Text(stringResource(R.string.nav_videos)) },
                            )
                            NavigationRailItem(
                                selected = selectedTab == AppTab.MUSIC,
                                onClick = { viewModel.selectTab(AppTab.MUSIC) },
                                icon = { Icon(Icons.Rounded.LibraryMusic, null) },
                                label = { Text(stringResource(R.string.nav_music)) },
                            )
                            NavigationRailItem(
                                selected = selectedTab == AppTab.LIBRARY,
                                onClick = { viewModel.selectTab(AppTab.LIBRARY) },
                                icon = { Icon(Icons.Rounded.QueueMusic, null) },
                                label = { Text(stringResource(R.string.nav_playlists)) },
                            )
                            NavigationRailItem(
                                selected = selectedTab == AppTab.TOOLS,
                                onClick = { viewModel.selectTab(AppTab.TOOLS) },
                                icon = { Icon(Icons.Rounded.Equalizer, null) },
                                label = { Text(stringResource(R.string.nav_tools)) },
                            )
                            NavigationRailItem(
                                selected = selectedTab == AppTab.SETTINGS,
                                onClick = { viewModel.selectTab(AppTab.SETTINGS) },
                                icon = { Icon(Icons.Rounded.Settings, null) },
                                label = { Text(stringResource(R.string.nav_settings)) },
                            )
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                        val contentModifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 880.dp)
                            .align(Alignment.TopCenter)

                        when (selectedTab) {
                            AppTab.VIDEOS -> VideosTabHost(
                                viewModel = viewModel,
                                safeModeEnabled = safeModeEnabled,
                                bottomContentPadding = bottomPaddingForLists,
                                snackbarHostState = snackbarHostState,
                                onRequestPermission = {
                                    viewModel.isRequestingPermission = true
                                    permissionLauncher.launch(MediaPermissionHelper.requiredLaunchPermissions())
                                },
                                onOpenFile = { openMediaLauncher.launch(arrayOf("video/*", "audio/*")) },
                                onShowInfo = { mediaInfoItem = it },
                                onRename = { renameTargetItem = it },
                                onLaunchDeleteConfirm = { intentSender ->
                                    runCatching {
                                        deleteConfirmLauncher.launch(
                                            IntentSenderRequest.Builder(intentSender).build(),
                                        )
                                    }.onFailure {
                                        coroutineScope.launch { snackbarHostState.showSnackbar("Delete confirmation failed") }
                                    }
                                },
                                modifier = contentModifier,
                            )

                            AppTab.MUSIC -> MusicTabHost(
                                viewModel = viewModel,
                                currentItemUri = rootPlayback.currentItem?.uri,
                                isPlaying = rootPlayback.isPlaying,
                                bottomContentPadding = bottomPaddingForLists,
                                snackbarHostState = snackbarHostState,
                                onRequestPermission = {
                                    viewModel.isRequestingPermission = true
                                    permissionLauncher.launch(MediaPermissionHelper.requiredLaunchPermissions())
                                },
                                onOpenFile = { openMediaLauncher.launch(arrayOf("audio/*", "video/*")) },
                                onOpenSleepTimer = { showSleepSheet = true },
                                modifier = contentModifier,
                            )

                            AppTab.LIBRARY -> LibraryTabHost(
                                viewModel = viewModel,
                                bottomContentPadding = bottomPaddingForLists,
                                snackbarHostState = snackbarHostState,
                                onRequestVaultAuth = { hasPin ->
                                    vaultDialogSetupMode = !hasPin
                                    showVaultPinDialog = true
                                },
                                modifier = contentModifier,
                            )

                            AppTab.TOOLS -> ToolsTabHost(
                                viewModel = viewModel,
                                isPlaying = rootPlayback.isPlaying,
                                visualizerEnabled = visualizerEnabled,
                                isScreenOn = isScreenOn,
                                bottomContentPadding = bottomPaddingForLists,
                                onPickVideoToConvert = { pickVideoToConvertLauncher.launch(arrayOf("video/*")) },
                                onOpenSleepTimer = { showSleepSheet = true },
                                modifier = contentModifier,
                            )

                            AppTab.SETTINGS -> SettingsTabHost(
                                viewModel = viewModel,
                                safeModeEnabled = safeModeEnabled,
                                visualizerEnabled = visualizerEnabled,
                                isPlaying = rootPlayback.isPlaying,
                                isScreenOn = isScreenOn,
                                bottomContentPadding = bottomPaddingForLists,
                                snackbarHostState = snackbarHostState,
                                onRequestAllFilesAccess = {
                                    pendingHiddenAccessRescan = true
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                        val opened = runCatching {
                                            val intent = Intent(
                                                Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                                                Uri.parse("package:${context.packageName}"),
                                            )
                                            context.startActivity(intent)
                                        }.isSuccess
                                        if (!opened) {
                                            runCatching {
                                                context.startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
                                            }
                                        }
                                    } else {
                                        permissionLauncher.launch(MediaPermissionHelper.requiredLaunchPermissions())
                                    }
                                },
                                onSetupVaultPin = {
                                    vaultDialogSetupMode = true
                                    showVaultPinDialog = true
                                },
                                onOpenNetworkStream = { showNetworkStreamDialog = true },
                                onImportM3u = {
                                    runCatching {
                                        importM3uLauncher.launch(
                                            arrayOf("audio/x-mpegurl", "application/vnd.apple.mpegurl", "text/plain", "*/*"),
                                        )
                                    }
                                },
                                onExportM3u = {
                                    runCatching { exportM3uLauncher.launch("veloplay_library.m3u8") }
                                },
                                onOpenHistory = { showHistoryDialog = true },
                                onOpenRecycleBin = { showRecycleBinDialog = true },
                                onOpenDuplicateFinder = {
                                    viewModel.runDuplicateScan()
                                    showDuplicateDialog = true
                                },
                                onOpenCarMode = { showCarMode = true },
                                modifier = contentModifier,
                            )
                        }

                        if (useRail && showMiniPlayer) {
                            MiniPlayerBar(
                                item = rootPlayback.currentItem,
                                isPlaying = rootPlayback.isPlaying,
                                isAudioOnlyMode = rootPlayback.isAudioOnlyMode,
                                visualizerEnabled = visualizerEnabled,
                                visualizerFramesFlow = viewModel.visualizerFrames,
                                positionStateFlow = viewModel.positionState,
                                isScreenOn = isScreenOn,
                                onExpand = {
                                    if (rootPlayback.currentItem?.kind == MediaKind.VIDEO && !rootPlayback.isAudioOnlyMode) {
                                        viewModel.playerController.openVideoSurface()
                                    } else {
                                        viewModel.playerController.openAudioSheet()
                                    }
                                },
                                onTogglePlayPause = { viewModel.playerController.togglePlayPause() },
                                onNext = { viewModel.playerController.next() },
                                onDismiss = { viewModel.playerController.stopAndDismiss() },
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .widthIn(max = 680.dp),
                            )
                        }
                    }
                }
            }

            // In-App Live Notch Media Pill (Dynamic-Island style near status bar / punch-hole)
            AnimatedVisibility(
                visible = showLiveNotchPill,
                enter = slideInVertically { -it } + fadeIn(),
                exit = slideOutVertically { -it } + fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .displayCutoutPadding()
                    .statusBarsPadding()
                    .padding(top = 6.dp),
            ) {
                LiveNotchPillHost(
                    viewModel = viewModel,
                    item = rootPlayback.currentItem,
                    isPlaying = rootPlayback.isPlaying,
                    isAudioOnlyMode = rootPlayback.isAudioOnlyMode,
                    isScreenOn = isScreenOn,
                )
            }

            // Draggable Floating Mini Video Popup Window (Playit / MX style)
            if (showFloatingPopup) {
                FloatingPopupHost(
                    viewModel = viewModel,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 16.dp, bottom = 92.dp),
                )
            }

            // Full-Screen Audio Player Sheet
            AnimatedVisibility(
                visible = showAudioSheet,
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut(),
            ) {
                AudioPlayerOverlayHost(
                    viewModel = viewModel,
                    visualizerEnabled = visualizerEnabled,
                    isScreenOn = isScreenOn,
                    onOpenLyricsEditor = { showLyricsEditor = true },
                    onOpenQueue = { showQueueSheet = true },
                    onOpenEqualizer = { showProAudioSheet = true },
                    onOpenSleepTimer = { showSleepSheet = true },
                )
            }

            // Full-Screen Video Player Overlay
            AnimatedVisibility(
                visible = showVideoFullscreen,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                VideoPlayerOverlayHost(
                    viewModel = viewModel,
                    inPipMode = inPipMode,
                    snackbarHostState = snackbarHostState,
                    onShowMediaInfo = { mediaInfoItem = rootPlayback.currentItem },
                    onEnterPip = onEnterPip,
                    onPickSubtitleFile = {
                        openSubtitleLauncher.launch(
                            arrayOf(
                                "application/x-subrip",
                                "text/vtt",
                                "text/x-ssa",
                                "text/x-ass",
                                "text/plain",
                                "application/octet-stream",
                            ),
                        )
                    },
                    onOpenProAudio = { showProAudioSheet = true },
                    onOpenQueue = { showQueueSheet = true },
                    onOpenSleepTimer = { showSleepSheet = true },
                )
            }

            // Custom Hardware Volume HUD Overlay (above Video and Audio players)
            if ((showVideoFullscreen || showAudioSheet) && rootChrome.customVolumeHudEnabled && !inPipMode) {
                CustomVolumeHudHost(
                    viewModel = viewModel,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .displayCutoutPadding()
                        .statusBarsPadding()
                        .padding(top = 68.dp),
                )
            }

            // Branded Islamic Emerald & Gold Splash Screen
            AnimatedVisibility(
                visible = showSplash,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                BrandSplashScreen(appLogoOption = rootChrome.appLogoOption)
            }
        }
    }

    pendingPlaylistItem?.let { item ->
        val playlists by viewModel.playlists.collectAsStateWithLifecycle()
        AddToPlaylistSheet(
            item = item,
            playlists = playlists,
            onSelectPlaylist = { plId ->
                viewModel.addItemToPlaylist(plId, item)
                coroutineScope.launch { snackbarHostState.showSnackbar("Added to playlist") }
            },
            onCreateNewPlaylist = { name ->
                viewModel.createPlaylist(name, item)
                coroutineScope.launch { snackbarHostState.showSnackbar("Playlist created") }
            },
            onDismiss = { viewModel.dismissAddToPlaylist() },
        )
    }

    if (showQueueSheet) {
        val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
        QueueBottomSheet(
            queue = playbackState.queue,
            currentIndex = playbackState.currentIndex,
            onSelect = {
                viewModel.playerController.jumpToQueueIndex(it)
                showQueueSheet = false
            },
            onRemove = { viewModel.playerController.removeFromQueue(it) },
            onMove = { from, to -> viewModel.playerController.moveQueueItem(from, to) },
            onDismiss = { showQueueSheet = false },
        )
    }

    if (showSleepSheet) {
        val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
        SleepTimerSheet(
            remainingSec = playbackState.sleepTimerRemainingSec,
            sleepAtEndOfTrack = playbackState.sleepAtEndOfTrack,
            onSelectMinutes = { mins ->
                viewModel.playerController.startSleepTimer(mins)
                coroutineScope.launch { snackbarHostState.showSnackbar("Sleep timer set for $mins min") }
            },
            onToggleEndOfTrack = { enabled ->
                viewModel.playerController.setSleepAtEndOfTrack(enabled)
            },
            onCancel = { viewModel.playerController.cancelSleepTimer() },
            onDismiss = { showSleepSheet = false },
        )
    }

    if (showProAudioSheet) {
        val eqState by viewModel.equalizerState.collectAsStateWithLifecycle()
        val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
        ProAudioBottomSheet(
            eqState = eqState,
            isMuted = playbackState.isMuted,
            skipSilence = playbackState.skipSilence,
            pitch = playbackState.pitch,
            onBoostChange = { viewModel.setVolumeBoostPercent(it) },
            onBoostDrag = { viewModel.dragVolumeBoostPercent(it) },
            onBoostCommit = { viewModel.commitVolumeBoostPercent(it) },
            onEqDrag = { viewModel.dragEqualizerState(it) },
            onEqCommit = { viewModel.commitDraggedEqualizerState(it) },
            onToggleMute = { viewModel.playerController.toggleMute() },
            onToggleEq = { viewModel.setEqualizerEnabled(it) },
            onSelectPreset = { viewModel.selectEqualizerPreset(it) },
            onUpdateBand = { idx, db -> viewModel.updateEqualizerBand(idx, db) },
            onUpdateBass = { viewModel.updateBassBoost(it) },
            onUpdateVirtualizer = { viewModel.updateVirtualizer(it) },
            onUpdatePreamp = { viewModel.updatePreampDb(it) },
            onSelectReverb = { viewModel.updateReverbPreset(it) },
            onToggleVoiceClarity = { viewModel.toggleVoiceClarity(it) },
            onToggleNightMode = { viewModel.toggleNightMode(it) },
            onToggleSkipSilence = { viewModel.playerController.setSkipSilence(it) },
            onPitchChange = { viewModel.playerController.setPitch(it) },
            onResetEq = { viewModel.resetEqualizer() },
            onPersistEqNow = { viewModel.persistEqualizerNow() },
            onDismiss = { showProAudioSheet = false },
        )
    }

    if (showLyricsEditor) {
        val current = rootPlayback.currentItem
        if (current != null) {
            val mediaTagsMap by viewModel.mediaTagsMap.collectAsStateWithLifecycle()
            LyricsTagEditorSheet(
                item = current,
                existingTag = mediaTagsMap[current.uri],
                onSave = { tag ->
                    viewModel.saveMediaTag(tag)
                    coroutineScope.launch { snackbarHostState.showSnackbar("Lyrics & tags saved") }
                },
                onDismiss = { showLyricsEditor = false },
            )
        }
    }

    if (showVaultPinDialog) {
        val vaultBiometricEnabled by viewModel.vaultBiometricEnabled.collectAsStateWithLifecycle()
        VaultPinDialog(
            isSettingUp = vaultDialogSetupMode,
            biometricEnabled = vaultBiometricEnabled,
            onSetPin = { pin -> viewModel.setVaultPin(pin) },
            onVerifyPin = { pin -> viewModel.verifyVaultPin(pin) },
            onBiometricUnlocked = {
                viewModel.setVaultUnlocked(true)
                showVaultPinDialog = false
            },
            onDismiss = { showVaultPinDialog = false },
        )
    }

    mediaInfoItem?.let { infoItem ->
        val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
        val isActive = playbackState.currentItem?.uri == infoItem.uri
        MediaInfoDialog(
            item = infoItem,
            videoCodecOverride = if (isActive) playbackState.activeVideoCodec else null,
            audioCodecOverride = if (isActive) playbackState.activeAudioCodec else null,
            hdrLabelOverride = if (isActive) playbackState.hdrFormatLabel else null,
            bitrateKbpsOverride = if (isActive) playbackState.activeBitrateKbps else 0,
            onDismiss = { mediaInfoItem = null },
        )
    }

    renameTargetItem?.let { target ->
        RenameMediaDialog(
            currentTitle = target.title,
            onConfirm = { newName ->
                renameTargetItem = null
                when (val out = MediaFileOperations.renameMedia(context, target, newName)) {
                    is MediaFileOperations.RenameOutcome.Renamed -> {
                        viewModel.scanMedia()
                        coroutineScope.launch { snackbarHostState.showSnackbar("Renamed to ${out.newTitle}") }
                    }
                    is MediaFileOperations.RenameOutcome.NeedsUserConfirmation -> {
                        pendingRenameUri = runCatching { Uri.parse(target.uri) }.getOrNull()
                        pendingRenameDisplayName = out.pendingDisplayName
                        runCatching {
                            renameConfirmLauncher.launch(
                                IntentSenderRequest.Builder(out.intentSender).build(),
                            )
                        }.onFailure {
                            coroutineScope.launch { snackbarHostState.showSnackbar("Rename confirmation failed") }
                        }
                    }
                    is MediaFileOperations.RenameOutcome.Failed -> {
                        coroutineScope.launch { snackbarHostState.showSnackbar(out.reason) }
                    }
                }
            },
            onDismiss = { renameTargetItem = null },
        )
    }

    crashReportText?.let { report ->
        AlertDialog(
            onDismissRequest = { crashReportText = null },
            title = { Text("Previous Crash Report") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(280.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    Text(
                        text = report,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        clipboardManager.setText(AnnotatedString(report))
                        coroutineScope.launch {
                            snackbarHostState.showSnackbar("Crash report copied")
                        }
                    },
                    modifier = Modifier.testTag("crash_report_copy_btn"),
                ) {
                    Text("Copy")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        VeloPlayApp.clearLastCrash(context)
                        crashReportText = null
                    },
                    modifier = Modifier.testTag("crash_report_clear_btn"),
                ) {
                    Text("Clear")
                }
            },
        )
    }

    if (crashReportText == null && anrReportText != null) {
        val report = anrReportText!!
        AlertDialog(
            onDismissRequest = { anrReportText = null },
            title = { Text("App Hang (ANR) Report") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    Text(
                        text = report,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        clipboardManager.setText(AnnotatedString(report))
                        coroutineScope.launch {
                            snackbarHostState.showSnackbar("ANR report copied")
                        }
                    },
                    modifier = Modifier.testTag("anr_report_copy_btn"),
                ) {
                    Text("Copy")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        VeloPlayApp.clearLastAnr(context)
                        anrReportText = null
                    },
                    modifier = Modifier.testTag("anr_report_clear_btn"),
                ) {
                    Text("Clear")
                }
            },
        )
    }

    if (showNetworkStreamDialog) {
        val streamHistory by viewModel.streamHistory.collectAsStateWithLifecycle()
        NetworkStreamDialog(
            history = streamHistory,
            onPlayUrl = { url, title -> viewModel.playStreamUrl(url, title) },
            onDeleteHistory = { url -> viewModel.deleteStreamHistory(url) },
            onDismiss = { showNetworkStreamDialog = false },
        )
    }

    if (showRecycleBinDialog) {
        val recycleBinItems by viewModel.recycleBinItems.collectAsStateWithLifecycle()
        RecycleBinDialog(
            items = recycleBinItems,
            onRestore = { uri ->
                viewModel.restoreFromRecycleBin(uri)
                coroutineScope.launch { snackbarHostState.showSnackbar("Item restored") }
            },
            onEmpty = {
                viewModel.emptyRecycleBin()
                coroutineScope.launch { snackbarHostState.showSnackbar("Recycle bin emptied") }
            },
            onDismiss = { showRecycleBinDialog = false },
        )
    }

    if (showHistoryDialog) {
        val playbackHistory by viewModel.playbackHistory.collectAsStateWithLifecycle()
        PlaybackHistoryDialog(
            items = playbackHistory,
            onPlayUri = { uri -> viewModel.playUriFromLibrary(uri) },
            onClearHistory = {
                viewModel.clearHistory()
                coroutineScope.launch { snackbarHostState.showSnackbar("History cleared") }
            },
            onDismiss = { showHistoryDialog = false },
        )
    }

    if (showDuplicateDialog) {
        val duplicateGroups by viewModel.duplicateGroups.collectAsStateWithLifecycle()
        DuplicateFilesDialog(
            groups = duplicateGroups,
            onPlayItem = { item ->
                showDuplicateDialog = false
                viewModel.playerController.playSingle(item)
            },
            onMoveToRecycleBin = { item ->
                viewModel.moveToRecycleBin(item)
                viewModel.runDuplicateScan()
                coroutineScope.launch { snackbarHostState.showSnackbar("Moved to Recycle Bin") }
            },
            onDismiss = { showDuplicateDialog = false },
        )
    }

    if (showCarMode) {
        val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
        CarModeScreen(
            playbackState = playbackState,
            positionStateFlow = viewModel.positionState,
            onTogglePlayPause = { viewModel.playerController.togglePlayPause() },
            onPrevious = { viewModel.playerController.previous() },
            onNext = { viewModel.playerController.next() },
            onSeekBack = { viewModel.playerController.seekBy(-10_000L) },
            onSeekForward = { viewModel.playerController.seekBy(10_000L) },
            onClose = { showCarMode = false },
        )
    }
}

@Composable
private fun AnrEventObserver(
    context: Context,
    onNewAnrReport: (String) -> Unit,
) {
    val anrEventVersion by VeloPlayApp.anrEventVersion.collectAsStateWithLifecycle()
    LaunchedEffect(anrEventVersion) {
        if (anrEventVersion > 0L) {
            val loaded = withContext(Dispatchers.IO) {
                VeloPlayApp.readLastAnr(context)
            }
            if (!loaded.isNullOrBlank()) {
                onNewAnrReport(loaded)
            }
        }
    }
}

@Composable
private fun ShakeToSkipEffect(
    context: Context,
    onSkipNext: () -> Unit,
) {
    val shakeDetector = remember(context) {
        ShakeToSkipDetector(context) { onSkipNext() }
    }
    DisposableEffect(shakeDetector) {
        shakeDetector.start()
        onDispose { shakeDetector.stop() }
    }
}

@Composable
private fun VideosTabHost(
    viewModel: MainViewModel,
    safeModeEnabled: Boolean,
    bottomContentPadding: Dp,
    snackbarHostState: SnackbarHostState,
    onRequestPermission: () -> Unit,
    onOpenFile: () -> Unit,
    onShowInfo: (MediaItemData) -> Unit,
    onRename: (MediaItemData) -> Unit,
    onLaunchDeleteConfirm: (android.content.IntentSender) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val libraryState by viewModel.libraryState.collectAsStateWithLifecycle()
    val favoriteUris by viewModel.favoriteUris.collectAsStateWithLifecycle()

    VideosScreen(
        libraryState = libraryState,
        favoriteUris = favoriteUris,
        bottomContentPadding = bottomContentPadding,
        onRequestPermission = onRequestPermission,
        onOpenFile = onOpenFile,
        onOpenStreamUrl = { viewModel.openStreamUrl(it) },
        onRescan = { viewModel.scanMedia() },
        onSearchChange = { viewModel.updateSearchQuery(it) },
        onSortSelect = { viewModel.updateSortOption(it) },
        onToggleLayout = { viewModel.toggleVideoLayout() },
        onPlayQueue = { items, idx, openVideo ->
            viewModel.playerController.playQueue(
                items = items,
                startIndex = idx,
                openVideoFullscreen = openVideo,
                openAudioSheet = false,
            )
            if (!openVideo) {
                coroutineScope.launch {
                    snackbarHostState.showSnackbar("Playing as background audio")
                }
            }
        },
        onToggleFavorite = { viewModel.toggleFavorite(it) },
        onAddToPlaylist = { viewModel.requestAddToPlaylist(it) },
        onAddToQueue = {
            viewModel.playerController.addToQueue(it)
            coroutineScope.launch { snackbarHostState.showSnackbar("Added to queue") }
        },
        onLockToVault = { item ->
            viewModel.lockMedia(item)
            coroutineScope.launch { snackbarHostState.showSnackbar("Moved to Private Vault") }
        },
        onShare = { item ->
            if (!MediaFileOperations.shareMedia(context, item)) {
                coroutineScope.launch { snackbarHostState.showSnackbar("Unable to share this item") }
            }
        },
        onShowInfo = onShowInfo,
        onRename = onRename,
        onDelete = { item ->
            when (val out = MediaFileOperations.deleteMedia(context, item)) {
                is MediaFileOperations.DeleteOutcome.Deleted -> {
                    viewModel.scanMedia()
                    coroutineScope.launch { snackbarHostState.showSnackbar("Deleted") }
                }
                is MediaFileOperations.DeleteOutcome.NeedsUserConfirmation -> {
                    onLaunchDeleteConfirm(out.intentSender)
                }
                is MediaFileOperations.DeleteOutcome.Failed -> {
                    coroutineScope.launch { snackbarHostState.showSnackbar(out.reason) }
                }
            }
        },
        onOpenSettings = { viewModel.selectTab(AppTab.SETTINGS) },
        safeModeEnabled = safeModeEnabled,
        onTurnSafeModeFeaturesBackOn = {
            viewModel.turnFeaturesBackOn()
            coroutineScope.launch {
                snackbarHostState.showSnackbar("Safe Mode off — features restored")
            }
        },
        modifier = modifier,
    )
}

@Composable
private fun MusicTabHost(
    viewModel: MainViewModel,
    currentItemUri: String?,
    isPlaying: Boolean,
    bottomContentPadding: Dp,
    snackbarHostState: SnackbarHostState,
    onRequestPermission: () -> Unit,
    onOpenFile: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val coroutineScope = rememberCoroutineScope()
    val libraryState by viewModel.libraryState.collectAsStateWithLifecycle()
    val favoriteUris by viewModel.favoriteUris.collectAsStateWithLifecycle()
    val sleepTimerActiveFlow = remember(viewModel.playbackState) {
        viewModel.playbackState
            .map { it.sleepTimerRemainingSec > 0 || it.sleepAtEndOfTrack }
            .distinctUntilChanged()
    }
    val sleepTimerActive by sleepTimerActiveFlow.collectAsStateWithLifecycle(initialValue = false)

    MusicScreen(
        libraryState = libraryState,
        currentItemUri = currentItemUri,
        isPlaying = isPlaying,
        sleepTimerActive = sleepTimerActive,
        favoriteUris = favoriteUris,
        bottomContentPadding = bottomContentPadding,
        onRequestPermission = onRequestPermission,
        onOpenFile = onOpenFile,
        onSearchChange = { viewModel.updateSearchQuery(it) },
        onPlayQueue = { items, idx ->
            viewModel.playerController.playQueue(
                items = items,
                startIndex = idx,
                openVideoFullscreen = false,
                openAudioSheet = true,
            )
        },
        onToggleFavorite = { viewModel.toggleFavorite(it) },
        onAddToPlaylist = { viewModel.requestAddToPlaylist(it) },
        onAddToQueue = {
            viewModel.playerController.addToQueue(it)
            coroutineScope.launch { snackbarHostState.showSnackbar("Added to queue") }
        },
        onLockToVault = { item ->
            viewModel.lockMedia(item)
            coroutineScope.launch { snackbarHostState.showSnackbar("Moved to Private Vault") }
        },
        onOpenEqualizer = { viewModel.selectTab(AppTab.TOOLS) },
        onOpenSleepTimer = onOpenSleepTimer,
        onOpenSettings = { viewModel.selectTab(AppTab.SETTINGS) },
        modifier = modifier,
    )
}

@Composable
private fun LibraryTabHost(
    viewModel: MainViewModel,
    bottomContentPadding: Dp,
    snackbarHostState: SnackbarHostState,
    onRequestVaultAuth: (hasPin: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val coroutineScope = rememberCoroutineScope()
    val libraryState by viewModel.libraryState.collectAsStateWithLifecycle()
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val lockedMedia by viewModel.lockedMedia.collectAsStateWithLifecycle()
    val hasVaultPin by viewModel.hasVaultPin.collectAsStateWithLifecycle()
    val isVaultUnlocked by viewModel.isVaultUnlocked.collectAsStateWithLifecycle()

    LibraryScreen(
        favorites = favorites,
        recentlyPlayed = libraryState.recentlyPlayed,
        playlists = playlists,
        lockedMedia = lockedMedia,
        hasVaultPin = hasVaultPin,
        isVaultUnlocked = isVaultUnlocked,
        bottomContentPadding = bottomContentPadding,
        observePlaylistItems = { id -> viewModel.observePlaylistItems(id) },
        onCreatePlaylist = { viewModel.createPlaylist(it) },
        onDeletePlaylist = { viewModel.deletePlaylist(it) },
        onRemoveFromPlaylist = { plId, uri -> viewModel.removeItemFromPlaylist(plId, uri) },
        onToggleFavorite = { viewModel.toggleFavorite(it) },
        onRequestVaultAuth = { onRequestVaultAuth(hasVaultPin) },
        onLockVault = { viewModel.setVaultUnlocked(false) },
        onUnlockMedia = { uri ->
            viewModel.unlockMedia(uri)
            coroutineScope.launch { snackbarHostState.showSnackbar("Restored from Vault") }
        },
        onPlayQueue = { items, idx ->
            val target = items.getOrNull(idx)
            viewModel.playerController.playQueue(
                items = items,
                startIndex = idx,
                openVideoFullscreen = target?.kind == MediaKind.VIDEO,
                openAudioSheet = target?.kind == MediaKind.AUDIO,
            )
        },
        modifier = modifier,
    )
}

@Composable
private fun ToolsTabHost(
    viewModel: MainViewModel,
    isPlaying: Boolean,
    visualizerEnabled: Boolean,
    isScreenOn: Boolean,
    bottomContentPadding: Dp,
    onPickVideoToConvert: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val eqState by viewModel.equalizerState.collectAsStateWithLifecycle()
    val libraryState by viewModel.libraryState.collectAsStateWithLifecycle()
    val conversionState by viewModel.conversionState.collectAsStateWithLifecycle()
    val visualizerStyle by viewModel.visualizerStyle.collectAsStateWithLifecycle()
    val visualizerSensitivity by viewModel.visualizerSensitivity.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()

    ToolsScreen(
        eqState = eqState,
        isPlaying = isPlaying,
        isMuted = playbackState.isMuted,
        skipSilence = playbackState.skipSilence,
        pitch = playbackState.pitch,
        sleepTimerRemainingSec = playbackState.sleepTimerRemainingSec,
        sleepAtEndOfTrack = playbackState.sleepAtEndOfTrack,
        videos = libraryState.videos,
        conversionState = conversionState,
        visualizerEnabled = visualizerEnabled,
        visualizerStyle = visualizerStyle,
        visualizerSensitivity = visualizerSensitivity,
        visualizerFramesFlow = viewModel.visualizerFrames,
        isScreenOn = isScreenOn,
        bottomContentPadding = bottomContentPadding,
        onBoostChange = { viewModel.setVolumeBoostPercent(it) },
        onBoostDrag = { viewModel.dragVolumeBoostPercent(it) },
        onBoostCommit = { viewModel.commitVolumeBoostPercent(it) },
        onEqDrag = { viewModel.dragEqualizerState(it) },
        onEqCommit = { viewModel.commitDraggedEqualizerState(it) },
        onToggleMute = { viewModel.playerController.toggleMute() },
        onToggleEq = { viewModel.setEqualizerEnabled(it) },
        onSelectPreset = { viewModel.selectEqualizerPreset(it) },
        onUpdateBand = { idx, db -> viewModel.updateEqualizerBand(idx, db) },
        onUpdateBass = { viewModel.updateBassBoost(it) },
        onUpdateVirtualizer = { viewModel.updateVirtualizer(it) },
        onUpdatePreamp = { viewModel.updatePreampDb(it) },
        onSelectReverb = { viewModel.updateReverbPreset(it) },
        onToggleVoiceClarity = { viewModel.toggleVoiceClarity(it) },
        onToggleNightMode = { viewModel.toggleNightMode(it) },
        onToggleSkipSilence = { viewModel.playerController.setSkipSilence(it) },
        onPitchChange = { viewModel.playerController.setPitch(it) },
        onResetEq = { viewModel.resetEqualizer() },
        onStartConvertVideo = { item -> viewModel.startVideoToAudioConversion(context, item) },
        onPickVideoToConvert = onPickVideoToConvert,
        onCancelConversion = { viewModel.cancelConversion() },
        onResetConversion = { viewModel.resetConversionState() },
        onPlayConvertedAudio = { result ->
            runCatching { Uri.parse(result.outputUri) }.getOrNull()?.let { parsed ->
                viewModel.openExternalUri(parsed, forceKind = MediaKind.AUDIO)
            }
        },
        onOpenSleepTimer = onOpenSleepTimer,
        onOpenSettings = { viewModel.selectTab(AppTab.SETTINGS) },
        onPersistEqNow = { viewModel.persistEqualizerNow() },
        modifier = modifier,
    )
}

@Composable
private fun SettingsTabHost(
    viewModel: MainViewModel,
    safeModeEnabled: Boolean,
    visualizerEnabled: Boolean,
    isPlaying: Boolean,
    isScreenOn: Boolean,
    bottomContentPadding: Dp,
    snackbarHostState: SnackbarHostState,
    onRequestAllFilesAccess: () -> Unit,
    onSetupVaultPin: () -> Unit,
    onOpenNetworkStream: () -> Unit,
    onImportM3u: () -> Unit,
    onExportM3u: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenRecycleBin: () -> Unit,
    onOpenDuplicateFinder: () -> Unit,
    onOpenCarMode: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val libraryState by viewModel.libraryState.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val subtitleDefaults by viewModel.subtitleDefaults.collectAsStateWithLifecycle()
    val resumeEnabled by viewModel.resumeEnabled.collectAsStateWithLifecycle()
    val defaultSpeed by viewModel.defaultSpeed.collectAsStateWithLifecycle()
    val doubleTapSeekSec by viewModel.doubleTapSeekSec.collectAsStateWithLifecycle()
    val longPressSpeed by viewModel.longPressSpeed.collectAsStateWithLifecycle()
    val useTextureView by viewModel.useTextureView.collectAsStateWithLifecycle()
    val audioTapMode by viewModel.audioTapMode.collectAsStateWithLifecycle()
    val visualizerStyle by viewModel.visualizerStyle.collectAsStateWithLifecycle()
    val visualizerSensitivity by viewModel.visualizerSensitivity.collectAsStateWithLifecycle()
    val playbackPrefs by viewModel.playbackPreferences.collectAsStateWithLifecycle()
    val hasVaultPin by viewModel.hasVaultPin.collectAsStateWithLifecycle()
    val vaultBiometricEnabled by viewModel.vaultBiometricEnabled.collectAsStateWithLifecycle()
    val selfTestState by viewModel.selfTestState.collectAsStateWithLifecycle()
    val thumbnailCacheBytes by viewModel.thumbnailCacheBytes.collectAsStateWithLifecycle()
    val crossfadeStatusFlow = remember(viewModel.playbackState) {
        viewModel.playbackState.map { it.crossfadeStatus }.distinctUntilChanged()
    }
    val crossfadeStatus by crossfadeStatusFlow.collectAsStateWithLifecycle(initialValue = "Off")

    val diagnosticsSnapshot = remember(
        libraryState.videos.size,
        libraryState.audioTracks.size,
        safeModeEnabled,
    ) {
        viewModel.collectDiagnostics(context)
    }

    SettingsScreen(
        themeMode = themeMode,
        subtitleSettings = subtitleDefaults,
        resumeEnabled = resumeEnabled,
        defaultSpeed = defaultSpeed,
        doubleTapSeekSec = doubleTapSeekSec,
        longPressSpeed = longPressSpeed,
        useTextureView = useTextureView,
        audioTapMode = audioTapMode,
        visualizerEnabled = visualizerEnabled,
        visualizerStyle = visualizerStyle,
        visualizerSensitivity = visualizerSensitivity,
        visualizerFramesFlow = viewModel.visualizerFrames,
        isScreenOn = isScreenOn,
        isPlaying = isPlaying,
        playbackPrefs = playbackPrefs,
        crossfadeStatus = crossfadeStatus,
        canPostPromotedLiveUpdates = viewModel.canPostPromotedLiveUpdates(),
        hasVaultPin = hasVaultPin,
        vaultBiometricEnabled = vaultBiometricEnabled,
        thumbnailCacheBytes = thumbnailCacheBytes,
        bottomContentPadding = bottomContentPadding,
        onSelectTheme = { viewModel.setThemeMode(it) },
        onSelectAccentColor = { viewModel.setAccentColor(it) },
        onToggleDynamicColor = { viewModel.setDynamicColorEnabled(it) },
        onSelectFontSizeScale = { viewModel.setFontSizeScale(it) },
        onToggleBoldText = { viewModel.setBoldTextEnabled(it) },
        onToggleShowTabLabels = { viewModel.setShowTabLabels(it) },
        onSelectAppLanguage = { viewModel.setAppLanguage(it) },
        onSelectAppLogo = { opt ->
            viewModel.setAppLogoOption(opt)
            coroutineScope.launch { snackbarHostState.showSnackbar("App logo switched to ${opt.label}") }
        },
        onSelectHdrMode = { viewModel.setHdrMode(it) },
        onSelectDecoderMode = { mode ->
            viewModel.setDecoderMode(mode)
            coroutineScope.launch { snackbarHostState.showSnackbar("Decoder set to ${mode.label}") }
        },
        onSelectHudStyle = { viewModel.setHudStyle(it) },
        onToggleShowHiddenFiles = { enabled ->
            viewModel.setShowHiddenFiles(enabled)
            if (enabled && !HiddenMediaScanner.hasAllFilesAccess(context)) {
                onRequestAllFilesAccess()
            } else {
                coroutineScope.launch {
                    snackbarHostState.showSnackbar(
                        if (enabled) "Showing hidden folders in the Folders tab"
                        else "Hidden folders excluded",
                    )
                }
            }
        },
        onToggleBackgroundAudio = { viewModel.setBackgroundAudioEnabled(it) },
        onToggleReplayGain = { viewModel.setReplayGainEnabled(it) },
        onToggleVisualizer = { viewModel.setVisualizerEnabled(it) },
        onSelectVisualizerStyle = { viewModel.setVisualizerStyle(it) },
        onVisualizerSensitivityChange = { viewModel.setVisualizerSensitivity(it) },
        onTogglePlayWithOtherApps = { enabled ->
            viewModel.setPlayWithOtherApps(enabled)
            coroutineScope.launch {
                snackbarHostState.showSnackbar(
                    if (enabled) "Audio mixing enabled (plays with other apps)"
                    else "Exclusive audio focus restored",
                )
            }
        },
        onToggleGapless = { viewModel.setGaplessPlayback(it) },
        onToggleCrossfade = { viewModel.setCrossfadeEnabled(it) },
        onCrossfadeDurationChange = { viewModel.setCrossfadeDurationSec(it) },
        onToggleLivePill = { viewModel.setLivePillEnabled(it) },
        onToggleLiveUpdateNotif = { viewModel.setLiveUpdateNotifEnabled(it) },
        onToggleCustomVolumeHud = { viewModel.setCustomVolumeHudEnabled(it) },
        onToggleShowClock = { viewModel.setShowClockInFullscreen(it) },
        onOpenLiveUpdateSettings = {
            val opened = viewModel.openLiveUpdateSettings(context)
            if (!opened) {
                coroutineScope.launch {
                    snackbarHostState.showSnackbar("Notification settings unavailable on this device")
                }
            }
        },
        onSubtitleSizeChange = { viewModel.playerController.updateSubtitleFontSize(it) },
        onSubtitleOpacityChange = { viewModel.playerController.updateSubtitleBgOpacity(it) },
        onToggleResume = { viewModel.setResumeEnabled(it) },
        onDefaultSpeedChange = { viewModel.setDefaultSpeed(it) },
        onDoubleTapSeekChange = { viewModel.setDoubleTapSeekSec(it) },
        onLongPressSpeedChange = { viewModel.setLongPressSpeed(it) },
        onToggleTextureView = { viewModel.setUseTextureView(it) },
        onSelectAudioTapMode = { viewModel.setAudioTapMode(it) },
        onSetupVaultPin = onSetupVaultPin,
        onToggleVaultBiometric = { viewModel.setVaultBiometricEnabled(it) },
        onClearVaultPin = {
            viewModel.clearVaultPin()
            coroutineScope.launch { snackbarHostState.showSnackbar("Vault PIN removed") }
        },
        onClearThumbnailCache = {
            viewModel.clearThumbnailCache(context) { freed ->
                coroutineScope.launch {
                    snackbarHostState.showSnackbar("Cleared ${formatFileSize(freed)} cache")
                }
            }
        },
        onResetSettingsToDefaults = {
            viewModel.resetSettingsToDefaults()
            coroutineScope.launch { snackbarHostState.showSnackbar("Settings reset to defaults") }
        },
        safeModeEnabled = safeModeEnabled,
        onToggleSafeMode = { enabled ->
            viewModel.setSafeMode(enabled)
            coroutineScope.launch {
                snackbarHostState.showSnackbar(
                    if (enabled) "Safe Mode enabled (heavy effects disabled)"
                    else "Safe Mode off — features restored",
                )
            }
        },
        diagnosticsSnapshot = diagnosticsSnapshot,
        selfTestState = selfTestState,
        onRunPlaybackSelfTest = { viewModel.runPlaybackSelfTest(context) },
        onCopyDiagnosticsReport = {
            coroutineScope.launch { snackbarHostState.showSnackbar("Diagnostics report copied") }
        },
        onSetDeveloperOptionsUnlocked = { viewModel.setDeveloperOptionsUnlocked(it) },
        onToggleSlowMainThreadLog = { viewModel.setSlowMainThreadLogEnabled(it) },
        onToggleNextEpisodeAutoPlay = { viewModel.setNextEpisodeAutoPlay(it) },
        onToggleShakeToSkip = { viewModel.setShakeToSkipEnabled(it) },
        onToggleAutoResumeHeadset = { viewModel.setAutoResumeOnHeadsetReconnect(it) },
        onOpenNetworkStream = onOpenNetworkStream,
        onImportM3u = onImportM3u,
        onExportM3u = onExportM3u,
        onOpenHistory = onOpenHistory,
        onOpenRecycleBin = onOpenRecycleBin,
        onOpenDuplicateFinder = onOpenDuplicateFinder,
        onOpenCarMode = onOpenCarMode,
        modifier = modifier,
    )
}

@Composable
private fun LiveNotchPillHost(
    viewModel: MainViewModel,
    item: MediaItemData?,
    isPlaying: Boolean,
    isAudioOnlyMode: Boolean,
    isScreenOn: Boolean,
) {
    val isCrossfadingFlow = remember(viewModel.playbackState) {
        viewModel.playbackState.map { it.isCrossfading }.distinctUntilChanged()
    }
    val isCrossfading by isCrossfadingFlow.collectAsStateWithLifecycle(initialValue = false)

    LiveNotchMediaPill(
        item = item,
        isPlaying = isPlaying,
        isAudioOnlyMode = isAudioOnlyMode,
        isCrossfading = isCrossfading,
        visualizerFramesFlow = viewModel.visualizerFrames,
        positionStateFlow = viewModel.positionState,
        isScreenOn = isScreenOn,
        onOpenNowPlaying = { viewModel.playerController.openActiveNowPlaying() },
        onTogglePlayPause = { viewModel.playerController.togglePlayPause() },
        onNext = { viewModel.playerController.next() },
        onPrevious = { viewModel.playerController.previous() },
        onDismiss = { viewModel.playerController.stopAndDismiss() },
    )
}

@Composable
private fun FloatingPopupHost(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier,
) {
    val playerInstance by viewModel.playerController.playerInstance.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val volumeBoostPercent by viewModel.volumeBoostPercentFlow.collectAsStateWithLifecycle()

    FloatingVideoPopup(
        player = playerInstance,
        playbackState = playbackState,
        volumeBoostPercent = volumeBoostPercent,
        onTogglePlayPause = { viewModel.playerController.togglePlayPause() },
        onExpand = { viewModel.playerController.openVideoSurface() },
        onClose = { viewModel.playerController.closeFloatingPopup(pausePlayback = true) },
        modifier = modifier,
    )
}

@Composable
private fun AudioPlayerOverlayHost(
    viewModel: MainViewModel,
    visualizerEnabled: Boolean,
    isScreenOn: Boolean,
    onOpenLyricsEditor: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenSleepTimer: () -> Unit,
) {
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val volumeBoostPercent by viewModel.volumeBoostPercentFlow.collectAsStateWithLifecycle()
    val audioTapMode by viewModel.audioTapMode.collectAsStateWithLifecycle()
    val doubleTapSeekSec by viewModel.doubleTapSeekSec.collectAsStateWithLifecycle()
    val visualizerStyle by viewModel.visualizerStyle.collectAsStateWithLifecycle()
    val visualizerSensitivity by viewModel.visualizerSensitivity.collectAsStateWithLifecycle()
    val favoriteUris by viewModel.favoriteUris.collectAsStateWithLifecycle()
    val mediaTagsMap by viewModel.mediaTagsMap.collectAsStateWithLifecycle()

    val currentItem = playbackState.currentItem
    val isFav = currentItem?.let { favoriteUris.contains(it.uri) } ?: false
    val tagOverride = currentItem?.let { mediaTagsMap[it.uri] }

    AudioPlayerSheet(
        playbackState = playbackState,
        positionStateFlow = viewModel.positionState,
        volumeBoostPercent = volumeBoostPercent,
        audioTapMode = audioTapMode,
        doubleTapSeekSec = doubleTapSeekSec,
        visualizerEnabled = visualizerEnabled,
        visualizerStyle = visualizerStyle,
        visualizerSensitivity = visualizerSensitivity,
        visualizerFramesFlow = viewModel.visualizerFrames,
        isScreenOn = isScreenOn,
        tagOverride = tagOverride,
        isFavorite = isFav,
        onClose = { viewModel.playerController.closeAudioSheet() },
        onTogglePlayPause = { viewModel.playerController.togglePlayPause() },
        onNext = { viewModel.playerController.next() },
        onPrevious = { viewModel.playerController.previous() },
        onSeekTo = { viewModel.playerController.seekTo(it) },
        onSeekBy = { viewModel.playerController.seekBy(it) },
        onToggleShuffle = { viewModel.playerController.toggleShuffle() },
        onCycleRepeat = { viewModel.playerController.cycleRepeatMode() },
        onToggleFavorite = { viewModel.toggleFavorite(it) },
        onAddToPlaylist = { viewModel.requestAddToPlaylist(it) },
        onToggleMute = { viewModel.playerController.toggleMute() },
        onSetAbLoop = { viewModel.playerController.setAbLoopPoint() },
        onToggleTapMode = {
            val next = if (audioTapMode == AudioTapMode.CLASSIC) AudioTapMode.NEXT_PREV else AudioTapMode.CLASSIC
            viewModel.setAudioTapMode(next)
        },
        onCycleVisualizerStyle = {
            if (!visualizerEnabled) {
                viewModel.setVisualizerEnabled(true)
                viewModel.setVisualizerStyle(VisualizerStyle.RADIAL)
            } else {
                val styles = VisualizerStyle.entries
                val nextIdx = (styles.indexOf(visualizerStyle) + 1) % styles.size
                viewModel.setVisualizerStyle(styles[nextIdx])
            }
        },
        onOpenLyricsEditor = onOpenLyricsEditor,
        onOpenQueue = onOpenQueue,
        onOpenEqualizer = onOpenEqualizer,
        onOpenSleepTimer = onOpenSleepTimer,
        onSwitchToVideo = { viewModel.playerController.openVideoSurface() },
        onSetSpeed = { viewModel.playerController.setPlaybackSpeed(it) },
    )
}

@Composable
private fun VideoPlayerOverlayHost(
    viewModel: MainViewModel,
    inPipMode: Boolean,
    snackbarHostState: SnackbarHostState,
    onShowMediaInfo: () -> Unit,
    onEnterPip: () -> Unit,
    onPickSubtitleFile: () -> Unit,
    onOpenProAudio: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenSleepTimer: () -> Unit,
) {
    val coroutineScope = rememberCoroutineScope()
    val playerInstance by viewModel.playerController.playerInstance.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val volumeBoostPercent by viewModel.volumeBoostPercentFlow.collectAsStateWithLifecycle()
    val doubleTapSeekSec by viewModel.doubleTapSeekSec.collectAsStateWithLifecycle()
    val longPressSpeed by viewModel.longPressSpeed.collectAsStateWithLifecycle()
    val useTextureView by viewModel.useTextureView.collectAsStateWithLifecycle()
    val playbackPrefs by viewModel.playbackPreferences.collectAsStateWithLifecycle()

    VideoPlayerScreen(
        player = playerInstance,
        playbackState = playbackState,
        positionStateFlow = viewModel.positionState,
        volumeBoostPercent = volumeBoostPercent,
        doubleTapSeekSec = doubleTapSeekSec,
        longPressSpeed = longPressSpeed,
        useTextureView = useTextureView,
        showClockInFullscreen = playbackPrefs.showClockInFullscreen,
        hudStyle = playbackPrefs.hudStyle,
        decoderMode = playbackPrefs.decoderMode,
        hdrMode = playbackPrefs.hdrMode,
        inPipMode = inPipMode,
        onCycleDecoderMode = {
            viewModel.cycleDecoderMode()
            coroutineScope.launch {
                snackbarHostState.showSnackbar("Switching decoder mode…")
            }
        },
        onShowMediaInfo = onShowMediaInfo,
        onBack = { viewModel.playerController.closeVideoSurface() },
        onPlayAsAudio = {
            viewModel.playerController.playVideoAsAudio()
            coroutineScope.launch {
                snackbarHostState.showSnackbar("Playing in background audio mode")
            }
        },
        onOpenFloatingPopup = {
            viewModel.playerController.openFloatingPopup()
            coroutineScope.launch {
                snackbarHostState.showSnackbar("Floating popup active — drag anywhere")
            }
        },
        onEnterPip = onEnterPip,
        onTogglePlayPause = { viewModel.playerController.togglePlayPause() },
        onSeekTo = { viewModel.playerController.seekTo(it) },
        onSeekBy = { viewModel.playerController.seekBy(it) },
        onNext = { viewModel.playerController.next() },
        onPrevious = { viewModel.playerController.previous() },
        onSetSpeed = { viewModel.playerController.setPlaybackSpeed(it) },
        onSetPitch = { viewModel.playerController.setPitch(it) },
        onSetLongPressSpeed = { viewModel.setLongPressSpeed(it) },
        onVolumeBoostChange = { viewModel.setVolumeBoostPercent(it) },
        onToggleMute = { viewModel.playerController.toggleMute() },
        onSetAbLoop = { viewModel.playerController.setAbLoopPoint() },
        onSelectAudioTrack = { viewModel.playerController.selectAudioTrack(it) },
        onUpdateVideoFilters = { transform -> viewModel.playerController.updateVideoFilters(transform) },
        onResetVideoFilters = { viewModel.playerController.resetVideoFilters() },
        onCycleAspect = { viewModel.playerController.cycleAspectMode() },
        onPickSubtitleFile = onPickSubtitleFile,
        onSelectSubtitleTrack = { viewModel.playerController.selectSubtitleTrack(it) },
        onSubtitleSizeChange = { viewModel.playerController.updateSubtitleFontSize(it) },
        onSubtitleOpacityChange = { viewModel.playerController.updateSubtitleBgOpacity(it) },
        onSubtitleColorChange = { viewModel.playerController.updateSubtitleTextColorArgb(it) },
        onSubtitleDelayChange = { viewModel.playerController.updateSubtitleDelayMs(it) },
        onOpenProAudio = onOpenProAudio,
        onOpenQueue = onOpenQueue,
        onOpenSleepTimer = onOpenSleepTimer,
        onScreenshotResult = { msg ->
            coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
        },
    )
}

@Composable
private fun CustomVolumeHudHost(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val volumeHudState by viewModel.volumeHudState.collectAsStateWithLifecycle()
    val volumeBoostPercent by viewModel.volumeBoostPercentFlow.collectAsStateWithLifecycle()

    CustomVolumeHud(
        visible = volumeHudState.visible,
        systemVolume = volumeHudState.systemVolume,
        maxSystemVolume = volumeHudState.maxSystemVolume,
        isMuted = volumeHudState.isMuted,
        volumeBoostPercent = volumeBoostPercent,
        onVolumeChange = { level -> viewModel.setCustomSystemVolume(context, level) },
        onBoostChange = { pct -> viewModel.setVolumeBoostPercent(pct) },
        onBoostDrag = { pct -> viewModel.dragVolumeBoostPercent(pct) },
        onBoostCommit = { pct -> viewModel.commitVolumeBoostPercent(pct) },
        onToggleMute = { viewModel.toggleCustomVolumeMute(context) },
        modifier = modifier,
    )
}
