package app.dodora.dodostream.core.designsystem.component

import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import kotlin.test.Test
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class DodoLogoTest {
    @Test
    fun `the mark renders a green body and a violet beak`() =
        runComposeUiTest {
            setContent {
                DodoTheme {
                    DodoLogo(Modifier.size(192.dp).testTag("logo"))
                }
            }
            waitUntil(timeoutMillis = 5_000) { onNodeWithTag("logo").captureToImage().hasOpaquePixels() }
            val pixels = onNodeWithTag("logo").captureToImage().toPixelMap()

            // Positions are fractions of the drawing's 1024 units.
            fun at(
                x: Int,
                y: Int,
            ) = pixels[pixels.width * x / 1024, pixels.height * y / 1024]

            val chest = at(660, 600)
            val beak = at(780, 340)
            assertTrue(chest.alpha > 0.9f && chest.green > chest.red && chest.green > chest.blue, "the body should be green")
            assertTrue(beak.alpha > 0.9f && beak.blue > beak.red && beak.red > beak.green, "the beak should be violet")
        }

    private fun androidx.compose.ui.graphics.ImageBitmap.hasOpaquePixels(): Boolean {
        val pixels = toPixelMap()
        for (y in 0 until pixels.height step 8) {
            for (x in 0 until pixels.width step 8) {
                if (pixels[x, y].alpha > 0.9f) return true
            }
        }
        return false
    }
}
