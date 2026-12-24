package app.dodora.dodostream.shared

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.requestFocus
import app.dodora.dodostream.core.data.library.TitleRepository
import app.dodora.dodostream.core.data.profile.ProfileStore
import app.dodora.dodostream.core.data.settings.SettingsStore
import app.dodora.dodostream.core.data.testing.FakeSimkl
import app.dodora.dodostream.core.data.testing.FakeTrakt
import app.dodora.dodostream.core.data.testing.LineUps
import app.dodora.dodostream.core.data.testing.ScriptedAddons
import app.dodora.dodostream.core.data.testing.ServiceReply
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.library.TitleAnswer
import app.dodora.dodostream.core.model.library.TitleFields
import app.dodora.dodostream.core.model.library.TitleKind
import app.dodora.dodostream.core.model.library.TitleSource
import app.dodora.dodostream.shared.feature.player.Playback
import app.dodora.dodostream.shared.title.PlayTarget
import app.dodora.dodostream.shared.title.ShownTitle
import kotlinx.coroutines.runBlocking
import org.koin.core.context.GlobalContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Connecting an account, living with it and leaving it. How the library is brought in step has tests of its own. */
@OptIn(ExperimentalTestApi::class)
class ConnectionsTest : AppTest() {
    private val trakt = FakeTrakt(nowMillis = { NOW_MILLIS + elapsed() }, elapsedMillis = { elapsed() })
    private val simkl = FakeSimkl(nowMillis = { NOW_MILLIS + elapsed() }, elapsedMillis = { elapsed() })
    private val lineUps = LineUps.normal().addons
    override val addons = ScriptedAddons(listOf(Cinema.addon()) + lineUps, listOf(trakt, simkl))
    override val traktClientId = "app"
    override val simklClientId = "app"
    private var isFilled = false
    private var usesLineUps = false

    override suspend fun prepare() {
        if (usesLineUps) {
            install(ProfileId(1), *lineUps.map { it.name }.toTypedArray())
            // Settings belong to the active profile, which the app has not loaded yet.
            GlobalContext.get().get<ProfileStore>().load()
            GlobalContext.get().get<SettingsStore>().changePlayback { it.copy(startsFirstStream = true) }
        }
        if (!isFilled) return
        val koin = GlobalContext.get()
        Cinema.fillHistory(ProfileId(1), koin.get(), koin.get(), NOW_MILLIS)
    }

    private fun ComposeUiTest.isThere(tag: String) = onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()

    private fun ComposeUiTest.openConnections(chrome: String) {
        press("$chrome-settings")
        waitForTag("settings-connections")
        press("settings-connections")
        waitForTag("connection-trakt")
    }

    private fun ComposeUiTest.connect() {
        press("connection-trakt")
        waitForTag("sign-in-code")
        trakt.code = FakeTrakt.CodeState.Accepted
        waitUntil(timeoutMillis = PATIENCE_MILLIS) { !isThere("sign-in-panel") }
        waitForText("robot")
    }

    private fun ComposeUiTest.waitUntilSynced() =
        waitUntil(
            timeoutMillis = PATIENCE_MILLIS,
        ) { onAllNodes(hasText("Last synced: Today, ", substring = true)).fetchSemanticsNodes().isNotEmpty() }

    private fun ComposeUiTest.openTrakt() {
        press("connection-trakt")
        waitForTag("connection-sync")
        waitForText("Sync now")
    }

    @Test
    fun `with the remote the phone takes over, and the history arrives`() =
        runApp(Tv) {
            useRemote()
            trakt.watch(trakt.movie(1), at = NOW_MILLIS - 1_000)
            openConnections("nav")
            waitUntilFocused("connection-trakt")
            pressKey(Key.Enter)
            waitForTag("sign-in-code")
            onNodeWithText("auth.trakt.tv/activate").assertExists()
            onNodeWithText("Connecting deletes nothing", substring = true).assertExists()
            trakt.code = FakeTrakt.CodeState.Accepted
            waitForText("Trakt connected as robot")
            waitUntilFocused("connection-trakt")
            pressKey(Key.Enter)
            waitUntilFocused("connection-sync")
            waitUntilSynced()
            pressBack()
            pressBack()
            waitForTag("settings-connections")
            onNodeWithTag("settings-connections").assertTextContains("Trakt")
            press("nav-library")
            click("History")
            waitForText("Movie 1")
        }

    @Test
    fun `with a finger the page opens in the browser, and closing gives up`() =
        runApp(Phone) {
            useTouch()
            openConnections("tab")
            press("connection-trakt")
            waitForTag("sign-in-open")
            press("sign-in-open")
            assertEquals(1, opened.count { it.startsWith("https://auth.trakt.tv/activate/") })
            pressBack()
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { !isThere("sign-in-panel") }
            trakt.code = FakeTrakt.CodeState.Accepted
            waitForIdle()
            onNodeWithTag("connection-trakt").assertTextContains("Not connected")
        }

    @Test
    fun `a declined request can be repeated`() =
        runApp(Tv) {
            useRemote()
            openConnections("nav")
            press("connection-trakt")
            waitForTag("sign-in-code")
            trakt.code = FakeTrakt.CodeState.Declined
            waitForText("The request was declined")
            waitUntilFocused("sign-in-again")
            trakt.code = FakeTrakt.CodeState.Accepted
            pressKey(Key.Enter)
            waitForText("robot")
        }

    @Test
    fun `without an answer it says so`() =
        runApp(Phone) {
            useTouch()
            trakt.before = { ServiceReply(503) }
            openConnections("tab")
            press("connection-trakt")
            waitForText("Trakt does not answer")
            trakt.before = { null }
            press("sign-in-again")
            waitForTag("sign-in-code")
        }

    @Test
    fun `when unusually much is gone the app asks, and later is an answer too`() =
        runApp(Tv) {
            useRemote()
            (1..30).forEach { trakt.watch(trakt.movie(it), at = NOW_MILLIS - it * 1_000L) }
            openConnections("nav")
            connect()
            openTrakt()
            waitUntilSynced()
            trakt.clear()
            press("connection-sync")
            waitForText("Entries missing on Trakt: 30")
            onNodeWithTag("connection-sync").requestFocus()
            pressKey(Key.Enter)
            waitForTag("decision-dialog")
            pressBack()
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { !isThere("decision-dialog") }
            pressBack()
            pressBack()
            waitForText("A connection needs you")
            onNode(hasContentDescription("A connection needs you", substring = true)).assertExists()
            press("settings-connections")
            waitForTag("connection-trakt")
            openTraktInDoubt()
            press("connection-sync")
            waitForTag("decision-dialog")
            click("Send back to Trakt")
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { trakt.history.size == 30 }
            waitUntilSynced()
        }

    private fun ComposeUiTest.openTraktInDoubt() {
        press("connection-trakt")
        waitForTag("connection-sync")
    }

    @Test
    fun `what Trakt does not know is listed`() {
        isFilled = true
        runApp(Phone) {
            useTouch()
            openConnections("tab")
            connect()
            openTrakt()
            waitForTag("connection-rejected")
            // A series counts once, with the number of its episodes.
            onNodeWithText("Salt & Static, Salt & Static", substring = true).assertDoesNotExist()
            press("connection-rejected")
            waitForTag("whole-text")
            onNodeWithText("Salt & Static · 4 episodes", substring = true).assertExists()
            onAllNodes(hasText("Trakt does not know it", substring = true)).fetchSemanticsNodes().let { assertTrue(it.isNotEmpty()) }
        }
    }

    @Test
    fun `an account that no longer lets the app in asks for a new sign-in`() =
        runApp(Phone) {
            useTouch()
            openConnections("tab")
            connect()
            openTrakt()
            trakt.withdrawAccess()
            press("connection-sync")
            waitForText("Trakt wants you to sign in again")
            waitForText("Sign in again")
            trakt.code = FakeTrakt.CodeState.Open
            press("connection-sync")
            waitForTag("sign-in-code")
            onAllNodes(hasText("Connecting deletes nothing", substring = true)).fetchSemanticsNodes().let { assertTrue(it.isEmpty()) }
            trakt.code = FakeTrakt.CodeState.Accepted
            waitForText("Sync now")
        }

    @Test
    fun `disconnecting asks first and leads back`() =
        runApp(Tv) {
            useRemote()
            openConnections("nav")
            connect()
            openTrakt()
            onNodeWithTag("connection-disconnect").requestFocus()
            pressKey(Key.Enter)
            waitForText("Disconnect Trakt?")
            pressBack()
            waitUntilFocused("connection-disconnect")
            pressKey(Key.Enter)
            waitForTag("disconnect-dialog")
            onNode(hasText("Disconnect") and hasClickAction() and hasAnyAncestor(hasTestTag("disconnect-dialog")))
                .performSemanticsAction(SemanticsActions.OnClick)
            waitForText("Not connected")
            waitUntilFocused("connection-trakt")
        }

    @Test
    fun `while something plays only that is reported, and what was watched follows afterwards`() {
        usesLineUps = true
        runApp(Phone) {
            useTouch()
            openConnections("tab")
            connect()
            openTrakt()
            waitUntilSynced()
            val playback = GlobalContext.get().get<Playback>()
            val movie = ShownTitle("movie", LineUps.movieId(1), "Movie 1")
            val answer = TitleAnswer(TitleKind.Movie, "movie", LineUps.movieId(1), fields = TitleFields(name = "Movie 1"))
            val id = runBlocking { GlobalContext.get().get<TitleRepository>().ensure(ProfileId(1), TitleSource.Hint(answer)) }
            trakt.forgetCalls()
            val session = runOnUiThread { playback.open(ProfileId(1), PlayTarget(movie, id.value, LineUps.movieId(1)), chosen = null) }
            try {
                waitUntil(timeoutMillis = PATIENCE_MILLIS) { trakt.scrobbles.isNotEmpty() }
                assertEquals("start Movie 1 0", trakt.scrobbles.first())
                press("connection-sync")
                waitForText("Sync now")
                assertEquals(listOf("/scrobble/start"), trakt.calls.map { it.path }.distinct())
                runOnUiThread { engines.last().let { it.seekTo(checkNotNull(it.clock.value.durationMs) * 95 / 100) } }
                waitForText("Sync now")
            } finally {
                // It would keep the clock of the test running for ever.
                runOnUiThread { playback.close(session) }
            }
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { trakt.history.isNotEmpty() }
            assertEquals(listOf(trakt.movie(1)), trakt.history.map { it.title })
        }
    }

    @Test
    fun `Simkl joins Trakt, and each hears what the other knew`() =
        runApp(Tv) {
            useRemote()
            trakt.watch(trakt.movie(1), at = NOW_MILLIS - 1_000)
            simkl.watch(simkl.movie(2), at = NOW_MILLIS - 1_000)
            openConnections("nav")
            connect()
            onNodeWithTag("connection-simkl").requestFocus()
            pressKey(Key.Enter)
            waitForTag("sign-in-code")
            onNodeWithText("simkl.com/pin").assertExists()
            onNodeWithText("BDWP-HQPK").assertExists()
            simkl.code = FakeSimkl.CodeState.Accepted
            waitForText("Simkl connected as robot")
            waitUntilFocused("connection-simkl")
            pressKey(Key.Enter)
            waitUntilFocused("connection-sync")
            waitUntilSynced()
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { simkl.library.keys == setOf(simkl.movie(1), simkl.movie(2)) }
            pressBack()
            waitForTag("connection-trakt")
            openTrakt()
            press("connection-sync")
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { trakt.history.map { it.title }.toSet() == setOf(trakt.movie(1), trakt.movie(2)) }
        }

    @Test
    fun `About names both services and links Simkl`() =
        runApp(Tv) {
            press("nav-settings")
            waitForTag("settings-about")
            press("settings-about")
            waitForTag("about-trakt")
            useTouch()
            press("about-simkl")
            assertEquals(listOf("https://simkl.com"), opened)
        }
}
