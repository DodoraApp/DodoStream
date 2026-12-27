package app.dodora.dodostream.shared

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.pressKey
import app.dodora.dodostream.core.data.settings.SettingsStore
import app.dodora.dodostream.core.data.testing.ScriptedAddons
import app.dodora.dodostream.core.model.ProfileId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.koin.core.context.GlobalContext
import org.koin.core.context.stopKoin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What Trakt adds to the page of a title: the question, the answers, and what follows from them. */
@OptIn(ExperimentalTestApi::class)
class TraktExtrasTest : AppTest() {
    private var isBroken = false
    private var asks: Boolean? = null
    private val trakt = Cinema.trakt { isBroken }
    override val addons = ScriptedAddons(listOf(Cinema.addon(hasImdbIds = true), trakt))
    override var traktClientId: String? = "app"
    private val asked get() = requests.filter { "api.trakt.tv" in it }
    private val settings get() = GlobalContext.get().get<SettingsStore>()

    override suspend fun prepare() {
        val koin = GlobalContext.get()
        install(ProfileId(1), "cinema")
        Cinema.watch(ProfileId(1), koin.get(), koin.get(), NOW_MILLIS)
        asks?.let { settings.setAsksTrakt(it) }
    }

    @Test
    fun `a yes brings the rows, and holds on every page and after a restart`() {
        onMovie(Tv) {
            pressDownTo("details-extras-offer")
            assertEquals(emptyList(), asked, "Trakt learns nothing before the answer")
            pressKey(Key.Enter)
            waitUntilFocused("details-collection-${Cinema.imdbOf("carto")}")
            assertNone("details-extras-offer")
            pressKey(Key.DirectionRight)
            waitUntilFocused("details-collection-${Cinema.imdbOf("neon")}")
            pressKey(Key.Enter)
            waitUntilFocused("details-action")
            waitForTag("title-ratings")
            assertNone("details-extras-offer")
            // Longer than the page behind keeps its answers going.
            mainClock.advanceTimeBy(20_000)
            pressBack()
            waitUntilFocused("details-collection-${Cinema.imdbOf("neon")}")
            pressKey(Key.DirectionDown)
            waitUntilFocused("details-related")
        }
        val before = asked.size
        stopKoin()
        onMovie(Tv) {
            waitForTag("title-ratings")
            pressDownTo("details-collection")
            assertEquals(before, asked.size, "what is known is not asked again")
        }
    }

    @Test
    fun `a no leaves a line whose button explains it again before it turns Trakt on`() =
        onMovie(Tv) {
            pressDownTo("details-extras-offer")
            pressKey(Key.DirectionRight)
            waitUntilFocused("offer-decline")
            pressKey(Key.Enter)
            waitUntilFocused("details-extras-off")
            assertEquals(false, settings.asksTrakt.first())

            pressKey(Key.Enter)
            waitForTag("extras-dialog")
            click("No thanks")
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { onAllNodesWithTag("extras-dialog").fetchSemanticsNodes().isEmpty() }
            waitUntilFocused("details-extras-off")
            assertEquals(false, settings.asksTrakt.first())
            assertEquals(emptyList(), asked)

            pressKey(Key.Enter)
            waitForTag("extras-dialog")
            waitForIdle()
            onAllNodes(isFocused()).onLast().performKeyInput { pressKey(Key.Enter) }
            waitUntilFocused("details-collection-${Cinema.imdbOf("carto")}")
            assertNone("details-extras-off")
        }

    @Test
    fun `without an answer from Trakt the page is as before, and focus stays near`() {
        isBroken = true
        onMovie(Tv) {
            pressDownTo("details-extras-offer")
            pressKey(Key.Enter)
            waitUntilFocused("details-trailers")
            for (tag in listOf("details-extras-offer", "details-extras-off", "details-collection", "details-related")) assertNone(tag)
            assertTrue(asked.isNotEmpty())
        }
    }

    @Test
    fun `a build without an ID of Trakt offers nothing`() {
        traktClientId = null
        asks = true
        onMovie(Tv) {
            waitForTag("details-people")
            onNodeWithTag("title-scroll").performScrollToNode(hasTestTag("details-trailers"))
            mainClock.advanceTimeBy(5_000)
            waitForIdle()
            for (tag in listOf("title-ratings", "details-extras-offer", "details-extras-off", "details-related")) assertNone(tag)
            assertEquals(emptyList(), asked)
        }
    }

    @Test
    fun `late ratings move nothing on a TV`() = lateRatings(Tv)

    @Test
    fun `late ratings move nothing on a phone`() = lateRatings(Phone)

    private fun lateRatings(size: Size) {
        asks = true
        trakt.delayMillis = 6_000
        onMovie(size) {
            waitForTag("details-people")
            waitForTag("title-ratings")
            assertNone("details-related")
            val before = onNodeWithTag("details-action").getUnclippedBoundsInRoot()
            mainClock.advanceTimeBy(20_000)
            waitForIdle()
            waitUntil(timeoutMillis = PATIENCE_MILLIS) {
                onAllNodes(hasContentDescription("Rotten Tomatoes 94%")).fetchSemanticsNodes().isNotEmpty()
            }
            assertEquals(before, onNodeWithTag("details-action").getUnclippedBoundsInRoot())
        }
    }

    @Test
    fun `on a phone the card turns it on, and the settings turn it off again`() =
        onMovie(Phone) {
            waitForTag("details-people")
            onNodeWithTag("title-scroll").performScrollToNode(hasTestTag("details-extras-offer"))
            press("offer-accept")
            waitForTag("title-ratings")
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { onAllNodesWithTag("details-extras-offer").fetchSemanticsNodes().isEmpty() }
            onNodeWithTag("title-scroll").performScrollToNode(hasTestTag("details-related"))
            pressBack()
            press("tab-settings")
            waitForTag("settings-connections")
            press("settings-connections")
            waitForTag("connections-extras")
            waitForIdle()
            onNodeWithTag("connections-extras").assertIsOn()
            press("connections-extras")
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { runBlocking { settings.asksTrakt.first() } == false }
            waitForIdle()
            onNodeWithTag("connections-extras").assertIsOff()
            pressBack()
            press("tab-home")
            waitForTag("hero-action")
            openPage("home-continue-ferry")
            waitForTag("details-people")
            onNodeWithTag("title-scroll").performScrollToNode(hasTestTag("details-extras-off"))
            assertNone("title-ratings")
        }

    private fun SkikoComposeUiTest.assertNone(tag: String) = assertEquals(0, onAllNodesWithTag(tag).fetchSemanticsNodes().size, tag)

    /** Past the cast and the trailers. */
    private fun SkikoComposeUiTest.pressDownTo(tag: String) {
        waitForTag("details-people")
        mainClock.advanceTimeBy(2_000)
        waitForIdle()
        repeat(3) {
            pressKey(Key.DirectionDown)
            waitForIdle()
        }
        waitUntilFocused(tag)
    }

    private fun onMovie(
        size: Size,
        block: suspend SkikoComposeUiTest.() -> Unit,
    ) = runApp(size) {
        waitForTag("hero-action")
        if (size == Tv) useRemote() else useTouch()
        openPage("home-continue-ferry")
        waitForTag("details-action")
        if (size == Tv) waitUntilFocused("details-action")
        block()
    }
}
