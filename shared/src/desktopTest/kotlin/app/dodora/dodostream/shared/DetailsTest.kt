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
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import app.dodora.dodostream.core.data.settings.SettingsStore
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
    private var seasonPosters = Cinema.SeasonPosters.None

    private var hasSimilar = false
    private var similarFilms = listOf("thunder", "glasshouse", "kite")
    private var similarSeries = listOf("moth", "engine")
    private var asksTrakt: Boolean? = null
    override var traktClientId: String? = null
    private val likes = Cinema.similar({ similarFilms }, { similarSeries })
    private val similarRequests get() = requests.filter { "/similar=" in it }
    private val traktRequests get() = requests.filter { "api.trakt.tv" in it }
    private val relatedRequests get() = traktRequests.filter { "/related" in it }

    override val addons by lazy {
        ScriptedAddons(
            listOfNotNull(
                likes.takeIf { hasSimilar },
                Cinema.trakt().takeIf { traktClientId != null },
                Cinema.addon(
                    hasImdbIds = traktClientId != null,
                    isSilentAbout = { it == "meta" && isBroken },
                    moreText = { moreText },
                    isRich = isRich,
                    isExtended = { isExtended },
                    webTrailer = { webTrailer },
                    seasonPosters = { seasonPosters },
                ),
            ),
        )
    }

    private var hasWatched = true

    override suspend fun prepare() {
        val koin = GlobalContext.get()
        install(ProfileId(1), "cinema")
        if (hasSimilar) install(ProfileId(1), "likes")
        asksTrakt?.let { koin.get<SettingsStore>().setAsksTrakt(it) }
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
    fun `the poster of the chosen season is the background while the episodes are in use`() {
        seasonPosters = Cinema.SeasonPosters.First
        onTv("hero-details") {
            waitForTag("details-episode-s2e4")
            onAllNodesWithTag("season-art").assertCountEquals(0)
            press(Key.DirectionDown)
            waitUntilFocused("details-seasons")
            press(Key.DirectionLeft)
            press(Key.Enter)
            waitForTag("season-art")
            val window = onRoot().getUnclippedBoundsInRoot()
            val art = onNodeWithTag("season-art").getUnclippedBoundsInRoot()
            assertEquals(window.top, art.top)
            assertEquals(window.right, art.right)
            assertEquals(window.bottom, art.bottom)
            assertEquals(window.width * 0.6f, art.width)
            press(Key.DirectionUp)
            waitUntilFocused("details-action")
            onAllNodesWithTag("season-art").assertCountEquals(0)
        }
    }

    @Test
    fun `the background stays while the menu of the season is open`() {
        seasonPosters = Cinema.SeasonPosters.Both
        onTv("hero-details") {
            waitForTag("details-episode-s2e4")
            press(Key.DirectionDown)
            waitUntilFocused("details-seasons")
            repeat(2) { press(Key.DirectionRight) }
            waitUntilFocused("details-season-more")
            press(Key.Enter)
            waitForText("Mark season as watched")
            onAllNodesWithTag("season-art").assertCountEquals(1)
        }
    }

    @Test
    fun `the poster of a season takes no room`() {
        val heights =
            listOf(Cinema.SeasonPosters.None, Cinema.SeasonPosters.Both).map { posters ->
                seasonPosters = posters
                var height = 0.dp
                onTv("hero-details") {
                    waitForTag("details-episode-s2e4")
                    press(Key.DirectionDown)
                    waitUntilFocused("details-seasons")
                    onAllNodesWithTag("season-art").assertCountEquals(if (posters == Cinema.SeasonPosters.None) 0 else 1)
                    height = onNodeWithTag("details-episodes").getUnclippedBoundsInRoot().height
                }
                forgetEverything()
                height
            }
        assertEquals(heights.first(), heights.last())
    }

    @Test
    fun `with touch the poster comes once the episodes have scrolled up`() {
        seasonPosters = Cinema.SeasonPosters.Both
        runApp(TabletLandscape) {
            waitForTag("hero-action")
            useTouch()
            openCard("hero-action-1")
            waitForTag("details-episode-s2e4")
            onAllNodesWithTag("season-art").assertCountEquals(0)
            onNodeWithTag("title-scroll").performTouchInput { swipeUp(startY = bottom * 0.9f, endY = bottom * 0.4f) }
            waitForTag("season-art")
        }
    }

    @Test
    fun `a narrow window has no poster of a season`() {
        seasonPosters = Cinema.SeasonPosters.Both
        onPhone("hero-action-1") {
            waitForTag("details-episode-s2e4")
            onNodeWithTag("title-scroll").performScrollToNode(hasTestTag("details-episodes"))
            onNodeWithTag("title-scroll").performTouchInput { swipeUp(startY = centerY, endY = top) }
            waitForIdle()
            onAllNodesWithTag("season-art").assertCountEquals(0)
        }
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

    @Test
    fun `similar titles come from an add-on, asked once the row is near, and a card is found again`() {
        hasSimilar = true
        onTv("hero-details") {
            waitForTag("details-episode-s2e4")
            mainClock.advanceTimeBy(5_000)
            waitForIdle()
            assertEquals(emptyList(), similarRequests, "nobody is asked with the page")

            repeat(5) { press(Key.DirectionDown) }
            waitForTag("details-related-moth")
            press(Key.DirectionDown)
            waitUntilFocused("details-related-moth")
            press(Key.DirectionRight)
            waitUntilFocused("details-related-engine")
            assertEquals(listOf("https://likes.test/catalog/series/like/similar=salt.json"), similarRequests)

            press(Key.Enter)
            waitUntilFocused("details-action")
            // Longer than the page behind keeps its flows going.
            mainClock.advanceTimeBy(20_000)
            pressBack()
            waitUntilFocused("details-related-engine")
            assertEquals(1, similarRequests.size)
        }
    }

    @Test
    fun `a row that still loads holds no focus, and takes it once its cards are there`() {
        hasSimilar = true
        likes.delayMillis = 6_000
        onTv("home-continue-ferry") {
            waitForTag("details-people")
            waitUntilFocused("details-action")
            press(Key.DirectionDown)
            waitForTag("details-related-loading")
            onNodeWithText("Similar titles").assertExists()
            repeat(3) { press(Key.DirectionDown) }
            waitUntilFocused("details-trailers")
            val loading = onNodeWithTag("details-related-loading").getUnclippedBoundsInRoot()
            mainClock.advanceTimeBy(20_000)
            waitForTag("details-related-thunder")
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { isAbsent("details-related-loading") }
            val loaded = onNodeWithTag("details-related").getUnclippedBoundsInRoot()
            assertEquals(loading.height, loaded.height, "the cards take the room that was kept for them")
            press(Key.DirectionDown)
            waitUntilFocused("details-related")
        }
    }

    @Test
    fun `without similar titles anywhere the row goes, and focus stays`() {
        hasSimilar = true
        similarFilms = emptyList()
        likes.delayMillis = 6_000
        onTv("home-continue-ferry") {
            waitForTag("details-people")
            waitUntilFocused("details-action")
            repeat(4) { press(Key.DirectionDown) }
            waitForTag("details-related-loading")
            waitUntilFocused("details-trailers")
            mainClock.advanceTimeBy(20_000)
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { isAbsent("details-related-loading") }
            waitUntilFocused("details-trailers")
            assertTrue(isAbsent("details-related"))
        }
    }

    @Test
    fun `before an answer to Trakt an add-on fills the row, and the question leaves it out`() {
        hasSimilar = true
        traktClientId = "app"
        onTv("home-continue-ferry") {
            waitForTag("details-people")
            onNodeWithTag("title-scroll").performScrollToNode(hasTestTag("details-related"))
            waitForTag("details-related-thunder")
            onNodeWithTag("title-scroll").performScrollToNode(hasTestTag("details-extras-offer"))
            onNodeWithText("Show ratings and film series?").assertExists()
            press("offer-accept")
            waitForTag("extras-dialog")
            onNodeWithText("Ratings, network and status, and film series. You need no account.").assertExists()
            assertEquals(emptyList(), traktRequests)
        }
    }

    @Test
    fun `after a no to Trakt an add-on fills the row, and the line about it leaves it out`() {
        hasSimilar = true
        traktClientId = "app"
        asksTrakt = false
        onTv("home-continue-ferry") {
            waitForTag("details-people")
            onNodeWithTag("title-scroll").performScrollToNode(hasTestTag("details-related"))
            waitForTag("details-related-thunder")
            onNodeWithTag("title-scroll").performScrollToNode(hasTestTag("details-extras-off"))
            onNodeWithText("Ratings and film series from Trakt are off").assertExists()
            assertEquals(emptyList(), traktRequests)
        }
    }

    @Test
    fun `with titles from an add-on Trakt is not asked for similar ones, and no film stands twice`() {
        hasSimilar = true
        similarFilms = listOf(Cinema.imdbOf("carto"), "thunder")
        traktClientId = "app"
        asksTrakt = true
        onTv("home-continue-ferry") {
            waitForTag("title-ratings")
            onNodeWithTag("title-scroll").performScrollToNode(hasTestTag("details-related"))
            waitForTag("details-related-thunder")
            waitForTag("details-collection")
            assertTrue(isAbsent("details-related-${Cinema.imdbOf("carto")}"))
            assertEquals(emptyList(), relatedRequests)
            assertEquals(1, similarRequests.size)
        }
    }

    @Test
    fun `Trakt fills the row when the add-ons have nothing and it may be asked`() {
        hasSimilar = true
        similarFilms = emptyList()
        traktClientId = "app"
        asksTrakt = true
        onTv("home-continue-ferry") {
            waitForTag("title-ratings")
            assertEquals(emptyList(), similarRequests)
            onNodeWithTag("title-scroll").performScrollToNode(hasTestTag("details-related"))
            waitForTag("details-related-${Cinema.imdbOf("thunder")}")
            assertEquals(1, similarRequests.size)
            assertEquals(1, relatedRequests.size)
        }
    }

    @Test
    fun `a yes on the page brings the row of Trakt when the add-ons have nothing`() {
        hasSimilar = true
        similarFilms = emptyList()
        traktClientId = "app"
        onPhone("home-continue-ferry") {
            waitForTag("details-people")
            onNodeWithTag("title-scroll").performScrollToNode(hasTestTag("details-extras-offer"))
            onNodeWithText("Show ratings and film series?").assertExists()
            press("offer-accept")
            waitForTag("extras-dialog")
            onNode(hasClickAction() and hasText("Turn on") and hasAnyAncestor(hasTestTag("extras-dialog"))).performClick()
            waitForTag("title-ratings")
            onNodeWithTag("title-scroll").performScrollToNode(hasTestTag("details-related"))
            waitForTag("details-related-${Cinema.imdbOf("thunder")}")
        }
    }

    private fun SkikoComposeUiTest.isAbsent(tag: String) = onAllNodesWithTag(tag).fetchSemanticsNodes().isEmpty()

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
