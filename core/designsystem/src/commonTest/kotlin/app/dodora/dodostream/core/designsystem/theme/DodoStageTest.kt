package app.dodora.dodostream.core.designsystem.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DodoStageTest {
    @Test
    fun `the shrinking picture has no visible left or lower edge`() {
        // Once the picture is noticeably smaller than the window, its edges must be the colour of the canvas.
        listOf(0.35f, 0.5f, 0.75f, 1f).forEach { progress ->
            assertEquals(1f, DodoStageScrim.alphaAt(DodoStageScrim.stopsAcross(progress, flat = 0f), 0f), 0.001f)
            assertEquals(1f, DodoStageScrim.alphaAt(DodoStageScrim.stopsAcross(progress, flat = 1f), 0f), 0.001f)
            assertEquals(1f, DodoStageScrim.alphaAt(DodoStageScrim.stopsDown(progress), 1f), 0.001f)
        }
    }

    @Test
    fun `hero text is readable over a white picture`() {
        val colors = DodoColors.Emerald
        // The text ends at 460 of 960 dp.
        listOf(0.17f, 0.3f, 0.48f).forEach { position ->
            val scrim = colors.background.copy(alpha = DodoStageScrim.alphaAt(DodoStageScrim.stopsAcross(0f, 0f), position))
            val behind = scrim.compositeOver(Color.White)
            val contrast = contrast(colors.onSurface, behind)
            assertTrue(contrast >= 3f, "contrast $contrast at $position")
        }
    }

    @Test
    fun `a poster gives a dark field in its main hue`() {
        val field = assertNotNull(artworkFieldColor(List(20) { Color.hsl(19f, 0.79f, 0.57f) } + List(8) { Color.hsl(164f, 0.44f, 0.29f) }))
        assertTrue(field.red > field.green && field.green > field.blue)
        assertTrue(contrast(DodoColors.Emerald.onSurface, field) >= 4.5f)
        assertTrue(contrast(DodoColors.Emerald.onSurface, assertNotNull(artworkFieldColor(List(9) { Color.Yellow }))) >= 4.5f)
        assertNull(artworkFieldColor(List(9) { Color.Gray }))
        assertNull(artworkFieldColor(emptyList()))
    }

    @Test
    fun `only a dark logo is replaced by the name`() {
        assertTrue(isTooDarkOnCanvas(listOf(Color.hsl(208f, 0.54f, 0.19f), Color.Transparent)))
        assertFalse(isTooDarkOnCanvas(listOf(Color.hsl(50f, 0.52f, 0.91f), Color.Transparent)))
        assertFalse(isTooDarkOnCanvas(listOf(Color.Transparent)))
    }

    private fun contrast(
        text: Color,
        behind: Color,
    ): Float = (text.luminance() + 0.05f) / (behind.luminance() + 0.05f)
}
