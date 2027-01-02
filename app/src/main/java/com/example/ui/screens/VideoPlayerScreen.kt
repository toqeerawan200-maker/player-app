package com.example.ui.screens

import android.app.Activity
import android.content.ContentValues
import android.content.Context
import com.example.ui.util.safeRoundToInt
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.TypedValue
import android.view.LayoutInflater
import android.view.PixelCopy
import android.view.SurfaceView
import android.view.TextureView
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.FilterNone
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Loop
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.ScreenLockRotation
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.HdrOn
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ripple
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import androidx.compose.material.icons.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.foundation.layout.fillMaxHeight
import android.hardware.display.DisplayManager
import android.view.Display
import androidx.compose.material.icons.rounded.Info
import com.example.R
import com.example.data.model.AspectResizeMode
import com.example.data.model.AudioTrackInfo
import com.example.data.model.DecoderMode
import com.example.data.model.HdrMode
import com.example.data.model.HudStyle
import com.example.data.model.SubtitleTrackInfo
import com.example.data.model.VideoFilterPreset
import com.example.data.model.VideoFilterPresets
import com.example.data.model.VideoFilterSettings
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.player.PlaybackPositionState
import com.example.player.PlaybackUiState
import com.example.player.RecompDiagnostics
import com.example.ui.components.PlayerGestureLayer
import com.example.ui.components.SpeedOverlayPill
import com.example.data.local.VideoBookmarkEntity
import com.example.ui.components.VeloSeekBar
import com.example.ui.components.VerticalCentreLevelBar
import com.example.ui.components.formatDuration
import com.example.ui.components.formatSpeedLabel
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class GestureHudType {
    NONE, BRIGHTNESS, VOLUME, NIGHT_MODE, SEEK, ZOOM, DOUBLE_TAP_BACK, DOUBLE_TAP_FWD, HOLD_FAST, SCREENSHOT,
    NEXT_PREV, ASPECT, SPEED_STEP, MUTE
}

@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoPlayerScreen(
    player: Player?,
    playbackState: PlaybackUiState,
    positionStateFlow: StateFlow<PlaybackPositionState>,
    volumeBoostPercent: Int,
    doubleTapSeekSec: Int,
    longPressSpeed: Float,
    useTextureView: Boolean,
    showClockInFullscreen: Boolean,
    hudStyle: HudStyle,
    decoderMode: DecoderMode,
    hdrMode: HdrMode = HdrMode.AUTO,
    brightnessGestureEnabled: Boolean = true,
    volumeGestureEnabled: Boolean = true,
    seekGestureEnabled: Boolean = true,
    pinchZoomEnabled: Boolean = true,
    doubleTapCenterPlayPauseEnabled: Boolean = true,
    doubleTapSeekEnabled: Boolean = true,
    longPressSpeedEnabled: Boolean = true,
    centerSwipeEnabled: Boolean = true,
    tripleTapEnabled: Boolean = true,
    twoFingerSpeedEnabled: Boolean = true,
    twoFingerMuteEnabled: Boolean = true,
    swipeDownMinimizeEnabled: Boolean = true,
    gestureSensitivity: Float = 1.0f,
    rememberBrightness: Boolean = false,
    savedBrightness: Float = -1f,
    onBrightnessCommit: (Float) -> Unit = {},
    videoNightModeEnabled: Boolean = false,
    videoNightModeIntensity: Float = 0.45f,
    videoNightModeGesture: com.example.data.model.VideoNightModeGesture = com.example.data.model.VideoNightModeGesture.RIGHT_EDGE_SWIPE,
    onVideoNightModeCommit: (enabled: Boolean, intensity: Float) -> Unit = { _, _ -> },
    bookmarks: List<VideoBookmarkEntity> = emptyList(),
    onAddBookmark: (label: String, posMs: Long) -> Unit = { _, _ -> },
    onDeleteBookmark: (Long) -> Unit = {},
    inPipMode: Boolean,
    onCycleDecoderMode: () -> Unit,
    onCycleHdrMode: () -> Unit = {},
    onEditVideo: () -> Unit = {},
    onShowMediaInfo: () -> Unit = {},
    onBack: () -> Unit,
    onPlayAsAudio: () -> Unit,
    onOpenFloatingPopup: () -> Unit,
    onEnterPip: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekBy: (Long) -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSetSpeed: (Float) -> Unit,
    onSetPitch: (Float) -> Unit,
    onSetLongPressSpeed: (Float) -> Unit,
    onVolumeBoostChange: (Int) -> Unit,
    onToggleMute: () -> Unit,
    onSetAbLoop: () -> Unit,
    onSelectAudioTrack: (AudioTrackInfo) -> Unit,
    onUpdateVideoFilters: ((VideoFilterSettings) -> VideoFilterSettings) -> Unit,
    onResetVideoFilters: () -> Unit,
    onCycleAspect: () -> Unit,
    onPickSubtitleFile: () -> Unit,
    onSelectSubtitleTrack: (SubtitleTrackInfo?) -> Unit,
    onSubtitleSizeChange: (Float) -> Unit,
    onSubtitleOpacityChange: (Float) -> Unit,
    onSubtitleColorChange: (Long) -> Unit,
    onSubtitleDelayChange: (Long) -> Unit,
    onOpenProAudio: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onScreenshotResult: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    RecompDiagnostics.record("VideoPlayerScreen")
    val context = LocalContext.current
    val activity = context as? Activity
    val view = LocalView.current
    val audioManager = remember(context) {
        runCatching { context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }.getOrNull()
    }
    val maxVolume = remember(audioManager) {
        runCatching { audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 15 }.getOrDefault(15).coerceAtLeast(1)
    }

    var playerViewRef by remember { mutableStateOf<PlayerView?>(null) }
    var controlsVisible by remember { mutableStateOf(true) }
    var isScreenLocked by remember { mutableStateOf(false) }
    var isLandscapeLocked by remember { mutableStateOf(false) }
    var showSpeedSheet by remember { mutableStateOf(false) }
    var showSubtitleSheet by remember { mutableStateOf(false) }
    var showAudioTrackSheet by remember { mutableStateOf(false) }
    var showFilterSheet by remember { mutableStateOf(false) }
    var showMoreSheet by remember { mutableStateOf(false) }
    var showBookmarksDialog by remember { mutableStateOf(false) }
    var showScreenshotFlash by remember { mutableStateOf(false) }
    var topHintText by remember { mutableStateOf<String?>(null) }
    var topHintTick by remember { mutableIntStateOf(0) }

    var hudType by remember { mutableStateOf(GestureHudType.NONE) }
    var hudValue by remember { mutableFloatStateOf(0f) }
    var hudVolumePercent by remember { mutableStateOf(100) }
    var hudTriggerTick by remember { mutableIntStateOf(0) }
    var seekPreviewMs by remember { mutableLongStateOf(0L) }
    var seekDeltaMs by remember { mutableLongStateOf(0L) }
    var activeHoldSpeed by remember { mutableFloatStateOf(2.0f) }
    var doubleTapMultiplier by remember { mutableIntStateOf(1) }
    var quickHudLabel by remember { mutableStateOf("") }
    var clockText by remember { mutableStateOf("") }
    var zoomScale by remember { mutableFloatStateOf(1.0f) }
    var panX by remember { mutableFloatStateOf(0f) }
    var panY by remember { mutableFloatStateOf(0f) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }

    var liveNightModeEnabled by remember(videoNightModeEnabled) { mutableStateOf(videoNightModeEnabled) }
    var liveNightModeIntensity by remember(videoNightModeIntensity) { mutableFloatStateOf(videoNightModeIntensity.coerceIn(0f, 1f)) }

    // Restore remembered brightness when enabled
    LaunchedEffect(rememberBrightness, activity) {
        if (rememberBrightness && savedBrightness in 0.02f..1.0f) {
            runCatching {
                val lp = activity?.window?.attributes ?: return@LaunchedEffect
                lp.screenBrightness = savedBrightness
                activity.window.attributes = lp
            }
        }
    }

    // Reset zoom/pan when aspect mode or active media changes
    LaunchedEffect(playbackState.aspectMode, playbackState.currentItem?.uri) {
        zoomScale = 1.0f
        panX = 0f
        panY = 0f
    }

    LaunchedEffect(showClockInFullscreen) {
        if (!showClockInFullscreen) {
            clockText = ""
            return@LaunchedEffect
        }
        val fmt = SimpleDateFormat("HH:mm", Locale.getDefault())
        while (true) {
            clockText = fmt.format(Date())
            delay(15_000L)
        }
    }

    BackHandler {
        when {
            showMoreSheet -> showMoreSheet = false
            showBookmarksDialog -> showBookmarksDialog = false
            showSpeedSheet -> showSpeedSheet = false
            showSubtitleSheet -> showSubtitleSheet = false
            showAudioTrackSheet -> showAudioTrackSheet = false
            showFilterSheet -> showFilterSheet = false
            controlsVisible && !isScreenLocked -> controlsVisible = false
            !isScreenLocked -> onBack()
        }
    }

    DisposableEffect(activity) {
        val window = activity?.window
        val controller = runCatching { window?.let { WindowCompat.getInsetsController(it, view) } }.getOrNull()
        runCatching {
            controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller?.hide(WindowInsetsCompat.Type.systemBars())
            view.keepScreenOn = true
        }
        onDispose {
            runCatching { playerViewRef?.player = null }
            runCatching { view.keepScreenOn = false }
            runCatching { controller?.show(WindowInsetsCompat.Type.systemBars()) }
            runCatching { activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED }
        }
    }

    // HDR window color mode: Auto enables COLOR_MODE_HDR only when display reports HDR support.
    DisposableEffect(activity, playbackState.isCurrentVideoHdr, hdrMode) {
        val window = activity?.window
        val previousColorMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && window != null) {
            runCatching { window.colorMode }.getOrDefault(ActivityInfo.COLOR_MODE_DEFAULT)
        } else {
            ActivityInfo.COLOR_MODE_DEFAULT
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && window != null) {
            runCatching {
                val displaySupportsHdr = com.example.ui.util.isDeviceHdrSupported(context)
                val targetMode = when (hdrMode) {
                    HdrMode.AUTO -> if (playbackState.isCurrentVideoHdr && displaySupportsHdr) {
                        ActivityInfo.COLOR_MODE_HDR
                    } else {
                        ActivityInfo.COLOR_MODE_DEFAULT
                    }
                    HdrMode.FORCE_SDR, HdrMode.OFF -> ActivityInfo.COLOR_MODE_DEFAULT
                }
                window.colorMode = targetMode
            }
        }
        onDispose {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && window != null) {
                runCatching { window.colorMode = previousColorMode }
            }
        }
    }

    LaunchedEffect(
        controlsVisible,
        playbackState.isPlaying,
        isScreenLocked,
        showSpeedSheet,
        showSubtitleSheet,
        showAudioTrackSheet,
        showFilterSheet,
        showMoreSheet,
    ) {
        if (controlsVisible && playbackState.isPlaying && !isScreenLocked &&
            !showSpeedSheet && !showSubtitleSheet && !showAudioTrackSheet && !showFilterSheet && !showMoreSheet
        ) {
            delay(3500L)
            controlsVisible = false
        }
    }

    LaunchedEffect(hudType, hudTriggerTick) {
        if (hudType == GestureHudType.BRIGHTNESS ||
            hudType == GestureHudType.VOLUME ||
            hudType == GestureHudType.NIGHT_MODE ||
            hudType == GestureHudType.SEEK ||
            hudType == GestureHudType.DOUBLE_TAP_BACK ||
            hudType == GestureHudType.DOUBLE_TAP_FWD ||
            hudType == GestureHudType.SCREENSHOT ||
            hudType == GestureHudType.ZOOM ||
            hudType == GestureHudType.NEXT_PREV ||
            hudType == GestureHudType.ASPECT ||
            hudType == GestureHudType.MUTE
        ) {
            delay(800L)
            hudType = GestureHudType.NONE
        }
    }

    LaunchedEffect(topHintText, topHintTick) {
        if (topHintText != null) {
            delay(1000L)
            topHintText = null
        }
    }

    LaunchedEffect(showScreenshotFlash) {
        if (showScreenshotFlash) {
            delay(220L)
            showScreenshotFlash = false
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { containerSize = it }
            .background(Color.Black),
    ) {
        // Real Media3 PlayerView with HW-accelerated SurfaceView (default) or optional TextureView
        val videoFrameModifier = when (playbackState.aspectMode) {
            AspectResizeMode.RATIO_16_9 -> Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f, matchHeightConstraintsFirst = false)
                .align(Alignment.Center)
            AspectResizeMode.RATIO_4_3 -> Modifier
                .fillMaxWidth()
                .aspectRatio(4f / 3f, matchHeightConstraintsFirst = false)
                .align(Alignment.Center)
            else -> Modifier.fillMaxSize()
        }
        val filters = playbackState.videoFilters
        val useGpuColorMatrix = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && filters.needsGpuColorMatrix
        val effectiveTextureView = useTextureView || useGpuColorMatrix
        val colorMatrixFilter = remember(filters) {
            if (filters.needsGpuColorMatrix) ColorMatrixColorFilter(buildVideoColorMatrix(filters)) else null
        }

        androidx.compose.runtime.key(effectiveTextureView) {
            AndroidView(
                factory = { ctx ->
                    val pv = if (effectiveTextureView) {
                        runCatching {
                            LayoutInflater.from(ctx).inflate(R.layout.player_view_texture, null) as PlayerView
                        }.getOrElse {
                            PlayerView(ctx).apply {
                                useController = false
                                setShutterBackgroundColor(AndroidColor.BLACK)
                            }
                        }
                    } else {
                        PlayerView(ctx).apply {
                            useController = false
                            setShutterBackgroundColor(AndroidColor.BLACK)
                        }
                    }
                    pv.apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                        )
                    }.also { playerViewRef = it }
                },
                update = { pv ->
                    playerViewRef = pv
                    if (pv.player !== player) pv.player = player
                    pv.resizeMode = when (playbackState.aspectMode) {
                        AspectResizeMode.FIT -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                        AspectResizeMode.ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                        AspectResizeMode.FILL,
                        AspectResizeMode.RATIO_16_9,
                        AspectResizeMode.RATIO_4_3,
                        -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        val targetView = pv.videoSurfaceView ?: pv
                        if (colorMatrixFilter != null && effectiveTextureView) {
                            runCatching {
                                targetView.setRenderEffect(RenderEffect.createColorFilterEffect(colorMatrixFilter))
                            }
                        } else {
                            runCatching {
                                targetView.setRenderEffect(null)
                                pv.setRenderEffect(null)
                            }
                        }
                    }
                    pv.subtitleView?.let { sv ->
                        val safeOpacity = playbackState.subtitleSettings.bgOpacity.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0f
                        val alpha = (safeOpacity * 255f).roundToInt().coerceIn(0, 255)
                        val bgColor = AndroidColor.argb(alpha, 0, 0, 0)
                        val textColor = playbackState.subtitleSettings.textColorArgb.toInt()
                        runCatching {
                            sv.setStyle(
                                CaptionStyleCompat(
                                    textColor,
                                    bgColor,
                                    AndroidColor.TRANSPARENT,
                                    CaptionStyleCompat.EDGE_TYPE_OUTLINE,
                                    AndroidColor.BLACK,
                                    null,
                                ),
                            )
                            sv.setFixedTextSize(TypedValue.COMPLEX_UNIT_SP, playbackState.subtitleSettings.fontSizeSp)
                        }
                    }
                },
                onRelease = { pv ->
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        runCatching { pv.videoSurfaceView?.setRenderEffect(null) }
                    }
                    runCatching { pv.player = null }
                },
                modifier = videoFrameModifier.graphicsLayer {
                    val mirror = if (filters.mirrored) -1f else 1f
                    scaleX = mirror * zoomScale
                    scaleY = zoomScale
                    translationX = panX
                    translationY = panY
                },
            )
        }

        // Pre-API 31 overlay fallback (on API 31+ TextureView RenderEffect handles full ColorMatrix)
        if (!useGpuColorMatrix) {
            val br = filters.brightnessAdjust
            if (br > 0.01f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.White.copy(alpha = (br * 0.45f).coerceIn(0f, 0.25f))),
                )
            } else if (br < -0.01f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = (-br * 0.9f).coerceIn(0f, 0.65f))),
                )
            }
            if (filters.temperature > 0.01f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFFFF9800).copy(alpha = (filters.temperature * 0.55f).coerceIn(0f, 0.24f))),
                )
            } else if (filters.temperature < -0.01f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF29B6F6).copy(alpha = (-filters.temperature * 0.5f).coerceIn(0f, 0.22f))),
                )
            }
            val warmth = filters.warmthFilter
            if (warmth > 0.01f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(com.example.ui.theme.WarmAmber.copy(alpha = warmth.coerceIn(0f, 0.42f))),
                )
            }
        }

        // Video Night Mode overlay: warm amber blue-light filter + subtle dimming (persisted across restarts)
        if (liveNightModeEnabled && liveNightModeIntensity > 0.01f) {
            val nmStrength = liveNightModeIntensity.coerceIn(0f, 1f)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(com.example.ui.theme.WarmAmber.copy(alpha = nmStrength * 0.36f))
                    .background(MaterialTheme.colorScheme.scrim.copy(alpha = nmStrength * 0.42f)),
            )
        }

        // Bulletproof unified gesture layer (rememberUpdatedState, no mid-drag cancels)
        if (!inPipMode) {
            PlayerGestureLayer(
                isScreenLocked = isScreenLocked,
                activity = activity,
                audioManager = audioManager,
                maxVolume = maxVolume,
                durationMs = playbackState.durationMs,
                positionProvider = { positionStateFlow.value.positionMs },
                playbackSpeed = playbackState.playbackSpeed,
                longPressSpeed = longPressSpeed,
                doubleTapSeekSec = doubleTapSeekSec,
                volumeBoostPercent = volumeBoostPercent,
                brightnessGestureEnabled = brightnessGestureEnabled,
                volumeGestureEnabled = volumeGestureEnabled,
                seekGestureEnabled = seekGestureEnabled,
                pinchZoomEnabled = pinchZoomEnabled,
                doubleTapCenterPlayPauseEnabled = doubleTapCenterPlayPauseEnabled,
                doubleTapSeekEnabled = doubleTapSeekEnabled,
                longPressSpeedEnabled = longPressSpeedEnabled,
                centerSwipeEnabled = centerSwipeEnabled,
                tripleTapEnabled = tripleTapEnabled,
                twoFingerSpeedEnabled = twoFingerSpeedEnabled,
                twoFingerMuteEnabled = twoFingerMuteEnabled,
                swipeDownMinimizeEnabled = swipeDownMinimizeEnabled,
                gestureSensitivity = gestureSensitivity,
                currentZoomScale = zoomScale,
                onToggleControls = { controlsVisible = !controlsVisible },
                onDoubleTapPlayPause = onTogglePlayPause,
                onSeekBy = onSeekBy,
                onSeekTo = onSeekTo,
                onSetSpeed = onSetSpeed,
                onVolumeBoostChange = onVolumeBoostChange,
                onBrightnessHud = { br ->
                    hudValue = br
                    hudType = GestureHudType.BRIGHTNESS
                    hudTriggerTick++
                },
                onBrightnessCommit = { committed ->
                    if (rememberBrightness) {
                        onBrightnessCommit(committed)
                    }
                },
                onVolumeHud = { pct, norm ->
                    hudVolumePercent = pct
                    hudValue = norm
                    hudType = GestureHudType.VOLUME
                    hudTriggerTick++
                },
                onSeekHud = { preview, delta ->
                    seekPreviewMs = preview
                    seekDeltaMs = delta
                    hudType = GestureHudType.SEEK
                    hudTriggerTick++
                },
                onDoubleTapHud = { isFwd ->
                    doubleTapMultiplier = 1
                    hudType = if (isFwd) GestureHudType.DOUBLE_TAP_FWD else GestureHudType.DOUBLE_TAP_BACK
                    hudTriggerTick++
                },
                onTripleTapSideHud = { isFwd ->
                    doubleTapMultiplier = 3
                    hudType = if (isFwd) GestureHudType.DOUBLE_TAP_FWD else GestureHudType.DOUBLE_TAP_BACK
                    hudTriggerTick++
                },
                onTripleTapCenterAspect = {
                    zoomScale = 1.0f
                    panX = 0f
                    panY = 0f
                    val modes = AspectResizeMode.entries
                    val nextMode = modes[(modes.indexOf(playbackState.aspectMode) + 1) % modes.size]
                    onCycleAspect()
                    quickHudLabel = "Aspect: ${nextMode.label}"
                    hudType = GestureHudType.ASPECT
                    hudTriggerTick++
                },
                onCenterSwipeNextPrev = { isNext ->
                    if (isNext) onNext() else onPrevious()
                    quickHudLabel = if (isNext) "Next Video" else "Previous Video"
                    hudType = GestureHudType.NEXT_PREV
                    hudTriggerTick++
                },
                onSwipeDownMinimize = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        onEnterPip()
                    } else {
                        onOpenFloatingPopup()
                    }
                },
                onTwoFingerSpeedHud = { speed ->
                    topHintText = "${formatSpeedLabel(speed)} Speed"
                    topHintTick++
                },
                onTwoFingerDoubleTapMute = {
                    val willMute = !playbackState.isMuted
                    onToggleMute()
                    quickHudLabel = if (willMute) "Muted" else "Unmuted"
                    hudType = GestureHudType.MUTE
                    hudTriggerTick++
                },
                onHoldSpeedHud = { speed ->
                    activeHoldSpeed = speed
                    hudType = GestureHudType.HOLD_FAST
                },
                onZoomPanDelta = { zoomRatio, dx, dy ->
                    val nextZoom = (zoomScale * zoomRatio).coerceIn(0.5f, 4.0f)
                    zoomScale = nextZoom
                    if (nextZoom <= 1.02f) {
                        panX = 0f
                        panY = 0f
                    } else {
                        val maxPanX = (containerSize.width * (nextZoom - 1f)) * 0.5f
                        val maxPanY = (containerSize.height * (nextZoom - 1f)) * 0.5f
                        panX = (panX + dx).coerceIn(-maxPanX, maxPanX)
                        panY = (panY + dy).coerceIn(-maxPanY, maxPanY)
                    }
                    hudType = GestureHudType.ZOOM
                    hudTriggerTick++
                },
                onZoomEnded = {
                    if (abs(zoomScale - 1.0f) < 0.06f) {
                        zoomScale = 1.0f
                        panX = 0f
                        panY = 0f
                    }
                },
                nightModeEnabled = liveNightModeEnabled,
                nightModeIntensity = liveNightModeIntensity,
                nightModeGesture = videoNightModeGesture,
                onNightModeHud = { enabled, intensity ->
                    liveNightModeEnabled = enabled
                    liveNightModeIntensity = intensity.coerceIn(0f, 1f)
                    hudValue = intensity.coerceIn(0f, 1f)
                    hudType = GestureHudType.NIGHT_MODE
                    hudTriggerTick++
                },
                onNightModeCommit = { enabled, intensity ->
                    liveNightModeEnabled = enabled
                    liveNightModeIntensity = intensity.coerceIn(0f, 1f)
                    onVideoNightModeCommit(enabled, intensity.coerceIn(0f, 1f))
                },
                onGestureEnded = {
                    when (hudType) {
                        GestureHudType.HOLD_FAST,
                        GestureHudType.BRIGHTNESS,
                        GestureHudType.VOLUME,
                        GestureHudType.NIGHT_MODE,
                        GestureHudType.SEEK,
                        -> hudType = GestureHudType.NONE
                        GestureHudType.NONE -> Unit
                        else -> hudTriggerTick++
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Optional subtle live clock pill when fullscreen clock setting is enabled
        if (showClockInFullscreen && clockText.isNotEmpty() && !controlsVisible && !inPipMode) {
            Surface(
                color = Color.Black.copy(alpha = 0.42f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .displayCutoutPadding()
                    .statusBarsPadding()
                    .padding(top = 14.dp, end = 16.dp)
                    .testTag("video_fullscreen_clock"),
            ) {
                Text(
                    text = clockText,
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.9f),
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                )
            }
        }

        if (playbackState.isBuffering && !inPipMode) {
            CircularProgressIndicator(
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.align(Alignment.Center),
            )
        }

        // Double-Tap ±10s Curved Side Ripple Overlay (YouTube / MX modern style)
        AnimatedVisibility(
            visible = hudType == GestureHudType.DOUBLE_TAP_BACK && !inPipMode,
            enter = fadeIn(tween(140)) + scaleIn(initialScale = 0.88f, transformOrigin = TransformOrigin(0f, 0.5f)),
            exit = fadeOut(tween(240)),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .fillMaxHeight()
                .width(196.dp),
        ) {
            DoubleTapRippleArc(
                isForward = false,
                seconds = doubleTapSeekSec * doubleTapMultiplier,
                accent = MaterialTheme.colorScheme.primary,
            )
        }
        AnimatedVisibility(
            visible = hudType == GestureHudType.DOUBLE_TAP_FWD && !inPipMode,
            enter = fadeIn(tween(140)) + scaleIn(initialScale = 0.88f, transformOrigin = TransformOrigin(1f, 0.5f)),
            exit = fadeOut(tween(240)),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .width(196.dp),
        ) {
            DoubleTapRippleArc(
                isForward = true,
                seconds = doubleTapSeekSec * doubleTapMultiplier,
                accent = MaterialTheme.colorScheme.primary,
            )
        }

        // Shared vertical dead-center indicator for Brightness & Volume (identical 72-75% dark vertical box; only icon & color differ)
        val showPrimaryHud = !inPipMode && hudType != GestureHudType.NONE &&
            hudType != GestureHudType.DOUBLE_TAP_BACK &&
            hudType != GestureHudType.DOUBLE_TAP_FWD &&
            hudType != GestureHudType.SPEED_STEP
        var lastPrimaryHud by remember { mutableStateOf(GestureHudType.NONE) }
        androidx.compose.runtime.SideEffect {
            if (showPrimaryHud) {
                lastPrimaryHud = hudType
            }
        }
        val activePrimaryHud = if (showPrimaryHud) hudType else lastPrimaryHud
        AnimatedVisibility(
            visible = showPrimaryHud,
            enter = fadeIn(animationSpec = tween(130)),
            exit = fadeOut(animationSpec = tween(320)),
            modifier = Modifier
                .align(
                    if (activePrimaryHud == GestureHudType.HOLD_FAST) {
                        Alignment.TopCenter
                    } else {
                        Alignment.Center
                    },
                ),
        ) {
            when (activePrimaryHud) {
                GestureHudType.BRIGHTNESS -> {
                    com.example.ui.components.VerticalBrightnessBar(
                        brightness = hudValue,
                        isInteracting = true,
                        slimMode = true,
                    )
                }
                GestureHudType.VOLUME -> {
                    val isTurbo = hudVolumePercent > 100
                    val isMutedVol = hudVolumePercent <= 0
                    val volAccent = when {
                        isMutedVol || hudVolumePercent >= 201 -> MaterialTheme.colorScheme.error
                        isTurbo -> com.example.ui.theme.WarmAmber
                        else -> MaterialTheme.colorScheme.secondary
                    }
                    val safeNorm = if (isTurbo) {
                        com.example.ui.util.safeFraction(hudVolumePercent.toFloat(), 300f)
                    } else {
                        com.example.ui.util.safeFraction(hudVolumePercent.toFloat(), 100f)
                    }
                    com.example.ui.components.VerticalCentreLevelBar(
                        icon = when {
                            isMutedVol -> Icons.AutoMirrored.Rounded.VolumeOff
                            isTurbo -> Icons.Rounded.Bolt
                            else -> Icons.AutoMirrored.Rounded.VolumeUp
                        },
                        fraction = safeNorm,
                        percentText = "${hudVolumePercent.coerceIn(0, 300)}%",
                        accentColor = volAccent,
                        isBoost = isTurbo,
                        isInteracting = true,
                        horizontal = false,
                        slimMode = true,
                        boostThresholdFraction = if (isTurbo) 1f / 3f else null,
                        contentDescription = if (isMutedVol) "Muted" else "Volume ${hudVolumePercent.coerceIn(0, 300)}%",
                    )
                }
                GestureHudType.NIGHT_MODE -> {
                    val nmPct = (liveNightModeIntensity * 100f).roundToInt().coerceIn(0, 100)
                    com.example.ui.components.VerticalCentreLevelBar(
                        icon = Icons.Rounded.Bedtime,
                        fraction = liveNightModeIntensity.coerceIn(0f, 1f),
                        percentText = "$nmPct%",
                        accentColor = com.example.ui.theme.WarmAmber,
                        isBoost = false,
                        isInteracting = true,
                        horizontal = false,
                        slimMode = true,
                        contentDescription = "Night Mode $nmPct%",
                    )
                }
                GestureHudType.HOLD_FAST -> SpeedOverlayPill(
                    activeSpeed = activeHoldSpeed,
                    modifier = Modifier
                        .displayCutoutPadding()
                        .statusBarsPadding()
                        .padding(top = 20.dp),
                )
                GestureHudType.SEEK -> Surface(
                    color = Color.Black.copy(alpha = 0.80f),
                    contentColor = Color.White,
                    shape = RoundedCornerShape(22.dp),
                    shadowElevation = 10.dp,
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 26.dp, vertical = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = formatDuration(seekPreviewMs),
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                        )
                        val sign = if (seekDeltaMs >= 0) "+" else "-"
                        Text(
                            text = "$sign${formatDuration(abs(seekDeltaMs))}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                GestureHudType.ZOOM -> Surface(
                    color = Color.Black.copy(alpha = 0.80f),
                    contentColor = Color.White,
                    shape = RoundedCornerShape(22.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.50f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            Icons.Rounded.AspectRatio,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "${((zoomScale.takeIf { it.isFinite() } ?: 1f) * 100f).roundToInt()}%",
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = if (abs(zoomScale - 1.0f) < 0.04f) "FIT" else "%.2f× ZOOM".format(zoomScale),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
                GestureHudType.SCREENSHOT -> VerticalCentreLevelBar(
                    icon = Icons.Rounded.CameraAlt,
                    fraction = 1f,
                    percentText = "Saved",
                    accentColor = MaterialTheme.colorScheme.secondary,
                )
                GestureHudType.NEXT_PREV,
                GestureHudType.ASPECT,
                GestureHudType.MUTE,
                -> Surface(
                    color = Color.Black.copy(alpha = 0.42f),
                    contentColor = Color.White,
                    shape = RoundedCornerShape(18.dp),
                    shadowElevation = 0.dp,
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.42f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val iconVec = when (activePrimaryHud) {
                            GestureHudType.NEXT_PREV -> if (quickHudLabel.startsWith("Next")) Icons.Rounded.SkipNext else Icons.Rounded.SkipPrevious
                            GestureHudType.ASPECT -> Icons.Rounded.AspectRatio
                            GestureHudType.MUTE -> if (quickHudLabel == "Muted") Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp
                            else -> Icons.Rounded.AspectRatio
                        }
                        Icon(
                            imageVector = iconVec,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = quickHudLabel,
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
                else -> Unit
            }
        }

        // Non-blocking tiny top-edge hint for speed changes, bookmarks, and quick status (never blocks video center)
        AnimatedVisibility(
            visible = !inPipMode && topHintText != null,
            enter = fadeIn(tween(140)),
            exit = fadeOut(tween(180)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .displayCutoutPadding()
                .statusBarsPadding()
                .padding(top = 12.dp),
        ) {
            Surface(
                color = Color.Black.copy(alpha = 0.40f),
                contentColor = Color.White,
                shape = RoundedCornerShape(14.dp),
                shadowElevation = 0.dp,
                border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                modifier = Modifier.testTag("video_top_hint_chip"),
            ) {
                Text(
                    text = topHintText.orEmpty(),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                )
            }
        }

        // Short white flash overlay when taking a screenshot
        val flashAlpha by animateFloatAsState(
            targetValue = if (showScreenshotFlash) 0.72f else 0f,
            animationSpec = tween(durationMillis = if (showScreenshotFlash) 40 else 180),
            label = "screenshot_flash_alpha",
        )
        if (flashAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.White.copy(alpha = flashAlpha)),
            )
        }

        // Error overlay with Retry button
        playbackState.errorMessage?.let { err ->
            if (!inPipMode) {
                Surface(
                    color = Color.Black.copy(alpha = 0.86f),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp),
                ) {
                    Column(modifier = Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Playback Error", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.height(6.dp))
                        Text(err, style = MaterialTheme.typography.bodySmall, color = Color.White, textAlign = TextAlign.Center)
                        Spacer(Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(
                                onClick = onBack,
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) { Text("Close", color = Color.White, fontWeight = FontWeight.Bold) }
                            Button(
                                onClick = {
                                    onSeekTo(positionStateFlow.value.positionMs.coerceAtLeast(0L))
                                    onTogglePlayPause()
                                },
                                modifier = Modifier.heightIn(min = 48.dp).testTag("video_retry_btn"),
                            ) { Text("Retry", fontWeight = FontWeight.Bold) }
                        }
                    }
                }
            }
        }

        // Screen-lock minimal unlock chip with smooth fade + scale
        AnimatedVisibility(
            visible = isScreenLocked && controlsVisible && !inPipMode,
            enter = fadeIn(animationSpec = tween(200)) + scaleIn(
                initialScale = 0.72f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            ),
            exit = fadeOut(animationSpec = tween(160)) + scaleOut(
                targetScale = 0.78f,
                animationSpec = tween(160),
            ),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .displayCutoutPadding()
                .padding(start = 20.dp),
        ) {
            Surface(
                onClick = { isScreenLocked = false },
                color = Color.Black.copy(alpha = 0.72f),
                shape = CircleShape,
                modifier = Modifier
                    .size(56.dp)
                    .testTag("video_unlock_btn"),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Lock, stringResource(R.string.cd_lock_screen), tint = MaterialTheme.colorScheme.primary)
                }
            }
        }

        // Full Video Controls Overlay with smooth fade scrim + per-group scale/fade transitions
        AnimatedVisibility(
            visible = controlsVisible && !isScreenLocked && !inPipMode,
            enter = fadeIn(animationSpec = tween(220)),
            exit = fadeOut(animationSpec = tween(200)),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.78f),
                            0.25f to Color.Transparent,
                            0.68f to Color.Transparent,
                            1f to Color.Black.copy(alpha = 0.86f),
                        ),
                    ),
            ) {
                // Top Bar (MX Player / KMPlayer style): adapts trailing action count to available width
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .animateEnterExit(
                            enter = fadeIn(animationSpec = tween(220)) + scaleIn(
                                initialScale = 0.94f,
                                transformOrigin = TransformOrigin(0.5f, 0f),
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioLowBouncy,
                                    stiffness = Spring.StiffnessMediumLow,
                                ),
                            ),
                            exit = fadeOut(animationSpec = tween(160)) + scaleOut(
                                targetScale = 0.95f,
                                transformOrigin = TransformOrigin(0.5f, 0f),
                                animationSpec = tween(160),
                            ),
                        )
                        .displayCutoutPadding()
                        .statusBarsPadding()
                        .padding(start = 6.dp, end = 6.dp, top = 12.dp, bottom = 6.dp),
                ) {
                    val isWideTopBar = maxWidth >= 480.dp
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("video_back_btn"),
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.cd_back),
                                tint = Color.White,
                            )
                        }
                        Text(
                            text = playbackState.currentItem?.title.orEmpty(),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 6.dp),
                        )
                        val decLabel = when (decoderMode) {
                            DecoderMode.AUTO -> "HW+"
                            DecoderMode.HARDWARE -> "HW"
                            DecoderMode.SOFTWARE -> "SW"
                        }
                        Surface(
                            onClick = onCycleDecoderMode,
                            shape = RoundedCornerShape(10.dp),
                            color = if (decoderMode == DecoderMode.SOFTWARE) {
                                MaterialTheme.colorScheme.secondary.copy(alpha = 0.28f)
                            } else Color.Black.copy(alpha = 0.48f),
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (decoderMode == DecoderMode.SOFTWARE) MaterialTheme.colorScheme.secondary
                                else MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .padding(vertical = 8.dp)
                                .testTag("video_decoder_toggle_btn"),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 9.dp),
                            ) {
                                Text(
                                    text = decLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (decoderMode == DecoderMode.SOFTWARE) {
                                        MaterialTheme.colorScheme.secondary
                                    } else MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                        if (isWideTopBar) {
                            IconButton(
                                onClick = onOpenProAudio,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("video_eq_btn"),
                            ) {
                                Icon(
                                    imageVector = if (volumeBoostPercent > 100) Icons.Rounded.Bolt else Icons.Rounded.Equalizer,
                                    contentDescription = "Equalizer & Boost",
                                    tint = if (volumeBoostPercent > 100) MaterialTheme.colorScheme.secondary else Color.White,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                        IconButton(
                            onClick = { showSubtitleSheet = true },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("video_subtitles_btn"),
                        ) {
                            Icon(
                                Icons.Rounded.Subtitles,
                                contentDescription = stringResource(R.string.cd_subtitles),
                                tint = Color.White,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        if (isWideTopBar) {
                            IconButton(
                                onClick = { showAudioTrackSheet = true },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("video_audio_track_btn"),
                            ) {
                                Icon(
                                    Icons.Rounded.Audiotrack,
                                    contentDescription = "Audio track",
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                            IconButton(
                                onClick = { showBookmarksDialog = true },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("video_bookmark_top_btn"),
                            ) {
                                Icon(
                                    Icons.Rounded.BookmarkAdd,
                                    contentDescription = "Bookmarks",
                                    tint = if (bookmarks.isNotEmpty()) MaterialTheme.colorScheme.secondary else Color.White,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                        IconButton(
                            onClick = { showMoreSheet = !showMoreSheet },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("video_top_more_btn"),
                        ) {
                            Icon(
                                Icons.Rounded.MoreVert,
                                contentDescription = "More controls",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }

                // Video center stays completely clean (MX Player style); double-tap & gestures stay active.

                // Bottom Bar: Scrubber + Transport Row (Prev / Play-Pause / Next) + Tidy Scrollable Action Row
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .animateEnterExit(
                            enter = fadeIn(animationSpec = tween(220)) + scaleIn(
                                initialScale = 0.94f,
                                transformOrigin = TransformOrigin(0.5f, 1f),
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioLowBouncy,
                                    stiffness = Spring.StiffnessMediumLow,
                                ),
                            ),
                            exit = fadeOut(animationSpec = tween(160)) + scaleOut(
                                targetScale = 0.95f,
                                transformOrigin = TransformOrigin(0.5f, 1f),
                                animationSpec = tween(160),
                            ),
                        )
                        .displayCutoutPadding()
                        .navigationBarsPadding()
                        .padding(horizontal = 4.dp, vertical = 10.dp),
                ) {
                    if (abs(zoomScale - 1.0f) > 0.03f) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 6.dp),
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Surface(
                                onClick = {
                                    zoomScale = 1.0f
                                    panX = 0f
                                    panY = 0f
                                },
                                shape = CircleShape,
                                color = Color.Black.copy(alpha = 0.68f),
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
                                ),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("video_reset_zoom_btn"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        Icons.Rounded.AspectRatio,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = "Reset Zoom (${((zoomScale.takeIf { it.isFinite() } ?: 1f) * 100f).roundToInt()}%)",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Color.White,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                        }
                    }

                    val bookmarkPositionsMs = remember(bookmarks) {
                        bookmarks.map { it.positionMs }
                    }
                    VideoScrubberLeaf(
                        positionStateFlow = positionStateFlow,
                        fallbackDurationMs = playbackState.durationMs,
                        abStartMs = playbackState.abStartMs,
                        abEndMs = playbackState.abEndMs,
                        bookmarkPositionsMs = bookmarkPositionsMs,
                        onSeekTo = onSeekTo,
                    )

                    Spacer(Modifier.height(6.dp))

                    // Single clean MX-style bottom row: Lock | Prev  Play/Pause  Next | Rotate  More
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = { isScreenLocked = true },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("video_lock_btn"),
                        ) {
                            Icon(
                                Icons.Rounded.LockOpen,
                                contentDescription = stringResource(R.string.cd_lock_screen),
                                tint = Color.White,
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        IconButton(
                            onClick = onPrevious,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("video_prev_btn"),
                        ) {
                            Icon(
                                Icons.Rounded.SkipPrevious,
                                contentDescription = stringResource(R.string.cd_previous),
                                tint = Color.White,
                                modifier = Modifier.size(30.dp),
                            )
                        }
                        val activeTheme = com.example.ui.theme.LocalAppTheme.current
                        val playInteraction = remember { MutableInteractionSource() }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(activeTheme.colors.primary)
                                .clickable(
                                    interactionSource = playInteraction,
                                    indication = ripple(bounded = true, color = Color.White.copy(alpha = 0.25f)),
                                    onClick = onTogglePlayPause,
                                )
                                .testTag("video_play_pause_btn"),
                        ) {
                            Icon(
                                imageVector = if (playbackState.isPlaying || playbackState.playWhenReady) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = stringResource(R.string.cd_play_pause),
                                tint = Color.White,
                                modifier = Modifier.size(30.dp),
                            )
                        }
                        IconButton(
                            onClick = onNext,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("video_next_btn"),
                        ) {
                            Icon(
                                Icons.Rounded.SkipNext,
                                contentDescription = stringResource(R.string.cd_next),
                                tint = Color.White,
                                modifier = Modifier.size(30.dp),
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        IconButton(
                            onClick = {
                                isLandscapeLocked = !isLandscapeLocked
                                activity?.requestedOrientation = if (isLandscapeLocked) {
                                    ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                                } else {
                                    ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                                }
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("video_rotate_btn"),
                        ) {
                            Icon(
                                imageVector = if (isLandscapeLocked) Icons.Rounded.ScreenLockRotation else Icons.Rounded.ScreenRotation,
                                contentDescription = stringResource(R.string.cd_rotate_screen),
                                tint = if (isLandscapeLocked) MaterialTheme.colorScheme.secondary else Color.White,
                            )
                        }
                        // Playback speed pill (fixed min width, full single-line text without clipping at 320dp)
                        val speedPillSteps = remember { listOf(1.0f, 1.25f, 1.5f, 2.0f) }
                        val curSpeed = playbackState.playbackSpeed.takeIf { it.isFinite() } ?: 1.0f
                        val isCustomSpeed = abs(curSpeed - 1.0f) > 0.02f
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .widthIn(min = 58.dp)
                                .heightIn(min = 48.dp)
                                .padding(vertical = 8.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (isCustomSpeed) MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)
                                    else Color.Black.copy(alpha = 0.50f),
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (isCustomSpeed) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.45f),
                                    shape = RoundedCornerShape(12.dp),
                                )
                                .pointerInput(curSpeed) {
                                    detectTapGestures(
                                        onTap = {
                                            val idx = speedPillSteps.indexOfFirst { abs(it - curSpeed) < 0.06f }
                                            val next = if (idx >= 0) speedPillSteps[(idx + 1) % speedPillSteps.size] else 1.0f
                                            onSetSpeed(next)
                                            topHintText = "${formatSpeedLabel(next)} Speed"
                                            topHintTick++
                                        },
                                        onLongPress = { showSpeedSheet = true },
                                    )
                                }
                                .padding(horizontal = 6.dp)
                                .testTag("video_speed_pill_btn"),
                        ) {
                            Text(
                                text = formatSpeedLabel(curSpeed),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isCustomSpeed) MaterialTheme.colorScheme.onPrimary else Color.White,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }
        }

        // Compact floating 4-column icons-only "More" glass panel (NO scrim/dimming; video stays visible)
        AnimatedVisibility(
            visible = showMoreSheet && !inPipMode,
            enter = fadeIn(animationSpec = tween(150)) + scaleIn(
                initialScale = 0.92f,
                transformOrigin = TransformOrigin(1f, 0f),
                animationSpec = tween(160),
            ),
            exit = fadeOut(animationSpec = tween(120)) + scaleOut(
                targetScale = 0.94f,
                transformOrigin = TransformOrigin(1f, 0f),
                animationSpec = tween(120),
            ),
            modifier = Modifier.fillMaxSize(),
        ) {
            val isLandscapeOverlay = containerSize.width > containerSize.height && containerSize.height > 0
            var hoveredLabel by remember { mutableStateOf<String?>(null) }
            val decBadge = when (decoderMode) {
                DecoderMode.AUTO -> "HW+"
                DecoderMode.HARDWARE -> "HW"
                DecoderMode.SOFTWARE -> "SW"
            }
            val sleepBadge = if (playbackState.sleepTimerRemainingSec > 0) {
                val mins = (playbackState.sleepTimerRemainingSec + 59) / 60
                "${mins}m"
            } else null
            val hdrBadge = when (hdrMode) {
                HdrMode.AUTO -> "Auto"
                HdrMode.FORCE_SDR -> "SDR"
                HdrMode.OFF -> "Off"
            }
            val aspectBadge = when (playbackState.aspectMode) {
                AspectResizeMode.FIT -> "Fit"
                AspectResizeMode.FILL -> "Fill"
                AspectResizeMode.ZOOM -> "Crop"
                AspectResizeMode.RATIO_16_9 -> "16:9"
                AspectResizeMode.RATIO_4_3 -> "4:3"
            }
            val moreTiles = listOf(
                MoreGridItem(
                    icon = Icons.Rounded.Speed,
                    label = "Speed",
                    badge = formatSpeedLabel(playbackState.playbackSpeed),
                    active = abs(playbackState.playbackSpeed - 1f) > 0.01f,
                    testTag = "more_tile_speed",
                ) { showMoreSheet = false; showSpeedSheet = true },
                MoreGridItem(
                    icon = Icons.Rounded.AspectRatio,
                    label = "Aspect / Fit",
                    badge = aspectBadge,
                    testTag = "more_tile_aspect",
                ) { onCycleAspect() },
                MoreGridItem(
                    icon = if (volumeBoostPercent > 100) Icons.Rounded.Bolt else Icons.Rounded.Equalizer,
                    label = "Equalizer",
                    badge = if (volumeBoostPercent > 100) "$volumeBoostPercent%" else null,
                    active = volumeBoostPercent > 100,
                    testTag = "more_tile_eq",
                ) { showMoreSheet = false; onOpenProAudio() },
                MoreGridItem(
                    icon = Icons.Rounded.Subtitles,
                    label = "Subtitles",
                    badge = if (playbackState.subtitleTracks.any { it.isSelected }) "ON" else null,
                    active = playbackState.subtitleTracks.any { it.isSelected },
                    testTag = "more_tile_subtitles",
                ) { showMoreSheet = false; showSubtitleSheet = true },
                MoreGridItem(
                    icon = Icons.Rounded.Audiotrack,
                    label = "Audio Track",
                    badge = if (playbackState.audioTracks.size > 1) "${playbackState.audioTracks.size}" else null,
                    testTag = "more_tile_audio_track",
                ) { showMoreSheet = false; showAudioTrackSheet = true },
                MoreGridItem(
                    icon = Icons.Rounded.Headphones,
                    label = "Play as Audio",
                    testTag = "more_tile_play_as_audio",
                ) { showMoreSheet = false; onPlayAsAudio() },
                MoreGridItem(
                    icon = Icons.Rounded.Loop,
                    label = "Loop / A-B",
                    badge = when {
                        playbackState.isAbLoopActive -> "A-B"
                        playbackState.abStartMs != null -> "A.."
                        else -> null
                    },
                    active = playbackState.abStartMs != null,
                    testTag = "more_tile_loop",
                ) { onSetAbLoop() },
                MoreGridItem(
                    icon = Icons.Rounded.Bedtime,
                    label = "Sleep Timer",
                    badge = sleepBadge,
                    active = playbackState.sleepTimerRemainingSec > 0,
                    testTag = "more_tile_sleep",
                ) { showMoreSheet = false; onOpenSleepTimer() },
                MoreGridItem(
                    icon = Icons.Rounded.CameraAlt,
                    label = "Screenshot",
                    testTag = "more_tile_screenshot",
                ) {
                    showMoreSheet = false
                    showScreenshotFlash = true
                    captureVideoScreenshot(
                        context = context,
                        playerView = playerViewRef,
                        videoTitle = playbackState.currentItem?.title ?: "veloplay",
                    ) { msg ->
                        topHintText = msg
                        topHintTick++
                        onScreenshotResult(msg)
                    }
                },
                MoreGridItem(
                    icon = Icons.Rounded.BookmarkAdd,
                    label = "Bookmarks",
                    badge = if (bookmarks.isNotEmpty()) "${bookmarks.size}" else null,
                    active = bookmarks.isNotEmpty(),
                    testTag = "more_tile_bookmark",
                ) {
                    showMoreSheet = false
                    showBookmarksDialog = true
                },
                MoreGridItem(
                    icon = Icons.Rounded.Tune,
                    label = "Picture Filters",
                    badge = if (playbackState.videoFilters.isCustomActive) "ON" else null,
                    active = playbackState.videoFilters.isCustomActive,
                    testTag = "more_tile_filters",
                ) { showMoreSheet = false; showFilterSheet = true },
                MoreGridItem(
                    icon = Icons.Rounded.Memory,
                    label = "Decoder",
                    badge = decBadge,
                    active = decoderMode == DecoderMode.SOFTWARE,
                    testTag = "more_tile_decoder",
                ) { onCycleDecoderMode() },
                MoreGridItem(
                    icon = Icons.Rounded.HdrOn,
                    label = "HDR Mode",
                    badge = hdrBadge,
                    active = hdrMode == HdrMode.AUTO && playbackState.isCurrentVideoHdr,
                    testTag = "more_tile_hdr",
                ) { onCycleHdrMode() },
                MoreGridItem(
                    icon = Icons.Rounded.FilterNone,
                    label = "Floating Window",
                    testTag = "more_tile_floating",
                ) { showMoreSheet = false; onOpenFloatingPopup() },
                MoreGridItem(
                    icon = Icons.Rounded.PictureInPictureAlt,
                    label = "PiP",
                    testTag = "more_tile_pip",
                ) { showMoreSheet = false; onEnterPip() },
                MoreGridItem(
                    icon = if (playbackState.isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                    label = if (playbackState.isMuted) "Unmute" else "Mute",
                    active = playbackState.isMuted,
                    testTag = "more_tile_mute",
                ) { onToggleMute() },
                MoreGridItem(
                    icon = Icons.Rounded.QueueMusic,
                    label = "Queue",
                    badge = if (playbackState.queue.size > 1) "${playbackState.queue.size}" else null,
                    testTag = "more_tile_queue",
                ) { showMoreSheet = false; onOpenQueue() },
                MoreGridItem(
                    icon = Icons.Rounded.Edit,
                    label = "Edit Video",
                    testTag = "more_tile_edit",
                ) { showMoreSheet = false; onEditVideo() },
                MoreGridItem(
                    icon = Icons.Rounded.Info,
                    label = "Media Info",
                    testTag = "more_tile_info",
                ) { showMoreSheet = false; onShowMediaInfo() },
                MoreGridItem(
                    icon = Icons.Rounded.FastRewind,
                    label = "Frame Back",
                    badge = "−1F",
                    testTag = "video_frame_back_btn",
                ) { onSeekBy(-33L) },
                MoreGridItem(
                    icon = Icons.Rounded.FastForward,
                    label = "Frame Forward",
                    badge = "+1F",
                    testTag = "video_frame_fwd_btn",
                ) { onSeekBy(33L) },
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    // Transparent tap-outside catcher (NO scrim/dimming so video stays crystal clear)
                    .pointerInput(Unit) {
                        detectTapGestures { showMoreSheet = false }
                    },
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color(0xFF0E1218).copy(alpha = 0.72f),
                    contentColor = Color.White,
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        Color.White.copy(alpha = 0.20f),
                    ),
                    modifier = Modifier
                        .align(if (isLandscapeOverlay) Alignment.CenterEnd else Alignment.TopEnd)
                        .statusBarsPadding()
                        .displayCutoutPadding()
                        .padding(
                            top = if (isLandscapeOverlay) 8.dp else 56.dp,
                            end = 12.dp,
                            bottom = 12.dp,
                        )
                        .widthIn(min = 224.dp, max = 256.dp)
                        .shadow(14.dp, RoundedCornerShape(20.dp), clip = false)
                        .pointerInput(Unit) {
                            detectTapGestures { /* consume taps inside panel */ }
                        }
                        .testTag("video_more_floating_panel"),
                ) {
                    Column(
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        // Tiny tooltip pill shown on long-press of any icon tile
                        AnimatedVisibility(visible = hoveredLabel != null) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.24f),
                                        RoundedCornerShape(8.dp),
                                    )
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = hoveredLabel.orEmpty(),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        LaunchedEffect(hoveredLabel) {
                            if (hoveredLabel != null) {
                                delay(1600L)
                                hoveredLabel = null
                            }
                        }
                        moreTiles.chunked(4).forEach { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                rowItems.forEach { tile ->
                                    MoreGridTile(
                                        item = tile,
                                        onLongPress = { hoveredLabel = tile.label },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                repeat(4 - rowItems.size) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }

                        androidx.compose.material3.HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                            modifier = Modifier.padding(vertical = 2.dp),
                        )

                        // Night Mode toggle + tick indicator + 0-100% intensity slider
                        val nmPercent = (liveNightModeIntensity * 100f).roundToInt().coerceIn(0, 100)
                        Surface(
                            onClick = {
                                val nextEnabled = !liveNightModeEnabled
                                liveNightModeEnabled = nextEnabled
                                val safeIntensity = if (nextEnabled && liveNightModeIntensity < 0.05f) 0.45f else liveNightModeIntensity
                                liveNightModeIntensity = safeIntensity
                                onVideoNightModeCommit(nextEnabled, safeIntensity)
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = if (liveNightModeEnabled) {
                                com.example.ui.theme.WarmAmber.copy(alpha = 0.22f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.45f)
                            },
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (liveNightModeEnabled) {
                                    com.example.ui.theme.WarmAmber.copy(alpha = 0.72f)
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                                },
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("more_night_mode_btn"),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Bedtime,
                                    contentDescription = "نائٹ موڈ",
                                    tint = if (liveNightModeEnabled) com.example.ui.theme.WarmAmber else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    text = "نائٹ موڈ",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (liveNightModeEnabled) com.example.ui.theme.WarmAmber else Color.White,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = "$nmPercent%",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (liveNightModeEnabled) com.example.ui.theme.WarmAmber else Color.White.copy(alpha = 0.8f),
                                )
                                if (liveNightModeEnabled) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "نائٹ موڈ آن ہے",
                                        tint = com.example.ui.theme.WarmAmber,
                                        modifier = Modifier
                                            .size(20.dp)
                                            .testTag("more_night_mode_tick"),
                                    )
                                }
                            }
                        }
                        Slider(
                            value = liveNightModeIntensity.coerceIn(0f, 1f),
                            onValueChange = { raw ->
                                val clamped = raw.coerceIn(0f, 1f)
                                liveNightModeIntensity = clamped
                                liveNightModeEnabled = clamped > 0.01f
                            },
                            onValueChangeFinished = {
                                onVideoNightModeCommit(liveNightModeEnabled, liveNightModeIntensity)
                            },
                            valueRange = 0f..1f,
                            colors = SliderDefaults.colors(
                                thumbColor = com.example.ui.theme.WarmAmber,
                                activeTrackColor = com.example.ui.theme.WarmAmber,
                                inactiveTrackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp)
                                .testTag("more_night_mode_slider"),
                        )
                    }
                }
            }
        }
    }

    if (showBookmarksDialog) {
        VideoBookmarksDialog(
            bookmarks = bookmarks,
            currentPositionMs = positionStateFlow.value.positionMs.coerceAtLeast(0L),
            onAddBookmark = { label, posMs ->
                onAddBookmark(label, posMs)
                topHintText = "Bookmarked at ${formatDuration(posMs)}"
                topHintTick++
            },
            onSeekTo = onSeekTo,
            onDeleteBookmark = onDeleteBookmark,
            onDismiss = { showBookmarksDialog = false },
        )
    }

    if (showSpeedSheet) {
        SpeedPitchPickerSheet(
            currentSpeed = playbackState.playbackSpeed,
            currentPitch = playbackState.pitch,
            longPressSpeed = longPressSpeed,
            onSelectSpeed = onSetSpeed,
            onPitchChange = onSetPitch,
            onSelectLongPressSpeed = onSetLongPressSpeed,
            onDismiss = { showSpeedSheet = false },
        )
    }

    if (showSubtitleSheet) {
        SubtitleControlSheet(
            playbackState = playbackState,
            onPickFile = onPickSubtitleFile,
            onSelectTrack = onSelectSubtitleTrack,
            onSizeChange = onSubtitleSizeChange,
            onOpacityChange = onSubtitleOpacityChange,
            onColorChange = onSubtitleColorChange,
            onDelayChange = onSubtitleDelayChange,
            onDismiss = { showSubtitleSheet = false },
        )
    }

    if (showAudioTrackSheet) {
        AudioTrackPickerSheet(
            tracks = playbackState.audioTracks,
            onSelect = {
                onSelectAudioTrack(it)
                showAudioTrackSheet = false
            },
            onOpenBoostEq = {
                showAudioTrackSheet = false
                onOpenProAudio()
            },
            onDismiss = { showAudioTrackSheet = false },
        )
    }

    if (showFilterSheet) {
        VideoFilterSheet(
            filters = playbackState.videoFilters,
            onUpdate = onUpdateVideoFilters,
            onReset = onResetVideoFilters,
            onDismiss = { showFilterSheet = false },
        )
    }

}

private data class MoreGridItem(
    val icon: ImageVector,
    val label: String,
    val badge: String? = null,
    val active: Boolean = false,
    val testTag: String,
    val onClick: () -> Unit,
)

@Composable
private fun MoreGridTile(
    item: MoreGridItem,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeColor = MaterialTheme.colorScheme.primary
    val bgColor = if (item.active) {
        activeColor.copy(alpha = 0.30f)
    } else {
        Color.White.copy(alpha = 0.08f)
    }
    val borderColor = if (item.active) {
        activeColor.copy(alpha = 0.78f)
    } else {
        Color.White.copy(alpha = 0.12f)
    }
    val iconTint = if (item.active) {
        Color.White
    } else {
        Color.White.copy(alpha = 0.94f)
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(48.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(13.dp))
            .pointerInput(item.testTag) {
                detectTapGestures(
                    onTap = { item.onClick() },
                    onLongPress = { onLongPress() },
                )
            }
            .semantics { contentDescription = item.label }
            .testTag(item.testTag),
    ) {
        Icon(
            imageVector = item.icon,
            contentDescription = item.label,
            tint = iconTint,
            modifier = Modifier.size(21.dp),
        )
        if (!item.badge.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 2.dp)
                    .background(
                        color = if (item.active) activeColor.copy(alpha = 0.92f) else Color.Black.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(5.dp),
                    )
                    .padding(horizontal = 3.dp, vertical = 0.5.dp),
            ) {
                Text(
                    text = item.badge,
                    color = if (item.active) MaterialTheme.colorScheme.onPrimary else Color.White,
                    fontSize = 8.sp,
                    lineHeight = 9.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

private fun captureVideoScreenshot(
    context: Context,
    playerView: PlayerView?,
    videoTitle: String,
    onResult: (String) -> Unit,
) {
    val pv = playerView ?: run {
        onResult("Video surface not ready")
        return
    }
    val surfaceView = pv.videoSurfaceView
    fun saveBitmap(bmp: Bitmap) {
        runCatching {
            val safeName = videoTitle.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(32).ifBlank { "shot" }
            val filename = "VeloPlay_${safeName}_${System.currentTimeMillis()}.png"
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, filename)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/VeloPlay")
                }
            }
            val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            if (uri != null) {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    bmp.compress(Bitmap.CompressFormat.PNG, 95, out)
                }
                onResult("Screenshot saved to Pictures/VeloPlay")
            } else {
                onResult("Could not save screenshot")
            }
        }.onFailure {
            onResult("Screenshot failed")
        }
    }

    when {
        surfaceView is TextureView -> {
            val bmp = surfaceView.bitmap
            if (bmp != null) saveBitmap(bmp) else onResult("No frame available")
        }
        surfaceView is SurfaceView && Build.VERSION.SDK_INT >= Build.VERSION_CODES.N -> {
            val w = surfaceView.width.coerceAtLeast(1)
            val h = surfaceView.height.coerceAtLeast(1)
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            PixelCopy.request(
                surfaceView,
                bmp,
                { code ->
                    if (code == PixelCopy.SUCCESS) {
                        saveBitmap(bmp)
                    } else {
                        onResult("Unable to capture protected/DRM frame")
                    }
                },
                Handler(Looper.getMainLooper()),
            )
        }
        else -> onResult("Screenshot unsupported on this surface")
    }
}

@Composable
private fun CentreMeterHud(
    icon: ImageVector,
    label: String,
    progress: Float,
    accent: Color,
    boostMarkerFraction: Float? = null,
    isBoost: Boolean = false,
) {
    Surface(
        color = Color.Black.copy(alpha = 0.82f),
        contentColor = Color.White,
        shape = RoundedCornerShape(24.dp),
        shadowElevation = 12.dp,
        border = androidx.compose.foundation.BorderStroke(1.2.dp, accent.copy(alpha = 0.58f)),
    ) {
        Row(
            modifier = Modifier
                .width(248.dp)
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.20f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(21.dp),
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(12.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.18f)),
                contentAlignment = Alignment.CenterStart,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress.coerceIn(0.02f, 1f))
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(
                            Brush.horizontalGradient(
                                listOf(accent.copy(alpha = 0.82f), accent),
                            ),
                        ),
                )
                if (boostMarkerFraction != null && boostMarkerFraction in 0.05f..0.95f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(boostMarkerFraction)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.CenterEnd,
                    ) {
                        Box(
                            modifier = Modifier
                                .width(2.dp)
                                .fillMaxHeight()
                                .background(Color.White.copy(alpha = 0.85f)),
                        )
                    }
                }
            }
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = if (isBoost) accent else Color.White,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun DoubleTapRippleArc(
    isForward: Boolean,
    seconds: Int,
    accent: Color,
) {
    val shape = if (isForward) {
        RoundedCornerShape(topStart = 180.dp, bottomStart = 180.dp)
    } else {
        RoundedCornerShape(topEnd = 180.dp, bottomEnd = 180.dp)
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(shape)
            .background(
                Brush.horizontalGradient(
                    colors = if (isForward) {
                        listOf(Color.Transparent, accent.copy(alpha = 0.20f), Color.Black.copy(alpha = 0.50f))
                    } else {
                        listOf(Color.Black.copy(alpha = 0.50f), accent.copy(alpha = 0.20f), Color.Transparent)
                    },
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val chevron = if (isForward) Icons.Rounded.KeyboardArrowRight else Icons.Rounded.KeyboardArrowLeft
                val alphas = if (isForward) listOf(0.38f, 0.72f, 1.0f) else listOf(1.0f, 0.72f, 0.38f)
                alphas.forEach { a ->
                    Icon(
                        imageVector = chevron,
                        contentDescription = null,
                        tint = accent.copy(alpha = a),
                        modifier = Modifier.size(30.dp),
                    )
                }
            }
            Text(
                text = if (isForward) "+${seconds}s" else "-${seconds}s",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@kotlin.OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun SpeedPitchPickerSheet(
    currentSpeed: Float,
    currentPitch: Float,
    longPressSpeed: Float,
    onSelectSpeed: (Float) -> Unit,
    onPitchChange: (Float) -> Unit,
    onSelectLongPressSpeed: (Float) -> Unit,
    onDismiss: () -> Unit,
) {
    val speeds = listOf(0.25f, 0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f, 3.0f, 4.0f)
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            Text("Speed (0.25× – 4×) & Pitch", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(14.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                speeds.forEach { sp ->
                    FilterChip(
                        selected = abs(sp - currentSpeed) < 0.05f,
                        onClick = { onSelectSpeed(sp) },
                        label = { Text("%.2gx".format(sp)) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Text("Long-Press Hold Speed", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(2.0f, 4.0f).forEach { sp ->
                    FilterChip(
                        selected = abs(longPressSpeed - sp) < 0.1f,
                        onClick = { onSelectLongPressSpeed(sp) },
                        label = { Text("Hold ${sp.toInt()}×") },
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Speed", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                Text(formatSpeedLabel(currentSpeed), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            }
            Slider(
                value = currentSpeed.takeIf { it.isFinite() }?.coerceIn(0.25f, 4.0f) ?: 1.0f,
                onValueChange = onSelectSpeed,
                valueRange = 0.25f..4.0f,
                modifier = Modifier.testTag("speed_picker_slider"),
            )
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                Text("Pitch", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                Text("%.2fx".format(currentPitch.takeIf { it.isFinite() } ?: 1.0f), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
            }
            Slider(
                value = currentPitch.takeIf { it.isFinite() }?.coerceIn(0.5f, 2.0f) ?: 1.0f,
                onValueChange = onPitchChange,
                valueRange = 0.5f..2.0f,
            )
        }
    }
}

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AudioTrackPickerSheet(
    tracks: List<AudioTrackInfo>,
    onSelect: (AudioTrackInfo) -> Unit,
    onOpenBoostEq: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            Text("Audio Tracks", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = onOpenBoostEq,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
            ) {
                Icon(Icons.Rounded.Bolt, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Open 300% Boost & 10-Band EQ")
            }
            Spacer(Modifier.height(12.dp))
            if (tracks.isEmpty()) {
                Text(
                    text = "Default audio stream active.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            } else {
                tracks.forEach { track ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelect(track) }
                            .padding(horizontal = 12.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(track.label, style = MaterialTheme.typography.bodyLarge)
                            if (track.sampleRate > 0) {
                                Text(
                                    "${track.sampleRate / 1000} kHz",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        if (track.isSelected) {
                            Icon(Icons.Rounded.Check, null, tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }
}

private fun buildVideoColorMatrix(filters: VideoFilterSettings): ColorMatrix {
    val result = ColorMatrix()

    // 1. Saturation (0f = B&W, 1f = neutral, 2f = vivid)
    val sat = ColorMatrix().apply { setSaturation(filters.saturation.coerceIn(0f, 2f)) }
    result.postConcat(sat)

    // 2. Contrast + Brightness
    val c = filters.contrast.coerceIn(0.5f, 1.8f)
    val translate = (-0.5f * c + 0.5f) * 255f + (filters.brightnessAdjust.coerceIn(-0.5f, 0.5f) * 180f)
    val contrastBrightness = ColorMatrix(
        floatArrayOf(
            c, 0f, 0f, 0f, translate,
            0f, c, 0f, 0f, translate,
            0f, 0f, c, 0f, translate,
            0f, 0f, 0f, 1f, 0f,
        ),
    )
    result.postConcat(contrastBrightness)

    // 3. Temperature (cool blue <-> warm amber) + Night eye-care warmth
    val temp = filters.temperature.coerceIn(-0.35f, 0.35f)
    val warmth = filters.warmthFilter.coerceIn(0f, 0.42f)
    val rGain = (1f + temp * 0.45f + warmth * 0.35f).coerceIn(0.7f, 1.35f)
    val gGain = (1f + warmth * 0.08f).coerceIn(0.85f, 1.15f)
    val bGain = (1f - temp * 0.48f - warmth * 0.65f).coerceIn(0.45f, 1.35f)
    val balance = ColorMatrix(
        floatArrayOf(
            rGain, 0f, 0f, 0f, 0f,
            0f, gGain, 0f, 0f, 0f,
            0f, 0f, bGain, 0f, 0f,
            0f, 0f, 0f, 1f, 0f,
        ),
    )
    result.postConcat(balance)
    return result
}

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VideoFilterSheet(
    filters: VideoFilterSettings,
    onUpdate: ((VideoFilterSettings) -> VideoFilterSettings) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit,
) {
    val activeTheme = com.example.ui.theme.LocalAppTheme.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = activeTheme.cardColor,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Picture & Color", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = if (filters.isCustomActive) "Active: ${filters.presetName}" else "Neutral playback colors",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
                OutlinedButton(
                    onClick = onReset,
                    modifier = Modifier.testTag("video_filter_reset_btn"),
                ) {
                    Text("Reset")
                }
            }

            // Preset chips with color preview swatch dot
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                VideoFilterPresets.All.forEach { preset ->
                    val selected = filters.presetName == preset.name
                    FilterChip(
                        selected = selected,
                        onClick = { onUpdate { current -> VideoFilterPresets.applyTo(current, preset) } },
                        leadingIcon = {
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(Color(preset.swatchArgb)),
                            )
                        },
                        label = { Text(preset.name, maxLines = 1) },
                        modifier = Modifier.testTag("video_filter_preset_${preset.name.lowercase().replace("&", "n").replace(" ", "_")}"),
                    )
                }
            }

            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                Text(
                    "Contrast & saturation shaders require Android 12+. Brightness, temperature & warmth stay active.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // Brightness
            FilterSliderRow(
                label = "Brightness",
                valueText = "%+d%%".format((filters.brightnessAdjust * 100).safeRoundToInt(0)),
                value = filters.brightnessAdjust,
                valueRange = -0.5f..0.5f,
                onValueChange = { v -> onUpdate { it.copy(presetName = "Custom", brightnessAdjust = v) } },
            )

            // Contrast
            FilterSliderRow(
                label = "Contrast",
                valueText = "${(filters.contrast * 100).safeRoundToInt(100)}%",
                value = filters.contrast,
                valueRange = 0.5f..1.8f,
                onValueChange = { v -> onUpdate { it.copy(presetName = "Custom", contrast = v) } },
            )

            // Saturation
            FilterSliderRow(
                label = "Saturation",
                valueText = "${(filters.saturation * 100).safeRoundToInt(100)}%",
                value = filters.saturation,
                valueRange = 0f..2.0f,
                onValueChange = { v -> onUpdate { it.copy(presetName = "Custom", saturation = v) } },
            )

            // Temperature (Cool <-> Warm)
            FilterSliderRow(
                label = "Temperature (Cool ↔ Warm)",
                valueText = "%+d".format((filters.temperature * 100).roundToInt()),
                value = filters.temperature,
                valueRange = -0.35f..0.35f,
                onValueChange = { v -> onUpdate { it.copy(presetName = "Custom", temperature = v) } },
            )

            // Night Eye-Care Warmth
            FilterSliderRow(
                label = "Night Eye-Care Warmth",
                valueText = "${(filters.warmthFilter * 100).roundToInt()}%",
                value = filters.warmthFilter,
                valueRange = 0f..0.42f,
                onValueChange = { v -> onUpdate { it.copy(presetName = "Custom", warmthFilter = v) } },
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Flip, null, tint = MaterialTheme.colorScheme.secondary)
                Spacer(Modifier.width(10.dp))
                Text("Mirror Video Horizontally", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                Switch(
                    checked = filters.mirrored,
                    onCheckedChange = { m -> onUpdate { it.copy(mirrored = m) } },
                )
            }
        }
    }
}

@Composable
private fun FilterSliderRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
            Text(valueText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
        )
    }
}

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SubtitleControlSheet(
    playbackState: PlaybackUiState,
    onPickFile: () -> Unit,
    onSelectTrack: (SubtitleTrackInfo?) -> Unit,
    onSizeChange: (Float) -> Unit,
    onOpacityChange: (Float) -> Unit,
    onColorChange: (Long) -> Unit,
    onDelayChange: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            Text("Subtitles (.srt / .ass / .vtt)", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(12.dp))
            OutlinedButton(
                onClick = onPickFile,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
            ) {
                Icon(Icons.Rounded.Subtitles, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Load External Subtitle File")
            }
            playbackState.subtitleSettings.externalLabel?.let { lbl ->
                Spacer(Modifier.height(6.dp))
                Text("Loaded: $lbl", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onSelectTrack(null) }
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Off", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                if (!playbackState.subtitleSettings.enabled) {
                    Icon(Icons.Rounded.Check, null, tint = MaterialTheme.colorScheme.primary)
                }
            }
            playbackState.subtitleTracks.forEach { track ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onSelectTrack(track) }
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(track.label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    if (track.isSelected && playbackState.subtitleSettings.enabled) {
                        Icon(Icons.Rounded.Check, null, tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF0E1017)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Subtitle Scale Preview",
                    color = Color(playbackState.subtitleSettings.textColorArgb.toInt()),
                    fontSize = playbackState.subtitleSettings.fontSizeSp.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.Black.copy(alpha = playbackState.subtitleSettings.bgOpacity))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
            Spacer(Modifier.height(10.dp))
            Text("Subtitle Color", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(6.dp))
            val colorOptions = remember {
                listOf(
                    "White" to 0xFFFFFFFFL,
                    "Gold" to 0xFFD4AF37L,
                    "Yellow" to 0xFFFFEB3BL,
                    "Cyan" to 0xFF4DD0E1L,
                    "Emerald" to 0xFF69F0AEL,
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                colorOptions.forEach { (label, argb) ->
                    val isSelected = playbackState.subtitleSettings.textColorArgb == argb
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable { onColorChange(argb) }
                            .testTag("subtitle_color_${label.lowercase()}"),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color(argb.toInt()))
                                .border(
                                    width = if (isSelected) 2.5.dp else 1.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.45f),
                                    shape = CircleShape,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "$label selected",
                                    tint = Color.Black,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                Text("Text Size", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                Text("${playbackState.subtitleSettings.fontSizeSp.safeRoundToInt(16)} sp", style = MaterialTheme.typography.labelSmall)
            }
            Slider(value = playbackState.subtitleSettings.fontSizeSp, onValueChange = onSizeChange, valueRange = 12f..32f)
            Row(modifier = Modifier.fillMaxWidth()) {
                Text("Background Opacity", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                Text("${(playbackState.subtitleSettings.bgOpacity * 100).safeRoundToInt(60)}%", style = MaterialTheme.typography.labelSmall)
            }
            Slider(value = playbackState.subtitleSettings.bgOpacity, onValueChange = onOpacityChange, valueRange = 0f..0.95f)
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Timing Sync: %+.1fs".format(playbackState.subtitleSettings.delayMs / 1000f),
                    style = MaterialTheme.typography.labelLarge,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { onDelayChange(playbackState.subtitleSettings.delayMs - 500L) }) { Text("-0.5s") }
                    OutlinedButton(onClick = { onDelayChange(0L) }) { Text("0s") }
                    OutlinedButton(onClick = { onDelayChange(playbackState.subtitleSettings.delayMs + 500L) }) { Text("+0.5s") }
                }
            }
        }
    }
}

@Composable
private fun VideoScrubberLeaf(
    positionStateFlow: StateFlow<PlaybackPositionState>,
    fallbackDurationMs: Long,
    abStartMs: Long? = null,
    abEndMs: Long? = null,
    bookmarkPositionsMs: List<Long> = emptyList(),
    onSeekTo: (Long) -> Unit,
) {
    val posState by positionStateFlow.collectAsStateWithLifecycle()
    val effectiveDuration = if (posState.durationMs > 0L) posState.durationMs else fallbackDurationMs.coerceAtLeast(0L)
    VeloSeekBar(
        positionMs = posState.positionMs.coerceAtLeast(0L),
        durationMs = effectiveDuration,
        bufferedFraction = posState.bufferedFraction,
        labelColor = Color.White,
        trackColorOverride = Color.White.copy(alpha = 0.24f),
        abStartMs = abStartMs,
        abEndMs = abEndMs,
        bookmarkPositionsMs = bookmarkPositionsMs,
        onSeekTo = onSeekTo,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("video_seek_slider"),
    )
}

