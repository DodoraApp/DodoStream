package app.dodora.dodostream.shared

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.requestFocus
import app.dodora.dodostream.core.data.search.SearchStore
import app.dodora.dodostream.core.data.testing.AddonReply
import app.dodora.dodostream.core.data.testing.LineUps
import app.dodora.dodostream.core.data.testing.ScriptedAddon
import app.dodora.dodostream.core.data.testing.ScriptedAddons
import app.dodora.dodostream.core.model.ProfileId
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.koin.core.context.GlobalContext
import kotlin.test.Test
import kotlin.test.assertEquals

/** The search tab with a remote and with a finger, and what it asks the add-ons. */
@OptIn(ExperimentalTestApi::class)
class SearchTest : AppTest() {
    /** Fails until [isMoodyDown] is over. */
    private val moody =
        ScriptedAddon("moody", MoodyManifest) {
            if (isMoodyDown) {
                AddonReply.Status(
                    403,
                )
            } else {
                AddonReply.Json("""{"metas":[{"id":"late","type":"movie","name":"The Late One"}]}""")
            }
        }

    override val addons = ScriptedAddons(LineUps.rough().addons + Cinema.addon() + Cinema.archive() + moody)
    private var isMoodyDown = true
    private var installed = listOf("cinema")
    private var searched = emptyList<String>()

    private val store get() = GlobalContext.get().get<SearchStore>()

    override suspend fun prepare() {
        val koin = GlobalContext.get()
        install(ProfileId(1), *installed.toTypedArray())
        Cinema.watch(ProfileId(1), koin.get(), koin.get(), NOW_MILLIS)
        rememberSearches(searched)
    }

    @Test
    fun `typing shows what the device knows and asks nobody`() =
        onSearch {
            val before = requests.size
            "thun".forEach { type(it.toString()) }
            waitForTag("search-title-thunder")
            // Kite Weather was never watched, but the catalog on Home had it.
            field("search-field").performTextReplacement("kit")
            waitForTag("search-title-kite")
            waitForIdle()
            assertEquals(emptyList(), requests.drop(before))
        }

    @Test
    fun `the remote goes from the field to a suggestion, and back returns to it`() =
        onSearch {
            type("th")
            waitForTag("search-title-thunder")
            pressKey(Key.DirectionDown)
            waitUntilFocused("search-submit")
            pressKey(Key.DirectionDown)
            waitUntilFocused("search-title-engine")
            press("search-title-engine")
            waitUntilFocused("details-action")
            pressBack()
            waitUntilFocused("search-title-engine")
            repeat(2) { pressKey(Key.DirectionUp) }
            waitUntilFocused("search-field")
        }

    @Test
    fun `a person of a title is searched at once, and back leads to that person`() {
        installed = listOf("cinema", "archive")
        runApp(Tv) {
            waitForTag("hero-action")
            useRemote()
            openCard("hero-details")
            waitForTag("details-action")
            scrollToPerson("Mara Vell")
            onNodeWithTag("person-Mara Vell").requestFocus()
            val before = requests.size
            pressKey(Key.Enter)
            waitForTag("search-result-moth")
            assertEquals(3, requests.drop(before).count { "search=Mara%20Vell" in it }, "one for each catalog that can search")
            onNode(hasSetTextAction()).assertTextContains("Mara Vell")
            waitUntilFocused("search-back")
            pressKey(Key.DirectionDown)
            waitForIdle()
            onNode(hasAnyAncestor(hasTestTag("search")) and isFocused()).assertExists()
            press("search-back")
            waitUntilFocused("person-Mara Vell")
        }
    }

    @Test
    fun `a finger on a person searches too, and the gesture leads back`() {
        installed = listOf("cinema", "archive")
        runApp(Phone) {
            waitForTag("hero-action")
            useTouch()
            openCard("hero-action-1")
            waitForTag("details-action")
            scrollToPerson("Mara Vell")
            onNodeWithTag("person-Mara Vell").performClick()
            waitForTag("search-result-moth")
            pressBack()
            waitForTag("person-Mara Vell")
        }
    }

    @Test
    fun `one search is forgotten and brought back`() {
        searched = listOf("harbor", "moth", "salt")
        onSearch {
            waitForTag("search-recent-salt")
            pressKey(Key.DirectionDown)
            waitUntilFocused("search-recent-salt")
            pressKey(Key.DirectionDown)
            pressKey(Key.DirectionRight)
            waitUntilFocused("search-forget-moth")
            press("search-forget-moth")
            // Focus is on the way to take it back; one step down leads to the row that took the place.
            waitForText("Undo")
            pressKey(Key.DirectionDown)
            waitUntilFocused("search-recent-harbor")
            assertEquals(listOf("salt", "harbor"), store.recent(ProfileId(1)).first())
            click("Undo")
            waitForTag("search-recent-moth")
        }
    }

    @Test
    fun `all searches are forgotten and brought back`() {
        searched = listOf("harbor", "salt")
        onSearch(Phone) {
            waitForTag("search-forget-all")
            onNodeWithTag("search-forget-all").performClick()
            waitForText("What are you looking for?")
            waitForText("Undo")
            onAllNodes(hasTestTag("search-recent")).assertCountEquals(0)
            click("Undo")
            waitForTag("search-recent-harbor")
            waitForTag("search-recent-salt")
        }
    }

    @Test
    fun `a search asks each catalog once, and results never take the focus`() {
        installed = listOf("main", "overlap", "slow", "streams")
        onSearch {
            type("movie 11")
            val before = requests.size
            field("search-field").performImeAction()
            waitForTag("search-result-${LineUps.movieId(110)}")
            pressKey(Key.DirectionDown)
            waitUntilFocused("search-result-${LineUps.movieId(11)}")
            pressKey(Key.DirectionRight)
            waitUntilFocused("search-result-${LineUps.movieId(110)}")
            mainClock.advanceTimeBy(10_000)
            waitForIdle()
            waitUntilFocused("search-result-${LineUps.movieId(110)}")
            val hosts = listOf("main", "overlap", "slow")
            val expected =
                hosts.flatMap { host ->
                    listOf("movie", "series").map { "https://$host.test/catalog/$it/top/search=movie%2011.json" }
                }
            assertEquals(expected.sorted(), requests.drop(before).sorted())
            // What was asked a moment ago is still known.
            field("search-field").performTextReplacement("movie 1")
            field("search-field").performTextReplacement("movie 11")
            field("search-field").performImeAction()
            waitForTag("search-result-${LineUps.movieId(110)}")
            waitForIdle()
            assertEquals(expected.size, requests.drop(before).size)
        }
    }

    @Test
    fun `results are grouped, and back returns to the one that was opened`() {
        installed = listOf("cinema", "archive")
        onSearch {
            type("the")
            pressKey(Key.DirectionDown)
            waitUntilFocused("search-submit")
            press("search-submit")
            waitForTag("search-result-carto")
            // The suggestions are gone, and focus is back where it can go on from.
            waitUntilFocused("search-field")
            pressKey(Key.DirectionDown)
            waitForIdle()
            pressKey(Key.DirectionDown)
            waitUntilFocused("search-result-engine")
            openResult("search-result-engine")
            waitUntilFocused("details-action")
            pressBack()
            waitUntilFocused("search-result-engine")
            pressKey(Key.DirectionDown)
            waitUntilFocused("search-result-the harbor channel")
            assertEquals(listOf("the"), store.recent(ProfileId(1)).first())
        }
    }

    @Test
    fun `a past search runs again with a tap, and another text brings the suggestions back`() {
        installed = listOf("cinema", "archive")
        searched = listOf("moth")
        onSearch(Phone) {
            waitForTag("search-recent-moth")
            onNodeWithTag("search-recent-moth").performClick()
            waitForTag("search-result-moth")
            type(" s")
            waitForTag("search-submit")
            onAllNodes(hasTestTag("search-results")).assertCountEquals(0)
        }
    }

    @Test
    fun `without an add-on that can search the way leads to the add-ons`() {
        installed = listOf("cinema")
        onSearch {
            type("moth")
            field("search-field").performImeAction()
            waitForTag("search-install")
            pressKey(Key.DirectionDown)
            waitUntilFocused("search-install")
            press("search-install")
            waitForTag("addons")
        }
    }

    @Test
    fun `an add-on that fails is named below what the others found, and only it is asked again`() {
        installed = listOf("moody", "archive", "cinema")
        onSearch {
            type("the")
            field("search-field").performImeAction()
            waitForTag("search-result-carto")
            onNodeWithTag("search-results").performScrollToNode(hasTestTag("search-silent"))
            waitForText("moody does not answer.")
            isMoodyDown = false
            val before = requests.size
            click("Try again")
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { onAllNodes(hasTestTag("search-silent")).fetchSemanticsNodes().isEmpty() }
            onNodeWithTag("search-results").performScrollToNode(hasTestTag("search-result-carto"))
            waitForTag("search-result-late")
            assertEquals(listOf("https://moody.test/catalog/movie/find/search=the.json"), requests.drop(before))
        }
    }

    @Test
    fun `if nobody answers the page says so and tries again`() {
        installed = listOf("moody", "cinema")
        onSearch {
            type("the")
            field("search-field").performImeAction()
            waitForText("moody does not answer.")
            pressKey(Key.DirectionDown)
            waitUntilFocused("search-try-again")
            isMoodyDown = false
            press("search-try-again")
            waitForTag("search-result-late")
            waitUntilFocused("search-field")
        }
    }

    private fun ComposeUiTest.openResult(card: String) =
        onNode(hasAnyAncestor(hasTestTag(card)) and hasClickAction()).performSemanticsAction(SemanticsActions.OnClick)

    private fun ComposeUiTest.type(text: String) {
        field("search-field").performTextInput(text)
        waitForIdle()
    }

    private fun onSearch(
        size: Size = Tv,
        block: suspend SkikoComposeUiTest.() -> Unit,
    ) = runApp(size) {
        waitForTag("hero-action")
        if (size == Phone) {
            useTouch()
            onNodeWithTag("tab-search").performClick()
            waitForTag("search")
        } else {
            useRemote()
            press("nav-search")
            waitForTag("search")
            pressKey(Key.DirectionRight)
            waitUntilFocused("search-field")
        }
        block()
    }
}

private val MoodyManifest =
    Json
        .parseToJsonElement(
            """{"id":"test.moody","name":"moody","version":"1.0.0","types":["movie"],"resources":["catalog"],
            "catalogs":[{"type":"movie","id":"find","name":"Find","extra":[{"name":"search","isRequired":true}]}]}""",
        ).jsonObject

/** One minute between two of them, the last one latest. */
internal suspend fun rememberSearches(searches: List<String>) =
    searches.forEachIndexed { index, text ->
        val koin = GlobalContext.get()
        SearchStore(koin.get(), koin.get(), { index * 60_000L }).remember(ProfileId(1), text)
    }
