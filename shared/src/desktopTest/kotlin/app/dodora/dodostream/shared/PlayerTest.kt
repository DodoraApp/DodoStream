package app.dodora.dodostream.shared

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import app.dodora.dodostream.core.data.platform.ExternalPlayerResult
import app.dodora.dodostream.core.data.testing.AddonReply
import app.dodora.dodostream.core.data.testing.ScriptedAddon
import app.dodora.dodostream.core.data.testing.ScriptedAddons
import app.dodora.dodostream.core.model.DodoJson
import app.dodora.dodostream.core.model.Manifest
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.attempts.StreamFailure
import app.dodora.dodostream.core.model.chapters.ChapterMark
import app.dodora.dodostream.shared.feature.player.SimulatedStream
import kotlinx.serialization.json.jsonObject
import org.koin.core.context.GlobalContext
import java.text.DateFormat
import java.util.Date
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** From the page of a title to the picture and back. */
@OptIn(ExperimentalTestApi::class)
class PlayerTest : AppTest() {
    override val addons = ScriptedAddons(listOf(Cinema.addon(hasStreams = { false }), restless(), protectedAddon()) + StreamAddons.all())

    override suspend fun prepare() {
        val koin = GlobalContext.get()
        install(ProfileId(1), "cinema", "lantern", "harbor")
        Cinema.watch(ProfileId(1), koin.get(), koin.get(), NOW_MILLIS)
    }

    @Test
    fun `a chosen stream plays where the episode was left, and the next time without the list`() =
        onDetails {
            press("details-action")
            choose("Lantern\n1080p")
            waitUntilPlaying()
            val request = engines.last().opened.single()
            assertEquals("https://files.test/1080", request.url)
            assertTrue((request.positionMs ?: 0) > 0)
            val asked = requests.size
            engines.last().seekTo(1_800_000)
            waitForIdle()

            pressBack()
            waitUntilFocused("details-action")
            assertTrue(engines.last().isReleased)

            press("details-action")
            waitUntilPlaying()
            assertEquals(2, engines.size)
            val again = engines.last().opened.single()
            assertEquals("https://files.test/1080", again.url)
            assertTrue((again.positionMs ?: 0) >= 1_800_000)
            assertEquals(emptyList(), requests.drop(asked))
        }

    @Test
    fun `a chosen stream plays although its add-on names another address in every answer`() =
        onDetails {
            install(ProfileId(1), "restless")
            press("details-action")
            choose("Restless 1080p")
            waitUntilPlaying()
            assertEquals("https://files.test/answer-1", engines.last().opened.single().url)
            assertEquals(1, requests.count { "restless.test/stream/" in it })
        }

    @Test
    fun `continue watching plays at once, and back leads to its card`() =
        runApp(Tv) {
            waitForTag("hero-action")
            useRemote()
            waitUntilFocused("hero-action")
            // Nothing is remembered yet, so the first time the user chooses.
            openCard("home-continue-ferry")
            choose("Lantern\n1080p")
            waitUntilPlaying()
            pressBack()
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { engines.last().isReleased }

            openCard("home-continue-ferry")
            waitUntilPlaying()
            assertEquals(2, engines.size)
            pressBack()
            waitForTag("home-continue-ferry")
            onAllNodesWithTag("details").fetchSemanticsNodes().let { assertTrue(it.isEmpty()) }
        }

    @Test
    fun `another stream keeps the whole screen, and leaving gives it back`() =
        onDetails {
            press("details-action")
            choose("Lantern\n1080p")
            waitUntilPlaying()
            pressKey(Key.DirectionUp)
            press("player-streams")
            choose("Lantern\n720p")
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { engines.size == 2 }
            waitUntilPlaying()
            waitForIdle()
            assertTrue(window.isImmersive)
            assertTrue(window.staysOn)
            pressBack()
            waitUntilFocused("details-action")
            waitForIdle()
            assertFalse(window.isImmersive)
            assertFalse(window.staysOn)
        }

    @Test
    fun `a stream that fails is followed by the next one, and what failed is marked`() {
        videos["https://files.test/2160"] = SimulatedStream.Fails(StreamFailure.Refused)
        onDetails {
            press("details-action")
            choose("Lantern\n4K HDR")
            waitUntilPlaying()
            assertEquals(listOf("2160", "1080"), engines.last().opened.map { it.url.substringAfterLast('/') })
            pressKey(Key.DirectionUp)
            waitForTag("player-streams")
            press("player-streams")
            waitForTag("streams-list")
            pressBack()
            assertFalse(engines.last().isReleased)
            pressBack()
            pressBack()
            waitUntilFocused("details-action")
        }
    }

    @Test
    fun `a stream shorter than what was already watched is not the film`() {
        videos["https://files.test/2160"] = SimulatedStream.Plays(durationMs = 60_000)
        onDetails {
            press("details-action")
            choose("Lantern\n4K HDR")
            waitUntilPlaying()
            val (short, film) = engines.last().opened
            assertEquals("https://files.test/1080", film.url)
            assertTrue((short.positionMs ?: 0) > 60_000)
            assertEquals(short.positionMs, film.positionMs)
            pressBack()
            waitUntilFocused("details-action")
            press("details-action")
            waitUntilPlaying()
            // The episode is not watched, and its place is still known.
            val again = engines.last().opened.single()
            assertEquals("https://files.test/1080", again.url)
            assertTrue((again.positionMs ?: 0) >= (film.positionMs ?: 0))
        }
    }

    @Test
    fun `when nothing plays the list opens, over the page playback was started from`() {
        listOf("2160", "1080", "720", "direct").forEach {
            videos["https://files.test/$it"] = SimulatedStream.Fails(StreamFailure.Unreachable)
        }
        onDetails {
            press("details-action")
            choose("Lantern\n4K HDR")
            waitForText("Did not play")
            assertEquals(4, engines.single().opened.size)
            assertTrue(engines.single().isReleased)
            onAllNodesWithTag("player").fetchSemanticsNodes().let { assertTrue(it.isEmpty()) }
            pressBack()
            waitUntilFocused("details-action")
        }
    }

    @Test
    fun `a server that sends nothing is given up after twelve seconds`() {
        videos["https://files.test/2160"] = SimulatedStream.Silent
        onDetails {
            press("details-action")
            choose("Lantern\n4K HDR")
            waitUntilFocused("player-choose-stream")
            waitUntilPlaying()
            assertEquals(2, engines.last().opened.size)
        }
    }

    @Test
    fun `without a network there are no other streams to choose from`() =
        onDetails {
            press("details-action")
            choose("Lantern\n1080p")
            waitUntilPlaying()
            pressKey(Key.DirectionUp)
            waitForTag("player-streams")
            online.value = false
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { onAllNodesWithTag("player-streams").fetchSemanticsNodes().isEmpty() }
            online.value = true
            waitForTag("player-streams")
        }

    @Test
    fun `without a network no stream is blamed, and playback goes on by hand`() {
        onDetails {
            press("details-action")
            choose("Lantern\n1080p")
            waitUntilPlaying()
            online.value = false
            waitForIdle()
            assertTrue(engines.last().state.value.isMoving)
            engines.last().fail(StreamFailure.Unreachable)
            waitUntilFocused("player-try-again")
            assertEquals(1, engines.last().opened.size)
            online.value = true
            waitForIdle()
            press("player-try-again")
            waitUntilPlaying()
            assertEquals(listOf("1080", "1080"), engines.last().opened.map { it.url.substringAfterLast('/') })
        }
    }

    @Test
    fun `the remote shows the controls before it pauses, looks for a place and hides the controls`() =
        onDetails {
            press("details-action")
            choose("Lantern\n1080p")
            waitUntilPlaying()
            waitUntilFocused("player-picture")
            val engine = engines.last()

            pressKey(Key.Enter)
            waitUntilFocused("player-play")
            assertTrue(engine.state.value.wantsToPlay)
            pressKey(Key.Enter)
            waitForIdle()
            assertFalse(engine.state.value.wantsToPlay)
            pressKey(Key.Enter)
            waitForIdle()
            assertTrue(engine.state.value.wantsToPlay)
            pressBack()
            waitUntilFocused("player-picture")
            assertFalse(engine.isReleased)

            engine.pause()
            engine.seekTo(20_000)
            pressKey(Key.DirectionRight)
            pressKey(Key.DirectionRight)
            waitUntilFocused("player-bar")
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { engine.clock.value.positionMs == 40_000L }
        }

    @Test
    fun `the corner shows the time of the device, even if its date is wrong`() {
        val shown = NOW_MILLIS - 40 * 60 * 60 * 1_000L
        shownAt = shown
        onDetails {
            press("details-action")
            choose("Lantern\n1080p")
            waitUntilPlaying()
            waitUntilFocused("player-picture")
            pressKey(Key.Enter)
            waitUntilFocused("player-play")
            val expected = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(shown)).replace('\u202F', ' ')
            onNodeWithTag("player-time", useUnmergedTree = true).assertTextEquals(expected)
        }
    }

    @Test
    fun `the next episode is offered near the end and follows by itself with a sibling stream`() =
        onDetails {
            press("details-action")
            choose("Lantern\n1080p")
            waitUntilPlaying()
            val engine = engines.single()
            val asked = requests.size
            engine.pause()
            engine.seekTo(7_100_000)
            waitForIdle()
            onAllNodesWithTag("player-next-up").fetchSemanticsNodes().let { assertTrue(it.isEmpty()) }
            assertEquals(emptyList(), requests.drop(asked))

            engine.seekTo(7_180_000)
            waitUntilFocused("player-next-now")
            waitForText("20 s")
            waitForText("S2 E5 · Static")
            // Asked ahead, once for each add-on with streams.
            waitForIdle()
            val ahead = requests.drop(asked)
            assertEquals(3, ahead.size, "cinema, lantern and harbor")
            assertTrue(ahead.all { "/stream/" in it })

            engine.play()
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { engine.opened.size == 2 }
            waitUntilPlaying()
            assertEquals(1, engines.size)
            assertEquals("https://files.test/1080", engine.opened.last().url)
            assertEquals(0, engine.opened.last().positionMs ?: 0)
            assertEquals(ahead, requests.drop(asked))
            assertTrue(window.isImmersive)
            pressBack()
            waitUntilFocused("details-action")
        }

    @Test
    fun `who stays sees the end, and back takes the offer away without leaving`() =
        onDetails {
            press("details-action")
            choose("Lantern\n1080p")
            waitUntilPlaying()
            val engine = engines.single()
            engine.pause()
            engine.seekTo(7_180_000)
            waitUntilFocused("player-next-now")
            pressBack()
            waitUntilFocused("player-picture")
            assertFalse(engine.isReleased)
            engine.play()
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { engine.isReleased }
            assertEquals(1, engine.opened.size)
            waitUntilFocused("details-action")
        }

    @Test
    fun `the next episode can start at any time, and the one before keeps its place`() =
        onDetails {
            press("details-action")
            choose("Lantern\n1080p")
            waitUntilPlaying()
            val engine = engines.single()
            engine.seekTo(3_000_000)
            pressKey(Key.DirectionUp)
            waitForTag("player-next")
            press("player-next")
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { engine.opened.size == 2 }
            waitUntilPlaying()
            pressKey(Key.DirectionUp)
            press("player-streams")
            // The list belongs to the new episode.
            choose("Lantern\n720p")
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { engines.size == 2 }
            waitUntilPlaying()
            pressBack()
            waitUntilFocused("details-action")
        }

    @Test
    fun `an intro is skipped with one press, and the credits lead to the next episode`() {
        videos["https://files.test/1080"] = SimulatedStream.Plays(chapters = chapters("Intro" to 0, "Part A" to 90, "Credits" to 7_000))
        onDetails {
            press("details-action")
            choose("Lantern\n1080p")
            waitUntilPlaying()
            val engine = engines.single()
            engine.pause()
            engine.seekTo(10_000)
            waitUntilFocused("player-skip")
            pressKey(Key.Enter)
            waitForIdle()
            assertEquals(90_000, engine.clock.value.positionMs)
            assertFalse(engine.state.value.wantsToPlay)
            waitUntilFocused("player-picture")

            engine.seekTo(7_000_000)
            waitUntilFocused("player-next-now")
            waitForText("15 s")
            engine.play()
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { engine.opened.size == 2 }
            waitUntilPlaying()
        }
    }

    @Test
    fun `skipping is offered for a while and then only with the controls`() {
        videos["https://files.test/1080"] = SimulatedStream.Plays(chapters = chapters("Intro" to 0, "Part A" to 90))
        onDetails {
            press("details-action")
            choose("Lantern\n1080p")
            waitUntilPlaying()
            engines.single().pause()
            engines.single().seekTo(10_000)
            waitUntilFocused("player-skip")
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { onAllNodesWithTag("player-skip").fetchSemanticsNodes().isEmpty() }
            waitUntilFocused("player-picture")
            pressKey(Key.DirectionUp)
            waitForTag("player-skip")
            pressKey(Key.DirectionUp)
            waitUntilFocused("player-bar")
            pressKey(Key.DirectionUp)
            waitUntilFocused("player-skip")
        }
    }

    @Test
    fun `the statistics stay until the button is pressed again`() =
        onDetails {
            press("details-action")
            choose("Lantern\n1080p")
            waitUntilPlaying()
            pressKey(Key.DirectionUp)
            chooseMore("Statistics")
            waitForText("12.3 s · 58 / 64 MB · 86.4 Mbit/s")
            pressBack()
            waitUntilFocused("player-picture")
            waitForTag("player-statistics-values")
            pressKey(Key.DirectionUp)
            chooseMore("Statistics")
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { onAllNodesWithTag("player-statistics-values").fetchSemanticsNodes().isEmpty() }
        }

    @Test
    fun `another episode plays in the same player, and the one before keeps its place`() =
        onDetails {
            press("details-action")
            choose("Lantern\n1080p")
            waitUntilPlaying()
            val engine = engines.single()
            engine.seekTo(3_000_000)
            openEpisodes()
            waitUntilFocused("episodes-s2e4")
            waitForText("Playing")
            val asked = requests.size
            press("episodes-s2e3")
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { engine.opened.size == 2 }
            waitUntilPlaying()
            assertEquals(1, engines.size)
            assertEquals("https://files.test/1080", engine.opened.last().url)
            // Once for each add-on with streams, as for the next episode.
            assertEquals(3, requests.drop(asked).count { "/stream/" in it })

            openEpisodes()
            waitUntilFocused("episodes-s2e3")
            press("episodes-s2e4")
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { engine.opened.size == 3 }
            waitUntilPlaying()
            assertTrue((engine.opened.last().positionMs ?: 0) >= 3_000_000)
            pressBack()
            waitUntilFocused("details-action")
        }

    @Test
    fun `the panel leads to another season, and the episode that plays just goes on`() =
        onDetails {
            press("details-action")
            choose("Lantern\n1080p")
            waitUntilPlaying()
            val engine = engines.single()
            openEpisodes()
            click("Season 1")
            waitForTag("episodes-s1e1")
            onAllNodesWithTag("episodes-s2e4").fetchSemanticsNodes().let { assertTrue(it.isEmpty()) }
            click("Season 2")
            waitForTag("episodes-s2e4")
            press("episodes-s2e4")
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { onAllNodesWithTag("episodes").fetchSemanticsNodes().isEmpty() }
            assertEquals(1, engine.opened.size)

            openEpisodes()
            click("Season 1")
            waitForTag("episodes-s1e1")
            press("episodes-s1e1")
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { engine.opened.size == 2 }
            waitUntilPlaying()
            openEpisodes()
            waitUntilFocused("episodes-s1e1")
        }

    @Test
    fun `the end of the last episode closes the player also behind an open panel`() =
        onDetails {
            press("details-action")
            choose("Lantern\n1080p")
            waitUntilPlaying()
            openEpisodes()
            press("episodes-s2e6")
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { engines.single().opened.size == 2 }
            waitUntilPlaying()
            openEpisodes()
            engines.single().seekTo(7_199_000)
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { engines.single().isReleased }
            waitUntilFocused("details-action")
        }

    @Test
    fun `a picture that fills the screen does so in every episode, and can be made whole again`() =
        runApp(Phone) {
            waitForTag("hero-action")
            useTouch()
            openCard("hero-action-1")
            waitForTag("details-action")
            press("details-action")
            choose("Lantern\n1080p")
            waitUntilPlaying()

            fun pictureHeight() = onNodeWithTag("simulated-picture").fetchSemanticsNode().size.height

            val screen = Phone.height.toInt()
            assertTrue(pictureHeight() < screen / 2)
            showControls()
            chooseMore("Fill screen")
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { pictureHeight() == screen }
            press("player-next")
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { engines.last().opened.size == 2 }
            waitUntilPlaying()
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { pictureHeight() == screen }
            showControls()
            chooseMore("Show whole picture")
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { pictureHeight() < screen / 2 }
            pressBack()
            pressBack()
            waitForTag("details-action")
            press("details-action")
            waitUntilPlaying()
            assertTrue(pictureHeight() < screen / 2)
        }

    @Test
    fun `an arrow leaves the player for fingers`() =
        runApp(Phone) {
            waitForTag("hero-action")
            useTouch()
            openCard("hero-action-1")
            waitForTag("details-action")
            press("details-action")
            choose("Lantern\n1080p")
            waitUntilPlaying()
            showControls()
            press("player-close")
            waitForTag("details-action")
            assertTrue(engines.single().isReleased)
        }

    @Test
    fun `the remote reaches the arrow above the bar, which never has the focus by itself`() {
        videos["https://files.test/1080"] = SimulatedStream.Plays(pictureAfterMs = 3_000)
        onDetails {
            press("details-action")
            choose("Lantern\n1080p")
            waitForTag("player-close")
            waitUntilFocused("player-choose-stream")
            waitUntilPlaying()
            waitUntilFocused("player-picture")
            // Nothing leaves while somebody looks for the arrow.
            engines.single().pause()
            pressKey(Key.DirectionUp)
            waitUntilFocused("player-play")
            pressKey(Key.DirectionUp)
            waitUntilFocused("player-bar")
            pressKey(Key.DirectionUp)
            waitUntilFocused("player-close")
            pressKey(Key.DirectionDown)
            waitUntilFocused("player-bar")
            pressKey(Key.DirectionUp)
            waitUntilFocused("player-close")
            pressKey(Key.Enter)
            waitUntilFocused("details-action")
            assertTrue(engines.single().isReleased)
        }
    }

    @Test
    fun `opening in an external player returns to the stream list and saves the returned position`() =
        onDetails {
            window.externalResult = ExternalPlayerResult.Position(284_000L)
            press("details-action")
            choose("Lantern\n1080p")
            waitUntilPlaying()
            engines.last().seekTo(123_000)
            waitForIdle()
            pressKey(Key.DirectionUp)
            chooseMore("Open in external player")
            waitForTag("streams-list")
            assertTrue(engines.last().isReleased)
            val call = window.externalCalls.single()
            assertEquals("https://files.test/1080", call.url)
            assertTrue(call.title.contains("S2 E4"))
            assertTrue(requireNotNull(call.positionMs) >= 123_000L)
            assertTrue(call.pendingKey.isNotEmpty())

            pressBack()
            waitUntilFocused("details-action")
            press("details-action")
            waitUntilPlaying()
            assertEquals(284_000L, engines.last().opened.single().positionMs)
        }

    @Test
    fun `when an external player reports completion without a position, the video is marked as watched`() =
        onDetails {
            window.externalResult = ExternalPlayerResult.Completed
            press("details-action")
            choose("Lantern\n1080p")
            waitUntilPlaying()
            engines.last().seekTo(123_000)
            waitForIdle()
            pressKey(Key.DirectionUp)
            chooseMore("Open in external player")
            waitForTag("streams-list")
            pressBack()
            waitUntilFocused("details-action")
            waitForText("Play S2 E5")
        }

    @Test
    fun `when an external player returns no position, the handoff position stays`() =
        onDetails {
            window.externalResult = ExternalPlayerResult.None
            press("details-action")
            choose("Lantern\n1080p")
            waitUntilPlaying()
            engines.last().seekTo(123_000)
            waitForIdle()
            pressKey(Key.DirectionUp)
            chooseMore("Open in external player")
            waitForTag("streams-list")
            pressBack()
            waitUntilFocused("details-action")
            press("details-action")
            waitUntilPlaying()
            assertTrue((engines.last().opened.single().positionMs ?: 0L) >= 123_000L)
        }

    @Test
    fun `when no external player is installed, playback stays open and a message explains why`() =
        onDetails {
            window.hasExternalPlayer = false
            press("details-action")
            choose("Lantern\n1080p")
            waitUntilPlaying()
            pressKey(Key.DirectionUp)
            chooseMore("Open in external player")
            waitForText("No external player found.")
            assertFalse(engines.last().isReleased)
            waitForTag("player")
        }

    @Test
    fun `a stream with custom request headers does not offer opening in an external player`() =
        onDetails {
            install(ProfileId(1), "protected")
            press("details-action")
            choose("Protected 1080p")
            waitUntilPlaying()
            pressKey(Key.DirectionUp)
            waitForTag("player-more")
            onNode(hasClickAction() and hasAnyAncestor(hasTestTag("player-more"))).performSemanticsAction(SemanticsActions.OnClick)
            waitForText("Statistics")
            assertTrue(onAllNodesWithText("Open in external player").fetchSemanticsNodes().isEmpty())
        }

    @Test
    fun `opening a live stream in an external player passes no position`() =
        onDetails {
            videos["https://files.test/1080"] = SimulatedStream.Plays(isLive = true, windowMs = 600_000L)
            press("details-action")
            choose("Lantern\n1080p")
            waitUntilPlaying()
            pressKey(Key.DirectionUp)
            chooseMore("Open in external player")
            waitForTag("streams-list")
            val call = window.externalCalls.single()
            assertEquals("https://files.test/1080", call.url)
            assertNull(call.positionMs)
        }

    @Test
    fun `a video that plays is offered to the small window, and leaving the player takes it back`() =
        onDetails {
            press("details-action")
            choose("Lantern\n1080p")
            waitUntilPlaying()
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { window.smallWindow.offered?.entersByItself == true }
            val video = checkNotNull(window.smallWindow.offered)
            assertTrue(video.isPlaying)
            assertEquals("Pause", video.toggleLabel)
            assertTrue(video.right > video.left && video.bottom > video.top)

            runOnUiThread { video.onTogglePlay() }
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { window.smallWindow.offered?.isPlaying == false }
            assertFalse(engines.last().state.value.wantsToPlay)
            assertEquals("Play", window.smallWindow.offered?.toggleLabel)
            assertFalse(checkNotNull(window.smallWindow.offered).entersByItself)

            engines.last().play()
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { window.smallWindow.offered?.entersByItself == true }
            openEpisodes()
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { window.smallWindow.offered?.entersByItself == false }
            pressBack()
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { window.smallWindow.offered?.entersByItself == true }
            pressBack()
            pressBack()
            waitUntilFocused("details-action")
            waitForIdle()
            assertEquals(null, window.smallWindow.offered)
        }

    @Test
    fun `the menu makes the window small, also while paused`() {
        window.smallWindow.available = true
        onDetails {
            press("details-action")
            choose("Lantern\n1080p")
            waitUntilPlaying()
            engines.last().pause()
            pressKey(Key.DirectionUp)
            chooseMore("Picture-in-picture")
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { window.smallWindow.isActive.value }
        }
    }

    @Test
    fun `the menu has no small window where there is none`() =
        onDetails {
            press("details-action")
            choose("Lantern\n1080p")
            waitUntilPlaying()
            pressKey(Key.DirectionUp)
            waitForTag("player-more")
            onNode(hasClickAction() and hasAnyAncestor(hasTestTag("player-more"))).performSemanticsAction(SemanticsActions.OnClick)
            waitForText("Statistics")
            onAllNodes(hasText("Picture-in-picture")).fetchSemanticsNodes().let { assertTrue(it.isEmpty()) }
        }

    @Test
    fun `the small window shows the picture alone, and the next episode still follows`() =
        onDetails {
            press("details-action")
            choose("Lantern\n1080p")
            waitUntilPlaying()
            val engine = engines.single()
            pressKey(Key.DirectionUp)
            waitUntilFocused("player-play")
            window.smallWindow.enter()
            waitForIdle()
            // The layer that takes keys and taps is gone with the controls, hidden or not.
            onAllNodesWithTag("player-picture").fetchSemanticsNodes().let { assertTrue(it.isEmpty()) }
            onNodeWithTag("simulated-picture").assertExists()

            val asked = requests.size
            engine.pause()
            engine.seekTo(7_180_000)
            // The offer is due once the streams of the next episode are asked for.
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { requests.size >= asked + 3 }
            waitForIdle()
            onAllNodesWithTag("player-next-up").fetchSemanticsNodes().let { assertTrue(it.isEmpty()) }
            engine.play()
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { engine.opened.size == 2 }
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { engine.state.value.isMoving }
            waitForIdle()
            onAllNodesWithTag("player-opening").fetchSemanticsNodes().let { assertTrue(it.isEmpty()) }
            assertTrue(window.smallWindow.isActive.value)

            // Back at full size, the controls are not open.
            window.smallWindow.isActive.value = false
            waitUntilFocused("player-picture")
        }

    @Test
    fun `the end of the last episode closes the small window and the player`() =
        onDetails {
            press("details-action")
            choose("Lantern\n1080p")
            waitUntilPlaying()
            openEpisodes()
            press("episodes-s2e6")
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { engines.single().opened.size == 2 }
            waitUntilPlaying()
            window.smallWindow.closesAtOnce = false
            window.smallWindow.enter()
            waitForIdle()
            engines.single().seekTo(7_199_000)
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { window.smallWindow.closed > 0 }
            waitForIdle()
            // No page of the app is laid out in the small window, however long it takes to close.
            onAllNodesWithTag("details").fetchSemanticsNodes().let { assertTrue(it.isEmpty()) }

            window.smallWindow.isActive.value = false
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { engines.single().isReleased }
            waitUntilFocused("details-action")
            assertEquals(1, window.smallWindow.closed)
        }

    @Test
    fun `a finger sets the volume on the right and the brightness on the left, and the bar is on the other side`() =
        onPhonePlayer {
            showControls()
            movePicture(x = 0.75f, from = 0.6f, to = 0.4f)
            assertTrue(checkNotNull(window.volume) > 0.6f)
            assertNull(window.brightness)
            assertTrue(centerOf("player-level-volume") < Phone.width / 2)
            // They would lie behind the bar.
            onNodeWithTag("player-more").assertDoesNotExist()

            val volume = window.volume
            movePicture(x = 0.25f, from = 0.4f, to = 0.6f)
            assertTrue(checkNotNull(window.brightness) < 0.4f)
            assertEquals(volume, window.volume)
            assertTrue(centerOf("player-level-brightness") > Phone.width / 2)

            waitUntil(timeoutMillis = PATIENCE_MILLIS) { onAllNodesWithTag("player-level-brightness").fetchSemanticsNodes().isEmpty() }
            showControls()
            press("player-close")
            waitForTag("details-action")
            waitForIdle()
            assertNull(window.brightness)
        }

    @Test
    fun `a finger does not go beyond the ends, and sets nothing from the edge or where the volume is fixed`() =
        onPhonePlayer {
            movePicture(x = 0.75f, from = 0.1f, to = 0.9f)
            assertEquals(0f, window.volume)
            onNodeWithTag("player-level-value", useUnmergedTree = true).assertTextEquals("0")
            movePicture(x = 0.75f, from = 0.9f, to = 0.1f)
            assertEquals(1f, window.volume)
            movePicture(x = 0.75f, from = 0.01f, to = 0.5f)
            assertEquals(1f, window.volume)
            window.volume = null
            movePicture(x = 0.75f, from = 0.4f, to = 0.6f)
            assertNull(window.volume)
        }

    @Test
    fun `a swipe to the side sets nothing and is no tap`() =
        onPhonePlayer {
            showControls()
            val volume = window.volume
            onNodeWithTag("player").performTouchInput {
                swipe(Offset(width * 0.9f, height * 0.4f), Offset(width * 0.2f, height * 0.44f))
            }
            waitForIdle()
            assertEquals(volume, window.volume)
            assertNull(window.brightness)
            onNodeWithTag("player-bar").assertExists()
        }

    private fun onPhonePlayer(test: SkikoComposeUiTest.() -> Unit) =
        runApp(Phone) {
            waitForTag("hero-action")
            useTouch()
            openCard("hero-action-1")
            waitForTag("details-action")
            press("details-action")
            choose("Lantern\n1080p")
            waitUntilPlaying()
            test()
        }

    /** Along the height of the picture, all as parts of it. */
    private fun SkikoComposeUiTest.movePicture(
        x: Float,
        from: Float,
        to: Float,
    ) {
        onNodeWithTag("player").performTouchInput { swipe(Offset(width * x, height * from), Offset(width * x, height * to)) }
        waitForIdle()
    }

    private fun SkikoComposeUiTest.centerOf(tag: String) = onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot.center.x

    /** Its answers are stale at once, and each one has an address of its own, like a link with a token. */
    private fun restless(): ScriptedAddon {
        val manifest = StreamAddons.addon("restless") { emptyList() }.manifest
        return ScriptedAddon("restless", DodoJson.encodeToJsonElement(Manifest.serializer(), manifest).jsonObject) { call ->
            val stream = """{"name":"Restless 1080p","url":"https://files.test/answer-${call.count}"}"""
            AddonReply.Json("""{"cacheMaxAge":0,"streams":[$stream]}""")
        }
    }

    /** Offers a stream that requires custom request headers. */
    private fun protectedAddon(): ScriptedAddon {
        val manifest = StreamAddons.addon("protected") { emptyList() }.manifest
        return ScriptedAddon("protected", DodoJson.encodeToJsonElement(Manifest.serializer(), manifest).jsonObject) {
            val stream =
                """{"name":"Protected 1080p","url":"https://files.test/protected","behaviorHints":{"proxyHeaders":{"request":{"Authorization":"Bearer test"}}}}"""
            AddonReply.Json("""{"streams":[$stream]}""")
        }
    }

    private fun SkikoComposeUiTest.showControls() {
        onNodeWithTag("player-picture").performTouchInput { click(center) }
        waitForTag("player-more")
    }

    private fun chapters(vararg chapters: Pair<String, Int>) =
        chapters.map { (title, second) -> ChapterMark(second * 1_000L, title = title) }

    private fun SkikoComposeUiTest.openEpisodes() {
        waitUntilFocused("player-picture")
        pressKey(Key.DirectionUp)
        waitForTag("player-episodes")
        press("player-episodes")
        waitForTag("episodes-list")
    }

    /** Waits for [text] in the list and presses it. */
    private fun SkikoComposeUiTest.choose(text: String) {
        waitForTag("streams-list")
        waitUntil(timeoutMillis = PATIENCE_MILLIS) {
            try {
                onNodeWithTag("streams-list").performScrollToNode(hasText(text))
                true
            } catch (_: AssertionError) {
                false
            }
        }
        click(text)
    }

    private fun onDetails(block: suspend SkikoComposeUiTest.() -> Unit) =
        runApp(Tv) {
            waitForTag("hero-action")
            useRemote()
            waitUntilFocused("hero-action")
            openCard("hero-details")
            waitForText("Resume S2 E4 · 18 min left")
            waitUntilFocused("details-action")
            block()
        }
}
