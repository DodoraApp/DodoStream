package app.dodora.dodostream.shared

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.requestFocus
import app.dodora.dodostream.core.data.library.JournalRepository
import app.dodora.dodostream.core.data.library.ListRepository
import app.dodora.dodostream.core.data.testing.AddonReply
import app.dodora.dodostream.core.data.testing.LineUps
import app.dodora.dodostream.core.data.testing.ScriptedAddon
import app.dodora.dodostream.core.data.testing.ScriptedAddons
import app.dodora.dodostream.core.model.ProfileId
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.koin.core.context.GlobalContext
import org.koin.core.context.stopKoin
import kotlin.test.Test
import kotlin.test.assertEquals

/** What Home loads, when, and what it does if an add-on has nothing to say. */
@OptIn(ExperimentalTestApi::class)
class HomeCatalogTest : AppTest() {
    private var isMoodyDown = true

    /** One catalog that fails until [isMoodyDown] is over. */
    private val moody =
        ScriptedAddon("moody", manifest("moody", 1)) { call ->
            when {
                call.resource == "manifest" -> AddonReply.Json(manifest("moody", 1).toString())
                isMoodyDown -> AddonReply.Status(403)
                else -> AddonReply.Json("""{"metas":[{"id":"calm","type":"movie","name":"Calm"}]}""")
            }
        }

    /** Eight catalogs with one title each. */
    private val long =
        ScriptedAddon("long", manifest("long", 8)) { call ->
            if (call.resource == "manifest") {
                AddonReply.Json(manifest("long", 8).toString())
            } else {
                AddonReply.Json("""{"metas":[{"id":"of-${call.id}","type":"movie","name":"Title ${call.id}"}]}""")
            }
        }

    private val late =
        ScriptedAddon("late", manifest("late", 1), delayMillis = 2_000) {
            AddonReply.Json("""{"metas":[{"id":"calm","type":"movie","name":"Calm"}]}""")
        }

    private val collectionWithNone = collectionAddon("with-none", "None")
    private val collectionWithoutNone = collectionAddon("without-none", "Drama")

    override val addons =
        ScriptedAddons(
            listOf(Cinema.addon(), moody, long, late, collectionWithNone, collectionWithoutNone, LineUps.main(), LineUps.streams()),
        )
    private var installed = emptyList<String>()
    private var hasWatched = false
    private var hasWatchedUnnamed = false

    override suspend fun prepare() {
        val koin = GlobalContext.get()
        if (installed.isNotEmpty()) install(ProfileId(1), *installed.toTypedArray())
        if (hasWatched) Cinema.watch(ProfileId(1), koin.get(), koin.get(), NOW_MILLIS)
        if (hasWatchedUnnamed) Cinema.watchUnnamed(ProfileId(1), koin.get(), koin.get(), NOW_MILLIS)
        before = requests.size
    }

    private var before = 0

    /** The requests since the app appeared. */
    private val sent get() = requests.drop(before)

    private fun onTv(
        vararg names: String,
        hasWatched: Boolean = false,
        block: suspend SkikoComposeUiTest.() -> Unit,
    ) {
        installed = names.toList()
        this.hasWatched = hasWatched
        runApp(Tv) {
            useRemote()
            block()
        }
    }

    @Test
    fun `without an add-on that has titles the page offers to install one`() =
        onTv("streams") {
            waitUntilFocused("home-install")
            waitForTag("addon-places")
            waitForText("Titles")
            waitForText("Needed")
            waitForText("Optional")
            waitForText("streams")
            press("home-install")
            waitForTag("addons")
            assertEquals(emptyList(), sent)
        }

    @Test
    fun `the empty home shows all three places open`() =
        onTv {
            waitUntilFocused("home-install")
            waitForTag("addon-places")
            listOf("Titles", "Streams", "Subtitles").forEach { waitForText(it) }
            waitForText("Optional")
            waitForText("Needed")
            assertEquals(2, onAllNodes(hasText("Needed")).fetchSemanticsNodes().size)
        }

    @Test
    fun `without catalogs the page starts at Continue Watching`() =
        onTv("streams", hasWatched = true) { waitUntilFocused("home-continue-moth") }

    @Test
    fun `an episode without a known name still says which one it is`() {
        hasWatchedUnnamed = true
        onTv { waitForText("S2 E4") }
    }

    @Test
    fun `only the first rows are loaded, and the next one when it comes near`() =
        onTv("long") {
            waitUntilFocused("hero-action")
            waitForIdle()
            val atStart = sent.size
            assertEquals(atStart, sent.distinct().size)
            assertEquals(true, atStart in 3..5, "$sent")
            repeat(8) {
                pressKey(Key.DirectionDown)
                waitForIdle()
            }
            assertEquals((1..8).map { "https://long.test/catalog/movie/c$it.json" }.toSet(), sent.toSet())
            assertEquals(8, sent.size)
        }

    @Test
    fun `a collection row sends None when nothing is chosen and None is an option`() =
        onTv("with-none") {
            waitForText("Collection item")
            waitForIdle()
            assertEquals(
                listOf("https://with-none.test/catalog/collection/rows/genre=None.json"),
                sent.filter { "/catalog/" in it },
            )
            assertEquals(0, onAllNodes(hasText("None")).fetchSemanticsNodes().size)
            assertEquals(0, onAllNodes(hasText("Show all")).fetchSemanticsNodes().size)
        }

    @Test
    fun `a collection row sends no genre when None is not an option`() =
        onTv("without-none") {
            waitForText("Collection item")
            waitForIdle()
            assertEquals(
                listOf("https://without-none.test/catalog/collection/rows.json"),
                sent.filter { "/catalog/" in it },
            )
        }

    @Test
    fun `the second start shows Home without a request`() {
        onTv("cinema") { waitUntilFocused("hero-action") }
        stopKoin()
        val first = requests.size
        installed = emptyList()
        runApp(Tv) {
            useRemote()
            waitUntilFocused("hero-action")
            waitForIdle()
            assertEquals(emptyList(), requests.drop(first))
        }
    }

    @Test
    fun `an add-on that fails is named once, and trying again brings its row`() =
        onTv("moody", "cinema") {
            waitUntilFocused("hero-action")
            // Three rows and the notice.
            repeat(4) {
                pressKey(Key.DirectionDown)
                waitForIdle()
            }
            waitForText("moody does not answer.")
            waitUntilFocused("home-silent")
            // Still down: the notice comes back instead of a row that loads for ever.
            tryAgain()
            waitForText("moody does not answer.")
            isMoodyDown = false
            tryAgain()
            // The button is gone, and focus with it: it starts again at the top, where the row is.
            waitUntilFocused("hero-action")
            waitForTag("home-1-movie-c1-calm")
        }

    @Test
    fun `rows that arrive late never take the focus from the navigation`() =
        onTv("late") {
            pressKey(Key.DirectionLeft)
            onNodeWithTag("nav-home").requestFocus()
            pressKey(Key.DirectionDown)
            waitUntilFocused("nav-search")
            waitUntil(timeoutMillis = PATIENCE_MILLIS) {
                mainClock.advanceTimeBy(500)
                onAllNodes(hasTestTag("hero-action")).fetchSemanticsNodes().isNotEmpty()
            }
            waitForIdle()
            waitUntilFocused("nav-search")
        }

    @Test
    fun `with nothing but failures the page says so and recovers`() =
        onTv("moody") {
            waitForText("This could not be loaded")
            isMoodyDown = false
            onNodeWithText("Try again").requestFocus()
            pressKey(Key.Enter)
            waitUntilFocused("hero-action")
        }

    @Test
    fun `staying on a card asks for a missing description once, passing it asks for nothing`() =
        onTv("cinema") {
            waitUntilFocused("hero-action")
            waitForIdle()

            fun asked() = sent.filter { "/meta/" in it }
            pressKey(Key.DirectionDown)
            repeat(3) { pressKey(Key.DirectionRight) }
            waitUntilFocused("home-${Cinema.SERIES}-account")
            repeat(2) {
                mainClock.advanceTimeBy(2_000)
                waitForIdle()
                assertEquals(listOf("https://cinema.test/meta/movie/account.json"), asked())
                pressKey(Key.DirectionLeft)
                mainClock.advanceTimeBy(2_000)
                pressKey(Key.DirectionRight)
            }
        }

    @Test
    fun `hiding a title takes it out of Continue Watching until it is undone`() =
        onTv("cinema", hasWatched = true) {
            val journal = GlobalContext.get().get<JournalRepository>()

            suspend fun names() = journal.continueWatching(ProfileId(1)).first().map { it.title.contentId }
            waitUntilFocused("hero-action")
            assertEquals("moth", names().first())
            pressKey(Key.DirectionDown)
            waitUntilFocused("home-continue-moth")
            holdOk()
            waitForText("Remove from Continue Watching")
            choose("Remove from Continue Watching")
            waitForText("Moth Season removed from Continue Watching")
            assertEquals(false, "moth" in names())
            choose("Undo")
            waitForTag("home-continue-moth")
            assertEquals("moth", names().first())
        }

    @Test
    fun `my list is a row, and its titles are in the database`() =
        onTv("cinema") {
            waitUntilFocused("hero-action")
            pressKey(Key.DirectionDown)
            pressKey(Key.DirectionRight)
            waitUntilFocused("home-${Cinema.SERIES}-moth")
            holdOk()
            waitForText("Add to My List")
            choose("Add to My List")
            waitForTag("home-my-list-moth")
            assertEquals(
                listOf("moth"),
                GlobalContext
                    .get()
                    .get<ListRepository>()
                    .myList(ProfileId(1))
                    .first()
                    .map { it.title.contentId },
            )
        }

    private fun SkikoComposeUiTest.choose(text: String) =
        onNode(hasClickAction() and (hasText(text) or hasAnyDescendant(hasText(text)))).performSemanticsAction(SemanticsActions.OnClick)

    private fun SkikoComposeUiTest.tryAgain() {
        choose("Try again")
        waitForIdle()
    }

    private fun SkikoComposeUiTest.holdOk() {
        onAllNodes(isRoot())[0].performKeyInput { keyDown(Key.Enter) }
        mainClock.advanceTimeBy(1_000)
        waitForIdle()
        onAllNodes(isRoot())[0].performKeyInput { keyUp(Key.Enter) }
        waitForIdle()
    }

    private fun collectionAddon(
        name: String,
        vararg genres: String,
    ): ScriptedAddon {
        val options = genres.joinToString(",") { "\"$it\"" }
        val manifest =
            Json
                .parseToJsonElement(
                    """{"id":"test.$name","name":"$name","version":"1.0.0","types":["collection"],"resources":["catalog"],"catalogs":[""" +
                        """{"type":"collection","id":"rows","name":"Rows","extra":[{"name":"genre","isRequired":true,"options":[$options]}]}]}""",
                ).jsonObject
        return ScriptedAddon(name, manifest) { call ->
            when (call.resource) {
                "manifest" -> AddonReply.Json(manifest.toString())
                "catalog" -> AddonReply.Json("""{"metas":[{"id":"item","type":"collection","name":"Collection item"}]}""")
                else -> AddonReply.Status(404)
            }
        }
    }

    private fun manifest(
        name: String,
        catalogs: Int,
    ) = Json
        .parseToJsonElement(
            """{"id":"test.$name","name":"$name","version":"1.0.0","types":["movie"],"resources":["catalog"],"catalogs":[""" +
                (1..catalogs).joinToString(",") { """{"type":"movie","id":"c$it","name":"Row $it"}""" } + "]}",
        ).jsonObject
}
