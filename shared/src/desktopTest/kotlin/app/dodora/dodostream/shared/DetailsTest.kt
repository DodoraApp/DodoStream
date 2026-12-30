package app.dodora.dodostream.shared

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import app.dodora.dodostream.core.data.testing.ScriptedAddons
import app.dodora.dodostream.core.model.ProfileId
import org.koin.core.context.GlobalContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The page of a title, opened from Home. */
@OptIn(ExperimentalTestApi::class)
class DetailsTest : AppTest() {
    private var isBroken = false
    private var moreText = ""
    private var isRich = false
    private var isExtended = false
    private var webTrailer: String? = null

    override val addons by lazy {
        ScriptedAddons(
            listOf(
                Cinema.addon(
                    isSilentAbout = { it == "meta" && isBroken },
                    moreText = { moreText },
                    isRich = isRich,
                    isExtended = { isExtended },
                    webTrailer = { webTrailer },
                ),
            ),
        )
    }

    private var hasWatched = true

    override suspend fun prepare() {
        val koin = GlobalContext.get()
        install(ProfileId(1), "cinema")
        if (hasWatched) Cinema.watch(ProfileId(1), koin.get(), koin.get(), NOW_MILLIS)
    }

    @Test
    fun `a series opens where somebody stopped, for one request, and back returns to the card`() =
        onTv("hero-details") {
            waitForText("Resume S2 E4 · 18 min left")
            waitForTag("details-episode-s2e4")
            assertEquals(1, requests.count { "/meta/series/salt" in it })
            press(Key.DirectionDown)
            waitUntilFocused("details-seasons")
            press(Key.DirectionDown)
            waitUntilFocused("details-episode-s2e4")
            press(Key.DirectionUp)
            press(Key.DirectionUp)
            waitUntilFocused("details-action")
            pressBack()
            waitUntilFocused("hero-action")
            // A second look costs nothing.
            openCard("hero-details")
            waitForTag("details-episode-s2e4")
            assertEquals(1, requests.count { "/meta/series/salt" in it })
        }

    @Test
    fun `the page shows all an extended add-on says, and its ratings in its order`() {
        isRich = true
        onTv("hero-details") {
            waitForTag("title-ratings")
            listOf("2025–", "Series", "16", "Harbor One", "Mon, Thu 21:00", "Mystery, Drama", "Salz und Rauschen")
                .forEach { onNodeWithText(it).assertExists() }
            // The IMDb rating of the card wins over the one of the list, and the critics come after it.
            val ratings =
                listOf(
                    "IMDb 8.3",
                    "Rotten Tomatoes 91%",
                    "Rotten Tomatoes audience 84%",
                    "Metacritic 77",
                    "Letterboxd 4.1",
                    "Roger Ebert 3.5",
                    "TMDB 8.2",
                )
            val places = ratings.map { onNodeWithContentDescription(it).getUnclippedBoundsInRoot().left }
            assertEquals(places.sorted(), places)
        }
    }

    @Test
    fun `a narrow page names three ratings`() {
        isRich = true
        onPhone("hero-action-1") {
            waitForTag("title-ratings")
            onNodeWithContentDescription("Rotten Tomatoes audience 84%").assertExists()
            onNodeWithContentDescription("Metacritic 77").assertDoesNotExist()
        }
    }

    @Test
    fun `a title of an add-on without these fields has no line of ratings`() =
        onTv("hero-details") {
            waitForTag("details-episode-s2e4")
            onAllNodesWithTag("title-ratings").assertCountEquals(0)
            listOf("2025–", "Series", "8.3", "Mystery, Drama").forEach { onNodeWithText(it).assertExists() }
        }

    @Test
    fun `a description that is cut off can be read as a whole`() {
        moreText = " He keeps the light on for all of them.".repeat(20)
        onTv("hero-details") {
            waitUntilFocused("details-action")
            press(Key.DirectionUp)
            waitUntilFocused("title-description")
            press(Key.Enter)
            waitForTag("whole-text")
            pressBack()
            waitUntilFocused("title-description")
            press(Key.DirectionDown)
            waitUntilFocused("details-action")
        }
    }

    @Test
    fun `another season shows its own episodes from the start`() =
        onTv("hero-details") {
            waitForTag("details-episode-s2e4")
            press(Key.DirectionDown)
            waitUntilFocused("details-seasons")
            press(Key.DirectionLeft)
            press(Key.Enter)
            waitForTag("details-episode-s1e1")
            waitUntilFocused("details-seasons")
            press(Key.DirectionDown)
            waitUntilFocused("details-episode-s1e1")
        }

    @Test
    fun `an extended series names its seasons and says what an episode and a person are`() {
        isExtended = true
        onTv("hero-details") {
            waitForText("The Storm Season")
            onNodeWithText("The First Calls").assertExists()
            onNodeWithText(Cinema.SEASON_OVERVIEW).assertExists()
            onNode(hasTestTag("details-episode-s2e4") and hasText("Filler · 18 min left · 8.4/10")).assertExists()
            onNode(hasTestTag("details-episode-s2e3") and hasText("Recap · ", substring = true)).assertExists()
            press(Key.DirectionDown)
            waitUntilFocused("details-seasons")
            press(Key.DirectionDown)
            waitUntilFocused("season-overview")
            press(Key.Enter)
            waitForTag("whole-text")
            pressBack()
            waitUntilFocused("season-overview")
            press(Key.DirectionDown)
            waitUntilFocused("details-episode-s2e4")
            press(Key.DirectionDown)
            listOf("Creator" to "Nils Aker", "Director" to "Ola Brandvik", "Night host" to "Ines Aldercott").forEach { (role, name) ->
                onNode(hasText(name) and hasText(role)).assertExists()
            }
        }
    }

    @Test
    fun `the streams of an episode name its first three guest stars`() {
        isExtended = true
        onTv("hero-details") {
            waitForText("The Storm Season")
            press("details-action")
            waitForTag("streams")
            onNodeWithText("Guest stars: Ari Sol, Bo Reed, Cleo Vann").assertIsDisplayed()
        }
    }

    @Test
    fun `without a browser a trailer that is no video of YouTube is left out`() {
        webTrailer = "https://videos.example/salt.mp4"
        window.hasBrowser = false
        onTv("hero-details") {
            waitForTag("details-episode-s2e4")
            onNodeWithTag("title-scroll").performScrollToNode(hasTestTag("details-trailers"))
            onAllNodesWithTag("details-trailer-web").assertCountEquals(0)
            onNodeWithTag("details-trailer-sample-0000").assertExists()
        }
    }

    @Test
    fun `a trailer that is no video of YouTube stands with the others`() {
        webTrailer = "https://videos.example/salt.mp4"
        onTv("hero-details") {
            waitForTag("details-episode-s2e4")
            onNodeWithTag("title-scroll").performScrollToNode(hasTestTag("details-trailers"))
            val own = onNodeWithTag("details-trailer-web").assertExists().getUnclippedBoundsInRoot()
            assertTrue(own.left < onNodeWithTag("details-trailer-sample-0000").getUnclippedBoundsInRoot().left)
        }
    }

    @Test
    fun `a series with nothing extra has numbered seasons and no overview`() =
        onTv("hero-details") {
            waitForTag("details-episode-s2e4")
            listOf("Season 1", "Season 2").forEach { onNodeWithText(it).assertExists() }
            onAllNodesWithTag("season-overview").assertCountEquals(0)
            onNode(hasTestTag("details-episode-s2e4") and hasText("18 min left")).assertExists()
        }

    @Test
    fun `marking an episode moves the main action on, and undo takes it back`() =
        onTv("hero-details") {
            waitForTag("details-episode-s2e4")
            repeat(2) { press(Key.DirectionDown) }
            waitUntilFocused("details-episode-s2e4")
            onNode(hasAnyAncestor(hasTestTag("details-episode-s2e4")) and hasClickAction())
                .performSemanticsAction(SemanticsActions.OnLongClick)
            waitForText("Mark as watched")
            onNodeWithText("Mark as watched").performClick()
            waitForText("Play S2 E5")
            waitForText("4 · The Longest Wave marked as watched")
            onNodeWithText("Undo").performClick()
            waitForText("Resume S2 E4 · 18 min left")
        }

    @Test
    fun `a whole series is marked, and undo works after leaving the page`() =
        onPhone("hero-action-1") {
            waitForText("Resume S2 E4 · 18 min left")
            onNode(hasAnyAncestor(hasTestTag("details-more")) and hasContentDescription("More options")).performClick()
            waitForText("Mark as watched")
            onNodeWithText("Mark as watched").performClick()
            // Everything was seen and nothing is announced: it starts again.
            waitForText("Play S1 E1")
            press("title-back")
            waitForTag("hero-action")
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { onAllNodesWithTag("details").fetchSemanticsNodes().isEmpty() }
            onNodeWithText("Undo").performClick()
            waitForText("Resume S2 E4")
        }

    @Test
    fun `my list is one press and shows on home`() =
        onPhone("hero-action-1") {
            press("details-my-list")
            waitForIdle()
            press("title-back")
            waitForTag("hero-action")
            onNodeWithTag("stage-scroll").performScrollToNode(hasTestTag("home-my-list-salt"))
            onNodeWithTag("home-my-list-salt").assertExists()
        }

    @Test
    fun `a movie shows its people and trailers`() =
        onPhone("home-continue-ferry") {
            waitForText("Resume · 41 min left")
            onNodeWithTag("title-scroll").performScrollToNode(hasTestTag("details-trailers"))
            onNodeWithTag("details-trailer-sample-0000").assertIsDisplayed()
            onNode(hasText("Ola Brandvik") and hasText("Director")).assertExists()
            onAllNodesWithTag("details-episodes").assertCountEquals(0)
        }

    @Test
    fun `the buttons stay where they are when the details arrive`() {
        hasWatched = false
        runApp(Phone) {
            waitForTag("hero-action")
            useTouch()
            addons.addons.single().delayMillis = 2_000
            openCard("hero-action-1")
            waitForTag("details-loading")
            val before = onNodeWithTag("details-my-list").getUnclippedBoundsInRoot()
            waitForTag("details-more")
            assertEquals(before, onNodeWithTag("details-my-list").getUnclippedBoundsInRoot())
        }
    }

    @Test
    fun `a series nobody can describe says so and tries again`() {
        isBroken = true
        hasWatched = false
        onTv("hero-details") {
            waitForTag("details-failed")
            // There is nothing it could play yet.
            waitUntilFocused("details-my-list")
            onAllNodesWithTag("details-action").assertCountEquals(0)
            isBroken = false
            press(Key.DirectionDown)
            press(Key.Enter)
            waitForText("Play S1 E1")
            waitForTag("details-episode-s1e1")
            onAllNodesWithTag("details-failed").assertCountEquals(0)
        }
    }

    @Test
    fun `a movie plays even if nobody can describe it`() {
        isBroken = true
        onTv("home-continue-ferry") {
            waitForText("Resume · 41 min left")
            waitForTag("details-failed")
            waitUntilFocused("details-action")
        }
    }

    private fun onTv(
        card: String,
        block: suspend SkikoComposeUiTest.() -> Unit,
    ) = runApp(Tv) {
        waitForTag("hero-action")
        useRemote()
        waitUntilFocused("hero-action")
        if (card.startsWith("home-continue")) openPage(card) else openCard(card)
        waitForTag("details")
        block()
    }

    private fun onPhone(
        card: String,
        block: suspend SkikoComposeUiTest.() -> Unit,
    ) = runApp(Phone) {
        waitForTag("hero-action")
        useTouch()
        if (card.startsWith("home-continue")) openPage(card) else openCard(card)
        waitForTag("details-action")
        block()
    }

    private fun SkikoComposeUiTest.press(key: Key) {
        pressKey(key)
        waitForIdle()
    }
}
