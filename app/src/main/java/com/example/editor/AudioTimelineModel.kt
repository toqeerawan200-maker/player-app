package com.example.editor

import androidx.compose.runtime.Immutable
import kotlin.math.abs

/**
 * A single contiguous slice referencing the original audio source [srcStartMs, srcEndMs].
 * All destructive-looking operations (Keep, Cut Middle, Delete Start/End, Reverse, Mute, Fade)
 * operate on this tiny list in O(segments) time so the waveform updates instantly and
 * Undo/Redo stores zero PCM samples in RAM.
 */
@Immutable
data class AudioTimelineSegment(
    val srcStartMs: Long,
    val srcEndMs: Long,
    val reversed: Boolean = false,
    val muted: Boolean = false,
    val fadeInMs: Long = 0L,
    val fadeOutMs: Long = 0L,
) {
    val durationMs: Long
        get() = (srcEndMs - srcStartMs).coerceAtLeast(0L)
}

@Immutable
data class AudioTimelineState(
    val sourceDurationMs: Long,
    val segments: List<AudioTimelineSegment>,
    val volumePercent: Int = 100, // 0..200
    val speed: Float = 1f,        // 0.5..2.0 (pitch locked at 1.0)
    val normalize: Boolean = false,
    val splitTimelineMs: Long? = null, // optional pending split marker exported as 2 files on Save
) {
    val rawDurationMs: Long
        get() = segments.sumOf { it.durationMs }

    val effectiveDurationMs: Long
        get() {
            val safeSpeed = if (speed.isFinite()) speed.coerceIn(0.5f, 2.0f) else 1f
            return (rawDurationMs / safeSpeed).toLong().coerceAtLeast(0L)
        }

    val hasEdits: Boolean
        get() = segments.size != 1 ||
            segments.firstOrNull()?.let {
                it.srcStartMs > 0L ||
                    it.srcEndMs < sourceDurationMs ||
                    it.reversed ||
                    it.muted ||
                    it.fadeInMs > 0L ||
                    it.fadeOutMs > 0L
            } == true ||
            volumePercent != 100 ||
            abs(speed - 1f) >= 0.01f ||
            normalize ||
            splitTimelineMs != null

    companion object {
        fun initial(sourceDurationMs: Long): AudioTimelineState {
            val safe = sourceDurationMs.coerceAtLeast(0L)
            return AudioTimelineState(
                sourceDurationMs = safe,
                segments = if (safe > 0L) listOf(AudioTimelineSegment(0L, safe)) else emptyList(),
            )
        }
    }
}

/**
 * Snapshot stored in Undo/Redo stacks (tiny memory footprint).
 */
@Immutable
data class AudioEditorSnapshot(
    val timeline: AudioTimelineState,
    val selStartMs: Long,
    val selEndMs: Long,
    val playheadMs: Long,
)

/**
 * Position mapping from a raw timeline timestamp (pre-speed) to a source segment & offset.
 */
data class TimelineSourcePoint(
    val segmentIndex: Int,
    val segment: AudioTimelineSegment,
    val timelineSegStartMs: Long,
    val sourcePosMs: Long,
)

object AudioTimelineOps {

    /**
     * Splits segments cleanly at [cutMs] (raw timeline milliseconds, pre-speed).
     * Never drops audio — preserves reversed/muted/fade flags properly across the split.
     */
    private fun splitSegmentsAt(
        segments: List<AudioTimelineSegment>,
        cutMs: Long,
    ): List<AudioTimelineSegment> {
        if (cutMs <= 0L) return segments
        val out = ArrayList<AudioTimelineSegment>(segments.size + 1)
        var cursor = 0L
        for (seg in segments) {
            val dur = seg.durationMs
            val segEnd = cursor + dur
            if (cutMs > cursor && cutMs < segEnd) {
                val leftDur = cutMs - cursor
                val rightDur = segEnd - cutMs
                val leftFadeIn = seg.fadeInMs.coerceAtMost(leftDur)
                val rightFadeOut = seg.fadeOutMs.coerceAtMost(rightDur)
                if (!seg.reversed) {
                    val midSrc = seg.srcStartMs + leftDur
                    out.add(seg.copy(srcEndMs = midSrc, fadeInMs = leftFadeIn, fadeOutMs = 0L))
                    out.add(seg.copy(srcStartMs = midSrc, fadeInMs = 0L, fadeOutMs = rightFadeOut))
                } else {
                    val midSrc = seg.srcEndMs - leftDur
                    out.add(seg.copy(srcStartMs = midSrc, fadeInMs = leftFadeIn, fadeOutMs = 0L))
                    out.add(seg.copy(srcEndMs = midSrc, fadeInMs = 0L, fadeOutMs = rightFadeOut))
                }
            } else {
                out.add(seg)
            }
            cursor = segEnd
        }
        return out
    }

    /**
     * Ensures [startMs] and [endMs] align cleanly on segment boundaries.
     */
    private fun splitAtRange(
        segments: List<AudioTimelineSegment>,
        startMs: Long,
        endMs: Long,
    ): List<AudioTimelineSegment> {
        val afterStart = splitSegmentsAt(segments, startMs)
        return splitSegmentsAt(afterStart, endMs)
    }

    /**
     * Returns only segments within [startMs, endMs] (raw timeline ms).
     */
    fun sliceRange(
        segments: List<AudioTimelineSegment>,
        startMs: Long,
        endMs: Long,
    ): List<AudioTimelineSegment> {
        val total = segments.sumOf { it.durationMs }
        val s = startMs.coerceIn(0L, total)
        val e = endMs.coerceIn(s, total)
        if (e - s < 50L) return emptyList()
        val split = splitAtRange(segments, s, e)
        val result = mutableListOf<AudioTimelineSegment>()
        var cursor = 0L
        for (seg in split) {
            val dur = seg.durationMs
            val segEnd = cursor + dur
            if (cursor >= s && segEnd <= e && dur > 0L) {
                result.add(seg)
            }
            cursor = segEnd
        }
        return result
    }

    fun keepSelection(
        state: AudioTimelineState,
        selStartMs: Long,
        selEndMs: Long,
    ): AudioTimelineState? {
        val kept = sliceRange(state.segments, selStartMs, selEndMs)
        if (kept.isEmpty()) return null
        val newTotal = kept.sumOf { it.durationMs }
        val nextSplit = state.splitTimelineMs?.let { oldSplit ->
            val shifted = oldSplit - selStartMs
            if (shifted in 300L..(newTotal - 300L)) shifted else null
        }
        return state.copy(segments = kept, splitTimelineMs = nextSplit)
    }

    fun cutMiddle(
        state: AudioTimelineState,
        selStartMs: Long,
        selEndMs: Long,
    ): AudioTimelineState? {
        val total = state.rawDurationMs
        val s = selStartMs.coerceIn(0L, total)
        val e = selEndMs.coerceIn(s, total)
        if (e - s < 100L) return null
        if (s <= 50L && e >= total - 50L) return null // Cannot delete the entire track
        val split = splitAtRange(state.segments, s, e)
        val remaining = mutableListOf<AudioTimelineSegment>()
        var cursor = 0L
        for (seg in split) {
            val dur = seg.durationMs
            val segEnd = cursor + dur
            if (segEnd <= s || cursor >= e) {
                remaining.add(seg)
            }
            cursor = segEnd
        }
        if (remaining.isEmpty()) return null
        val newTotal = remaining.sumOf { it.durationMs }
        val nextSplit = state.splitTimelineMs?.let { oldSplit ->
            when {
                oldSplit <= s -> oldSplit
                oldSplit >= e -> oldSplit - (e - s)
                else -> s
            }.takeIf { it in 300L..(newTotal - 300L) }
        }
        return state.copy(segments = remaining, splitTimelineMs = nextSplit)
    }

    fun deleteStart(
        state: AudioTimelineState,
        playheadMs: Long,
    ): AudioTimelineState? {
        val total = state.rawDurationMs
        val cut = playheadMs.coerceIn(0L, total)
        if (cut < 100L || total - cut < 200L) return null
        return keepSelection(state, cut, total)
    }

    fun deleteEnd(
        state: AudioTimelineState,
        playheadMs: Long,
    ): AudioTimelineState? {
        val total = state.rawDurationMs
        val cut = playheadMs.coerceIn(0L, total)
        if (cut < 200L || total - cut < 100L) return null
        return keepSelection(state, 0L, cut)
    }

    fun reverseSelection(
        state: AudioTimelineState,
        selStartMs: Long,
        selEndMs: Long,
    ): AudioTimelineState? {
        val total = state.rawDurationMs
        val s = selStartMs.coerceIn(0L, total)
        val e = selEndMs.coerceIn(s, total)
        if (e - s < 100L) return null
        val split = splitAtRange(state.segments, s, e)
        val before = mutableListOf<AudioTimelineSegment>()
        val middle = mutableListOf<AudioTimelineSegment>()
        val after = mutableListOf<AudioTimelineSegment>()
        var cursor = 0L
        for (seg in split) {
            val dur = seg.durationMs
            val segEnd = cursor + dur
            when {
                segEnd <= s -> before.add(seg)
                cursor >= e -> after.add(seg)
                else -> middle.add(
                    seg.copy(
                        reversed = !seg.reversed,
                        fadeInMs = seg.fadeOutMs,
                        fadeOutMs = seg.fadeInMs,
                    ),
                )
            }
            cursor = segEnd
        }
        if (middle.isEmpty()) return null
        return state.copy(segments = before + middle.asReversed() + after)
    }

    fun toggleMuteSelection(
        state: AudioTimelineState,
        selStartMs: Long,
        selEndMs: Long,
    ): Pair<AudioTimelineState, Boolean>? {
        val total = state.rawDurationMs
        val s = selStartMs.coerceIn(0L, total)
        val e = selEndMs.coerceIn(s, total)
        if (e - s < 100L) return null
        val split = splitAtRange(state.segments, s, e)
        val inside = mutableListOf<AudioTimelineSegment>()
        var cursor = 0L
        for (seg in split) {
            val segEnd = cursor + seg.durationMs
            if (cursor >= s && segEnd <= e) inside.add(seg)
            cursor = segEnd
        }
        if (inside.isEmpty()) return null
        val targetMuted = !inside.all { it.muted }
        cursor = 0L
        val updated = split.map { seg ->
            val segEnd = cursor + seg.durationMs
            val out = if (cursor >= s && segEnd <= e) seg.copy(muted = targetMuted) else seg
            cursor = segEnd
            out
        }
        return state.copy(segments = updated) to targetMuted
    }

    fun applyFadeToSelection(
        state: AudioTimelineState,
        selStartMs: Long,
        selEndMs: Long,
        fadeInMs: Long,
        fadeOutMs: Long,
    ): AudioTimelineState? {
        val total = state.rawDurationMs
        val s = selStartMs.coerceIn(0L, total)
        val e = selEndMs.coerceIn(s, total)
        if (e - s < 100L) return null
        val split = splitAtRange(state.segments, s, e)
        val insideIndices = mutableListOf<Int>()
        var cursor = 0L
        split.forEachIndexed { idx, seg ->
            val segEnd = cursor + seg.durationMs
            if (cursor >= s && segEnd <= e) insideIndices.add(idx)
            cursor = segEnd
        }
        if (insideIndices.isEmpty()) return null
        val firstIdx = insideIndices.first()
        val lastIdx = insideIndices.last()
        val updated = split.mapIndexed { idx, seg ->
            when {
                idx == firstIdx && idx == lastIdx -> seg.copy(
                    fadeInMs = fadeInMs.coerceIn(0L, seg.durationMs),
                    fadeOutMs = fadeOutMs.coerceIn(0L, seg.durationMs),
                )
                idx == firstIdx -> seg.copy(fadeInMs = fadeInMs.coerceIn(0L, seg.durationMs))
                idx == lastIdx -> seg.copy(fadeOutMs = fadeOutMs.coerceIn(0L, seg.durationMs))
                else -> seg
            }
        }
        return state.copy(segments = updated)
    }

    fun mapTimelineMsToSource(state: AudioTimelineState, timelineMs: Long): TimelineSourcePoint? {
        if (state.segments.isEmpty()) return null
        val total = state.rawDurationMs
        val target = timelineMs.coerceIn(0L, total)
        var cursor = 0L
        state.segments.forEachIndexed { idx, seg ->
            val dur = seg.durationMs
            val segEnd = cursor + dur
            if (target <= segEnd || idx == state.segments.lastIndex) {
                val offset = (target - cursor).coerceIn(0L, dur)
                val srcPos = if (!seg.reversed) {
                    (seg.srcStartMs + offset).coerceIn(seg.srcStartMs, seg.srcEndMs)
                } else {
                    (seg.srcEndMs - offset).coerceIn(seg.srcStartMs, seg.srcEndMs)
                }
                return TimelineSourcePoint(idx, seg, cursor, srcPos)
            }
            cursor = segEnd
        }
        return null
    }

    /**
     * Dynamically renders [barCount] visual waveform peaks from the current [state] and cached [sourcePeaks].
     * Immediately reflects Keep, Cut Middle, Delete Start/End, Reverse, Mute, Fade In/Out, Volume, and Normalize!
     */
    fun renderWaveformPeaks(
        state: AudioTimelineState,
        sourcePeaks: List<Float>,
        barCount: Int = 180,
    ): List<Float> {
        val safeBars = barCount.coerceIn(32, 320)
        if (sourcePeaks.isEmpty() || state.sourceDurationMs <= 0L || state.segments.isEmpty()) {
            return List(safeBars) { 0.05f }
        }
        val rawDur = state.rawDurationMs.coerceAtLeast(1L)
        val srcDur = state.sourceDurationMs.coerceAtLeast(1L)
        val volScale = (state.volumePercent / 100f).coerceIn(0f, 2f)
        val peakMaxSrc = if (state.normalize) {
            sourcePeaks.maxOrNull()?.coerceAtLeast(0.08f) ?: 1f
        } else 1f
        val normScale = if (state.normalize) (0.94f / peakMaxSrc).coerceIn(0.5f, 3.0f) else 1f

        val rawOut = FloatArray(safeBars)
        for (i in 0 until safeBars) {
            val tMs = ((i.toFloat() / safeBars.toFloat()) * rawDur).toLong().coerceIn(0L, rawDur)
            val pt = mapTimelineMsToSource(state, tMs) ?: continue
            val seg = pt.segment
            if (seg.muted) {
                rawOut[i] = 0.04f
                continue
            }
            val srcFrac = (pt.sourcePosMs.toFloat() / srcDur.toFloat()).coerceIn(0f, 0.9999f)
            val srcIdx = (srcFrac * sourcePeaks.size).toInt().coerceIn(0, sourcePeaks.lastIndex)
            var amp = sourcePeaks[srcIdx].takeIf { it.isFinite() }?.coerceIn(0.04f, 1f) ?: 0.04f
            amp *= volScale * normScale

            val offsetInSeg = (tMs - pt.timelineSegStartMs).coerceAtLeast(0L)
            val remInSeg = (seg.durationMs - offsetInSeg).coerceAtLeast(0L)
            if (seg.fadeInMs > 0L && offsetInSeg < seg.fadeInMs) {
                amp *= (offsetInSeg.toFloat() / seg.fadeInMs.toFloat()).coerceIn(0f, 1f)
            }
            if (seg.fadeOutMs > 0L && remInSeg < seg.fadeOutMs) {
                amp *= (remInSeg.toFloat() / seg.fadeOutMs.toFloat()).coerceIn(0f, 1f)
            }
            rawOut[i] = amp.coerceIn(0.04f, 1f)
        }
        return rawOut.toList()
    }
}
