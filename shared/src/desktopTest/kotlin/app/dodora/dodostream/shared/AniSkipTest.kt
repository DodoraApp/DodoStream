package app.dodora.dodostream.shared

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import app.dodora.dodostream.core.data.settings.SettingsStore
import app.dodora.dodostream.core.data.testing.AddonReply
import app.dodora.dodostream.core.data.testing.ScriptedAddon
import app.dodora.dodostream.core.data.testing.ScriptedAddons
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.chapters.ChapterMark
import app.dodora.dodostream.shared.feature.player.SimulatedStream
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.koin.core.context.GlobalContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The question at the first anime, and skipping what AniSkip knows. */
@OptIn(ExperimentalTestApi::class)
class AniSkipTest : AppTest() {
    private var isAnime = true
    private val animeCinema = Cinema.addon({ false }, imdbId = "tt9000001", isAnime = true)
    private val cinema = Cinema.addon({ false }, imdbId = "tt9000001")
    private val arm = service("arm", "arm.haglund.dev", """[{"myanimelist":700,"thetvdb-season":2,"media":"TV"}]""")
    private val aniSkip =
        service(
            "aniskip",
            "api.aniskip.com",
            """{"results":[{"interval":{"startTime":60,"endTime":150},"skipType":"op","episodeLength":7200},
            {"interval":{"startTime":7000,"endTime":7090},"skipType":"ed","episodeLength":7201}]}""",
        )
    override val addons by lazy {
        ScriptedAddons(listOf(if (isAnime) animeCinema else cinema, arm, aniSkip) + StreamAddons.all())
    }
    private val asked get() = requests.filter { "arm.haglund" in it || "aniskip" in it }
    private val settings get() = GlobalContext.get().get<SettingsStore>()

    private fun service(
        name: String,
        host: String,
        answer: String,
    ) = ScriptedAddon(name, buildJsonObject { put("id", name) }, reply = { AddonReply.Json(answer) }, host = host)

    override suspend fun prepare() {
        val koin = GlobalContext.get()
        install(ProfileId(1), "cinema", "lantern", "harbor")
        Cinema.watch(ProfileId(1), koin.get(), koin.get(), NOW_MILLIS)
    }

    @Test
    fun `the first anime waits for an answer, and a yes brings the buttons at once`() =
        onEpisode {
            waitUntilFocused("aniskip-yes")
            val engine = engines.single()
            assertFalse(engine.state.value.wantsToPlay)
            assertEquals(emptyList(), asked, "nobody learns anything before the answer")
            pressInQuestion(Key.Enter)
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { engine.state.value.isMoving && asked.size == 2 }
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { runBlocking { settings.asksAniSkip.first() } == true }
            assertEquals(
                listOf(
                    "https://arm.haglund.dev/api/v2/imdb?id=tt9000001&include=myanimelist,thetvdb-season,media",
                    "https://api.aniskip.com/v2/skip-times/700/4?types=op&types=ed&types=recap&episodeLength=7200",
                ),
                asked,
            )
            engine.pause()
            engine.seekTo(70_000)
            waitUntilFocused("player-skip")
            pressKey(Key.Enter)
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { engine.clock.value.positionMs == 150_000L }
            engine.seekTo(7_010_000)
            waitForText("Skip credits")
        }

    @Test
    fun `a no lets it play, and nobody is asked again`() =
        onEpisode {
            waitUntilFocused("aniskip-yes")
            // Arrow keys reach only the page here, not the window of a panel.
            press("aniskip-no")
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { engines.single().state.value.isMoving }
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { runBlocking { settings.asksAniSkip.first() } == false }
            pressBack()
            waitUntilFocused("details-action")
            press("details-action")
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { engines.size == 2 && engines.last().state.value.isMoving }
            mainClock.advanceTimeBy(5_000)
            waitForIdle()
            assertTrue(engines.last().state.value.isMoving)
            assertNoQuestion()
            assertEquals(emptyList(), asked)
        }

    @Test
    fun `back is a no`() =
        onEpisode {
            waitUntilFocused("aniskip-yes")
            pressBack()
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { engines.single().state.value.isMoving }
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { runBlocking { settings.asksAniSkip.first() } == false }
        }

    @Test
    fun `a series that is no anime brings no question and no request`() {
        isAnime = false
        onEpisode(prepared = {}) {
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { engines.single().state.value.isMoving }
            mainClock.advanceTimeBy(5_000)
            waitForIdle()
            assertNoQuestion()
            settings.setAsksAniSkip(true)
            assertEquals(emptyList(), asked)
        }
    }

    @Test
    fun `an opening that the file names itself counts more`() {
        videos["https://files.test/1080"] =
            SimulatedStream.Plays(chapters = listOf(ChapterMark(0, title = "Opening"), ChapterMark(30_000, title = "Part A")))
        onEpisode(prepared = { settings.setAsksAniSkip(true) }) {
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { asked.size == 2 }
            val engine = engines.single()
            engine.pause()
            engine.seekTo(5_000)
            waitForTag("player-skip")
            engine.seekTo(70_000)
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { onAllNodesWithTag("player-skip").fetchSemanticsNodes().isEmpty() }
            engine.seekTo(7_010_000)
            waitForText("Skip credits")
        }
    }

    /** The question is a window of its own. */
    private fun SkikoComposeUiTest.pressInQuestion(key: Key) = onAllNodes(isFocused()).onLast().performKeyInput { pressKey(key) }

    private fun SkikoComposeUiTest.assertNoQuestion() = assertEquals(0, onAllNodesWithTag("aniskip-question").fetchSemanticsNodes().size)

    private fun onEpisode(
        prepared: suspend () -> Unit = {},
        block: suspend SkikoComposeUiTest.() -> Unit,
    ) = runApp(Tv) {
        waitForTag("hero-action")
        useRemote()
        waitUntilFocused("hero-action")
        prepared()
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
                ?.hasPicture == true
        }
        block()
    }
}
