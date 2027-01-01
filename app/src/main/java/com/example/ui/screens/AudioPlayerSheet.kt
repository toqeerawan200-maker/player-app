package com.example.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.systemGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Loop
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import com.example.R
import com.example.data.model.AudioPlayerStyle
import com.example.data.model.MediaItemData
import com.example.data.model.MediaKind
import com.example.data.model.MediaTagOverride
import com.example.data.model.VisualizerStyle
import com.example.player.LyricsSyncHelper
import com.example.player.PlaybackPositionState
import com.example.player.PlaybackUiState
import com.example.player.RecompDiagnostics
import com.example.player.VisualizerFrame
import com.example.ui.theme.ControlShapeStyle
import com.example.ui.theme.LocalAppTheme
import com.example.ui.theme.themedControlShape
import com.example.ui.components.AudioWaveformVisualizer
import com.example.ui.components.IslamicPatternOverlay
import com.example.ui.components.MediaThumbnail
import com.example.ui.components.RadialVisualizerHalo
import com.example.ui.components.formatDuration
import com.example.ui.theme.NotoNaskhArabicFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioPlayerSheet(
    playbackState: PlaybackUiState,
    positionStateFlow: StateFlow<PlaybackPositionState>,
    volumeBoostPercent: Int,
    playerStyle: AudioPlayerStyle,
    doubleTapSeekSec: Int,
    doubleTapSeekEnabled: Boolean = true,
    audioSwipeEnabled: Boolean = true,
    audioLongPressQueueEnabled: Boolean = true,
    swipeDownMinimizeEnabled: Boolean = true,
    gestureSensitivity: Float = 1.0f,
    visualizerEnabled: Boolean,
    visualizerStyle: VisualizerStyle,
    visualizerSensitivity: Float,
    visualizerFramesFlow: StateFlow<VisualizerFrame>,
    isScreenOn: Boolean,
    tagOverride: MediaTagOverride?,
    isFavorite: Boolean,
    onClose: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekBy: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleFavorite: (MediaItemData) -> Unit,
    onAddToPlaylist: (MediaItemData) -> Unit,
    onToggleMute: () -> Unit,
    onSetAbLoop: () -> Unit,
    onSelectPlayerStyle: (AudioPlayerStyle) -> Unit,
    onCycleVisualizerStyle: () -> Unit,
    onOpenLyricsEditor: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onSwitchToVideo: () -> Unit,
    onSetSpeed: (Float) -> Unit,
    bookmarks: List<com.example.data.local.VideoBookmarkEntity> = emptyList(),
    onAddBookmark: (label: String, posMs: Long) -> Unit = { _, _ -> },
    onDeleteBookmark: (Long) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    RecompDiagnostics.record("AudioPlayerSheet")
    val item = playbackState.currentItem ?: return
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val systemGestureInsets = WindowInsets.systemGestures
    val edgeMarginPx = remember(density, layoutDirection, systemGestureInsets) {
        val min32 = with(density) { 32.dp.toPx() }
        kotlin.math.max(
            kotlin.math.max(
                systemGestureInsets.getLeft(density, layoutDirection).toFloat(),
                systemGestureInsets.getRight(density, layoutDirection).toFloat(),
            ),
            min32,
        )
    }
    val curDoubleTapSeekEnabled by rememberUpdatedState(doubleTapSeekEnabled)
    val curAudioSwipeEnabled by rememberUpdatedState(audioSwipeEnabled)
    val curAudioLongPressQueueEnabled by rememberUpdatedState(audioLongPressQueueEnabled)
    val curSwipeDownMinimizeEnabled by rememberUpdatedState(swipeDownMinimizeEnabled)
    val curSensitivity by rememberUpdatedState(gestureSensitivity.coerceIn(0.5f, 2.0f))
    val activeTheme = LocalAppTheme.current
    val themeDefaultStyle = remember(activeTheme.nowPlayingLayout) {
        when (activeTheme.nowPlayingLayout) {
            com.example.ui.theme.NowPlayingLayoutStyle.ART_CARD -> AudioPlayerStyle.ALBUM_ART_CARD
            com.example.ui.theme.NowPlayingLayoutStyle.DISC -> AudioPlayerStyle.ROTATING_DISC
            com.example.ui.theme.NowPlayingLayoutStyle.MINIMAL -> AudioPlayerStyle.MINIMAL
            com.example.ui.theme.NowPlayingLayoutStyle.BLURRED_ART_CACHED -> AudioPlayerStyle.BLURRED_ART
        }
    }
    var sessionStyleOverride by remember(activeTheme.id) { mutableStateOf<AudioPlayerStyle?>(null) }
    val effectivePlayerStyle = sessionStyleOverride ?: themeDefaultStyle

    var showLyricsOverlay by remember(item.uri) { mutableStateOf(false) }
    var showStylePicker by remember { mutableStateOf(false) }
    var showBookmarksDialog by remember(item.uri) { mutableStateOf(false) }
    var tapBadgeText by remember { mutableStateOf<String?>(null) }
    var tapBadgeIsForward by remember { mutableStateOf(true) }

    BackHandler { onClose() }

    LaunchedEffect(tapBadgeText) {
        if (tapBadgeText != null) {
            delay(650L)
            tapBadgeText = null
        }
    }

    // One-shot low-res cached blurred album art bitmap ONLY when BLURRED_ART style is active
    var blurredArtBitmap by remember(item.uri, effectivePlayerStyle) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(item.uri, item.albumArtUri, effectivePlayerStyle) {
        if (effectivePlayerStyle != AudioPlayerStyle.BLURRED_ART) {
            blurredArtBitmap = null
            return@LaunchedEffect
        }
        blurredArtBitmap = withContext(Dispatchers.IO) {
            loadAndBlurAlbumArt(context, item.albumArtUri ?: item.uri)
        }
    }

    val lyricsText = tagOverride?.lyrics.orEmpty()
    val syncedLyrics = remember(item.uri, lyricsText, item.filePath) {
        val fromTag = LyricsSyncHelper.parseLrc(lyricsText)
        if (fromTag.isNotEmpty()) fromTag else LyricsSyncHelper.tryLoadSidecarLrc(item.filePath)
    }

    val currentSeekSec by rememberUpdatedState(doubleTapSeekSec)
    val currentLyricsOpen by rememberUpdatedState(showLyricsOverlay)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.surfaceContainerHigh,
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.surfaceContainerLowest,
                    ),
                ),
            ),
    ) {
        // One-shot cached blurred art full-bleed backdrop for BLURRED_ART style
        val bgArt = blurredArtBitmap
        if (effectivePlayerStyle == AudioPlayerStyle.BLURRED_ART && bgArt != null) {
            Image(
                bitmap = bgArt,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Black.copy(alpha = 0.45f),
                                Color.Black.copy(alpha = 0.65f),
                                Color.Black.copy(alpha = 0.85f),
                            ),
                        ),
                    ),
            )
        } else if (effectivePlayerStyle != AudioPlayerStyle.MINIMAL) {
            IslamicPatternOverlay(
                color = MaterialTheme.colorScheme.primary,
                alpha = 0.055f,
                spacingDp = 76f,
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .align(Alignment.Center)
                .displayCutoutPadding()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("audio_player_close_btn"),
                ) {
                    Icon(
                        Icons.Rounded.KeyboardArrowDown,
                        contentDescription = stringResource(R.string.cd_back),
                        tint = if (effectivePlayerStyle == AudioPlayerStyle.BLURRED_ART && bgArt != null) Color.White else MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(30.dp),
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = if (item.kind == MediaKind.VIDEO) "PLAYING AS AUDIO" else "NOW PLAYING",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                    Text(
                        text = if (volumeBoostPercent > 100) "${item.folderName} • BOOST $volumeBoostPercent%" else item.folderName,
                        style = MaterialTheme.typography.labelMedium,
                        color = when {
                            volumeBoostPercent > 100 -> MaterialTheme.colorScheme.primary
                            effectivePlayerStyle == AudioPlayerStyle.BLURRED_ART && bgArt != null -> Color.White.copy(alpha = 0.8f)
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = onToggleMute) {
                    Icon(
                        imageVector = if (playbackState.isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = "Mute",
                        tint = when {
                            playbackState.isMuted -> MaterialTheme.colorScheme.error
                            effectivePlayerStyle == AudioPlayerStyle.BLURRED_ART && bgArt != null -> Color.White
                            else -> MaterialTheme.colorScheme.onBackground
                        },
                    )
                }
                IconButton(onClick = onOpenQueue) {
                    Icon(
                        Icons.Rounded.QueueMusic,
                        stringResource(R.string.cd_queue),
                        tint = if (effectivePlayerStyle == AudioPlayerStyle.BLURRED_ART && bgArt != null) Color.White else MaterialTheme.colorScheme.onBackground,
                    )
                }
            }

            Spacer(Modifier.weight(0.4f))

            // Interactive Artwork / Style Centerpiece:
            // Single tap = play/pause (or close lyrics)
            // Double-tap L/R = ±doubleTapSeekSec with compact badge animation
            // Long-press = open queue
            // Horizontal swipe L/R = next / previous
            // Vertical swipe down = close
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (effectivePlayerStyle == AudioPlayerStyle.MINIMAL) 180.dp else 290.dp)
                    .pointerInput(edgeMarginPx) {
                        detectTapGestures(
                            onTap = {
                                if (currentLyricsOpen) {
                                    showLyricsOverlay = false
                                } else {
                                    onTogglePlayPause()
                                }
                            },
                            onDoubleTap = { offset ->
                                val w = size.width.toFloat().coerceAtLeast(1f)
                                val edge = edgeMarginPx.coerceAtMost(w * 0.2f)
                                if (!curDoubleTapSeekEnabled || offset.x < edge || offset.x > w - edge) return@detectTapGestures
                                val deltaMs = currentSeekSec * 1000L
                                if (offset.x < w / 2f) {
                                    onSeekBy(-deltaMs)
                                    tapBadgeIsForward = false
                                    tapBadgeText = "$currentSeekSec"
                                } else {
                                    onSeekBy(deltaMs)
                                    tapBadgeIsForward = true
                                    tapBadgeText = "$currentSeekSec"
                                }
                            },
                            onLongPress = { offset ->
                                val w = size.width.toFloat().coerceAtLeast(1f)
                                val edge = edgeMarginPx.coerceAtMost(w * 0.2f)
                                if (!curAudioLongPressQueueEnabled || offset.x < edge || offset.x > w - edge) return@detectTapGestures
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onOpenQueue()
                            },
                        )
                    }
                    .pointerInput(edgeMarginPx) {
                        var totalDx = 0f
                        var totalDy = 0f
                        var startedInEdge = false
                        detectDragGestures(
                            onDragStart = { startOffset ->
                                totalDx = 0f
                                totalDy = 0f
                                val w = size.width.toFloat().coerceAtLeast(1f)
                                val edge = edgeMarginPx.coerceAtMost(w * 0.2f)
                                startedInEdge = startOffset.x < edge || startOffset.x > w - edge
                            },
                            onDragEnd = {
                                if (!startedInEdge) {
                                    val downThresh = (140f / curSensitivity).coerceIn(72f, 220f)
                                    val horizThresh = (120f / curSensitivity).coerceIn(64f, 200f)
                                    when {
                                        curSwipeDownMinimizeEnabled && totalDy > downThresh && abs(totalDy) > abs(totalDx) -> onClose()
                                        curAudioSwipeEnabled && totalDx < -horizThresh && abs(totalDx) > abs(totalDy) -> {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onNext()
                                        }
                                        curAudioSwipeEnabled && totalDx > horizThresh && abs(totalDx) > abs(totalDy) -> {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onPrevious()
                                        }
                                    }
                                }
                            },
                            onDragCancel = {
                                totalDx = 0f
                                totalDy = 0f
                                startedInEdge = false
                            },
                            onDrag = { change, dragAmount ->
                                if (!startedInEdge) {
                                    change.consume()
                                    totalDx += dragAmount.x
                                    totalDy += dragAmount.y
                                }
                            },
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                if (showLyricsOverlay) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.92f)
                            .height(270.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        AudioLyricsOverlayLeaf(
                            lyricsText = lyricsText,
                            syncedLyrics = syncedLyrics,
                            positionStateFlow = positionStateFlow,
                            onOpenLyricsEditor = onOpenLyricsEditor,
                        )
                    }
                } else {
                    when (effectivePlayerStyle) {
                        AudioPlayerStyle.ALBUM_ART_CARD -> {
                            val artCorner = activeTheme.shapes.cardCornerDp.coerceIn(6.dp, 32.dp)
                            Surface(
                                shape = RoundedCornerShape(artCorner),
                                shadowElevation = 14.dp,
                                border = com.example.ui.theme.themedCardBorder(activeTheme),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier
                                    .fillMaxWidth(0.76f)
                                    .aspectRatio(1f),
                            ) {
                                MediaThumbnail(
                                    item = item,
                                    cornerRadius = artCorner,
                                    showDurationBadge = false,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }
                        AudioPlayerStyle.ROTATING_DISC -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.78f)
                                    .aspectRatio(1f),
                                contentAlignment = Alignment.Center,
                            ) {
                                AudioDiscCenterpieceLeaf(
                                    item = item,
                                    isPlaying = playbackState.isPlaying,
                                    visualizerEnabled = visualizerEnabled,
                                    visualizerStyle = visualizerStyle,
                                    visualizerSensitivity = visualizerSensitivity,
                                    visualizerFramesFlow = visualizerFramesFlow,
                                    isScreenOn = isScreenOn,
                                )
                            }
                        }
                        AudioPlayerStyle.MINIMAL -> {
                            val minCorner = activeTheme.shapes.cardCornerDp.coerceIn(4.dp, 20.dp)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(18.dp),
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(minCorner),
                                    shadowElevation = 4.dp,
                                    border = com.example.ui.theme.themedCardBorder(activeTheme),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    modifier = Modifier.size(104.dp),
                                ) {
                                    MediaThumbnail(
                                        item = item,
                                        cornerRadius = minCorner,
                                        showDurationBadge = false,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = MaterialTheme.colorScheme.onBackground,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = item.artistOrFolder,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                        AudioPlayerStyle.BLURRED_ART -> {
                            val blurCorner = activeTheme.shapes.cardCornerDp.coerceIn(10.dp, 30.dp)
                            Surface(
                                shape = RoundedCornerShape(blurCorner),
                                shadowElevation = 18.dp,
                                border = BorderStroke(1.dp, activeTheme.colors.primary.copy(alpha = 0.42f)),
                                color = Color.Black.copy(alpha = 0.3f),
                                modifier = Modifier
                                    .fillMaxWidth(0.74f)
                                    .aspectRatio(1f),
                            ) {
                                MediaThumbnail(
                                    item = item,
                                    cornerRadius = blurCorner,
                                    showDurationBadge = false,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }
                        AudioPlayerStyle.SPECTRUM_BARS -> {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(16.dp),
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    modifier = Modifier.size(84.dp),
                                ) {
                                    MediaThumbnail(
                                        item = item,
                                        cornerRadius = 18.dp,
                                        showDurationBadge = false,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(22.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.8f),
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(148.dp),
                                ) {
                                    AudioWaveformVisualizer(
                                        framesFlow = visualizerFramesFlow,
                                        isPlaying = playbackState.isPlaying,
                                        style = VisualizerStyle.BARS,
                                        primaryColor = MaterialTheme.colorScheme.primary,
                                        secondaryColor = MaterialTheme.colorScheme.secondary,
                                        sensitivity = visualizerSensitivity,
                                        isScreenOn = isScreenOn,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(14.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                // Compact animated double-tap seek indicator ("10")
                androidx.compose.animation.AnimatedVisibility(
                    visible = tapBadgeText != null,
                    modifier = Modifier
                        .align(if (tapBadgeIsForward) Alignment.CenterEnd else Alignment.CenterStart)
                        .padding(horizontal = 24.dp),
                    enter = fadeIn(tween(120)) + scaleIn(
                        initialScale = 0.72f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMedium,
                        ),
                    ),
                    exit = fadeOut(tween(180)) + scaleOut(
                        targetScale = 0.84f,
                        animationSpec = tween(180),
                    ),
                ) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.72f),
                        shape = CircleShape,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                        modifier = Modifier.size(62.dp),
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                imageVector = if (tapBadgeIsForward) Icons.Rounded.FastForward else Icons.Rounded.FastRewind,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = tapBadgeText.orEmpty(),
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }

            if (visualizerEnabled && effectivePlayerStyle != AudioPlayerStyle.SPECTRUM_BARS && effectivePlayerStyle != AudioPlayerStyle.ROTATING_DISC) {
                val stripStyle = if (visualizerStyle == VisualizerStyle.RADIAL) {
                    VisualizerStyle.MIRROR_WAVE
                } else {
                    visualizerStyle
                }
                Spacer(Modifier.height(10.dp))
                Surface(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onCycleVisualizerStyle()
                    },
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.72f),
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    border = BorderStroke(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.34f),
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .testTag("audio_waveform_visualizer"),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        AudioWaveformVisualizer(
                            framesFlow = visualizerFramesFlow,
                            isPlaying = playbackState.isPlaying,
                            style = stripStyle,
                            primaryColor = MaterialTheme.colorScheme.primary,
                            secondaryColor = MaterialTheme.colorScheme.secondary,
                            sensitivity = visualizerSensitivity,
                            isScreenOn = isScreenOn,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }

            Spacer(Modifier.weight(0.35f))

            // Track info + Favorite (hidden title duplication in MINIMAL)
            val contentTint = if (effectivePlayerStyle == AudioPlayerStyle.BLURRED_ART && bgArt != null) {
                Color.White
            } else {
                MaterialTheme.colorScheme.onBackground
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    if (effectivePlayerStyle != AudioPlayerStyle.MINIMAL) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.headlineSmall,
                            color = contentTint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = item.artistOrFolder,
                            style = MaterialTheme.typography.bodyMedium,
                            color = contentTint.copy(alpha = 0.75f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                IconButton(onClick = { onToggleFavorite(item) }) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = stringResource(R.string.cd_favorite),
                        tint = if (isFavorite) MaterialTheme.colorScheme.primary else contentTint,
                    )
                }
                IconButton(onClick = { onAddToPlaylist(item) }) {
                    Icon(
                        Icons.AutoMirrored.Rounded.PlaylistAdd,
                        contentDescription = stringResource(R.string.cd_add_to_playlist),
                        tint = contentTint,
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // Isolated leaf Progress Slider so position ticks never recompose the sheet
            val bookmarkPositionsMs = remember(bookmarks) { bookmarks.map { it.positionMs } }
            AudioScrubberLeaf(
                positionStateFlow = positionStateFlow,
                fallbackDurationMs = playbackState.durationMs,
                abStartMs = playbackState.abStartMs,
                abEndMs = playbackState.abEndMs,
                bookmarkPositionsMs = bookmarkPositionsMs,
                labelColor = contentTint.copy(alpha = 0.78f),
                onSeekTo = onSeekTo,
            )

            Spacer(Modifier.height(12.dp))

            // Transport Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onToggleShuffle) {
                    Icon(
                        Icons.Rounded.Shuffle,
                        contentDescription = stringResource(R.string.cd_shuffle),
                        tint = if (playbackState.shuffleEnabled) MaterialTheme.colorScheme.secondary else contentTint.copy(alpha = 0.65f),
                    )
                }
                IconButton(onClick = onPrevious, modifier = Modifier.size(56.dp)) {
                    Icon(Icons.Rounded.SkipPrevious, stringResource(R.string.cd_previous), tint = contentTint, modifier = Modifier.size(36.dp))
                }
                val activeTheme = LocalAppTheme.current
                val playInteraction = remember { MutableInteractionSource() }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(activeTheme.colors.primary)
                        .clickable(
                            interactionSource = playInteraction,
                            indication = ripple(bounded = true, color = Color.White.copy(alpha = 0.25f)),
                            onClick = onTogglePlayPause,
                        )
                        .testTag("audio_play_pause_btn"),
                ) {
                    Icon(
                        imageVector = if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(R.string.cd_play_pause),
                        tint = Color.White,
                        modifier = Modifier.size(40.dp),
                    )
                }
                IconButton(onClick = onNext, modifier = Modifier.size(56.dp)) {
                    Icon(Icons.Rounded.SkipNext, stringResource(R.string.cd_next), tint = contentTint, modifier = Modifier.size(36.dp))
                }
                IconButton(onClick = onCycleRepeat) {
                    val isRepeatOne = playbackState.repeatMode == Player.REPEAT_MODE_ONE
                    val isRepeatActive = playbackState.repeatMode != Player.REPEAT_MODE_OFF
                    Icon(
                        imageVector = if (isRepeatOne) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                        contentDescription = stringResource(R.string.cd_repeat),
                        tint = if (isRepeatActive) MaterialTheme.colorScheme.secondary else contentTint.copy(alpha = 0.65f),
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            // Utility Pills: scrollable cleanly without clipping
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AssistChip(
                    onClick = onOpenEqualizer,
                    label = { Text(if (volumeBoostPercent > 100) "$volumeBoostPercent%" else "Boost", maxLines = 1, softWrap = false) },
                    leadingIcon = { Icon(Icons.Rounded.Bolt, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("audio_boost_chip"),
                )
                AssistChip(
                    onClick = onOpenEqualizer,
                    label = { Text("EQ", maxLines = 1, softWrap = false) },
                    leadingIcon = { Icon(Icons.Rounded.Equalizer, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("audio_eq_chip"),
                )
                AssistChip(
                    onClick = { showStylePicker = true },
                    label = { Text("Style", maxLines = 1, softWrap = false) },
                    leadingIcon = { Icon(Icons.Rounded.Palette, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("audio_style_chip"),
                )
                AssistChip(
                    onClick = onCycleVisualizerStyle,
                    label = { Text(if (visualizerEnabled) visualizerStyle.label.substringBefore(" ") else "Viz Off", maxLines = 1, softWrap = false) },
                    leadingIcon = { Icon(Icons.Rounded.GraphicEq, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("audio_viz_style_chip"),
                )
                AssistChip(
                    onClick = { showLyricsOverlay = !showLyricsOverlay },
                    label = { Text("Lyrics", maxLines = 1, softWrap = false) },
                    leadingIcon = { Icon(Icons.Rounded.Lyrics, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("audio_lyrics_chip"),
                )
                AssistChip(
                    onClick = onOpenLyricsEditor,
                    label = { Text("Tags", maxLines = 1, softWrap = false) },
                    leadingIcon = { Icon(Icons.Rounded.EditNote, null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("audio_tags_chip"),
                )
                AssistChip(
                    onClick = onSetAbLoop,
                    label = {
                        val abLabel = when {
                            playbackState.abStartMs == null -> "A-B"
                            playbackState.abEndMs == null -> "Set B"
                            else -> "A-B On"
                        }
                        Text(abLabel, maxLines = 1, softWrap = false)
                    },
                    leadingIcon = { Icon(Icons.Rounded.Loop, null, modifier = Modifier.size(16.dp)) },
                )
                val speeds = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f, 3.0f, 4.0f)
                AssistChip(
                    onClick = {
                        val nextIdx = (speeds.indexOfFirst { abs(it - playbackState.playbackSpeed) < 0.05f } + 1) % speeds.size
                        onSetSpeed(speeds[nextIdx])
                    },
                    label = {
                        Text(
                            text = com.example.ui.components.formatSpeedLabel(playbackState.playbackSpeed),
                            maxLines = 1,
                            softWrap = false,
                        )
                    },
                    leadingIcon = { Icon(Icons.Rounded.Speed, null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.widthIn(min = 64.dp),
                )
                AssistChip(
                    onClick = onOpenSleepTimer,
                    label = {
                        val text = if (playbackState.sleepTimerRemainingSec > 0) {
                            "%02d:%02d".format(playbackState.sleepTimerRemainingSec / 60, playbackState.sleepTimerRemainingSec % 60)
                        } else "Timer"
                        Text(text, maxLines = 1, softWrap = false)
                    },
                    leadingIcon = { Icon(Icons.Rounded.Bedtime, null, modifier = Modifier.size(16.dp)) },
                )
                AssistChip(
                    onClick = { showBookmarksDialog = true },
                    label = {
                        Text(
                            text = if (bookmarks.isNotEmpty()) "Mark (${bookmarks.size})" else "Bookmark",
                            maxLines = 1,
                            softWrap = false,
                        )
                    },
                    leadingIcon = {
                        Icon(
                            androidx.compose.material.icons.Icons.Rounded.BookmarkAdd,
                            null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    modifier = Modifier.testTag("audio_bookmarks_chip"),
                )
                if (item.kind == MediaKind.VIDEO) {
                    AssistChip(
                        onClick = onSwitchToVideo,
                        label = { Text("Video", maxLines = 1, softWrap = false) },
                        leadingIcon = { Icon(Icons.Rounded.VideoLibrary, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp)) },
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
        }
    }

    if (showBookmarksDialog) {
        VideoBookmarksDialog(
            bookmarks = bookmarks,
            currentPositionMs = positionStateFlow.value.positionMs.coerceAtLeast(0L),
            onAddBookmark = onAddBookmark,
            onSeekTo = onSeekTo,
            onDeleteBookmark = onDeleteBookmark,
            onDismiss = { showBookmarksDialog = false },
        )
    }

    if (showStylePicker) {
        ModalBottomSheet(onDismissRequest = { showStylePicker = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Player Style", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(4.dp))
                AudioPlayerStyle.entries.forEach { style ->
                    val selected = style == effectivePlayerStyle
                    Surface(
                        onClick = {
                            sessionStyleOverride = style
                            onSelectPlayerStyle(style)
                            showStylePicker = false
                        },
                        shape = RoundedCornerShape(activeTheme.shapes.cardCornerDp.coerceAtMost(20.dp)),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else com.example.ui.theme.themedCardContainerColor(activeTheme),
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        border = com.example.ui.theme.themedCardBorder(activeTheme, highlighted = selected),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .testTag("audio_style_option_${style.name.lowercase()}"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = style.label,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            if (selected) {
                                Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

/**
 * Decodes album art at very low resolution (~96px) and applies a fast 2-pass box blur
 * once per track URI so BLURRED_ART never blurs per frame during playback.
 */
private fun loadAndBlurAlbumArt(context: Context, uriString: String?): ImageBitmap? {
    if (uriString.isNullOrBlank()) return null
    return runCatching {
        val uri = Uri.parse(uriString)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
        }
        val maxDim = maxOf(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
        var sample = 1
        while (maxDim / sample > 128) sample *= 2

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val raw = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, decodeOpts)
        } ?: return null

        val targetW = 72
        val targetH = ((raw.height.toFloat() / raw.width.coerceAtLeast(1)) * targetW).toInt().coerceIn(36, 128)
        val small = Bitmap.createScaledBitmap(raw, targetW, targetH, true)
        if (small !== raw) raw.recycle()
        fastBoxBlur(small, radius = 6, passes = 2).asImageBitmap()
    }.getOrNull()
}

private fun fastBoxBlur(src: Bitmap, radius: Int, passes: Int): Bitmap {
    val w = src.width
    val h = src.height
    val pix = IntArray(w * h)
    src.getPixels(pix, 0, w, 0, 0, w, h)
    val tmp = IntArray(w * h)
    val r = radius.coerceIn(1, 16)
    val div = r * 2 + 1

    repeat(passes) {
        // Horizontal pass
        for (y in 0 until h) {
            val rowOff = y * w
            var sr = 0
            var sg = 0
            var sb = 0
            for (i in -r..r) {
                val c = pix[rowOff + i.coerceIn(0, w - 1)]
                sr += (c ushr 16) and 0xFF
                sg += (c ushr 8) and 0xFF
                sb += c and 0xFF
            }
            for (x in 0 until w) {
                tmp[rowOff + x] = (0xFF shl 24) or ((sr / div) shl 16) or ((sg / div) shl 8) or (sb / div)
                val outC = pix[rowOff + (x - r).coerceIn(0, w - 1)]
                val inC = pix[rowOff + (x + r + 1).coerceIn(0, w - 1)]
                sr += ((inC ushr 16) and 0xFF) - ((outC ushr 16) and 0xFF)
                sg += ((inC ushr 8) and 0xFF) - ((outC ushr 8) and 0xFF)
                sb += (inC and 0xFF) - (outC and 0xFF)
            }
        }
        // Vertical pass
        for (x in 0 until w) {
            var sr = 0
            var sg = 0
            var sb = 0
            for (i in -r..r) {
                val c = tmp[i.coerceIn(0, h - 1) * w + x]
                sr += (c ushr 16) and 0xFF
                sg += (c ushr 8) and 0xFF
                sb += c and 0xFF
            }
            for (y in 0 until h) {
                pix[y * w + x] = (0xFF shl 24) or ((sr / div) shl 16) or ((sg / div) shl 8) or (sb / div)
                val outC = tmp[(y - r).coerceIn(0, h - 1) * w + x]
                val inC = tmp[(y + r + 1).coerceIn(0, h - 1) * w + x]
                sr += ((inC ushr 16) and 0xFF) - ((outC ushr 16) and 0xFF)
                sg += ((inC ushr 8) and 0xFF) - ((outC ushr 8) and 0xFF)
                sb += (inC and 0xFF) - (outC and 0xFF)
            }
        }
    }
    val out = src.copy(Bitmap.Config.ARGB_8888, true)
    out.setPixels(pix, 0, w, 0, 0, w, h)
    src.recycle()
    return out
}

@Composable
private fun AudioDiscCenterpieceLeaf(
    item: MediaItemData,
    isPlaying: Boolean,
    visualizerEnabled: Boolean,
    visualizerStyle: VisualizerStyle,
    visualizerSensitivity: Float,
    visualizerFramesFlow: StateFlow<VisualizerFrame>,
    isScreenOn: Boolean,
) {
    val angle = remember { mutableFloatStateOf(0f) }
    val bassScale = remember { mutableFloatStateOf(1f) }
    val latestSensitivity by rememberUpdatedState(visualizerSensitivity)
    val latestVizEnabled by rememberUpdatedState(visualizerEnabled)

    LaunchedEffect(isPlaying, isScreenOn) {
        if (!isPlaying || !isScreenOn) {
            bassScale.floatValue = 1f
            return@LaunchedEffect
        }
        var lastNanos = 0L
        while (true) {
            withFrameNanos { now ->
                if (lastNanos != 0L) {
                    val dtSec = ((now - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    angle.floatValue = (angle.floatValue + dtSec * (360f / 22f)) % 360f
                    val targetScale = if (latestVizEnabled) {
                        1f + (visualizerFramesFlow.value.bass * latestSensitivity * 0.036f).coerceIn(0f, 0.055f)
                    } else {
                        1f
                    }
                    bassScale.floatValue += (targetScale - bassScale.floatValue) * (dtSec * 12f).coerceIn(0f, 1f)
                }
                lastNanos = now
            }
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        if (visualizerEnabled && visualizerStyle == VisualizerStyle.RADIAL) {
            RadialVisualizerHalo(
                framesFlow = visualizerFramesFlow,
                isPlaying = isPlaying,
                primaryColor = MaterialTheme.colorScheme.primary,
                secondaryColor = MaterialTheme.colorScheme.secondary,
                sensitivity = visualizerSensitivity,
                isScreenOn = isScreenOn,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize(if (visualizerEnabled && visualizerStyle == VisualizerStyle.RADIAL) 0.77f else 0.94f)
                .graphicsLayer {
                    scaleX = bassScale.floatValue
                    scaleY = bassScale.floatValue
                }
                .clip(CircleShape)
                .border(
                    width = 3.dp,
                    brush = Brush.sweepGradient(
                        listOf(
                            MaterialTheme.colorScheme.primary,
                            MaterialTheme.colorScheme.secondary,
                            MaterialTheme.colorScheme.primary,
                        ),
                    ),
                    shape = CircleShape,
                )
                .padding(10.dp),
            contentAlignment = Alignment.Center,
        ) {
            MediaThumbnail(
                item = item,
                cornerRadius = 180.dp,
                showDurationBadge = false,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { rotationZ = angle.floatValue },
            )
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.background)
                    .border(2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f), CircleShape),
            )
        }
    }
}

@Composable
private fun AudioLyricsOverlayLeaf(
    lyricsText: String,
    syncedLyrics: List<com.example.player.SyncedLyricLine>,
    positionStateFlow: StateFlow<PlaybackPositionState>,
    onOpenLyricsEditor: () -> Unit,
) {
    val pos by positionStateFlow.collectAsStateWithLifecycle()
    val activeLyricIdx = if (syncedLyrics.isNotEmpty()) {
        LyricsSyncHelper.activeLineIndex(syncedLyrics, pos.positionMs)
    } else -1

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.94f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxSize(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = if (lyricsText.isBlank() && syncedLyrics.isEmpty()) Arrangement.Center else Arrangement.Top,
        ) {
            when {
                syncedLyrics.isNotEmpty() -> {
                    syncedLyrics.forEachIndexed { idx, line ->
                        val isCurrent = idx == activeLyricIdx
                        Text(
                            text = line.text,
                            fontFamily = NotoNaskhArabicFamily,
                            fontSize = if (isCurrent) 19.sp else 15.sp,
                            lineHeight = if (isCurrent) 29.sp else 24.sp,
                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                            color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 4.dp),
                        )
                    }
                }
                lyricsText.isBlank() -> {
                    Icon(Icons.Rounded.Lyrics, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(34.dp))
                    Spacer(Modifier.height(10.dp))
                    Text("No lyrics added yet", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(onClick = onOpenLyricsEditor) {
                        Icon(Icons.Rounded.EditNote, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Add Lyrics")
                    }
                }
                else -> {
                    Text(
                        text = lyricsText,
                        fontFamily = NotoNaskhArabicFamily,
                        fontSize = 17.sp,
                        lineHeight = 28.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
private fun AudioScrubberLeaf(
    positionStateFlow: StateFlow<PlaybackPositionState>,
    fallbackDurationMs: Long,
    abStartMs: Long?,
    abEndMs: Long?,
    bookmarkPositionsMs: List<Long> = emptyList(),
    labelColor: Color,
    onSeekTo: (Long) -> Unit,
) {
    val positionState by positionStateFlow.collectAsStateWithLifecycle()
    val totalDurationMs = positionState.durationMs.takeIf { it > 0L } ?: fallbackDurationMs.coerceAtLeast(0L)
    com.example.ui.components.VeloSeekBar(
        positionMs = positionState.positionMs.coerceAtLeast(0L),
        durationMs = totalDurationMs,
        bufferedFraction = positionState.bufferedFraction,
        labelColor = labelColor,
        abStartMs = abStartMs,
        abEndMs = abEndMs,
        bookmarkPositionsMs = bookmarkPositionsMs,
        onSeekTo = onSeekTo,
    )
}
