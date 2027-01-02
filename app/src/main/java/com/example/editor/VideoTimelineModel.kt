package com.example.editor

import androidx.compose.runtime.Immutable
import kotlin.math.abs

/**
 * A single contiguous slice referencing the original video source [srcStartMs, srcEndMs].
 * Allows instant Trim, Cut Middle, Split preview, and lightweight Undo/Redo snapshots
 * without copying any video frames in memory.
 */
@Immutable
data class VideoTimelineSegment(
    val srcStartMs: Long,
    val srcEndMs: Long,
) {
    val durationMs: Long
        get() = (srcEndMs - srcStartMs).coerceAtLeast(0L)
}

@Immutable
data class VideoTimelineState(
    val sourceDurationMs: Long,
    val sourceWidth: Int = 0,
    val sourceHeight: Int = 0,
    val segments: List<VideoTimelineSegment>,
    val splitTimelineMs: Long? = null,
    val rotationDegrees: Int = 0,
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false,
    val cropAspect: CropAspect = CropAspect.FREE,
    val freeCropLeft: Float = 0f,
    val freeCropRight: Float = 0f,
    val freeCropTop: Float = 0f,
    val freeCropBottom: Float = 0f,
    val speed: Float = 1f,
    val brightness: Float = 0f,
    val contrast: Float = 0f,
    val saturation: Float = 0f,
    val mute: Boolean = false,
    val compressPreset: CompressPreset? = null,
) {
    val rawDurationMs: Long
        get() = segments.sumOf { it.durationMs }

    val effectiveDurationMs: Long
        get() {
            val safeSpeed = if (speed.isFinite()) speed.coerceIn(0.5f, 2.0f) else 1f
            return (rawDurationMs / safeSpeed).toLong().coerceAtLeast(0L)
        }

    val hasFreeCrop: Boolean
        get() = freeCropLeft > 0.005f || freeCropRight > 0.005f || freeCropTop > 0.005f || freeCropBottom > 0.005f

    val hasColorEdits: Boolean
        get() = abs(brightness) >= 0.01f || abs(contrast) >= 0.01f || abs(saturation) >= 0.01f

    val normalizedRotation: Int
        get() = ((rotationDegrees % 360) + 360) % 360

    val hasVisualOrAudioTransforms: Boolean
        get() = normalizedRotation != 0 ||
            flipHorizontal ||
            flipVertical ||
            cropAspect != CropAspect.FREE ||
            hasFreeCrop ||
            hasColorEdits ||
            abs(speed - 1f) >= 0.02f ||
            mute ||
            compressPreset != null

    val hasEdits: Boolean
        get() = segments.size != 1 ||
            segments.firstOrNull()?.let { it.srcStartMs > 0L || it.srcEndMs < sourceDurationMs } == true ||
            splitTimelineMs != null ||
            hasVisualOrAudioTransforms

    companion object {
        fun initial(
            sourceDurationMs: Long,
            sourceWidth: Int = 0,
            sourceHeight: Int = 0,
        ): VideoTimelineState {
            val safeDur = sourceDurationMs.coerceAtLeast(0L)
            return VideoTimelineState(
                sourceDurationMs = safeDur,
                sourceWidth = sourceWidth,
                sourceHeight = sourceHeight,
                segments = if (safeDur > 0L) listOf(VideoTimelineSegment(0L, safeDur)) else emptyList(),
            )
        }
    }
}

@Immutable
data class VideoEditorSnapshot(
    val timeline: VideoTimelineState,
    val selStartMs: Long,
    val selEndMs: Long,
    val playheadMs: Long,
)

data class VideoTimelineSourcePoint(
    val segmentIndex: Int,
    val segment: VideoTimelineSegment,
    val timelineSegStartMs: Long,
    val sourcePosMs: Long,
)

object VideoTimelineOps {

    private fun splitSegmentsAt(
        segments: List<VideoTimelineSegment>,
        cutMs: Long,
    ): List<VideoTimelineSegment> {
        if (cutMs <= 0L) return segments
        val out = ArrayList<VideoTimelineSegment>(segments.size + 1)
        var cursor = 0L
        for (seg in segments) {
            val dur = seg.durationMs
            val segEnd = cursor + dur
            if (cutMs > cursor && cutMs < segEnd) {
                val leftDur = cutMs - cursor
                val midSrc = seg.srcStartMs + leftDur
                out.add(VideoTimelineSegment(seg.srcStartMs, midSrc))
                out.add(VideoTimelineSegment(midSrc, seg.srcEndMs))
            } else {
                out.add(seg)
            }
            cursor = segEnd
        }
        return out
    }

    fun sliceSegments(
        segments: List<VideoTimelineSegment>,
        startMs: Long,
        endMs: Long,
    ): List<VideoTimelineSegment> {
        val total = segments.sumOf { it.durationMs }
        val s = startMs.coerceIn(0L, total)
        val e = endMs.coerceIn(s, total)
        if (e - s < 200L) return emptyList()
        val split = splitSegmentsAt(splitSegmentsAt(segments, s), e)
        val result = mutableListOf<VideoTimelineSegment>()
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

    fun trimToSelection(
        state: VideoTimelineState,
        selStartMs: Long,
        selEndMs: Long,
    ): VideoTimelineState? {
        val kept = sliceSegments(state.segments, selStartMs, selEndMs)
        if (kept.isEmpty()) return null
        val newTotal = kept.sumOf { it.durationMs }
        val nextSplit = state.splitTimelineMs?.let { oldSplit ->
            val shifted = oldSplit - selStartMs
            if (shifted in 500L..(newTotal - 500L)) shifted else null
        }
        return state.copy(segments = kept, splitTimelineMs = nextSplit)
    }

    fun cutMiddle(
        state: VideoTimelineState,
        selStartMs: Long,
        selEndMs: Long,
    ): VideoTimelineState? {
        val total = state.rawDurationMs
        val s = selStartMs.coerceIn(0L, total)
        val e = selEndMs.coerceIn(s, total)
        if (e - s < 200L) return null
        if (s <= 100L && e >= total - 100L) return null
        val split = splitSegmentsAt(splitSegmentsAt(state.segments, s), e)
        val remaining = mutableListOf<VideoTimelineSegment>()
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
            }.takeIf { it in 500L..(newTotal - 500L) }
        }
        return state.copy(segments = remaining, splitTimelineMs = nextSplit)
    }

    fun mapTimelineMsToSource(
        state: VideoTimelineState,
        timelineMs: Long,
    ): VideoTimelineSourcePoint? {
        if (state.segments.isEmpty()) return null
        val total = state.rawDurationMs
        val target = timelineMs.coerceIn(0L, total)
        var cursor = 0L
        state.segments.forEachIndexed { idx, seg ->
            val dur = seg.durationMs
            val segEnd = cursor + dur
            if (target <= segEnd || idx == state.segments.lastIndex) {
                val offset = (target - cursor).coerceIn(0L, dur)
                val srcPos = (seg.srcStartMs + offset).coerceIn(seg.srcStartMs, seg.srcEndMs)
                return VideoTimelineSourcePoint(idx, seg, cursor, srcPos)
            }
            cursor = segEnd
        }
        return null
    }
}
