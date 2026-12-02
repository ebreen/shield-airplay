package io.github.jqssun.airplay.renderer

import kotlin.math.abs
import kotlin.math.roundToInt

enum class FrameRateMatchMode(val storageValue: String) {
    OFF("off"),
    SEAMLESS("seamless"),
    ALWAYS("always");

    companion object {
        fun fromStorage(raw: String?): FrameRateMatchMode =
            entries.firstOrNull { it.storageValue == raw } ?: SEAMLESS
    }
}

data class DisplayModeCandidate(
    val id: Int,
    val width: Int,
    val height: Int,
    val refreshRate: Float,
)

/**
 * Selects a display mode that preserves the current physical resolution (e.g. 4K UHD)
 * while matching content frame rate cleanly (exact match or zero-pulldown integer multiple).
 */
internal object DisplayModePolicy {
    private const val EXACT_TOLERANCE_HZ = 0.08f
    private const val CLOSE_TOLERANCE_HZ = 0.25f
    private const val MAX_INTEGER_MULTIPLE = 5

    fun selectBestMode(
        mode: FrameRateMatchMode,
        contentFps: Float,
        currentWidth: Int,
        currentHeight: Int,
        currentRefreshRate: Float,
        candidates: List<DisplayModeCandidate>,
    ): Int? {
        if (mode != FrameRateMatchMode.ALWAYS) return null
        if (contentFps < 10f || contentFps > 240f || !contentFps.isFinite()) return null
        if (currentWidth <= 0 || currentHeight <= 0) return null

        val sameRes = candidates.filter {
            it.width == currentWidth && it.height == currentHeight && it.refreshRate > 0f
        }
        if (sameRes.isEmpty()) return null

        // Score every candidate: lower score is better.
        // Priority 1: Exact 1x match within tight tolerance (distinguishes 23.976 vs 24.000, 59.94 vs 60.00).
        // Priority 2: Exact integer multiple (e.g. 24 -> 48/120, 25 -> 50/100, 30 -> 60/120) within tolerance.
        // Priority 3: Close 1x match (e.g. 23.976 on a 24.0Hz-only panel).
        // Priority 4: Close integer multiple.
        var best: DisplayModeCandidate? = null
        var bestTier = Int.MAX_VALUE
        var bestError = Float.MAX_VALUE
        var bestMult = Int.MAX_VALUE

        for (candidate in sameRes) {
            val rate = candidate.refreshRate
            val exact1xErr = abs(rate - contentFps)
            val tier: Int
            val err: Float
            val mult: Int

            if (exact1xErr <= EXACT_TOLERANCE_HZ) {
                tier = 0; err = exact1xErr; mult = 1
            } else {
                val ratio = rate / contentFps
                val nearestMult = ratio.roundToInt().coerceIn(1, MAX_INTEGER_MULTIPLE)
                val multErr = abs(rate - contentFps * nearestMult)
                when {
                    nearestMult >= 2 && multErr <= EXACT_TOLERANCE_HZ * nearestMult -> {
                        tier = 1; err = multErr / nearestMult; mult = nearestMult
                    }
                    exact1xErr <= CLOSE_TOLERANCE_HZ -> {
                        tier = 2; err = exact1xErr; mult = 1
                    }
                    nearestMult >= 2 && multErr <= CLOSE_TOLERANCE_HZ * nearestMult -> {
                        tier = 3; err = multErr / nearestMult; mult = nearestMult
                    }
                    else -> continue
                }
            }

            val isBetter = when {
                tier != bestTier -> tier < bestTier
                abs(err - bestError) > 0.005f -> err < bestError
                mult != bestMult -> mult < bestMult
                else -> false
            }
            if (isBetter) {
                best = candidate
                bestTier = tier
                bestError = err
                bestMult = mult
            }
        }

        val winner = best ?: return null
        // Avoid redundant HDMI mode switches when already on an equally matched rate.
        if (abs(winner.refreshRate - currentRefreshRate) <= 0.02f) return null
        return winner.id
    }
}
