package com.example.ui.screens

import android.os.SystemClock
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Policy
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.VeloPlayApp
import com.example.data.model.AppLanguage
import com.example.data.model.AudioPlayerStyle
import com.example.data.model.DecoderMode
import com.example.data.model.FontSizeScale
import com.example.data.model.HdrMode
import com.example.data.model.HudStyle
import com.example.data.model.PlaybackPreferences
import com.example.data.model.SubtitleSettings
import com.example.data.model.ThemeMode
import com.example.data.model.VisualizerStyle
import com.example.player.DiagnosticsHelper
import com.example.player.DiagnosticsSnapshot
import com.example.player.RecompDiagnostics
import com.example.player.VisualizerFrame
import com.example.ui.SelfTestState
import com.example.ui.components.PrivacyPolicyDialog
import com.example.ui.components.formatFileSize
import com.example.ui.theme.LocalAppTheme
import com.example.ui.theme.themedCardBorder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    themeMode: ThemeMode,
    subtitleSettings: SubtitleSettings,
    resumeEnabled: Boolean,
    defaultSpeed: Float,
    doubleTapSeekSec: Int,
    longPressSpeed: Float,
    useTextureView: Boolean,
    audioPlayerStyle: AudioPlayerStyle,
    visualizerEnabled: Boolean,
    visualizerStyle: VisualizerStyle,
    visualizerSensitivity: Float,
    visualizerFramesFlow: StateFlow<VisualizerFrame>,
    isScreenOn: Boolean,
    isPlaying: Boolean,
    playbackPrefs: PlaybackPreferences,
    crossfadeStatus: String,
    hasVaultPin: Boolean,
    vaultBiometricEnabled: Boolean,
    hasAppLockPin: Boolean = false,
    appLockBiometricEnabled: Boolean = true,
    onToggleAppLock: (Boolean) -> Unit = {},
    onToggleAppLockBiometric: (Boolean) -> Unit = {},
    onChangeAppLockPin: () -> Unit = {},
    onToggleAppFlagSecure: (Boolean) -> Unit = {},
    onToggleHistoryEnabled: (Boolean) -> Unit = {},
    onClearHistoryAndCache: () -> Unit = {},
    thumbnailCacheBytes: Long = 0L,
    cacheBreakdown: VeloPlayApp.CacheBreakdown = VeloPlayApp.CacheBreakdown(),
    bottomContentPadding: Dp,
    onOpenThemes: () -> Unit = {},
    onOpenEqualizer: () -> Unit = {},
    onToggleThemeFollowSystem: (Boolean) -> Unit = {},
    onSelectFontSizeScale: (FontSizeScale) -> Unit = {},
    onToggleBoldText: (Boolean) -> Unit = {},
    onToggleShowTabLabels: (Boolean) -> Unit = {},
    onSelectAppLanguage: (AppLanguage) -> Unit = {},
    onSelectHdrMode: (HdrMode) -> Unit = {},
    onSelectDecoderMode: (DecoderMode) -> Unit,
    onSelectHudStyle: (HudStyle) -> Unit,
    onToggleGestureBrightness: (Boolean) -> Unit = {},
    onToggleGestureVolume: (Boolean) -> Unit = {},
    onToggleGestureSeek: (Boolean) -> Unit = {},
    onToggleGesturePinchZoom: (Boolean) -> Unit = {},
    onToggleGestureDoubleTapCenter: (Boolean) -> Unit = {},
    onToggleGestureDoubleTapSeek: (Boolean) -> Unit = {},
    onToggleGestureLongPressSpeed: (Boolean) -> Unit = {},
    onToggleGestureCenterSwipe: (Boolean) -> Unit = {},
    onToggleGestureTripleTap: (Boolean) -> Unit = {},
    onToggleGestureTwoFingerSpeed: (Boolean) -> Unit = {},
    onToggleGestureTwoFingerMute: (Boolean) -> Unit = {},
    onToggleGestureSwipeDownMinimize: (Boolean) -> Unit = {},
    onToggleGestureAudioSwipe: (Boolean) -> Unit = {},
    onToggleGestureAudioLongPressQueue: (Boolean) -> Unit = {},
    onGestureSensitivityChange: (Float) -> Unit = {},
    onToggleRememberBrightness: (Boolean) -> Unit = {},
    onToggleVideoNightMode: (Boolean) -> Unit = {},
    onVideoNightModeIntensityChange: (Float) -> Unit = {},
    onSelectVideoNightModeGesture: (com.example.data.model.VideoNightModeGesture) -> Unit = {},
    onToggleShowHiddenFiles: (Boolean) -> Unit,
    onToggleBackgroundAudio: (Boolean) -> Unit = {},
    onToggleReplayGain: (Boolean) -> Unit = {},
    onToggleVisualizer: (Boolean) -> Unit,
    onSelectVisualizerStyle: (VisualizerStyle) -> Unit,
    onVisualizerSensitivityChange: (Float) -> Unit,
    onTogglePlayWithOtherApps: (Boolean) -> Unit,
    onToggleGapless: (Boolean) -> Unit,
    onToggleCrossfade: (Boolean) -> Unit,
    onCrossfadeDurationChange: (Int) -> Unit,
    onToggleCustomVolumeHud: (Boolean) -> Unit,
    onToggleShowClock: (Boolean) -> Unit,
    onSubtitleSizeChange: (Float) -> Unit,
    onSubtitleOpacityChange: (Float) -> Unit,
    onToggleResume: (Boolean) -> Unit,
    onDefaultSpeedChange: (Float) -> Unit,
    onDoubleTapSeekChange: (Int) -> Unit,
    onLongPressSpeedChange: (Float) -> Unit,
    onToggleTextureView: (Boolean) -> Unit,
    onSelectAudioPlayerStyle: (AudioPlayerStyle) -> Unit,
    onSetupVaultPin: () -> Unit,
    onToggleVaultBiometric: (Boolean) -> Unit,
    onClearVaultPin: () -> Unit,
    vaultFlagSecureEnabled: Boolean = false,
    vaultAutoLockSeconds: Int = 0,
    onToggleVaultFlagSecure: (Boolean) -> Unit = {},
    onSelectVaultAutoLockSeconds: (Int) -> Unit = {},
    onOpenVault: () -> Unit = {},
    onExportVaultBackup: () -> Unit = {},
    onImportVaultBackup: () -> Unit = {},
    onClearThumbnailCache: () -> Unit = {},
    onPruneOrphanLibrary: () -> Unit = {},
    onResetSettingsToDefaults: () -> Unit = {},
    safeModeEnabled: Boolean = false,
    onToggleSafeMode: (Boolean) -> Unit = {},
    diagnosticsSnapshot: DiagnosticsSnapshot? = null,
    selfTestState: SelfTestState = SelfTestState.Idle,
    onRunPlaybackSelfTest: () -> Unit = {},
    onCopyDiagnosticsReport: (String) -> Unit = {},
    onSetDeveloperOptionsUnlocked: (Boolean) -> Unit = {},
    onToggleSlowMainThreadLog: (Boolean) -> Unit = {},
    onToggleNextEpisodeAutoPlay: (Boolean) -> Unit = {},
    onToggleShakeToSkip: (Boolean) -> Unit = {},
    onToggleAutoResumeHeadset: (Boolean) -> Unit = {},
    onOpenNetworkStream: () -> Unit = {},
    onImportM3u: () -> Unit = {},
    onExportM3u: () -> Unit = {},
    onOpenHistory: () -> Unit = {},
    onOpenRecycleBin: () -> Unit = {},
    onOpenDuplicateFinder: () -> Unit = {},
    onOpenCarMode: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    RecompDiagnostics.record("SettingsScreen")
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val activeTheme = LocalAppTheme.current
    val coroutineScope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val hdrSupported = remember(context) { com.example.ui.util.isDeviceHdrSupported(context) }
    var searchQuery by remember { mutableStateOf("") }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf(false) }
    var showClearHistoryCacheDialog by remember { mutableStateOf(false) }
    var showDiagnosticsDialog by remember { mutableStateOf(false) }
    var versionTapCount by remember { mutableIntStateOf(0) }
    var lastVersionTapMs by remember { mutableLongStateOf(0L) }

    val searchIndex = remember(
        activeTheme.name,
        hdrSupported,
        playbackPrefs.videoNightModeEnabled,
        playbackPrefs.videoNightModeGesture,
    ) {
        listOf(
            SettingsSearchEntry("Themes / تھیمز", "Change app colors and theme: ${activeTheme.name}", 0, Icons.Rounded.Palette, onOpenThemes),
            SettingsSearchEntry("Follow System Dark / Light", "Automatically switch dark and light theme", 0, Icons.Rounded.Palette),
            SettingsSearchEntry("Font Size / فونٹ سائز", "Adjust text scaling across the app", 0, Icons.Rounded.Palette),
            SettingsSearchEntry("Bold Text / بولڈ متن", "Make text heavier and easier to read", 0, Icons.Rounded.Palette),
            SettingsSearchEntry("Show Bottom Tab Labels", "Show or hide labels under bottom navigation icons", 0, Icons.Rounded.Palette),
            SettingsSearchEntry("Resume Playback", "Continue videos and audio from last position", 1, Icons.Rounded.PlayArrow),
            SettingsSearchEntry("Background Audio", "Keep playing audio when leaving the app", 1, Icons.Rounded.PlayArrow),
            SettingsSearchEntry("Play With Other Apps", "Mix audio instead of pausing other apps", 1, Icons.Rounded.PlayArrow),
            SettingsSearchEntry("Gapless Playback", "Smooth transition between songs with no silence", 1, Icons.Rounded.PlayArrow),
            SettingsSearchEntry("Crossfade", "Blend ending and starting tracks smoothly", 1, Icons.Rounded.PlayArrow),
            SettingsSearchEntry("Auto-play Next Episode", "Automatically start the next video in folder", 1, Icons.Rounded.PlayArrow),
            SettingsSearchEntry("Show Clock in Fullscreen", "Display current time during fullscreen video", 1, Icons.Rounded.PlayArrow),
            SettingsSearchEntry("Video Decoder", "Choose HW+ Auto, Hardware, or Software decoding", 1, Icons.Rounded.PlayArrow),
            SettingsSearchEntry(
                "HDR Mode",
                if (hdrSupported) "Control HDR display output and tone mapping" else "اس آلے پر HDR سپورٹ نہیں",
                1,
                Icons.Rounded.PlayArrow,
            ),
            SettingsSearchEntry("Audio Player Style", "Switch album art, disc, minimal or spectrum layout", 1, Icons.Rounded.PlayArrow),
            SettingsSearchEntry("گیسٹرز (Gestures)", "والیم اور برائٹنیس، نائٹ موڈ، ڈبل ٹیپ سیک اور اسپیڈ گیسٹرز", 2, Icons.Rounded.TouchApp),
            SettingsSearchEntry("ویڈیو نائٹ موڈ (Night Mode)", "Warm blue-light filter, intensity slider (0–100%), and edge swipe gesture", 2, Icons.Rounded.Bedtime),
            SettingsSearchEntry("Night Mode Gesture / نائٹ موڈ گیسٹر", "Configure right edge swipe, left edge swipe, or off", 2, Icons.Rounded.Bedtime),
            SettingsSearchEntry("Double-Tap Seek / ڈبل ٹیپ", "Seconds skipped on double tap (5s, 10s, 15s, 30s)", 2, Icons.Rounded.TouchApp),
            SettingsSearchEntry("Long-Press Speed", "Temporary hold playback speed (1.5x to 4x)", 2, Icons.Rounded.TouchApp),
            SettingsSearchEntry("Left Swipe Brightness / برائٹنیس", "Adjust screen brightness by dragging left side", 2, Icons.Rounded.TouchApp),
            SettingsSearchEntry("Right Swipe Volume & Boost / والیم", "Adjust volume and boost by dragging right side", 2, Icons.Rounded.TouchApp),
            SettingsSearchEntry("Horizontal Swipe Seek", "Drag horizontally to seek forward or backward", 2, Icons.Rounded.TouchApp),
            SettingsSearchEntry("Pinch to Zoom", "Zoom and pan video using two fingers", 2, Icons.Rounded.TouchApp),
            SettingsSearchEntry("Remember Brightness", "Restore last video brightness automatically", 2, Icons.Rounded.TouchApp),
            SettingsSearchEntry("Gesture Sensitivity", "Adjust swipe responsiveness for gestures", 2, Icons.Rounded.TouchApp),
            SettingsSearchEntry("Equalizer & 300% Boost / ایکویلائزر", "Open equalizer, bass boost, and audio effects", 3, Icons.Rounded.Equalizer, onOpenEqualizer),
            SettingsSearchEntry("ReplayGain", "Normalize track loudness automatically", 3, Icons.Rounded.GraphicEq),
            SettingsSearchEntry("Audio Visualizer", "Animated music spectrum visualizer style", 3, Icons.Rounded.GraphicEq),
            SettingsSearchEntry("Subtitles / سب ٹائٹلز", "Subtitle font size and background opacity", 4, Icons.Rounded.Subtitles),
            SettingsSearchEntry("Show Hidden Files & Folders / چھپی فائلیں", "Scan hidden folders and dot files", 5, Icons.Rounded.Storage),
            SettingsSearchEntry("Clear Cache / کیشے صاف کریں", "Free space used by thumbnails and waveform cache", 5, Icons.Rounded.Storage),
            SettingsSearchEntry("Private Vault / پرائیویٹ ویلٹ", "Open encrypted vault protected by PIN or fingerprint", 6, Icons.Rounded.Lock, onOpenVault),
            SettingsSearchEntry("App Lock (PIN / Biometric) / ایپ لاک", "Lock app on launch with PIN or fingerprint", 6, Icons.Rounded.Lock),
            SettingsSearchEntry("Hide Screen in Recents (FLAG_SECURE)", "Blur or black out app preview in recent apps", 6, Icons.Rounded.Lock),
            SettingsSearchEntry("Disable History / ہسٹری بند کریں", "Stop recording watch and play history", 6, Icons.Rounded.Lock),
            SettingsSearchEntry("Clear History & Cache / ہسٹری صاف کریں", "Delete playback history and temporary caches", 6, Icons.Rounded.DeleteSweep),
            SettingsSearchEntry("Language / زبان", "Switch app display language", 7, Icons.Rounded.Language),
        )
    }

    val filteredSearchResults = remember(searchQuery, searchIndex) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) emptyList()
        else searchIndex.filter { entry ->
            entry.title.lowercase().contains(q) || entry.description.lowercase().contains(q)
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        com.example.ui.theme.VeloSharedTopBar(
            title = stringResource(R.string.nav_settings),
            showLogo = true,
        )

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = {
                Text(
                    text = "سیٹنگز تلاش کریں...",
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = "تلاش",
                    tint = MaterialTheme.colorScheme.primary,
                )
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(
                        onClick = { searchQuery = "" },
                        modifier = Modifier.testTag("settings_search_clear_btn"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "کلیئر کریں",
                        )
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .testTag("settings_search_input"),
        )

        if (searchQuery.isNotBlank()) {
            if (filteredSearchResults.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(36.dp),
                        )
                        Text(
                            text = "کوئی سیٹنگ نہیں ملی",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 6.dp,
                        bottom = bottomContentPadding + 16.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(filteredSearchResults, key = { "${it.sectionIndex}_${it.title}" }) { entry ->
                        Surface(
                            onClick = {
                                searchQuery = ""
                                if (entry.directAction != null) {
                                    entry.directAction.invoke()
                                } else {
                                    coroutineScope.launch {
                                        listState.animateScrollToItem(entry.sectionIndex)
                                    }
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(
                                    imageVector = entry.icon,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = entry.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = entry.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        } else {
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = bottomContentPadding + 16.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 1. Appearance
            item(key = "group_appearance", contentType = "settings_section") {
                SettingsSectionCard(
                    icon = Icons.Rounded.Palette,
                    title = "Appearance",
                    testTag = "settings_card_appearance",
                ) {
                    SettingsActionRow(
                        title = "Themes: ${activeTheme.name}",
                        onClick = onOpenThemes,
                        testTag = "settings_open_themes_btn",
                    )
                    if (activeTheme.supportsLightDarkVariant) {
                        SettingsDivider()
                        SettingsSwitchRow(
                            title = "Follow System Dark / Light",
                            checked = playbackPrefs.themeFollowSystemLightDark,
                            onCheckedChange = onToggleThemeFollowSystem,
                            testTag = "switch_theme_follow_system",
                        )
                    }
                    SettingsDivider()
                    SettingsOptionLabel("Font Size")
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        FontSizeScale.entries.forEach { scale ->
                            FilterChip(
                                selected = playbackPrefs.fontSizeScale == scale,
                                onClick = { onSelectFontSizeScale(scale) },
                                label = { Text(scale.label, fontWeight = FontWeight.Bold) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("font_size_${scale.name.lowercase()}"),
                            )
                        }
                    }
                    SettingsDivider()
                    SettingsSwitchRow(
                        title = "Bold Text",
                        checked = playbackPrefs.boldTextEnabled,
                        onCheckedChange = onToggleBoldText,
                        testTag = "switch_bold_text",
                    )
                    SettingsDivider()
                    SettingsSwitchRow(
                        title = "Show Bottom Tab Labels",
                        checked = playbackPrefs.showTabLabels,
                        onCheckedChange = onToggleShowTabLabels,
                        testTag = "switch_show_tab_labels",
                    )
                }
            }

            // 2. Playback
            item(key = "group_playback", contentType = "settings_section") {
                SettingsSectionCard(
                    icon = Icons.Rounded.PlayArrow,
                    title = "Playback",
                    testTag = "settings_card_playback",
                ) {
                    SettingsSwitchRow(
                        title = "Resume Playback",
                        checked = resumeEnabled,
                        onCheckedChange = onToggleResume,
                        testTag = "switch_resume",
                    )
                    SettingsDivider()
                    SettingsSwitchRow(
                        title = "Background Audio",
                        checked = playbackPrefs.backgroundAudioEnabled,
                        onCheckedChange = onToggleBackgroundAudio,
                        testTag = "switch_background_audio",
                    )
                    SettingsDivider()
                    SettingsSwitchRow(
                        title = "Play With Other Apps",
                        checked = playbackPrefs.playWithOtherApps,
                        onCheckedChange = onTogglePlayWithOtherApps,
                        testTag = "switch_play_with_other_apps",
                    )
                    SettingsDivider()
                    SettingsSwitchRow(
                        title = "Gapless Playback",
                        checked = playbackPrefs.gaplessPlayback,
                        onCheckedChange = onToggleGapless,
                        testTag = "switch_gapless",
                    )
                    SettingsDivider()
                    SettingsSwitchRow(
                        title = "Crossfade",
                        checked = playbackPrefs.crossfadeEnabled,
                        onCheckedChange = onToggleCrossfade,
                        testTag = "switch_crossfade",
                    )
                    if (playbackPrefs.crossfadeEnabled) {
                        Spacer(Modifier.height(6.dp))
                        SettingsOptionLabel("Crossfade: ${playbackPrefs.crossfadeDurationSec}s")
                        Slider(
                            value = playbackPrefs.crossfadeDurationSec.toFloat(),
                            onValueChange = { onCrossfadeDurationChange(it.roundToInt()) },
                            valueRange = 1f..10f,
                            steps = 8,
                        )
                    }
                    SettingsDivider()
                    SettingsSwitchRow(
                        title = "Auto-play Next Episode",
                        checked = playbackPrefs.nextEpisodeAutoPlay,
                        onCheckedChange = onToggleNextEpisodeAutoPlay,
                        testTag = "switch_next_episode_auto",
                    )
                    SettingsDivider()
                    SettingsSwitchRow(
                        title = "Show Clock in Fullscreen",
                        checked = playbackPrefs.showClockInFullscreen,
                        onCheckedChange = onToggleShowClock,
                    )
                    SettingsDivider()
                    SettingsOptionLabel("Default Speed: ${"%.2f".format(defaultSpeed)}x")
                    Slider(
                        value = defaultSpeed,
                        onValueChange = { onDefaultSpeedChange((it * 20f).roundToInt() / 20f) },
                        valueRange = 0.5f..2.0f,
                        steps = 29,
                    )
                    SettingsDivider()
                    SettingsOptionLabel("Video Decoder")
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        DecoderMode.entries.forEach { mode ->
                            FilterChip(
                                selected = playbackPrefs.decoderMode == mode,
                                onClick = { onSelectDecoderMode(mode) },
                                label = { Text(mode.label, fontWeight = FontWeight.Bold) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("decoder_${mode.name.lowercase()}"),
                            )
                        }
                    }
                    SettingsDivider()
                    SettingsOptionLabel("HDR Mode")
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        HdrMode.entries.forEach { mode ->
                            FilterChip(
                                selected = hdrSupported && playbackPrefs.hdrMode == mode,
                                enabled = hdrSupported,
                                onClick = { if (hdrSupported) onSelectHdrMode(mode) },
                                label = { Text(mode.label, fontWeight = FontWeight.Bold) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("hdr_mode_${mode.name.lowercase()}"),
                            )
                        }
                    }
                    if (!hdrSupported) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "اس آلے پر HDR سپورٹ نہیں",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.testTag("hdr_not_supported_label"),
                        )
                    }
                    SettingsDivider()
                    SettingsOptionLabel("Audio Player Style")
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        AudioPlayerStyle.entries.forEach { style ->
                            FilterChip(
                                selected = audioPlayerStyle == style,
                                onClick = { onSelectAudioPlayerStyle(style) },
                                label = { Text(style.label, fontWeight = FontWeight.Bold) },
                                modifier = Modifier.heightIn(min = 48.dp),
                            )
                        }
                    }
                }
            }

            // 3. گیسٹرز (Gestures)
            item(key = "group_gestures", contentType = "settings_section") {
                SettingsSectionCard(
                    icon = Icons.Rounded.TouchApp,
                    title = "گیسٹرز",
                    testTag = "settings_card_gestures",
                ) {
                    val volBrightOn = playbackPrefs.gestureBrightnessEnabled || playbackPrefs.gestureVolumeEnabled
                    SettingsSwitchRow(
                        title = "والیم اور برائٹنیس (انگلی سے)",
                        subtitle = "بائیں طرف سوائپ سے روشنی اور دائیں طرف سوائپ سے آواز بدلیں",
                        checked = volBrightOn,
                        onCheckedChange = { enabled ->
                            onToggleGestureBrightness(enabled)
                            onToggleGestureVolume(enabled)
                        },
                        testTag = "switch_gesture_volume_brightness",
                    )
                    SettingsDivider()
                    val nightGestureOn = playbackPrefs.videoNightModeGesture != com.example.data.model.VideoNightModeGesture.OFF
                    SettingsSwitchRow(
                        title = "نائٹ موڈ",
                        subtitle = "کنارے پر اوپر سے نیچے سوائپ کر کے نائٹ موڈ کی شدت بدلیں",
                        checked = nightGestureOn,
                        onCheckedChange = { enabled ->
                            onSelectVideoNightModeGesture(
                                if (enabled) com.example.data.model.VideoNightModeGesture.RIGHT_EDGE_SWIPE
                                else com.example.data.model.VideoNightModeGesture.OFF,
                            )
                        },
                        testTag = "switch_gesture_night_mode_master",
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        com.example.data.model.VideoNightModeGesture.entries.forEach { gesture ->
                            FilterChip(
                                selected = playbackPrefs.videoNightModeGesture == gesture,
                                onClick = { onSelectVideoNightModeGesture(gesture) },
                                label = { Text(gesture.urduLabel, fontWeight = FontWeight.Bold) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("night_gesture_${gesture.name.lowercase()}"),
                            )
                        }
                    }
                    SettingsDivider()
                    SettingsSwitchRow(
                        title = "ڈبل ٹیپ سیک (${doubleTapSeekSec} سیکنڈ)",
                        subtitle = "ویڈیو کے بائیں یا دائیں دو بار ٹیپ کر کے آگے یا پیچھے جائیں",
                        checked = playbackPrefs.gestureDoubleTapSeekEnabled,
                        onCheckedChange = onToggleGestureDoubleTapSeek,
                        testTag = "switch_gesture_double_tap_seek",
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(5, 10, 15, 30).forEach { sec ->
                            FilterChip(
                                selected = doubleTapSeekSec == sec,
                                onClick = { onDoubleTapSeekChange(sec) },
                                label = { Text("${sec}s", fontWeight = FontWeight.Bold) },
                                modifier = Modifier.heightIn(min = 48.dp),
                            )
                        }
                    }
                    SettingsDivider()
                    SettingsSwitchRow(
                        title = "اسپیڈ (دبا کر رکھنا)",
                        subtitle = "اسکرین دبا کر رکھنے سے عارضی تیز رفتار پلے بیک چلائیں",
                        checked = playbackPrefs.gestureLongPressSpeedEnabled,
                        onCheckedChange = onToggleGestureLongPressSpeed,
                        testTag = "switch_gesture_long_press_speed",
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(1.5f, 2f, 3f, 4f).forEach { speed ->
                            FilterChip(
                                selected = abs(longPressSpeed - speed) < 0.05f,
                                onClick = { onLongPressSpeedChange(speed) },
                                label = { Text("${if (speed % 1f == 0f) speed.toInt() else speed}x", fontWeight = FontWeight.Bold) },
                                modifier = Modifier.heightIn(min = 48.dp),
                            )
                        }
                    }

                    SettingsDivider()
                    SettingsSwitchRow(
                        title = "ویڈیو نائٹ موڈ (Night Mode)",
                        subtitle = "گرم فلٹر اور ہلکا اندھیرا آن یا بند کریں",
                        checked = playbackPrefs.videoNightModeEnabled,
                        onCheckedChange = onToggleVideoNightMode,
                        testTag = "switch_video_night_mode",
                    )
                    SettingsOptionLabel("نائٹ موڈ شدت: ${(playbackPrefs.videoNightModeIntensity * 100).roundToInt()}%")
                    Slider(
                        value = playbackPrefs.videoNightModeIntensity.coerceIn(0f, 1f),
                        onValueChange = onVideoNightModeIntensityChange,
                        valueRange = 0f..1f,
                        modifier = Modifier.testTag("slider_video_night_mode_intensity"),
                    )

                    SettingsDivider()
                    SettingsOptionLabel("مزید گیسٹرز")
                    Spacer(Modifier.height(4.dp))
                    SettingsSwitchRow(
                        title = "Left Swipe Brightness",
                        checked = playbackPrefs.gestureBrightnessEnabled,
                        onCheckedChange = onToggleGestureBrightness,
                    )
                    SettingsDivider()
                    SettingsSwitchRow(
                        title = "Right Swipe Volume & Boost",
                        checked = playbackPrefs.gestureVolumeEnabled,
                        onCheckedChange = onToggleGestureVolume,
                    )
                    SettingsDivider()
                    SettingsSwitchRow(
                        title = "Horizontal Swipe Seek",
                        checked = playbackPrefs.gestureSeekEnabled,
                        onCheckedChange = onToggleGestureSeek,
                    )
                    SettingsDivider()
                    SettingsSwitchRow(
                        title = "Pinch to Zoom",
                        checked = playbackPrefs.gesturePinchZoomEnabled,
                        onCheckedChange = onToggleGesturePinchZoom,
                    )
                    SettingsDivider()
                    SettingsSwitchRow(
                        title = "Double-Tap Center Play / Pause",
                        checked = playbackPrefs.gestureDoubleTapCenterPlayPause,
                        onCheckedChange = onToggleGestureDoubleTapCenter,
                    )
                    SettingsDivider()
                    SettingsSwitchRow(
                        title = "Center Swipe Up / Down (Next / Previous)",
                        checked = playbackPrefs.gestureCenterSwipeEnabled,
                        onCheckedChange = onToggleGestureCenterSwipe,
                        testTag = "switch_gesture_center_swipe",
                    )
                    SettingsDivider()
                    SettingsSwitchRow(
                        title = "Triple-Tap (Aspect Ratio / 3× Seek)",
                        checked = playbackPrefs.gestureTripleTapEnabled,
                        onCheckedChange = onToggleGestureTripleTap,
                        testTag = "switch_gesture_triple_tap",
                    )
                    SettingsDivider()
                    SettingsSwitchRow(
                        title = "Two-Finger Swipe (Playback Speed)",
                        checked = playbackPrefs.gestureTwoFingerSpeedEnabled,
                        onCheckedChange = onToggleGestureTwoFingerSpeed,
                        testTag = "switch_gesture_two_finger_speed",
                    )
                    SettingsDivider()
                    SettingsSwitchRow(
                        title = "Two-Finger Double-Tap (Mute / Unmute)",
                        checked = playbackPrefs.gestureTwoFingerMuteEnabled,
                        onCheckedChange = onToggleGestureTwoFingerMute,
                        testTag = "switch_gesture_two_finger_mute",
                    )
                    SettingsDivider()
                    SettingsSwitchRow(
                        title = "Swipe Down to Minimize (Floating / Mini Player)",
                        checked = playbackPrefs.gestureSwipeDownMinimizeEnabled,
                        onCheckedChange = onToggleGestureSwipeDownMinimize,
                        testTag = "switch_gesture_swipe_down_minimize",
                    )
                    SettingsDivider()
                    SettingsSwitchRow(
                        title = "Audio Artwork Swipe (Next / Previous)",
                        checked = playbackPrefs.gestureAudioSwipeEnabled,
                        onCheckedChange = onToggleGestureAudioSwipe,
                        testTag = "switch_gesture_audio_swipe",
                    )
                    SettingsDivider()
                    SettingsSwitchRow(
                        title = "Audio Long-Press Artwork (Open Queue)",
                        checked = playbackPrefs.gestureAudioLongPressQueueEnabled,
                        onCheckedChange = onToggleGestureAudioLongPressQueue,
                        testTag = "switch_gesture_audio_lp_queue",
                    )
                    SettingsDivider()
                    SettingsSwitchRow(
                        title = "Remember Brightness",
                        checked = playbackPrefs.rememberBrightness,
                        onCheckedChange = onToggleRememberBrightness,
                    )
                    SettingsDivider()
                    SettingsOptionLabel("Sensitivity: ${(playbackPrefs.gestureSensitivity * 100).roundToInt()}%")
                    Slider(
                        value = playbackPrefs.gestureSensitivity,
                        onValueChange = onGestureSensitivityChange,
                        valueRange = 0.5f..1.8f,
                    )
                }
            }

            // 4. Audio (single Equalizer entry inside Settings > Audio)
            item(key = "group_audio", contentType = "settings_section") {
                SettingsSectionCard(
                    icon = Icons.Rounded.GraphicEq,
                    title = "Audio",
                    testTag = "settings_card_audio",
                ) {
                    SettingsActionRow(
                        title = "Equalizer & 300% Boost",
                        leadingIcon = Icons.Rounded.Equalizer,
                        onClick = onOpenEqualizer,
                        testTag = "settings_open_equalizer_btn",
                    )
                    SettingsDivider()
                    SettingsSwitchRow(
                        title = "ReplayGain",
                        checked = playbackPrefs.replayGainEnabled,
                        onCheckedChange = onToggleReplayGain,
                        testTag = "switch_replay_gain",
                    )
                    SettingsDivider()
                    SettingsSwitchRow(
                        title = "Audio Visualizer",
                        checked = visualizerEnabled,
                        onCheckedChange = onToggleVisualizer,
                        testTag = "switch_visualizer",
                    )
                    if (visualizerEnabled) {
                        Spacer(Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            VisualizerStyle.entries.forEach { style ->
                                FilterChip(
                                    selected = visualizerStyle == style,
                                    onClick = { onSelectVisualizerStyle(style) },
                                    label = { Text(style.label, fontWeight = FontWeight.Bold) },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                )
                            }
                        }
                    }
                }
            }

            // 5. Subtitles
            item(key = "group_subtitles", contentType = "settings_section") {
                SettingsSectionCard(
                    icon = Icons.Rounded.Subtitles,
                    title = "Subtitles",
                    testTag = "settings_card_subtitles",
                ) {
                    SettingsOptionLabel("Font Size: ${subtitleSettings.fontSizeSp.roundToInt()}sp")
                    Slider(
                        value = subtitleSettings.fontSizeSp,
                        onValueChange = onSubtitleSizeChange,
                        valueRange = 12f..36f,
                    )
                    SettingsDivider()
                    SettingsOptionLabel("Background Opacity: ${(subtitleSettings.bgOpacity * 100).roundToInt()}%")
                    Slider(
                        value = subtitleSettings.bgOpacity,
                        onValueChange = onSubtitleOpacityChange,
                        valueRange = 0f..1f,
                    )
                }
            }

            // 6. Storage & Library
            item(key = "group_library", contentType = "settings_section") {
                val totalCacheBytes = maxOf(thumbnailCacheBytes, cacheBreakdown.totalBytes)
                SettingsSectionCard(
                    icon = Icons.Rounded.Storage,
                    title = "Storage",
                    testTag = "settings_card_library",
                ) {
                    SettingsSwitchRow(
                        title = "Show Hidden Files & Folders",
                        checked = playbackPrefs.showHiddenFiles,
                        onCheckedChange = onToggleShowHiddenFiles,
                        testTag = "switch_show_hidden",
                    )
                    SettingsDivider()
                    DiagnosticRow("Thumbnail & Image Cache", formatFileSize(cacheBreakdown.thumbnailBytes).ifBlank { "0 KB" })
                    DiagnosticRow("Waveform Cache", formatFileSize(cacheBreakdown.waveformBytes).ifBlank { "0 KB" })
                    DiagnosticRow("Vault Temp Files", formatFileSize(cacheBreakdown.vaultTempBytes).ifBlank { "0 KB" })
                    DiagnosticRow("Editor Temp Files", formatFileSize(cacheBreakdown.editorTempBytes).ifBlank { "0 KB" })
                    Spacer(Modifier.height(6.dp))
                    SettingsActionRow(
                        title = "Clear Cache (${formatFileSize(totalCacheBytes).ifBlank { "0 KB" }})",
                        leadingIcon = Icons.Rounded.DeleteSweep,
                        onClick = onClearThumbnailCache,
                        testTag = "settings_clear_cache_btn",
                    )
                    SettingsDivider()
                    SettingsActionRow(
                        title = "Clean Orphan Library Entries",
                        leadingIcon = Icons.Rounded.RestartAlt,
                        onClick = onPruneOrphanLibrary,
                        testTag = "settings_prune_orphans_btn",
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Clearing cache never deletes your Private Vault files, playlists, or settings.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // 7. Privacy & Private Vault
            item(key = "group_privacy", contentType = "settings_section") {
                SettingsSectionCard(
                    icon = Icons.Rounded.Lock,
                    title = "Privacy & Private Vault",
                    testTag = "settings_card_privacy",
                ) {
                    SettingsActionRow(
                        title = "Open Private Vault",
                        leadingIcon = Icons.Rounded.Lock,
                        onClick = onOpenVault,
                        testTag = "settings_open_vault_btn",
                    )
                    SettingsDivider()
                    SettingsSwitchRow(
                        title = "App Lock (PIN / Biometric)",
                        checked = playbackPrefs.appLockEnabled && hasAppLockPin,
                        onCheckedChange = onToggleAppLock,
                        testTag = "switch_app_lock",
                    )
                    if (playbackPrefs.appLockEnabled && hasAppLockPin) {
                        Spacer(Modifier.height(4.dp))
                        SettingsSwitchRow(
                            title = "App Lock Biometric Unlock",
                            checked = appLockBiometricEnabled,
                            onCheckedChange = onToggleAppLockBiometric,
                            testTag = "switch_app_lock_biometric",
                        )
                        Spacer(Modifier.height(4.dp))
                        OutlinedButton(
                            onClick = onChangeAppLockPin,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("settings_app_lock_change_pin_btn"),
                        ) {
                            Text("Change App Lock PIN", fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                    SettingsDivider()
                    SettingsSwitchRow(
                        title = "Hide Screen in Recents (FLAG_SECURE)",
                        checked = playbackPrefs.appFlagSecureEnabled,
                        onCheckedChange = onToggleAppFlagSecure,
                        testTag = "switch_app_flag_secure",
                    )
                    Text(
                        text = "When enabled, Recents previews and screenshots are blocked app-wide. Private Vault always hides its screen automatically.",
                        style = MaterialTheme.typography.bodySmall,
                        color = activeTheme.colors.onSurfaceVariant,
                    )
                    SettingsDivider()
                    SettingsSwitchRow(
                        title = "Disable History",
                        checked = !playbackPrefs.historyEnabled,
                        onCheckedChange = { paused -> onToggleHistoryEnabled(!paused) },
                        testTag = "switch_disable_history",
                    )
                    SettingsDivider()
                    SettingsActionRow(
                        title = "Clear History & Cache",
                        leadingIcon = Icons.Rounded.DeleteSweep,
                        isDestructive = true,
                        onClick = { showClearHistoryCacheDialog = true },
                        testTag = "settings_clear_history_cache_btn",
                    )
                    SettingsDivider()
                    SettingsSwitchRow(
                        title = "Biometric Vault Unlock",
                        checked = vaultBiometricEnabled,
                        onCheckedChange = onToggleVaultBiometric,
                        testTag = "switch_vault_biometric",
                    )
                    SettingsDivider()
                    Text(
                        text = "Auto-Lock Timeout",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        val timeouts = listOf(
                            0 to "Immediate",
                            30 to "30s",
                            60 to "1m",
                            300 to "5m",
                            900 to "15m",
                        )
                        timeouts.forEach { (sec, label) ->
                            FilterChip(
                                selected = vaultAutoLockSeconds == sec,
                                onClick = { onSelectVaultAutoLockSeconds(sec) },
                                label = { Text(label, fontWeight = FontWeight.Bold, maxLines = 1) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("vault_autolock_$sec"),
                            )
                        }
                    }
                    SettingsDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = onSetupVaultPin,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("settings_vault_pin_btn"),
                        ) {
                            Text(
                                text = if (hasVaultPin) "Change PIN" else "Set Vault PIN",
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                            )
                        }
                        if (hasVaultPin) {
                            OutlinedButton(
                                onClick = onClearVaultPin,
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = activeTheme.colors.error,
                                ),
                                border = BorderStroke(1.dp, activeTheme.colors.error.copy(alpha = 0.6f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("settings_vault_remove_btn"),
                            ) {
                                Text("Remove PIN", fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = onExportVaultBackup,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("settings_vault_export_btn"),
                        ) {
                            Text("Export Backup", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = onImportVaultBackup,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("settings_vault_import_btn"),
                        ) {
                            Text("Import Backup", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Privacy guarantee: VeloPlay works 100% offline with zero analytics or tracking. Cloud backups exclude your Vault, history, bookmarks, and PIN hashes. Internet permission is used strictly if you play a stream URL yourself. Warning: uninstalling VeloPlay or clearing app data permanently deletes Vault files unless you export a backup first.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // 8. Language
            item(key = "group_language", contentType = "settings_section") {
                SettingsSectionCard(
                    icon = Icons.Rounded.Language,
                    title = "Language",
                    testTag = "settings_card_language",
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        AppLanguage.entries.forEach { lang ->
                            FilterChip(
                                selected = playbackPrefs.appLanguage == lang,
                                onClick = { onSelectAppLanguage(lang) },
                                label = { Text(lang.nativeLabel, fontWeight = FontWeight.Bold) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("lang_chip_${lang.tag.ifBlank { "system" }}"),
                            )
                        }
                    }
                }
            }

            // 9. About
            item(key = "group_about", contentType = "settings_section") {
                SettingsSectionCard(
                    icon = Icons.Rounded.Info,
                    title = "About",
                    testTag = "settings_card_about",
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable {
                                val now = SystemClock.elapsedRealtime()
                                if (now - lastVersionTapMs > 2500L) {
                                    versionTapCount = 1
                                } else {
                                    versionTapCount += 1
                                }
                                lastVersionTapMs = now
                                if (versionTapCount >= 7) {
                                    versionTapCount = 0
                                    onSetDeveloperOptionsUnlocked(true)
                                    showDiagnosticsDialog = true
                                }
                            }
                            .testTag("settings_version_row"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_veloplay_mark),
                            contentDescription = "VeloPlay logo",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp)),
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "VeloPlay v${BuildConfig.VERSION_NAME}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = activeTheme.colors.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "Offline Media Player & Private Vault",
                                style = MaterialTheme.typography.bodySmall,
                                color = activeTheme.colors.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = activeTheme.colors.onSurfaceVariant,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    SettingsDivider()
                    SettingsActionRow(
                        title = "Privacy Policy",
                        leadingIcon = Icons.Rounded.Policy,
                        onClick = { showPrivacyDialog = true },
                        testTag = "settings_privacy_policy_btn",
                    )
                    SettingsDivider()
                    SettingsActionRow(
                        title = "Reset Settings",
                        leadingIcon = Icons.Rounded.RestartAlt,
                        isDestructive = true,
                        onClick = { showResetDialog = true },
                        testTag = "settings_reset_defaults_btn",
                    )
                    if (playbackPrefs.developerOptionsUnlocked) {
                        SettingsDivider()
                        SettingsActionRow(
                            title = "Developer Diagnostics",
                            leadingIcon = Icons.Rounded.BugReport,
                            onClick = { showDiagnosticsDialog = true },
                            testTag = "settings_diagnostics_btn",
                        )
                    }
                }
            }
        }
        }
    }

    if (showPrivacyDialog) {
        PrivacyPolicyDialog(onDismiss = { showPrivacyDialog = false })
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            containerColor = activeTheme.colors.surfaceContainerHigh,
            titleContentColor = activeTheme.colors.onSurface,
            textContentColor = activeTheme.colors.onSurface,
            title = { Text("Reset Settings?", fontWeight = FontWeight.Bold) },
            text = { Text("Restore default playback, subtitle, gesture, and theme settings.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetDialog = false
                        onResetSettingsToDefaults()
                    },
                ) {
                    Text("Reset", color = activeTheme.colors.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text("Cancel", fontWeight = FontWeight.Bold)
                }
            },
        )
    }

    if (showClearHistoryCacheDialog) {
        AlertDialog(
            onDismissRequest = { showClearHistoryCacheDialog = false },
            containerColor = activeTheme.colors.surfaceContainerHigh,
            titleContentColor = activeTheme.colors.onSurface,
            textContentColor = activeTheme.colors.onSurface,
            title = { Text("Clear History & Cache?", fontWeight = FontWeight.Bold) },
            text = { Text("This removes playback history, stream history, thumbnail cache, waveform cache, and temporary files. Your media, Private Vault, playlists, and bookmarks are never deleted.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearHistoryCacheDialog = false
                        onClearHistoryAndCache()
                    },
                    modifier = Modifier.testTag("confirm_clear_history_cache_btn"),
                ) {
                    Text("Clear Now", color = activeTheme.colors.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearHistoryCacheDialog = false }) {
                    Text("Cancel", fontWeight = FontWeight.Bold)
                }
            },
        )
    }

    if (showDiagnosticsDialog) {
        var crashText by remember { mutableStateOf<String?>(null) }
        var anrText by remember { mutableStateOf<String?>(null) }
        LaunchedEffect(Unit) {
            val loaded = withContext(Dispatchers.IO) {
                DiagnosticsHelper.readLastCrashText(context) to DiagnosticsHelper.readLastAnrText(context)
            }
            crashText = loaded.first
            anrText = loaded.second
        }
        val diag = diagnosticsSnapshot
        AlertDialog(
            onDismissRequest = { showDiagnosticsDialog = false },
            containerColor = activeTheme.colors.surfaceContainerHigh,
            titleContentColor = activeTheme.colors.onSurface,
            textContentColor = activeTheme.colors.onSurface,
            title = { Text("Developer Diagnostics", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    DiagnosticRow("Version", BuildConfig.VERSION_NAME)
                    DiagnosticRow("Safe Mode", if (safeModeEnabled) "On" else "Off")
                    DiagnosticRow("Videos", diag?.videoCount?.toString() ?: "-")
                    DiagnosticRow("Audio", diag?.audioCount?.toString() ?: "-")
                    DiagnosticRow("Theme", activeTheme.name)
                    Spacer(Modifier.height(6.dp))
                    SettingsSwitchRow(
                        title = "Safe Mode",
                        checked = safeModeEnabled,
                        onCheckedChange = onToggleSafeMode,
                        testTag = "switch_safe_mode",
                    )
                    SettingsSwitchRow(
                        title = "Slow Main-Thread Log",
                        checked = playbackPrefs.slowMainThreadLogEnabled,
                        onCheckedChange = onToggleSlowMainThreadLog,
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onRunPlaybackSelfTest,
                            enabled = selfTestState !is SelfTestState.Running,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("btn_test_playback"),
                        ) {
                            Text("Test", maxLines = 1, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = {
                                val report = diag?.buildReportText(crashText, anrText)
                                    ?: "ANR:\n${anrText ?: "None"}\n\nCrash:\n${crashText ?: "None"}"
                                clipboardManager.setText(AnnotatedString(report))
                                onCopyDiagnosticsReport(report)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("btn_copy_diagnostics"),
                        ) {
                            Text("Copy", maxLines = 1, fontWeight = FontWeight.Bold)
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            onSetDeveloperOptionsUnlocked(false)
                            showDiagnosticsDialog = false
                            Toast.makeText(context, "Developer options hidden", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("btn_hide_developer_options"),
                    ) {
                        Text("Hide Diagnostics", fontWeight = FontWeight.Bold)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showDiagnosticsDialog = false }) {
                    Text("Close", fontWeight = FontWeight.Bold)
                }
            },
        )
    }
}

@Composable
private fun SettingsSectionCard(
    icon: ImageVector,
    title: String,
    testTag: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val activeTheme = LocalAppTheme.current
    com.example.ui.theme.ThemedSurfaceCard(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                com.example.ui.theme.ThemedIconBadge(
                    icon = icon,
                    tint = activeTheme.colors.primary,
                    badgeSize = 36.dp,
                    iconSize = 20.dp,
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = activeTheme.colors.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun SettingsOptionLabel(text: String) {
    val activeTheme = LocalAppTheme.current
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = activeTheme.colors.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    subtitle: String? = null,
    testTag: String? = null,
) {
    val activeTheme = LocalAppTheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = if (subtitle != null) 4.dp else 0.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = activeTheme.colors.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = activeTheme.colors.onSurfaceVariant,
                    softWrap = true,
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = if (testTag != null) Modifier.testTag(testTag) else Modifier,
        )
    }
}

@Composable
private fun SettingsActionRow(
    title: String,
    leadingIcon: ImageVector? = null,
    isDestructive: Boolean = false,
    onClick: () -> Unit,
    testTag: String? = null,
) {
    val activeTheme = LocalAppTheme.current
    val textColor = if (isDestructive) activeTheme.colors.error else activeTheme.colors.onSurface
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = if (isDestructive) activeTheme.colors.error else activeTheme.colors.primary,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.width(10.dp))
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = textColor,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = activeTheme.colors.onSurfaceVariant,
            modifier = Modifier.size(22.dp),
        )
    }
}

@Composable
private fun SettingsDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(vertical = 8.dp),
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
    )
}

@Composable
private fun DiagnosticRow(label: String, value: String) {
    val activeTheme = LocalAppTheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = activeTheme.colors.onSurfaceVariant,
            modifier = Modifier.weight(0.42f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Bold,
            color = activeTheme.colors.onSurface,
            modifier = Modifier.weight(0.58f),
        )
    }
}

private data class SettingsSearchEntry(
    val title: String,
    val description: String,
    val sectionIndex: Int,
    val icon: ImageVector,
    val directAction: (() -> Unit)? = null,
)

