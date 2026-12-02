package io.github.jqssun.airplay.renderer

import org.junit.Assert.assertEquals
import org.junit.Test

class VideoStreamFormatterTest {

    @Test
    fun `formats resolution badges accurately`() {
        assertEquals("4K", VideoStreamFormatter.resolutionBadge(3840, 2160))
        assertEquals("4K", VideoStreamFormatter.resolutionBadge(3840, 1600)) // 2.39:1 4K cinema scope
        assertEquals("1440p", VideoStreamFormatter.resolutionBadge(2560, 1440))
        assertEquals("1080p", VideoStreamFormatter.resolutionBadge(1920, 1080))
        assertEquals("1080p", VideoStreamFormatter.resolutionBadge(1920, 800)) // 2.39:1 1080p scope
        assertEquals("720p", VideoStreamFormatter.resolutionBadge(1280, 720))
        assertEquals("480p", VideoStreamFormatter.resolutionBadge(854, 480))
        assertEquals("", VideoStreamFormatter.resolutionBadge(0, 0))
    }

    @Test
    fun `formats integer and fractional frame rates cleanly`() {
        assertEquals("23.98fps", VideoStreamFormatter.fpsBadge(23.976f))
        assertEquals("24fps", VideoStreamFormatter.fpsBadge(24.0f))
        assertEquals("29.97fps", VideoStreamFormatter.fpsBadge(29.97f))
        assertEquals("59.94fps", VideoStreamFormatter.fpsBadge(59.94f))
        assertEquals("60fps", VideoStreamFormatter.fpsBadge(60.0f))
        assertEquals("", VideoStreamFormatter.fpsBadge(-1f))
        assertEquals("", VideoStreamFormatter.fpsBadge(Float.NaN))
    }

    @Test
    fun `formats audio channel layouts`() {
        assertEquals("7.1", VideoStreamFormatter.channelLayoutLabel(8))
        assertEquals("5.1", VideoStreamFormatter.channelLayoutLabel(6))
        assertEquals("2.0", VideoStreamFormatter.channelLayoutLabel(2))
        assertEquals("1.0", VideoStreamFormatter.channelLayoutLabel(1))
        assertEquals("", VideoStreamFormatter.channelLayoutLabel(0))
    }

    @Test
    fun `identifies dynamic range badges`() {
        assertEquals("Dolby Vision", VideoStreamFormatter.dynamicRangeBadge(6, "video/dolby-vision"))
        assertEquals("HDR10", VideoStreamFormatter.dynamicRangeBadge(6, "video/hevc"))
        assertEquals("HLG", VideoStreamFormatter.dynamicRangeBadge(7, "video/hevc"))
        assertEquals("SDR", VideoStreamFormatter.dynamicRangeBadge(3, "video/hevc"))
    }

    @Test
    fun `sanitizes seek step and subtitle size`() {
        assertEquals(5_000L, SeekStepPolicy.toMillis(5))
        assertEquals(15_000L, SeekStepPolicy.toMillis(15))
        assertEquals(10_000L, SeekStepPolicy.toMillis(99))
        assertEquals(SubtitleSize.SMALL, SubtitleSize.fromStorage("small"))
        assertEquals(SubtitleSize.LARGE, SubtitleSize.fromStorage("large"))
        assertEquals(SubtitleSize.MEDIUM, SubtitleSize.fromStorage("invalid"))
    }
}
