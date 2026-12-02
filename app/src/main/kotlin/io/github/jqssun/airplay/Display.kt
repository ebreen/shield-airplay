package io.github.jqssun.airplay

import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Build
import android.view.Display
import io.github.jqssun.airplay.renderer.DisplayModeCandidate
import io.github.jqssun.airplay.renderer.VideoStreamFormatter

data class DisplayCapabilities(
    val width: Int = 1920,
    val height: Int = 1080,
    val refreshRate: Float = 60f,
    val hdrFormats: List<String> = emptyList(),
    val supportedModes: List<DisplayModeCandidate> = emptyList(),
) {
    val resolutionTier: String get() = VideoStreamFormatter.resolutionBadge(width, height)
    val summary: String get() {
        val base = "${width}×${height} · ${VideoStreamFormatter.fpsBadge(refreshRate).replace("fps", "Hz")}"
        return if (hdrFormats.isEmpty()) base else "$base · ${hdrFormats.joinToString(" / ")}"
    }
}

// physical panel resolution
fun Context.realDisplaySize(): Pair<Int, Int> {
    val mode = getSystemService(DisplayManager::class.java)
        ?.getDisplay(Display.DEFAULT_DISPLAY)?.mode
    return if (mode != null) mode.physicalWidth to mode.physicalHeight
    else resources.displayMetrics.let { it.widthPixels to it.heightPixels }
}

fun Context.displayCapabilities(): DisplayCapabilities {
    val display = getSystemService(DisplayManager::class.java)?.getDisplay(Display.DEFAULT_DISPLAY)
        ?: return resources.displayMetrics.let {
            DisplayCapabilities(width = it.widthPixels, height = it.heightPixels)
        }
    val mode = display.mode
    val modes = runCatching {
        display.supportedModes.map {
            DisplayModeCandidate(
                id = it.modeId,
                width = it.physicalWidth,
                height = it.physicalHeight,
                refreshRate = it.refreshRate,
            )
        }
    }.getOrDefault(emptyList())

    val rawHdrTypes: IntArray = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && mode != null) {
            mode.supportedHdrTypes
        } else {
            @Suppress("DEPRECATION")
            display.hdrCapabilities?.supportedHdrTypes ?: IntArray(0)
        }
    }.getOrDefault(IntArray(0))

    val hdrLabels = buildList {
        if (Display.HdrCapabilities.HDR_TYPE_DOLBY_VISION in rawHdrTypes) add("Dolby Vision")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            Display.HdrCapabilities.HDR_TYPE_HDR10_PLUS in rawHdrTypes
        ) add("HDR10+")
        if (Display.HdrCapabilities.HDR_TYPE_HDR10 in rawHdrTypes) add("HDR10")
        if (Display.HdrCapabilities.HDR_TYPE_HLG in rawHdrTypes) add("HLG")
    }

    return DisplayCapabilities(
        width = mode?.physicalWidth ?: resources.displayMetrics.widthPixels,
        height = mode?.physicalHeight ?: resources.displayMetrics.heightPixels,
        refreshRate = mode?.refreshRate ?: display.refreshRate,
        hdrFormats = hdrLabels,
        supportedModes = modes,
    )
}
