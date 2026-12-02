package io.github.jqssun.airplay.renderer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SharpnessModeTest {

    @Test
    fun `parses stored sharpness modes safely`() {
        assertEquals(SharpnessMode.OFF, SharpnessMode.fromStorage("off"))
        assertEquals(SharpnessMode.LOW, SharpnessMode.fromStorage("low"))
        assertEquals(SharpnessMode.HIGH, SharpnessMode.fromStorage("high"))
        assertEquals(SharpnessMode.LOW, SharpnessMode.fromStorage("invalid"))
        assertEquals(SharpnessMode.LOW, SharpnessMode.fromStorage(null))
    }

    @Test
    fun `cycles cleanly across modes`() {
        assertEquals(SharpnessMode.LOW, SharpnessMode.OFF.next())
        assertEquals(SharpnessMode.HIGH, SharpnessMode.LOW.next())
        assertEquals(SharpnessMode.OFF, SharpnessMode.HIGH.next())
    }

    @Test
    fun `strength increases monotonically`() {
        assertEquals(0f, SharpnessMode.OFF.strength, 0.0001f)
        assertTrue(SharpnessMode.LOW.strength > SharpnessMode.OFF.strength)
        assertTrue(SharpnessMode.HIGH.strength > SharpnessMode.LOW.strength)
    }
}
