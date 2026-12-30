package com.example.editor

import androidx.compose.runtime.Immutable

@Immutable
enum class VideoToolKind(
    val title: String,
    val subtitle: String,
    val badge: String? = null,
) {
    TRIM("Video Cutter", "Trim start & end", "Fast"),
    SPLIT("Split Video", "Split into equal parts", null),
    MERGE("Merge Videos", "Join 2+ clips in order", null),
    MIRROR("Mirror / Flip", "Horizontal or vertical", null),
    ROTATE("Rotate Video", "90° / 180° / 270°", null),
    CROP("Crop Video", "1:1, 4:5, 16:9, 9:16", null),
    SPEED("Speed Change", "0.25× – 4× speed", null),
    MUTE("Mute Audio", "Remove audio track", null),
    EXTRACT_AUDIO("Extract Audio", "Save as AAC (.m4a)", null),
    COMPRESS("Compress Video", "Choose quality & size", null),
    VOLUME("Volume Change", "0% – 300% gain", null),
    TO_GIF("Video to GIF", "Short animated clip", "GIF"),
    CAPTURE_FRAME("Capture Frame", "Save PNG screenshot", null),
}

@Immutable
enum class AudioToolKind(
    val title: String,
    val subtitle: String,
    val badge: String? = null,
) {
    TRIM("Audio Cutter", "Trim with waveform", null),
    RINGTONE("Ringtone Maker", "Trim & set default", "Tone"),
    MERGE("Merge Audio", "Join multiple tracks", null),
    FADE("Fade In / Out", "Smooth volume ramps", null),
    VOLUME_NORMALIZE("Volume & Normalize", "Gain & peak normalize", null),
    SPEED_PITCH("Speed & Pitch", "Tempo & tone shift", null),
    CONVERT("Convert Format", "M4A (AAC) or WAV", null),
    EDIT_TAGS("Edit Tags", "Title, artist, album", null),
    SPLIT_SILENCE("Split by Silence", "Detect quiet gaps", "Beta"),
}

@Immutable
data class ExportOutput(
    val uri: String,
    val displayName: String,
    val mimeType: String,
    val relativeFolder: String,
    val sizeBytes: Long,
    val durationMs: Long = 0L,
    val extraOutputs: List<String> = emptyList(),
)

sealed interface EditorExportState {
    data object Idle : EditorExportState
    data class Running(val label: String, val progress: Float, val indeterminate: Boolean = false) : EditorExportState
    data class Success(val label: String, val output: ExportOutput) : EditorExportState
    data class Cancelled(val label: String) : EditorExportState
    data class Error(val label: String, val message: String) : EditorExportState
}

enum class CompressPreset(val label: String, val heightPx: Int, val videoBitrate: Int) {
    HIGH("High (1080p)", 1080, 4_500_000),
    MEDIUM("Balanced (720p)", 720, 2_200_000),
    SMALL("Small (480p)", 480, 1_100_000),
}

enum class CropAspect(val label: String, val ratio: Float) {
    FREE("Free", 0f),
    SQUARE("1:1", 1f),
    PORTRAIT_4_5("4:5", 4f / 5f),
    VERTICAL_9_16("9:16", 9f / 16f),
    LANDSCAPE_16_9("16:9", 16f / 9f),
    CLASSIC_4_3("4:3", 4f / 3f),
}

@Immutable
data class VideoColorParams(
    val brightness: Float = 0f, // -0.5f .. +0.5f
    val contrast: Float = 0f,   // -0.5f .. +0.5f
    val saturation: Float = 0f, // -1.0f .. +1.0f
) {
    val isIdentity: Boolean
        get() = kotlin.math.abs(brightness) < 0.01f &&
            kotlin.math.abs(contrast) < 0.01f &&
            kotlin.math.abs(saturation) < 0.01f
}

@Immutable
data class VideoEditSpec(
    val sourceUri: String,
    val extraClipUris: List<String> = emptyList(),
    val baseTitle: String,
    val sourceWidth: Int = 0,
    val sourceHeight: Int = 0,
    val durationMs: Long = 0L,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = 0L,
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false,
    val rotationDegrees: Int = 0,
    val cropAspect: CropAspect = CropAspect.FREE,
    val freeCropLeft: Float = 0f,   // 0f..0.45f inset from left
    val freeCropRight: Float = 0f,  // 0f..0.45f inset from right
    val freeCropTop: Float = 0f,    // 0f..0.45f inset from top
    val freeCropBottom: Float = 0f, // 0f..0.45f inset from bottom
    val speed: Float = 1f,
    val volumePercent: Int = 100,
    val mute: Boolean = false,
    val fadeInMs: Long = 0L,
    val fadeOutMs: Long = 0L,
    val colorParams: VideoColorParams = VideoColorParams(),
    val compressPreset: CompressPreset? = null,
)

@Immutable
data class AudioEqParams(
    val bassDb: Float = 0f,
    val midDb: Float = 0f,
    val trebleDb: Float = 0f,
) {
    val isFlat: Boolean
        get() = kotlin.math.abs(bassDb) < 0.1f &&
            kotlin.math.abs(midDb) < 0.1f &&
            kotlin.math.abs(trebleDb) < 0.1f
}

enum class AudioEqPreset(val label: String, val params: AudioEqParams) {
    FLAT("Flat", AudioEqParams(0f, 0f, 0f)),
    BASS_BOOST("Bass", AudioEqParams(6f, 0f, 1f)),
    VOCAL("Vocal", AudioEqParams(-2f, 5f, 2f)),
    WARM("Warm", AudioEqParams(3f, 2f, -2f)),
    BRIGHT("Bright", AudioEqParams(-1f, 1f, 6f)),
}

enum class AudioOutputFormat(val label: String, val ext: String, val mime: String) {
    M4A_AAC("M4A (AAC)", "m4a", "audio/mp4"),
    WAV_PCM("WAV (Lossless PCM)", "wav", "audio/wav"),
}

enum class RingtoneTarget(val label: String, val mediaSubfolder: String) {
    RINGTONE("Ringtone", "Ringtones"),
    NOTIFICATION("Notification", "Notifications"),
    ALARM("Alarm", "Alarms"),
}
