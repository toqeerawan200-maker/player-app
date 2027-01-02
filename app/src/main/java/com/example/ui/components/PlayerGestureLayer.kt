package com.example.ui.components

import android.app.Activity
import android.media.AudioManager
import android.os.SystemClock
import android.provider.Settings
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.systemGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import com.example.data.model.VideoNightModeGesture
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Unified, bulletproof gesture surface for VideoPlayerScreen supporting:
 * 1. Strict system-back-gesture protection: ignores any touch starting inside
 *    WindowInsets.systemGestures OR within 32.dp of the left/right edges.
 * 2. Multi-touch pinch-to-zoom (0.5x..4.0x) and two-finger/zoomed panning.
 * 3. Left safe-zone vertical drag for brightness (real system brightness read + smooth sensitivity).
 * 4. Right safe-zone vertical drag for volume (0%..100% system -> 101%..300% boost with haptic detent).
 * 5. Horizontal drag for seek preview with smooth delta scaling and strict direction locking.
 * 6. Double-tap left/right = ±seek step; double-tap center = play/pause (all configurable).
 * 7. Long-press stillness = temporary hold-speed (1.5x..4x) restoring on release (configurable).
 */
@Composable
fun PlayerGestureLayer(
    isScreenLocked: Boolean,
    activity: Activity?,
    audioManager: AudioManager?,
    maxVolume: Int,
    durationMs: Long,
    positionProvider: () -> Long,
    playbackSpeed: Float,
    longPressSpeed: Float,
    doubleTapSeekSec: Int,
    volumeBoostPercent: Int,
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
    currentZoomScale: Float = 1.0f,
    onToggleControls: () -> Unit,
    onDoubleTapPlayPause: () -> Unit = {},
    onSeekBy: (Long) -> Unit,
    onSeekTo: (Long) -> Unit,
    onSetSpeed: (Float) -> Unit,
    onVolumeBoostChange: (Int) -> Unit,
    onBrightnessHud: (Float) -> Unit,
    onBrightnessCommit: (Float) -> Unit = {},
    onVolumeHud: (percent: Int, normalized: Float) -> Unit,
    onSeekHud: (previewMs: Long, deltaMs: Long) -> Unit,
    onDoubleTapHud: (isForward: Boolean) -> Unit,
    onTripleTapSideHud: (isForward: Boolean) -> Unit = {},
    onTripleTapCenterAspect: () -> Unit = {},
    onCenterSwipeNextPrev: (isNext: Boolean) -> Unit = {},
    onSwipeDownMinimize: () -> Unit = {},
    onTwoFingerSpeedHud: (speed: Float) -> Unit = {},
    onTwoFingerDoubleTapMute: () -> Unit = {},
    onHoldSpeedHud: (activeSpeed: Float) -> Unit,
    onZoomPanDelta: (zoomRatio: Float, panX: Float, panY: Float) -> Unit = { _, _, _ -> },
    onZoomEnded: () -> Unit = {},
    nightModeEnabled: Boolean = false,
    nightModeIntensity: Float = 0.45f,
    nightModeGesture: VideoNightModeGesture = VideoNightModeGesture.RIGHT_EDGE_SWIPE,
    onNightModeHud: (enabled: Boolean, intensity: Float) -> Unit = { _, _ -> },
    onNightModeCommit: (enabled: Boolean, intensity: Float) -> Unit = { _, _ -> },
    onGestureEnded: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val ioScope = rememberCoroutineScope()
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val systemGesturesInsets = WindowInsets.systemGestures
    val minEdgeMarginPx = with(density) { 32.dp.toPx() }
    val leftEdgeExclusionPx = max(
        systemGesturesInsets.getLeft(density, layoutDirection).toFloat(),
        minEdgeMarginPx,
    )
    val rightEdgeExclusionPx = max(
        systemGesturesInsets.getRight(density, layoutDirection).toFloat(),
        minEdgeMarginPx,
    )

    val currentDuration by rememberUpdatedState(durationMs)
    val currentPositionProvider by rememberUpdatedState(positionProvider)
    val currentSpeed by rememberUpdatedState(playbackSpeed)
    val currentLongPressSpeed by rememberUpdatedState(longPressSpeed)
    val currentDoubleTapSec by rememberUpdatedState(doubleTapSeekSec)
    val currentBoostPct by rememberUpdatedState(volumeBoostPercent)
    val brEnabled by rememberUpdatedState(brightnessGestureEnabled)
    val volEnabled by rememberUpdatedState(volumeGestureEnabled)
    val seekEnabled by rememberUpdatedState(seekGestureEnabled)
    val zoomEnabled by rememberUpdatedState(pinchZoomEnabled)
    val centerPpEnabled by rememberUpdatedState(doubleTapCenterPlayPauseEnabled)
    val dtSeekEnabled by rememberUpdatedState(doubleTapSeekEnabled)
    val lpSpeedEnabled by rememberUpdatedState(longPressSpeedEnabled)
    val csEnabled by rememberUpdatedState(centerSwipeEnabled)
    val ttEnabled by rememberUpdatedState(tripleTapEnabled)
    val tfSpeedEnabled by rememberUpdatedState(twoFingerSpeedEnabled)
    val tfMuteEnabled by rememberUpdatedState(twoFingerMuteEnabled)
    val sdMinimizeEnabled by rememberUpdatedState(swipeDownMinimizeEnabled)
    val sensitivity by rememberUpdatedState(gestureSensitivity.coerceIn(0.5f, 2.0f))
    val zoomScaleState by rememberUpdatedState(currentZoomScale)
    val leftExclusionState by rememberUpdatedState(leftEdgeExclusionPx)
    val rightExclusionState by rememberUpdatedState(rightEdgeExclusionPx)

    val cbToggleControls by rememberUpdatedState(onToggleControls)
    val cbDoubleTapPlayPause by rememberUpdatedState(onDoubleTapPlayPause)
    val cbSeekBy by rememberUpdatedState(onSeekBy)
    val cbSeekTo by rememberUpdatedState(onSeekTo)
    val cbSetSpeed by rememberUpdatedState(onSetSpeed)
    val cbBoost by rememberUpdatedState(onVolumeBoostChange)
    val cbBrightnessHud by rememberUpdatedState(onBrightnessHud)
    val cbBrightnessCommit by rememberUpdatedState(onBrightnessCommit)
    val cbVolumeHud by rememberUpdatedState(onVolumeHud)
    val cbSeekHud by rememberUpdatedState(onSeekHud)
    val cbDoubleTapHud by rememberUpdatedState(onDoubleTapHud)
    val cbTripleTapSideHud by rememberUpdatedState(onTripleTapSideHud)
    val cbTripleTapCenterAspect by rememberUpdatedState(onTripleTapCenterAspect)
    val cbCenterSwipeNextPrev by rememberUpdatedState(onCenterSwipeNextPrev)
    val cbSwipeDownMinimize by rememberUpdatedState(onSwipeDownMinimize)
    val cbTwoFingerSpeedHud by rememberUpdatedState(onTwoFingerSpeedHud)
    val cbTwoFingerDoubleTapMute by rememberUpdatedState(onTwoFingerDoubleTapMute)
    val cbHoldSpeedHud by rememberUpdatedState(onHoldSpeedHud)
    val cbZoomPanDelta by rememberUpdatedState(onZoomPanDelta)
    val cbZoomEnded by rememberUpdatedState(onZoomEnded)
    val nmEnabled by rememberUpdatedState(nightModeEnabled)
    val nmIntensity by rememberUpdatedState(nightModeIntensity)
    val nmGesture by rememberUpdatedState(nightModeGesture)
    val cbNightModeHud by rememberUpdatedState(onNightModeHud)
    val cbNightModeCommit by rememberUpdatedState(onNightModeCommit)
    val cbEnded by rememberUpdatedState(onGestureEnded)

    val lastActiveHold = remember { booleanArrayOf(false) }
    val savedSpeedBeforeHold = remember { floatArrayOf(1.0f) }

    DisposableEffect(Unit) {
        onDispose {
            if (lastActiveHold[0]) {
                lastActiveHold[0] = false
                cbSetSpeed(savedSpeedBeforeHold[0])
                cbEnded()
            }
        }
    }

    Box(
        modifier = modifier.pointerInput(isScreenLocked) {
            var lastTapTimeMs = 0L
            var lastTapX = 0f
            var consecutiveTapCount = 0
            var lastMultiTapMs = 0L
            val doubleTapSlopPx = viewConfiguration.touchSlop * 6f
            val touchSlopPx = viewConfiguration.touchSlop.coerceAtLeast(16f)
            val stillnessMaxPx = (touchSlopPx * 0.55f).coerceAtLeast(8f)
            val holdPressDelayMs = maxOf(viewConfiguration.longPressTimeoutMillis, 650L)
            val doubleTapTimeoutMs = viewConfiguration.doubleTapTimeoutMillis
            val safeMaxVol = maxVolume.coerceAtLeast(1)

            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val downTime = SystemClock.uptimeMillis()
                val startX = down.position.x
                val startY = down.position.y
                val widthPx = size.width.coerceAtLeast(1).toFloat()
                val heightPx = size.height.coerceAtLeast(1).toFloat()

                // Never claim touches starting inside the OS system gesture inset or 32.dp edge strip
                val leftEdge = leftExclusionState.coerceAtMost(widthPx * 0.25f)
                val rightEdge = rightExclusionState.coerceAtMost(widthPx * 0.25f)
                if (startX < leftEdge || startX > (widthPx - rightEdge)) {
                    return@awaitEachGesture
                }
                val safeMidX = (leftEdge + (widthPx - rightEdge)) * 0.5f

                if (isScreenLocked) {
                    var moved = false
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        if (abs(change.position.x - startX) > touchSlopPx ||
                            abs(change.position.y - startY) > touchSlopPx
                        ) {
                            moved = true
                        }
                    }
                    if (!moved) cbToggleControls()
                    return@awaitEachGesture
                }

                var mode = InternalGestureMode.UNDECIDED
                var lastBrightness = readCurrentBrightness(activity)
                var lastCombinedVol = readCurrentCombinedVolume(audioManager, safeMaxVol, currentBoostPct)
                var lastDetentBucket = (lastCombinedVol / 100f).toInt()
                var lastNightIntensity = if (nmEnabled) nmIntensity.coerceIn(0f, 1f) else 0f
                var lastNightEnabled = nmEnabled && lastNightIntensity > 0.01f
                val startSeekPos = currentPositionProvider()
                var seekDeltaMs = 0L
                var seekPreviewMs = startSeekPos
                var lastVolumeDispatchMs = 0L
                var maxDriftPx = 0f
                var lastDx = 0f
                var lastDy = 0f

                var speedBeforeHold = currentSpeed.coerceIn(0.25f, 4.0f)
                var activeHoldSpeed = currentLongPressSpeed
                var holdStartX = startX
                var lastStepIndex = HoldSpeedSteps.indexOfFirst { abs(it - activeHoldSpeed) < 0.08f }.coerceAtLeast(1)

                // Strict touch-slop + direction locking: diagonal or short swipes remain UNDECIDED
                fun classifyLockedDrag(dx: Float, dy: Float): InternalGestureMode {
                    val adx = abs(dx)
                    val ady = abs(dy)
                    return when {
                        adx > touchSlopPx && adx > ady * 1.4f -> {
                            if (zoomScaleState > 1.04f && zoomEnabled) InternalGestureMode.PAN
                            else if (seekEnabled) InternalGestureMode.SEEK
                            else InternalGestureMode.UNDECIDED
                        }
                        ady > touchSlopPx && ady > adx * 1.4f -> {
                            val safeW = (widthPx - leftEdge - rightEdge).coerceAtLeast(1f)
                            val relX = ((startX - leftEdge) / safeW).coerceIn(0f, 1f)
                            when {
                                nmGesture == VideoNightModeGesture.RIGHT_EDGE_SWIPE && relX >= 0.80f -> InternalGestureMode.NIGHT_MODE
                                nmGesture == VideoNightModeGesture.LEFT_EDGE_SWIPE && relX <= 0.20f -> InternalGestureMode.NIGHT_MODE
                                relX in 0.42f..0.58f -> {
                                    if (csEnabled || sdMinimizeEnabled) InternalGestureMode.CENTER_SWIPE
                                    else InternalGestureMode.UNDECIDED
                                }
                                startX < safeMidX -> if (brEnabled) InternalGestureMode.BRIGHTNESS else InternalGestureMode.UNDECIDED
                                else -> if (volEnabled) InternalGestureMode.VOLUME else InternalGestureMode.UNDECIDED
                            }
                        }
                        else -> InternalGestureMode.UNDECIDED
                    }
                }

                try {
                    val eventBeforeTimeout = withTimeoutOrNull(holdPressDelayMs) {
                        while (true) {
                            val event = awaitPointerEvent()
                            // Multi-touch enters PINCH_ZOOM cleanly when enabled
                            if (event.changes.count { it.pressed } >= 2) {
                                if (zoomEnabled || tfSpeedEnabled || tfMuteEnabled) {
                                    mode = InternalGestureMode.PINCH_ZOOM
                                    event.changes.forEach { it.consume() }
                                }
                                return@withTimeoutOrNull null
                            }
                            val change = event.changes.firstOrNull { it.id == down.id } ?: return@withTimeoutOrNull null
                            if (!change.pressed) return@withTimeoutOrNull change

                            val dx = change.position.x - startX
                            val dy = change.position.y - startY
                            lastDx = dx
                            lastDy = dy
                            val drift = hypot(dx, dy)
                            if (drift > maxDriftPx) maxDriftPx = drift

                            val candidate = classifyLockedDrag(dx, dy)
                            if (candidate != InternalGestureMode.UNDECIDED) {
                                mode = candidate
                                change.consume()
                                return@withTimeoutOrNull change
                            }
                        }
                        @Suppress("UNREACHABLE_CODE")
                        null
                    }

                    // Multi-touch pinch-to-zoom, pan, two-finger vertical speed swipe, OR 1x/2x two-finger tap
                    if (mode == InternalGestureMode.PINCH_ZOOM) {
                        val multiDownMs = SystemClock.uptimeMillis()
                        var totalZoomDelta = 0f
                        var totalPanDelta = 0f
                        var accumDx = 0f
                        var accumDy = 0f
                        var isSpeedDrag = false
                        val startSpeed = currentSpeed.coerceIn(0.25f, 4.0f)
                        var lastEmittedSpeed = startSpeed
                        while (true) {
                            val event = awaitPointerEvent()
                            val pressedCount = event.changes.count { it.pressed }
                            if (pressedCount == 0) break
                            if (pressedCount >= 2) {
                                val zoom = event.calculateZoom()
                                val pan = event.calculatePan()
                                val safeZ = if (zoom.isFinite()) zoom else 1f
                                val safePx = if (pan.x.isFinite()) pan.x else 0f
                                val safePy = if (pan.y.isFinite()) pan.y else 0f
                                val zDiff = abs(safeZ - 1f)
                                val pDiff = hypot(safePx, safePy)
                                totalZoomDelta += zDiff
                                totalPanDelta += pDiff
                                accumDx += safePx
                                accumDy += safePy

                                if (!isSpeedDrag && tfSpeedEnabled && totalZoomDelta < 0.06f &&
                                    abs(accumDy) > touchSlopPx * 1.4f && abs(accumDy) > abs(accumDx) * 1.7f
                                ) {
                                    isSpeedDrag = true
                                }

                                if (isSpeedDrag) {
                                    val stepPx = (heightPx * 0.065f).coerceIn(36f, 68f)
                                    val deltaSteps = (-accumDy / stepPx).takeIf { it.isFinite() }?.roundToInt() ?: 0
                                    val rawSpeed = (startSpeed + deltaSteps * 0.25f).coerceIn(0.25f, 4.0f)
                                    val quantized = ((rawSpeed * 4f).roundToInt() / 4f).coerceIn(0.25f, 4.0f)
                                    if (abs(quantized - lastEmittedSpeed) >= 0.01f) {
                                        lastEmittedSpeed = quantized
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        cbSetSpeed(quantized)
                                        cbTwoFingerSpeedHud(quantized)
                                    }
                                } else if (zoomEnabled && (zDiff > 0.004f || abs(safePx) > 0.5f || abs(safePy) > 0.5f)) {
                                    cbZoomPanDelta(safeZ, safePx, safePy)
                                }
                                event.changes.forEach { it.consume() }
                            } else {
                                event.changes.forEach { it.consume() }
                            }
                        }
                        val nowMulti = SystemClock.uptimeMillis()
                        val elapsedMultiMs = nowMulti - multiDownMs
                        if (elapsedMultiMs <= 260L && totalZoomDelta < 0.06f && totalPanDelta < touchSlopPx * 1.5f) {
                            val isTwoFingerDouble = tfMuteEnabled && (nowMulti - lastMultiTapMs) <= (doubleTapTimeoutMs + 160L)
                            if (isTwoFingerDouble) {
                                lastMultiTapMs = 0L
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                cbTwoFingerDoubleTapMute()
                            } else {
                                lastMultiTapMs = nowMulti
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                cbDoubleTapPlayPause()
                            }
                        } else if (!isSpeedDrag) {
                            cbZoomEnded()
                        } else {
                            cbEnded()
                        }
                        return@awaitEachGesture
                    }

                    // Single tap, double tap, or triple tap (Left/Right: seek 1x / 3x; Center: play-pause / cycle aspect)
                    if (eventBeforeTimeout != null && !eventBeforeTimeout.pressed && mode == InternalGestureMode.UNDECIDED) {
                        if (maxDriftPx > touchSlopPx) {
                            return@awaitEachGesture
                        }
                        val now = SystemClock.uptimeMillis()
                        val withinChain = (now - lastTapTimeMs) <= doubleTapTimeoutMs &&
                            abs(startX - lastTapX) <= doubleTapSlopPx
                        if ((now - downTime) <= holdPressDelayMs) {
                            consecutiveTapCount = if (withinChain) (consecutiveTapCount + 1).coerceAtMost(3) else 1
                            lastTapTimeMs = now
                            lastTapX = startX
                            val safeWidth = (widthPx - leftEdge - rightEdge).coerceAtLeast(1f)
                            val relX = ((startX - leftEdge) / safeWidth).coerceIn(0f, 1f)
                            val isCenter = relX in 0.35f..0.65f
                            val isFwd = relX >= 0.5f

                            when (consecutiveTapCount) {
                                1 -> cbToggleControls()
                                2 -> {
                                    if (centerPpEnabled && isCenter) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        cbDoubleTapPlayPause()
                                    } else if (dtSeekEnabled) {
                                        val stepMs = currentDoubleTapSec * 1000L
                                        cbSeekBy(if (isFwd) stepMs else -stepMs)
                                        cbDoubleTapHud(isFwd)
                                    } else {
                                        cbToggleControls()
                                    }
                                }
                                3 -> {
                                    lastTapTimeMs = 0L
                                    consecutiveTapCount = 0
                                    if (ttEnabled) {
                                        if (isCenter) {
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            cbTripleTapCenterAspect()
                                        } else {
                                            val extraMs = currentDoubleTapSec * 2000L
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            cbSeekBy(if (isFwd) extraMs else -extraMs)
                                            cbTripleTapSideHud(isFwd)
                                        }
                                    } else {
                                        cbToggleControls()
                                    }
                                }
                            }
                        } else {
                            cbToggleControls()
                        }
                        return@awaitEachGesture
                    }

                    if (eventBeforeTimeout == null && currentEvent.changes.none { it.id == down.id && it.pressed }) {
                        return@awaitEachGesture
                    }
                    if (currentEvent.changes.count { it.pressed } >= 2) {
                        return@awaitEachGesture
                    }

                    if (mode == InternalGestureMode.UNDECIDED) {
                        if (maxDriftPx > stillnessMaxPx) {
                            mode = classifyLockedDrag(lastDx, lastDy)
                            if (mode == InternalGestureMode.UNDECIDED) {
                                return@awaitEachGesture
                            }
                        } else if (lpSpeedEnabled) {
                            mode = InternalGestureMode.HOLD_SPEED
                            speedBeforeHold = currentSpeed.coerceIn(0.25f, 4.0f)
                            savedSpeedBeforeHold[0] = speedBeforeHold
                            lastActiveHold[0] = true
                            activeHoldSpeed = HoldSpeedSteps.minByOrNull { abs(it - currentLongPressSpeed) } ?: 2.0f
                            lastStepIndex = HoldSpeedSteps.indexOf(activeHoldSpeed).coerceAtLeast(1)
                            holdStartX = startX
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            cbSetSpeed(activeHoldSpeed)
                            cbHoldSpeedHud(activeHoldSpeed)
                        } else {
                            return@awaitEachGesture
                        }
                    }

                    // Active tracking loop
                    while (true) {
                        val event = awaitPointerEvent()
                        if (event.changes.count { it.pressed } >= 2) {
                            if (zoomEnabled) {
                                if (lastActiveHold[0]) {
                                    lastActiveHold[0] = false
                                    cbSetSpeed(speedBeforeHold)
                                }
                                mode = InternalGestureMode.PINCH_ZOOM
                                while (true) {
                                    val zEvent = awaitPointerEvent()
                                    val pc = zEvent.changes.count { it.pressed }
                                    if (pc == 0) break
                                    if (pc >= 2) {
                                        val z = zEvent.calculateZoom()
                                        val p = zEvent.calculatePan()
                                        if (abs(z - 1f) > 0.004f || abs(p.x) > 0.5f || abs(p.y) > 0.5f) {
                                            cbZoomPanDelta(z, p.x, p.y)
                                        }
                                    }
                                    zEvent.changes.forEach { it.consume() }
                                }
                                cbZoomEnded()
                            }
                            break
                        }
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            change.consume()
                            break
                        }
                        val delta = change.positionChange()
                        val totalDx = change.position.x - startX
                        val totalDy = change.position.y - startY
                        change.consume()

                        when (mode) {
                            InternalGestureMode.HOLD_SPEED -> {
                                if (abs(totalDy) > touchSlopPx * 1.4f && abs(totalDy) > abs(totalDx) * 1.4f) {
                                    lastActiveHold[0] = false
                                    cbSetSpeed(speedBeforeHold)
                                    mode = if (startX < safeMidX) {
                                        if (brEnabled) InternalGestureMode.BRIGHTNESS else InternalGestureMode.UNDECIDED
                                    } else {
                                        if (volEnabled) InternalGestureMode.VOLUME else InternalGestureMode.UNDECIDED
                                    }
                                    continue
                                }
                                val offsetX = if (change.position.x.isFinite()) change.position.x - holdStartX else 0f
                                val stepWidth = (widthPx * 0.065f).coerceIn(32f, 58f)
                                val baseIndex = HoldSpeedSteps.indexOfFirst { abs(it - currentLongPressSpeed) < 0.08f }.coerceAtLeast(1)
                                val deltaSteps = (offsetX / stepWidth).takeIf { it.isFinite() }?.toInt() ?: 0
                                val targetIndex = (baseIndex + deltaSteps).coerceIn(0, HoldSpeedSteps.lastIndex)
                                if (targetIndex != lastStepIndex) {
                                    lastStepIndex = targetIndex
                                    activeHoldSpeed = HoldSpeedSteps[targetIndex]
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    cbSetSpeed(activeHoldSpeed)
                                    cbHoldSpeedHud(activeHoldSpeed)
                                }
                            }
                            InternalGestureMode.BRIGHTNESS -> {
                                val prevBr = lastBrightness
                                val safeDenom = (heightPx * 0.72f).coerceAtLeast(1f)
                                val dy = if (delta.y.isFinite()) delta.y else 0f
                                val brDelta = (-dy / safeDenom) * sensitivity
                                lastBrightness = (lastBrightness + (if (brDelta.isFinite()) brDelta else 0f)).coerceIn(0.02f, 1.0f)
                                if ((lastBrightness <= 0.021f && prevBr > 0.021f) || (lastBrightness >= 0.999f && prevBr < 0.999f)) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                applyWindowBrightness(activity, lastBrightness)
                                cbBrightnessHud(lastBrightness)
                            }
                            InternalGestureMode.VOLUME -> {
                                val prevVolPct = lastCombinedVol.takeIf { it.isFinite() }?.roundToInt()?.coerceIn(0, 300) ?: 100
                                // Smooth scaling: slightly finer precision below 100% and snappy boost above 100%
                                val scaleFactor = if (lastCombinedVol < 100f) 240f else 310f
                                val safeDenom = (heightPx * 0.70f).coerceAtLeast(1f)
                                val dy = if (delta.y.isFinite()) delta.y else 0f
                                val volDelta = (-dy / safeDenom) * scaleFactor * sensitivity
                                lastCombinedVol = (lastCombinedVol + (if (volDelta.isFinite()) volDelta else 0f)).coerceIn(0f, 300f)
                                val pct = lastCombinedVol.takeIf { it.isFinite() }?.roundToInt()?.coerceIn(0, 300) ?: 100

                                // Tactile haptic tick at 0%, 100%, 200%, and 300%
                                val bucket = pct / 100
                                val hitEdge = (pct == 0 && prevVolPct > 0) || (pct == 300 && prevVolPct < 300)
                                if (hitEdge || (bucket != lastDetentBucket && (bucket == 1 || bucket == 2))) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                lastDetentBucket = bucket

                                val nowMs = SystemClock.uptimeMillis()
                                if (nowMs - lastVolumeDispatchMs >= 36L) {
                                    lastVolumeDispatchMs = nowMs
                                    ioScope.launch(Dispatchers.IO) {
                                        applySystemVolumeSafe(audioManager, safeMaxVol, pct)
                                    }
                                    cbBoost(if (pct > 100) pct else 100)
                                }
                                cbVolumeHud(pct, (pct / 300f).coerceIn(0f, 1f))
                            }
                            InternalGestureMode.SEEK -> {
                                val safeW = widthPx.coerceAtLeast(1f)
                                val dx = if (delta.x.isFinite()) delta.x else 0f
                                val msDelta = (dx / safeW * 120_000f * sensitivity).takeIf { it.isFinite() }?.toLong() ?: 0L
                                seekDeltaMs += msDelta
                                val dur = currentDuration.coerceAtLeast(1L)
                                seekPreviewMs = (startSeekPos + seekDeltaMs).coerceIn(0L, dur)
                                cbSeekHud(seekPreviewMs, seekDeltaMs)
                            }
                            InternalGestureMode.PAN -> {
                                cbZoomPanDelta(1f, if (delta.x.isFinite()) delta.x else 0f, if (delta.y.isFinite()) delta.y else 0f)
                            }
                            InternalGestureMode.NIGHT_MODE -> {
                                val prevInt = lastNightIntensity
                                val safeDenom = (heightPx * 0.65f).coerceAtLeast(1f)
                                val dy = if (delta.y.isFinite()) delta.y else 0f
                                // Swipe down increases warm night mode intensity; swipe up reduces it
                                val nmDelta = (dy / safeDenom) * sensitivity
                                lastNightIntensity = (lastNightIntensity + (if (nmDelta.isFinite()) nmDelta else 0f)).coerceIn(0f, 1f)
                                lastNightEnabled = lastNightIntensity > 0.01f
                                if ((lastNightIntensity <= 0.01f && prevInt > 0.01f) || (lastNightIntensity >= 0.99f && prevInt < 0.99f)) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                cbNightModeHud(lastNightEnabled, lastNightIntensity)
                            }
                            InternalGestureMode.CENTER_SWIPE -> {
                                lastDy = totalDy
                            }
                            InternalGestureMode.PINCH_ZOOM, InternalGestureMode.UNDECIDED -> Unit
                        }
                    }

                    // Commit final values on finger release
                    when (mode) {
                        InternalGestureMode.BRIGHTNESS -> cbBrightnessCommit(lastBrightness)
                        InternalGestureMode.NIGHT_MODE -> cbNightModeCommit(lastNightEnabled, lastNightIntensity)
                        InternalGestureMode.VOLUME -> {
                            val finalPct = lastCombinedVol.takeIf { it.isFinite() }?.roundToInt()?.coerceIn(0, 300) ?: 100
                            ioScope.launch(Dispatchers.IO) {
                                applySystemVolumeSafe(audioManager, safeMaxVol, finalPct)
                            }
                            cbBoost(if (finalPct > 100) finalPct else 100)
                        }
                        InternalGestureMode.SEEK -> cbSeekTo(seekPreviewMs)
                        InternalGestureMode.CENTER_SWIPE -> {
                            val threshold = ((heightPx * 0.10f) / sensitivity).coerceIn(48f, 160f)
                            if (abs(lastDy) >= threshold && lastDy.isFinite()) {
                                if (lastDy > 0f && sdMinimizeEnabled) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    cbSwipeDownMinimize()
                                } else if (csEnabled) {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    cbCenterSwipeNextPrev(lastDy < 0f)
                                }
                            }
                        }
                        else -> Unit
                    }
                } finally {
                    if (lastActiveHold[0] || mode == InternalGestureMode.HOLD_SPEED) {
                        lastActiveHold[0] = false
                        cbSetSpeed(speedBeforeHold)
                    }
                    if (mode != InternalGestureMode.UNDECIDED) {
                        cbEnded()
                    }
                }
            }
        },
    )
}

private enum class InternalGestureMode {
    UNDECIDED,
    HOLD_SPEED,
    BRIGHTNESS,
    VOLUME,
    NIGHT_MODE,
    SEEK,
    CENTER_SWIPE,
    PINCH_ZOOM,
    PAN,
}

private fun readCurrentBrightness(activity: Activity?): Float {
    val lp = runCatching { activity?.window?.attributes }.getOrNull()
    if (lp != null && lp.screenBrightness in 0.01f..1f) return lp.screenBrightness
    // Read actual system brightness when window override is unset (-1f)
    val sysBr = runCatching {
        activity?.contentResolver?.let { cr ->
            Settings.System.getInt(cr, Settings.System.SCREEN_BRIGHTNESS)
        }
    }.getOrNull()
    return if (sysBr != null) (sysBr / 255f).coerceIn(0.02f, 1.0f) else 0.5f
}

private fun applyWindowBrightness(activity: Activity?, brightness: Float) {
    runCatching {
        activity?.window?.let { win ->
            val attrs = win.attributes
            attrs.screenBrightness = brightness.coerceIn(0.02f, 1.0f)
            win.attributes = attrs
        }
    }
}

private fun readCurrentCombinedVolume(
    audioManager: AudioManager?,
    maxVolume: Int,
    boostPct: Int,
): Float {
    val cur = runCatching { audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: (maxVolume / 2) }.getOrDefault(maxVolume / 2)
    val sysPct = (cur.toFloat() / maxVolume.coerceAtLeast(1).toFloat()) * 100f
    return if (boostPct > 100 && sysPct >= 99f) boostPct.toFloat().coerceIn(100f, 300f) else sysPct.coerceIn(0f, 100f)
}

private fun applySystemVolumeSafe(
    audioManager: AudioManager?,
    maxVolume: Int,
    pct: Int,
) {
    val mgr = audioManager ?: return
    runCatching {
        val clamped = pct.coerceIn(0, 300)
        if (clamped <= 100) {
            val safeMax = maxVolume.coerceAtLeast(1)
            val raw = (clamped / 100f) * safeMax
            val sysTarget = if (raw.isFinite()) raw.roundToInt().coerceIn(0, safeMax) else 0
            mgr.setStreamVolume(AudioManager.STREAM_MUSIC, sysTarget, 0)
        } else {
            mgr.setStreamVolume(AudioManager.STREAM_MUSIC, maxVolume.coerceAtLeast(1), 0)
        }
    }
}
