package com.example

import android.app.PictureInPictureParams
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.util.Rational
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.MainViewModel
import com.example.ui.VeloPlayRoot
import com.example.ui.theme.VeloPlayTheme

class MainActivity : FragmentActivity() {

    private val viewModel: MainViewModel by viewModels {
        MainViewModel.Factory((application as VeloPlayApp).container)
    }

    private var inPipMode by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching {
                window.attributes = window.attributes.apply {
                    layoutInDisplayCutoutMode =
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
            }
        }
        handleIncomingMediaIntent(intent)

        setContent {
            val prefs by viewModel.playbackPreferences.collectAsStateWithLifecycle()
            val activeThemeId = runCatching {
                com.example.ui.theme.AppThemeId.valueOf(prefs.appThemeId)
            }.getOrDefault(com.example.ui.theme.AppThemeId.OTTOMAN_ROYAL)
            androidx.compose.runtime.LaunchedEffect(prefs.appLanguage) {
                com.example.player.LocaleHelper.applySystemLocaleIfSupported(applicationContext, prefs.appLanguage)
            }
            val isVaultOpen by viewModel.isVaultScreenOpen.collectAsStateWithLifecycle()
            androidx.compose.runtime.LaunchedEffect(prefs.appFlagSecureEnabled, isVaultOpen) {
                runCatching {
                    if (prefs.appFlagSecureEnabled || isVaultOpen) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                    }
                }
            }

            VeloPlayTheme(
                appThemeId = activeThemeId,
                followSystemLightDark = prefs.themeFollowSystemLightDark,
                fontSizeScale = prefs.fontSizeScale,
                boldTextEnabled = prefs.boldTextEnabled,
                appLanguage = prefs.appLanguage,
            ) {
                VeloPlayRoot(
                    viewModel = viewModel,
                    inPipMode = inPipMode,
                    onEnterPip = { enterVideoPipMode() },
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        runCatching { viewModel.onAppForegrounded() }
    }

    override fun onStop() {
        super.onStop()
        val keepSecureForRecents = runCatching { viewModel.playbackPreferences.value.appFlagSecureEnabled }.getOrDefault(false)
        if (!keepSecureForRecents) {
            runCatching { window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
        }
        runCatching { viewModel.onAppBackgrounded() }
    }

    override fun onDestroy() {
        runCatching { window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        runCatching {
            setIntent(intent)
            handleIncomingMediaIntent(intent)
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        runCatching {
            val state = viewModel.playbackState.value
            if (!viewModel.isRequestingPermission && state.isVideoSurfaceOpen && state.isPlaying && !state.isAudioOnlyMode) {
                enterVideoPipMode()
            }
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration,
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        inPipMode = isInPictureInPictureMode
    }

    private fun enterVideoPipMode() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
        ) {
            val state = viewModel.playbackState.value
            val w = state.videoWidth.coerceAtLeast(1)
            val h = state.videoHeight.coerceAtLeast(1)
            val ratio = (w.toFloat() / h.toFloat()).coerceIn(0.45f, 2.3f)
            val rational = Rational((ratio * 1000).toInt(), 1000)
            runCatching {
                val params = PictureInPictureParams.Builder()
                    .setAspectRatio(rational)
                    .build()
                enterPictureInPictureMode(params)
            }
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val handled = runCatching {
            if (!inPipMode) {
                when (event.keyCode) {
                    KeyEvent.KEYCODE_VOLUME_UP -> {
                        if (event.action == KeyEvent.ACTION_DOWN) {
                            viewModel.onHardwareVolumeKey(this, delta = 1)
                        }
                        return@runCatching true
                    }
                    KeyEvent.KEYCODE_VOLUME_DOWN -> {
                        if (event.action == KeyEvent.ACTION_DOWN) {
                            viewModel.onHardwareVolumeKey(this, delta = -1)
                        }
                        return@runCatching true
                    }
                    KeyEvent.KEYCODE_VOLUME_MUTE -> {
                        if (event.action == KeyEvent.ACTION_DOWN) {
                            viewModel.toggleCustomVolumeMute(this)
                        }
                        return@runCatching true
                    }
                }
            }
            false
        }.getOrDefault(false)
        if (handled) return true
        return super.dispatchKeyEvent(event)
    }

    private fun handleIncomingMediaIntent(intent: Intent?) {
        runCatching {
            if (intent?.getBooleanExtra(com.example.player.PlaybackService.EXTRA_OPEN_NOW_PLAYING, false) == true) {
                viewModel.playerController.openActiveNowPlaying()
                intent.removeExtra(com.example.player.PlaybackService.EXTRA_OPEN_NOW_PLAYING)
            }
            if (intent?.action == Intent.ACTION_VIEW) {
                intent.data?.let { uri ->
                    viewModel.openExternalUri(uri)
                }
            }
        }
    }
}
