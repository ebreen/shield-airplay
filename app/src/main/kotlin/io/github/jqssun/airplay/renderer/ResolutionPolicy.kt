package io.github.jqssun.airplay.renderer

/**
 * Resolves effective mirroring resolution limits without clamping 4K HEVC receivers
 * down to a lower H.264 capability ceiling.
 */
internal object ResolutionPolicy {
    private val DEFAULT_MAX = 1920 to 1080
    private const val MIN_WIDTH = 320
    private const val MIN_HEIGHT = 240
    private const val MAX_WIDTH = 7680
    private const val MAX_HEIGHT = 4320

    fun effectiveMaxResolution(
        avcMax: Pair<Int, Int>?,
        hevcMax: Pair<Int, Int>?,
    ): Pair<Int, Int> = when {
        hevcMax != null && avcMax != null ->
            maxOf(avcMax.first, hevcMax.first) to maxOf(avcMax.second, hevcMax.second)
        hevcMax != null -> hevcMax
        avcMax != null -> avcMax
        else -> DEFAULT_MAX
    }

    fun parseCustomResolution(raw: String?): Pair<Int, Int>? {
        if (raw.isNullOrBlank()) return null
        val parts = raw.trim().lowercase().split("x")
        if (parts.size != 2) return null
        val w = parts[0].toIntOrNull() ?: return null
        val h = parts[1].toIntOrNull() ?: return null
        if (w < MIN_WIDTH || h < MIN_HEIGHT || w > MAX_WIDTH || h > MAX_HEIGHT) return null
        return (w and 1.inv()) to (h and 1.inv())
    }
}
