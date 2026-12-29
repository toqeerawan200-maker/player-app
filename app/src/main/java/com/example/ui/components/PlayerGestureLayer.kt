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
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Unified, bulletproof gesture surface for VideoPlayerScreen supporting:
 * 1. Multi-touch pinch-to-zoom (0.5x..4.0x) and two-finger/zoomed panning.
 * 2. Left-edge vertical drag for brightness (reads real system brightness when unset, smooth sensitivity).
 * 3. Right-edge vertical drag for volume (0%..100% system -> 101%..300% boost with haptic detent at 100%/200%).
 * 4. Horizontal drag for seek preview with smooth delta scaling.
 * 5. Double-tap left/right = ±seek step; double-tap center = play/pause (configurable).
 * 6. Long-press stillness = temporary hold-speed (2x..4x) that cleanly restores on release or vertical swipe.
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
    onHoldSpeedHud: (activeSpeed: Float) -> Unit,
    onZoomPanDelta: (zoomRatio: Float, panX: Float, panY: Float) -> Unit = { _, _, _ -> },
    onZoomEnded: () -> Unit = {},
    onGestureEnded: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val ioScope = rememberCoroutineScope()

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
    val sensitivity by rememberUpdatedState(gestureSensitivity.coerceIn(0.5f, 2.0f))
    val zoomScaleState by rememberUpdatedState(currentZoomScale)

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
    val cbHoldSpeedHud by rememberUpdatedState(onHoldSpeedHud)
    val cbZoomPanDelta by rememberUpdatedState(onZoomPanDelta)
    val cbZoomEnded by rememberUpdatedState(onZoomEnded)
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
            val doubleTapSlopPx = viewConfiguration.touchSlop * 6f
            val baseDragSlopPx = viewConfiguration.touchSlop
            val dragTriggerPx = (baseDragSlopPx * 0.65f).coerceAtLeast(10f)
            val stillnessMaxPx = (baseDragSlopPx * 0.50f).coerceAtLeast(8f)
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

                if (isScreenLocked) {
                    var moved = false
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        if (abs(change.position.x - startX) > baseDragSlopPx ||
                            abs(change.position.y - startY) > baseDragSlopPx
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

                fun classifyDrag(dx: Float, dy: Float): InternalGestureMode {
                    return if (abs(dx) > abs(dy) * 1.25f) {
                        if (zoomScaleState > 1.04f && zoomEnabled) InternalGestureMode.PAN
                        else if (seekEnabled) InternalGestureMode.SEEK
                        else InternalGestureMode.UNDECIDED
                    } else if (startX < widthPx / 2f) {
                        if (brEnabled) InternalGestureMode.BRIGHTNESS else InternalGestureMode.UNDECIDED
                    } else {
                        if (volEnabled) InternalGestureMode.VOLUME else InternalGestureMode.UNDECIDED
                    }
                }

                try {
                    val eventBeforeTimeout = withTimeoutOrNull(holdPressDelayMs) {
                        while (true) {
                            val event = awaitPointerEvent()
                            // Multi-touch enters PINCH_ZOOM cleanly when enabled
                            if (event.changes.count { it.pressed } >= 2) {
                                if (zoomEnabled) {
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

                            if (abs(dx) > dragTriggerPx || abs(dy) > dragTriggerPx) {
                                mode = classifyDrag(dx, dy)
                                change.consume()
                                return@withTimeoutOrNull change
                            }
                        }
                        @Suppress("UNREACHABLE_CODE")
                        null
                    }

                    // Multi-touch pinch-to-zoom & pan loop
                    if (mode == InternalGestureMode.PINCH_ZOOM) {
                        while (true) {
                            val event = awaitPointerEvent()
                            val pressedCount = event.changes.count { it.pressed }
                            if (pressedCount == 0) break
                            if (pressedCount >= 2) {
                                val zoom = event.calculateZoom()
                                val pan = event.calculatePan()
                                // Ignore tiny jitter
                                if (abs(zoom - 1f) > 0.004f || abs(pan.x) > 0.5f || abs(pan.y) > 0.5f) {
                                    cbZoomPanDelta(zoom, pan.x, pan.y)
                                }
                                event.changes.forEach { it.consume() }
                            } else {
                                event.changes.forEach { it.consume() }
                            }
                        }
                        cbZoomEnded()
                        return@awaitEachGesture
                    }

                    // Single tap or double tap (Left seek / Center play-pause / Right seek)
                    if (eventBeforeTimeout != null && !eventBeforeTimeout.pressed && mode == InternalGestureMode.UNDECIDED) {
                        val now = SystemClock.uptimeMillis()
                        val isDoubleTap = (now - lastTapTimeMs) <= doubleTapTimeoutMs &&
                            abs(startX - lastTapX) <= doubleTapSlopPx
                        if (isDoubleTap && (now - downTime) <= holdPressDelayMs) {
                            lastTapTimeMs = 0L
                            val relX = startX / widthPx
                            if (centerPpEnabled && relX in 0.35f..0.65f) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                cbDoubleTapPlayPause()
                            } else {
                                val stepMs = currentDoubleTapSec * 1000L
                                val isFwd = relX >= 0.5f
                                cbSeekBy(if (isFwd) stepMs else -stepMs)
                                cbDoubleTapHud(isFwd)
                            }
                        } else {
                            lastTapTimeMs = now
                            lastTapX = startX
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
                            mode = classifyDrag(lastDx, lastDy)
                        } else {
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
                                if (abs(totalDy) > baseDragSlopPx * 1.4f && abs(totalDy) > abs(totalDx) * 1.3f) {
                                    lastActiveHold[0] = false
                                    cbSetSpeed(speedBeforeHold)
                                    mode = if (startX < widthPx / 2f) {
                                        if (brEnabled) InternalGestureMode.BRIGHTNESS else InternalGestureMode.UNDECIDED
                                    } else {
                                        if (volEnabled) InternalGestureMode.VOLUME else InternalGestureMode.UNDECIDED
                                    }
                                    continue
                                }
                                val offsetX = change.position.x - holdStartX
                                val stepWidth = (widthPx * 0.065f).coerceIn(32f, 58f)
                                val baseIndex = HoldSpeedSteps.indexOfFirst { abs(it - currentLongPressSpeed) < 0.08f }.coerceAtLeast(1)
                                val deltaSteps = (offsetX / stepWidth).toInt()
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
                                val brDelta = (-delta.y / (heightPx * 0.72f)) * sensitivity
                                lastBrightness = (lastBrightness + brDelta).coerceIn(0.02f, 1.0f)
                                applyWindowBrightness(activity, lastBrightness)
                                cbBrightnessHud(lastBrightness)
                            }
                            InternalGestureMode.VOLUME -> {
                                // Smooth scaling: slightly finer precision below 100% and snappy boost above 100%
                                val scaleFactor = if (lastCombinedVol < 100f) 240f else 310f
                                val volDelta = (-delta.y / (heightPx * 0.70f)) * scaleFactor * sensitivity
                                lastCombinedVol = (lastCombinedVol + volDelta).coerceIn(0f, 300f)
                                val pct = lastCombinedVol.roundToInt()

                                // Tactile haptic detent at 100% (entering turbo boost) and 200%
                                val bucket = pct / 100
                                if (bucket != lastDetentBucket && (bucket == 1 || bucket == 2)) {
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
                                val msDelta = (delta.x / widthPx * 120_000f * sensitivity).toLong()
                                seekDeltaMs += msDelta
                                val dur = currentDuration.coerceAtLeast(1L)
                                seekPreviewMs = (startSeekPos + seekDeltaMs).coerceIn(0L, dur)
                                cbSeekHud(seekPreviewMs, seekDeltaMs)
                            }
                            InternalGestureMode.PAN -> {
                                cbZoomPanDelta(1f, delta.x, delta.y)
                            }
                            InternalGestureMode.PINCH_ZOOM, InternalGestureMode.UNDECIDED -> Unit
                        }
                    }

                    // Commit final values on finger release
                    when (mode) {
                        InternalGestureMode.BRIGHTNESS -> cbBrightnessCommit(lastBrightness)
                        InternalGestureMode.VOLUME -> {
                            val finalPct = lastCombinedVol.roundToInt()
                            ioScope.launch(Dispatchers.IO) {
                                applySystemVolumeSafe(audioManager, safeMaxVol, finalPct)
                            }
                            cbBoost(if (finalPct > 100) finalPct else 100)
                        }
                        InternalGestureMode.SEEK -> cbSeekTo(seekPreviewMs)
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
    SEEK,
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
            val sysTarget = ((clamped / 100f) * maxVolume).roundToInt().coerceIn(0, maxVolume)
            mgr.setStreamVolume(AudioManager.STREAM_MUSIC, sysTarget, 0)
        } else {
            mgr.setStreamVolume(AudioManager.STREAM_MUSIC, maxVolume, 0)
        }
    }
}
