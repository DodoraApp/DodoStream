package app.dodora.dodostream.shared

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties.HorizontalScrollAxisRange
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.pressKey
import app.dodora.dodostream.core.data.testing.ScriptedAddons
import app.dodora.dodostream.core.model.ProfileId
import org.koin.core.context.GlobalContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The streams of a video, opened from its page. */
@OptIn(ExperimentalTestApi::class)
class StreamsTest : AppTest() {
    private var cinemaHasStreams = true
    private val reef = StreamAddons.reef(NOW_MILLIS)
    private val quay =
        StreamAddons.addon("quay") { listOf("Quay 1080p", "Quay 720p").map { StreamAddons.stream(it, null, it.takeLast(5)) } }
    override val addons =
        ScriptedAddons(listOf(Cinema.addon(hasStreams = { cinemaHasStreams }), Cinema.shelf(), reef, quay) + StreamAddons.all())
    private var installed = listOf("cinema", "lantern", "harbor")

    override suspend fun prepare() {
        val koin = GlobalContext.get()
        install(ProfileId(1), *installed.toTypedArray())
        Cinema.watch(ProfileId(1), koin.get(), koin.get(), NOW_MILLIS)
    }

    @Test
    fun `the list keeps the order of the add-ons, asks each once and starts at the first stream`() =
        onStreams {
            waitUntilFocused("streams-item-1")
            show("Harbor Direct")
            val harbor = onNodeWithText("HARBOR").fetchSemanticsNode().positionInRoot.y
            assertTrue(onNodeWithText("Lantern\n720p").fetchSemanticsNode().positionInRoot.y < harbor)
            assertTrue(harbor < onNodeWithText("Harbor Direct").fetchSemanticsNode().positionInRoot.y)
            assertEquals(3, requests.count { "/stream/series/salt:2:4.json" in it })
            pressBack()
            waitUntilFocused("details-action")
        }

    @Test
    fun `torrents and magnet links are not listed and a red notice counts them`() =
        onStreams {
            show("Harbor Direct")
            waitForText("2 peer-to-peer streams unsupported")
            onAllNodes(hasText("Not a real torrent")).assertCountEquals(0)
            onAllNodes(hasText("Not a real magnet link")).assertCountEquals(0)
        }

    @Test
    fun `an add-on that is slow or fails keeps nobody waiting`() {
        installed = listOf("cinema", "breakwater", "pier", "lantern")
        onStreams {
            show("Lantern\n1080p")
            show("BREAKWATER")
            show("Pier does not answer.")
        }
    }

    @Test
    fun `a filter stays for the series and keeps what does not say`() {
        installed = listOf("cinema", "lantern", "harbor")
        onStreams {
            show("Harbor Direct")
            pressChip("resolution", "1080p")
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { onAllNodes(hasText("Lantern\n4K HDR")).fetchSemanticsNodes().isEmpty() }
            show("NOT SPECIFIED")
            show("Lantern\n1080p")
            show("Harbor Direct")
            pressBack()
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { onAllNodesWithTag("streams").fetchSemanticsNodes().isEmpty() }
            press("details-action")
            show("Harbor Direct")
            onAllNodes(hasText("Lantern\n4K HDR")).assertCountEquals(0)
        }
    }

    @Test
    fun `streams that say nothing extra get no chip for it`() {
        installed = listOf("cinema", "lantern")
        cinemaHasStreams = false
        onStreams {
            show("Lantern\n1080p")
            for (chip in listOf("sort", "resolution", "size")) assertChip(chip)
            for (chip in listOf("ready", "addon", "service", "source", "age", "rate", "clear")) {
                onAllNodesWithTag("streams-filter-$chip").assertCountEquals(0)
            }
        }
    }

    @Test
    fun `streams that do not differ get no row at all`() {
        installed = listOf("cinema", "harbor")
        cinemaHasStreams = false
        onStreams {
            show("Harbor Direct")
            onAllNodesWithTag("streams-filters").assertCountEquals(0)
        }
    }

    @Test
    fun `filters that a slower add-on brings do not hide before the first one`() {
        installed = listOf("cinema", "quay", "reef")
        cinemaHasStreams = false
        reef.delayMillis = 3_000
        onStreams {
            show("Quay 1080p")
            onNodeWithTag("streams-filter-resolution").assertIsDisplayed()
            onAllNodesWithTag("streams-filter-sort").assertCountEquals(0)
            waitForTag("streams-filter-sort")
            onNodeWithTag("streams-filter-sort").assertIsDisplayed()
            onNodeWithTag("streams-filters").assert(
                SemanticsMatcher("starts at its first chip") {
                    it.config[HorizontalScrollAxisRange].value() ==
                        0f
                },
            )
        }
    }

    @Test
    fun `each filter of an extended add-on hides what differs`() {
        installed = listOf("cinema", "reef")
        cinemaHasStreams = false
        onStreams {
            show("Reef Old")
            onAllNodesWithTag("streams-filter-addon").assertCountEquals(0)
            val cases =
                listOf(
                    Triple("ready", null, "Reef Old"),
                    Triple("service", "Harbour", "Reef Fresh"),
                    Triple("source", "Tide Archive", "Reef Old"),
                    Triple("age", "Up to 1 week", "Reef Old"),
                    Triple("rate", "Up to 10 Mbit/s", "Reef Fresh"),
                    Triple("size", "Up to 2 GB", "Reef Fresh"),
                )
            for ((chip, option, hidden) in cases) {
                pressChip(chip, option)
                waitUntil(timeoutMillis = PATIENCE_MILLIS) { onAllNodes(hasText(hidden)).fetchSemanticsNodes().isEmpty() }
                // It says nothing, so no filter hides it.
                show("Reef Plain")
                pressChip("clear")
                show(hidden)
            }
        }
    }

    @Test
    fun `the order sorts the list and stays when the filters are cleared with OK`() {
        installed = listOf("cinema", "reef")
        cinemaHasStreams = false
        onStreams {
            show("Reef Old")
            assertBefore("Reef Fresh", "Reef Old")
            pressChip("sort", "Smallest first")
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { top("Reef Old") < top("Reef Fresh") }
            onAllNodesWithTag("streams-filter-clear").assertCountEquals(0)
            pressChip("ready")
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { onAllNodes(hasText("Reef Old")).fetchSemanticsNodes().isEmpty() }
            scrollToChip("clear")
            onNode(isChip("clear")).performSemanticsAction(SemanticsActions.RequestFocus)
            waitUntilFocused("streams-filter-clear")
            panelKey(Key.DirectionCenter)
            show("Reef Old")
            waitUntilFocused("streams-filter-rate")
            onAllNodesWithTag("streams-filter-clear").assertCountEquals(0)
            assertBefore("Reef Old", "Reef Fresh")
            scrollToChip("sort")
            onAllNodes(hasText("Smallest first")).assertCountEquals(1)
        }
    }

    @Test
    fun `the keys reach every chip, the list and the chip left before`() {
        installed = listOf("cinema", "reef")
        cinemaHasStreams = false
        onStreams {
            waitUntilFocused("streams-item-1")
            val chips = listOf("sort", "ready", "size", "service", "source", "age", "rate")
            onNode(isChip("sort")).performSemanticsAction(SemanticsActions.RequestFocus)
            waitUntilFocused("streams-filter-sort")
            for (chip in chips.drop(1)) {
                panelKey(Key.Tab)
                waitUntilFocused("streams-filter-$chip")
            }
            panelKey(Key.Tab)
            waitUntilFocused("streams-item-1")
            panelKey(Key.Tab, shift = true)
            waitUntilFocused("streams-filter-rate")
            for (chip in chips.dropLast(1).reversed()) {
                panelKey(Key.Tab, shift = true)
                waitUntilFocused("streams-filter-$chip")
            }
        }
    }

    @Test
    fun `without an add-on for streams the way leads to the add-ons`() {
        installed = listOf("cinema")
        cinemaHasStreams = false
        onStreams {
            waitForText("No streams found")
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { onAllNodes(isFocused()).fetchSemanticsNodes().isNotEmpty() }
            press("streams-nothing")
            waitForTag("addons")
        }
    }

    @Test
    fun `with no stream add-on at all it says so and offers to install one`() {
        installed = listOf("shelf")
        onStreams {
            waitForText("You have no add-on for streams yet")
            waitForText("Install add-on")
            waitUntilFocused("streams-nothing")
            press("streams-nothing")
            waitForTag("addons")
        }
    }

    /** Waits for [text] and scrolls to it. */
    private fun SkikoComposeUiTest.show(text: String) {
        waitUntil(timeoutMillis = PATIENCE_MILLIS) {
            try {
                onNodeWithTag("streams-list").performScrollToNode(hasText(text))
                true
            } catch (_: AssertionError) {
                false
            }
        }
    }

    /** The chip itself, or the one inside the tagged box of a chip with a menu. */
    private fun isChip(chip: String) =
        (hasTestTag("streams-filter-$chip") or hasAnyAncestor(hasTestTag("streams-filter-$chip"))) and hasClickAction()

    /** The panel is a window of its own, which `pressKey` does not reach. The desktop moves focus there with Tab only. */
    private fun SkikoComposeUiTest.panelKey(
        key: Key,
        shift: Boolean = false,
    ) {
        onAllNodes(isRoot()).onLast().performKeyInput {
            if (shift) keyDown(Key.ShiftLeft)
            pressKey(key)
            if (shift) keyUp(Key.ShiftLeft)
        }
        waitForIdle()
    }

    /** The row composes only the chips near the view. */
    private fun SkikoComposeUiTest.scrollToChip(chip: String) {
        waitUntil(timeoutMillis = PATIENCE_MILLIS) {
            try {
                onNodeWithTag("streams-filters").performScrollToNode(hasTestTag("streams-filter-$chip"))
                true
            } catch (_: AssertionError) {
                false
            }
        }
    }

    private fun SkikoComposeUiTest.assertChip(chip: String) {
        scrollToChip(chip)
        onNodeWithTag("streams-filter-$chip").assertExists()
    }

    private fun SkikoComposeUiTest.top(text: String) = onNodeWithText(text).fetchSemanticsNode().positionInRoot.y

    private fun SkikoComposeUiTest.assertBefore(
        first: String,
        second: String,
    ) = assertTrue(top(first) < top(second), "$first before $second")

    /** Presses the [chip], or the [option] of its menu. */
    private fun SkikoComposeUiTest.pressChip(
        chip: String,
        option: String? = null,
    ) {
        scrollToChip(chip)
        onNode(isChip(chip)).performSemanticsAction(SemanticsActions.OnClick)
        waitForIdle()
        if (option == null) return
        // The menu lies over the list, where a stream may have the same name.
        onAllNodes(hasText(option) and hasClickAction()).onLast().performClick()
        waitForIdle()
    }

    private fun onStreams(block: suspend SkikoComposeUiTest.() -> Unit) =
        runApp(Tv) {
            waitForTag("hero-action")
            useRemote()
            waitUntilFocused("hero-action")
            openCard("hero-details")
            waitForText("Resume S2 E4 · 18 min left")
            press("details-action")
            waitForTag("streams")
            block()
        }
}
