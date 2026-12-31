package app.dodora.dodostream.shared

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.hasParent
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.requestFocus
import kotlin.test.Test

/** The page of a collection with and without a picture, as tabs and as rows, on TV, tablet and phone. */
@OptIn(ExperimentalTestApi::class)
class CollectionScreenshotTest : WindowScreenshotTest() {
    @Test
    fun `the tabs below the picture`() = collection("collection-tabs")

    @Test
    fun `the tabs without a picture`() = collection("collection-plain", CollectionFixture.Header.Described)

    @Test
    fun `the rows below the picture`() = collection("collection-rows", mode = CollectionFixture.Mode.ShownRows)

    /** The poster row and the failed row, which lie below the first screen. */
    @Test
    fun `the last rows`() =
        collection("collection-rows-end", mode = CollectionFixture.Mode.ShownRows, windows = Windows.filter { it.name != "tablet" }) {
            onNodeWithTag("collection-rows").performScrollToIndex(LAST_ROW)
            waitForText("This could not be loaded")
            rest()
        }

    @Test
    fun `the grid scrolled past the picture`() {
        // Enough to scroll the picture away on the largest window.
        collectionFixture.shownTitles = 40
        collection("collection-scrolled") { window ->
            // A tablet is touched too, and shows the way back.
            if (window.name == "tablet") useTouch()
            onNode(hasScrollToNodeAction() and hasParent(hasTestTag("collection-grid"))).performScrollToIndex(PAST_THE_HEAD)
            // With a remote the focus would bring the first card back.
            rest()
        }
    }

    @Test
    fun `add-ons that are not installed`() =
        collection(
            "collection-not-installed",
            mode = CollectionFixture.Mode.NotInstalled,
            windows = Windows.filter { it.name != "tablet" },
            content = "collection-not-installed",
        )

    private fun collection(
        name: String,
        header: CollectionFixture.Header = CollectionFixture.Header.Pictured,
        mode: CollectionFixture.Mode = CollectionFixture.Mode.Tabs,
        windows: List<Window> = Windows,
        content: String = "collection-t1",
        then: SkikoComposeUiTest.(Window) -> Unit = {},
    ) {
        withCollection = true
        collectionFixture.header = header
        collectionFixture.mode = mode
        onWindows(windows, name) { window ->
            waitForTag("hero-action")
            if (window.touch) useTouch() else useRemote()
            onNodeWithTag("home-1-movie-pick-c1").requestFocus()
            openCard("home-1-movie-pick-c1")
            waitForTag(content)
            rest()
            then(window)
        }
    }

    private companion object {
        const val PAST_THE_HEAD = 30
        const val LAST_ROW = 2
    }
}
