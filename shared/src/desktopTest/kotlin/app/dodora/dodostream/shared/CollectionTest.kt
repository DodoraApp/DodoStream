package app.dodora.dodostream.shared

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.dp
import app.dodora.dodostream.core.data.testing.ScriptedAddons
import app.dodora.dodostream.core.model.ProfileId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Collection layouts, focus, requests and every empty or failed state on the real app. */
@OptIn(ExperimentalTestApi::class)
class CollectionTest : AppTest() {
    private val fixture = CollectionFixture()
    override val addons = ScriptedAddons(listOf(fixture.addon))

    override suspend fun prepare() = install(ProfileId(1), "collection")

    @Test
    fun `the first card has focus and Back returns to the collection card on every window`() {
        listOf(Tv, TabletLandscape, Phone).forEach { size ->
            runApp(size) {
                openCollection()
                waitUntilFocused("collection-t1")
                pressBack()
                waitUntilFocused(CARD)
            }
            forgetEverything()
        }
    }

    @Test
    fun `the menu of a collection card offers its page but not My List`() =
        runApp(Tv) {
            waitForTag("hero-action")
            val details = hasText("Details") and hasClickAction()
            val before = onAllNodes(details).fetchSemanticsNodes().size
            val card = hasTestTag(CARD)
            onNode((card or hasAnyAncestor(card)) and hasClickAction()).performSemanticsAction(SemanticsActions.OnLongClick)
            waitUntil { onAllNodes(details).fetchSemanticsNodes().size > before }
            onAllNodes(hasText("Add to My List")).assertCountEquals(0)
        }

    @Test
    fun `one part is a grid without tabs`() {
        fixture.mode = CollectionFixture.Mode.One
        runApp(Phone) {
            openCollection()
            waitForTag("collection-t1")
            onNodeWithTag("collection-grid").assertExists()
            onAllNodes(hasTestTag("collection-tabs")).assertCountEquals(0)
        }
    }

    @Test
    fun `sent header artwork and description are shown and a missing logo falls back to the name`() {
        fixture.header = CollectionFixture.Header.Broken
        runApp(Tv) {
            openCollection()
            waitForTag("collection-background")
            waitForTag("collection-description")
            waitForTag("collection-title")
            waitForText("Winter Lights")
        }
    }

    @Test
    fun `only the chosen tab loads and it survives a round trip`() {
        fixture.mode = CollectionFixture.Mode.Tabs
        runApp(Tv) {
            val before = openCollection()
            waitForTag("collection-t1")
            onAllNodes(hasTestTag("collection-t1")).assertCountEquals(1)
            assertEquals(listOf("/meta/collection/c1.json", "/catalog/movie/first.json"), requests.drop(before).map(::path))
            click("Second")
            waitForTag("collection-t3")
            assertEquals("/catalog/movie/second.json", requests.drop(before).last().let(::path))
            assertFalse(requests.drop(before).any { path(it).contains("third") })
            val card = hasTestTag("collection-t3")
            onNode((card or hasAnyAncestor(card)) and hasClickAction()).requestFocus()
            openCard("collection-t3")
            waitForTag("details")
            pressBack()
            waitUntilFocused("collection-t3")
            onNode(hasText("Second") and isSelected()).assertExists()
            pressBack()
            waitUntilFocused(CARD)
        }
    }

    @Test
    fun `rows load when they come near and show all opens the resolved catalog`() {
        fixture.mode = CollectionFixture.Mode.Rows
        runApp(Tv) {
            val before = openCollection()
            waitForTag("collection-t1")
            assertFalse(requests.drop(before).any { path(it).contains("fourth") })
            onNodeWithTag("collection-rows").performScrollToNode(hasTestTag("collection-row-3"))
            waitForTag("collection-t7")
            assertTrue(requests.drop(before).any { path(it).contains("fourth") })
            onNodeWithTag("collection-rows").performScrollToNode(hasTestTag("collection-row-0"))
            val showAll = hasTestTag("collection-row-0-show-all")
            // More titles than a row shows: the tile for all of them is at its end.
            onNode(hasScrollToNodeAction() and hasAnyAncestor(hasTestTag("collection-row-0"))).performScrollToNode(showAll)
            onNode((showAll or hasAnyAncestor(showAll)) and hasClickAction()).performSemanticsAction(SemanticsActions.OnClick)
            waitForTag("catalog-grid")
            waitForTag("catalog-t1")
        }
    }

    @Test
    fun `inline items in rows also have a show all page`() {
        fixture.mode = CollectionFixture.Mode.ItemsRows
        runApp(Phone) {
            openCollection()
            waitForTag("collection-i1")
            val showAll = hasTestTag("collection-row-0-show-all")
            onNode((showAll or hasAnyAncestor(showAll)) and hasClickAction()).performSemanticsAction(SemanticsActions.OnClick)
            waitForTag("catalog-i1")
            onNode(hasScrollToNodeAction() and hasAnyAncestor(hasTestTag("catalog-grid"))).performScrollToNode(hasTestTag("catalog-i25"))
            onNodeWithTag("catalog-i25").assertExists()
        }
    }

    @Test
    fun `a slow part shows a loading skeleton`() {
        fixture.mode = CollectionFixture.Mode.Loading
        runApp(Phone) {
            openCollection()
            waitForTag("collection-skeleton")
        }
    }

    @Test
    fun `a failed part can be tried again`() {
        fixture.mode = CollectionFixture.Mode.Failed
        runApp(TabletLandscape) {
            openCollection()
            waitForTag("collection-try-again")
            fixture.failCatalog = false
            click("Try again")
            waitForTag("collection-t1")
        }
    }

    @Test
    fun `a failed part keeps its title message and retry reachable below a rich header on short windows`() {
        fixture.mode = CollectionFixture.Mode.Failed
        fixture.header = CollectionFixture.Header.Broken
        listOf(Tv, PhoneLandscape).forEach { size ->
            runApp(size) {
                openCollection()
                waitForTag("collection-try-again")
                onNodeWithText("This could not be loaded").performScrollTo().assertIsDisplayed()
                onNodeWithTag("collection-try-again").performScrollTo().assertIsDisplayed()
            }
            forgetEverything()
        }
    }

    @Test
    fun `an empty part names the empty part`() {
        fixture.mode = CollectionFixture.Mode.EmptyPart
        runApp(Tv) {
            openCollection()
            waitForTag("collection-part-empty")
            waitForText("This part is empty")
        }
    }

    @Test
    fun `an empty collection names the collection`() {
        fixture.mode = CollectionFixture.Mode.Empty
        runApp(Phone) {
            openCollection()
            waitForTag("collection-empty")
            waitForText("This collection is empty")
        }
    }

    @Test
    fun `a collection whose add-ons are missing says so`() {
        fixture.mode = CollectionFixture.Mode.NotInstalled
        runApp(Tv) {
            openCollection()
            waitForTag("collection-not-installed")
            waitForText("The add-ons of this collection are not installed")
        }
    }

    @Test
    fun `tabs with nested collections show the chips and the nested row`() {
        fixture.mode = CollectionFixture.Mode.Nested
        runApp(Tv) {
            openCollection()
            waitForTag("collection-nested")
            waitForTag("collection-tabs")
            waitForTag("collection-t1")
            waitUntilFocused("collection-c-moth")
        }
    }

    @Test
    fun `Up goes to the tabs, the nested row and the description, and a chosen tab keeps focus`() {
        fixture.mode = CollectionFixture.Mode.Nested
        fixture.header = CollectionFixture.Header.Described
        runApp(Tv) {
            openCollection()
            waitUntilFocused("collection-c-moth")
            pressKey(Key.DirectionDown)
            waitUntilFocused("collection-tabs")
            pressKey(Key.DirectionRight)
            click("Second")
            waitForTag("collection-t15")
            useRemote()
            waitUntilFocused("collection-tabs")
            pressKey(Key.DirectionUp)
            waitUntilFocused("collection-nested")
            pressKey(Key.DirectionUp)
            waitUntilFocused("collection-description")
        }
    }

    @Test
    fun `a loading, a failed and an empty row show their title`() {
        fixture.mode = CollectionFixture.Mode.RowStates
        runApp(Phone) {
            openCollection()
            waitForTag("collection-rows")
            listOf("First", "Second", "Third").forEachIndexed { index, name ->
                onNodeWithTag("collection-rows").performScrollToNode(hasTestTag("collection-row-$index") or hasText(name))
                waitForText(name)
            }
        }
    }

    @Test
    fun `the head scrolls away with the grid`() {
        fixture.mode = CollectionFixture.Mode.Paged
        fixture.header = CollectionFixture.Header.Broken
        runApp(Phone) {
            openCollection()
            waitForTag("collection-t1")
            onNodeWithTag("collection-description").assertIsDisplayed()
            scrollGrid(15)
            onNodeWithTag("collection-description").assertDoesNotExist()
        }
    }

    @Test
    fun `the first card and its name show below the head of a TV`() {
        fixture.header = CollectionFixture.Header.Broken
        runApp(Tv) {
            openCollection()
            waitForTag("collection-t1")
            waitUntilFocused("collection-t1")
            val card = onNodeWithTag("collection-t1").getUnclippedBoundsInRoot()
            assertTrue(card.bottom <= 540.dp, "the card ends at ${card.bottom}")
        }
    }

    @Test
    fun `a further page that fails says so and offers to try again`() {
        fixture.mode = CollectionFixture.Mode.Paged
        runApp(TabletLandscape) {
            openCollection()
            waitForTag("collection-t1")
            scrollGrid(19)
            waitForTag("collection-failed")
            onNode(hasText("Try again") and hasClickAction()).assertIsDisplayed()
        }
    }

    private fun SkikoComposeUiTest.scrollGrid(index: Int) {
        onNode(hasScrollToNodeAction() and hasAnyAncestor(hasTestTag("collection-grid"))).performScrollToIndex(index)
        waitForIdle()
    }

    private suspend fun SkikoComposeUiTest.openCollection(): Int {
        waitForTag("hero-action")
        useRemote()
        val before = requests.size
        onNodeWithTag(CARD).requestFocus()
        openCard(CARD)
        waitForTag("collection")
        return before
    }

    private fun path(request: String) = request.substringAfter(".test")

    private companion object {
        const val CARD = "home-1-movie-pick-c1"
    }
}
