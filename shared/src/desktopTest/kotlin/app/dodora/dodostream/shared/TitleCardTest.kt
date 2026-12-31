package app.dodora.dodostream.shared

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import app.dodora.dodostream.core.designsystem.component.DodoGridCard
import app.dodora.dodostream.core.designsystem.component.DodoMediaGrid
import app.dodora.dodostream.core.designsystem.component.MediaCardSize
import app.dodora.dodostream.core.designsystem.component.dpSize
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoHeightSizeClass
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import app.dodora.dodostream.core.designsystem.theme.DodoWidthSizeClass
import app.dodora.dodostream.core.designsystem.theme.DodoWindowSizeClass
import app.dodora.dodostream.shared.title.ShownTitle
import app.dodora.dodostream.shared.title.TitleCard
import app.dodora.dodostream.shared.title.cardSize
import app.dodora.dodostream.shared.title.gridArtwork
import app.dodora.dodostream.shared.title.gridShape
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class TitleCardTest {
    private fun title(
        id: String,
        shape: String?,
    ) = ShownTitle(type = "movie", id = id, name = id, posterShape = shape)

    @Test
    fun `square titles render square while landscape and unknown shapes keep their artwork`() =
        runComposeUiTest {
            val sizes = mutableMapOf<String, DpSize>()
            setContent {
                DodoTheme(windowSizeClass = CompactWindow) {
                    sizes["square"] = MediaCardSize.Square.dpSize()
                    sizes["landscape"] = MediaCardSize.Landscape.dpSize()
                    sizes["poster"] = MediaCardSize.Poster.dpSize()
                    Row {
                        TitleCard(
                            title = title("square", "SqUaRe"),
                            inMyList = false,
                            onOpen = {},
                            onToggleMyList = {},
                            modifier = Modifier.testTag("square"),
                        )
                        TitleCard(
                            title = title("landscape", "landscape"),
                            inMyList = false,
                            onOpen = {},
                            onToggleMyList = {},
                            artwork = sizes.getValue("landscape"),
                            modifier = Modifier.testTag("landscape"),
                        )
                        TitleCard(
                            title = title("poster", null),
                            inMyList = false,
                            onOpen = {},
                            onToggleMyList = {},
                            modifier = Modifier.testTag("poster"),
                        )
                    }
                }
            }

            listOf("square", "landscape", "poster").forEach { tag ->
                val bounds = onNodeWithTag(tag).getBoundsInRoot()
                val artwork = DpSize(bounds.right - bounds.left, bounds.bottom - bounds.top - caption)
                assertEquals(sizes.getValue(tag), artwork, tag)
            }
        }

    @Test
    fun `a grid of posters fills the width of compact and expanded windows`() {
        assertFillsWidth(MediaCardSize.Poster, CompactWindow, CompactWidth)
        assertFillsWidth(MediaCardSize.Poster, ExpandedWindow, ExpandedWidth)
    }

    @Test
    fun `grids of landscape and square cards fill the width of compact and expanded windows`() {
        listOf(MediaCardSize.Landscape, MediaCardSize.Square).forEach { shape ->
            assertFillsWidth(shape, CompactWindow, CompactWidth)
            assertFillsWidth(shape, ExpandedWindow, ExpandedWidth)
        }
    }

    @Test
    fun `a square title in a poster grid is a square as wide as its neighbour with its caption on the same line`() =
        runComposeUiTest {
            val items = listOf(title("poster", null), title("square", "square"))
            setContent {
                DodoTheme(windowSizeClass = CompactWindow) {
                    Box(Modifier.width(CompactWidth).height(GridHeight)) { Grid(items, MediaCardSize.Poster) }
                }
            }
            val poster = onNodeWithTag("poster").getBoundsInRoot()
            val square = onNodeWithTag("square").getBoundsInRoot()
            val width = (poster.right - poster.left).value
            assertEquals(width, (square.right - square.left).value, ROUNDING)
            assertEquals(width, (square.bottom - square.top - caption).value, ROUNDING)
            assertEquals(
                onNodeWithText("poster", useUnmergedTree = true).getBoundsInRoot().top,
                onNodeWithText("square", useUnmergedTree = true).getBoundsInRoot().top,
            )
        }

    @Test
    fun `the shape of a grid is the one of most titles`() {
        assertEquals(MediaCardSize.Poster, emptyList<ShownTitle>().gridShape())
        assertEquals(MediaCardSize.Landscape, titles("landscape", "landscape", null).gridShape())
        assertEquals(MediaCardSize.Square, titles("square", "square", "poster").gridShape())
        assertEquals(MediaCardSize.Poster, titles("square", "landscape", null).gridShape())
    }

    @Test
    fun `exactly half of the titles leave the grid with posters`() {
        assertEquals(MediaCardSize.Poster, titles("landscape", null).gridShape())
        assertEquals(MediaCardSize.Poster, titles("square", "square", null, null).gridShape())
    }

    @Test
    fun `titles after the twentieth do not change the shape of a grid`() {
        val first = List(11) { "poster" } + List(9) { "square" }
        assertEquals(MediaCardSize.Poster, titles(*(first + List(50) { "square" }).toTypedArray()).gridShape())
        val squares = List(11) { "square" } + List(9) { "poster" }
        assertEquals(MediaCardSize.Square, titles(*(squares + List(50) { "poster" }).toTypedArray()).gridShape())
    }

    @Test
    fun `the shape of a grid ignores the case of the names`() {
        assertEquals(MediaCardSize.Landscape, titles("LandScape").gridShape())
        assertEquals(MediaCardSize.Square, titles("SQUARE").gridShape())
    }

    @Test
    fun `only a square title in a grid of posters changes its artwork`() {
        val poster = DodoDimens.cardSizes.poster
        val square = DodoDimens.cardSizes.square
        val landscape = DodoDimens.cardSizes.landscape
        assertEquals(DpSize(poster.width, poster.width), title("s", "Square").gridArtwork(poster))
        assertEquals(square, title("s", "square").gridArtwork(square))
        assertEquals(landscape, title("s", "square").gridArtwork(landscape))
        listOf(null, "poster", "landscape").forEach { shape ->
            listOf(poster, square, landscape).forEach { assertEquals(it, title("t", shape).gridArtwork(it), "$shape in $it") }
        }
    }

    @Test
    fun `grid does not build cards outside its visible rows`() =
        runComposeUiTest {
            val items = (1..100).map { title("t$it", null) }
            val composed = mutableSetOf<String>()
            setContent {
                DodoTheme(windowSizeClass = CompactWindow) {
                    Box(Modifier.width(CompactWidth).height(GridHeight)) {
                        Grid(items, MediaCardSize.Poster) { composed += it.id }
                    }
                }
            }
            waitForIdle()
            assertTrue("t1" in composed)
            assertTrue(composed.size < items.size, "Built ${composed.size} of ${items.size} cards")
        }

    @Test
    fun `grid caption keeps its inset and reserved height`() =
        runComposeUiTest {
            setContent {
                DodoTheme(windowSizeClass = CompactWindow) {
                    DodoGridCard(
                        imageUrl = null,
                        title = "Caption",
                        artwork = DodoDimens.cardSizes.posterCompact,
                        onClick = {},
                        modifier = Modifier.testTag("card"),
                    )
                }
            }
            val card = onNodeWithTag("card").getBoundsInRoot()
            val name = onNodeWithText("Caption", useUnmergedTree = true).getBoundsInRoot()
            assertEquals(card.left + DodoDimens.spacing.xs, name.left)
            assertEquals(DodoDimens.cardSizes.posterCompact.height + caption, card.bottom - card.top)
        }

    @Test
    fun `only a square title in a row of posters is square and every other card has the shape of the row`() {
        val square = title("square", "square")
        assertEquals(MediaCardSize.Square, square.cardSize(MediaCardSize.Poster))
        assertEquals(MediaCardSize.Square, square.cardSize())
        assertEquals(MediaCardSize.Landscape, square.cardSize(MediaCardSize.Landscape))
        listOf(null, "poster", "landscape").forEach { shape ->
            listOf(MediaCardSize.Poster, MediaCardSize.Landscape).forEach { row ->
                assertEquals(row, title("t", shape).cardSize(row), "$shape in $row")
            }
        }
    }

    private fun assertFillsWidth(
        shape: MediaCardSize,
        window: DodoWindowSizeClass,
        width: Dp,
    ) = runComposeUiTest {
        val items = List(12) { title("t$it", null) }
        setContent {
            DodoTheme(windowSizeClass = window) {
                Box(Modifier.width(width).height(GridHeight).testTag("page")) { Grid(items, shape, DodoDimens.spacing.l) }
            }
        }
        val page = onNodeWithTag("page").getBoundsInRoot()
        val first = onNodeWithTag("t0").getBoundsInRoot()
        val line =
            items
                .filter { onAllNodesWithTag(it.id).fetchSemanticsNodes().isNotEmpty() }
                .map { onNodeWithTag(it.id).getBoundsInRoot() }
                .filter { it.top == first.top }
        val label = "$shape in $width"
        assertTrue(line.size >= 2, "$label: ${line.size} columns")
        assertEquals((page.left + DodoDimens.spacing.l).value, first.left.value, ROUNDING, label)
        assertEquals((page.right - DodoDimens.spacing.l).value, line.last().right.value, ROUNDING, label)
        val ratio =
            when (shape) {
                MediaCardSize.Poster -> 1.5f
                MediaCardSize.Square -> 1f
                MediaCardSize.Landscape -> 9f / 16f
            }
        assertEquals((first.right - first.left).value * ratio, (first.bottom - first.top - caption).value, ROUNDING, label)
    }

    @Test
    fun `the menu of a collection card offers its page but not My List`() =
        runComposeUiTest {
            setContent {
                DodoTheme {
                    TitleCard(
                        title = title("saga", null).copy(isCollection = true),
                        inMyList = false,
                        onOpen = {},
                        onToggleMyList = {},
                        modifier = Modifier.testTag("saga"),
                    )
                }
            }
            onNode(hasClickAction()).performSemanticsAction(SemanticsActions.OnLongClick)
            onNodeWithText("Details").assertExists()
            onNodeWithText("Add to My List").assertDoesNotExist()
        }

    @Composable
    private fun Grid(
        items: List<ShownTitle>,
        shape: MediaCardSize,
        padding: Dp = 0.dp,
        onBuild: (ShownTitle) -> Unit = {},
    ) = DodoMediaGrid(
        items = items,
        key = { it.key },
        cardSize = shape,
        focusId = "grid",
        contentPadding = PaddingValues(horizontal = padding),
    ) { shown, artwork ->
        SideEffect { onBuild(shown) }
        TitleCard(
            title = shown,
            inMyList = false,
            onOpen = {},
            onToggleMyList = {},
            artwork = shown.gridArtwork(artwork),
            modifier = Modifier.testTag(shown.id),
        )
    }

    private fun titles(vararg shapes: String?) = shapes.mapIndexed { index, shape -> title("t$index", shape) }

    private val caption get() = DodoDimens.spacing.s + DodoDimens.cardSizes.captionHeight

    private companion object {
        val CompactWindow = DodoWindowSizeClass(DodoWidthSizeClass.Compact, DodoHeightSizeClass.Compact)
        val ExpandedWindow = DodoWindowSizeClass(DodoWidthSizeClass.Expanded, DodoHeightSizeClass.Medium)
        val CompactWidth = 360.dp
        val ExpandedWidth = 900.dp
        val GridHeight = 600.dp

        /** Columns are whole pixels. */
        const val ROUNDING = 1f
    }
}
