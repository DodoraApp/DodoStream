package app.dodora.dodostream.shared

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import app.dodora.dodostream.core.data.addons.AddonLinks
import app.dodora.dodostream.core.data.profile.ProfileStore
import app.dodora.dodostream.core.data.testing.ScriptedAddons
import app.dodora.dodostream.core.model.AppLink
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.profile.Avatar
import kotlinx.coroutines.runBlocking
import org.koin.core.context.GlobalContext
import kotlin.test.Test
import kotlin.test.assertEquals

/** `stremio:///` links to a title or a search, from the moment the system hands them over. */
@OptIn(ExperimentalTestApi::class)
class LinksTest : AppTest() {
    private var isSilent = false
    override val addons by lazy {
        ScriptedAddons(listOf(Cinema.addon(isSilentAbout = { it == "meta" && isSilent }), Cinema.archive()))
    }

    /** The link the app is started with, before it shows anything. */
    private var startLink: String? = null
    private var pin: String? = null

    private var isSetUp = true

    override suspend fun prepare() {
        if (!isSetUp) {
            startLink?.let(::open)
            return
        }
        val koin = GlobalContext.get()
        install(ProfileId(1), "cinema", "archive")
        pin?.let { koin.get<ProfileStore>().setPin(ProfileId(1), it) }
        startLink?.let(::open)
    }

    private fun open(link: String) = GlobalContext.get().get<AddonLinks>().open(link)

    private val streamRequests get() = requests.filter { "/stream/" in it }

    private fun ComposeUiTest.waitForGone(tag: String) {
        waitUntil(timeoutMillis = PATIENCE_MILLIS) { onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isEmpty() }
        waitForIdle()
    }

    private fun ComposeUiTest.assertNoPage() {
        waitForIdle()
        onNodeWithTag("details").assertDoesNotExist()
        onNodeWithTag("search").assertDoesNotExist()
    }

    /** Picks the only profile and types its PIN, as on the screen. */
    private fun ComposeUiTest.unlock() {
        onNode((hasTestTag("profile-1") or hasAnyAncestor(hasTestTag("profile-1"))) and hasClickAction())
            .performSemanticsAction(SemanticsActions.OnClick)
        waitForTag("pin-5")
        "5528".forEach { press("pin-$it") }
    }

    /** The page shows the name as its logo, or in letters when it has none. */
    private fun ComposeUiTest.waitForName(name: String) {
        waitUntil(timeoutMillis = PATIENCE_MILLIS) {
            onAllNodes(hasText(name) or hasContentDescription(name)).fetchSemanticsNodes().isNotEmpty()
        }
        waitForIdle()
    }

    @Test
    fun `a cold start with a detail link shows the page, and Back leads Home`() {
        startLink = "stremio:///detail/movie/carto"
        runApp(Tv) {
            waitForTag("details")
            waitForName("The Last Cartographer")
            pressBack()
            waitForGone("details")
            waitForTag("hero-action")
            assertEquals(0, exits)
            assertEquals(emptyList<String>(), streamRequests)
        }
    }

    @Test
    fun `with a video ID the page shows that episode, not the season it would open with`() {
        startLink = "stremio:///detail/series/salt/salt%3A2%3A4"
        runApp(Tv) {
            waitForTag("details-episode-s2e4")
            onNodeWithTag("details-episode-s2e4").assertIsDisplayed()
            assertEquals(emptyList<String>(), streamRequests)
        }
    }

    @Test
    fun `a video ID nobody lists leaves the page as it opens otherwise`() {
        startLink = "stremio:///detail/series/salt/elsewhere"
        runApp(Tv) {
            waitForTag("details-episode-s1e1")
            assertEquals(emptyList<String>(), streamRequests)
        }
    }

    @Test
    fun `a locked profile is asked for its PIN before the link opens`() {
        pin = "5528"
        startLink = "stremio:///detail/movie/carto"
        runApp(Tv) {
            waitForIdle()
            assertNoPage()
            assertEquals(emptyList<String>(), requests)
            unlock()
            waitForTag("details")
            waitForName("The Last Cartographer")
        }
    }

    @Test
    fun `a search link shows what the add-ons find`() {
        startLink = "stremio:///search?search=Neon%20Monsoon"
        runApp(Phone) {
            waitForTag("search")
            waitUntil(timeoutMillis = PATIENCE_MILLIS) {
                onAllNodes(hasSetTextAction() and hasText("Neon Monsoon")).fetchSemanticsNodes().isNotEmpty()
            }
            waitForTag("search-result-neon")
            pressBack()
            waitForGone("search")
            assertEquals(emptyList<String>(), streamRequests)
        }
    }

    @Test
    fun `a link in a running app opens over the page, and Back returns there`() =
        runApp(Tv) {
            useRemote()
            waitForTag("hero-action")
            press("nav-library")
            waitForTag("library")
            open("stremio:///detail/movie/carto")
            waitForTag("details")
            pressBack()
            waitForGone("details")
            onNodeWithTag("library").assertExists()
        }

    @Test
    fun `the newest of two waiting links is opened, and only once`() {
        pin = "5528"
        startLink = "stremio:///detail/movie/carto"
        runApp(Tv) {
            waitForIdle()
            open("stremio:///detail/movie/neon")
            unlock()
            waitForTag("details")
            waitForName("Neon Monsoon")
            pressBack()
            waitForGone("details")
            assertEquals(null, GlobalContext.get().get<AddonLinks>().waiting.value)
            assertNoPage()
        }
    }

    @Test
    fun `a title no add-on knows shows the page as it is for such a title`() {
        startLink = "stremio:///detail/series/nobody"
        runApp(Tv) {
            waitForTag("details")
            waitForTag("details-action")
            assertEquals(emptyList<String>(), streamRequests)
        }
    }

    @Test
    fun `while the add-on of a linked title does not answer, the page says so`() {
        isSilent = true
        startLink = "stremio:///detail/series/salt"
        runApp(Tv) {
            waitForTag("details-failed")
        }
    }

    @Test
    fun `during the setup a link waits, and opens for the first profile`() {
        isSetUp = false
        startLink = "stremio:///detail/movie/carto"
        runApp(Tv, people = emptyList()) {
            assertNoPage()
            val profiles = GlobalContext.get().get<ProfileStore>()
            val _ = runBlocking { profiles.create("Mia", Avatar.stored("cat:green")) }
            waitForTag("details")
        }
    }

    @Test
    fun `while something plays a link waits for the player to close`() =
        runApp(Tv) {
            useRemote()
            waitForTag("hero-action")
            open("stremio:///detail/movie/carto")
            waitForTag("details")
            waitForText("Play")
            press("details-action")
            val stream = hasClickAction() and hasText("1080p", substring = true)
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { onAllNodes(stream).fetchSemanticsNodes().isNotEmpty() }
            onNode(stream).performSemanticsAction(SemanticsActions.OnClick)
            waitUntilPlaying()
            open("stremio:///detail/movie/neon")
            waitForIdle()
            onNodeWithTag("details").assertDoesNotExist()
            assertEquals(AppLink.Detail("movie", "neon"), GlobalContext.get().get<AddonLinks>().waiting.value)
            pressBack()
            // The controls of the player may take the first Back.
            if (GlobalContext.get().get<AddonLinks>().waiting.value != null) pressBack()
            waitForName("Neon Monsoon")
        }
}
