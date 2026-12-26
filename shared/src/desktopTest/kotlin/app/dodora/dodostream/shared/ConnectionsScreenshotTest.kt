package app.dodora.dodostream.shared

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.requestFocus
import app.dodora.dodostream.core.data.testing.FakeSimkl
import app.dodora.dodostream.core.data.testing.FakeTrakt
import app.dodora.dodostream.core.data.testing.ScriptedAddons
import app.dodora.dodostream.core.model.ProfileId
import org.koin.core.context.GlobalContext
import kotlin.test.Test

/** How connecting an account looks on TV and phone. */
@OptIn(ExperimentalTestApi::class)
class ConnectionsScreenshotTest : AppTest() {
    private var trakt = newTrakt()
    override val addons get() = network
    private var simkl = newSimkl()
    private var network = ScriptedAddons(listOf(Cinema.addon()), listOf(trakt, simkl))
    override val traktClientId = "app"
    override val simklClientId = "app"

    private fun newTrakt() = FakeTrakt(nowMillis = { NOW_MILLIS + elapsed() }, elapsedMillis = { elapsed() })

    private fun newSimkl() = FakeSimkl(nowMillis = { NOW_MILLIS + elapsed() }, elapsedMillis = { elapsed() })

    override suspend fun prepare() {
        // The time of the last run is in the picture.
        stoppedAt = NOW_MILLIS
        val koin = GlobalContext.get()
        Cinema.fillHistory(ProfileId(1), koin.get(), koin.get(), NOW_MILLIS)
    }

    @Test
    fun `the settings list the connections`() =
        onEveryWindow("connections-settings") { chrome ->
            press("$chrome-settings")
            waitForTag("settings-connections")
        }

    @Test
    fun `the code to enter`() =
        onEveryWindow("connections-code") { chrome ->
            openConnections(chrome)
            press("connection-trakt")
            waitForTag("sign-in-code")
        }

    @Test
    fun `the code to enter at Simkl`() =
        onEveryWindow("connections-code-simkl") { chrome ->
            openConnections(chrome)
            choose(chrome, "simkl")
            waitForTag("sign-in-code")
        }

    @Test
    fun `both services connected`() =
        onEveryWindow("connections-both") { chrome ->
            openConnections(chrome)
            for (service in listOf("trakt", "simkl")) {
                choose(chrome, service)
                waitForTag("sign-in-code")
                trakt.code = FakeTrakt.CodeState.Accepted
                simkl.code = FakeSimkl.CodeState.Accepted
                waitUntil(timeoutMillis = PATIENCE_MILLIS) { onAllNodes(hasTestTag("sign-in-panel")).fetchSemanticsNodes().isEmpty() }
            }
            waitUntil(timeoutMillis = PATIENCE_MILLIS) {
                onAllNodes(hasText("connected as robot", substring = true)).fetchSemanticsNodes().isEmpty()
            }
            if (chrome == "nav") waitUntilFocused("connection-simkl")
        }

    @Test
    fun `a declined request`() =
        onEveryWindow("connections-declined") { chrome ->
            openConnections(chrome)
            press("connection-trakt")
            waitForTag("sign-in-code")
            trakt.code = FakeTrakt.CodeState.Declined
            waitForTag("sign-in-again")
        }

    @Test
    fun `a connection that works`() =
        onEveryWindow("connection") { chrome ->
            connect(chrome)
            waitForTag("connection-rejected")
        }

    @Test
    fun `the question about many missing entries`() =
        onEveryWindow("connection-question") { chrome ->
            (1..30).forEach { trakt.watch(trakt.movie(it), at = NOW_MILLIS - it * 1_000L) }
            connect(chrome)
            trakt.clear()
            press("connection-sync")
            waitForText("Entries missing on Trakt: 30")
            press("connection-sync")
            waitForTag("decision-dialog")
        }

    private fun SkikoComposeUiTest.openConnections(chrome: String) {
        press("$chrome-settings")
        waitForTag("settings-connections")
        press("settings-connections")
        waitForTag("connection-trakt")
        if (chrome == "nav") waitUntilFocused("connection-trakt")
    }

    private fun SkikoComposeUiTest.choose(
        chrome: String,
        service: String,
    ) {
        if (chrome == "nav") {
            onNodeWithTag("connection-$service").requestFocus()
            pressKey(Key.Enter)
        } else {
            press("connection-$service")
        }
    }

    private fun SkikoComposeUiTest.connect(chrome: String) {
        openConnections(chrome)
        press("connection-trakt")
        waitForTag("sign-in-code")
        trakt.code = FakeTrakt.CodeState.Accepted
        waitUntil(timeoutMillis = PATIENCE_MILLIS) { onAllNodes(hasTestTag("sign-in-panel")).fetchSemanticsNodes().isEmpty() }
        press("connection-trakt")
        waitUntil(
            timeoutMillis = PATIENCE_MILLIS,
        ) { onAllNodes(hasText("Last synced: Today, ", substring = true)).fetchSemanticsNodes().isNotEmpty() }
        waitUntil(timeoutMillis = PATIENCE_MILLIS) { onAllNodes(hasText("Trakt connected as robot")).fetchSemanticsNodes().isEmpty() }
        if (chrome == "nav") waitUntilFocused("connection-sync")
    }

    private fun onEveryWindow(
        name: String,
        prepare: suspend SkikoComposeUiTest.(chrome: String) -> Unit,
    ) {
        for ((window, size, chrome) in listOf(Triple("tv", Tv, "nav"), Triple("phone", Phone, "tab"))) {
            trakt = newTrakt()
            simkl = newSimkl()
            network = ScriptedAddons(listOf(Cinema.addon()), listOf(trakt, simkl))
            show(size) {
                if (chrome == "tab") useTouch() else useRemote()
                prepare(chrome)
                assertScreenshot("$window/$name")
            }
        }
    }

    private fun show(
        size: Size,
        block: suspend SkikoComposeUiTest.() -> Unit,
    ) {
        runApp(size, density = 2f, block = block)
        forgetEverything()
    }
}
