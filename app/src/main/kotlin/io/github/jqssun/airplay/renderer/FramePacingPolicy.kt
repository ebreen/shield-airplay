package io.github.jqssun.airplay.renderer

/**
 * Drift-guarded VSYNC presentation scheduler for screen mirroring.
 * Re-anchors cleanly when static screens, pauses, or NTP jumps push the target timestamp
 * outside a sane playback window relative to wall time.
 */
internal object FramePacingPolicy {
    const val MAX_LATE_NS = 40_000_000L   // 40 ms behind wall time
    const val MAX_AHEAD_NS = 120_000_000L // 120 ms ahead of wall time

    data class State(
        val ptsBaseUs: Long = Long.MIN_VALUE,
        val wallBaseNs: Long = 0L,
    )

    data class Decision(
        val releaseTimestampNs: Long,
        val nextState: State,
        val reanchored: Boolean,
    )

    fun schedule(ptsUs: Long, nowNs: Long, state: State): Decision {
        if (state.ptsBaseUs == Long.MIN_VALUE) {
            return Decision(
                releaseTimestampNs = nowNs,
                nextState = State(ptsBaseUs = ptsUs, wallBaseNs = nowNs),
                reanchored = true,
            )
        }
        val deltaUs = ptsUs - state.ptsBaseUs
        val targetNs = state.wallBaseNs + deltaUs * 1_000L
        val leadNs = targetNs - nowNs
        if (deltaUs < 0L || leadNs < -MAX_LATE_NS || leadNs > MAX_AHEAD_NS) {
            return Decision(
                releaseTimestampNs = nowNs,
                nextState = State(ptsBaseUs = ptsUs, wallBaseNs = nowNs),
                reanchored = true,
            )
        }
        return Decision(
            releaseTimestampNs = targetNs,
            nextState = state,
            reanchored = false,
        )
    }
}
