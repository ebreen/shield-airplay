package io.github.jqssun.airplay.renderer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ResolutionPolicyTest {

    @Test
    fun `does not clamp 4k hevc down to 1080p avc ceiling`() {
        val res = ResolutionPolicy.effectiveMaxResolution(
            avcMax = 1920 to 1080,
            hevcMax = 3840 to 2160,
        )
        assertEquals(3840 to 2160, res)
    }

    @Test
    fun `falls back to avc when hevc is unavailable`() {
        assertEquals(
            1920 to 1080,
            ResolutionPolicy.effectiveMaxResolution(avcMax = 1920 to 1080, hevcMax = null),
        )
    }

    @Test
    fun `defaults to 1080p when both codecs are unknown`() {
        assertEquals(
            1920 to 1080,
            ResolutionPolicy.effectiveMaxResolution(avcMax = null, hevcMax = null),
        )
    }

    @Test
    fun `parses valid custom resolutions and rounds odd dimensions to even`() {
        assertEquals(3840 to 2160, ResolutionPolicy.parseCustomResolution("3840x2160"))
        assertEquals(2560 to 1440, ResolutionPolicy.parseCustomResolution(" 2561X1441 "))
    }

    @Test
    fun `rejects invalid or out of bounds custom resolutions`() {
        assertNull(ResolutionPolicy.parseCustomResolution("auto"))
        assertNull(ResolutionPolicy.parseCustomResolution("100x100"))
        assertNull(ResolutionPolicy.parseCustomResolution("99999x99999"))
        assertNull(ResolutionPolicy.parseCustomResolution("badxres"))
        assertNull(ResolutionPolicy.parseCustomResolution(null))
    }
}
