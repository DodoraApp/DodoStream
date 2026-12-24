package app.dodora.dodostream.shared

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.requestFocus
import app.dodora.dodostream.core.data.addons.AddonStore
import app.dodora.dodostream.core.data.home.HomeLayoutStore
import app.dodora.dodostream.core.data.library.JournalRepository
import app.dodora.dodostream.core.data.testing.LineUps
import app.dodora.dodostream.core.data.testing.ScriptedAddons
import app.dodora.dodostream.core.model.AddonId
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.rules.HomeLayout
import app.dodora.dodostream.core.model.rules.HomeRowId
import app.dodora.dodostream.shared.title.toShownTitle
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.koin.core.context.GlobalContext
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Moving, renaming and hiding rows of Home, on the page itself and in "Edit Home". */
@OptIn(ExperimentalTestApi::class)
class HomeEditTest : AppTest() {
    override val addons = ScriptedAddons(listOf(Cinema.addon(), LineUps.streams()))
    private val mia = ProfileId(1)
    private var before = 0

    override suspend fun prepare() {
        val koin = GlobalContext.get()
        install(mia, "cinema")
        Cinema.watch(mia, koin.get(), koin.get(), NOW_MILLIS)
        before = requests.size
    }

    private fun layout(profile: ProfileId = mia): HomeLayout =
        runBlocking {
            GlobalContext
                .get()
                .get<HomeLayoutStore>()
                .layout(profile)
                .first()
        }

    private fun journal(): JournalRepository = GlobalContext.get().get()

    private fun continueRow() = runBlocking { journal().continueRow(mia).first() }

    private fun history() = runBlocking { journal().history(mia) to journal().upNext(mia).first() }

    /** Takes titles out of Continue Watching, one after the other. */
    private fun ComposeUiTest.remove(vararg ids: String) =
        ids.forEach { id ->
            val title = continueRow().shown.first { it.title.toShownTitle().id == id }.title
            runBlocking { journal().hide(title.id) }
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { onAllNodes(hasTestTag("home-continue-$id")).fetchSemanticsNodes().isEmpty() }
            waitForIdle()
        }

    private fun onTv(block: suspend SkikoComposeUiTest.() -> Unit) =
        runApp(Tv) {
            useRemote()
            waitUntilFocused("hero-action")
            block()
        }

    @Test
    fun `with the remote a row moves with its focused card and rests where it was`() =
        onTv {
            down("home-continue-moth")
            down("home-${Cinema.SERIES}-salt")
            pressKey(Key.DirectionRight)
            waitUntilFocused("home-${Cinema.SERIES}-moth")
            val place = top("home-${Cinema.SERIES}")
            adjust("Move up")
            waitForOrder(Cinema.SERIES, "continue")
            waitUntilFocused("home-${Cinema.SERIES}-moth")
            assertEquals(place, top("home-${Cinema.SERIES}"), 1f)
            repeat(2) { adjust("Move down") }
            waitForOrder(Cinema.SERIES, Cinema.NIGHT)
            waitUntilFocused("home-${Cinema.SERIES}-moth")
            assertEquals(place, top("home-${Cinema.SERIES}"), 1f)
            press(Key.DirectionUp)
            assertTrue(isFocusIn("home-${Cinema.MOVIES}"))
        }

    @Test
    fun `hiding the row with focus hands it to the row that takes its place`() =
        onTv {
            down("home-continue-moth")
            down("home-${Cinema.SERIES}-salt")
            adjust("Hide")
            waitForText("Popular series hidden")
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { isFocusIn("home-${Cinema.MOVIES}") }
            assertGone("home-${Cinema.SERIES}")
            onNodeWithTag("stage-pinned").assertExists()
            press(Key.DirectionUp)
            waitUntilFocused("home-continue-moth")
        }

    @Test
    fun `a hidden row comes back with undo`() =
        onTv {
            down("home-continue-moth")
            down("home-${Cinema.SERIES}-salt")
            adjust("Hide")
            waitForText("Popular series hidden")
            choose("Undo")
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { layout() == HomeLayout() }
            onNodeWithTag("stage-rows").performScrollToNode(hasTestTag("home-${Cinema.SERIES}"))
        }

    @Test
    fun `a row gets another name and its own one back`() =
        onTv {
            down("home-continue-moth")
            adjust("Rename")
            waitUntilFocused("rename-row-name")
            field("rename-row-name").performTextReplacement("Unfinished")
            press("rename-row-save")
            // The panel stays until the name is stored, and its field has the same text.
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { onAllNodes(hasTestTag("rename-row")).fetchSemanticsNodes().isEmpty() }
            waitForText("Unfinished")
            waitUntilFocused("home-continue-moth")
            adjust("Rename")
            waitForTag("rename-row-original")
            press("rename-row-original")
            waitForText("Continue Watching")
            waitUntilFocused("home-continue-moth")
            assertEquals(HomeLayout(), layout())
        }

    @Test
    fun `Edit Home carries a row, hides one, and automatic brings all of it back`() =
        onTv {
            openEditor()
            assertEquals(
                emptyList(),
                requests.drop(before).filter { "/catalog/" in it }.groupBy { it }.filterValues { it.size > 1 }.keys.toList(),
            )
            waitUntilFocused("edit-row-continue")
            menu("Move")
            repeat(2) { press(Key.DirectionDown) }
            waitUntilFocused("edit-row-continue")
            pressKey(Key.Enter)
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { layout().changes["continue"]?.place == 2 }
            waitForIdle()
            waitUntilFocused("edit-row-continue")

            press(Key.DirectionDown)
            waitUntilFocused("edit-row-${Cinema.MOVIES}")
            menu("Hide")
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { layout().isHidden(Cinema.MOVIES) }
            waitForIdle()
            onNode(hasTestTag("edit-row-${Cinema.MOVIES}") and hasAnyDescendantText("Hidden")).assertExists()
            waitUntilFocused("edit-row-${Cinema.MOVIES}")
            pressBack()
            waitUntilFocused("home-edit")
            listOf("home-${Cinema.NIGHT}", "home-continue-moth", "home-${Cinema.SERIES}").forEach { row ->
                press(Key.DirectionUp)
                assertTrue(isFocusIn(row), row)
            }

            openEditor()
            onNodeWithTag("edit-reset").requestFocus()
            pressKey(Key.Enter)
            waitForText("Home is automatic again")
            assertEquals(HomeLayout(), layout())
            choose("Undo")
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { layout().isHidden(Cinema.MOVIES) }

            waitForTag("edit-reset")
            onNodeWithTag("edit-reset").requestFocus()
            pressKey(Key.Enter)
            waitForGone("edit-reset")
            waitUntilFocused("edit-row-hero")
            assertEquals(HomeLayout(), layout())
        }

    @Test
    fun `with the remote removed titles come back one by one, and the history stays as it was`() =
        onTv {
            val history = history()
            remove("moth", "ferry")
            down("home-continue-engine")
            adjust("Removed titles")
            waitUntilFocused("removed-ferry")
            pressKey(Key.Enter)
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { continueRow().hidden.map { it.title.name } == listOf("Moth Season") }
            waitForText("Back in Continue Watching")
            waitUntilFocused("removed-ferry")
            // A wrong press is taken back in the same place.
            pressKey(Key.Enter)
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { continueRow().hidden.size == 2 }
            pressKey(Key.Enter)
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { continueRow().hidden.size == 1 }
            pressBack()
            waitUntilFocused("home-continue-engine")
            press(Key.DirectionLeft)
            waitUntilFocused("home-continue-ferry")
            assertGone("home-continue-moth")
            assertEquals(history, history())
        }

    @Test
    fun `the last removed title is still there when the row is gone`() =
        onTv {
            remove("moth", "ferry", "engine", "thunder", "salt")
            waitForTag("home-${Cinema.SERIES}")
            assertGone("home-continue-moth")
            openEditor()
            waitUntilFocused("edit-row-continue")
            onNode(hasTestTag("edit-row-continue") and hasAnyDescendantText("Removed titles: 5")).assertExists()
            menu("Removed titles")
            waitUntilFocused("removed-salt")
            pressKey(Key.Enter)
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { continueRow().shown.size == 1 }
            pressBack()
            waitUntilFocused("edit-row-continue")
            waitUntil(timeoutMillis = PATIENCE_MILLIS) {
                onAllNodes(hasText("Removed titles: 4", substring = true)).fetchSemanticsNodes().isNotEmpty()
            }
            pressBack()
            onNodeWithTag("stage-rows").performScrollToNode(hasTestTag("home-continue-salt"))
        }

    @Test
    fun `with fingers a removed title comes back from the dots of its row`() =
        runApp(Phone) {
            waitForTag("hero-action")
            useTouch()
            onNodeWithTag("stage-scroll").performScrollToNode(hasTestTag("home-continue-ferry"))
            openDots("home-continue")
            onNode(hasText("Removed titles")).assertDoesNotExist()
            choose("Hide")
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { layout().isHidden("continue") }
            choose("Undo")
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { layout() == HomeLayout() }
            remove("moth")
            openDots("home-continue")
            choose("Removed titles")
            waitForTag("removed-moth")
            press("removed-moth")
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { continueRow().hidden.isEmpty() }
            waitForText("Back in Continue Watching")
            pressBack()
            waitForGone("removed-titles")
            waitForTag("home-continue-moth")
        }

    @Test
    fun `the settings lead to the same page and get focus back`() =
        onTv {
            press("nav-settings")
            waitForTag("settings-home")
            onNodeWithTag("settings-home").requestFocus()
            pressKey(Key.Enter)
            waitUntilFocused("edit-row-continue")
            menu("Hide")
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { layout().isHidden("continue") }
            pressBack()
            waitUntilFocused("settings-home")
            press("nav-home")
            waitForTag("home-${Cinema.SERIES}")
            assertGone("home-continue-moth")
        }

    @Test
    fun `back leaves a carried row where it was`() =
        onTv {
            openEditor()
            waitUntilFocused("edit-row-continue")
            menu("Move")
            press(Key.DirectionDown)
            pressBack()
            waitUntilFocused("edit-row-continue")
            onNodeWithTag("edit-home").assertExists()
            assertEquals(HomeLayout(), layout())
        }

    @Test
    fun `without the hero Home begins with its first row`() =
        onTv {
            openEditor()
            onNodeWithTag("edit-row-hero").requestFocus()
            pressKey(Key.Enter)
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { layout().isHidden("hero") }
            pressBack()
            waitForGone("hero-action")
            onNodeWithTag("stage-rows").performScrollToNode(hasTestTag("home-continue-moth"))
            press(Key.DirectionUp)
            assertGone("hero-action")
            onNodeWithTag("stage-pinned").assertExists()
        }

    @Test
    fun `when everything is hidden the way back is still there`() =
        onTv {
            runBlocking {
                val store = GlobalContext.get().get<HomeLayoutStore>()
                val rows = listOf("hero", "continue", Cinema.SERIES, Cinema.MOVIES, Cinema.NIGHT)
                store.show(mia, rows.map { HomeRowId(it) }, isShown = false)
            }
            waitForText("Everything on Home is hidden")
            waitUntilFocused("home-edit")
            pressKey(Key.Enter)
            waitForTag("edit-row-continue")
            onNodeWithTag("edit-row-continue").requestFocus()
            menu("Show")
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { !layout().isHidden("continue") }
            pressBack()
            waitForTag("home-continue-moth")
        }

    @Test
    fun `the row of an add-on that is switched off is back in its place with its name`() =
        onTv {
            runBlocking {
                val koin = GlobalContext.get()
                val store = koin.get<HomeLayoutStore>()
                val row = HomeRowId(Cinema.NIGHT, AddonId(1))
                val rows = listOf("continue", "my-list", Cinema.SERIES, Cinema.MOVIES, Cinema.NIGHT)
                store.move(mia, rows.map { if (it == row.key) row else HomeRowId(it) }, listOf(row.key) + (rows - row.key), row.key)
                store.rename(mia, row, "Night")
                koin.get<AddonStore>().setUsed(mia, AddonId(1), used = false)
            }
            waitForGone("home-${Cinema.SERIES}")
            runBlocking { GlobalContext.get().get<AddonStore>().setUsed(mia, AddonId(1), used = true) }
            waitForOrder(Cinema.NIGHT, "continue", Cinema.SERIES)
            onNode(hasText("Night") and isHeading()).assertExists()
        }

    @Test
    fun `with fingers the dots beside the title move a row, and it stays in sight`() =
        listOf(Phone, TabletLandscape).forEach { size ->
            runApp(size) {
                waitForTag("hero-action")
                useTouch()
                onNodeWithTag("stage-scroll").performScrollToNode(hasTestTag("home-${Cinema.NIGHT}"))
                waitForIdle()
                repeat(3) {
                    openDots("home-${Cinema.NIGHT}")
                    choose("Move up")
                    waitForIdle()
                }
                waitUntil(timeoutMillis = PATIENCE_MILLIS) { layout().changes[Cinema.NIGHT]?.place == 0 }
                waitForIdle()
                val heading = onNode(hasText("For late evenings") and isHeading()).assertIsDisplayed()
                val title = heading.getUnclippedBoundsInRoot()
                assertTrue(title.top.value > 0, "$title")
            }
            forgetEverything()
        }

    @Test
    fun `a finger drags a row in Edit Home, and a tap opens its menu`() =
        runApp(Phone) {
            waitForTag("hero-action")
            useTouch()
            onNodeWithTag("stage-scroll").performScrollToNode(hasTestTag("home-edit"))
            press("home-edit")
            waitForTag("edit-home")
            onNodeWithTag("edit-handle-${Cinema.SERIES}", useUnmergedTree = true).performTouchInput {
                down(center)
                repeat(20) { moveBy(Offset(0f, -10f)) }
                up()
            }
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { layout().changes[Cinema.SERIES]?.place == 0 }
            waitForIdle()
            press("edit-row-continue")
            waitForText("Hide")
            onNode(hasText("Move")).assertDoesNotExist()
            choose("Hide")
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { layout().isHidden("continue") }
            assertEquals(HomeLayout(), layout(ProfileId(2)))
        }

    private fun SkikoComposeUiTest.press(key: Key) {
        pressKey(key)
        waitForIdle()
    }

    private fun SkikoComposeUiTest.down(expected: String) {
        press(Key.DirectionDown)
        waitUntilFocused(expected)
    }

    /** Opens the menu of the focused card and in it the actions of its row. */
    private fun SkikoComposeUiTest.adjust(action: String) {
        onAllNodes(isRoot())[0].performKeyInput { keyDown(Key.Enter) }
        mainClock.advanceTimeBy(1_000)
        waitForIdle()
        onAllNodes(isRoot())[0].performKeyInput { keyUp(Key.Enter) }
        waitForText("Adjust row")
        choose("Adjust row")
        waitForText("Edit Home")
        choose(action)
        waitForIdle()
    }

    private fun SkikoComposeUiTest.openDots(row: String) {
        onNode(hasAnyAncestor(hasTestTag("$row-menu")) and hasClickAction()).performSemanticsAction(SemanticsActions.OnClick)
        waitForText("Move up")
    }

    private fun SkikoComposeUiTest.openEditor() {
        if (onAllNodes(hasTestTag("home-edit")).fetchSemanticsNodes().isEmpty()) {
            onNodeWithTag("stage-rows").performScrollToNode(hasTestTag("home-edit"))
        }
        onNodeWithTag("home-edit").requestFocus()
        waitUntilFocused("home-edit")
        pressKey(Key.Enter)
        waitForTag("edit-home")
        waitForIdle()
    }

    /** Presses the focused row of "Edit Home" and chooses from its menu. */
    private fun SkikoComposeUiTest.menu(action: String) {
        pressKey(Key.Enter)
        waitForText(action)
        choose(action)
        waitForIdle()
    }

    /** The last one: a menu lies over the page. */
    private fun ComposeUiTest.choose(text: String) {
        val matches = onAllNodes(hasClickAction() and (hasText(text) or hasAnyDescendant(hasText(text))))
        matches[matches.fetchSemanticsNodes().lastIndex].performSemanticsAction(SemanticsActions.OnClick)
    }

    private fun hasAnyDescendantText(text: String) = hasText(text, substring = true) or hasAnyDescendant(hasText(text, substring = true))

    private fun ComposeUiTest.top(tag: String) = onNodeWithTag(tag).getUnclippedBoundsInRoot().top.value

    private fun ComposeUiTest.isFocusIn(tag: String) =
        onAllNodes(hasTestTag(tag) or hasAnyAncestor(hasTestTag(tag))).fetchSemanticsNodes().any {
            it.config.getOrNull(SemanticsProperties.Focused) == true
        }

    private fun ComposeUiTest.assertGone(tag: String) = onNodeWithTag(tag).assertDoesNotExist()

    private fun ComposeUiTest.waitForGone(tag: String) {
        waitUntil(timeoutMillis = PATIENCE_MILLIS) { onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isEmpty() }
        waitForIdle()
    }

    /** The rows that are on the screen one below the other. */
    private fun ComposeUiTest.waitForOrder(vararg keys: String) {
        val tags = keys.map { if (it == "continue") "home-continue-moth" else "home-$it" }

        fun tops() = tags.map { tag -> onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().firstOrNull()?.positionInRoot?.y }
        waitUntil("rows in the order ${keys.toList()}", timeoutMillis = PATIENCE_MILLIS) {
            val tops = tops()
            null !in tops && tops.filterNotNull().let { it == it.sorted() }
        }
        waitForIdle()
    }

    private fun assertEquals(
        expected: Float,
        actual: Float,
        tolerance: Float,
    ) = assertTrue(abs(expected - actual) <= tolerance, "$actual instead of $expected")
}
