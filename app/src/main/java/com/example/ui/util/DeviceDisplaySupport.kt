package com.example.ui.util

import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Build
import android.view.Display

/**
 * Checks real hardware display HDR support using [Display.HdrCapabilities].
 * Uses DisplayManager to avoid leaking or tying checks to an Activity reference.
 */
fun isDeviceHdrSupported(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
        runCatching {
            val dm = context.getSystemService(DisplayManager::class.java)
            val display = dm?.getDisplay(Display.DEFAULT_DISPLAY) ?: return@runCatching false
            val caps = display.hdrCapabilities ?: return@runCatching false
            @Suppress("DEPRECATION")
            caps.supportedHdrTypes.isNotEmpty()
        }.getOrDefault(false)
    } else {
        false
    }
}
