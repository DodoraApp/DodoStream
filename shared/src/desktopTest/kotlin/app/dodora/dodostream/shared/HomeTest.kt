package app.dodora.dodostream.shared

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import app.dodora.dodostream.core.data.testing.ScriptedAddons
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoMotion
import app.dodora.dodostream.core.model.ProfileId
import coil3.EventListener
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import coil3.decode.DataSource
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import org.koin.core.context.GlobalContext
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The hero and the stage of Home, with a remote on a TV and with fingers on a tablet and a phone. */
@OptIn(ExperimentalTestApi::class)
class HomeTest : AppTest() {
    override val addons = ScriptedAddons(listOf(Cinema.addon()))

    override suspend fun prepare() {
        val koin = GlobalContext.get()
        install(ProfileId(1), "cinema")
        Cinema.watch(ProfileId(1), koin.get(), koin.get(), NOW_MILLIS)
    }

    @Test
    fun `up and down on the dots turn the title and ok takes it`() =
        onTv {
            onNodeWithText("Resume S2 E4").assertIsDisplayed()
            focusDots()

            press(Key.DirectionDown)

            onNodeWithTag("hero-title-movie/kite").assertIsDisplayed()
            assertGone("hero-title-series/salt")
            onNodeWithTag("hero-dots").assertIsFocused()

            press(Key.DirectionUp)
            onNodeWithTag("hero-title-series/salt").assertIsDisplayed()

            press(Key.DirectionDown)
            press(Key.Enter)
            onNodeWithTag("hero-action").assertIsFocused()
            onNodeWithText("Play").assertIsDisplayed()
        }

    @Test
    fun `the title changes by itself while nobody does anything`() =
        onTv {
            mainClock.advanceTimeBy(DodoMotion.HERO_MILLIS - 1_000)
            onNodeWithTag("hero-title-series/salt").assertExists()
            // A key starts the wait anew, even one that changes nothing.
            press(Key.DirectionRight)
            mainClock.advanceTimeBy(DodoMotion.HERO_MILLIS - 1_000)
            onNodeWithTag("hero-title-series/salt").assertExists()
            mainClock.advanceTimeBy(2_000)
            onNodeWithTag("hero-title-movie/kite").assertExists()
            onNodeWithTag("hero-details").assertIsFocused()
            mainClock.advanceTimeBy(DodoMotion.HERO_MILLIS + 1_000)
            assertGone("hero-title-movie/kite")
        }

    @Test
    fun `the title stays while the focus is in the rows`() =
        onTv {
            press(Key.DirectionDown)
            mainClock.advanceTimeBy(DodoMotion.HERO_MILLIS * 2)
            press(Key.DirectionUp)
            onNodeWithTag("hero-title-series/salt").assertExists()
        }

    @Test
    fun `the titles go round at both ends`() =
        onTv {
            focusDots()
            press(Key.DirectionUp)
            onNodeWithTag("hero-title-movie/glasshouse").assertIsDisplayed()
            press(Key.DirectionDown)
            onNodeWithTag("hero-title-series/salt").assertIsDisplayed()
        }

    @Test
    fun `holding down on the dots turns one title per fade`() =
        onTv {
            focusDots()
            onAllNodes(isRoot())[0].performKeyInput {
                keyDown(Key.DirectionDown)
                advanceEventTime(1_200)
                keyUp(Key.DirectionDown)
            }
            waitForIdle()
            onNodeWithTag("hero-dots").assertIsFocused()
            // At once, after the wait of the keyboard, and then one each 400 ms. Without the limit it would be over ten.
            val shown =
                listOf("series/moth", "movie/carto", "series/engine").count {
                    onAllNodesWithTag("hero-title-$it").fetchSemanticsNodes().isNotEmpty()
                }
            assertEquals(1, shown)
        }

    @Test
    fun `right and left only move the focus and never the title`() =
        onTv {
            listOf("hero-details", "hero-dots", "hero-dots").forEach { tag ->
                press(Key.DirectionRight)
                onNodeWithTag(tag).assertIsFocused()
            }
            listOf("hero-details", "hero-action").forEach { tag ->
                press(Key.DirectionLeft)
                onNodeWithTag(tag).assertIsFocused()
            }
            onNodeWithTag("hero-title-series/salt").assertIsDisplayed()
        }

    @Test
    fun `a title fades over in 400 ms`() =
        onTv {
            focusDots()
            mainClock.autoAdvance = false
            pressKey(Key.DirectionDown)
            mainClock.advanceTimeBy(200)
            onNodeWithTag("hero-title-series/salt").assertExists()
            onNodeWithTag("hero-title-movie/kite").assertExists()
            mainClock.advanceTimeBy(300)
            assertGone("hero-title-series/salt")
        }

    @Test
    fun `left on the main action leads to the navigation on every title and right comes back to it`() =
        onTv {
            nextTitle()
            press(Key.DirectionLeft)
            waitUntilFocused("nav-home")
            onNodeWithTag("hero-title-movie/kite").assertIsDisplayed()
            press(Key.DirectionRight)
            waitUntilFocused("hero-action")
        }

    @Test
    fun `the details button is labelled and opens the page`() =
        onTv {
            onNodeWithText("Details").assertIsDisplayed()
            press(Key.DirectionRight)
            press(Key.Enter)
            waitUntilFocused("details-action")
            pressBack()
            waitUntilFocused("hero-details")
        }

    @Test
    fun `up from the rows always returns to the main action`() =
        onTv {
            press(Key.DirectionRight)
            press(Key.DirectionDown)
            press(Key.DirectionUp)
            waitUntilFocused("hero-action")
        }

    @Test
    fun `down pins the stage and up brings the hero back`() =
        onTv {
            nextTitle()
            press(Key.DirectionDown)

            waitUntilFocused("home-continue-moth")
            onNodeWithTag("stage-pinned").assertExists()
            val row = onNodeWithTag("home-continue-moth").getUnclippedBoundsInRoot()
            assertTrue(row.top > STAGE_HEIGHT && row.bottom < 400.dp, "the current row is whole below the stage: $row")
            val next = onNodeWithTag("home-${Cinema.SERIES}-salt").getUnclippedBoundsInRoot()
            assertTrue(Tv.height.dp - next.top > 60.dp, "more than half of the next posters shows: $next")

            press(Key.DirectionUp)

            waitUntilFocused("hero-action")
            onNodeWithTag("stage-hero").assertExists()
            onNodeWithTag("hero-title-movie/kite").assertIsDisplayed()
        }

    @Test
    fun `every row rests at the same place below the stage`() =
        onTv {
            val tops =
                listOf("Continue Watching", "Popular series", "Popular movies", "For late evenings").map { name ->
                    press(Key.DirectionDown)
                    onNode(hasText(name) and hasAnyAncestor(hasTestTag("stage-rows"))).getUnclippedBoundsInRoot().top
                }
            tops.forEach { assertTrue(abs((it - tops.first()).value) <= 1f, "$tops") }
        }

    @Test
    fun `the stage shows a card after 450 ms on it and keeps the previous title until then`() =
        onTv {
            mainClock.autoAdvance = false
            pressKey(Key.DirectionDown)
            mainClock.advanceTimeBy(400)
            onNodeWithTag("stage-title-series/salt").assertExists()
            assertGone("stage-title-series/moth")
            mainClock.advanceTimeBy(800)
            onNodeWithTag("stage-title-series/moth").assertExists()
            assertGone("stage-title-series/salt")
        }

    @Test
    fun `passing cards while holding right never changes the stage`() =
        onTv {
            repeat(3) { press(Key.DirectionDown) }
            rest()
            onNodeWithTag("stage-title-movie/kite").assertExists()
            mainClock.autoAdvance = false
            repeat(6) {
                pressKey(Key.DirectionRight)
                mainClock.advanceTimeBy(300)
                assertEquals(1, onAllNodesWithTag("stage-title-movie/kite").fetchSemanticsNodes().size)
            }
            onNodeWithTag("home-${Cinema.MOVIES}-ferry").assertIsFocused()
            mainClock.advanceTimeBy(1_500)
            onNodeWithTag("stage-title-movie/ferry").assertExists()
        }

    @Test
    fun `holding ok opens the menu with my list and details`() =
        onTv {
            holdOk()
            // One on the button, one in the menu.
            onAllNodesWithText("Details").assertCountEquals(2)
            onNodeWithText("Add to My List").performSemanticsAction(SemanticsActions.OnClick)
            waitForIdle()
            waitUntilFocused("hero-action")
            holdOk()
            onNodeWithText("Remove from My List").assertIsDisplayed()
        }

    @Test
    fun `coming back from another page keeps the hero and the focused card`() =
        onTv {
            nextTitle()
            press(Key.DirectionDown)
            press(Key.DirectionRight)
            waitUntilFocused("home-continue-ferry")
            press("nav-search")
            waitForIdle()
            press("nav-home")
            waitForIdle()
            onNodeWithTag("stage-pinned").assertExists()
            press(Key.DirectionUp)
            onNodeWithTag("hero-title-movie/kite").assertIsDisplayed()
        }

    @Test
    fun `fingers scroll a tablet and a phone freely and nothing stays pinned`() =
        listOf(TabletLandscape, Phone).forEach { size ->
            runApp(size) {
                waitForTag("hero-action")
                useTouch()
                val before = onNodeWithTag("hero-action").getUnclippedBoundsInRoot().top
                onNodeWithTag("stage-scroll").performTouchInput {
                    down(center)
                    // Slowly, so there is no fling: the page has to stay exactly where the finger leaves it.
                    repeat(10) { moveBy(Offset(0f, -15f), delayMillis = 60) }
                    advanceEventTime(300)
                    up()
                }
                waitForIdle()
                val moved = before - onNodeWithTag("hero-action").getUnclippedBoundsInRoot().top
                assertTrue(moved > 100.dp && moved <= 150.dp, "the page follows the finger and does not snap: $moved")
                repeat(3) { onNodeWithTag("stage-scroll").performTouchInput { swipeUp() } }
                waitForIdle()
                // A focused control stays alive outside the window.
                val left = onAllNodesWithTag("hero-action").fetchSemanticsNodes()
                assertTrue(left.all { it.boundsInRoot.isEmpty })
                assertGone("stage-pinned")
                onNodeWithText("For late evenings").assertIsDisplayed()
            }
            forgetEverything()
        }

    @Test
    fun `swiping the hero changes the title and buttons replace the menu`() =
        listOf(TabletLandscape, Phone).forEach { size ->
            runApp(size) {
                waitForTag("hero-action")
                useTouch()
                onNodeWithTag("stage-touch-hero").performTouchInput { swipeLeft() }
                waitForIdle()
                onNodeWithTag("hero-title-movie/kite").assertIsDisplayed()
                onNodeWithTag("stage-touch-hero").performTouchInput { swipeRight() }
                waitForIdle()
                onNodeWithTag("hero-title-series/salt").assertIsDisplayed()
                onNodeWithTag("stage-touch-hero").performTouchInput { swipeRight() }
                waitForIdle()
                // Endless, like the arrows.
                onNodeWithTag("hero-title-movie/glasshouse").assertIsDisplayed()
                onNodeWithTag("stage-touch-hero").performTouchInput { swipeLeft() }
                waitForIdle()

                assertGone("stage-hero")
                onNodeWithContentDescription("Details").assertIsDisplayed()
                onNodeWithContentDescription("Add to My List").performTouchInput { click() }
                waitForIdle()
                onNodeWithContentDescription("Remove from My List").assertIsDisplayed()
            }
            forgetEverything()
        }

    @OptIn(DelicateCoilApi::class)
    @Test
    fun `the logo of the next title is there before the hero turns to it`() =
        listOf(Tv, TabletLandscape, PhoneLandscape, Phone).forEach { size ->
            val loaded = CopyOnWriteArrayList<Pair<String, DataSource>>()
            val shared = SingletonImageLoader.get(PlatformContext.INSTANCE)
            shared.memoryCache?.clear()
            SingletonImageLoader.setUnsafe(
                shared
                    .newBuilder()
                    .eventListener(
                        object : EventListener() {
                            override fun onSuccess(
                                request: ImageRequest,
                                result: SuccessResult,
                            ) {
                                loaded += request.data.toString() to result.dataSource
                            }
                        },
                    ).build(),
            )
            val logo = { loaded.filter { (url) -> "logo" in url && "kite" in url }.map { it.second } }
            runApp(size) {
                waitForTag("hero-action")
                if (size == Tv) useRemote() else useTouch()
                waitUntil(timeoutMillis = PATIENCE_MILLIS) { logo().isNotEmpty() }
                val before = logo().size
                if (size == Tv) {
                    waitUntilFocused("hero-action")
                    press(Key.DirectionRight)
                    press(Key.DirectionRight)
                    press(Key.DirectionDown)
                } else {
                    onNodeWithTag("stage-touch-hero").performTouchInput { swipeLeft() }
                }
                waitForTag("hero-title-movie/kite")
                val shown = logo().drop(before)
                assertTrue(shown.isNotEmpty() && shown.all { it == DataSource.MEMORY_CACHE }, "$size: $shown")
            }
            forgetEverything()
        }

    @Test
    fun `the buttons of the hero keep their height in a low window`() =
        listOf(Size(1024f, 600f), Size(960f, 540f), PhoneLandscape).forEach { size ->
            runApp(size) {
                waitForTag("hero-action")
                useTouch()
                listOf("hero-action", "hero-action-0", "hero-action-1").forEach { tag ->
                    val bounds = onNodeWithTag(tag).getUnclippedBoundsInRoot()
                    assertEquals(DodoDimens.components.buttonHeight, bounds.bottom - bounds.top, "$tag at $size")
                }
                val title = onNodeWithTag("hero-title-series/salt").getUnclippedBoundsInRoot()
                val room = if (size == PhoneLandscape) 0.dp else 24.dp
                assertTrue(title.top >= room, "the text starts too high at $size: ${title.top}")
            }
            forgetEverything()
        }

    @Test
    fun `a remote on a tablet switches to the stage and keeps the title`() =
        runApp(TabletLandscape) {
            waitForTag("hero-action")
            useTouch()
            onNodeWithTag("stage-touch-hero").performTouchInput { swipeLeft() }
            waitForIdle()
            useRemote()
            waitUntilFocused("hero-action")
            onNodeWithTag("stage-hero").assertExists()
            onNodeWithTag("hero-title-movie/kite").assertIsDisplayed()
        }

    private fun onTv(block: suspend SkikoComposeUiTest.() -> Unit) =
        runApp(Tv) {
            useRemote()
            waitUntilFocused("hero-action")
            block()
        }

    private fun SkikoComposeUiTest.press(key: Key) {
        pressKey(key)
        waitForIdle()
    }

    private fun SkikoComposeUiTest.focusDots() {
        repeat(2) { press(Key.DirectionRight) }
        onNodeWithTag("hero-dots").assertIsFocused()
    }

    /** Turns to the next title and takes it. */
    private fun SkikoComposeUiTest.nextTitle() {
        focusDots()
        press(Key.DirectionDown)
        press(Key.Enter)
        onNodeWithTag("hero-action").assertIsFocused()
    }

    /** Enter is the desktop's OK key. */
    private fun SkikoComposeUiTest.holdOk() {
        onAllNodes(isRoot())[0].performKeyInput { keyDown(Key.Enter) }
        mainClock.advanceTimeBy(1_000)
        waitForIdle()
        onAllNodes(isRoot())[0].performKeyInput { keyUp(Key.Enter) }
        waitForIdle()
    }

    private fun SkikoComposeUiTest.rest() {
        mainClock.advanceTimeBy(2_000)
        waitForIdle()
    }

    private fun SkikoComposeUiTest.assertGone(tag: String) = onNodeWithTag(tag).assertDoesNotExist()

    private companion object {
        val STAGE_HEIGHT = 156.dp
    }
}
