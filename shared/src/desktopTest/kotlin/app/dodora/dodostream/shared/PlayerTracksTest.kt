package app.dodora.dodostream.shared

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import app.dodora.dodostream.core.data.library.TitleRepository
import app.dodora.dodostream.core.data.profile.ProfileStore
import app.dodora.dodostream.core.data.settings.SettingsStore
import app.dodora.dodostream.core.data.streams.StreamStore
import app.dodora.dodostream.core.data.testing.ScriptedAddons
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.library.TitleAnswer
import app.dodora.dodostream.core.model.library.TitleFields
import app.dodora.dodostream.core.model.library.TitleKind
import app.dodora.dodostream.core.model.library.TitleSource
import app.dodora.dodostream.core.model.settings.PlaybackSettings
import app.dodora.dodostream.core.model.streams.StreamFilter
import app.dodora.dodostream.core.model.streams.StreamSort
import app.dodora.dodostream.shared.feature.player.SimulatedStream
import app.dodora.dodostream.shared.feature.tracks.TracksCast
import org.koin.core.context.GlobalContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Sound and subtitles while a film plays: what starts by itself, and what somebody chooses. */
@OptIn(ExperimentalTestApi::class)
class PlayerTracksTest : AppTest() {
    override val addons = ScriptedAddons(listOf(Cinema.addon(hasStreams = { false }), StreamAddons.lantern(), StreamAddons.chorus()))
    private var settings = PlaybackSettings(startsFirstStream = false, audioLanguages = listOf("de"), subtitleLanguages = listOf("de"))

    private var sort = StreamSort.AsSent

    private val askedForSubtitles get() = requests.filter { "chorus.test/subtitles" in it }

    override suspend fun prepare() {
        val koin = GlobalContext.get()
        install(ProfileId(1), "cinema", "lantern", "chorus")
        Cinema.watch(ProfileId(1), koin.get(), koin.get(), NOW_MILLIS)
        // Settings belong to the active profile, which the app has not loaded yet.
        koin.get<ProfileStore>().load()
        koin.get<SettingsStore>().changePlayback { settings }
        val series = TitleAnswer(TitleKind.Series, "series", "salt", fields = TitleFields(name = "Salt & Static"))
        val title = koin.get<TitleRepository>().ensure(ProfileId(1), TitleSource.Hint(series))
        koin.get<StreamStore>().setFilter(title, StreamFilter(sort = sort))
    }

    private fun film(
        sound: Boolean = true,
        text: Boolean = true,
    ) = SimulatedStream.Plays(
        audio = if (sound) TracksCast.sound else TracksCast.sound.take(1),
        subtitles = if (text) TracksCast.inFile else emptyList(),
    )

    @Test
    fun `the film speaks the wanted language, with nothing but its foreign parts to read`() {
        videos[STREAM] = film()
        onFilm {
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { audioKey == "de" }
            assertEquals(listOf("de", "de"), listOf(engines.last().opened.single().audioLanguages.first(), audioKey))
            waitForText("Line in de")
            assertEquals(emptyList(), askedForSubtitles)
        }
    }

    @Test
    fun `without the wanted sound the add-on has the text, and a file that is gone is skipped`() {
        videos[STREAM] = film(sound = false, text = false)
        onFilm {
            waitForText("Das Meer war ruhig in dieser Nacht.")
            assertEquals(1, askedForSubtitles.size)
            assertEquals(listOf("gone.srt", "de.srt"), requests.filter { it.endsWith(".srt") }.map { it.substringAfterLast('/') })
        }
    }

    @Test
    fun `who wants no subtitles gets none, and no add-on is asked`() {
        settings = settings.copy(subtitleLanguages = null)
        videos[STREAM] = film(sound = false, text = false)
        onFilm {
            waitForIdle()
            assertEquals(emptyList(), askedForSubtitles)
        }
    }

    @Test
    fun `a choice shows at once and stays with the series`() {
        videos[STREAM] = film()
        onFilm {
            openTracks("audio")
            pressRow("tracks-audio-en")
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { audioKey == "en" }
            pressBack()
            openTracks()
            pressRow("tracks-off")
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { onAllNodesWithText("Line in de").fetchSemanticsNodes().isEmpty() }
            pressBack()
            pressBack()
            pressBack()
            waitUntilFocused("details-action")

            press("details-action")
            waitUntilPlaying()
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { audioKey == "en" }
            waitForIdle()
            assertTrue(onAllNodesWithText("Line in de").fetchSemanticsNodes().isEmpty())
        }
    }

    @Test
    fun `the panel shows what the add-ons have, and its timing reaches the file`() {
        videos[STREAM] = film()
        onFilm {
            waitForText("Line in de")
            openTracks()
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { askedForSubtitles.size == 1 }
            pressRow("tracks-later")
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { engines.last().subtitleDelayMs > 0 }
        }
    }

    @Test
    fun `an open panel belongs to the next episode as soon as it plays`() {
        videos[STREAM] = film()
        onFilm {
            openTracks()
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { askedForSubtitles.size == 1 }
            engines.last().seekTo(7_195_000)
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { engines.last().opened.size == 2 }
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { askedForSubtitles.distinct().size == 2 }
        }
    }

    @Test
    fun `the first stream starts by itself if the profile wants that`() {
        settings = settings.copy(startsFirstStream = true)
        onDetails {
            press("details-action")
            waitUntilPlaying()
            assertEquals("https://files.test/2160", engines.last().opened.single().url)
        }
    }

    @Test
    fun `every button fits on a small phone held upright`() =
        runApp(Size(360f, 780f)) {
            waitForTag("hero-action-1")
            useTouch()
            openCard("hero-action-1")
            waitForText("Resume S2 E4 · 18 min left")
            press("details-action")
            waitForText("Lantern\n1080p")
            click("Lantern\n1080p")
            waitUntilPlaying()
            engines.last().pause()
            onNodeWithTag("player-picture").performTouchInput { click(center) }
            waitForTag("player-bar")
            listOf("play", "back", "forward", "captions", "episodes", "next", "more").forEach { name ->
                val button = onNodeWithTag("player-$name").getBoundsInRoot()
                assertTrue(button.left >= 0.dp && button.right <= 360.dp && button.width >= 40.dp, "$name: $button")
            }
        }

    private val audioKey
        get() =
            engines
                .last()
                .tracks
                .value
                ?.audioKey

    private fun SkikoComposeUiTest.openTracks(which: String = "captions") {
        waitForTag("player-picture")
        pressKey(Key.DirectionUp)
        waitForTag("player-$which")
        press("player-$which")
        waitForTag("tracks-list")
    }

    private fun SkikoComposeUiTest.pressRow(tag: String) {
        onNodeWithTag("tracks-list").performScrollToNode(hasTestTag(tag))
        press(tag)
    }

    @Test
    fun `the first stream that starts by itself is the first of the order chosen for the series`() {
        settings = settings.copy(startsFirstStream = true)
        sort = StreamSort.Smallest
        onDetails {
            press("details-action")
            waitUntilPlaying()
            assertEquals("https://files.test/720", engines.last().opened.single().url)
        }
    }

    private fun onFilm(block: suspend SkikoComposeUiTest.() -> Unit) =
        onDetails {
            press("details-action")
            waitForText("Lantern\n1080p")
            onNodeWithTag("streams-list").performScrollToNode(hasText("Lantern\n1080p"))
            click("Lantern\n1080p")
            waitUntilPlaying()
            block()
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

    private companion object {
        const val STREAM = "https://files.test/1080"
    }
}
