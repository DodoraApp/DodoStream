package app.dodora.dodostream.shared

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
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
    override val addons = ScriptedAddons(listOf(Cinema.addon(hasStreams = { cinemaHasStreams }), Cinema.shelf()) + StreamAddons.all())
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
    fun `torrents and magnet links carry their mark, and a press says why they are refused`() =
        onStreams {
            show("Harbor 1080p")
            onAllNodes(hasText("Harbor 1080p") and hasText("Peer-to-peer")).assertCountEquals(1)
            show("Harbor Magnet")
            onAllNodes(hasText("Harbor Magnet") and hasText("Peer-to-peer")).assertCountEquals(1)
            onAllNodes(hasText("Harbor 1080p") and hasClickAction()).onLast().performClick()
            waitForText(REFUSED)
            onAllNodes(hasText("Harbor Magnet") and hasClickAction()).onLast().performClick()
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { onAllNodes(hasText(REFUSED)).fetchSemanticsNodes().isNotEmpty() }
            onNodeWithTag("streams").assertExists()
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
            press("streams-filter-resolution", "1080p")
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

    private companion object {
        const val REFUSED = "This stream is a torrent or magnet link. DodoStream does not use peer-to-peer — choose another stream."
    }

    private fun SkikoComposeUiTest.press(
        chip: String,
        option: String,
    ) {
        onNode(hasAnyAncestor(hasTestTag(chip)) and hasClickAction()).performSemanticsAction(SemanticsActions.OnClick)
        waitForIdle()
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
