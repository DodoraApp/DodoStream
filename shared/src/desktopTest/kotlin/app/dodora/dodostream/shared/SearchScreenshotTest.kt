package app.dodora.dodostream.shared

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import app.dodora.dodostream.core.data.testing.LineUps
import app.dodora.dodostream.core.data.testing.ScriptedAddons
import app.dodora.dodostream.core.model.ProfileId
import org.koin.core.context.GlobalContext
import kotlin.test.Test

/** How searching and browsing look on TV, tablet and phone. */
@OptIn(ExperimentalTestApi::class)
class SearchScreenshotTest : AppTest() {
    override val addons = ScriptedAddons(listOf(Cinema.addon(), Cinema.archive(), Cinema.shelf(), LineUps.down()))
    private var installed = listOf("cinema", "archive")
    private var searched = listOf("harbor", "the quiet engine", "thunder")

    override suspend fun prepare() {
        val koin = GlobalContext.get()
        install(ProfileId(1), *installed.toTypedArray())
        Cinema.watch(ProfileId(1), koin.get(), koin.get(), NOW_MILLIS)
        rememberSearches(searched)
    }

    @Test
    fun `recent searches`() =
        onEveryWindow("search-recent") { isRemote ->
            waitForTag("search-recent-harbor")
            if (isRemote) {
                pressKey(Key.DirectionDown)
                waitUntilFocused("search-recent-thunder")
            }
        }

    @Test
    fun `nothing typed yet`() {
        searched = emptyList()
        onEveryWindow("search-empty") { waitForText("What are you looking for?") }
    }

    @Test
    fun suggestions() =
        onEveryWindow("search-suggestions") { isRemote ->
            type("th")
            waitForTag("search-title-engine")
            if (isRemote) {
                repeat(2) { pressKey(Key.DirectionDown) }
                waitForIdle()
            }
        }

    @Test
    fun results() =
        onEveryWindow("search-results") { isRemote ->
            type("the")
            field("search-field").performImeAction()
            waitForTag("search-result-carto")
            waitForAllAnswers()
            if (isRemote) {
                pressKey(Key.DirectionDown)
                pressKey(Key.DirectionRight)
                waitForIdle()
            }
        }

    @Test
    fun `nothing found`() =
        onEveryWindow("search-nothing") {
            type("zeppelin")
            field("search-field").performImeAction()
            waitForText("Nothing found for “zeppelin”")
        }

    @Test
    fun `an add-on that does not answer`() {
        installed = listOf("cinema", "archive", "down")
        onEveryWindow("search-silent") { isRemote ->
            type("quiet")
            field("search-field").performImeAction()
            waitForTag("search-result-engine")
            waitForText("down does not answer.")
            waitForAllAnswers()
            if (isRemote) {
                pressKey(Key.DirectionDown)
                waitUntilFocused("search-result-engine")
                pressKey(Key.DirectionDown)
                waitUntilFocused("search-silent")
                waitForIdle()
            }
        }
    }

    @Test
    fun `a catalog with genres`() {
        installed = listOf("shelf")
        listOf("tv" to Tv, "tablet" to TabletLandscape, "phone" to Phone).forEach { (window, size) ->
            runApp(size, density = 2f) {
                waitForTag("hero-action")
                if (size == Tv) useRemote() else useTouch()
                if (size == Phone) onNode(hasTestTag("stage-scroll")).performTouchInput { swipeUp() }
                openCatalog("home-1-movie-all")
                waitForTag("catalog-salt")
                if (size == Tv) {
                    waitUntilFocused("catalog-salt")
                    pressKey(Key.DirectionRight)
                }
                waitForIdle()
                assertScreenshot("$window/catalog")
                if (size == Tv) {
                    pressKey(Key.DirectionUp)
                    repeat(2) { pressKey(Key.DirectionRight) }
                    pressKey(Key.Enter)
                } else {
                    click("Drama")
                }
                waitUntil(timeoutMillis = PATIENCE_MILLIS) { onAllNodes(hasTestTag("catalog-carto")).fetchSemanticsNodes().isEmpty() }
                waitForTag("catalog-thunder")
                assertScreenshot("$window/catalog-genre")
                pressBack()
                waitForTag("home-1-movie-all-show-all")
                if (size == Tv) waitUntilFocused("home-1-movie-all-show-all")
                waitForIdle()
                assertScreenshot("$window/home-show-all")
            }
            forgetEverything()
        }
    }

    @Test
    fun `a person of a title`() =
        listOf("tv" to Tv, "tablet" to TabletLandscape, "phone" to Phone).forEach { (window, size) ->
            runApp(size, density = 2f) {
                waitForTag("hero-action")
                if (size == Tv) useRemote() else useTouch()
                openCard(if (size == Tv) "hero-details" else "hero-action-1")
                waitForTag("details-action")
                scrollToPerson("Mara Vell")
                press("person-Mara Vell")
                waitForTag("search-result-moth")
                waitForAllAnswers()
                assertScreenshot("$window/search-person")
            }
            forgetEverything()
        }

    private fun ComposeUiTest.waitForAllAnswers() {
        waitUntil(timeoutMillis = PATIENCE_MILLIS) { onAllNodes(hasTestTag("search-waiting")).fetchSemanticsNodes().isEmpty() }
        waitForIdle()
    }

    private fun ComposeUiTest.type(text: String) {
        field("search-field").performTextInput(text)
        waitForIdle()
    }

    /** Opens the search on TV with a remote, and on tablet and phone with a finger. */
    private fun onEveryWindow(
        name: String,
        prepare: suspend SkikoComposeUiTest.(isRemote: Boolean) -> Unit,
    ) = listOf("tv" to Tv, "tablet" to TabletLandscape, "phone" to Phone).forEach { (window, size) ->
        onWindow(size) {
            prepare(size == Tv)
            assertScreenshot("$window/$name")
        }
        forgetEverything()
    }

    private fun onWindow(
        size: Size,
        block: suspend SkikoComposeUiTest.() -> Unit,
    ) = runApp(size, density = 2f) {
        waitForTag("hero-action")
        if (size == Tv) useRemote() else useTouch()
        press(if (size == Phone) "tab-search" else "nav-search")
        waitForTag("search")
        if (size == Tv) {
            pressKey(Key.DirectionRight)
            waitUntilFocused("search-field")
        }
        block()
    }
}
