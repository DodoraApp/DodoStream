package app.dodora.dodostream

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VideoDisplayTest {
    private val rates = listOf(60f, 59.94f, 50f, 24f, 23.976f)
    private val modes =
        rates.mapIndexed { index, rate -> ScreenMode(index, 3840, 2160, rate) } +
            rates.mapIndexed { index, rate -> ScreenMode(index + 10, 1920, 1080, rate) }

    private fun rateFor(
        frameRate: Float,
        currentRate: Float = 60f,
        among: List<ScreenMode> = modes,
    ): Float? {
        val current = among.first { it.width == 3840 && it.refreshRate == currentRate }
        return among.bestFor(frameRate, current)?.also { assertEquals(3840, it.width) }?.refreshRate
    }

    @Test
    fun `every picture is shown equally long`() {
        assertEquals(23.976f, rateFor(23.976f))
        assertEquals(24f, rateFor(24f))
        assertEquals(50f, rateFor(25f))
        assertEquals(59.94f, rateFor(29.97f))
        assertEquals(60f, rateFor(30f))
    }

    @Test
    fun `nearly right is better than 60 Hz`() {
        assertEquals(24f, rateFor(23.976f, among = modes.filter { it.refreshRate != 23.976f }))
    }

    @Test
    fun `without a mode that fits nothing changes`() {
        assertNull(rateFor(25f, among = modes.filter { it.refreshRate != 50f }))
        assertNull(rateFor(0f))
    }

    @Test
    fun `a screen that already fits stays, also a fast one`() {
        val fast = modes + ScreenMode(30, 3840, 2160, 120f)
        assertEquals(120f, rateFor(24f, currentRate = 120f, among = fast))
        assertEquals(24f, rateFor(24f, among = fast))
    }

    @Test
    fun `the buffer takes a quarter of the memory within limits`() {
        assertEquals(48 shl 20, bufferBytes(192L shl 20))
        assertEquals(32 shl 20, bufferBytes(96L shl 20))
        assertEquals(144 shl 20, bufferBytes(1L shl 30))
    }
}
