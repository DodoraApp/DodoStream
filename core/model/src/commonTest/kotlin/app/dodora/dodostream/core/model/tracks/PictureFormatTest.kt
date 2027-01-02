package app.dodora.dodostream.core.model.tracks

import kotlin.test.Test
import kotlin.test.assertEquals

class PictureFormatTest {
    @Test
    fun `the size is named by the side that nearly reaches it`() {
        val expected =
            mapOf(
                (7680 to 4320) to "8K",
                (3840 to 2160) to "4K",
                (3840 to 1600) to "4K",
                (2560 to 1440) to "1440p",
                (1920 to 1080) to "1080p",
                (1920 to 800) to "1080p",
                (1440 to 1080) to "1080p",
                (1280 to 720) to "720p",
                (1024 to 576) to "576p",
                (720 to 576) to "576p",
                (854 to 480) to "480p",
                (720 to 480) to "480p",
            )
        assertEquals(expected, expected.mapValues { (size, _) -> PictureFormat(size.first, size.second).resolution })
    }

    @Test
    fun `a video that stands upright has the same name, and a tiny one the height of its short side`() {
        assertEquals("1080p", PictureFormat(1080, 1920).resolution)
        assertEquals("4K", PictureFormat(1600, 3840).resolution)
        assertEquals("240p", PictureFormat(426, 240).resolution)
        assertEquals("144p", PictureFormat(144, 256).resolution)
    }
}
