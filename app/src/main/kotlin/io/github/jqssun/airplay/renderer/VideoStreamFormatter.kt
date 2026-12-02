package io.github.jqssun.airplay.renderer

import kotlin.math.abs
import kotlin.math.roundToInt

enum class SubtitleSize(val storageValue: String, val tvSp: Float, val phoneSp: Float) {
    SMALL("small", 20f, 15f),
    MEDIUM("medium", 26f, 18f),
    LARGE("large", 32f, 22f);

    companion object {
        fun fromStorage(raw: String?): SubtitleSize =
            entries.firstOrNull { it.storageValue == raw } ?: MEDIUM
    }
}

internal object SeekStepPolicy {
    val PRESETS_SECONDS = listOf(5, 10, 15, 30)
    const val DEFAULT_SECONDS = 10

    fun sanitizeSeconds(raw: Int): Int =
        if (raw in PRESETS_SECONDS) raw else DEFAULT_SECONDS

    fun toMillis(seconds: Int): Long = sanitizeSeconds(seconds) * 1_000L
}

internal object VideoStreamFormatter {
    fun resolutionBadge(width: Int, height: Int): String {
        val longEdge = maxOf(width, height)
        val shortEdge = minOf(width, height)
        if (longEdge <= 0 || shortEdge <= 0) return ""
        return when {
            longEdge >= 3800 || shortEdge >= 2100 -> "4K"
            longEdge >= 2500 || shortEdge >= 1400 -> "1440p"
            longEdge >= 1900 || shortEdge >= 1040 -> "1080p"
            longEdge >= 1240 || shortEdge >= 700 -> "720p"
            else -> "${shortEdge}p"
        }
    }

    fun fpsBadge(fps: Float): String {
        if (!fps.isFinite() || fps <= 0f) return ""
        val rounded = fps.roundToInt()
        return if (abs(fps - rounded) < 0.01f) {
            "${rounded}fps"
        } else {
            "${"%.2f".format(java.util.Locale.US, fps)}fps"
        }
    }

    fun channelLayoutLabel(channelCount: Int): String = when {
        channelCount >= 8 -> "7.1"
        channelCount >= 6 -> "5.1"
        channelCount == 2 -> "2.0"
        channelCount == 1 -> "1.0"
        channelCount > 2 -> "${channelCount}ch"
        else -> ""
    }

    fun codecShortName(mimeType: String?): String = when (mimeType?.lowercase()) {
        "video/hevc" -> "HEVC"
        "video/avc" -> "H.264"
        "video/dolby-vision" -> "Dolby Vision"
        "video/av01" -> "AV1"
        "video/x-vnd.on2.vp9" -> "VP9"
        "audio/mp4a-latm" -> "AAC"
        "audio/ac3" -> "AC3"
        "audio/eac3" -> "DD+"
        "audio/eac3-joc" -> "Atmos"
        "audio/opus" -> "Opus"
        "audio/flac" -> "FLAC"
        "audio/alac" -> "ALAC"
        "audio/mpeg" -> "MP3"
        else -> mimeType?.substringAfter('/')?.uppercase().orEmpty()
    }

    /** Maps Media3 C.COLOR_TRANSFER_* constants and video MIME type to a display badge. */
    fun dynamicRangeBadge(colorTransfer: Int, mimeType: String?): String {
        if (mimeType.equals("video/dolby-vision", ignoreCase = true)) return "Dolby Vision"
        // Media3 C.COLOR_TRANSFER_ST2084 = 6, C.COLOR_TRANSFER_HLG = 7
        return when (colorTransfer) {
            6 -> "HDR10"
            7 -> "HLG"
            else -> "SDR"
        }
    }
}
