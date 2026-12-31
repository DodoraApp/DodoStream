package app.dodora.dodostream.shared

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.onAllNodesWithTag
import app.dodora.dodostream.core.data.settings.SettingsStore
import app.dodora.dodostream.core.data.testing.AddonReply
import app.dodora.dodostream.core.data.testing.ScriptedAddon
import app.dodora.dodostream.core.data.testing.ScriptedAddons
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.chapters.ChapterMark
import app.dodora.dodostream.shared.feature.player.SimulatedStream
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.koin.core.context.GlobalContext
import kotlin.test.Test
import kotlin.test.assertEquals

/** Skipping an intro that the file knows nothing about. */
@OptIn(ExperimentalTestApi::class)
class IntroTest : AppTest() {
    private val introDb =
        ScriptedAddon(
            name = "introdb",
            manifest = buildJsonObject { put("id", "introdb") },
            reply = { AddonReply.Json("""{"start_ms":60000,"end_ms":120000}""") },
            host = "api.introdb.app",
        )
    override val addons = ScriptedAddons(listOf(Cinema.addon({ false }, imdbId = "tt9000001"), introDb) + StreamAddons.all())
    private var asksIntroDb = true
    private val asked get() = requests.filter { "introdb" in it }

    override suspend fun prepare() {
        val koin = GlobalContext.get()
        install(ProfileId(1), "cinema", "lantern", "harbor")
        Cinema.watch(ProfileId(1), koin.get(), koin.get(), NOW_MILLIS)
        // Off until somebody wants it.
        koin.get<SettingsStore>().setAsksIntroDb(asksIntroDb)
    }

    @Test
    fun `the button comes from IntroDB, which is asked once for an episode`() =
        onEpisode {
            val engine = engines.single()
            engine.pause()
            engine.seekTo(70_000)
            waitUntilFocused("player-skip")
            pressKey(Key.Enter)
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { engine.clock.value.positionMs == 120_000L }
            assertEquals(listOf("https://api.introdb.app/intro?imdb_id=tt9000001&season=2&episode=4"), asked)
            pressBack()
            waitUntilFocused("details-action")
            press("details-action")
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { engines.size == 2 && engines.last().state.value.isMoving }
            engines.last().seekTo(70_000)
            waitForTag("player-skip")
            assertEquals(1, asked.size)
        }

    @Test
    fun `a file that names its intro needs nobody else`() {
        videos["https://files.test/1080"] =
            SimulatedStream.Plays(chapters = listOf(ChapterMark(0, title = "Intro"), ChapterMark(30_000, title = "Part A")))
        onEpisode {
            engines.single().seekTo(5_000)
            waitForTag("player-skip")
            engines.single().seekTo(70_000)
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { onAllNodesWithTag("player-skip").fetchSemanticsNodes().isEmpty() }
            assertEquals(emptyList(), asked)
        }
    }

    @Test
    fun `without the switch nothing is asked`() {
        // Before the app starts: while a running test waits for the database, its clock runs on and the hero turns.
        asksIntroDb = false
        onEpisode {
            engines.single().pause()
            engines.single().seekTo(70_000)
            mainClock.advanceTimeBy(5_000)
            waitForIdle()
            assertEquals(0, onAllNodesWithTag("player-skip").fetchSemanticsNodes().size)
            assertEquals(emptyList(), asked)
        }
    }

    private fun onEpisode(block: suspend SkikoComposeUiTest.() -> Unit) =
        runApp(Tv) {
            waitForTag("hero-action")
            useRemote()
            waitUntilFocused("hero-action")
            openCard("hero-details")
            waitForText("Resume S2 E4 · 18 min left")
            press("details-action")
            waitForText("Lantern\n1080p")
            click("Lantern\n1080p")
            waitUntil(timeoutMillis = PATIENCE_MILLIS) {
                engines
                    .lastOrNull()
                    ?.state
                    ?.value
                    ?.isMoving == true
            }
            block()
        }
}
