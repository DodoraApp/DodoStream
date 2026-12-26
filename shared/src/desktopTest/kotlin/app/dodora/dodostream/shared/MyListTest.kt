package app.dodora.dodostream.shared

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import app.dodora.dodostream.core.data.library.ListRepository
import app.dodora.dodostream.core.data.library.TitleRepository
import app.dodora.dodostream.core.data.testing.ScriptedAddons
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.library.TitleAnswer
import app.dodora.dodostream.core.model.library.TitleFields
import app.dodora.dodostream.core.model.library.TitleKind
import app.dodora.dodostream.core.model.library.TitleSource
import org.koin.core.context.GlobalContext
import kotlin.test.Test
import kotlin.test.assertEquals

/** My List with a remote and with fingers. */
@OptIn(ExperimentalTestApi::class)
class MyListTest : AppTest() {
    override val addons = ScriptedAddons(listOf(Cinema.addon()))
    private var isFilled = true

    /** Titles above the others that nobody knows more about than their name. */
    private var imported = 0

    override suspend fun prepare() {
        val koin = GlobalContext.get()
        install(ProfileId(1), "cinema")
        if (isFilled) Cinema.fillMyList(ProfileId(1), koin.get(), koin.get(), NOW_MILLIS)
        repeat(imported) { index ->
            val hint = TitleAnswer(TitleKind.Movie, "movie", "imported-$index", fields = TitleFields(name = "Imported $index"))
            koin.get<ListRepository>().add(koin.get<TitleRepository>().ensure(ProfileId(1), TitleSource.Hint(hint)))
        }
    }

    @Test
    fun `every card says how far somebody is and no add-on is asked`() =
        onTv {
            val before = requests.size
            assertEquals(listOf("salt", "neon", "account", "glasshouse", "ferry", "kite"), cards().take(6))
            assertCard("salt", "New", "S2 E6")
            assertCard("ferry", "Watched")
            assertCard("moth", "S1 E2 next")
            assertCard("engine", "Watched")
            assertCard("neon", "2026")
            assertEquals(before, requests.size)
        }

    @Test
    fun `the remote walks through the grid and comes back to the card it left`() =
        onTv {
            press(Key.DirectionRight)
            waitUntilFocused("my-list-neon")
            press(Key.DirectionDown)
            waitUntilFocused("my-list-moth")
            press(Key.Enter)
            waitUntilFocused("details-action")
            pressBack()
            waitUntilFocused("my-list-moth")
            press(Key.DirectionUp)
            press(Key.DirectionLeft)
            waitUntilFocused("my-list-salt")
            press(Key.DirectionLeft)
            waitUntilFocused("nav-library")
            press(Key.DirectionRight)
            waitUntilFocused("my-list-salt")
        }

    @Test
    fun `a removed title gives its focus to the next one and undo brings it back to its place`() =
        onTv {
            press(Key.DirectionRight)
            waitUntilFocused("my-list-neon")
            holdOk()
            click("Remove from My List")
            waitForText("Neon Monsoon removed from My List")
            // "Undo" has the focus; every direction leads back to the list.
            press(Key.DirectionDown)
            waitUntilFocused("my-list-account")
            undo()
            waitUntilFocused("my-list-neon")
            assertEquals(listOf("salt", "neon", "account"), cards().take(3))
        }

    @Test
    fun `marking a movie as watched changes its card in place`() =
        onTv {
            press(Key.DirectionRight)
            holdOk()
            click("Mark as watched")
            waitForText("Neon Monsoon marked as watched")
            waitUntil(
                timeoutMillis = PATIENCE_MILLIS,
            ) { onAllNodes(card("neon") and hasText("Watched")).fetchSemanticsNodes().isNotEmpty() }
            waitUntilFocused("my-list-neon")
            assertEquals(listOf("salt", "neon", "account"), cards().take(3))
        }

    @Test
    fun `filters narrow the list down and a filter without a title offers the way back`() =
        onTv {
            press("my-list-filter-series")
            waitForCards("salt", "moth", "engine")
            press("my-list-filter-started")
            waitForCards("salt", "moth")
            press("my-list-filter-series")
            waitForCards("salt", "thunder", "moth")
            field("my-list-search").performTextInput("neon")
            waitForText("Nothing matches the filters")
            click("Clear filters")
            waitForCards("salt", "neon", "account")
            onNode(hasTestTag("my-list-filter-series")).assertIsNotSelected()
        }

    @Test
    fun `the remote reaches search, filters and the order from the first card and comes back`() =
        onTv {
            press(Key.DirectionUp)
            waitUntilFocused("my-list-clear-up")
            press(Key.DirectionUp)
            waitUntilFocused("my-list-filter-movie")
            repeat(4) { press(Key.DirectionRight) }
            waitUntilFocused("my-list-sort")
            press(Key.Enter)
            click("Title")
            waitForCards("thunder", "orchard", "glasshouse")
            waitUntilFocused("my-list-sort")
            press(Key.DirectionUp)
            waitUntilFocused("my-list-search")
            press(Key.DirectionDown)
            press(Key.DirectionDown)
            press(Key.DirectionDown)
            press(Key.Enter)
            waitForTag("details-action")
        }

    @Test
    fun `the search finds a title without its accents and spaces`() =
        onTv {
            field("my-list-search").performTextInput(" thUNder")
            waitForCards("thunder")
        }

    @Test
    fun `watched titles go in one step and come back`() =
        onTv {
            click("Clear up")
            waitForText("3 titles removed from My List")
            assertEquals(0, onAllNodes(hasTestTag("my-list-clear-up")).fetchSemanticsNodes().size)
            assertEquals(listOf("salt", "neon", "account", "glasshouse", "kite", "thunder", "moth", "carto"), cards())
            undo()
            waitForTag("my-list-clear-up")
            waitForCards("salt", "neon", "account", "glasshouse", "ferry")
        }

    @Test
    fun `playing from the menu goes on where the title stopped`() =
        onTv {
            press(Key.DirectionDown)
            waitUntilFocused("my-list-thunder")
            holdOk()
            click("Resume")
            // No stream is remembered yet.
            waitForTag("streams")
        }

    @Test
    fun `a finger opens a title and holds it for the menu`() =
        runApp(Phone) {
            waitForTag("tab-library")
            useTouch()
            press("tab-library")
            waitForTag("my-list-salt")
            onNode(clickable("salt")).performTouchInput { longClick() }
            waitForIdle()
            click("Remove from My List")
            waitForText("Salt & Static removed from My List")
            undo()
            waitForTag("my-list-salt")
            onNode(clickable("salt")).performSemanticsAction(SemanticsActions.OnClick)
            waitForTag("details-action")
        }

    @Test
    fun `a title far down is loaded as soon as its card appears`() {
        imported = 80
        runApp(Phone) {
            fun isAsked(id: Int) = requests.any { it.endsWith("/meta/movie/imported-$id.json") }
            waitForTag("tab-library")
            useTouch()
            press("tab-library")
            waitForTag("my-list-imported-79")
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { (76..79).all(::isAsked) }
            waitForIdle()
            assertEquals(false, isAsked(10))
            onNode(hasScrollToNodeAction()).performScrollToNode(card("imported-10"))
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { isAsked(10) }
            assertEquals(false, isAsked(35))
        }
    }

    @Test
    fun `an empty list leads to the titles of home`() {
        isFilled = false
        runApp(Tv) {
            waitForTag("nav-library")
            useRemote()
            press("nav-library")
            waitForText("Nothing in My List yet")
            onNodeWithText("Browse titles").performSemanticsAction(SemanticsActions.OnClick)
            waitForTag("home")
        }
    }

    private fun onTv(block: suspend SkikoComposeUiTest.() -> Unit) =
        runApp(Tv) {
            waitUntilFocused("hero-action")
            useRemote()
            press("nav-library")
            waitForTag("my-list-salt")
            waitUntilFocused("my-list-salt")
            block()
        }

    private fun card(id: String) = hasTestTag("my-list-$id")

    private fun clickable(id: String) = hasAnyAncestor(card(id)) and hasClickAction()

    private fun SkikoComposeUiTest.assertCard(
        id: String,
        vararg texts: String,
    ) = texts.forEach { onNode((card(id) or hasAnyAncestor(card(id))) and hasText(it)).assertIsDisplayed() }

    /** The cards on the screen from left to right and top to bottom. */
    private fun SkikoComposeUiTest.cards(): List<String> =
        onAllNodes(hasAnyAncestor(hasTestTag("my-list")))
            .fetchSemanticsNodes()
            .mapNotNull { node ->
                node.config
                    .getOrNull(SemanticsProperties.TestTag)
                    ?.takeIf { it.startsWith("my-list-") && it != "my-list-clear-up" }
                    ?.removePrefix("my-list-")
                    ?.let { it to node.positionInRoot }
            }.sortedWith(compareBy({ it.second.y }, { it.second.x }))
            .map { it.first }

    private fun SkikoComposeUiTest.waitForCards(vararg ids: String) {
        waitUntil(timeoutMillis = PATIENCE_MILLIS) { cards().take(ids.size) == ids.toList() }
        waitForIdle()
    }

    private fun SkikoComposeUiTest.undo() {
        onNode(hasText("Undo")).performSemanticsAction(SemanticsActions.OnClick)
        waitForIdle()
    }

    private fun SkikoComposeUiTest.press(key: Key) {
        pressKey(key)
        waitForIdle()
    }

    /** Enter is the desktop's OK key. */
    private fun SkikoComposeUiTest.holdOk() {
        onAllNodes(isRoot())[0].performKeyInput { keyDown(Key.Enter) }
        mainClock.advanceTimeBy(1_000)
        waitForIdle()
        onAllNodes(isRoot())[0].performKeyInput { keyUp(Key.Enter) }
        waitForIdle()
    }
}
