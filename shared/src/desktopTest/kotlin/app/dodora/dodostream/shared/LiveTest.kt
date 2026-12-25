package app.dodora.dodostream.shared

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import app.dodora.dodostream.core.data.testing.ScriptedAddons
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.attempts.StreamFailure
import app.dodora.dodostream.shared.feature.player.PlayerClock
import app.dodora.dodostream.shared.feature.player.SimulatedStream
import app.dodora.dodostream.shared.title.ShownTitle
import java.sql.DriverManager
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Watching a channel, with the remote and with a finger. */
@OptIn(ExperimentalTestApi::class)
class LiveTest : AppTest() {
    override val addons = ScriptedAddons(listOf(LiveAddon.addon()))

    override suspend fun prepare() = install(ProfileId(1), "air")

    @Test
    fun `going back in the window offers the way back to live`() {
        videos[LiveAddon.FIRST] = SimulatedStream.Plays(isLive = true, windowMs = WINDOW)
        onChannel {
            pressKey(Key.DirectionLeft)
            waitUntilFocused("player-bar")
            waitForTag("player-skip")
            assertTrue(clock.behindMs in 9_000..11_000, "${clock.behindMs}")
            press("player-skip")
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { clock.behindMs == 0L }
            waitUntilFocused("player-play")
            waitForNo("player-skip")
            assertNothingSaved()
        }
    }

    @Test
    fun `a pause falls behind, and play goes on from there`() {
        videos[LiveAddon.FIRST] = SimulatedStream.Plays(isLive = true, windowMs = WINDOW)
        onChannel {
            pauseWithRemote()
            mainClock.advanceTimeBy(30_000)
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { clock.behindMs >= 20_000 }
            // OK still goes on instead of jumping.
            waitUntilFocused("player-play")
            pressKey(Key.Enter)
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { engine.state.value.isMoving }
            assertTrue(clock.behindMs >= 20_000)
            assertEquals(1, engine.opened.size)
        }
    }

    /** The first press shows the controls. */
    private fun ComposeUiTest.pauseWithRemote() {
        pressKey(Key.Enter)
        waitUntilFocused("player-play")
        pressKey(Key.Enter)
    }

    @Test
    fun `without a window play joins what is on now`() {
        videos[LiveAddon.FIRST] = SimulatedStream.Plays(isLive = true)
        onChannel {
            pauseWithRemote()
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { !engine.state.value.wantsToPlay }
            waitForTag("player-live")
            waitForNo("player-bar")
            waitForNo("player-skip")
            pressKey(Key.Enter)
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { engine.opened.size == 2 && engine.state.value.isMoving }
            assertEquals(listOf(LiveAddon.FIRST, LiveAddon.FIRST), engine.opened.map { it.url })
            assertNothingSaved()
        }
    }

    @Test
    fun `a line that breaks is joined again and only then followed by the next`() {
        videos[LiveAddon.FIRST] = SimulatedStream.Plays(isLive = true, windowMs = WINDOW)
        videos[LiveAddon.SECOND] = SimulatedStream.Plays(isLive = true, windowMs = WINDOW)
        onChannel {
            engine.seekTo(100_000)
            engine.fail(StreamFailure.Unreachable)
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { engine.opened.size == 2 && engine.state.value.isMoving }
            assertEquals(0L, clock.behindMs)
            videos[LiveAddon.FIRST] = SimulatedStream.Fails(StreamFailure.Unreachable)
            engine.fail(StreamFailure.Unreachable)
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { engine.opened.last().url == LiveAddon.SECOND && engine.state.value.isMoving }
            assertTrue(engine.opened.all { it.positionMs == null })
            assertNothingSaved()
        }
    }

    @Test
    fun `a stream that says nothing about itself is live when a channel sends it`() {
        videos[LiveAddon.FIRST] = SimulatedStream.Plays(durationMs = null)
        onChannel {
            pressKey(Key.DirectionUp)
            waitForTag("player-live")
            waitForNo("player-bar")
            assertNothingSaved()
        }
    }

    @Test
    fun `a film among the channels has its bar, but no place is remembered`() {
        onChannel {
            engine.seekTo(3_000_000)
            pressKey(Key.DirectionUp)
            waitForTag("player-bar")
            waitForNo("player-live")
            pressBack()
            pressBack()
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { engine.isReleased }
            assertNothingSaved(visits = 0)
        }
    }

    @Test
    fun `a channel offers no download`() =
        listOf(Phone, TabletPortrait, TabletLandscape).forEach { size ->
            runApp(size) {
                waitForTag("hero-action")
                useTouch()
                openPage(LiveAddon.CARD)
                waitForText("Watch live")
                onNodeWithTag("details-my-list").assertExists()
                onNodeWithTag("details-download").assertDoesNotExist()
            }
            forgetEverything()
        }

    @Test
    fun `a channel that is a recording offers play instead of live`() =
        runApp(Tv) {
            waitForTag("hero-action")
            useRemote()
            openPage(LiveAddon.RECORDING_CARD)
            waitForText("Play")
            onNodeWithText("Watch live").assertDoesNotExist()
        }

    @Test
    fun `live counts by the type and by the word of the add-on`() {
        fun offers(
            type: String,
            isLive: Boolean?,
        ) = ShownTitle(type = type, id = "x", name = "X", isLive = isLive).isDownloadable
        assertTrue(offers("movie", null))
        assertTrue(offers("series", false))
        assertFalse(offers("movie", true))
        assertFalse(offers("series", true))
        listOf("tv", "channel").forEach { type -> listOf(null, true, false).forEach { assertFalse(offers(type, it)) } }
    }

    @Test
    fun `a finger looks back and returns`() {
        videos[LiveAddon.FIRST] = SimulatedStream.Plays(isLive = true, windowMs = WINDOW)
        onChannel(Phone) {
            onNodeWithTag("player-picture").performTouchInput { click(center) }
            waitForTag("player-bar")
            onNodeWithTag("player-bar").performTouchInput { click(center) }
            waitForTag("player-skip")
            assertTrue(clock.behindMs > WINDOW / 3)
            onNodeWithTag("player-skip").performTouchInput { click() }
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { clock.behindMs == 0L }
            waitForNo("player-skip")
        }
    }

    @Test
    fun `a channel at the live edge and behind it`() {
        stoppedAt = NOW_MILLIS
        listOf("tv" to Tv, "tablet" to TabletLandscape, "phone" to Phone).forEach { (name, size) ->
            videos[LiveAddon.FIRST] = SimulatedStream.Plays(isLive = true)
            onChannel(size, density = 2f) {
                showControls(size)
                assertScreenshot("$name/player-live")
            }
            forgetEverything()
            videos[LiveAddon.FIRST] = SimulatedStream.Plays(isLive = true, windowMs = WINDOW)
            onChannel(size, density = 2f) {
                engine.pause()
                showControls(size)
                // Paused, it falls further behind all the time.
                engine.stopClock(PlayerClock(positionMs = 250_000, liveEdgeMs = WINDOW))
                waitForIdle()
                waitForTag("player-skip")
                assertScreenshot("$name/player-live-behind")
            }
            forgetEverything()
        }
    }

    private fun SkikoComposeUiTest.showControls(size: Size) {
        if (size != Phone) {
            pressKey(Key.DirectionUp)
        } else {
            onNodeWithTag("player-picture").performTouchInput { click(center) }
        }
        waitForTag("player-live")
        mainClock.advanceTimeBy(2_000)
        waitForIdle()
    }

    private val engine get() = engines.last()
    private val clock get() = engine.clock.value

    private fun SkikoComposeUiTest.waitForNo(tag: String) =
        waitUntil(timeoutMillis = PATIENCE_MILLIS) { onAllNodesWithTag(tag).fetchSemanticsNodes().isEmpty() }

    /** Only the visit of the channel and the choice of its stream. */
    private fun SkikoComposeUiTest.assertNothingSaved(visits: Int = 1) {
        waitUntil(timeoutMillis = PATIENCE_MILLIS) { rows("stream_choice") == 1 }
        assertEquals(listOf(0, 0, visits), listOf("position", "play", "channel_visit").map(::rows))
    }

    private fun rows(table: String): Int =
        DriverManager.getConnection("jdbc:sqlite:${directory / "user.db"}").use { connection ->
            connection.createStatement().executeQuery("SELECT count(*) FROM $table").use { it.getInt(1) }
        }

    private fun onChannel(
        size: Size = Tv,
        density: Float = 1f,
        block: suspend SkikoComposeUiTest.() -> Unit,
    ) = runApp(size, density = density) {
        waitForTag("hero-action")
        if (size != Phone) useRemote() else useTouch()
        openPage(LiveAddon.CARD)
        waitForText("Watch live")
        press("details-action")
        waitForText("Main line")
        click("Main line")
        waitUntil(timeoutMillis = PATIENCE_MILLIS) {
            engines
                .lastOrNull()
                ?.state
                ?.value
                ?.isMoving == true
        }
        waitForTag("player-picture")
        block()
    }

    private companion object {
        const val WINDOW = 600_000L
    }
}
