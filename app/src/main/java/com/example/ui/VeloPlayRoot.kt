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
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Equalizer
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.QueueMusic
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import com.example.data.model.AudioPlayerStyle
import com.example.data.model.HdrMode
import com.example.data.model.MediaItemData
import com.example.data.model.MediaKind
import com.example.data.model.VisualizerStyle
import com.example.data.repository.HiddenMediaScanner
import com.example.player.MediaFileOperations
import com.example.player.RecompDiagnostics
import com.example.player.ShakeToSkipDetector
import com.example.editor.RingtoneTarget
import com.example.ui.components.AddToPlaylistSheet
import com.example.ui.components.BrandSplashScreen
import com.example.ui.components.CustomVolumeHud
import com.example.ui.components.FloatingVideoPopup
import com.example.ui.components.LyricsTagEditorSheet
import com.example.ui.components.MediaInfoDialog
import com.example.ui.components.MediaPermissionHelper
import com.example.ui.components.MiniPlayerBar
import com.example.ui.components.MoveCopyFolderDialog
import com.example.ui.components.ProAudioBottomSheet
import com.example.ui.components.QueueBottomSheet
import com.example.ui.components.RenameMediaDialog
import com.example.ui.components.SetRingtoneDialog
import com.example.ui.components.SleepTimerSheet
import com.example.ui.components.VaultMissingPinRecoveryDialog
import com.example.ui.components.VaultPinDialog
import com.example.ui.components.VaultRemovePinSafetyDialog
import com.example.ui.components.VeloAtmosphereBackground
import com.example.ui.components.formatFileSize
import com.example.ui.screens.AudioEditorScreen
import com.example.ui.screens.AudioPlayerSheet
import com.example.ui.screens.CarModeScreen
import com.example.ui.screens.DuplicateFilesDialog
import com.example.ui.screens.EncryptedVaultView
import com.example.ui.screens.EqScreen
import com.example.ui.screens.MusicScreen
import com.example.ui.screens.NetworkStreamDialog
import com.example.ui.screens.PlaybackHistoryDialog
import com.example.ui.screens.RecycleBinDialog
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.ThemesScreen
import com.example.ui.screens.ToolsScreen
import com.example.ui.screens.VideoEditorScreen
import com.example.ui.screens.VideoPlayerScreen
import com.example.ui.screens.VideosScreen
import com.example.ui.theme.AppThemeId
import com.example.ui.theme.IslamicOccasionAdvisor
import com.example.ui.theme.LocalAppTheme
import com.example.ui.theme.ThemedBottomNavBar
import com.example.ui.theme.ThemedNavItem
import com.example.ui.theme.ThemedNavigationRail
import com.example.ui.theme.themedCardBorder
import com.example.editor.AudioToolKind
import com.example.editor.EditorExportState
import com.example.editor.ExportOutput
import com.example.editor.MediaExportService
import com.example.editor.MediaOutputStore
import com.example.editor.VideoToolKind
import androidx.core.content.FileProvider
import com.example.ui.screens.AudioToolScreen
import com.example.ui.screens.VaultPhotoPagerViewer
import com.example.ui.screens.VideoToolScreen
import com.example.vault.VaultEntry
import com.example.vault.VaultOperationResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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
    val isVaultScreenOpen by viewModel.isVaultScreenOpen.collectAsStateWithLifecycle()
    val hasVaultPinGlobal by viewModel.hasVaultPin.collectAsStateWithLifecycle()
    val isVaultUnlockedGlobal by viewModel.isVaultUnlocked.collectAsStateWithLifecycle()
    val isAppLocked by viewModel.isAppLocked.collectAsStateWithLifecycle()
    val hasAppLockPinGlobal by viewModel.hasAppLockPin.collectAsStateWithLifecycle()
    val appLockBiometricGlobal by viewModel.appLockBiometricEnabled.collectAsStateWithLifecycle()
    var showAppLockPinSetupDialog by rememberSaveable { mutableStateOf(false) }
    var showAppLockDisableVerifyDialog by rememberSaveable { mutableStateOf(false) }
    var enableAppLockAfterPinSetup by rememberSaveable { mutableStateOf(false) }

    var showSplash by rememberSaveable { mutableStateOf(!viewModel.hasShownSplash) }
    var showQueueSheet by rememberSaveable { mutableStateOf(false) }
    var showSleepSheet by rememberSaveable { mutableStateOf(false) }
    var showProAudioSheet by rememberSaveable { mutableStateOf(false) }
    var showLyricsEditor by rememberSaveable { mutableStateOf(false) }
    var showVaultPinDialog by rememberSaveable { mutableStateOf(false) }
    var vaultDialogSetupMode by rememberSaveable { mutableStateOf(false) }
    var pendingOpenVaultAfterAuth by rememberSaveable { mutableStateOf(false) }
    var pendingRemovePinAuth by rememberSaveable { mutableStateOf(false) }
    var showVaultRemovePinSafety by rememberSaveable { mutableStateOf(false) }
    var showVaultMissingPinRecovery by rememberSaveable { mutableStateOf(false) }
    var vaultRemoveBusy by rememberSaveable { mutableStateOf(false) }
    var vaultRemoveError by remember { mutableStateOf<String?>(null) }
    var clearPinAfterBackupExport by rememberSaveable { mutableStateOf(false) }
    val requestOpenVaultWithAuth: () -> Unit = {
        if (!hasVaultPinGlobal && viewModel.vaultStorage.hasPersistedVaultData()) {
            viewModel.ensureVaultLoaded()
            vaultRemoveError = null
            showVaultMissingPinRecovery = true
        } else {
            pendingOpenVaultAfterAuth = true
            pendingRemovePinAuth = false
            vaultDialogSetupMode = !hasVaultPinGlobal
            showVaultPinDialog = true
        }
    }
    var showNetworkStreamDialog by rememberSaveable { mutableStateOf(false) }
    var showRecycleBinDialog by rememberSaveable { mutableStateOf(false) }
    var showHistoryDialog by rememberSaveable { mutableStateOf(false) }
    var showDuplicateDialog by rememberSaveable { mutableStateOf(false) }
    var showCarMode by rememberSaveable { mutableStateOf(false) }
    var showThemesScreen by rememberSaveable { mutableStateOf(false) }
    var activeVideoTool by rememberSaveable { mutableStateOf<VideoToolKind?>(null) }
    var activeAudioTool by rememberSaveable { mutableStateOf<AudioToolKind?>(null) }
    var videoEditorClips by remember { mutableStateOf<List<MediaItemData>?>(null) }
    var audioEditorTracks by remember { mutableStateOf<List<MediaItemData>?>(null) }
    var tagEditorItem by remember { mutableStateOf<MediaItemData?>(null) }
    var ringtoneTargetItem by remember { mutableStateOf<MediaItemData?>(null) }
    var pendingRingtoneAction by remember { mutableStateOf<Pair<MediaItemData, RingtoneTarget>?>(null) }
    var moveCopyTargets by remember { mutableStateOf<List<MediaItemData>?>(null) }
    var moveCopyIsMove by remember { mutableStateOf(false) }
    var moveCopyBusy by remember { mutableStateOf(false) }
    var moveCopyProgress by remember { mutableFloatStateOf(0f) }
    var moveCopyError by remember { mutableStateOf<String?>(null) }
    val exportCoordinator = remember { EditorExportCoordinator() }
    var pendingHiddenAccessRescan by rememberSaveable { mutableStateOf(false) }
    var mediaInfoItem by remember { mutableStateOf<MediaItemData?>(null) }
    var renameTargetItem by remember { mutableStateOf<MediaItemData?>(null) }
    var pendingRenameUri by remember { mutableStateOf<Uri?>(null) }
    var pendingRenameDisplayName by remember { mutableStateOf<String?>(null) }
    var crashReportText by remember { mutableStateOf<String?>(null) }
    var anrReportText by remember { mutableStateOf<String?>(null) }
    var vaultPhotoViewerState by remember { mutableStateOf<Pair<List<VaultEntry>, Int>?>(null) }
    var pendingVaultBackupExportUri by remember { mutableStateOf<Uri?>(null) }
    var pendingVaultBackupImportUri by remember { mutableStateOf<Uri?>(null) }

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

    // Only run PCM DFT when screen is on, app is in foreground, audio is playing,
    // and a visualizer-capable surface is actually visible.
    val isVisualizerSurfaceVisible = showAudioSheet ||
        showProAudioSheet ||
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

    val exportVaultBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream"),
    ) { uri ->
        viewModel.isPickingVaultFiles = false
        if (uri != null) {
            pendingVaultBackupExportUri = uri
        }
    }

    val importVaultBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        viewModel.isPickingVaultFiles = false
        if (uri != null) {
            pendingVaultBackupImportUri = uri
        }
    }

    val launchExportVaultBackup: () -> Unit = {
        viewModel.isPickingVaultFiles = true
        runCatching { exportVaultBackupLauncher.launch("veloplay_vault_backup.vpvault") }
            .onFailure {
                viewModel.isPickingVaultFiles = false
                coroutineScope.launch { snackbarHostState.showSnackbar("Could not open backup location") }
            }
    }

    val launchImportVaultBackup: () -> Unit = {
        viewModel.isPickingVaultFiles = true
        runCatching { importVaultBackupLauncher.launch(arrayOf("application/octet-stream", "*/*")) }
            .onFailure {
                viewModel.isPickingVaultFiles = false
                coroutineScope.launch { snackbarHostState.showSnackbar("Could not open backup picker") }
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

    val writeSettingsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) {
        val pending = pendingRingtoneAction
        pendingRingtoneAction = null
        if (pending != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && Settings.System.canWrite(context)) {
            when (val res = MediaFileOperations.setAsRingtone(context, pending.first, pending.second)) {
                is MediaFileOperations.RingtoneOutcome.Applied -> {
                    coroutineScope.launch { snackbarHostState.showSnackbar("Set as ${res.target.label}") }
                }
                is MediaFileOperations.RingtoneOutcome.Failed -> {
                    coroutineScope.launch { snackbarHostState.showSnackbar(res.reason) }
                }
                is MediaFileOperations.RingtoneOutcome.NeedsWriteSettings -> Unit
            }
        }
    }

    val moveCopySafTreeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { treeUri ->
        val targets = moveCopyTargets ?: return@rememberLauncherForActivityResult
        if (treeUri == null) return@rememberLauncherForActivityResult
        val isMove = moveCopyIsMove
        moveCopyBusy = true
        moveCopyProgress = 0f
        moveCopyError = null
        coroutineScope.launch {
            val outcome = MediaFileOperations.transferMediaToSafTree(
                context = context,
                items = targets,
                treeUri = treeUri,
                deleteSourceAfterCopy = isMove,
                onProgress = { moveCopyProgress = it },
            )
            moveCopyBusy = false
            when (outcome) {
                is MediaFileOperations.TransferOutcome.Completed -> {
                    moveCopyTargets = null
                    viewModel.scanMedia()
                    snackbarHostState.showSnackbar(
                        "${if (outcome.moved) "Moved" else "Copied"} ${outcome.count} item(s) to ${outcome.targetFolder}",
                    )
                }
                is MediaFileOperations.TransferOutcome.NeedsSourceDeleteConfirmation -> {
                    moveCopyTargets = null
                    runCatching {
                        deleteConfirmLauncher.launch(IntentSenderRequest.Builder(outcome.intentSender).build())
                    }
                    snackbarHostState.showSnackbar("Copied ${outcome.copiedCount} item(s). Confirm removing originals.")
                }
                is MediaFileOperations.TransferOutcome.Failed -> {
                    moveCopyError = outcome.reason
                }
            }
        }
    }

    val applyRingtoneWithPrompt: (MediaItemData, RingtoneTarget) -> Unit = { item, target ->
        when (val out = MediaFileOperations.setAsRingtone(context, item, target)) {
            is MediaFileOperations.RingtoneOutcome.Applied -> {
                coroutineScope.launch { snackbarHostState.showSnackbar("Set as ${out.target.label}") }
            }
            is MediaFileOperations.RingtoneOutcome.NeedsWriteSettings -> {
                pendingRingtoneAction = item to target
                runCatching { writeSettingsLauncher.launch(out.permissionIntent) }
                    .onFailure {
                        coroutineScope.launch { snackbarHostState.showSnackbar("Enable Modify System Settings to set tones") }
                    }
            }
            is MediaFileOperations.RingtoneOutcome.Failed -> {
                coroutineScope.launch { snackbarHostState.showSnackbar(out.reason) }
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.onPermissionStatusChanged(MediaPermissionHelper.hasMediaAccess(context))
    }

    // Pressing system Back from Music / Playlists / Tools / Settings returns to Videos instead of closing the app.
    BackHandler(enabled = selectedTab != AppTab.VIDEOS && !isVaultScreenOpen && !showVideoFullscreen && !showAudioSheet && !showQueueSheet && !showSleepSheet && !showProAudioSheet && !showLyricsEditor && !showVaultPinDialog) {
        viewModel.selectTab(AppTab.VIDEOS)
    }

    val bottomPaddingForLists = if (showMiniPlayer) 104.dp else 24.dp

    VeloAtmosphereBackground {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 840.dp

            Scaffold(
                containerColor = Color.Transparent,
                contentColor = LocalAppTheme.current.colors.onBackground,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    if (!useRail && !showVideoFullscreen && !inPipMode) {
                        Column(modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)) {
                            AnimatedVisibility(
                                visible = showMiniPlayer,
                                enter = slideInVertically(
                                    animationSpec = spring(dampingRatio = 0.82f, stiffness = 420f),
                                ) { it / 2 } + expandVertically(
                                    animationSpec = spring(dampingRatio = 0.86f, stiffness = 420f),
                                    expandFrom = Alignment.Bottom,
                                ) + fadeIn(animationSpec = tween(220)),
                                exit = slideOutVertically(
                                    animationSpec = tween(210),
                                ) { it / 2 } + shrinkVertically(
                                    animationSpec = tween(210),
                                    shrinkTowards = Alignment.Bottom,
                                ) + fadeOut(animationSpec = tween(170)),
                            ) {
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
                            val showLabels = rootChrome.showTabLabels
                            val navItems = listOf(
                                ThemedNavItem(
                                    id = "videos",
                                    label = stringResource(R.string.nav_videos),
                                    selectedIcon = Icons.Rounded.VideoLibrary,
                                    unselectedIcon = Icons.Outlined.VideoLibrary,
                                    selected = selectedTab == AppTab.VIDEOS,
                                    testTag = "nav_tab_videos",
                                    onClick = { viewModel.selectTab(AppTab.VIDEOS) },
                                ),
                                ThemedNavItem(
                                    id = "music",
                                    label = stringResource(R.string.nav_music),
                                    selectedIcon = Icons.Rounded.LibraryMusic,
                                    unselectedIcon = Icons.Outlined.LibraryMusic,
                                    selected = selectedTab == AppTab.MUSIC,
                                    testTag = "nav_tab_music",
                                    onClick = { viewModel.selectTab(AppTab.MUSIC) },
                                ),
                                ThemedNavItem(
                                    id = "settings",
                                    label = stringResource(R.string.nav_settings),
                                    selectedIcon = Icons.Rounded.Settings,
                                    unselectedIcon = Icons.Outlined.Settings,
                                    selected = selectedTab == AppTab.SETTINGS,
                                    testTag = "nav_tab_settings",
                                    onClick = { viewModel.selectTab(AppTab.SETTINGS) },
                                ),
                            )
                            ThemedBottomNavBar(
                                items = navItems,
                                showLabels = showLabels,
                            )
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
                        ThemedNavigationRail(
                            items = listOf(
                                ThemedNavItem(
                                    id = "videos",
                                    label = stringResource(R.string.nav_videos),
                                    selectedIcon = Icons.Rounded.VideoLibrary,
                                    unselectedIcon = Icons.Outlined.VideoLibrary,
                                    selected = selectedTab == AppTab.VIDEOS,
                                    testTag = "rail_videos",
                                    onClick = { viewModel.selectTab(AppTab.VIDEOS) },
                                ),
                                ThemedNavItem(
                                    id = "music",
                                    label = stringResource(R.string.nav_music),
                                    selectedIcon = Icons.Rounded.LibraryMusic,
                                    unselectedIcon = Icons.Outlined.LibraryMusic,
                                    selected = selectedTab == AppTab.MUSIC,
                                    testTag = "rail_music",
                                    onClick = { viewModel.selectTab(AppTab.MUSIC) },
                                ),
                                ThemedNavItem(
                                    id = "settings",
                                    label = stringResource(R.string.nav_settings),
                                    selectedIcon = Icons.Rounded.Settings,
                                    unselectedIcon = Icons.Outlined.Settings,
                                    selected = selectedTab == AppTab.SETTINGS,
                                    testTag = "rail_settings",
                                    onClick = { viewModel.selectTab(AppTab.SETTINGS) },
                                ),
                            ),
                            showLabels = rootChrome.showTabLabels,
                        )
                    }

                    Column(modifier = Modifier.weight(1f).fillMaxSize()) {
                        val occasionSuggestion = remember(rootChrome.autoIslamicThemeEnabled) {
                            if (rootChrome.autoIslamicThemeEnabled) {
                                IslamicOccasionAdvisor.currentSuggestion()
                            } else {
                                null
                            }
                        }
                        val showOccasionBanner = occasionSuggestion != null &&
                            !showVideoFullscreen &&
                            !inPipMode &&
                            occasionSuggestion.dismissalKey != rootChrome.dismissedIslamicSuggestionKey &&
                            occasionSuggestion.themeId.name != rootChrome.appThemeId
                        androidx.compose.animation.AnimatedVisibility(
                            visible = showOccasionBanner,
                            enter = expandVertically(tween(200)) + fadeIn(tween(200)),
                            exit = shrinkVertically(tween(180)) + fadeOut(tween(160)),
                        ) {
                            val suggestion = occasionSuggestion
                            if (suggestion != null) {
                                val theme = LocalAppTheme.current
                                Surface(
                                    shape = RoundedCornerShape(theme.shapes.cardCornerDp.coerceAtMost(20.dp)),
                                    color = theme.cardColor,
                                    contentColor = theme.colors.onSurface,
                                    border = themedCardBorder(theme, highlighted = true),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .widthIn(max = 880.dp)
                                        .align(Alignment.CenterHorizontally)
                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                        .testTag("islamic_occasion_banner"),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AutoAwesome,
                                            contentDescription = null,
                                            tint = theme.colors.primary,
                                            modifier = Modifier.size(20.dp),
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = suggestion.label,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = theme.colors.onSurface,
                                                maxLines = 1,
                                            )
                                            Text(
                                                text = suggestion.reason,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = theme.colors.onSurfaceVariant,
                                                maxLines = 2,
                                            )
                                        }
                                        TextButton(
                                            onClick = {
                                                viewModel.setAppThemeId(suggestion.themeId)
                                                viewModel.dismissIslamicThemeSuggestion(suggestion.dismissalKey)
                                            },
                                            modifier = Modifier.testTag("islamic_occasion_apply_btn"),
                                        ) {
                                            Text("Apply")
                                        }
                                        IconButton(
                                            onClick = {
                                                viewModel.dismissIslamicThemeSuggestion(suggestion.dismissalKey)
                                            },
                                            modifier = Modifier.testTag("islamic_occasion_dismiss_btn"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = "Dismiss theme suggestion",
                                                tint = theme.colors.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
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
                                onEditVideo = { videoEditorClips = listOf(it) },
                                onMergeVideos = { clips -> videoEditorClips = clips },
                                onMoveTo = { items ->
                                    moveCopyIsMove = true
                                    moveCopyError = null
                                    moveCopyProgress = 0f
                                    moveCopyTargets = items
                                },
                                onCopyTo = { items ->
                                    moveCopyIsMove = false
                                    moveCopyError = null
                                    moveCopyProgress = 0f
                                    moveCopyTargets = items
                                },
                                onPickSubtitles = { item ->
                                    viewModel.playerController.playQueue(
                                        items = listOf(item),
                                        startIndex = 0,
                                        openVideoFullscreen = true,
                                        openAudioSheet = false,
                                    )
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
                                onLaunchDeleteConfirm = { intentSender ->
                                    runCatching {
                                        deleteConfirmLauncher.launch(
                                            IntentSenderRequest.Builder(intentSender).build(),
                                        )
                                    }.onFailure {
                                        coroutineScope.launch { snackbarHostState.showSnackbar("Delete confirmation failed") }
                                    }
                                },
                                onOpenVault = requestOpenVaultWithAuth,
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
                                onRequestVaultAuth = { hasPin ->
                                    if (!hasPin && viewModel.vaultStorage.hasPersistedVaultData()) {
                                        viewModel.ensureVaultLoaded()
                                        vaultRemoveError = null
                                        showVaultMissingPinRecovery = true
                                    } else {
                                        pendingRemovePinAuth = false
                                        vaultDialogSetupMode = !hasPin
                                        showVaultPinDialog = true
                                    }
                                },
                                onOpenSleepTimer = { showSleepSheet = true },
                                onOpenEqualizer = { showProAudioSheet = true },
                                onEditAudio = { audioEditorTracks = listOf(it) },
                                onMergeAudio = { tracks -> audioEditorTracks = tracks },
                                onEditTags = { tagEditorItem = it },
                                onSetRingtone = { ringtoneTargetItem = it },
                                onRename = { renameTargetItem = it },
                                onShowInfo = { mediaInfoItem = it },
                                onMoveTo = { items ->
                                    moveCopyIsMove = true
                                    moveCopyError = null
                                    moveCopyProgress = 0f
                                    moveCopyTargets = items
                                },
                                onCopyTo = { items ->
                                    moveCopyIsMove = false
                                    moveCopyError = null
                                    moveCopyProgress = 0f
                                    moveCopyTargets = items
                                },
                                onOpenVaultPhotoViewer = { photos, idx ->
                                    vaultPhotoViewerState = photos to idx
                                },
                                onExportVaultBackup = launchExportVaultBackup,
                                onImportVaultBackup = launchImportVaultBackup,
                                onOpenVault = requestOpenVaultWithAuth,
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
                                    pendingRemovePinAuth = false
                                    vaultDialogSetupMode = true
                                    showVaultPinDialog = true
                                },
                                onRequestRemoveVaultPin = {
                                    pendingOpenVaultAfterAuth = false
                                    pendingRemovePinAuth = true
                                    vaultDialogSetupMode = false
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
                                onOpenThemes = { showThemesScreen = true },
                                onOpenEqualizer = { showProAudioSheet = true },
                                onOpenVault = requestOpenVaultWithAuth,
                                onSetupAppLockPin = {
                                    enableAppLockAfterPinSetup = true
                                    showAppLockPinSetupDialog = true
                                },
                                onChangeAppLockPin = {
                                    enableAppLockAfterPinSetup = false
                                    showAppLockPinSetupDialog = true
                                },
                                onDisableAppLockRequest = {
                                    showAppLockDisableVerifyDialog = true
                                },
                                onExportVaultBackup = launchExportVaultBackup,
                                onImportVaultBackup = launchImportVaultBackup,
                                modifier = contentModifier,
                            )
                        }

                        androidx.compose.animation.AnimatedVisibility(
                            visible = useRail && showMiniPlayer,
                            enter = slideInVertically(
                                animationSpec = spring(dampingRatio = 0.82f, stiffness = 420f),
                            ) { it } + fadeIn(animationSpec = tween(220)),
                            exit = slideOutVertically(
                                animationSpec = tween(210),
                            ) { it } + fadeOut(animationSpec = tween(170)),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .widthIn(max = 680.dp),
                        ) {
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
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                    }
                }
            }

            // Floating live-notch pill removed per UI restructure.

            // Draggable Floating Mini Video Popup Window (Playit / MX style)
            if (showFloatingPopup) {
                FloatingPopupHost(
                    viewModel = viewModel,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 16.dp, bottom = 92.dp),
                )
            }

            // Full-Screen Audio Player Sheet (smooth expand/collapse from Mini Player)
            AnimatedVisibility(
                visible = showAudioSheet,
                enter = slideInVertically(
                    animationSpec = spring(dampingRatio = 0.84f, stiffness = 360f),
                ) { it / 2 } + scaleIn(
                    initialScale = 0.94f,
                    transformOrigin = TransformOrigin(0.5f, 1f),
                    animationSpec = spring(dampingRatio = 0.86f, stiffness = 380f),
                ) + fadeIn(animationSpec = tween(220)),
                exit = slideOutVertically(
                    animationSpec = tween(240),
                ) { it / 2 } + scaleOut(
                    targetScale = 0.94f,
                    transformOrigin = TransformOrigin(0.5f, 1f),
                    animationSpec = tween(200),
                ) + fadeOut(animationSpec = tween(190)),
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

            // Full-Screen Video Player Overlay (smooth expand/collapse from Mini Player)
            AnimatedVisibility(
                visible = showVideoFullscreen,
                enter = scaleIn(
                    initialScale = 0.94f,
                    transformOrigin = TransformOrigin(0.5f, 0.8f),
                    animationSpec = spring(dampingRatio = 0.86f, stiffness = 380f),
                ) + fadeIn(animationSpec = tween(220)),
                exit = scaleOut(
                    targetScale = 0.95f,
                    transformOrigin = TransformOrigin(0.5f, 0.8f),
                    animationSpec = tween(200),
                ) + fadeOut(animationSpec = tween(180)),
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
                    onEditVideo = {
                        val current = rootPlayback.currentItem
                        viewModel.playerController.closeVideoSurface()
                        if (current != null) {
                            videoEditorClips = listOf(current)
                        } else {
                            activeVideoTool = VideoToolKind.TRIM
                        }
                    },
                )
            }

            // App-wide hardware volume pill (shown on ANY screen, playing or not; distinct Audio style when Audio Sheet is open)
            if (!inPipMode) {
                Box(modifier = Modifier.fillMaxSize()) {
                    AppVolumePillHost(
                        viewModel = viewModel,
                        isAudioPlayer = showAudioSheet,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .displayCutoutPadding()
                            .statusBarsPadding()
                            .padding(top = if (showAudioSheet) 62.dp else 16.dp),
                    )
                }
            }

            // Full-Screen Live-Preview Themes Gallery
            AnimatedVisibility(
                visible = showThemesScreen,
                enter = slideInVertically { it / 4 } + fadeIn(),
                exit = slideOutVertically { it / 4 } + fadeOut(),
            ) {
                val activePrefs by viewModel.playbackPreferences.collectAsStateWithLifecycle()
                val activeThemeId = runCatching {
                    AppThemeId.valueOf(activePrefs.appThemeId)
                }.getOrDefault(AppThemeId.OTTOMAN_ROYAL)
                ThemesScreen(
                    selectedThemeId = activeThemeId,
                    followSystemLightDark = activePrefs.themeFollowSystemLightDark,
                    autoIslamicThemeEnabled = activePrefs.autoIslamicThemeEnabled,
                    onSelectTheme = { viewModel.setAppThemeId(it) },
                    onToggleFollowSystemLightDark = { viewModel.setThemeFollowSystemLightDark(it) },
                    onToggleAutoIslamicTheme = { viewModel.setAutoIslamicThemeEnabled(it) },
                    onBack = { showThemesScreen = false },
                )
            }

            // Unified Video Editor Overlay (opened from Video menu, Player More > Edit, or multi-select Merge)
            videoEditorClips?.let { clips ->
                val libraryState by viewModel.libraryState.collectAsStateWithLifecycle()
                val exportState by exportCoordinator.state.collectAsStateWithLifecycle()
                VideoEditorScreen(
                    initialClips = clips,
                    allLibraryVideos = libraryState.videos,
                    exportState = exportState,
                    onRunExport = { label, block ->
                        exportCoordinator.start(
                            context = context,
                            label = label,
                            task = block,
                            onSuccess = { out ->
                                viewModel.scanMedia()
                                coroutineScope.launch { snackbarHostState.showSnackbar("Saved to ${out.relativeFolder}") }
                            },
                        )
                    },
                    onCancelExport = { exportCoordinator.cancel(context) },
                    onResetExportState = { exportCoordinator.reset() },
                    onPlayOutput = { out ->
                        runCatching { Uri.parse(out.uri) }.getOrNull()?.let { parsed ->
                            val kind = if (out.mimeType.startsWith("video/")) MediaKind.VIDEO else MediaKind.AUDIO
                            viewModel.openExternalUri(parsed, forceKind = kind)
                            videoEditorClips = null
                        }
                    },
                    onBack = { videoEditorClips = null },
                )
            }

            // Unified Waveform Audio Editor Overlay (opened from Audio menu or multi-select Merge)
            audioEditorTracks?.let { tracks ->
                val libraryState by viewModel.libraryState.collectAsStateWithLifecycle()
                val exportState by exportCoordinator.state.collectAsStateWithLifecycle()
                AudioEditorScreen(
                    initialTracks = tracks,
                    allLibraryAudio = libraryState.audioTracks,
                    exportState = exportState,
                    onRunExport = { label, block ->
                        exportCoordinator.start(
                            context = context,
                            label = label,
                            task = block,
                            onSuccess = { out ->
                                viewModel.scanMedia()
                                coroutineScope.launch { snackbarHostState.showSnackbar("Saved to ${out.relativeFolder}") }
                            },
                        )
                    },
                    onCancelExport = { exportCoordinator.cancel(context) },
                    onResetExportState = { exportCoordinator.reset() },
                    onPlayOutput = { out ->
                        runCatching { Uri.parse(out.uri) }.getOrNull()?.let { parsed ->
                            viewModel.openExternalUri(parsed, forceKind = MediaKind.AUDIO)
                            audioEditorTracks = null
                        }
                    },
                    onAssignRingtoneOutput = { out, target ->
                        val synthetic = MediaItemData(
                            id = out.uri.hashCode().toLong(),
                            uri = out.uri,
                            title = out.displayName,
                            artistOrFolder = "VeloPlay",
                            folderName = out.relativeFolder,
                            folderPath = out.relativeFolder,
                            mimeType = out.mimeType,
                            kind = MediaKind.AUDIO,
                            durationMs = out.durationMs,
                            sizeBytes = out.sizeBytes,
                            dateAddedSec = System.currentTimeMillis() / 1000L,
                        )
                        applyRingtoneWithPrompt(synthetic, target)
                    },
                    onBack = { audioEditorTracks = null },
                )
            }

            // Lazy Video / Audio Editor Overlay (instantiated ONLY when user opens a tool)
            if (activeVideoTool != null || activeAudioTool != null) {
                EditorToolOverlayHost(
                    viewModel = viewModel,
                    coordinator = exportCoordinator,
                    videoTool = activeVideoTool,
                    audioTool = activeAudioTool,
                    snackbarHostState = snackbarHostState,
                    onClose = {
                        activeVideoTool = null
                        activeAudioTool = null
                    },
                )
            }

            // Dedicated Full-Screen Private Vault Overlay (only shown after PIN / biometric unlock)
            AnimatedVisibility(
                visible = isVaultScreenOpen && isVaultUnlockedGlobal,
                enter = slideInVertically { it / 5 } + fadeIn(tween(200)),
                exit = slideOutVertically { it / 5 } + fadeOut(tween(180)),
            ) {
                PrivateVaultOverlayHost(
                    viewModel = viewModel,
                    snackbarHostState = snackbarHostState,
                    onOpenPhotoViewer = { photos, idx -> vaultPhotoViewerState = photos to idx },
                    onExportVaultBackup = launchExportVaultBackup,
                    onImportVaultBackup = launchImportVaultBackup,
                    onClose = { viewModel.closeVaultScreen() },
                )
            }

            // Branded Islamic Emerald & Gold Splash Screen
            AnimatedVisibility(
                visible = showSplash,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                BrandSplashScreen()
            }

            // Full-screen App Lock overlay (PIN / Biometric, default OFF)
            if (isAppLocked && !inPipMode && !showSplash) {
                com.example.ui.components.AppLockOverlay(
                    biometricEnabled = appLockBiometricGlobal,
                    onVerifyPin = { pin -> viewModel.verifyAppLockPin(pin) },
                    getLockoutRemainingMs = { viewModel.getAppLockLockoutRemainingMs() },
                    onUnlocked = { viewModel.unlockApp() },
                )
            }
        }
    }

    if (showAppLockPinSetupDialog) {
        VaultPinDialog(
            isSettingUp = true,
            biometricEnabled = false,
            titleOverride = if (hasAppLockPinGlobal && !enableAppLockAfterPinSetup) "Change App Lock PIN" else "Create App Lock PIN",
            onSetPin = { pin ->
                viewModel.setAppLockPin(pin)
                if (enableAppLockAfterPinSetup) {
                    viewModel.setAppLockEnabled(true)
                }
                coroutineScope.launch {
                    snackbarHostState.showSnackbar(
                        if (enableAppLockAfterPinSetup) "App Lock enabled" else "App Lock PIN updated",
                    )
                }
            },
            onVerifyPin = { false },
            onBiometricUnlocked = {},
            onDismiss = {
                showAppLockPinSetupDialog = false
                enableAppLockAfterPinSetup = false
            },
        )
    }

    if (showAppLockDisableVerifyDialog) {
        VaultPinDialog(
            isSettingUp = false,
            biometricEnabled = appLockBiometricGlobal,
            titleOverride = "Disable App Lock",
            onSetPin = {},
            onVerifyPin = { pin ->
                val ok = viewModel.verifyAppLockPin(pin)
                if (ok) {
                    viewModel.setAppLockEnabled(false)
                    coroutineScope.launch { snackbarHostState.showSnackbar("App Lock disabled") }
                }
                ok
            },
            onBiometricUnlocked = {
                showAppLockDisableVerifyDialog = false
                viewModel.setAppLockEnabled(false)
                coroutineScope.launch { snackbarHostState.showSnackbar("App Lock disabled") }
            },
            getLockoutRemainingMs = { viewModel.getAppLockLockoutRemainingMs() },
            onDismiss = { showAppLockDisableVerifyDialog = false },
        )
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
        val customPresets by viewModel.customEqPresets.collectAsStateWithLifecycle()
        val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
        val outputLabel = remember(showProAudioSheet) { viewModel.getCurrentAudioOutputLabel() }
        ProAudioBottomSheet(
            eqState = eqState,
            customPresets = customPresets,
            isPlaying = playbackState.isPlaying,
            isMuted = playbackState.isMuted,
            skipSilence = playbackState.skipSilence,
            pitch = playbackState.pitch,
            visualizerFramesFlow = viewModel.visualizerFrames,
            outputDeviceLabel = outputLabel,
            onBoostChange = { viewModel.setVolumeBoostPercent(it) },
            onBoostDrag = { viewModel.dragVolumeBoostPercent(it) },
            onBoostCommit = { viewModel.commitVolumeBoostPercent(it) },
            onEqDrag = { viewModel.dragEqualizerState(it) },
            onEqCommit = { viewModel.commitDraggedEqualizerState(it) },
            onToggleMute = { viewModel.playerController.toggleMute() },
            onToggleEq = { viewModel.setEqualizerEnabled(it) },
            onSetCompareBypass = { viewModel.setEqCompareBypass(it) },
            onSelectPreset = { viewModel.selectEqualizerPreset(it) },
            onApplyCustomPreset = { viewModel.applyCustomEqPreset(it) },
            onSaveCustomPreset = { viewModel.saveCustomEqPreset(it) },
            onRenameCustomPreset = { id, name -> viewModel.renameCustomEqPreset(id, name) },
            onDeleteCustomPreset = { viewModel.deleteCustomEqPreset(it) },
            onUpdateBand = { idx, db -> viewModel.updateEqualizerBand(idx, db) },
            onUpdateBass = { viewModel.updateBassBoost(it) },
            onUpdateVirtualizer = { viewModel.updateVirtualizer(it) },
            onUpdatePreamp = { viewModel.updatePreampDb(it) },
            onUpdateLoudnessGainMb = { viewModel.updateLoudnessGainMb(it) },
            onUpdateStereoBalance = { viewModel.updateStereoBalance(it) },
            onToggleMono = { viewModel.toggleMonoAudio(it) },
            onToggleVocalReduce = { viewModel.toggleVocalReduce(it) },
            onTogglePerMediaMemory = { viewModel.togglePerMediaEqMemory(it) },
            onSelectReverb = { viewModel.updateReverbPreset(it) },
            onUpdateReverbStrength = { viewModel.updateReverbStrength(it) },
            onToggleVoiceClarity = { viewModel.toggleVoiceClarity(it) },
            onToggleNightMode = { viewModel.toggleNightMode(it) },
            onToggleSkipSilence = { viewModel.playerController.setSkipSilence(it) },
            onPitchChange = { viewModel.playerController.setPitch(it, persist = true) },
            onPitchDrag = { viewModel.playerController.setPitch(it, persist = false) },
            onResetEq = { viewModel.resetEqualizer() },
            onPersistEqNow = { viewModel.persistEqualizerNow() },
            onSetMeterActive = { viewModel.setVisualizerVisible(it) },
            onDismiss = { showProAudioSheet = false },
        )
    }

    val activeTagTarget = tagEditorItem ?: if (showLyricsEditor) rootPlayback.currentItem else null
    if (activeTagTarget != null) {
        val mediaTagsMap by viewModel.mediaTagsMap.collectAsStateWithLifecycle()
        LyricsTagEditorSheet(
            item = activeTagTarget,
            existingTag = mediaTagsMap[activeTagTarget.uri],
            onSave = { tag ->
                viewModel.saveMediaTag(tag)
                coroutineScope.launch { snackbarHostState.showSnackbar("Tags saved") }
            },
            onDismiss = {
                showLyricsEditor = false
                tagEditorItem = null
            },
        )
    }

    ringtoneTargetItem?.let { item ->
        SetRingtoneDialog(
            title = item.title,
            onSelect = { target ->
                ringtoneTargetItem = null
                applyRingtoneWithPrompt(item, target)
            },
            onDismiss = { ringtoneTargetItem = null },
        )
    }

    moveCopyTargets?.let { targets ->
        val kind = targets.firstOrNull()?.kind ?: MediaKind.VIDEO
        MoveCopyFolderDialog(
            kind = kind,
            itemCount = targets.size,
            isMove = moveCopyIsMove,
            isBusy = moveCopyBusy,
            progress = moveCopyProgress,
            errorMessage = moveCopyError,
            onSelectFolder = { folder ->
                moveCopyBusy = true
                moveCopyProgress = 0f
                moveCopyError = null
                coroutineScope.launch {
                    val outcome = MediaFileOperations.transferMediaToFolder(
                        context = context,
                        items = targets,
                        targetRelativeFolder = folder,
                        deleteSourceAfterCopy = moveCopyIsMove,
                        onProgress = { moveCopyProgress = it },
                    )
                    moveCopyBusy = false
                    when (outcome) {
                        is MediaFileOperations.TransferOutcome.Completed -> {
                            moveCopyTargets = null
                            viewModel.scanMedia()
                            snackbarHostState.showSnackbar(
                                "${if (outcome.moved) "Moved" else "Copied"} ${outcome.count} item(s) to ${outcome.targetFolder}",
                            )
                        }
                        is MediaFileOperations.TransferOutcome.NeedsSourceDeleteConfirmation -> {
                            moveCopyTargets = null
                            runCatching {
                                deleteConfirmLauncher.launch(IntentSenderRequest.Builder(outcome.intentSender).build())
                            }
                            snackbarHostState.showSnackbar("Copied ${outcome.copiedCount} item(s). Confirm removing originals.")
                        }
                        is MediaFileOperations.TransferOutcome.Failed -> {
                            moveCopyError = outcome.reason
                        }
                    }
                }
            },
            onPickSafFolder = {
                runCatching { moveCopySafTreeLauncher.launch(null) }
                    .onFailure { moveCopyError = "Could not open folder picker" }
            },
            onDismiss = {
                if (!moveCopyBusy) moveCopyTargets = null
            },
        )
    }

    if (showVaultPinDialog) {
        val vaultBiometricEnabled by viewModel.vaultBiometricEnabled.collectAsStateWithLifecycle()
        VaultPinDialog(
            isSettingUp = vaultDialogSetupMode,
            biometricEnabled = vaultBiometricEnabled,
            titleOverride = if (pendingRemovePinAuth) "Verify PIN to Remove Lock" else null,
            onSetPin = { pin ->
                viewModel.setVaultPin(pin)
                if (pendingOpenVaultAfterAuth) {
                    pendingOpenVaultAfterAuth = false
                    viewModel.openVaultScreen()
                }
            },
            onVerifyPin = { pin ->
                val ok = viewModel.verifyVaultPin(pin)
                if (ok) {
                    if (pendingRemovePinAuth) {
                        pendingRemovePinAuth = false
                        viewModel.ensureVaultLoaded()
                        vaultRemoveError = null
                        showVaultRemovePinSafety = true
                    } else if (pendingOpenVaultAfterAuth) {
                        pendingOpenVaultAfterAuth = false
                        viewModel.openVaultScreen()
                    }
                }
                ok
            },
            onBiometricUnlocked = {
                viewModel.setVaultUnlocked(true)
                if (pendingRemovePinAuth) {
                    pendingRemovePinAuth = false
                    viewModel.ensureVaultLoaded()
                    vaultRemoveError = null
                    showVaultRemovePinSafety = true
                } else if (pendingOpenVaultAfterAuth) {
                    pendingOpenVaultAfterAuth = false
                    viewModel.openVaultScreen()
                } else {
                    viewModel.ensureVaultLoaded()
                }
                showVaultPinDialog = false
            },
            onDismiss = {
                pendingOpenVaultAfterAuth = false
                pendingRemovePinAuth = false
                showVaultPinDialog = false
            },
            getLockoutRemainingMs = { viewModel.getVaultLockoutRemainingMs() },
        )
    }

    if (showVaultRemovePinSafety) {
        val vaultIndexState by viewModel.vaultIndex.collectAsStateWithLifecycle()
        val vaultProgressState by viewModel.vaultProgress.collectAsStateWithLifecycle()
        val hasPersistedData = remember(vaultIndexState.entries.size, showVaultRemovePinSafety) {
            viewModel.vaultStorage.hasPersistedVaultData()
        }
        VaultRemovePinSafetyDialog(
            encryptedFileCount = vaultIndexState.entries.size,
            hasPersistedData = hasPersistedData,
            isBusy = vaultRemoveBusy,
            progressFraction = vaultProgressState.fraction,
            progressLabel = vaultProgressState.label.ifBlank { vaultProgressState.detail },
            errorText = vaultRemoveError,
            onRestoreAllAndRemovePin = {
                val entriesToRestore = vaultIndexState.entries.toList()
                if (entriesToRestore.isEmpty()) {
                    vaultRemoveError = "No indexed files found to restore. Export a backup instead."
                    return@VaultRemovePinSafetyDialog
                }
                vaultRemoveBusy = true
                vaultRemoveError = null
                coroutineScope.launch {
                    val res = viewModel.vaultStorage.restoreEntries(
                        entries = entriesToRestore,
                        deleteAfterRestore = true,
                    )
                    vaultRemoveBusy = false
                    val remaining = viewModel.vaultIndex.value.entries.size
                    when {
                        res is VaultOperationResult.Success && remaining == 0 -> {
                            viewModel.clearVaultPin()
                            showVaultRemovePinSafety = false
                            viewModel.scanMedia()
                            snackbarHostState.showSnackbar("All files restored and Vault PIN removed")
                        }
                        res is VaultOperationResult.Success -> {
                            vaultRemoveError = "$remaining file(s) still remain in Vault. PIN was kept active."
                        }
                        res is VaultOperationResult.Failure -> {
                            vaultRemoveError = "${res.message} PIN was kept active to protect your files."
                        }
                    }
                }
            },
            onExportBackupAndRemovePin = {
                clearPinAfterBackupExport = true
                vaultRemoveError = null
                launchExportVaultBackup()
            },
            onConfirmEmptyRemovePin = {
                viewModel.clearVaultPin()
                showVaultRemovePinSafety = false
                coroutineScope.launch { snackbarHostState.showSnackbar("Vault PIN removed") }
            },
            onDismiss = {
                if (!vaultRemoveBusy) {
                    clearPinAfterBackupExport = false
                    vaultRemoveError = null
                    showVaultRemovePinSafety = false
                }
            },
        )
    }

    if (showVaultMissingPinRecovery) {
        val vaultIndexState by viewModel.vaultIndex.collectAsStateWithLifecycle()
        val vaultProgressState by viewModel.vaultProgress.collectAsStateWithLifecycle()
        VaultMissingPinRecoveryDialog(
            encryptedFileCount = vaultIndexState.entries.size,
            isBusy = vaultRemoveBusy,
            progressFraction = vaultProgressState.fraction,
            progressLabel = vaultProgressState.label.ifBlank { vaultProgressState.detail },
            errorText = vaultRemoveError,
            onSetNewPin = {
                showVaultMissingPinRecovery = false
                pendingOpenVaultAfterAuth = true
                pendingRemovePinAuth = false
                vaultDialogSetupMode = true
                showVaultPinDialog = true
            },
            onRestoreAllFiles = {
                val entriesToRestore = vaultIndexState.entries.toList()
                if (entriesToRestore.isEmpty()) {
                    vaultRemoveError = "No indexed files found to restore."
                    return@VaultMissingPinRecoveryDialog
                }
                vaultRemoveBusy = true
                vaultRemoveError = null
                coroutineScope.launch {
                    val res = viewModel.vaultStorage.restoreEntries(
                        entries = entriesToRestore,
                        deleteAfterRestore = true,
                    )
                    vaultRemoveBusy = false
                    when (res) {
                        is VaultOperationResult.Success -> {
                            viewModel.scanMedia()
                            if (viewModel.vaultIndex.value.entries.isEmpty()) {
                                showVaultMissingPinRecovery = false
                            }
                            snackbarHostState.showSnackbar(res.message)
                        }
                        is VaultOperationResult.Failure -> {
                            vaultRemoveError = res.message
                        }
                    }
                }
            },
            onExportBackup = {
                clearPinAfterBackupExport = false
                launchExportVaultBackup()
            },
            onDismiss = {
                if (!vaultRemoveBusy) {
                    vaultRemoveError = null
                    showVaultMissingPinRecovery = false
                }
            },
        )
    }

    pendingVaultBackupExportUri?.let { exportUri ->
        VaultPinDialog(
            isSettingUp = true,
            biometricEnabled = false,
            titleOverride = "Set Backup PIN",
            onSetPin = { pin ->
                pendingVaultBackupExportUri = null
                val shouldClearPin = clearPinAfterBackupExport
                clearPinAfterBackupExport = false
                coroutineScope.launch {
                    val res = viewModel.vaultStorage.exportEncryptedBackup(exportUri, pin)
                    when (res) {
                        is VaultOperationResult.Success -> {
                            if (shouldClearPin) {
                                viewModel.clearVaultPin()
                                showVaultRemovePinSafety = false
                                snackbarHostState.showSnackbar("Backup saved and Vault PIN removed (key preserved)")
                            } else {
                                snackbarHostState.showSnackbar(res.message)
                            }
                        }
                        is VaultOperationResult.Failure -> {
                            if (shouldClearPin) {
                                vaultRemoveError = "Backup failed: ${res.message}. PIN was kept active."
                            }
                            snackbarHostState.showSnackbar(res.message)
                        }
                    }
                }
            },
            onVerifyPin = { true },
            onBiometricUnlocked = {},
            onDismiss = {
                pendingVaultBackupExportUri = null
                clearPinAfterBackupExport = false
            },
        )
    }

    pendingVaultBackupImportUri?.let { importUri ->
        VaultPinDialog(
            isSettingUp = true,
            biometricEnabled = false,
            titleOverride = "Enter Backup PIN",
            onSetPin = { pin ->
                pendingVaultBackupImportUri = null
                coroutineScope.launch {
                    val res = viewModel.vaultStorage.importEncryptedBackup(importUri, pin)
                    snackbarHostState.showSnackbar(
                        when (res) {
                            is VaultOperationResult.Success -> res.message
                            is VaultOperationResult.Failure -> res.message
                        },
                    )
                }
            },
            onVerifyPin = { true },
            onBiometricUnlocked = {},
            onDismiss = { pendingVaultBackupImportUri = null },
        )
    }

    vaultPhotoViewerState?.let { (photos, initialIdx) ->
        VaultPhotoPagerViewer(
            photos = photos,
            initialIndex = initialIdx,
            vaultStorage = viewModel.vaultStorage,
            onClose = { vaultPhotoViewerState = null },
            onDelete = { entry ->
                coroutineScope.launch {
                    viewModel.vaultStorage.deleteEntries(setOf(entry.id))
                    val remaining = photos.filterNot { it.id == entry.id }
                    vaultPhotoViewerState = if (remaining.isEmpty()) null else remaining to initialIdx.coerceAtMost(remaining.lastIndex)
                    snackbarHostState.showSnackbar("Deleted from Vault")
                }
            },
            onShare = { entry ->
                coroutineScope.launch {
                    val tmp = viewModel.vaultStorage.prepareTempDecryptedDocument(entry)
                    if (tmp != null) {
                        val contentUri = runCatching {
                            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", tmp)
                        }.getOrNull()
                        if (contentUri != null) {
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = entry.mimeType.ifBlank { "image/*" }
                                putExtra(Intent.EXTRA_STREAM, contentUri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            viewModel.markVaultExternalDocLaunched()
                            runCatching { context.startActivity(Intent.createChooser(shareIntent, "Share Photo")) }
                                .onFailure { snackbarHostState.showSnackbar("No app available to share") }
                        }
                    } else {
                        snackbarHostState.showSnackbar("Could not prepare photo for sharing")
                    }
                }
            },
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
    onEditVideo: (MediaItemData) -> Unit = {},
    onMergeVideos: (List<MediaItemData>) -> Unit = {},
    onMoveTo: (List<MediaItemData>) -> Unit = {},
    onCopyTo: (List<MediaItemData>) -> Unit = {},
    onPickSubtitles: (MediaItemData) -> Unit = {},
    onLaunchDeleteConfirm: (android.content.IntentSender) -> Unit,
    onOpenVault: () -> Unit = {},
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
        onEditVideo = onEditVideo,
        onMoveTo = { onMoveTo(listOf(it)) },
        onCopyTo = { onCopyTo(listOf(it)) },
        onShare = { item ->
            if (!MediaFileOperations.shareMedia(context, item)) {
                coroutineScope.launch { snackbarHostState.showSnackbar("Unable to share this item") }
            }
        },
        onShowInfo = onShowInfo,
        onRename = onRename,
        onDelete = { item ->
            viewModel.moveToRecycleBin(item)
            coroutineScope.launch { snackbarHostState.showSnackbar("Moved to Recycle Bin") }
        },
        onSubtitles = onPickSubtitles,
        onMergeVideos = onMergeVideos,
        onBatchMove = onMoveTo,
        onBatchCopy = onCopyTo,
        onBatchShare = { items ->
            if (!MediaFileOperations.shareMultipleMedia(context, items)) {
                coroutineScope.launch { snackbarHostState.showSnackbar("Unable to share selected items") }
            }
        },
        onBatchAddToPlaylist = { viewModel.requestAddMultipleToPlaylist(it) },
        onBatchLockToVault = { items ->
            viewModel.lockMultipleMedia(items)
            coroutineScope.launch { snackbarHostState.showSnackbar("Locked ${items.size} item(s) in Vault") }
        },
        onBatchDelete = { items ->
            viewModel.moveMultipleToRecycleBin(items)
            coroutineScope.launch { snackbarHostState.showSnackbar("Moved ${items.size} item(s) to Recycle Bin") }
        },
        onOpenSettings = { viewModel.selectTab(AppTab.SETTINGS) },
        safeModeEnabled = safeModeEnabled,
        onTurnSafeModeFeaturesBackOn = {
            viewModel.turnFeaturesBackOn()
            coroutineScope.launch {
                snackbarHostState.showSnackbar("Safe Mode off — features restored")
            }
        },
        onOpenVault = onOpenVault,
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
    onRequestVaultAuth: (hasPin: Boolean) -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenEqualizer: () -> Unit = {},
    onEditAudio: (MediaItemData) -> Unit = {},
    onMergeAudio: (List<MediaItemData>) -> Unit = {},
    onEditTags: (MediaItemData) -> Unit = {},
    onSetRingtone: (MediaItemData) -> Unit = {},
    onRename: (MediaItemData) -> Unit = {},
    onShowInfo: (MediaItemData) -> Unit = {},
    onMoveTo: (List<MediaItemData>) -> Unit = {},
    onCopyTo: (List<MediaItemData>) -> Unit = {},
    onOpenVaultPhotoViewer: (List<VaultEntry>, Int) -> Unit = { _, _ -> },
    onExportVaultBackup: () -> Unit = {},
    onImportVaultBackup: () -> Unit = {},
    onOpenVault: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val libraryState by viewModel.libraryState.collectAsStateWithLifecycle()
    val selectedMusicTab by viewModel.selectedMusicTab.collectAsStateWithLifecycle()
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val favoriteUris by viewModel.favoriteUris.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val lockedMedia by viewModel.lockedMedia.collectAsStateWithLifecycle()
    val hasVaultPin by viewModel.hasVaultPin.collectAsStateWithLifecycle()
    val isVaultUnlocked by viewModel.isVaultUnlocked.collectAsStateWithLifecycle()
    val vaultIndex by viewModel.vaultIndex.collectAsStateWithLifecycle()
    val vaultProgress by viewModel.vaultProgress.collectAsStateWithLifecycle()
    val vaultFirstNoticeDismissed by viewModel.vaultFirstNoticeDismissed.collectAsStateWithLifecycle()
    LaunchedEffect(isVaultUnlocked) {
        if (isVaultUnlocked) viewModel.ensureVaultLoaded()
    }
    val sleepTimerActiveFlow = remember(viewModel.playbackState) {
        viewModel.playbackState
            .map { it.sleepTimerRemainingSec > 0 || it.sleepAtEndOfTrack }
            .distinctUntilChanged()
    }
    val sleepTimerActive by sleepTimerActiveFlow.collectAsStateWithLifecycle(initialValue = false)

    MusicScreen(
        libraryState = libraryState,
        selectedTab = selectedMusicTab,
        currentItemUri = currentItemUri,
        isPlaying = isPlaying,
        sleepTimerActive = sleepTimerActive,
        favorites = favorites,
        favoriteUris = favoriteUris,
        recentlyPlayed = libraryState.recentlyPlayed,
        playlists = playlists,
        lockedMedia = lockedMedia,
        hasVaultPin = hasVaultPin,
        isVaultUnlocked = isVaultUnlocked,
        bottomContentPadding = bottomContentPadding,
        observePlaylistItems = { id -> viewModel.observePlaylistItems(id) },
        onSelectTab = { viewModel.selectMusicTab(it) },
        onRequestPermission = onRequestPermission,
        onOpenFile = onOpenFile,
        onSearchChange = { viewModel.updateSearchQuery(it) },
        onPlayQueue = { items, idx ->
            val target = items.getOrNull(idx)
            viewModel.playerController.playQueue(
                items = items,
                startIndex = idx,
                openVideoFullscreen = target?.kind == MediaKind.VIDEO,
                openAudioSheet = target?.kind != MediaKind.VIDEO,
            )
        },
        onToggleFavorite = { viewModel.toggleFavorite(it) },
        onAddToPlaylist = { viewModel.requestAddToPlaylist(it) },
        onAddToQueue = {
            viewModel.playerController.addToQueue(it)
            coroutineScope.launch { snackbarHostState.showSnackbar("Added to queue") }
        },
        onPlayNext = {
            viewModel.playerController.playNextInQueue(it)
            coroutineScope.launch { snackbarHostState.showSnackbar("Playing next") }
        },
        onLockToVault = { item ->
            viewModel.lockMedia(item)
            coroutineScope.launch { snackbarHostState.showSnackbar("Moved to Private Vault") }
        },
        onEditAudio = onEditAudio,
        onEditTags = onEditTags,
        onSetRingtone = onSetRingtone,
        onRename = onRename,
        onMoveTo = { onMoveTo(listOf(it)) },
        onCopyTo = { onCopyTo(listOf(it)) },
        onShare = { item ->
            if (!MediaFileOperations.shareMedia(context, item)) {
                coroutineScope.launch { snackbarHostState.showSnackbar("Unable to share this item") }
            }
        },
        onDelete = { item ->
            viewModel.moveToRecycleBin(item)
            coroutineScope.launch { snackbarHostState.showSnackbar("Moved to Recycle Bin") }
        },
        onShowInfo = onShowInfo,
        onMergeAudio = onMergeAudio,
        onBatchMove = onMoveTo,
        onBatchCopy = onCopyTo,
        onBatchShare = { items ->
            if (!MediaFileOperations.shareMultipleMedia(context, items)) {
                coroutineScope.launch { snackbarHostState.showSnackbar("Unable to share selected items") }
            }
        },
        onBatchAddToPlaylist = { viewModel.requestAddMultipleToPlaylist(it) },
        onBatchLockToVault = { items ->
            viewModel.lockMultipleMedia(items)
            coroutineScope.launch { snackbarHostState.showSnackbar("Locked ${items.size} item(s) in Vault") }
        },
        onBatchDelete = { items ->
            viewModel.moveMultipleToRecycleBin(items)
            coroutineScope.launch { snackbarHostState.showSnackbar("Moved ${items.size} item(s) to Recycle Bin") }
        },
        onCreatePlaylist = { viewModel.createPlaylist(it) },
        onDeletePlaylist = { viewModel.deletePlaylist(it) },
        onRemoveFromPlaylist = { plId, uri -> viewModel.removeItemFromPlaylist(plId, uri) },
        onRequestVaultAuth = { onRequestVaultAuth(hasVaultPin) },
        onLockVault = { viewModel.setVaultUnlocked(false) },
        onUnlockMedia = { uri ->
            viewModel.unlockMedia(uri)
            coroutineScope.launch { snackbarHostState.showSnackbar("Restored from Vault") }
        },
        vaultStorage = viewModel.vaultStorage,
        vaultIndex = vaultIndex,
        vaultProgress = vaultProgress,
        vaultFirstNoticeDismissed = vaultFirstNoticeDismissed,
        onDismissVaultFirstNotice = { viewModel.dismissVaultFirstNotice() },
        onOpenVaultPhotoViewer = onOpenVaultPhotoViewer,
        onPlayVaultMedia = { entry, list -> viewModel.playVaultMedia(entry, list) },
        onOpenVaultDocument = { entry ->
            coroutineScope.launch {
                val temp = viewModel.vaultStorage.prepareTempDecryptedDocument(entry)
                if (temp == null) {
                    snackbarHostState.showSnackbar("Could not decrypt document (check free storage).")
                } else {
                    val uri = runCatching {
                        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", temp)
                    }.getOrNull()
                    if (uri != null) {
                        val intent = Intent(Intent.ACTION_VIEW).apply {
                            setDataAndType(uri, entry.mimeType.ifBlank { "*/*" })
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        viewModel.markVaultExternalDocLaunched()
                        runCatching { context.startActivity(Intent.createChooser(intent, "Open Document")) }
                            .onFailure { snackbarHostState.showSnackbar("No app installed to open this file type") }
                    }
                }
            }
        },
        onExportVaultBackup = onExportVaultBackup,
        onImportVaultBackup = onImportVaultBackup,
        onShowVaultMessage = { msg -> coroutineScope.launch { snackbarHostState.showSnackbar(msg) } },
        onSetVaultPickingFiles = { picking -> viewModel.isPickingVaultFiles = picking },
        onOpenEqualizer = onOpenEqualizer,
        onOpenSleepTimer = onOpenSleepTimer,
        onOpenSettings = { viewModel.selectTab(AppTab.SETTINGS) },
        onOpenVault = onOpenVault,
        modifier = modifier,
    )
}

@Composable
private fun ToolsTabHost(
    viewModel: MainViewModel,
    hasActiveMedia: Boolean,
    bottomContentPadding: Dp,
    snackbarHostState: SnackbarHostState,
    onPickVideoToConvert: () -> Unit,
    onPickSubtitleFile: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenNetworkStream: () -> Unit,
    onImportM3u: () -> Unit,
    onExportM3u: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenRecycleBin: () -> Unit,
    onOpenDuplicateFinder: () -> Unit,
    onOpenCarMode: () -> Unit,
    onOpenThemes: () -> Unit = {},
    onOpenVideoTool: (VideoToolKind) -> Unit = {},
    onOpenAudioTool: (AudioToolKind) -> Unit = {},
    onOpenEqualizer: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val libraryState by viewModel.libraryState.collectAsStateWithLifecycle()
    val conversionState by viewModel.conversionState.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val recycleBin by viewModel.recycleBinItems.collectAsStateWithLifecycle()
    val lockedMedia by viewModel.lockedMedia.collectAsStateWithLifecycle()

    ToolsScreen(
        videos = libraryState.videos,
        conversionState = conversionState,
        sleepTimerRemainingSec = playbackState.sleepTimerRemainingSec,
        sleepAtEndOfTrack = playbackState.sleepAtEndOfTrack,
        playbackSpeed = playbackState.playbackSpeed,
        pitch = playbackState.pitch,
        subtitleDelayMs = playbackState.subtitleSettings.delayMs,
        abLoopStartMs = playbackState.abStartMs,
        abLoopEndMs = playbackState.abEndMs,
        hasActiveMedia = hasActiveMedia,
        recycleBinCount = recycleBin.size,
        lockedVaultCount = lockedMedia.size,
        bottomContentPadding = bottomContentPadding,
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
        onSpeedChange = { viewModel.playerController.setPlaybackSpeed(it) },
        onPitchChange = { viewModel.playerController.setPitch(it) },
        onOpenEqualizer = onOpenEqualizer,
        onPickSubtitleFile = onPickSubtitleFile,
        onSubtitleDelayChange = { viewModel.playerController.updateSubtitleDelayMs(it) },
        onSetAbLoopPoint = {
            if (!hasActiveMedia) {
                coroutineScope.launch { snackbarHostState.showSnackbar("Play a track or video first to set A-B loop") }
            } else {
                viewModel.playerController.setAbLoopPoint()
            }
        },
        onClearAbLoop = { viewModel.playerController.clearAbLoop() },
        onOpenDuplicatesFinder = onOpenDuplicateFinder,
        onOpenRecycleBin = onOpenRecycleBin,
        onOpenVault = { viewModel.openVaultScreen() },
        onOpenNetworkStream = onOpenNetworkStream,
        onImportM3u = onImportM3u,
        onExportM3u = onExportM3u,
        onOpenCarMode = onOpenCarMode,
        onCleanCache = {
            viewModel.clearThumbnailCache(context) { freed ->
                coroutineScope.launch {
                    snackbarHostState.showSnackbar("Cleared ${formatFileSize(freed)} cache")
                }
            }
        },
        onOpenHistory = onOpenHistory,
        onOpenThemes = onOpenThemes,
        onOpenVideoTool = onOpenVideoTool,
        onOpenAudioTool = onOpenAudioTool,
        onOpenSettings = { viewModel.selectTab(AppTab.SETTINGS) },
        modifier = modifier,
    )
}

@Composable
private fun EqTabHost(
    viewModel: MainViewModel,
    isPlaying: Boolean,
    visualizerEnabled: Boolean,
    isScreenOn: Boolean,
    bottomContentPadding: Dp,
    modifier: Modifier = Modifier,
) {
    val eqState by viewModel.equalizerState.collectAsStateWithLifecycle()
    val customPresets by viewModel.customEqPresets.collectAsStateWithLifecycle()
    val visualizerStyle by viewModel.visualizerStyle.collectAsStateWithLifecycle()
    val visualizerSensitivity by viewModel.visualizerSensitivity.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val outputLabel = remember { viewModel.getCurrentAudioOutputLabel() }

    EqScreen(
        eqState = eqState,
        customPresets = customPresets,
        outputDeviceLabel = outputLabel,
        isPlaying = isPlaying,
        isMuted = playbackState.isMuted,
        skipSilence = playbackState.skipSilence,
        pitch = playbackState.pitch,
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
        onSetCompareBypass = { viewModel.setEqCompareBypass(it) },
        onSelectPreset = { viewModel.selectEqualizerPreset(it) },
        onApplyCustomPreset = { viewModel.applyCustomEqPreset(it) },
        onSaveCustomPreset = { viewModel.saveCustomEqPreset(it) },
        onRenameCustomPreset = { id, name -> viewModel.renameCustomEqPreset(id, name) },
        onDeleteCustomPreset = { viewModel.deleteCustomEqPreset(it) },
        onUpdateBand = { idx, db -> viewModel.updateEqualizerBand(idx, db) },
        onUpdateBass = { viewModel.updateBassBoost(it) },
        onUpdateVirtualizer = { viewModel.updateVirtualizer(it) },
        onUpdatePreamp = { viewModel.updatePreampDb(it) },
        onUpdateLoudnessGainMb = { viewModel.updateLoudnessGainMb(it) },
        onUpdateStereoBalance = { viewModel.updateStereoBalance(it) },
        onToggleMono = { viewModel.toggleMonoAudio(it) },
        onToggleVocalReduce = { viewModel.toggleVocalReduce(it) },
        onTogglePerMediaMemory = { viewModel.togglePerMediaEqMemory(it) },
        onSelectReverb = { viewModel.updateReverbPreset(it) },
        onUpdateReverbStrength = { viewModel.updateReverbStrength(it) },
        onToggleVoiceClarity = { viewModel.toggleVoiceClarity(it) },
        onToggleNightMode = { viewModel.toggleNightMode(it) },
        onToggleSkipSilence = { viewModel.playerController.setSkipSilence(it) },
        onPitchChange = { viewModel.playerController.setPitch(it, persist = true) },
        onPitchDrag = { viewModel.playerController.setPitch(it, persist = false) },
        onResetEq = { viewModel.resetEqualizer() },
        onOpenSettings = { viewModel.selectTab(AppTab.SETTINGS) },
        onPersistEqNow = { viewModel.persistEqualizerNow() },
        onSetMeterActive = { viewModel.setVisualizerVisible(it) },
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
    onRequestRemoveVaultPin: () -> Unit,
    onOpenNetworkStream: () -> Unit,
    onImportM3u: () -> Unit,
    onExportM3u: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenRecycleBin: () -> Unit,
    onOpenDuplicateFinder: () -> Unit,
    onOpenCarMode: () -> Unit,
    onOpenThemes: () -> Unit = {},
    onOpenEqualizer: () -> Unit = {},
    onOpenVault: () -> Unit = {},
    onSetupAppLockPin: () -> Unit = {},
    onChangeAppLockPin: () -> Unit = {},
    onDisableAppLockRequest: () -> Unit = {},
    onExportVaultBackup: () -> Unit = {},
    onImportVaultBackup: () -> Unit = {},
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
    val audioPlayerStyle by viewModel.audioPlayerStyle.collectAsStateWithLifecycle()
    val visualizerStyle by viewModel.visualizerStyle.collectAsStateWithLifecycle()
    val visualizerSensitivity by viewModel.visualizerSensitivity.collectAsStateWithLifecycle()
    val playbackPrefs by viewModel.playbackPreferences.collectAsStateWithLifecycle()
    val hasVaultPin by viewModel.hasVaultPin.collectAsStateWithLifecycle()
    val vaultBiometricEnabled by viewModel.vaultBiometricEnabled.collectAsStateWithLifecycle()
    val vaultFlagSecureEnabled by viewModel.vaultFlagSecureEnabled.collectAsStateWithLifecycle()
    val vaultAutoLockSeconds by viewModel.vaultAutoLockSeconds.collectAsStateWithLifecycle()
    val hasAppLockPin by viewModel.hasAppLockPin.collectAsStateWithLifecycle()
    val appLockBiometricEnabled by viewModel.appLockBiometricEnabled.collectAsStateWithLifecycle()
    val selfTestState by viewModel.selfTestState.collectAsStateWithLifecycle()
    val thumbnailCacheBytes by viewModel.thumbnailCacheBytes.collectAsStateWithLifecycle()
    val cacheBreakdown by viewModel.cacheBreakdown.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) {
        viewModel.refreshThumbnailCacheSize(context)
    }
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
        audioPlayerStyle = audioPlayerStyle,
        visualizerEnabled = visualizerEnabled,
        visualizerStyle = visualizerStyle,
        visualizerSensitivity = visualizerSensitivity,
        visualizerFramesFlow = viewModel.visualizerFrames,
        isScreenOn = isScreenOn,
        isPlaying = isPlaying,
        playbackPrefs = playbackPrefs,
        crossfadeStatus = crossfadeStatus,
        hasVaultPin = hasVaultPin,
        vaultBiometricEnabled = vaultBiometricEnabled,
        thumbnailCacheBytes = thumbnailCacheBytes,
        cacheBreakdown = cacheBreakdown,
        bottomContentPadding = bottomContentPadding,
        onOpenThemes = onOpenThemes,
        onOpenEqualizer = onOpenEqualizer,
        onToggleThemeFollowSystem = { viewModel.setThemeFollowSystemLightDark(it) },
        onSelectFontSizeScale = { viewModel.setFontSizeScale(it) },
        onToggleBoldText = { viewModel.setBoldTextEnabled(it) },
        onToggleShowTabLabels = { viewModel.setShowTabLabels(it) },
        onSelectAppLanguage = { viewModel.setAppLanguage(it) },
        onSelectHdrMode = { viewModel.setHdrMode(it) },
        onSelectDecoderMode = { mode ->
            viewModel.setDecoderMode(mode)
            coroutineScope.launch { snackbarHostState.showSnackbar("Decoder set to ${mode.label}") }
        },
        onSelectHudStyle = { viewModel.setHudStyle(it) },
        onToggleGestureBrightness = { viewModel.setGestureBrightnessEnabled(it) },
        onToggleGestureVolume = { viewModel.setGestureVolumeEnabled(it) },
        onToggleGestureSeek = { viewModel.setGestureSeekEnabled(it) },
        onToggleGesturePinchZoom = { viewModel.setGesturePinchZoomEnabled(it) },
        onToggleGestureDoubleTapCenter = { viewModel.setGestureDoubleTapCenterPlayPause(it) },
        onToggleGestureDoubleTapSeek = { viewModel.setGestureDoubleTapSeekEnabled(it) },
        onToggleGestureLongPressSpeed = { viewModel.setGestureLongPressSpeedEnabled(it) },
        onToggleGestureCenterSwipe = { viewModel.setGestureCenterSwipeEnabled(it) },
        onToggleGestureTripleTap = { viewModel.setGestureTripleTapEnabled(it) },
        onToggleGestureTwoFingerSpeed = { viewModel.setGestureTwoFingerSpeedEnabled(it) },
        onToggleGestureTwoFingerMute = { viewModel.setGestureTwoFingerMuteEnabled(it) },
        onToggleGestureSwipeDownMinimize = { viewModel.setGestureSwipeDownMinimizeEnabled(it) },
        onToggleGestureAudioSwipe = { viewModel.setGestureAudioSwipeEnabled(it) },
        onToggleGestureAudioLongPressQueue = { viewModel.setGestureAudioLongPressQueueEnabled(it) },
        onGestureSensitivityChange = { viewModel.setGestureSensitivity(it) },
        onToggleVideoNightMode = { viewModel.setVideoNightModeEnabled(it) },
        onVideoNightModeIntensityChange = { viewModel.setVideoNightModeIntensity(it) },
        onToggleRememberBrightness = { viewModel.setRememberBrightness(it) },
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
        onToggleCustomVolumeHud = { viewModel.setCustomVolumeHudEnabled(it) },
        onToggleShowClock = { viewModel.setShowClockInFullscreen(it) },
        onSubtitleSizeChange = { viewModel.playerController.updateSubtitleFontSize(it) },
        onSubtitleOpacityChange = { viewModel.playerController.updateSubtitleBgOpacity(it) },
        onToggleResume = { viewModel.setResumeEnabled(it) },
        onDefaultSpeedChange = { viewModel.setDefaultSpeed(it) },
        onDoubleTapSeekChange = { viewModel.setDoubleTapSeekSec(it) },
        onLongPressSpeedChange = { viewModel.setLongPressSpeed(it) },
        onToggleTextureView = { viewModel.setUseTextureView(it) },
        onSelectAudioPlayerStyle = { viewModel.setAudioPlayerStyle(it) },
        onSetupVaultPin = onSetupVaultPin,
        onToggleVaultBiometric = { viewModel.setVaultBiometricEnabled(it) },
        onClearVaultPin = onRequestRemoveVaultPin,
        vaultFlagSecureEnabled = vaultFlagSecureEnabled,
        vaultAutoLockSeconds = vaultAutoLockSeconds,
        hasAppLockPin = hasAppLockPin,
        appLockBiometricEnabled = appLockBiometricEnabled,
        onToggleAppLock = { wantEnable ->
            if (wantEnable) {
                if (hasAppLockPin) {
                    viewModel.setAppLockEnabled(true)
                    coroutineScope.launch { snackbarHostState.showSnackbar("App Lock enabled") }
                } else {
                    onSetupAppLockPin()
                }
            } else {
                onDisableAppLockRequest()
            }
        },
        onToggleAppLockBiometric = { viewModel.setAppLockBiometricEnabled(it) },
        onChangeAppLockPin = onChangeAppLockPin,
        onToggleAppFlagSecure = { enabled ->
            viewModel.setAppFlagSecureEnabled(enabled)
            coroutineScope.launch {
                snackbarHostState.showSnackbar(
                    if (enabled) "Recents preview & screenshots blocked"
                    else "Recents preview allowed (Vault stays protected)",
                )
            }
        },
        onToggleHistoryEnabled = { enabled ->
            viewModel.setHistoryEnabled(enabled)
            coroutineScope.launch {
                snackbarHostState.showSnackbar(
                    if (enabled) "Playback history enabled"
                    else "Playback history paused",
                )
            }
        },
        onClearHistoryAndCache = {
            viewModel.clearHistoryAndCache(context) { freed ->
                coroutineScope.launch {
                    snackbarHostState.showSnackbar(
                        "Cleared history & ${formatFileSize(freed).ifBlank { "0 KB" }} cache",
                    )
                }
            }
        },
        onToggleVaultFlagSecure = { viewModel.setVaultFlagSecureEnabled(it) },
        onSelectVaultAutoLockSeconds = { viewModel.setVaultAutoLockSeconds(it) },
        onOpenVault = onOpenVault,
        onExportVaultBackup = onExportVaultBackup,
        onImportVaultBackup = onImportVaultBackup,
        onClearThumbnailCache = {
            val beforeBytes = maxOf(thumbnailCacheBytes, cacheBreakdown.totalBytes)
            viewModel.clearThumbnailCache(context) { freed ->
                val afterBytes = (beforeBytes - freed).coerceAtLeast(0L)
                coroutineScope.launch {
                    snackbarHostState.showSnackbar(
                        "Cleared ${formatFileSize(freed).ifBlank { "0 KB" }} (${formatFileSize(beforeBytes).ifBlank { "0 KB" }} → ${formatFileSize(afterBytes).ifBlank { "0 KB" }})",
                    )
                }
            }
        },
        onPruneOrphanLibrary = {
            viewModel.pruneOrphanLibraryEntries(context) { removed ->
                coroutineScope.launch {
                    snackbarHostState.showSnackbar(
                        if (removed > 0) "Cleaned $removed missing library entry(s)"
                        else "No orphan library entries found",
                    )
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
    val audioPlayerStyle by viewModel.audioPlayerStyle.collectAsStateWithLifecycle()
    val doubleTapSeekSec by viewModel.doubleTapSeekSec.collectAsStateWithLifecycle()
    val playbackPrefs by viewModel.playbackPreferences.collectAsStateWithLifecycle()
    val visualizerStyle by viewModel.visualizerStyle.collectAsStateWithLifecycle()
    val visualizerSensitivity by viewModel.visualizerSensitivity.collectAsStateWithLifecycle()
    val favoriteUris by viewModel.favoriteUris.collectAsStateWithLifecycle()
    val mediaTagsMap by viewModel.mediaTagsMap.collectAsStateWithLifecycle()

    val currentItem = playbackState.currentItem
    val currentAudioUri = currentItem?.uri.orEmpty()
    val audioBookmarks by remember(currentAudioUri) {
        viewModel.observeVideoBookmarks(currentAudioUri)
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    val isFav = currentItem?.let { favoriteUris.contains(it.uri) } ?: false
    val tagOverride = currentItem?.let { mediaTagsMap[it.uri] }

    AudioPlayerSheet(
        playbackState = playbackState,
        positionStateFlow = viewModel.positionState,
        volumeBoostPercent = volumeBoostPercent,
        playerStyle = audioPlayerStyle,
        doubleTapSeekSec = doubleTapSeekSec,
        doubleTapSeekEnabled = playbackPrefs.gestureDoubleTapSeekEnabled,
        audioSwipeEnabled = playbackPrefs.gestureAudioSwipeEnabled,
        audioLongPressQueueEnabled = playbackPrefs.gestureAudioLongPressQueueEnabled,
        swipeDownMinimizeEnabled = playbackPrefs.gestureSwipeDownMinimizeEnabled,
        gestureSensitivity = playbackPrefs.gestureSensitivity,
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
        onSelectPlayerStyle = { viewModel.setAudioPlayerStyle(it) },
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
        bookmarks = audioBookmarks,
        onAddBookmark = { label, posMs ->
            if (currentAudioUri.isNotBlank()) viewModel.addVideoBookmark(currentAudioUri, posMs, label)
        },
        onDeleteBookmark = { id -> viewModel.deleteVideoBookmark(id) },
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
    onEditVideo: () -> Unit,
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val playerInstance by viewModel.playerController.playerInstance.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val volumeBoostPercent by viewModel.volumeBoostPercentFlow.collectAsStateWithLifecycle()
    val doubleTapSeekSec by viewModel.doubleTapSeekSec.collectAsStateWithLifecycle()
    val longPressSpeed by viewModel.longPressSpeed.collectAsStateWithLifecycle()
    val useTextureView by viewModel.useTextureView.collectAsStateWithLifecycle()
    val playbackPrefs by viewModel.playbackPreferences.collectAsStateWithLifecycle()

    val currentVideoUri = playbackState.currentItem?.uri.orEmpty()
    val videoBookmarks by remember(currentVideoUri) {
        viewModel.observeVideoBookmarks(currentVideoUri)
    }.collectAsStateWithLifecycle(initialValue = emptyList())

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
        brightnessGestureEnabled = playbackPrefs.gestureBrightnessEnabled,
        volumeGestureEnabled = playbackPrefs.gestureVolumeEnabled,
        seekGestureEnabled = playbackPrefs.gestureSeekEnabled,
        pinchZoomEnabled = playbackPrefs.gesturePinchZoomEnabled,
        doubleTapCenterPlayPauseEnabled = playbackPrefs.gestureDoubleTapCenterPlayPause,
        doubleTapSeekEnabled = playbackPrefs.gestureDoubleTapSeekEnabled,
        longPressSpeedEnabled = playbackPrefs.gestureLongPressSpeedEnabled,
        centerSwipeEnabled = playbackPrefs.gestureCenterSwipeEnabled,
        tripleTapEnabled = playbackPrefs.gestureTripleTapEnabled,
        twoFingerSpeedEnabled = playbackPrefs.gestureTwoFingerSpeedEnabled,
        twoFingerMuteEnabled = playbackPrefs.gestureTwoFingerMuteEnabled,
        swipeDownMinimizeEnabled = playbackPrefs.gestureSwipeDownMinimizeEnabled,
        gestureSensitivity = playbackPrefs.gestureSensitivity,
        rememberBrightness = playbackPrefs.rememberBrightness,
        savedBrightness = playbackPrefs.savedBrightness,
        onBrightnessCommit = { viewModel.setSavedBrightness(it) },
        videoNightModeEnabled = playbackPrefs.videoNightModeEnabled,
        videoNightModeIntensity = playbackPrefs.videoNightModeIntensity,
        onVideoNightModeCommit = { enabled, intensity ->
            viewModel.commitVideoNightMode(enabled, intensity)
        },
        bookmarks = videoBookmarks,
        onAddBookmark = { label, posMs ->
            if (currentVideoUri.isNotBlank()) viewModel.addVideoBookmark(currentVideoUri, posMs, label)
        },
        onDeleteBookmark = { id -> viewModel.deleteVideoBookmark(id) },
        inPipMode = inPipMode,
        onCycleDecoderMode = {
            viewModel.cycleDecoderMode()
            coroutineScope.launch {
                snackbarHostState.showSnackbar("Switching decoder mode…")
            }
        },
        onCycleHdrMode = {
            if (!com.example.ui.util.isDeviceHdrSupported(context)) {
                val next = if (playbackPrefs.hdrMode == HdrMode.FORCE_SDR) HdrMode.OFF else HdrMode.FORCE_SDR
                viewModel.setHdrMode(next)
                coroutineScope.launch {
                    snackbarHostState.showSnackbar("HDR not supported on this device • Mode: ${next.label}")
                }
            } else {
                val entries = HdrMode.entries
                val next = entries[(entries.indexOf(playbackPrefs.hdrMode) + 1) % entries.size]
                viewModel.setHdrMode(next)
                coroutineScope.launch {
                    snackbarHostState.showSnackbar("HDR mode: ${next.label}")
                }
            }
        },
        onEditVideo = onEditVideo,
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
private fun AppVolumePillHost(
    viewModel: MainViewModel,
    isAudioPlayer: Boolean,
    modifier: Modifier = Modifier,
) {
    val volumeHudState by viewModel.volumeHudState.collectAsStateWithLifecycle()
    val volumeBoostPercent by viewModel.volumeBoostPercentFlow.collectAsStateWithLifecycle()

    com.example.ui.components.AppVolumePill(
        visible = volumeHudState.visible,
        systemVolume = volumeHudState.systemVolume,
        maxSystemVolume = volumeHudState.maxSystemVolume,
        isMuted = volumeHudState.isMuted,
        volumeBoostPercent = volumeBoostPercent,
        isAudioPlayer = isAudioPlayer,
        modifier = modifier,
    )
}

private class EditorExportCoordinator {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _state = MutableStateFlow<EditorExportState>(EditorExportState.Idle)
    val state: StateFlow<EditorExportState> = _state.asStateFlow()

    @Volatile
    private var activeJob: Job? = null
    private var lastNotifMs = 0L

    val isRunning: Boolean
        get() = activeJob?.isActive == true

    fun start(
        context: Context,
        label: String,
        task: suspend ((Float) -> Unit) -> Result<ExportOutput>,
        onSuccess: (ExportOutput) -> Unit,
    ) {
        if (activeJob?.isActive == true) return
        val appCtx = context.applicationContext
        _state.value = EditorExportState.Running(label, 0f, indeterminate = true)
        MediaExportService.startExport(appCtx, label)
        val job = scope.launch {
            MediaExportService.onCancelRequested = { cancel(appCtx) }
            try {
                val result = task { p ->
                    val clamped = p.coerceIn(0f, 1f)
                    _state.value = EditorExportState.Running(label, clamped, indeterminate = clamped <= 0f)
                    val now = System.currentTimeMillis()
                    if (now - lastNotifMs >= 350L || clamped >= 1f) {
                        lastNotifMs = now
                        MediaExportService.updateProgress(appCtx, label, clamped, indeterminate = clamped <= 0f)
                    }
                }
                result.fold(
                    onSuccess = { out ->
                        _state.value = EditorExportState.Success(label, out)
                        onSuccess(out)
                    },
                    onFailure = { err ->
                        _state.value = if (err is CancellationException) {
                            EditorExportState.Cancelled(label)
                        } else {
                            EditorExportState.Error(label, err.message ?: "Export failed")
                        }
                    },
                )
            } catch (_: CancellationException) {
                _state.value = EditorExportState.Cancelled(label)
            } catch (t: Throwable) {
                _state.value = EditorExportState.Error(label, t.message ?: "Export failed")
            } finally {
                MediaExportService.onCancelRequested = null
                MediaExportService.finishExport(appCtx)
                withContext(Dispatchers.IO) { MediaOutputStore.cleanupTempFiles(appCtx) }
            }
        }
        activeJob = job
    }

    fun cancel(context: Context) {
        activeJob?.cancel()
        MediaExportService.finishExport(context.applicationContext)
    }

    fun reset() {
        if (activeJob?.isActive != true) {
            _state.value = EditorExportState.Idle
        }
    }
}

@Composable
private fun EditorToolOverlayHost(
    viewModel: MainViewModel,
    coordinator: EditorExportCoordinator,
    videoTool: VideoToolKind?,
    audioTool: AudioToolKind?,
    snackbarHostState: SnackbarHostState,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val libraryState by viewModel.libraryState.collectAsStateWithLifecycle()
    val mediaTagsMap by viewModel.mediaTagsMap.collectAsStateWithLifecycle()
    val exportState by coordinator.state.collectAsStateWithLifecycle()

    val startExport: (String, suspend ((Float) -> Unit) -> Result<ExportOutput>) -> Unit = { label, task ->
        coordinator.start(
            context = context,
            label = label,
            task = task,
            onSuccess = { out ->
                viewModel.scanMedia()
                coroutineScope.launch {
                    snackbarHostState.showSnackbar("Saved to ${out.relativeFolder}")
                }
            },
        )
    }

    val cancelExport: () -> Unit = { coordinator.cancel(context) }

    val playOutput: (ExportOutput) -> Unit = { out ->
        runCatching { Uri.parse(out.uri) }.getOrNull()?.let { parsed ->
            val kind = if (out.mimeType.startsWith("video/")) MediaKind.VIDEO else MediaKind.AUDIO
            viewModel.openExternalUri(parsed, forceKind = kind)
            onClose()
        }
    }

    if (videoTool != null) {
        VideoToolScreen(
            tool = videoTool,
            videos = libraryState.videos,
            exportState = exportState,
            onStartExport = startExport,
            onCancelExport = cancelExport,
            onResetExport = { coordinator.reset() },
            onPlayOutput = playOutput,
            onBack = {
                if (coordinator.isRunning) {
                    coroutineScope.launch { snackbarHostState.showSnackbar("Export continues in notification") }
                }
                onClose()
            },
        )
    } else if (audioTool != null) {
        AudioToolScreen(
            tool = audioTool,
            tracks = libraryState.audioTracks,
            mediaTagsMap = mediaTagsMap,
            exportState = exportState,
            onSaveTag = { viewModel.saveMediaTag(it) },
            onStartExport = startExport,
            onCancelExport = cancelExport,
            onResetExport = { coordinator.reset() },
            onPlayOutput = playOutput,
            onShowMessage = { msg -> coroutineScope.launch { snackbarHostState.showSnackbar(msg) } },
            onBack = {
                if (coordinator.isRunning) {
                    coroutineScope.launch { snackbarHostState.showSnackbar("Export continues in notification") }
                }
                onClose()
            },
        )
    }
}

@Composable
private fun PrivateVaultOverlayHost(
    viewModel: MainViewModel,
    snackbarHostState: SnackbarHostState,
    onOpenPhotoViewer: (List<VaultEntry>, Int) -> Unit,
    onExportVaultBackup: () -> Unit,
    onImportVaultBackup: () -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val vaultIndex by viewModel.vaultIndex.collectAsStateWithLifecycle()
    val vaultProgress by viewModel.vaultProgress.collectAsStateWithLifecycle()
    val vaultLastError by viewModel.vaultLastError.collectAsStateWithLifecycle()
    val vaultFirstNoticeDismissed by viewModel.vaultFirstNoticeDismissed.collectAsStateWithLifecycle()
    val hasVaultPin by viewModel.hasVaultPin.collectAsStateWithLifecycle()
    val playbackPrefs by viewModel.playbackPreferences.collectAsStateWithLifecycle()

    BackHandler(onBack = onClose)

    LaunchedEffect(Unit) {
        viewModel.ensureVaultLoaded()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        EncryptedVaultView(
            vaultStorage = viewModel.vaultStorage,
            vaultIndex = vaultIndex,
            vaultProgress = vaultProgress,
            firstNoticeDismissed = vaultFirstNoticeDismissed,
            hasVaultPin = hasVaultPin,
            bottomContentPadding = 16.dp,
            onDismissFirstNotice = { viewModel.dismissVaultFirstNotice() },
            onOpenPhotoViewer = onOpenPhotoViewer,
            onPlayMedia = { entry, list -> viewModel.playVaultMedia(entry, list) },
            onOpenDocument = { entry ->
                coroutineScope.launch {
                    val temp = viewModel.vaultStorage.prepareTempDecryptedDocument(entry)
                    if (temp == null) {
                        snackbarHostState.showSnackbar("Could not decrypt document (check free storage).")
                    } else {
                        val uri = runCatching {
                            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", temp)
                        }.getOrNull()
                        if (uri != null) {
                            val intent = Intent(Intent.ACTION_VIEW).apply {
                                setDataAndType(uri, entry.mimeType.ifBlank { "*/*" })
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            viewModel.markVaultExternalDocLaunched()
                            runCatching { context.startActivity(Intent.createChooser(intent, "Open Document")) }
                                .onFailure { snackbarHostState.showSnackbar("No app installed to open this file type") }
                        }
                    }
                }
            },
            onRequestPickFromLibrary = {
                onClose()
                viewModel.selectTab(AppTab.VIDEOS)
                coroutineScope.launch {
                    snackbarHostState.showSnackbar("Open any item's ⋮ menu and choose \"Lock in Private Vault\"")
                }
            },
            onLockVault = onClose,
            onExportBackup = onExportVaultBackup,
            onImportBackup = onImportVaultBackup,
            onShowMessage = { msg -> coroutineScope.launch { snackbarHostState.showSnackbar(msg) } },
            onSetPickingFiles = { picking -> viewModel.isPickingVaultFiles = picking },
            applyFlagSecure = true,
            keepSecureOnDispose = playbackPrefs.appFlagSecureEnabled,
            errorMessage = vaultLastError,
            onRetryLoad = { viewModel.retryLoadVault() },
            onBack = onClose,
            modifier = Modifier.fillMaxSize(),
        )
    }
}
