package com.example.data.model

import androidx.compose.runtime.Immutable

enum class MediaKind {
    VIDEO,
    AUDIO,
}

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
    AMOLED("AMOLED"),
}

enum class AccentColor(val label: String, val swatchArgb: Long) {
    EMERALD("Emerald", 0xFF10B981L),
    TEAL("Teal", 0xFF14B8A6L),
    GOLD("Gold", 0xFFD4AF37L),
    BLUE("Blue", 0xFF3B82F6L),
    PURPLE("Purple", 0xFF8B5CF6L),
    ROSE("Rose", 0xFFF43F5EL),
}

enum class WallpaperPattern(val label: String) {
    NONE("None"),
    STAR_HEXAGON("Star & Hex"),
    ARABESQUE("Arabesque"),
    MOSQUE_SILHOUETTE("Mosque"),
    CRESCENT_STARS("Crescent"),
    GRADIENT_ONLY("Gradient"),
}

enum class WallpaperColorTint(val label: String, val swatchArgb: Long) {
    ACCENT("Accent", 0xFF10B981L),
    GOLD("Gold", 0xFFD4AF37L),
    EMERALD("Emerald", 0xFF059669L),
    SAPPHIRE("Sapphire", 0xFF2563EBL),
    AMETHYST("Amethyst", 0xFF7C3AEDL),
    MONO("Silver", 0xFF94A3B8L),
}

enum class FontSizeScale(val label: String, val scale: Float) {
    SMALL("Small", 0.90f),
    DEFAULT("Default", 1.00f),
    LARGE("Large", 1.12f),
    EXTRA_LARGE("Extra Large", 1.24f),
}

enum class AppLanguage(val label: String, val nativeLabel: String, val tag: String) {
    SYSTEM("System Default", "System", ""),
    EN("English", "English", "en"),
    UR("Urdu", "اردو", "ur"),
    AR("Arabic", "العربية", "ar"),
    HI("Hindi", "हिन्दी", "hi"),
}

enum class HdrMode(val label: String) {
    AUTO("Auto"),
    FORCE_SDR("Always tone-map to SDR"),
    OFF("Off"),
}

enum class VideoNightModeGesture(val label: String, val urduLabel: String) {
    RIGHT_EDGE_SWIPE("Right Edge Swipe", "دائیں کنارے سوائپ"),
    LEFT_EDGE_SWIPE("Left Edge Swipe", "بائیں کنارے سوائپ"),
    OFF("Off", "بند"),
}

enum class AudioPlayerStyle(val label: String) {
    ALBUM_ART_CARD("Album Art Card"),
    ROTATING_DISC("Rotating Disc"),
    MINIMAL("Minimal"),
    BLURRED_ART("Blurred Art"),
    SPECTRUM_BARS("Spectrum Bars"),
}

enum class VisualizerStyle(val label: String, val urduLabel: String) {
    RADIAL("Radial Halo", "Radial Halo"),
    BARS("Spectrum Bars", "Spectrum Bars"),
    MIRROR_WAVE("Mirror Wave", "Mirror Wave"),
    RIBBON("Smooth Ribbon", "Smooth Ribbon"),
}

enum class DecoderMode(val label: String, val urduLabel: String) {
    AUTO("HW+ Auto", "HW+ Auto"),
    HARDWARE("Hardware (HW)", "Hardware (HW)"),
    SOFTWARE("Software (SW)", "Software (SW)"),
}

enum class HudStyle(val label: String, val urduLabel: String) {
    EDGE_CAPSULE("Edge Capsules", "Edge Capsules"),
    MINIMAL_PILL("Minimal Pill", "Minimal Pill"),
    CLASSIC_CENTER("Classic Center", "Classic Center"),
}

enum class AppLogoOption(val label: String, val urduLabel: String, val subtitle: String) {
    EMERALD_GOLD("Emerald & Gold", "Emerald & Gold", "Modern acoustic mark"),
    OBSIDIAN_PRISM("Obsidian Prism", "Obsidian Prism", "Glass prism equalizer"),
    SAPPHIRE_WAVE("Sapphire Wave", "Sapphire Wave", "Acoustic aperture ring"),
    LEGACY_CRESCENT("Classic Emblem", "Classic Emblem", "Original VeloPlay mark"),
}

@Immutable
data class PlaybackPreferences(
    val playWithOtherApps: Boolean = false,
    val gaplessPlayback: Boolean = true,
    val crossfadeEnabled: Boolean = false,
    val crossfadeDurationSec: Int = 4, // 1..12s
    val customVolumeHudEnabled: Boolean = true,
    val showClockInFullscreen: Boolean = false,
    val showHiddenFiles: Boolean = false,
    val decoderMode: DecoderMode = DecoderMode.AUTO,
    val hudStyle: HudStyle = HudStyle.EDGE_CAPSULE,
    val audioPlayerStyle: AudioPlayerStyle = AudioPlayerStyle.ALBUM_ART_CARD,
    val appLogoOption: AppLogoOption = AppLogoOption.EMERALD_GOLD,
    // New M3 redesign / Language / HDR / Library preferences
    val accentColor: AccentColor = AccentColor.EMERALD,
    val dynamicColorEnabled: Boolean = false,
    val fontSizeScale: FontSizeScale = FontSizeScale.DEFAULT,
    val boldTextEnabled: Boolean = true,
    val showTabLabels: Boolean = true,
    val appLanguage: AppLanguage = AppLanguage.SYSTEM,
    val hdrMode: HdrMode = HdrMode.AUTO,
    val replayGainEnabled: Boolean = true,
    val safTreeUris: Set<String> = emptySet(),
    val backgroundAudioEnabled: Boolean = true,
    // ANR diagnostics & hidden developer options
    val developerOptionsUnlocked: Boolean = false,
    val slowMainThreadLogEnabled: Boolean = false,
    // Phase 5 playback ergonomics
    val nextEpisodeAutoPlay: Boolean = true,
    val shakeToSkipEnabled: Boolean = false,
    val autoResumeOnHeadsetReconnect: Boolean = false,
    // Islamic wallpaper settings (code-drawn cached bitmap, zero living beings / verses)
    val wallpaperPattern: WallpaperPattern = WallpaperPattern.STAR_HEXAGON,
    val wallpaperIntensity: Float = 0.08f,
    val wallpaperColorTint: WallpaperColorTint = WallpaperColorTint.ACCENT,
    // Video gesture toggles & comfort
    val gestureBrightnessEnabled: Boolean = true,
    val gestureVolumeEnabled: Boolean = true,
    val gestureSeekEnabled: Boolean = true,
    val gesturePinchZoomEnabled: Boolean = true,
    val gestureDoubleTapCenterPlayPause: Boolean = true,
    val gestureDoubleTapSeekEnabled: Boolean = true,
    val gestureLongPressSpeedEnabled: Boolean = true,
    val gestureCenterSwipeEnabled: Boolean = true,
    val gestureTripleTapEnabled: Boolean = true,
    val gestureTwoFingerSpeedEnabled: Boolean = true,
    val gestureTwoFingerMuteEnabled: Boolean = true,
    val gestureSwipeDownMinimizeEnabled: Boolean = true,
    val gestureAudioSwipeEnabled: Boolean = true,
    val gestureAudioLongPressQueueEnabled: Boolean = true,
    val gestureSensitivity: Float = 1.0f,
    val rememberBrightness: Boolean = false,
    val savedBrightness: Float = -1f,
    // Video screen Night Mode (warm blue-light reduction overlay + dimming)
    val videoNightModeEnabled: Boolean = false,
    val videoNightModeIntensity: Float = 0.45f,
    val videoNightModeGesture: VideoNightModeGesture = VideoNightModeGesture.RIGHT_EDGE_SWIPE,
    // Full PLAYit-style theme skin system
    val appThemeId: String = "OTTOMAN_ROYAL",
    val themeFollowSystemLightDark: Boolean = false,
    val autoIslamicThemeEnabled: Boolean = false,
    val dismissedIslamicSuggestionKey: String = "",
    // Privacy controls
    val appLockEnabled: Boolean = false,
    val appFlagSecureEnabled: Boolean = false,
    val historyEnabled: Boolean = true,
) {
    val crossfadeDurationMs: Long get() = crossfadeDurationSec.coerceIn(1, 12) * 1000L
}

enum class SortOption(val label: String) {
    DATE_DESC("Newest"),
    DATE_ASC("Oldest"),
    NAME_ASC("Name A–Z"),
    DURATION_DESC("Longest"),
    SIZE_DESC("Largest"),
}

enum class AspectResizeMode(val label: String) {
    FIT("Fit"),
    FILL("Stretch"),
    ZOOM("Crop"),
    RATIO_16_9("16:9"),
    RATIO_4_3("4:3"),
}

enum class ReverbPreset(val label: String, val presetId: Short) {
    NONE("Off", 0),
    SMALL_ROOM("Room", 1),
    MEDIUM_ROOM("Studio", 2),
    LARGE_ROOM("Hall", 3),
    LARGE_HALL("Arena", 5),
    STADIUM("Stadium", 5),
    CAVE("Cave", 4),
    PLATE("Plate", 6),
}

@Immutable
data class MediaTagOverride(
    val uri: String,
    val title: String,
    val artist: String,
    val album: String,
    val lyrics: String,
)

@Immutable
data class MediaItemData(
    val id: Long,
    val uri: String,
    val title: String,
    val artistOrFolder: String,
    val folderName: String,
    val folderPath: String,
    val mimeType: String,
    val kind: MediaKind,
    val durationMs: Long,
    val sizeBytes: Long,
    val dateAddedSec: Long,
    val width: Int = 0,
    val height: Int = 0,
    val albumId: Long = 0L,
    val albumName: String = "",
    val albumArtUri: String? = null,
    val isExternal: Boolean = false,
    val isHidden: Boolean = false,
    val isHdr: Boolean = false,
    val hdrLabel: String? = null,
    val bitrateKbps: Int = 0,
    val codecLabel: String? = null,
    val filePath: String? = null,
) {
    val resolutionLabel: String?
        get() = when {
            width >= 3840 || height >= 2160 -> "4K"
            width >= 1920 || height >= 1080 -> "1080p"
            width >= 1280 || height >= 720 -> "720p"
            width > 0 && height > 0 -> "${height}p"
            else -> null
        }

    val extensionLabel: String
        get() {
            val fromPath = filePath?.substringAfterLast('.', "")?.uppercase()?.takeIf { it.length in 2..5 }
            val fromMime = mimeType.substringAfter("/", "").uppercase().takeIf { it.isNotBlank() && it != "*" }
            return fromPath ?: fromMime ?: if (kind == MediaKind.VIDEO) "VIDEO" else "AUDIO"
        }
}

@Immutable
data class MediaFolder(
    val name: String,
    val path: String,
    val items: List<MediaItemData>,
    val kind: MediaKind,
    val containsHidden: Boolean = false,
) {
    val count: Int get() = items.size
    val totalSizeBytes: Long get() = items.sumOf { it.sizeBytes }
    val previewUri: String? get() = items.firstOrNull()?.uri
}

@Immutable
data class PlaylistSummary(
    val id: Long,
    val name: String,
    val itemCount: Int,
    val previewUri: String?,
    val createdAt: Long,
)

@Immutable
data class SubtitleTrackInfo(
    val id: String,
    val label: String,
    val language: String?,
    val groupIndex: Int,
    val trackIndex: Int,
    val isSelected: Boolean,
)

@Immutable
data class AudioTrackInfo(
    val id: String,
    val label: String,
    val language: String?,
    val channels: Int,
    val sampleRate: Int,
    val groupIndex: Int,
    val trackIndex: Int,
    val isSelected: Boolean,
)

@Immutable
data class SubtitleSettings(
    val fontSizeSp: Float = 18f,
    val bgOpacity: Float = 0.55f,
    val textColorArgb: Long = 0xFFFFFFFFL,
    val bottomPaddingDp: Float = 32f,
    val delayMs: Long = 0L,
    val externalUri: String? = null,
    val externalLabel: String? = null,
    val enabled: Boolean = true,
)

@Immutable
data class VideoFilterSettings(
    val presetName: String = "Normal",
    val brightnessAdjust: Float = 0f, // -0.5 .. +0.5
    val contrast: Float = 1.0f,         // 0.5 .. 1.8
    val saturation: Float = 1.0f,       // 0.0 .. 2.0
    val temperature: Float = 0f,        // -0.35 (Cool) .. +0.35 (Warm)
    val warmthFilter: Float = 0f,       // 0f .. 0.42f night eye-care amber tint
    val mirrored: Boolean = false,
) {
    val isCustomActive: Boolean
        get() = presetName != "Normal" ||
            kotlin.math.abs(brightnessAdjust) > 0.01f ||
            kotlin.math.abs(contrast - 1f) > 0.01f ||
            kotlin.math.abs(saturation - 1f) > 0.01f ||
            kotlin.math.abs(temperature) > 0.01f ||
            warmthFilter > 0.01f ||
            mirrored

    val needsGpuColorMatrix: Boolean
        get() = kotlin.math.abs(brightnessAdjust) > 0.01f ||
            kotlin.math.abs(contrast - 1f) > 0.01f ||
            kotlin.math.abs(saturation - 1f) > 0.01f ||
            kotlin.math.abs(temperature) > 0.01f ||
            warmthFilter > 0.01f
}

@Immutable
data class VideoFilterPreset(
    val name: String,
    val brightnessAdjust: Float = 0f,
    val contrast: Float = 1.0f,
    val saturation: Float = 1.0f,
    val temperature: Float = 0f,
    val warmthFilter: Float = 0f,
    val swatchArgb: Long = 0xFF9E9E9EL,
)

object VideoFilterPresets {
    val All = listOf(
        VideoFilterPreset("Normal", swatchArgb = 0xFF90A4AEL),
        VideoFilterPreset("Vivid", brightnessAdjust = 0.03f, contrast = 1.18f, saturation = 1.40f, swatchArgb = 0xFF00C853L),
        VideoFilterPreset("Cinema", brightnessAdjust = -0.02f, contrast = 1.24f, saturation = 0.86f, temperature = 0.08f, swatchArgb = 0xFFD4AF37L),
        VideoFilterPreset("Warm", brightnessAdjust = 0.02f, contrast = 1.06f, saturation = 1.10f, temperature = 0.22f, warmthFilter = 0.12f, swatchArgb = 0xFFFF9800L),
        VideoFilterPreset("Cool", brightnessAdjust = 0.02f, contrast = 1.08f, saturation = 0.94f, temperature = -0.22f, swatchArgb = 0xFF29B6F6L),
        VideoFilterPreset("B&W", brightnessAdjust = 0.02f, contrast = 1.22f, saturation = 0.0f, swatchArgb = 0xFFCFD8DCL),
        VideoFilterPreset("HDR Pop", brightnessAdjust = 0.05f, contrast = 1.28f, saturation = 1.32f, swatchArgb = 0xFFE040FBL),
        VideoFilterPreset("Night", brightnessAdjust = -0.14f, contrast = 0.92f, saturation = 0.86f, warmthFilter = 0.24f, swatchArgb = 0xFFFF6D00L),
    )

    fun applyTo(current: VideoFilterSettings, preset: VideoFilterPreset): VideoFilterSettings =
        current.copy(
            presetName = preset.name,
            brightnessAdjust = preset.brightnessAdjust,
            contrast = preset.contrast,
            saturation = preset.saturation,
            temperature = preset.temperature,
            warmthFilter = preset.warmthFilter,
        )
}

@Immutable
data class EqualizerPreset(
    val name: String,
    // 10 bands: 31Hz, 62Hz, 125Hz, 250Hz, 500Hz, 1k, 2k, 4k, 8k, 16k (-15..+15 dB)
    val levelsDb: List<Float>,
    val bassBoost: Int,    // 0..1000
    val virtualizer: Int,  // 0..1000
    val preampDb: Float = 0f,
    val reverbPreset: ReverbPreset = ReverbPreset.NONE,
)

object EqualizerPresets {
    val BandLabels = listOf("31", "62", "125", "250", "500", "1k", "2k", "4k", "8k", "16k")
    val BandCount = BandLabels.size

    val All = listOf(
        EqualizerPreset("Flat", listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f), 0, 0, 0f),
        EqualizerPreset("Bass Boost", listOf(11f, 10f, 8f, 4f, 1f, 0f, 1f, 2f, 3f, 3f), 900, 260, 1.5f),
        EqualizerPreset("Treble", listOf(-1f, -1f, 0f, 1f, 2f, 4f, 7f, 9f, 11f, 12f), 100, 320, 1f),
        EqualizerPreset("Vocal", listOf(-4f, -3f, -1f, 2f, 6f, 9f, 10f, 8f, 4f, 1f), 140, 300, 2f),
        EqualizerPreset("Rock", listOf(7f, 6f, 4f, 1f, -2f, -1f, 3f, 6f, 8f, 9f), 620, 420, 1.5f),
        EqualizerPreset("Pop", listOf(-1f, 2f, 5f, 6f, 5f, 3f, 1f, 3f, 5f, 6f), 420, 360, 1f),
        EqualizerPreset("Jazz", listOf(4f, 3f, 2f, 3f, -1f, -1f, 2f, 4f, 5f, 6f), 320, 520, 1f, ReverbPreset.SMALL_ROOM),
        EqualizerPreset("Classical", listOf(5f, 4f, 3f, 1f, -1f, -1f, 2f, 4f, 6f, 7f), 240, 680, 0.5f, ReverbPreset.LARGE_HALL),
        EqualizerPreset("Hip-Hop", listOf(11f, 10f, 7f, 3f, -1f, 0f, 2f, 5f, 6f, 7f), 900, 380, 2f),
        EqualizerPreset("Live", listOf(3f, 2f, 1f, 2f, 4f, 5f, 4f, 5f, 6f, 6f), 480, 720, 1.5f, ReverbPreset.LARGE_ROOM),
        EqualizerPreset("Nasheed / Speech", listOf(-2f, -1f, 1f, 3f, 6f, 8f, 7f, 5f, 3f, 2f), 180, 560, 1.5f, ReverbPreset.MEDIUM_ROOM),
    )
}

@Immutable
data class CustomEqPreset(
    val id: String,
    val name: String,
    val bandLevelsDb: List<Float>,
    val bassBoost: Int = 0,
    val virtualizer: Int = 0,
    val preampDb: Float = 0f,
    val reverbPreset: ReverbPreset = ReverbPreset.NONE,
    val reverbStrength: Int = 550,
    val loudnessEnhancerGainMb: Int = 0,
    val stereoBalance: Float = 0f,
    val monoEnabled: Boolean = false,
    val vocalReduceEnabled: Boolean = false,
) {
    fun toEqualizerPreset(): EqualizerPreset = EqualizerPreset(
        name = name,
        levelsDb = bandLevelsDb,
        bassBoost = bassBoost,
        virtualizer = virtualizer,
        preampDb = preampDb,
        reverbPreset = reverbPreset,
    )
}

@Immutable
data class EqualizerUiState(
    val enabled: Boolean = true,
    val presetName: String = "Flat",
    val bandLevelsDb: List<Float> = List(EqualizerPresets.BandCount) { 0f },
    val bassBoost: Int = 0,
    val virtualizer: Int = 0,
    val preampDb: Float = 0f,
    val reverbPreset: ReverbPreset = ReverbPreset.NONE,
    val reverbStrength: Int = 550, // 0..1000 (0%..100%)
    val voiceClarity: Boolean = false,
    val nightMode: Boolean = false,
    val volumeBoostPercent: Int = 100, // 0..300%
    val replayGainDb: Float = 0f,
    val stereoBalance: Float = 0f, // -1f (Left) .. 0f (Center) .. +1f (Right)
    val monoEnabled: Boolean = false,
    val vocalReduceEnabled: Boolean = false, // experimental center-channel cancel
    val loudnessEnhancerGainMb: Int = 0, // 0..1200 mB manual loudness enhancer
    val perMediaMemoryEnabled: Boolean = false,
    val hardwareSupported: Boolean = true,
    val bassBoostSupported: Boolean = true,
    val virtualizerSupported: Boolean = true,
    val loudnessSupported: Boolean = true,
    val reverbSupported: Boolean = true,
) {
    val isBoostedOver100: Boolean get() = volumeBoostPercent > 100
}
