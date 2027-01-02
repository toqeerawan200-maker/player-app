package com.example.ui.util

import android.content.Context
import android.hardware.display.DisplayManager
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaFormat
import android.os.Build
import android.view.Display

/**
 * Combined hardware display + media decoder HDR capability result.
 */
data class HdrDeviceSupport(
    val displaySupportsHdr: Boolean,
    val codecSupportsHdr: Boolean,
) {
    val supportsHdr: Boolean get() = displaySupportsHdr && codecSupportsHdr
}

/**
 * Checks whether the default display reports any HDR capability via [Display.getHdrCapabilities]
 * (with API 34+ [Display.Mode.getSupportedHdrTypes] as an additional display check).
 */
fun isDisplayHdrCapable(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return false
    return runCatching {
        val dm = context.getSystemService(DisplayManager::class.java)
        val display = dm?.getDisplay(Display.DEFAULT_DISPLAY) ?: return@runCatching false
        @Suppress("DEPRECATION")
        val capsTypes = display.hdrCapabilities?.supportedHdrTypes ?: IntArray(0)
        if (capsTypes.isNotEmpty()) return@runCatching true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            return@runCatching display.mode?.supportedHdrTypes?.isNotEmpty() == true
        }
        false
    }.getOrDefault(false)
}

/**
 * Checks [MediaCodecList] to verify whether the device has a video decoder capable of HDR profiles
 * (HEVC Main10 HDR10/HDR10+, VP9 Profile 2/3 HDR/HDR10+, AV1 Main10 HDR10/HDR10+, or Dolby Vision).
 */
fun isCodecHdrCapable(): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return false
    return runCatching {
        val codecList = MediaCodecList(MediaCodecList.REGULAR_CODECS)
        codecList.codecInfos.any { info ->
            if (info.isEncoder) return@any false
            info.supportedTypes.any { rawType ->
                val mime = rawType.lowercase()
                when (mime) {
                    "video/dolby-vision" -> true
                    MediaFormat.MIMETYPE_VIDEO_HEVC -> {
                        val caps = runCatching { info.getCapabilitiesForType(rawType) }.getOrNull()
                            ?: return@any false
                        caps.profileLevels.any { pl ->
                            pl.profile == MediaCodecInfo.CodecProfileLevel.HEVCProfileMain10HDR10 ||
                                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                                    pl.profile == MediaCodecInfo.CodecProfileLevel.HEVCProfileMain10HDR10Plus)
                        }
                    }
                    MediaFormat.MIMETYPE_VIDEO_VP9 -> {
                        val caps = runCatching { info.getCapabilitiesForType(rawType) }.getOrNull()
                            ?: return@any false
                        caps.profileLevels.any { pl ->
                            pl.profile == MediaCodecInfo.CodecProfileLevel.VP9Profile2HDR ||
                                pl.profile == MediaCodecInfo.CodecProfileLevel.VP9Profile3HDR ||
                                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                                    (pl.profile == MediaCodecInfo.CodecProfileLevel.VP9Profile2HDR10Plus ||
                                        pl.profile == MediaCodecInfo.CodecProfileLevel.VP9Profile3HDR10Plus))
                        }
                    }
                    "video/av01" -> {
                        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return@any false
                        val caps = runCatching { info.getCapabilitiesForType(rawType) }.getOrNull()
                            ?: return@any false
                        caps.profileLevels.any { pl ->
                            pl.profile == MediaCodecInfo.CodecProfileLevel.AV1ProfileMain10HDR10 ||
                                pl.profile == MediaCodecInfo.CodecProfileLevel.AV1ProfileMain10HDR10Plus
                        }
                    }
                    else -> false
                }
            }
        }
    }.getOrDefault(false)
}

/**
 * Queries both [Display.getHdrCapabilities] and [MediaCodecList] so HDR support does not rely
 * on a single check.
 */
fun queryHdrDeviceSupport(context: Context): HdrDeviceSupport {
    return HdrDeviceSupport(
        displaySupportsHdr = isDisplayHdrCapable(context),
        codecSupportsHdr = isCodecHdrCapable(),
    )
}

/**
 * Returns true only when both the display and video decoder stack report HDR support.
 */
fun isDeviceHdrSupported(context: Context): Boolean {
    return queryHdrDeviceSupport(context).supportsHdr
}
