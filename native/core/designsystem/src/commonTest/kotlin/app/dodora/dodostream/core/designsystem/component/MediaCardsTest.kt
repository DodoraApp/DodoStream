package app.dodora.dodostream.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import app.dodora.dodostream.core.designsystem.setDodoContent
import app.dodora.dodostream.core.designsystem.theme.DodoColors
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class MediaCardsTest {
    private val colors = DodoColors.Emerald

    @Test
    fun `poster and landscape cards keep their fixed sizes and show a designed fallback with the title initial`() =
        runComposeUiTest {
            setDodoContent {
                Row {
                    MediaCard(imageUrl = null, title = "meridian", onClick = {}, modifier = Modifier.testTag("poster"))
                    MediaCard(
                        imageUrl = null,
                        title = "Harbor Lights",
                        onClick = {},
                        size = MediaCardSize.Landscape,
                        modifier = Modifier.testTag("landscape"),
                    )
                }
            }
            onNodeWithTag("poster").assertWidthIsEqualTo(144.dp).assertHeightIsEqualTo(216.dp)
            onNodeWithTag("landscape").assertWidthIsEqualTo(256.dp).assertHeightIsEqualTo(144.dp)
            onNodeWithText("M").assertExists()
            onNodeWithText("H").assertExists()
        }

    @Test
    fun `focus never relayouts a card or its neighbour and draws the outline ring just outside its bounds`() =
        runComposeUiTest {
            setDodoContent {
                Row(Modifier.testTag("container").background(colors.background).padding(24.dp)) {
                    MediaCard(imageUrl = null, title = "Meridian", onClick = {}, modifier = Modifier.testTag("card"))
                    MediaCard(imageUrl = null, title = "Harbor Lights", onClick = {}, modifier = Modifier.testTag("neighbour"))
                }
            }
            val before = onNodeWithTag("card").getBoundsInRoot()
            val layoutSizeBefore = onNodeWithTag("card").fetchSemanticsNode().size
            val neighbourBefore = onNodeWithTag("neighbour").getBoundsInRoot()
            val container = onNodeWithTag("container")
            val density = density.density
            // 7 dp left of the card's layout bounds, level with its middle: 3 dp growth, the 2 dp gap, then the ring.
            val ringX = ((before.left.value - 7f) * density).roundToInt()
            val ringY = (((before.top + before.bottom) / 2).value * density).roundToInt()

            assertColorNear(colors.background, container.captureToImage().toPixelMap()[ringX, ringY])
            onNodeWithTag("card").requestFocus()
            waitForIdle()
            assertColorNear(colors.onSurface, container.captureToImage().toPixelMap()[ringX, ringY])
            assertEquals(layoutSizeBefore, onNodeWithTag("card").fetchSemanticsNode().size)
            assertEquals(neighbourBefore, onNodeWithTag("neighbour").getBoundsInRoot())
        }

    @Test
    fun `a continue watching card reserves its caption area so missing episode text never moves the rail`() =
        runComposeUiTest {
            var clicks = 0
            setDodoContent {
                Row {
                    ContinueWatchingCard(
                        imageUrl = null,
                        title = "Harbor Lights",
                        subtitle = "S1 · E4 · Low Tide",
                        progress = 0.4f,
                        onClick = { clicks++ },
                        modifier = Modifier.testTag("full"),
                    )
                    ContinueWatchingCard(
                        imageUrl = null,
                        title = "The Meridian Archive",
                        subtitle = null,
                        progress = 1.5f,
                        onClick = {},
                        modifier = Modifier.testTag("movie"),
                    )
                }
            }
            onNodeWithText("Harbor Lights").assertExists()
            onNodeWithText("S1 · E4 · Low Tide").assertExists()
            val full = onNodeWithTag("full").getBoundsInRoot()
            val movie = onNodeWithTag("movie").getBoundsInRoot()
            assertEquals(full.bottom - full.top, movie.bottom - movie.top)
            assertEquals(256.dp, full.right - full.left)
            // 144 dp of 16:9 art + 8 dp gap + 44 dp reserved captions.
            assertEquals(196.dp, full.bottom - full.top)

            onNodeWithTag("full").performClick()
            waitForIdle()
            assertEquals(1, clicks)
        }

    private fun assertColorNear(
        expected: Color,
        actual: Color,
    ) {
        val matches =
            abs(actual.red - expected.red) < 0.03f && abs(actual.green - expected.green) < 0.03f && abs(actual.blue - expected.blue) < 0.03f
        assertTrue(matches, "expected $expected but was $actual")
    }
}
