package app.dodora.dodostream.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertTopPositionInRootIsEqualTo
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import app.dodora.dodostream.core.designsystem.TestWindows
import app.dodora.dodostream.core.designsystem.setDodoContent
import app.dodora.dodostream.core.designsystem.theme.DodoColors
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class MediaCardsTest {
    private val colors = DodoColors.Emerald

    @Test
    fun `poster, square and landscape cards keep their fixed sizes and show a designed fallback with the title initial`() =
        runComposeUiTest {
            setDodoContent {
                Row {
                    MediaCard(imageUrl = null, title = "meridian", onClick = {}, modifier = Modifier.testTag("poster"))
                    MediaCard(
                        imageUrl = null,
                        title = "Square Mile",
                        onClick = {},
                        size = MediaCardSize.Square,
                        modifier = Modifier.testTag("square"),
                    )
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
            onNodeWithTag("square").assertWidthIsEqualTo(216.dp).assertHeightIsEqualTo(216.dp)
            onNodeWithTag("landscape").assertWidthIsEqualTo(256.dp).assertHeightIsEqualTo(144.dp)
            onNodeWithText("M").assertExists()
            onNodeWithText("S").assertExists()
            onNodeWithText("H").assertExists()
        }

    @Test
    fun `a card has one line with its name below the artwork and says the name once`() =
        runComposeUiTest {
            setDodoContent {
                Column {
                    MediaCard(imageUrl = null, title = "Meridian ".repeat(9), onClick = {}, modifier = Modifier.testTag("card"))
                    Box(Modifier.size(1.dp).testTag("after"))
                }
            }
            // 216 dp of art + 8 dp gap + one line of 21 dp.
            onNodeWithTag("after").assertTopPositionInRootIsEqualTo(245.dp)
            onNodeWithTag("card").assertWidthIsEqualTo(144.dp).assertHeightIsEqualTo(216.dp)
            onNodeWithText("Meridian", substring = true).assertDoesNotExist()
            onAllNodesWithContentDescription("Meridian", substring = true, useUnmergedTree = true).assertCountEquals(1)
        }

    @Test
    fun `the skeleton of a row of named cards is as high as the loaded one`() =
        runComposeUiTest {
            setDodoContent {
                Row {
                    DodoMediaRailSkeleton(Modifier.width(200.dp).testTag("loading"), named = true)
                    DodoMediaRail("Shapes", listOf("a"), key = { it }, modifier = Modifier.width(200.dp).testTag("loaded")) {
                        MediaCard(imageUrl = null, title = it, onClick = {})
                    }
                }
            }
            val loading = onNodeWithTag("loading").getBoundsInRoot()
            assertEquals(onNodeWithTag("loaded").getBoundsInRoot().bottom, loading.bottom)
        }

    @Test
    fun `square size tokens use the poster height in every density`() {
        val sizes = DodoDimens.cardSizes
        listOf(
            sizes.poster to sizes.square,
            sizes.posterCompact to sizes.squareCompact,
            sizes.posterDense to sizes.squareDense,
        ).forEach { (poster, square) ->
            assertEquals(poster.height, square.height)
            assertEquals(square.height, square.width)
        }
    }

    @Test
    fun `mixed shapes in a rail keep their sizes and share their artwork bounds`() =
        runComposeUiTest {
            setDodoContent {
                DodoMediaRail(
                    title = "Shapes",
                    items = listOf(MediaCardSize.Poster, MediaCardSize.Square),
                    key = { it.name },
                ) { size ->
                    MediaCard(
                        imageUrl = null,
                        title = size.name,
                        onClick = {},
                        size = size,
                        modifier = Modifier.testTag(size.name),
                    )
                }
            }
            val poster = onNodeWithTag("Poster").getBoundsInRoot()
            val square = onNodeWithTag("Square").getBoundsInRoot()
            assertEquals(216.dp, poster.bottom - poster.top)
            assertEquals(144.dp, poster.right - poster.left)
            assertEquals(poster.bottom - poster.top, square.bottom - square.top)
            assertEquals(square.bottom - square.top, square.right - square.left)
            assertEquals(poster.top, square.top)
            assertEquals(poster.bottom, square.bottom)
        }

    @Test
    fun `a rail of items lower than a poster leaves no room between its heading and them`() =
        runComposeUiTest {
            setDodoContent {
                Row {
                    listOf("low" to 40.dp, "tall" to DodoDimens.cardSizes.poster.height).forEach { (tag, height) ->
                        DodoMediaRail(title = "Cast", items = listOf(tag), key = { it }, modifier = Modifier.width(200.dp)) {
                            Box(Modifier.size(40.dp, height).testTag(it))
                        }
                    }
                }
            }
            assertEquals(onNodeWithTag("tall").getBoundsInRoot().top, onNodeWithTag("low").getBoundsInRoot().top)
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

    @Test
    fun `section heading wraps on a phone and keeps its action at the right edge`() =
        runComposeUiTest {
            val heading = "Titles beside the collections · Drama"
            setDodoContent(TestWindows.Phone) {
                Column {
                    DodoSectionHeader(
                        title = heading,
                        modifier = Modifier.width(320.dp).testTag("compact-header"),
                        onShowAll = {},
                        showAllId = "compact-action",
                    )
                    DodoTheme(windowSizeClass = TestWindows.Tv) {
                        DodoSectionHeader(title = heading, modifier = Modifier.width(320.dp), onShowAll = {})
                    }
                }
            }
            val texts = onAllNodesWithText(heading)
            val compact = texts[0].getBoundsInRoot()
            val wide = texts[1].getBoundsInRoot()
            assertTrue(compact.bottom - compact.top > wide.bottom - wide.top)
            val header = onNodeWithTag("compact-header").getBoundsInRoot()
            val action = onNodeWithTag("compact-action").getBoundsInRoot()
            assertEquals(header.right, action.right)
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
