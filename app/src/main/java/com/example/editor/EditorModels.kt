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
    SQUARE("1:1", 1f),
    PORTRAIT_4_5("4:5", 4f / 5f),
    VERTICAL_9_16("9:16", 9f / 16f),
    LANDSCAPE_16_9("16:9", 16f / 9f),
    CLASSIC_4_3("4:3", 4f / 3f),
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
