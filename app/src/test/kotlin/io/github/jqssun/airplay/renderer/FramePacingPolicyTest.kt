package io.github.jqssun.airplay.renderer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FramePacingPolicyTest {

    @Test
    fun `initializes anchor on first frame`() {
        val d = FramePacingPolicy.schedule(
            ptsUs = 1_000_000L,
            nowNs = 5_000_000_000L,
            state = FramePacingPolicy.State(),
        )
        assertTrue(d.reanchored)
        assertEquals(5_000_000_000L, d.releaseTimestampNs)
        assertEquals(1_000_000L, d.nextState.ptsBaseUs)
        assertEquals(5_000_000_000L, d.nextState.wallBaseNs)
    }

    @Test
    fun `preserves steady 60fps pacing without reanchor`() {
        val s0 = FramePacingPolicy.State(ptsBaseUs = 1_000_000L, wallBaseNs = 5_000_000_000L)
        val d1 = FramePacingPolicy.schedule(
            ptsUs = 1_016_667L,
            nowNs = 5_015_000_000L,
            state = s0,
        )
        assertFalse(d1.reanchored)
        assertEquals(5_016_667_000L, d1.releaseTimestampNs)
        assertEquals(s0, d1.nextState)
    }

    @Test
    fun `reanchors after long static screen pause or late drift`() {
        val s0 = FramePacingPolicy.State(ptsBaseUs = 1_000_000L, wallBaseNs = 5_000_000_000L)
        // Wall clock jumped 500ms while pts only moved 16ms -> way behind wall clock
        val d = FramePacingPolicy.schedule(
            ptsUs = 1_016_667L,
            nowNs = 5_500_000_000L,
            state = s0,
        )
        assertTrue(d.reanchored)
        assertEquals(5_500_000_000L, d.releaseTimestampNs)
        assertEquals(1_016_667L, d.nextState.ptsBaseUs)
    }

    @Test
    fun `reanchors when ntp timestamp jumps far into future`() {
        val s0 = FramePacingPolicy.State(ptsBaseUs = 1_000_000L, wallBaseNs = 5_000_000_000L)
        val d = FramePacingPolicy.schedule(
            ptsUs = 2_000_000L,
            nowNs = 5_016_000_000L,
            state = s0,
        )
        assertTrue(d.reanchored)
        assertEquals(5_016_000_000L, d.releaseTimestampNs)
    }

    @Test
    fun `reanchors when pts moves backwards`() {
        val s0 = FramePacingPolicy.State(ptsBaseUs = 1_000_000L, wallBaseNs = 5_000_000_000L)
        val d = FramePacingPolicy.schedule(
            ptsUs = 900_000L,
            nowNs = 5_020_000_000L,
            state = s0,
        )
        assertTrue(d.reanchored)
        assertEquals(5_020_000_000L, d.releaseTimestampNs)
    }
}
