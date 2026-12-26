package app.dodora.dodostream.shared

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import app.dodora.dodostream.core.data.testing.AddonReply
import app.dodora.dodostream.core.data.testing.LineUps
import app.dodora.dodostream.core.data.testing.ScriptedAddon
import app.dodora.dodostream.core.data.testing.ScriptedAddons
import app.dodora.dodostream.core.model.ProfileId
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals

/** The page of one catalog: the way there and back, its pages and its genres. */
@OptIn(ExperimentalTestApi::class)
class CatalogTest : AppTest() {
    private var isSecondPageDown = true

    /** Pages of 20 titles, 50 in all. The second one fails until [isSecondPageDown] is over. */
    private val halting =
        ScriptedAddon("halting", HaltingManifest) { call ->
            val skip = call.extra["skip"]?.toInt() ?: 0
            val titles = (skip + 1..minOf(skip + 20, 50)).joinToString { """{"id":"t$it","type":"movie","name":"Title $it"}""" }
            if (skip == 20 && isSecondPageDown) AddonReply.Status(403) else AddonReply.Json("""{"metas":[$titles]}""")
        }

    override val addons = ScriptedAddons(listOf(LineUps.main(), Cinema.shelf(), Cinema.addon(), halting))
    private var installed = listOf("main")

    override suspend fun prepare() = install(ProfileId(1), *installed.toTypedArray())

    @Test
    fun `the row leads to all titles, the next page comes by itself, and back returns to the row`() =
        onHome {
            val before = requests.size
            openCatalog("home-1-movie-top")
            waitUntilFocused("catalog-${LineUps.movieId(1)}")
            // The row on Home has loaded the first page already.
            assertEquals(emptyList(), requests.drop(before))
            show("catalog-${LineUps.movieId(100)}")
            show("catalog-${LineUps.movieId(120)}")
            waitForIdle()
            assertEquals(listOf("https://main.test/catalog/movie/top/skip=100.json"), requests.drop(before))
            pressBack()
            waitUntilFocused("home-1-movie-top-show-all")
        }

    @Test
    fun `a title opens its page, and back returns to it`() =
        onHome {
            openCatalog("home-1-movie-top")
            waitUntilFocused("catalog-${LineUps.movieId(1)}")
            repeat(2) { pressKey(Key.DirectionDown) }
            pressKey(Key.DirectionRight)
            waitForIdle()
            val card =
                (1..40).first {
                    val card = hasTestTag("catalog-${LineUps.movieId(it)}")
                    onAllNodes((card or hasAnyAncestor(card)) and isFocused()).fetchSemanticsNodes().isNotEmpty()
                }
            pressKey(Key.Enter)
            waitUntilFocused("details-action")
            pressBack()
            waitUntilFocused("catalog-${LineUps.movieId(card)}")
        }

    @Test
    fun `a genre asks the add-on once and leaves the focus on it`() {
        installed = listOf("shelf")
        onHome {
            openCatalog("home-1-movie-all")
            waitUntilFocused("catalog-salt")
            val before = requests.size
            pressKey(Key.DirectionUp)
            waitUntilFocused("catalog-genres")
            repeat(2) { pressKey(Key.DirectionRight) }
            pressKey(Key.Enter)
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { onAllNodes(hasTestTag("catalog-carto")).fetchSemanticsNodes().isEmpty() }
            waitForTag("catalog-thunder")
            waitUntilFocused("catalog-genres")
            click("All")
            waitForTag("catalog-carto")
            assertEquals(listOf("https://shelf.test/catalog/movie/all/genre=Drama.json"), requests.drop(before))
        }
    }

    @Test
    fun `a page that fails keeps the ones before and can be tried again`() {
        installed = listOf("halting")
        onHome(Phone) {
            openCatalog("home-1-movie-long")
            waitForTag("catalog-t1")
            waitForTag("catalog-failed")
            onNodeWithTag("catalog-t1").assertExists()
            isSecondPageDown = false
            click("Try again")
            show("catalog-t40")
            show("catalog-t50")
            onAllNodes(hasTestTag("catalog-failed")).assertCountEquals(0)
        }
    }

    @Test
    fun `a short row without genres has nothing more to show`() {
        installed = listOf("cinema")
        onHome(Phone) {
            onNodeWithTag("stage-scroll").performScrollToNode(hasTestTag("home-${Cinema.MOVIES}"))
            onAllNodes(hasTestTag("home-${Cinema.MOVIES}-show-all")).assertCountEquals(0)
        }
    }

    private fun ComposeUiTest.show(tag: String) {
        waitUntil(timeoutMillis = PATIENCE_MILLIS) {
            try {
                onNode(
                    hasScrollToNodeAction() and hasAnyAncestor(hasTestTag("catalog-grid")) and !hasTestTag("catalog-genres"),
                ).performScrollToNode(hasTestTag(tag))
                true
            } catch (_: AssertionError) {
                false
            }
        }
    }

    private fun onHome(
        size: Size = Tv,
        block: suspend SkikoComposeUiTest.() -> Unit,
    ) = runApp(size) {
        waitForTag("hero-action")
        if (size == Tv) useRemote() else useTouch()
        block()
    }

    private companion object {
        val HaltingManifest =
            Json
                .parseToJsonElement(
                    """{"id":"test.halting","name":"halting","version":"1.0.0","types":["movie"],"resources":["catalog"],
                    "catalogs":[{"type":"movie","id":"long","name":"Long","extra":[{"name":"skip"}]}]}""",
                ).jsonObject
    }
}
