package app.dodora.dodostream.core.designsystem.component

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals

/** Whatever shape a source delivers, the picture reaches every edge of its card. */
@OptIn(ExperimentalTestApi::class)
class PosterFillsCardTest {
    private val red = 0xFF0000

    /** The colour of the card near its top and near its bottom. */
    private fun shown(
        height: Int,
        colorAt: (y: Int) -> Int,
    ): List<Color> {
        val file = File.createTempFile("poster", ".png").apply { deleteOnExit() }
        val image = BufferedImage(200, height, BufferedImage.TYPE_INT_RGB)
        for (y in 0..<height) for (x in 0..<200) image.setRGB(x, y, colorAt(y))
        ImageIO.write(image, "png", file)
        lateinit var colors: List<Color>
        runComposeUiTest {
            setContent {
                DodoTheme {
                    CardArt(
                        file.toURI().toString(),
                        "Poster",
                        RoundedCornerShape(0.dp),
                        Modifier.size(100.dp, 150.dp).testTag("art"),
                    )
                }
            }

            fun read() =
                onNodeWithTag("art").captureToImage().toPixelMap().let { listOf(it[it.width / 2, 2], it[it.width / 2, it.height - 1]) }
            waitUntil(timeoutMillis = 10_000) { read().first() == Color.Red }
            colors = read()
        }
        return colors
    }

    @Test
    fun `a picture that is too low or too high fills the card`() =
        listOf(200, 250, 285, 297, 299, 301, 340).forEach { height ->
            assertEquals(listOf(Color.Red, Color.Red), shown(height) { red }, "height $height")
        }
}
