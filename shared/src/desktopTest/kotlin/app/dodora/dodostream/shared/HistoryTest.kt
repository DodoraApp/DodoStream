package app.dodora.dodostream.shared

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import app.dodora.dodostream.core.data.testing.ScriptedAddons
import app.dodora.dodostream.core.model.ProfileId
import org.koin.core.context.GlobalContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** History with a remote and with fingers. */
@OptIn(ExperimentalTestApi::class)
class HistoryTest : AppTest() {
    override val addons = ScriptedAddons(listOf(Cinema.addon()))
    private var isFilled = true
    private var dailyMovies = 0
    private var binge = 0

    override suspend fun prepare() {
        val koin = GlobalContext.get()
        install(ProfileId(1), "cinema")
        if (isFilled) Cinema.fillHistory(ProfileId(1), koin.get(), koin.get(), NOW_MILLIS)
        if (binge > 0) Cinema.binge(ProfileId(1), koin.get(), koin.get(), NOW_MILLIS, binge)
        if (dailyMovies > 0) Cinema.watchDaily(ProfileId(1), koin.get(), koin.get(), NOW_MILLIS, dailyMovies)
    }

    @Test
    fun `the timeline names days, episodes and times without asking an add-on`() =
        onTv {
            assertEquals(
                listOf(
                    "Today",
                    "Neon Monsoon|2026|7:00 AM",
                    "Moth Season|S1 E1 · Porch Light|5:00 AM",
                    "Yesterday",
                    "Salt & Static|3 episodes|10:00 PM",
                ),
                texts().take(5),
            )
        }

    @Test
    fun `a day of a series opens in place and closes again`() =
        onTv {
            repeat(2) { press(Key.DirectionDown) }
            waitUntilFocusedText("Salt & Static")
            press(Key.Enter)
            waitForText(FATHOMS)
            waitUntilFocusedText("Salt & Static")
            press(Key.DirectionDown)
            waitUntilFocusedText(FATHOMS)
            press(Key.DirectionUp)
            press(Key.Enter)
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { onAllNodes(hasText(FATHOMS)).fetchSemanticsNodes().isEmpty() }
        }

    @Test
    fun `an entry opens its title and the way back ends at the entry`() =
        onTv {
            press(Key.DirectionDown)
            waitUntilFocusedText("Moth Season")
            press(Key.Enter)
            waitUntilFocused("details-action")
            pressBack()
            waitUntilFocusedText("Moth Season")
            assertEquals("Today", texts().first())
        }

    @Test
    fun `the menu beside an entry watches again and removes with undo`() =
        onTv {
            press(Key.DirectionRight)
            press(Key.Enter)
            click("Remove from History")
            waitForText("Neon Monsoon removed from History")
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { texts().none { it.startsWith("Neon Monsoon|") } }
            press(Key.DirectionDown)
            waitUntilFocusedText("Moth Season")
            undo()
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { texts()[1].startsWith("Neon Monsoon|") }
            waitUntilFocusedText("Neon Monsoon")
            press(Key.DirectionRight)
            press(Key.Enter)
            click("Watch again")
            waitForTag("streams")
        }

    @Test
    fun `search, kind and period narrow the timeline down`() =
        onTv {
            field("history-search").performTextInput("SALT")
            waitUntil(
                timeoutMillis = PATIENCE_MILLIS,
            ) { texts() == listOf("Yesterday", GROUP, "January 12", "Salt & Static|S1 E1 · Dead Air|8:00 AM") }
            press("history-filter-movie")
            waitForText("Nothing matches the filters")
            click("Clear filters")
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { texts().firstOrNull() == "Today" }
            onNodeWithText("Period").performSemanticsAction(SemanticsActions.OnClick)
            waitForIdle()
            click("2025")
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { texts().size == 2 && texts().last().startsWith("Glasshouse Nine|") }
        }

    @Test
    fun `a finger holds an entry for its menu`() =
        runApp(Phone) {
            waitForTag("tab-library")
            useTouch()
            press("tab-library")
            click("History")
            waitForText("Neon Monsoon")
            onNode(hasText("Neon Monsoon") and hasClickAction()).performTouchInput { longClick() }
            waitForIdle()
            click("Remove from History")
            waitForText("Neon Monsoon removed from History")
            undo()
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { texts()[1].startsWith("Neon Monsoon|") }
        }

    @Test
    fun `going back in time loads page after page`() {
        dailyMovies = 400
        onTv {
            // One heading and one entry a day; the ten of the cinema lie before them.
            var steps = 0
            while (onAllNodes(hasText("October 4, 2023")).fetchSemanticsNodes().isEmpty()) {
                assertTrue(steps++ < 60, "the oldest entry never came")
                onNode(hasTestTag("history")).performSemanticsAction(SemanticsActions.ScrollBy) { val _ = it(0f, 1_500f) }
                waitForIdle()
            }
        }
    }

    @Test
    fun `a day with more episodes than a page does not end the timeline`() {
        binge = 250
        onTv {
            waitForMatchBelow("250 episodes")
            waitForMatchBelow("Kite Weather")
        }
    }

    @Test
    fun `the last week goes in one step and comes back`() =
        onTv {
            press("history-menu", "Clear last week")
            waitForText("Last week removed from History")
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { texts().firstOrNull() == "January 5" }
            undo()
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { texts().firstOrNull() == "Today" }
            press("history-menu", "Clear last day")
            waitForText("Last day removed from History")
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { texts().firstOrNull() == "January 12" }
        }

    @Test
    fun `everything goes only after a question and leaves the way to the titles focused`() =
        onTv {
            press("history-menu", "Clear everything")
            waitForText("Clear all of History?")
            click("Cancel")
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { texts().firstOrNull() == "Today" }
            press("history-menu", "Clear everything")
            waitForText("Clear all of History?")
            onNode(hasClickAction() and hasText("Clear everything")).performSemanticsAction(SemanticsActions.OnClick)
            waitForText("Nothing watched yet")
            waitUntilFocused("library-browse")
        }

    @Test
    fun `an empty timeline leads to the titles of home`() {
        isFilled = false
        runApp(Tv) {
            waitForTag("nav-library")
            useRemote()
            press("nav-library")
            waitForText("Nothing in My List yet")
            click("History")
            waitForText("Nothing watched yet")
            click("Browse titles")
            waitForTag("home")
        }
    }

    private fun onTv(block: suspend SkikoComposeUiTest.() -> Unit) =
        runApp(Tv) {
            waitUntilFocused("hero-action")
            useRemote()
            press("nav-library")
            waitForText("Nothing in My List yet")
            click("History")
            waitForText("Neon Monsoon")
            // From the tabs into the list, past its filters.
            repeat(5) {
                val isInside = onAllNodes(hasAnyAncestor(hasTestTag("history")) and isFocused()).fetchSemanticsNodes().isNotEmpty()
                if (!isInside) press(Key.DirectionDown)
            }
            waitUntilFocusedText("Neon Monsoon")
            block()
        }

    /** The lines on the screen from top to bottom, their parts divided by bars. */
    private fun SkikoComposeUiTest.texts(): List<String> =
        onAllNodes(hasAnyAncestor(hasTestTag("history")))
            .fetchSemanticsNodes()
            // The list prepares the next row before it shows it.
            .filter { it.layoutInfo.isPlaced }
            .sortedBy { it.positionInRoot.y }
            .mapNotNull { node ->
                node.config
                    .getOrNull(SemanticsProperties.Text)
                    // The letter in place of missing artwork.
                    ?.filter { it.length > 1 }
                    ?.joinToString("|")
            }

    private fun SkikoComposeUiTest.waitForMatchBelow(text: String) =
        waitUntil(timeoutMillis = PATIENCE_MILLIS) {
            onNode(hasTestTag("history")).performSemanticsAction(SemanticsActions.ScrollBy) { val _ = it(0f, 100f) }
            onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()
        }

    private fun SkikoComposeUiTest.waitUntilFocusedText(text: String) =
        waitUntil(timeoutMillis = PATIENCE_MILLIS) { onAllNodes(isFocused() and hasText(text)).fetchSemanticsNodes().isNotEmpty() }

    private fun SkikoComposeUiTest.undo() {
        onNode(hasText("Undo")).performSemanticsAction(SemanticsActions.OnClick)
        waitForIdle()
    }

    private fun SkikoComposeUiTest.press(
        menu: String,
        item: String,
    ) {
        onNode(hasAnyAncestor(hasTestTag(menu)) and hasClickAction()).performSemanticsAction(SemanticsActions.OnClick)
        waitForIdle()
        click(item)
    }

    private fun SkikoComposeUiTest.press(key: Key) {
        pressKey(key)
        waitForIdle()
    }

    private companion object {
        const val FATHOMS = "S1 E4 · Ninety Fathoms"
        const val GROUP = "Salt & Static|3 episodes|10:00 PM"
    }
}
