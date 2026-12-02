package io.github.jqssun.airplay.renderer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DisplayModePolicyTest {

    private val shield4kModes = listOf(
        DisplayModeCandidate(id = 1, width = 3840, height = 2160, refreshRate = 59.94f),
        DisplayModeCandidate(id = 2, width = 3840, height = 2160, refreshRate = 60.0f),
        DisplayModeCandidate(id = 3, width = 3840, height = 2160, refreshRate = 50.0f),
        DisplayModeCandidate(id = 4, width = 3840, height = 2160, refreshRate = 29.97f),
        DisplayModeCandidate(id = 5, width = 3840, height = 2160, refreshRate = 30.0f),
        DisplayModeCandidate(id = 6, width = 3840, height = 2160, refreshRate = 25.0f),
        DisplayModeCandidate(id = 7, width = 3840, height = 2160, refreshRate = 24.0f),
        DisplayModeCandidate(id = 8, width = 3840, height = 2160, refreshRate = 23.976f),
        DisplayModeCandidate(id = 9, width = 1920, height = 1080, refreshRate = 23.976f),
    )

    @Test
    fun `off and seamless modes do not force hdmi display mode switch`() {
        assertNull(
            DisplayModePolicy.selectBestMode(
                FrameRateMatchMode.OFF, 23.976f, 3840, 2160, 59.94f, shield4kModes
            )
        )
        assertNull(
            DisplayModePolicy.selectBestMode(
                FrameRateMatchMode.SEAMLESS, 23.976f, 3840, 2160, 59.94f, shield4kModes
            )
        )
    }

    @Test
    fun `matches 23_976 film content to 4k 23_976 mode over 24_0`() {
        val selected = DisplayModePolicy.selectBestMode(
            FrameRateMatchMode.ALWAYS, 23.976f, 3840, 2160, 59.94f, shield4kModes
        )
        assertEquals(8, selected)
    }

    @Test
    fun `matches true 24fps cinema content to 4k 24_0 mode`() {
        val selected = DisplayModePolicy.selectBestMode(
            FrameRateMatchMode.ALWAYS, 24.0f, 3840, 2160, 59.94f, shield4kModes
        )
        assertEquals(7, selected)
    }

    @Test
    fun `matches 25fps european content to 4k 25hz or 50hz`() {
        val selected = DisplayModePolicy.selectBestMode(
            FrameRateMatchMode.ALWAYS, 25.0f, 3840, 2160, 60.0f, shield4kModes
        )
        assertEquals(6, selected)

        val only50And60 = listOf(
            DisplayModeCandidate(id = 2, width = 3840, height = 2160, refreshRate = 60.0f),
            DisplayModeCandidate(id = 3, width = 3840, height = 2160, refreshRate = 50.0f),
        )
        assertEquals(
            3,
            DisplayModePolicy.selectBestMode(
                FrameRateMatchMode.ALWAYS, 25.0f, 3840, 2160, 60.0f, only50And60
            )
        )
    }

    @Test
    fun `never downgrades 4k resolution to 1080p for frame rate match`() {
        val mixedModes = listOf(
            DisplayModeCandidate(id = 1, width = 3840, height = 2160, refreshRate = 60.0f),
            DisplayModeCandidate(id = 9, width = 1920, height = 1080, refreshRate = 23.976f),
        )
        assertNull(
            DisplayModePolicy.selectBestMode(
                FrameRateMatchMode.ALWAYS, 23.976f, 3840, 2160, 60.0f, mixedModes
            )
        )
    }

    @Test
    fun `returns null when already on matching refresh rate`() {
        assertNull(
            DisplayModePolicy.selectBestMode(
                FrameRateMatchMode.ALWAYS, 59.94f, 3840, 2160, 59.94f, shield4kModes
            )
        )
    }

    @Test
    fun `handles integer multiple 120hz for 24fps on 120hz panel`() {
        val panel120 = listOf(
            DisplayModeCandidate(id = 1, width = 3840, height = 2160, refreshRate = 60.0f),
            DisplayModeCandidate(id = 2, width = 3840, height = 2160, refreshRate = 120.0f),
        )
        assertEquals(
            2,
            DisplayModePolicy.selectBestMode(
                FrameRateMatchMode.ALWAYS, 24.0f, 3840, 2160, 60.0f, panel120
            )
        )
    }

    @Test
    fun `parses stored frame rate mode safely`() {
        assertEquals(FrameRateMatchMode.OFF, FrameRateMatchMode.fromStorage("off"))
        assertEquals(FrameRateMatchMode.SEAMLESS, FrameRateMatchMode.fromStorage("seamless"))
        assertEquals(FrameRateMatchMode.ALWAYS, FrameRateMatchMode.fromStorage("always"))
        assertEquals(FrameRateMatchMode.SEAMLESS, FrameRateMatchMode.fromStorage("unknown"))
        assertEquals(FrameRateMatchMode.SEAMLESS, FrameRateMatchMode.fromStorage(null))
    }
}
