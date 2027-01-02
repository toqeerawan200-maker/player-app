package com.example.data.local

import android.content.Context
import android.util.Base64
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AccentColor
import com.example.data.model.AppLanguage
import com.example.data.model.AppLogoOption
import com.example.data.model.AudioPlayerStyle
import com.example.data.model.CustomEqPreset
import com.example.data.model.DecoderMode
import com.example.data.model.EqualizerPresets
import com.example.data.model.EqualizerUiState
import com.example.data.model.FontSizeScale
import com.example.data.model.HdrMode
import com.example.data.model.HudStyle
import com.example.data.model.PlaybackPreferences
import com.example.data.model.ReverbPreset
import com.example.data.model.SubtitleSettings
import com.example.data.model.ThemeMode
import com.example.data.model.VideoNightModeGesture
import com.example.data.model.VisualizerStyle
import com.example.data.model.WallpaperColorTint
import com.example.data.model.WallpaperPattern
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.security.MessageDigest
import java.security.SecureRandom

private val Context.veloDataStore by preferencesDataStore(name = "veloplay_prefs")

class SettingsStore(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_COLOR = stringPreferencesKey("accent_color")
        val DYNAMIC_COLOR_ENABLED = booleanPreferencesKey("dynamic_color_enabled")
        val FONT_SIZE_SCALE = stringPreferencesKey("font_size_scale")
        val BOLD_TEXT_ENABLED = booleanPreferencesKey("bold_text_enabled")
        val SHOW_TAB_LABELS = booleanPreferencesKey("show_tab_labels")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val HDR_MODE = stringPreferencesKey("hdr_mode")
        val REPLAY_GAIN_ENABLED = booleanPreferencesKey("replay_gain_enabled")
        val SAF_TREE_URIS = stringSetPreferencesKey("saf_tree_uris")
        val BACKGROUND_AUDIO_ENABLED = booleanPreferencesKey("background_audio_enabled")

        val SUBTITLE_SCALE = floatPreferencesKey("subtitle_scale")
        val SUBTITLE_BG_OPACITY = floatPreferencesKey("subtitle_bg_opacity")
        val SUBTITLE_TEXT_COLOR = longPreferencesKey("subtitle_text_color")
        val SUBTITLE_DELAY_MS = longPreferencesKey("subtitle_delay_ms")
        val DEFAULT_SPEED = floatPreferencesKey("default_speed")
        val DEFAULT_PITCH = floatPreferencesKey("default_pitch")
        val RESUME_ENABLED = booleanPreferencesKey("resume_enabled")
        val SKIP_SILENCE = booleanPreferencesKey("skip_silence")
        val DOUBLE_TAP_SEEK_SEC = intPreferencesKey("double_tap_seek_sec")
        val LONG_PRESS_SPEED = floatPreferencesKey("long_press_speed")
        val USE_TEXTURE_VIEW = booleanPreferencesKey("use_texture_view")
        val AUDIO_PLAYER_STYLE = stringPreferencesKey("audio_player_style")
        val VISUALIZER_ENABLED = booleanPreferencesKey("visualizer_enabled")
        val VISUALIZER_STYLE = stringPreferencesKey("visualizer_style")
        val VISUALIZER_SENSITIVITY = floatPreferencesKey("visualizer_sensitivity")
        val PLAY_WITH_OTHER_APPS = booleanPreferencesKey("play_with_other_apps")
        val GAPLESS_PLAYBACK = booleanPreferencesKey("gapless_playback")
        val CROSSFADE_ENABLED = booleanPreferencesKey("crossfade_enabled")
        val CROSSFADE_DURATION_SEC = intPreferencesKey("crossfade_duration_sec")
        val CUSTOM_VOLUME_HUD_ENABLED = booleanPreferencesKey("custom_volume_hud_enabled")
        val SHOW_CLOCK_IN_FULLSCREEN = booleanPreferencesKey("show_clock_in_fullscreen")
        val SHOW_HIDDEN_FILES = booleanPreferencesKey("show_hidden_files")
        val DECODER_MODE = stringPreferencesKey("decoder_mode")
        val HUD_STYLE = stringPreferencesKey("hud_style")
        val APP_LOGO_OPTION = stringPreferencesKey("app_logo_option")
        val VAULT_PIN_HASH = stringPreferencesKey("vault_pin_hash")
        val VAULT_PIN_SALT = stringPreferencesKey("vault_pin_salt")
        val VAULT_BIOMETRIC_ENABLED = booleanPreferencesKey("vault_biometric_enabled")
        val VAULT_FLAG_SECURE_ENABLED = booleanPreferencesKey("vault_flag_secure_enabled")
        val VAULT_AUTO_LOCK_SECONDS = intPreferencesKey("vault_auto_lock_seconds")
        val VAULT_FIRST_NOTICE_DISMISSED = booleanPreferencesKey("vault_first_notice_dismissed")
        val VAULT_WRONG_PIN_ATTEMPTS = intPreferencesKey("vault_wrong_pin_attempts")
        val VAULT_LOCKOUT_UNTIL_MS = longPreferencesKey("vault_lockout_until_ms")
        val EQ_ENABLED = booleanPreferencesKey("eq_enabled")
        val EQ_PRESET = stringPreferencesKey("eq_preset")
        val EQ_BANDS = stringPreferencesKey("eq_bands_10")
        val BASS_BOOST = intPreferencesKey("bass_boost")
        val VIRTUALIZER = intPreferencesKey("virtualizer")
        val PREAMP_DB = floatPreferencesKey("preamp_db")
        val REVERB_PRESET = stringPreferencesKey("reverb_preset")
        val REVERB_STRENGTH = intPreferencesKey("reverb_strength")
        val VOICE_CLARITY = booleanPreferencesKey("voice_clarity")
        val NIGHT_MODE = booleanPreferencesKey("night_mode")
        val VOLUME_BOOST = intPreferencesKey("volume_boost_pct")
        val EQ_STEREO_BALANCE = floatPreferencesKey("eq_stereo_balance")
        val EQ_MONO_ENABLED = booleanPreferencesKey("eq_mono_enabled")
        val EQ_VOCAL_REDUCE = booleanPreferencesKey("eq_vocal_reduce")
        val EQ_LOUDNESS_GAIN_MB = intPreferencesKey("eq_loudness_gain_mb")
        val EQ_PER_MEDIA_MEMORY = booleanPreferencesKey("eq_per_media_memory")
        val EQ_CUSTOM_PRESETS_JSON = stringPreferencesKey("eq_custom_presets_json")
        val EQ_MEDIA_MEMORY_JSON = stringPreferencesKey("eq_media_memory_json")
        val SAFE_MODE_ENABLED = booleanPreferencesKey("safe_mode_enabled")
        val LAST_SUCCESSFUL_PLAYBACK_MS = longPreferencesKey("last_successful_playback_ms")
        val DEVELOPER_OPTIONS_UNLOCKED = booleanPreferencesKey("developer_options_unlocked")
        val SLOW_MAIN_THREAD_LOG_ENABLED = booleanPreferencesKey("slow_main_thread_log_enabled")
        val NEXT_EPISODE_AUTO_PLAY = booleanPreferencesKey("next_episode_auto_play")
        val SHAKE_TO_SKIP_ENABLED = booleanPreferencesKey("shake_to_skip_enabled")
        val AUTO_RESUME_HEADSET = booleanPreferencesKey("auto_resume_headset")
        val WALLPAPER_PATTERN = stringPreferencesKey("wallpaper_pattern")
        val WALLPAPER_INTENSITY = floatPreferencesKey("wallpaper_intensity")
        val WALLPAPER_COLOR_TINT = stringPreferencesKey("wallpaper_color_tint")
        val GESTURE_BRIGHTNESS_ENABLED = booleanPreferencesKey("gesture_brightness_enabled")
        val GESTURE_VOLUME_ENABLED = booleanPreferencesKey("gesture_volume_enabled")
        val GESTURE_SEEK_ENABLED = booleanPreferencesKey("gesture_seek_enabled")
        val GESTURE_PINCH_ZOOM_ENABLED = booleanPreferencesKey("gesture_pinch_zoom_enabled")
        val GESTURE_DOUBLE_TAP_CENTER_PP = booleanPreferencesKey("gesture_double_tap_center_pp")
        val GESTURE_DOUBLE_TAP_SEEK_ENABLED = booleanPreferencesKey("gesture_double_tap_seek_enabled")
        val GESTURE_LONG_PRESS_SPEED_ENABLED = booleanPreferencesKey("gesture_long_press_speed_enabled")
        val GESTURE_CENTER_SWIPE_ENABLED = booleanPreferencesKey("gesture_center_swipe_enabled")
        val GESTURE_TRIPLE_TAP_ENABLED = booleanPreferencesKey("gesture_triple_tap_enabled")
        val GESTURE_TWO_FINGER_SPEED_ENABLED = booleanPreferencesKey("gesture_two_finger_speed_enabled")
        val GESTURE_TWO_FINGER_MUTE_ENABLED = booleanPreferencesKey("gesture_two_finger_mute_enabled")
        val GESTURE_SWIPE_DOWN_MINIMIZE_ENABLED = booleanPreferencesKey("gesture_swipe_down_minimize_enabled")
        val GESTURE_AUDIO_SWIPE_ENABLED = booleanPreferencesKey("gesture_audio_swipe_enabled")
        val GESTURE_AUDIO_LONG_PRESS_QUEUE_ENABLED = booleanPreferencesKey("gesture_audio_long_press_queue_enabled")
        val GESTURE_SENSITIVITY = floatPreferencesKey("gesture_sensitivity")
        val REMEMBER_BRIGHTNESS = booleanPreferencesKey("remember_brightness")
        val SAVED_BRIGHTNESS = floatPreferencesKey("saved_brightness")
        val VIDEO_NIGHT_MODE_ENABLED = booleanPreferencesKey("video_night_mode_enabled")
        val VIDEO_NIGHT_MODE_INTENSITY = floatPreferencesKey("video_night_mode_intensity")
        val VIDEO_NIGHT_MODE_GESTURE = stringPreferencesKey("video_night_mode_gesture")
        val APP_THEME_ID = stringPreferencesKey("app_theme_id")
        val DEFAULT_THEME_ROYAL_MIGRATED_V1 = booleanPreferencesKey("default_theme_royal_migrated_v1")
        val THEME_FOLLOW_SYSTEM = booleanPreferencesKey("theme_follow_system_light_dark")
        val AUTO_ISLAMIC_THEME = booleanPreferencesKey("auto_islamic_theme_enabled")
        val DISMISSED_ISLAMIC_SUGGESTION = stringPreferencesKey("dismissed_islamic_suggestion_key")
        val APP_LOCK_ENABLED = booleanPreferencesKey("app_lock_enabled")
        val APP_LOCK_BIOMETRIC_ENABLED = booleanPreferencesKey("app_lock_biometric_enabled")
        val APP_LOCK_PIN_HASH = stringPreferencesKey("app_lock_pin_hash")
        val APP_LOCK_PIN_SALT = stringPreferencesKey("app_lock_pin_salt")
        val APP_LOCK_WRONG_ATTEMPTS = intPreferencesKey("app_lock_wrong_attempts")
        val APP_LOCK_LOCKOUT_UNTIL_MS = longPreferencesKey("app_lock_lockout_until_ms")
        val APP_FLAG_SECURE_ENABLED = booleanPreferencesKey("app_flag_secure_enabled")
        val HISTORY_ENABLED = booleanPreferencesKey("history_enabled")
    }

    val themeMode: Flow<ThemeMode> = context.veloDataStore.data.map { prefs ->
        when (val raw = prefs[Keys.THEME_MODE] ?: ThemeMode.DARK.name) {
            "ISLAMIC_EMERALD", "ISLAMIC_NIGHT" -> ThemeMode.DARK
            else -> runCatching { ThemeMode.valueOf(raw) }.getOrDefault(ThemeMode.DARK)
        }
    }

    val subtitleSettings: Flow<SubtitleSettings> = context.veloDataStore.data.map { prefs ->
        SubtitleSettings(
            fontSizeSp = prefs[Keys.SUBTITLE_SCALE] ?: 18f,
            bgOpacity = prefs[Keys.SUBTITLE_BG_OPACITY] ?: 0.55f,
            textColorArgb = prefs[Keys.SUBTITLE_TEXT_COLOR] ?: 0xFFFFFFFFL,
            delayMs = prefs[Keys.SUBTITLE_DELAY_MS] ?: 0L,
        )
    }

    val resumeEnabled: Flow<Boolean> = context.veloDataStore.data.map { prefs ->
        prefs[Keys.RESUME_ENABLED] ?: true
    }

    val skipSilence: Flow<Boolean> = context.veloDataStore.data.map { prefs ->
        prefs[Keys.SKIP_SILENCE] ?: false
    }

    val defaultSpeed: Flow<Float> = context.veloDataStore.data.map { prefs ->
        prefs[Keys.DEFAULT_SPEED] ?: 1.0f
    }

    val defaultPitch: Flow<Float> = context.veloDataStore.data.map { prefs ->
        prefs[Keys.DEFAULT_PITCH] ?: 1.0f
    }

    val doubleTapSeekSec: Flow<Int> = context.veloDataStore.data.map { prefs ->
        (prefs[Keys.DOUBLE_TAP_SEEK_SEC] ?: 10).coerceIn(5, 30)
    }

    val longPressSpeed: Flow<Float> = context.veloDataStore.data.map { prefs ->
        if ((prefs[Keys.LONG_PRESS_SPEED] ?: 2.0f) >= 3.5f) 4.0f else 2.0f
    }

    val useTextureView: Flow<Boolean> = context.veloDataStore.data.map { prefs ->
        prefs[Keys.USE_TEXTURE_VIEW] ?: false
    }

    val audioPlayerStyle: Flow<AudioPlayerStyle> = context.veloDataStore.data.map { prefs ->
        val raw = prefs[Keys.AUDIO_PLAYER_STYLE] ?: AudioPlayerStyle.ALBUM_ART_CARD.name
        runCatching { AudioPlayerStyle.valueOf(raw) }.getOrDefault(AudioPlayerStyle.ALBUM_ART_CARD)
    }

    val visualizerEnabled: Flow<Boolean> = context.veloDataStore.data.map { prefs ->
        prefs[Keys.VISUALIZER_ENABLED] ?: false
    }

    val visualizerStyle: Flow<VisualizerStyle> = context.veloDataStore.data.map { prefs ->
        val raw = prefs[Keys.VISUALIZER_STYLE] ?: VisualizerStyle.RADIAL.name
        runCatching { VisualizerStyle.valueOf(raw) }.getOrDefault(VisualizerStyle.RADIAL)
    }

    val visualizerSensitivity: Flow<Float> = context.veloDataStore.data.map { prefs ->
        (prefs[Keys.VISUALIZER_SENSITIVITY] ?: 1.15f).coerceIn(0.5f, 2.0f)
    }

    val playbackPreferences: Flow<PlaybackPreferences> = context.veloDataStore.data.map { prefs ->
        val decoder = runCatching {
            DecoderMode.valueOf(prefs[Keys.DECODER_MODE] ?: DecoderMode.AUTO.name)
        }.getOrDefault(DecoderMode.AUTO)
        val hud = runCatching {
            HudStyle.valueOf(prefs[Keys.HUD_STYLE] ?: HudStyle.EDGE_CAPSULE.name)
        }.getOrDefault(HudStyle.EDGE_CAPSULE)
        val logo = runCatching {
            AppLogoOption.valueOf(prefs[Keys.APP_LOGO_OPTION] ?: AppLogoOption.EMERALD_GOLD.name)
        }.getOrDefault(AppLogoOption.EMERALD_GOLD)
        val accent = runCatching {
            AccentColor.valueOf(prefs[Keys.ACCENT_COLOR] ?: AccentColor.EMERALD.name)
        }.getOrDefault(AccentColor.EMERALD)
        val fontScale = runCatching {
            FontSizeScale.valueOf(prefs[Keys.FONT_SIZE_SCALE] ?: FontSizeScale.DEFAULT.name)
        }.getOrDefault(FontSizeScale.DEFAULT)
        val language = runCatching {
            AppLanguage.valueOf(prefs[Keys.APP_LANGUAGE] ?: AppLanguage.SYSTEM.name)
        }.getOrDefault(AppLanguage.SYSTEM)
        val hdr = runCatching {
            HdrMode.valueOf(prefs[Keys.HDR_MODE] ?: HdrMode.AUTO.name)
        }.getOrDefault(HdrMode.AUTO)
        val playerStyle = runCatching {
            AudioPlayerStyle.valueOf(prefs[Keys.AUDIO_PLAYER_STYLE] ?: AudioPlayerStyle.ALBUM_ART_CARD.name)
        }.getOrDefault(AudioPlayerStyle.ALBUM_ART_CARD)
        val wpPattern = runCatching {
            WallpaperPattern.valueOf(prefs[Keys.WALLPAPER_PATTERN] ?: WallpaperPattern.STAR_HEXAGON.name)
        }.getOrDefault(WallpaperPattern.STAR_HEXAGON)
        val wpTint = runCatching {
            WallpaperColorTint.valueOf(prefs[Keys.WALLPAPER_COLOR_TINT] ?: WallpaperColorTint.ACCENT.name)
        }.getOrDefault(WallpaperColorTint.ACCENT)
        val nightGesture = runCatching {
            VideoNightModeGesture.valueOf(prefs[Keys.VIDEO_NIGHT_MODE_GESTURE] ?: VideoNightModeGesture.RIGHT_EDGE_SWIPE.name)
        }.getOrDefault(VideoNightModeGesture.RIGHT_EDGE_SWIPE)

        PlaybackPreferences(
            playWithOtherApps = prefs[Keys.PLAY_WITH_OTHER_APPS] ?: false,
            gaplessPlayback = prefs[Keys.GAPLESS_PLAYBACK] ?: true,
            crossfadeEnabled = prefs[Keys.CROSSFADE_ENABLED] ?: false,
            crossfadeDurationSec = (prefs[Keys.CROSSFADE_DURATION_SEC] ?: 4).coerceIn(1, 12),
            customVolumeHudEnabled = prefs[Keys.CUSTOM_VOLUME_HUD_ENABLED] ?: true,
            showClockInFullscreen = prefs[Keys.SHOW_CLOCK_IN_FULLSCREEN] ?: false,
            showHiddenFiles = prefs[Keys.SHOW_HIDDEN_FILES] ?: false,
            decoderMode = decoder,
            hudStyle = hud,
            audioPlayerStyle = playerStyle,
            appLogoOption = logo,
            accentColor = accent,
            dynamicColorEnabled = prefs[Keys.DYNAMIC_COLOR_ENABLED] ?: false,
            fontSizeScale = fontScale,
            boldTextEnabled = prefs[Keys.BOLD_TEXT_ENABLED] ?: true,
            showTabLabels = prefs[Keys.SHOW_TAB_LABELS] ?: true,
            appLanguage = language,
            hdrMode = hdr,
            replayGainEnabled = prefs[Keys.REPLAY_GAIN_ENABLED] ?: true,
            safTreeUris = prefs[Keys.SAF_TREE_URIS] ?: emptySet(),
            backgroundAudioEnabled = prefs[Keys.BACKGROUND_AUDIO_ENABLED] ?: true,
            developerOptionsUnlocked = prefs[Keys.DEVELOPER_OPTIONS_UNLOCKED] ?: false,
            slowMainThreadLogEnabled = prefs[Keys.SLOW_MAIN_THREAD_LOG_ENABLED] ?: false,
            nextEpisodeAutoPlay = prefs[Keys.NEXT_EPISODE_AUTO_PLAY] ?: true,
            shakeToSkipEnabled = prefs[Keys.SHAKE_TO_SKIP_ENABLED] ?: false,
            autoResumeOnHeadsetReconnect = prefs[Keys.AUTO_RESUME_HEADSET] ?: false,
            wallpaperPattern = wpPattern,
            wallpaperIntensity = (prefs[Keys.WALLPAPER_INTENSITY] ?: 0.08f).coerceIn(0.02f, 0.25f),
            wallpaperColorTint = wpTint,
            gestureBrightnessEnabled = prefs[Keys.GESTURE_BRIGHTNESS_ENABLED] ?: true,
            gestureVolumeEnabled = prefs[Keys.GESTURE_VOLUME_ENABLED] ?: true,
            gestureSeekEnabled = prefs[Keys.GESTURE_SEEK_ENABLED] ?: true,
            gesturePinchZoomEnabled = prefs[Keys.GESTURE_PINCH_ZOOM_ENABLED] ?: true,
            gestureDoubleTapCenterPlayPause = prefs[Keys.GESTURE_DOUBLE_TAP_CENTER_PP] ?: true,
            gestureDoubleTapSeekEnabled = prefs[Keys.GESTURE_DOUBLE_TAP_SEEK_ENABLED] ?: true,
            gestureLongPressSpeedEnabled = prefs[Keys.GESTURE_LONG_PRESS_SPEED_ENABLED] ?: true,
            gestureCenterSwipeEnabled = prefs[Keys.GESTURE_CENTER_SWIPE_ENABLED] ?: true,
            gestureTripleTapEnabled = prefs[Keys.GESTURE_TRIPLE_TAP_ENABLED] ?: true,
            gestureTwoFingerSpeedEnabled = prefs[Keys.GESTURE_TWO_FINGER_SPEED_ENABLED] ?: true,
            gestureTwoFingerMuteEnabled = prefs[Keys.GESTURE_TWO_FINGER_MUTE_ENABLED] ?: true,
            gestureSwipeDownMinimizeEnabled = prefs[Keys.GESTURE_SWIPE_DOWN_MINIMIZE_ENABLED] ?: true,
            gestureAudioSwipeEnabled = prefs[Keys.GESTURE_AUDIO_SWIPE_ENABLED] ?: true,
            gestureAudioLongPressQueueEnabled = prefs[Keys.GESTURE_AUDIO_LONG_PRESS_QUEUE_ENABLED] ?: true,
            gestureSensitivity = (prefs[Keys.GESTURE_SENSITIVITY] ?: 1.0f).coerceIn(0.5f, 2.0f),
            rememberBrightness = prefs[Keys.REMEMBER_BRIGHTNESS] ?: false,
            savedBrightness = prefs[Keys.SAVED_BRIGHTNESS] ?: -1f,
            videoNightModeEnabled = prefs[Keys.VIDEO_NIGHT_MODE_ENABLED] ?: false,
            videoNightModeIntensity = (prefs[Keys.VIDEO_NIGHT_MODE_INTENSITY] ?: 0.45f).coerceIn(0f, 1f),
            videoNightModeGesture = nightGesture,
            appThemeId = prefs[Keys.APP_THEME_ID] ?: "OTTOMAN_ROYAL",
            themeFollowSystemLightDark = prefs[Keys.THEME_FOLLOW_SYSTEM] ?: false,
            autoIslamicThemeEnabled = prefs[Keys.AUTO_ISLAMIC_THEME] ?: false,
            dismissedIslamicSuggestionKey = prefs[Keys.DISMISSED_ISLAMIC_SUGGESTION] ?: "",
            appLockEnabled = prefs[Keys.APP_LOCK_ENABLED] ?: false,
            appFlagSecureEnabled = prefs[Keys.APP_FLAG_SECURE_ENABLED] ?: false,
            historyEnabled = prefs[Keys.HISTORY_ENABLED] ?: true,
        )
    }

    val hasAppLockPin: Flow<Boolean> = context.veloDataStore.data.map { prefs ->
        !prefs[Keys.APP_LOCK_PIN_HASH].isNullOrBlank()
    }

    val appLockBiometricEnabled: Flow<Boolean> = context.veloDataStore.data.map { prefs ->
        prefs[Keys.APP_LOCK_BIOMETRIC_ENABLED] ?: true
    }

    val hasVaultPin: Flow<Boolean> = context.veloDataStore.data.map { prefs ->
        !prefs[Keys.VAULT_PIN_HASH].isNullOrBlank()
    }

    val vaultBiometricEnabled: Flow<Boolean> = context.veloDataStore.data.map { prefs ->
        prefs[Keys.VAULT_BIOMETRIC_ENABLED] ?: true
    }

    val vaultFlagSecureEnabled: Flow<Boolean> = context.veloDataStore.data.map { prefs ->
        prefs[Keys.VAULT_FLAG_SECURE_ENABLED] ?: false
    }

    val vaultAutoLockSeconds: Flow<Int> = context.veloDataStore.data.map { prefs ->
        (prefs[Keys.VAULT_AUTO_LOCK_SECONDS] ?: 0).coerceIn(0, 3600)
    }

    val vaultFirstNoticeDismissed: Flow<Boolean> = context.veloDataStore.data.map { prefs ->
        prefs[Keys.VAULT_FIRST_NOTICE_DISMISSED] ?: false
    }

    val vaultLockoutUntilMs: Flow<Long> = context.veloDataStore.data.map { prefs ->
        prefs[Keys.VAULT_LOCKOUT_UNTIL_MS] ?: 0L
    }

    val safeModeEnabled: Flow<Boolean> = context.veloDataStore.data.map { prefs ->
        prefs[Keys.SAFE_MODE_ENABLED] ?: false
    }

    val lastSuccessfulPlaybackMs: Flow<Long> = context.veloDataStore.data.map { prefs ->
        prefs[Keys.LAST_SUCCESSFUL_PLAYBACK_MS] ?: 0L
    }

    val equalizerState: Flow<EqualizerUiState> = context.veloDataStore.data.map { prefs ->
        val rawBands = prefs[Keys.EQ_BANDS]
        val bands = rawBands
            ?.split(",")
            ?.mapNotNull { it.toFloatOrNull() }
            ?.takeIf { it.size == EqualizerPresets.BandCount }
            ?: List(EqualizerPresets.BandCount) { 0f }
        val reverb = runCatching {
            ReverbPreset.valueOf(prefs[Keys.REVERB_PRESET] ?: ReverbPreset.NONE.name)
        }.getOrDefault(ReverbPreset.NONE)
        EqualizerUiState(
            enabled = prefs[Keys.EQ_ENABLED] ?: true,
            presetName = prefs[Keys.EQ_PRESET] ?: "Flat",
            bandLevelsDb = bands,
            bassBoost = prefs[Keys.BASS_BOOST] ?: 0,
            virtualizer = prefs[Keys.VIRTUALIZER] ?: 0,
            preampDb = prefs[Keys.PREAMP_DB] ?: 0f,
            reverbPreset = reverb,
            reverbStrength = (prefs[Keys.REVERB_STRENGTH] ?: 550).coerceIn(0, 1000),
            voiceClarity = prefs[Keys.VOICE_CLARITY] ?: false,
            nightMode = prefs[Keys.NIGHT_MODE] ?: false,
            volumeBoostPercent = (prefs[Keys.VOLUME_BOOST] ?: 100).coerceIn(0, 300),
            stereoBalance = (prefs[Keys.EQ_STEREO_BALANCE] ?: 0f).coerceIn(-1f, 1f),
            monoEnabled = prefs[Keys.EQ_MONO_ENABLED] ?: false,
            vocalReduceEnabled = prefs[Keys.EQ_VOCAL_REDUCE] ?: false,
            loudnessEnhancerGainMb = (prefs[Keys.EQ_LOUDNESS_GAIN_MB] ?: 0).coerceIn(0, 1200),
            perMediaMemoryEnabled = prefs[Keys.EQ_PER_MEDIA_MEMORY] ?: false,
        )
    }

    val customEqPresets: Flow<List<CustomEqPreset>> = context.veloDataStore.data.map { prefs ->
        parseCustomEqPresetsJson(prefs[Keys.EQ_CUSTOM_PRESETS_JSON].orEmpty())
    }

    val perMediaEqMemory: Flow<Map<String, String>> = context.veloDataStore.data.map { prefs ->
        parsePerMediaEqJson(prefs[Keys.EQ_MEDIA_MEMORY_JSON].orEmpty())
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.veloDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setAccentColor(color: AccentColor) {
        context.veloDataStore.edit { it[Keys.ACCENT_COLOR] = color.name }
    }

    suspend fun setDynamicColorEnabled(enabled: Boolean) {
        context.veloDataStore.edit { it[Keys.DYNAMIC_COLOR_ENABLED] = enabled }
    }

    suspend fun setFontSizeScale(scale: FontSizeScale) {
        context.veloDataStore.edit { it[Keys.FONT_SIZE_SCALE] = scale.name }
    }

    suspend fun setBoldTextEnabled(enabled: Boolean) {
        context.veloDataStore.edit { it[Keys.BOLD_TEXT_ENABLED] = enabled }
    }

    suspend fun setShowTabLabels(enabled: Boolean) {
        context.veloDataStore.edit { it[Keys.SHOW_TAB_LABELS] = enabled }
    }

    suspend fun setAppLanguage(language: AppLanguage) {
        context.veloDataStore.edit { it[Keys.APP_LANGUAGE] = language.name }
    }

    suspend fun setHdrMode(mode: HdrMode) {
        context.veloDataStore.edit { it[Keys.HDR_MODE] = mode.name }
    }

    suspend fun setReplayGainEnabled(enabled: Boolean) {
        context.veloDataStore.edit { it[Keys.REPLAY_GAIN_ENABLED] = enabled }
    }

    suspend fun setBackgroundAudioEnabled(enabled: Boolean) {
        context.veloDataStore.edit { it[Keys.BACKGROUND_AUDIO_ENABLED] = enabled }
    }

    suspend fun addSafTreeUri(uriString: String) {
        context.veloDataStore.edit { prefs ->
            val current = prefs[Keys.SAF_TREE_URIS].orEmpty()
            prefs[Keys.SAF_TREE_URIS] = current + uriString
        }
    }

    suspend fun removeSafTreeUri(uriString: String) {
        context.veloDataStore.edit { prefs ->
            val current = prefs[Keys.SAF_TREE_URIS].orEmpty()
            prefs[Keys.SAF_TREE_URIS] = current - uriString
        }
    }

    suspend fun setSubtitleScale(sizeSp: Float) {
        context.veloDataStore.edit { it[Keys.SUBTITLE_SCALE] = sizeSp.coerceIn(12f, 34f) }
    }

    suspend fun setSubtitleBgOpacity(opacity: Float) {
        context.veloDataStore.edit { it[Keys.SUBTITLE_BG_OPACITY] = opacity.coerceIn(0f, 0.95f) }
    }

    suspend fun setSubtitleTextColorArgb(argb: Long) {
        context.veloDataStore.edit { it[Keys.SUBTITLE_TEXT_COLOR] = argb }
    }

    suspend fun setSubtitleDelayMs(delayMs: Long) {
        context.veloDataStore.edit { it[Keys.SUBTITLE_DELAY_MS] = delayMs.coerceIn(-10_000L, 10_000L) }
    }

    suspend fun setResumeEnabled(enabled: Boolean) {
        context.veloDataStore.edit { it[Keys.RESUME_ENABLED] = enabled }
    }

    suspend fun setSkipSilence(enabled: Boolean) {
        context.veloDataStore.edit { it[Keys.SKIP_SILENCE] = enabled }
    }

    suspend fun setDefaultSpeed(speed: Float) {
        context.veloDataStore.edit { it[Keys.DEFAULT_SPEED] = speed.coerceIn(0.25f, 4.0f) }
    }

    suspend fun setDefaultPitch(pitch: Float) {
        context.veloDataStore.edit { it[Keys.DEFAULT_PITCH] = pitch.coerceIn(0.5f, 2.0f) }
    }

    suspend fun setDoubleTapSeekSec(seconds: Int) {
        context.veloDataStore.edit { it[Keys.DOUBLE_TAP_SEEK_SEC] = seconds.coerceIn(5, 30) }
    }

    suspend fun setLongPressSpeed(speed: Float) {
        context.veloDataStore.edit { it[Keys.LONG_PRESS_SPEED] = if (speed >= 3.5f) 4.0f else 2.0f }
    }

    suspend fun setUseTextureView(useTexture: Boolean) {
        context.veloDataStore.edit { it[Keys.USE_TEXTURE_VIEW] = useTexture }
    }

    suspend fun setAudioPlayerStyle(style: AudioPlayerStyle) {
        context.veloDataStore.edit { it[Keys.AUDIO_PLAYER_STYLE] = style.name }
    }

    suspend fun setVisualizerEnabled(enabled: Boolean) {
        context.veloDataStore.edit { it[Keys.VISUALIZER_ENABLED] = enabled }
    }

    suspend fun setVisualizerStyle(style: VisualizerStyle) {
        context.veloDataStore.edit { it[Keys.VISUALIZER_STYLE] = style.name }
    }

    suspend fun setVisualizerSensitivity(sensitivity: Float) {
        context.veloDataStore.edit { it[Keys.VISUALIZER_SENSITIVITY] = sensitivity.coerceIn(0.5f, 2.0f) }
    }

    suspend fun setPlayWithOtherApps(enabled: Boolean) {
        context.veloDataStore.edit { it[Keys.PLAY_WITH_OTHER_APPS] = enabled }
    }

    suspend fun setGaplessPlayback(enabled: Boolean) {
        context.veloDataStore.edit { it[Keys.GAPLESS_PLAYBACK] = enabled }
    }

    suspend fun setCrossfadeEnabled(enabled: Boolean) {
        context.veloDataStore.edit { it[Keys.CROSSFADE_ENABLED] = enabled }
    }

    suspend fun setCrossfadeDurationSec(seconds: Int) {
        context.veloDataStore.edit { it[Keys.CROSSFADE_DURATION_SEC] = seconds.coerceIn(1, 12) }
    }

    suspend fun setCustomVolumeHudEnabled(enabled: Boolean) {
        context.veloDataStore.edit { it[Keys.CUSTOM_VOLUME_HUD_ENABLED] = enabled }
    }

    suspend fun setShowClockInFullscreen(enabled: Boolean) {
        context.veloDataStore.edit { it[Keys.SHOW_CLOCK_IN_FULLSCREEN] = enabled }
    }

    suspend fun setShowHiddenFiles(enabled: Boolean) {
        context.veloDataStore.edit { it[Keys.SHOW_HIDDEN_FILES] = enabled }
    }

    suspend fun setDecoderMode(mode: DecoderMode) {
        context.veloDataStore.edit { it[Keys.DECODER_MODE] = mode.name }
    }

    suspend fun setHudStyle(style: HudStyle) {
        context.veloDataStore.edit { it[Keys.HUD_STYLE] = style.name }
    }

    suspend fun setAppLogoOption(option: AppLogoOption) {
        context.veloDataStore.edit { it[Keys.APP_LOGO_OPTION] = option.name }
    }

    suspend fun setVaultBiometricEnabled(enabled: Boolean) {
        context.veloDataStore.edit { it[Keys.VAULT_BIOMETRIC_ENABLED] = enabled }
    }

    suspend fun setVaultFlagSecureEnabled(enabled: Boolean) {
        context.veloDataStore.edit { it[Keys.VAULT_FLAG_SECURE_ENABLED] = enabled }
    }

    suspend fun setVaultAutoLockSeconds(seconds: Int) {
        context.veloDataStore.edit { it[Keys.VAULT_AUTO_LOCK_SECONDS] = seconds.coerceIn(0, 3600) }
    }

    suspend fun setVaultFirstNoticeDismissed(dismissed: Boolean) {
        context.veloDataStore.edit { it[Keys.VAULT_FIRST_NOTICE_DISMISSED] = dismissed }
    }

    suspend fun setVaultPin(pin: String) {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val saltB64 = Base64.encodeToString(salt, Base64.NO_WRAP)
        val hash = hashPin(pin, salt)
        context.veloDataStore.edit { prefs ->
            prefs[Keys.VAULT_PIN_SALT] = saltB64
            prefs[Keys.VAULT_PIN_HASH] = hash
            prefs[Keys.VAULT_WRONG_PIN_ATTEMPTS] = 0
            prefs[Keys.VAULT_LOCKOUT_UNTIL_MS] = 0L
        }
    }

    suspend fun verifyVaultPin(pin: String): Boolean {
        val prefs = context.veloDataStore.data.first()
        val now = System.currentTimeMillis()
        val lockoutUntil = prefs[Keys.VAULT_LOCKOUT_UNTIL_MS] ?: 0L
        if (now < lockoutUntil) return false

        val saltB64 = prefs[Keys.VAULT_PIN_SALT] ?: return false
        val expectedHash = prefs[Keys.VAULT_PIN_HASH] ?: return false
        val salt = runCatching { Base64.decode(saltB64, Base64.NO_WRAP) }.getOrNull() ?: return false
        val actualHash = hashPin(pin, salt)
        val ok = MessageDigest.isEqual(actualHash.toByteArray(), expectedHash.toByteArray())
        context.veloDataStore.edit { p ->
            if (ok) {
                p[Keys.VAULT_WRONG_PIN_ATTEMPTS] = 0
                p[Keys.VAULT_LOCKOUT_UNTIL_MS] = 0L
            } else {
                val attempts = (p[Keys.VAULT_WRONG_PIN_ATTEMPTS] ?: 0) + 1
                p[Keys.VAULT_WRONG_PIN_ATTEMPTS] = attempts
                if (attempts >= 5) {
                    val multiplier = (1 shl ((attempts - 5).coerceAtMost(3)))
                    val lockoutMs = (30_000L * multiplier).coerceAtMost(300_000L)
                    p[Keys.VAULT_LOCKOUT_UNTIL_MS] = now + lockoutMs
                }
            }
        }
        return ok
    }

    suspend fun getVaultLockoutRemainingMs(): Long {
        val prefs = context.veloDataStore.data.first()
        val until = prefs[Keys.VAULT_LOCKOUT_UNTIL_MS] ?: 0L
        return (until - System.currentTimeMillis()).coerceAtLeast(0L)
    }

    suspend fun clearVaultPin() {
        context.veloDataStore.edit { prefs ->
            prefs.remove(Keys.VAULT_PIN_HASH)
            prefs.remove(Keys.VAULT_PIN_SALT)
            prefs[Keys.VAULT_WRONG_PIN_ATTEMPTS] = 0
            prefs[Keys.VAULT_LOCKOUT_UNTIL_MS] = 0L
        }
    }

    suspend fun saveEqualizer(state: EqualizerUiState) {
        context.veloDataStore.edit { prefs ->
            prefs[Keys.EQ_ENABLED] = state.enabled
            prefs[Keys.EQ_PRESET] = state.presetName
            prefs[Keys.EQ_BANDS] = state.bandLevelsDb.joinToString(",")
            prefs[Keys.BASS_BOOST] = state.bassBoost.coerceIn(0, 1000)
            prefs[Keys.VIRTUALIZER] = state.virtualizer.coerceIn(0, 1000)
            prefs[Keys.PREAMP_DB] = state.preampDb.coerceIn(-12f, 12f)
            prefs[Keys.REVERB_PRESET] = state.reverbPreset.name
            prefs[Keys.REVERB_STRENGTH] = state.reverbStrength.coerceIn(0, 1000)
            prefs[Keys.VOICE_CLARITY] = state.voiceClarity
            prefs[Keys.NIGHT_MODE] = state.nightMode
            prefs[Keys.VOLUME_BOOST] = state.volumeBoostPercent.coerceIn(0, 300)
            prefs[Keys.EQ_STEREO_BALANCE] = state.stereoBalance.coerceIn(-1f, 1f)
            prefs[Keys.EQ_MONO_ENABLED] = state.monoEnabled
            prefs[Keys.EQ_VOCAL_REDUCE] = state.vocalReduceEnabled
            prefs[Keys.EQ_LOUDNESS_GAIN_MB] = state.loudnessEnhancerGainMb.coerceIn(0, 1200)
            prefs[Keys.EQ_PER_MEDIA_MEMORY] = state.perMediaMemoryEnabled
        }
    }

    suspend fun saveCustomEqPresets(presets: List<CustomEqPreset>) {
        val arr = org.json.JSONArray()
        presets.take(40).forEach { p ->
            val obj = org.json.JSONObject()
            obj.put("id", p.id)
            obj.put("name", p.name)
            obj.put("bands", p.bandLevelsDb.joinToString(","))
            obj.put("bass", p.bassBoost)
            obj.put("virt", p.virtualizer)
            obj.put("preamp", p.preampDb.toDouble())
            obj.put("reverb", p.reverbPreset.name)
            obj.put("reverbStrength", p.reverbStrength.coerceIn(0, 1000))
            obj.put("loudnessMb", p.loudnessEnhancerGainMb)
            obj.put("balance", p.stereoBalance.toDouble())
            obj.put("mono", p.monoEnabled)
            obj.put("vocalReduce", p.vocalReduceEnabled)
            arr.put(obj)
        }
        context.veloDataStore.edit { it[Keys.EQ_CUSTOM_PRESETS_JSON] = arr.toString() }
    }

    suspend fun savePerMediaEqMemoryEntry(key: String, presetNameOrBands: String) {
        if (key.isBlank()) return
        context.veloDataStore.edit { prefs ->
            val map = parsePerMediaEqJson(prefs[Keys.EQ_MEDIA_MEMORY_JSON].orEmpty()).toMutableMap()
            map[key] = presetNameOrBands
            // Cap size cleanly so DataStore never grows unbounded
            while (map.size > 120) {
                val firstKey = map.keys.firstOrNull() ?: break
                map.remove(firstKey)
            }
            val obj = org.json.JSONObject()
            map.forEach { (k, v) -> obj.put(k, v) }
            prefs[Keys.EQ_MEDIA_MEMORY_JSON] = obj.toString()
        }
    }

    private fun parseCustomEqPresetsJson(raw: String): List<CustomEqPreset> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = org.json.JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val bands = o.optString("bands")
                        .split(",")
                        .mapNotNull { it.toFloatOrNull() }
                        .takeIf { it.size == EqualizerPresets.BandCount }
                        ?: List(EqualizerPresets.BandCount) { 0f }
                    val rev = runCatching {
                        ReverbPreset.valueOf(o.optString("reverb", ReverbPreset.NONE.name))
                    }.getOrDefault(ReverbPreset.NONE)
                    add(
                        CustomEqPreset(
                            id = o.optString("id", "custom_$i"),
                            name = o.optString("name", "Custom ${i + 1}"),
                            bandLevelsDb = bands,
                            bassBoost = o.optInt("bass", 0).coerceIn(0, 1000),
                            virtualizer = o.optInt("virt", 0).coerceIn(0, 1000),
                            preampDb = o.optDouble("preamp", 0.0).toFloat().coerceIn(-12f, 12f),
                            reverbPreset = rev,
                            reverbStrength = o.optInt("reverbStrength", 550).coerceIn(0, 1000),
                            loudnessEnhancerGainMb = o.optInt("loudnessMb", 0).coerceIn(0, 1200),
                            stereoBalance = o.optDouble("balance", 0.0).toFloat().coerceIn(-1f, 1f),
                            monoEnabled = o.optBoolean("mono", false),
                            vocalReduceEnabled = o.optBoolean("vocalReduce", false),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun parsePerMediaEqJson(raw: String): Map<String, String> {
        if (raw.isBlank()) return emptyMap()
        return runCatching {
            val obj = org.json.JSONObject(raw)
            val map = LinkedHashMap<String, String>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                map[k] = obj.optString(k)
            }
            map
        }.getOrDefault(emptyMap())
    }

    suspend fun getLastSuccessfulPlaybackMs(): Long {
        return context.veloDataStore.data.first()[Keys.LAST_SUCCESSFUL_PLAYBACK_MS] ?: 0L
    }

    suspend fun setLastSuccessfulPlaybackMs(timestampMs: Long) {
        context.veloDataStore.edit { it[Keys.LAST_SUCCESSFUL_PLAYBACK_MS] = timestampMs }
    }

    suspend fun setSafeModeEnabled(enabled: Boolean) {
        context.veloDataStore.edit { it[Keys.SAFE_MODE_ENABLED] = enabled }
    }

    suspend fun enableSafeModeAndDisableHeavyFeatures() {
        context.veloDataStore.edit { prefs ->
            prefs[Keys.SAFE_MODE_ENABLED] = true
            prefs[Keys.VISUALIZER_ENABLED] = false
            prefs[Keys.CROSSFADE_ENABLED] = false
            prefs[Keys.VOICE_CLARITY] = false
            prefs[Keys.NIGHT_MODE] = false
            val currentBoost = prefs[Keys.VOLUME_BOOST] ?: 100
            if (currentBoost > 100) {
                prefs[Keys.VOLUME_BOOST] = 100
            }
        }
    }

    suspend fun disableSafeModeAndRestoreDefaults(nowMs: Long) {
        context.veloDataStore.edit { prefs ->
            prefs[Keys.SAFE_MODE_ENABLED] = false
            prefs[Keys.LAST_SUCCESSFUL_PLAYBACK_MS] = nowMs
            prefs[Keys.VISUALIZER_ENABLED] = false
        }
    }

    suspend fun setWallpaperPattern(pattern: WallpaperPattern) {
        context.veloDataStore.edit { it[Keys.WALLPAPER_PATTERN] = pattern.name }
    }

    suspend fun setWallpaperIntensity(intensity: Float) {
        context.veloDataStore.edit { it[Keys.WALLPAPER_INTENSITY] = intensity.coerceIn(0.02f, 0.25f) }
    }

    suspend fun setWallpaperColorTint(tint: WallpaperColorTint) {
        context.veloDataStore.edit { it[Keys.WALLPAPER_COLOR_TINT] = tint.name }
    }

    suspend fun setGestureBrightnessEnabled(enabled: Boolean) {
        context.veloDataStore.edit { it[Keys.GESTURE_BRIGHTNESS_ENABLED] = enabled }
    }

    suspend fun setGestureVolumeEnabled(enabled: Boolean) {
        context.veloDataStore.edit { it[Keys.GESTURE_VOLUME_ENABLED] = enabled }
    }

    suspend fun setGestureSeekEnabled(enabled: Boolean) {
        context.veloDataStore.edit { it[Keys.GESTURE_SEEK_ENABLED] = enabled }
    }

    suspend fun setGesturePinchZoomEnabled(enabled: Boolean) {
        context.veloDataStore.edit { it[Keys.GESTURE_PINCH_ZOOM_ENABLED] = enabled }
    }

    suspend fun setGestureDoubleTapCenterPlayPause(enabled: Boolean) {
        context.veloDataStore.edit { it[Keys.GESTURE_DOUBLE_TAP_CENTER_PP] = enabled }
    }

    suspend fun setGestureDoubleTapSeekEnabled(enabled: Boolean) {
        context.veloDataStore.edit { it[Keys.GESTURE_DOUBLE_TAP_SEEK_ENABLED] = enabled }
    }

    suspend fun setGestureLongPressSpeedEnabled(enabled: Boolean) {
        context.veloDataStore.edit { it[Keys.GESTURE_LONG_PRESS_SPEED_ENABLED] = enabled }
    }

    suspend fun setGestureCenterSwipeEnabled(enabled: Boolean) {
        context.veloDataStore.edit { it[Keys.GESTURE_CENTER_SWIPE_ENABLED] = enabled }
    }

    suspend fun setGestureTripleTapEnabled(enabled: Boolean) {
        context.veloDataStore.edit { it[Keys.GESTURE_TRIPLE_TAP_ENABLED] = enabled }
    }

    suspend fun setGestureTwoFingerSpeedEnabled(enabled: Boolean) {
        context.veloDataStore.edit { it[Keys.GESTURE_TWO_FINGER_SPEED_ENABLED] = enabled }
    }

    suspend fun setGestureTwoFingerMuteEnabled(enabled: Boolean) {
        context.veloDataStore.edit { it[Keys.GESTURE_TWO_FINGER_MUTE_ENABLED] = enabled }
    }

    suspend fun setGestureSwipeDownMinimizeEnabled(enabled: Boolean) {
        context.veloDataStore.edit { it[Keys.GESTURE_SWIPE_DOWN_MINIMIZE_ENABLED] = enabled }
    }

    suspend fun setGestureAudioSwipeEnabled(enabled: Boolean) {
        context.veloDataStore.edit { it[Keys.GESTURE_AUDIO_SWIPE_ENABLED] = enabled }
    }

    suspend fun setGestureAudioLongPressQueueEnabled(enabled: Boolean) {
        context.veloDataStore.edit { it[Keys.GESTURE_AUDIO_LONG_PRESS_QUEUE_ENABLED] = enabled }
    }

    suspend fun setGestureSensitivity(sensitivity: Float) {
        context.veloDataStore.edit { it[Keys.GESTURE_SENSITIVITY] = sensitivity.coerceIn(0.5f, 2.0f) }
    }

    suspend fun setRememberBrightness(enabled: Boolean) {
        context.veloDataStore.edit { it[Keys.REMEMBER_BRIGHTNESS] = enabled }
    }

    suspend fun setSavedBrightness(brightness: Float) {
        context.veloDataStore.edit { it[Keys.SAVED_BRIGHTNESS] = brightness.coerceIn(0.02f, 1.0f) }
    }

    suspend fun setVideoNightModeEnabled(enabled: Boolean) {
        context.veloDataStore.edit { it[Keys.VIDEO_NIGHT_MODE_ENABLED] = enabled }
    }

    suspend fun setVideoNightModeIntensity(intensity: Float) {
        context.veloDataStore.edit { it[Keys.VIDEO_NIGHT_MODE_INTENSITY] = intensity.coerceIn(0f, 1f) }
    }

    suspend fun setVideoNightModeGesture(gesture: VideoNightModeGesture) {
        context.veloDataStore.edit { it[Keys.VIDEO_NIGHT_MODE_GESTURE] = gesture.name }
    }

    suspend fun setAppThemeId(themeId: String) {
        context.veloDataStore.edit {
            it[Keys.APP_THEME_ID] = themeId
            it[Keys.DEFAULT_THEME_ROYAL_MIGRATED_V1] = true
        }
    }

    suspend fun migrateLegacyGreenDefaultIfNeeded() {
        context.veloDataStore.edit { prefs ->
            if (prefs[Keys.DEFAULT_THEME_ROYAL_MIGRATED_V1] != true) {
                val current = prefs[Keys.APP_THEME_ID]
                if (current == null || current == "MADINAH_EMERALD") {
                    prefs[Keys.APP_THEME_ID] = "OTTOMAN_ROYAL"
                }
                prefs[Keys.DEFAULT_THEME_ROYAL_MIGRATED_V1] = true
            }
        }
    }

    suspend fun setThemeFollowSystemLightDark(follow: Boolean) {
        context.veloDataStore.edit { it[Keys.THEME_FOLLOW_SYSTEM] = follow }
    }

    suspend fun setAutoIslamicThemeEnabled(enabled: Boolean) {
        context.veloDataStore.edit { it[Keys.AUTO_ISLAMIC_THEME] = enabled }
    }

    suspend fun setDismissedIslamicSuggestionKey(key: String) {
        context.veloDataStore.edit { it[Keys.DISMISSED_ISLAMIC_SUGGESTION] = key }
    }

    suspend fun setDeveloperOptionsUnlocked(unlocked: Boolean) {
        context.veloDataStore.edit { it[Keys.DEVELOPER_OPTIONS_UNLOCKED] = unlocked }
    }

    suspend fun setSlowMainThreadLogEnabled(enabled: Boolean) {
        context.veloDataStore.edit { it[Keys.SLOW_MAIN_THREAD_LOG_ENABLED] = enabled }
    }

    suspend fun setNextEpisodeAutoPlay(enabled: Boolean) {
        context.veloDataStore.edit { it[Keys.NEXT_EPISODE_AUTO_PLAY] = enabled }
    }

    suspend fun setShakeToSkipEnabled(enabled: Boolean) {
        context.veloDataStore.edit { it[Keys.SHAKE_TO_SKIP_ENABLED] = enabled }
    }

    suspend fun setAutoResumeOnHeadsetReconnect(enabled: Boolean) {
        context.veloDataStore.edit { it[Keys.AUTO_RESUME_HEADSET] = enabled }
    }

    suspend fun setAppLockEnabled(enabled: Boolean) {
        context.veloDataStore.edit { it[Keys.APP_LOCK_ENABLED] = enabled }
    }

    suspend fun setAppLockBiometricEnabled(enabled: Boolean) {
        context.veloDataStore.edit { it[Keys.APP_LOCK_BIOMETRIC_ENABLED] = enabled }
    }

    suspend fun setAppFlagSecureEnabled(enabled: Boolean) {
        context.veloDataStore.edit { it[Keys.APP_FLAG_SECURE_ENABLED] = enabled }
    }

    suspend fun setHistoryEnabled(enabled: Boolean) {
        context.veloDataStore.edit { it[Keys.HISTORY_ENABLED] = enabled }
    }

    suspend fun setAppLockPin(pin: String) {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val saltB64 = Base64.encodeToString(salt, Base64.NO_WRAP)
        val hash = hashAppLockPin(pin, salt)
        context.veloDataStore.edit { prefs ->
            prefs[Keys.APP_LOCK_PIN_SALT] = saltB64
            prefs[Keys.APP_LOCK_PIN_HASH] = hash
            prefs[Keys.APP_LOCK_WRONG_ATTEMPTS] = 0
            prefs[Keys.APP_LOCK_LOCKOUT_UNTIL_MS] = 0L
        }
    }

    suspend fun verifyAppLockPin(pin: String): Boolean {
        val prefs = context.veloDataStore.data.first()
        val now = System.currentTimeMillis()
        val lockoutUntil = prefs[Keys.APP_LOCK_LOCKOUT_UNTIL_MS] ?: 0L
        if (now < lockoutUntil) return false

        val saltB64 = prefs[Keys.APP_LOCK_PIN_SALT] ?: return false
        val expectedHash = prefs[Keys.APP_LOCK_PIN_HASH] ?: return false
        val salt = runCatching { Base64.decode(saltB64, Base64.NO_WRAP) }.getOrNull() ?: return false
        val actualHash = hashAppLockPin(pin, salt)
        val ok = MessageDigest.isEqual(actualHash.toByteArray(), expectedHash.toByteArray())
        context.veloDataStore.edit { p ->
            if (ok) {
                p[Keys.APP_LOCK_WRONG_ATTEMPTS] = 0
                p[Keys.APP_LOCK_LOCKOUT_UNTIL_MS] = 0L
            } else {
                val attempts = (p[Keys.APP_LOCK_WRONG_ATTEMPTS] ?: 0) + 1
                p[Keys.APP_LOCK_WRONG_ATTEMPTS] = attempts
                if (attempts >= 5) {
                    val multiplier = (1 shl ((attempts - 5).coerceAtMost(3)))
                    val lockoutMs = (30_000L * multiplier).coerceAtMost(300_000L)
                    p[Keys.APP_LOCK_LOCKOUT_UNTIL_MS] = now + lockoutMs
                }
            }
        }
        return ok
    }

    suspend fun getAppLockLockoutRemainingMs(): Long {
        val prefs = context.veloDataStore.data.first()
        val until = prefs[Keys.APP_LOCK_LOCKOUT_UNTIL_MS] ?: 0L
        return (until - System.currentTimeMillis()).coerceAtLeast(0L)
    }

    suspend fun clearAppLockPin() {
        context.veloDataStore.edit { prefs ->
            prefs.remove(Keys.APP_LOCK_PIN_HASH)
            prefs.remove(Keys.APP_LOCK_PIN_SALT)
            prefs[Keys.APP_LOCK_ENABLED] = false
            prefs[Keys.APP_LOCK_WRONG_ATTEMPTS] = 0
            prefs[Keys.APP_LOCK_LOCKOUT_UNTIL_MS] = 0L
        }
    }

    suspend fun resetSettingsToDefaults() {
        context.veloDataStore.edit { prefs ->
            val pinHash = prefs[Keys.VAULT_PIN_HASH]
            val pinSalt = prefs[Keys.VAULT_PIN_SALT]
            val bio = prefs[Keys.VAULT_BIOMETRIC_ENABLED]
            val appLockEnabled = prefs[Keys.APP_LOCK_ENABLED]
            val appLockHash = prefs[Keys.APP_LOCK_PIN_HASH]
            val appLockSalt = prefs[Keys.APP_LOCK_PIN_SALT]
            val appLockBio = prefs[Keys.APP_LOCK_BIOMETRIC_ENABLED]
            val lastOk = prefs[Keys.LAST_SUCCESSFUL_PLAYBACK_MS]
            prefs.clear()
            if (pinHash != null && pinSalt != null) {
                prefs[Keys.VAULT_PIN_HASH] = pinHash
                prefs[Keys.VAULT_PIN_SALT] = pinSalt
            }
            if (bio != null) prefs[Keys.VAULT_BIOMETRIC_ENABLED] = bio
            if (appLockHash != null && appLockSalt != null) {
                prefs[Keys.APP_LOCK_PIN_HASH] = appLockHash
                prefs[Keys.APP_LOCK_PIN_SALT] = appLockSalt
                if (appLockEnabled != null) prefs[Keys.APP_LOCK_ENABLED] = appLockEnabled
            }
            if (appLockBio != null) prefs[Keys.APP_LOCK_BIOMETRIC_ENABLED] = appLockBio
            if (lastOk != null) prefs[Keys.LAST_SUCCESSFUL_PLAYBACK_MS] = lastOk
        }
    }

    private fun hashPin(pin: String, salt: ByteArray): String {
        val md = MessageDigest.getInstance("SHA-256")
        md.update(salt)
        val digest = md.digest(pin.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(digest, Base64.NO_WRAP)
    }

    private fun hashAppLockPin(pin: String, salt: ByteArray): String {
        return runCatching {
            val spec = javax.crypto.spec.PBEKeySpec(pin.toCharArray(), salt, 12_000, 256)
            val skf = javax.crypto.SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            Base64.encodeToString(skf.generateSecret(spec).encoded, Base64.NO_WRAP)
        }.getOrElse {
            hashPin(pin, salt)
        }
    }
}
