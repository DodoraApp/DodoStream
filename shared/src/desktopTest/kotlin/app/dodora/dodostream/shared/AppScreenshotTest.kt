package app.dodora.dodostream.shared

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasRequestFocusAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.swipeLeft
import app.dodora.dodostream.core.data.addons.AddonStore
import app.dodora.dodostream.core.data.db.UserStore
import app.dodora.dodostream.core.data.home.HomeLayoutStore
import app.dodora.dodostream.core.data.library.JournalRepository
import app.dodora.dodostream.core.data.platform.AppChannel
import app.dodora.dodostream.core.data.profile.ProfileStore
import app.dodora.dodostream.core.data.settings.SettingsStore
import app.dodora.dodostream.core.data.testing.LineUps
import app.dodora.dodostream.core.data.testing.ScriptedAddons
import app.dodora.dodostream.core.model.AddonId
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.attempts.StreamFailure
import app.dodora.dodostream.core.model.chapters.ChapterMark
import app.dodora.dodostream.core.model.rules.HomeRowId
import app.dodora.dodostream.core.model.settings.AppLanguage
import app.dodora.dodostream.core.model.settings.PlaybackSettings
import app.dodora.dodostream.core.model.tracks.AudioTrack
import app.dodora.dodostream.core.model.tracks.SubtitleOption
import app.dodora.dodostream.shared.feature.player.SimulatedStream
import app.dodora.dodostream.shared.language.DeviceLocale
import kotlinx.coroutines.flow.first
import org.koin.core.context.GlobalContext
import org.koin.core.context.stopKoin
import java.awt.image.BufferedImage
import java.util.Locale
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** How the frame of the app looks on TV, tablet and phone. */
@OptIn(ExperimentalTestApi::class)
class AppScreenshotTest : AppTest() {
    @AfterTest
    fun restoreLocale() = Locale.setDefault(DeviceLocale)

    override val addons =
        ScriptedAddons(
            listOf(LineUps.main(), LineUps.overlap(), LineUps.streams(), Cinema.addon()) + StreamAddons.all() + StreamAddons.chorus(),
        )

    /** Home has something to show; everywhere else it only stands behind what the picture is about. */
    private var withCinema = false
    private var withStreams = false
    private var withSubtitles = false
    private var withMyList = false
    private var withHistory = false
    private var withDownloads = false

    override suspend fun prepare() {
        if (!withCinema) return
        val koin = GlobalContext.get()
        install(ProfileId(1), "cinema")
        if (withStreams) install(ProfileId(1), *StreamAddons.all().map { it.name }.toTypedArray())
        if (withSubtitles) {
            install(ProfileId(1), "chorus")
            koin.get<ProfileStore>().load()
            koin.get<SettingsStore>().changePlayback { PlaybackSettings(audioLanguages = listOf("en"), subtitleLanguages = listOf("en")) }
        }
        if (withDownloads) Cinema.fillDownloads(ProfileId(1), koin.get(), koin.get(), downloads.directory)
        if (withHistory) {
            Cinema.fillHistory(ProfileId(1), koin.get(), koin.get(), NOW_MILLIS)
        } else if (withMyList) {
            Cinema.fillMyList(ProfileId(1), koin.get(), koin.get(), NOW_MILLIS)
        } else {
            Cinema.watch(ProfileId(1), koin.get(), koin.get(), NOW_MILLIS)
        }
    }

    @Test
    fun home() {
        withCinema = true
        onEveryWindow("home") {
            waitForTag("hero-action")
            if (it.name == "tv") useRemote() else useTouch()
        }
    }

    @Test
    fun `home on a tv, from the hero to the rows`() {
        withCinema = true
        runApp(Tv, density = SCREENSHOT_DENSITY) {
            useRemote()
            waitUntilFocused("hero-action")
            pressKeys(Key.DirectionRight, times = 2)
            waitUntilFocused("hero-dots")
            pressKeys(Key.DirectionDown, times = 3)
            assertScreenshot("tv/home-poor-data")
            pressKeys(Key.DirectionDown)
            assertScreenshot("tv/home-bright")
            pressKeys(Key.Enter)
            pressKeys(Key.DirectionDown)
            rest()
            assertScreenshot("tv/home-rows-continue")
            pressKeys(Key.DirectionDown)
            pressKeys(Key.DirectionRight)
            rest()
            assertScreenshot("tv/home-rows")
            pressKeys(Key.DirectionRight, times = 3)
            rest()
            assertScreenshot("tv/home-rows-poor-data")
        }
    }

    @Test
    fun `the navigation with focus shows its labels over the content`() {
        withCinema = true
        runApp(Tv, density = SCREENSHOT_DENSITY) {
            useRemote()
            waitUntilFocused("hero-action")
            pressKeys(Key.DirectionLeft)
            waitUntilFocused("nav-home")
            assertScreenshot("tv/navigation")
        }
    }

    @Test
    fun `home on a phone, scrolled and with a poor title`() {
        withCinema = true
        runApp(Phone, density = SCREENSHOT_DENSITY) {
            waitForTag("hero-action")
            useTouch()
            repeat(3) {
                onNodeWithTag("stage-touch-hero").performTouchInput { swipeLeft() }
                waitForIdle()
            }
            assertScreenshot("phone/home-poor-data")
            onNodeWithTag("stage-scroll").performScrollToIndex(2)
            waitForIdle()
            assertScreenshot("phone/home-scrolled")
        }
    }

    @Test
    fun `the actions of a row`() {
        withCinema = true
        onEveryWindow("home-row-menu") {
            waitForTag("hero-action")
            if (it.name == "tv") {
                useRemote()
                waitUntilFocused("hero-action")
                pressKeys(Key.DirectionDown)
                onAllNodes(isRoot())[0].performKeyInput { keyDown(Key.Enter) }
                mainClock.advanceTimeBy(1_000)
                waitForIdle()
                onAllNodes(isRoot())[0].performKeyInput { keyUp(Key.Enter) }
                waitForText("Adjust row")
                pressKeys(Key.DirectionDown, times = 3)
                pressKeys(Key.Enter)
            } else {
                useTouch()
                onNode(hasAnyAncestor(hasTestTag("home-continue-menu")) and hasClickAction())
                    .performSemanticsAction(SemanticsActions.OnClick)
            }
            waitForText("Move down")
        }
    }

    @Test
    fun `editing Home`() {
        withCinema = true
        onEveryWindow("home-edit") {
            openEditHome(it)
        }
    }

    @Test
    fun `renaming a row of Home`() {
        withCinema = true
        onEveryWindow("home-rename") {
            openEditHome(it)
            if (it.name == "tv") {
                pressKeys(Key.Enter)
                waitForText("Rename")
                pressKeys(Key.DirectionDown, times = 2)
                pressKeys(Key.Enter)
            } else {
                onNodeWithTag("edit-row-continue").performClick()
                waitForText("Rename")
                onNodeWithText("Rename").performClick()
            }
            waitForTag("rename-row-name")
        }
    }

    @Test
    fun `titles removed from Continue Watching`() {
        withCinema = true
        onEveryWindow("home-removed-titles") {
            val journal = GlobalContext.get().get<JournalRepository>()
            // A minute between them, or the order in the panel depends on how fast the computer is.
            journal.continueWatching(ProfileId(1)).first().take(3).forEachIndexed { minute, item ->
                stoppedAt = NOW_MILLIS + minute * 60_000L
                journal.hide(item.title.id)
            }
            stoppedAt = null
            openEditHome(it)
            onNodeWithTag("edit-row-continue").performSemanticsAction(SemanticsActions.OnClick)
            waitForText("Removed titles")
            onNodeWithText("Removed titles").performSemanticsAction(SemanticsActions.OnClick)
            waitForTag("removed-titles")
            onNodeWithTag("removed-ferry").performSemanticsAction(SemanticsActions.OnClick)
            waitForText("Back in Continue Watching")
        }
    }

    /** With one row renamed and one hidden. */
    private suspend fun SkikoComposeUiTest.openEditHome(window: Window) {
        val layouts = GlobalContext.get().get<HomeLayoutStore>()
        layouts.rename(ProfileId(1), HomeRowId(Cinema.SERIES, AddonId(1)), "Our evening shows")
        val _ = layouts.show(ProfileId(1), listOf(HomeRowId(Cinema.MOVIES, AddonId(1))), isShown = false)
        waitForTag("hero-action")
        val list = if (window.name == "tv") "stage-rows" else "stage-scroll"
        if (window.name == "tv") useRemote() else useTouch()
        waitForIdle()
        if (window.name == "tv") {
            waitUntilFocused("hero-action")
            pressKeys(Key.DirectionDown, times = 4)
            waitUntilFocused("home-edit")
            pressKeys(Key.Enter)
        } else {
            onNodeWithTag(list).performScrollToNode(hasTestTag("home-edit"))
            onNodeWithTag("home-edit").performClick()
        }
        waitForTag("edit-home")
        waitForIdle()
    }

    @Test
    fun `the page of a series`() {
        withCinema = true
        onEveryWindow("details-series") {
            openDetails(it)
            waitForTag("details-episode-s2e4")
        }
    }

    @Test
    fun `the page of a series, further down`() {
        withCinema = true
        onEveryWindow("details-episodes") { window ->
            openDetails(window)
            waitForTag("details-episode-s2e4")
            if (window.touch) {
                onNodeWithTag("title-scroll").performScrollToNode(hasTestTag("details-trailers"))
            } else {
                pressKeys(Key.DirectionDown, times = 2)
            }
        }
    }

    @Test
    fun `people and trailers of a movie`() {
        withCinema = true
        onEveryWindow("details-people") { window ->
            openDetails(window, "home-continue-ferry")
            waitForTag("details-people")
            if (!window.touch) pressKeys(Key.DirectionDown)
        }
    }

    @Test
    fun `the page of a title the add-on knows little about`() {
        withCinema = true
        onEveryWindow("details-poor-data") { openDetails(it, "home-${Cinema.SERIES}-account") }
    }

    @Test
    fun `the streams of an episode`() {
        withCinema = true
        withStreams = true
        onEveryWindow("streams") { window ->
            openDetails(window)
            waitForText("Resume S2 E4 · 18 min left")
            press("details-action")
            waitForText("Lantern\n4K HDR")
        }
    }

    @Test
    fun `the player with its controls and while it looks for a stream that plays`() {
        // The player shows the time of day.
        stoppedAt = NOW_MILLIS
        withCinema = true
        withStreams = true
        videos["https://files.test/2160"] = SimulatedStream.Fails(StreamFailure.Refused)
        videos["https://files.test/1080"] =
            SimulatedStream.Plays(
                pictureAfterMs = 3_000,
                chapters =
                    listOf("Intro" to 0L, "The Signal" to 90L, "Low Water" to 1_100L, "The Longest Wave" to 3_600L, "Credits" to 6_900L)
                        .map { (title, second) -> ChapterMark(second * 1_000, title = title) },
            )
        listOf("tv" to Tv, "phone" to PhoneLandscape).forEach { (name, size) ->
            forgetEverything()
            engines.clear()
            runApp(size, density = SCREENSHOT_DENSITY) {
                waitForTag("hero-action")
                if (name == "tv") useRemote() else useTouch()
                openCard(if (name == "tv") "hero-details" else "hero-action-1")
                waitForText("Resume S2 E4 · 18 min left")
                press("details-action")
                waitForText("Lantern\n4K HDR")
                click("Lantern\n4K HDR")
                waitUntil(timeoutMillis = 30_000) { engines.lastOrNull()?.opened?.size == 2 }
                waitForText("Stream 2")
                assertScreenshot("$name/player-opening")
                waitUntil(timeoutMillis = 30_000) {
                    engines
                        .last()
                        .state.value.isMoving
                }
                val engine = engines.last()
                // In this order, because pausing saves the position.
                engine.seekTo(1_234_000)
                engine.pause()
                waitForTag("player-picture")
                if (name == "tv") {
                    waitUntilFocused("player-picture")
                    pressKey(Key.DirectionUp)
                } else {
                    onNodeWithTag("player-picture").performTouchInput { click(center) }
                }
                waitForTag("player-bar")
                rest()
                if (name == "tv") {
                    pressKey(Key.DirectionUp)
                    waitUntilFocused("player-bar")
                    rest()
                }
                assertScreenshot("$name/player-controls")
                if (name == "tv") {
                    for (button in listOf("captions", "back", "play", "forward", "episodes", "next", "streams", "more")) {
                        onNode(hasClickAction() and (hasTestTag("player-$button") or hasAnyAncestor(hasTestTag("player-$button"))))
                            .requestFocus()
                        rest()
                        assertScreenshot("$name/player-focus-$button")
                    }
                }
                onNode(hasClickAction() and hasAnyAncestor(hasTestTag("player-more"))).performSemanticsAction(SemanticsActions.OnClick)
                waitForText("Fill screen")
                rest()
                assertScreenshot("$name/player-more")
                click("Fill screen")
                rest()
                assertScreenshot("$name/player-fill")
                chooseMore("Show whole picture")
                chooseMore("Statistics")
                waitForTag("player-statistics-values")
                rest()
                assertScreenshot("$name/player-statistics")
                chooseMore("Statistics")
                rest()
                press("player-episodes")
                waitForTag("episodes-list")
                if (name == "tv") waitUntilFocused("episodes-s2e4")
                // The position is saved beside the picture.
                waitForText("1 h 40 min left")
                rest()
                assertScreenshot("$name/player-episodes")
                pressBack()
                pressBack()
                engine.seekTo(20_000)
                waitForTag("player-skip")
                if (name == "tv") waitUntilFocused("player-skip")
                rest()
                assertScreenshot("$name/player-skip")
                engine.seekTo(6_902_000)
                waitForTag("player-next-now")
                if (name == "tv") waitUntilFocused("player-next-now")
                rest()
                assertScreenshot("$name/player-next")
            }
        }
    }

    @Test
    fun `sound and subtitles over the player`() {
        stoppedAt = NOW_MILLIS
        withCinema = true
        withStreams = true
        withSubtitles = true
        videos["https://files.test/2160"] =
            SimulatedStream.Plays(
                audio =
                    listOf(
                        AudioTrack.of("de", "ger", "Surround 5.1", isDefault = true, channels = 6),
                        AudioTrack.of("fr", "fre", channels = 2),
                    ),
                subtitles = listOf(SubtitleOption.inFile("de", "ger")),
            )
        listOf("tv" to Tv, "phone-landscape" to PhoneLandscape, "phone" to Phone).forEach { (name, size) ->
            forgetEverything()
            engines.clear()
            runApp(size, density = SCREENSHOT_DENSITY) {
                waitForTag("hero-action")
                if (name == "tv") useRemote() else useTouch()
                openCard(if (name == "tv") "hero-details" else "hero-action-1")
                waitForText("Resume S2 E4 · 18 min left")
                press("details-action")
                waitForText("Lantern\n4K HDR")
                click("Lantern\n4K HDR")
                waitForText("The sea was calm that night.")
                engines.last().pause()
                if (name == "tv") {
                    waitUntilFocused("player-picture")
                    pressKey(Key.DirectionUp)
                } else {
                    onNodeWithTag("player-picture").performTouchInput { click(center) }
                }
                waitForTag("player-bar")
                rest()
                assertScreenshot("$name/player-subtitles")
                press("player-captions")
                waitForTag("tracks-list")
                rest()
                assertScreenshot("$name/player-tracks")
                pressBack()
                press("player-audio")
                waitForTag("tracks-list")
                rest()
                assertScreenshot("$name/player-audio")
            }
        }
    }

    @Test
    fun `the tabs of the library in German, where a name has two words`() =
        onEveryWindow("library-german") { window ->
            GlobalContext.get().get<ProfileStore>().setLanguage(ProfileId(1), AppLanguage.German)
            if (window.touch) useTouch() else useRemote()
            press("${window.chrome}-library")
            waitForText("Meine Liste")
            waitForIdle()
        }

    @Test
    fun `my list`() {
        withCinema = true
        withMyList = true
        onEveryWindow("library-my-list") { window ->
            waitForTag("hero-action")
            if (window.touch) useTouch() else useRemote()
            press("${window.chrome}-library")
            waitForTag("my-list-salt")
            if (!window.touch) {
                waitUntilFocused("my-list-salt")
                rest()
            }
        }
    }

    @Test
    fun history() {
        withCinema = true
        withHistory = true
        onEveryWindow("library-history") { openHistory(it) }
    }

    @Test
    fun `history with an open group`() {
        withCinema = true
        withHistory = true
        onEveryWindow("library-history-open") { window ->
            openHistory(window)
            click("3 episodes")
            onNodeWithTag("history").performScrollToNode(hasText("S1 E3 · Low Tide"))
            if (!window.touch) {
                onNode(hasText("S1 E3 · Low Tide") and hasClickAction()).requestFocus()
                rest()
            }
        }
    }

    @Test
    fun `downloads that wait for Wi-Fi`() {
        withCinema = true
        withDownloads = true
        unmetered.value = false
        onTravellingWindows("library-downloads") { window ->
            openDownloads(window)
            waitForTag("downloads")
            onNodeWithTag("downloads").performScrollToNode(hasText("4 episodes", substring = true))
            onNode(hasText("4 episodes", substring = true) and hasClickAction()).performSemanticsAction(SemanticsActions.OnClick)
            waitForText("S1 E1", substring = true)
        }
    }

    @Test
    fun `no downloads`() {
        withCinema = true
        onTravellingWindows("library-downloads-empty") {
            openDownloads(it)
            waitForText("No downloads yet")
        }
    }

    @Test
    fun `the settings of downloads`() {
        withCinema = true
        withDownloads = true
        onTravellingWindows("settings-downloads") { window ->
            waitForTag("hero-action")
            useTouch()
            press("${window.chrome}-settings")
            press("settings-downloads")
            waitForText("After watching")
            waitForText("used", substring = true)
        }
    }

    @Test
    fun `the question after watching a download`() {
        withCinema = true
        withDownloads = true
        // The samples wait, or the queue would look for their streams and ask before the test does.
        unmetered.value = false
        onTravellingWindows("download-watched") {
            waitForTag("hero-action")
            useTouch()
            openPage("home-continue-ferry")
            val before = engines.size
            press("details-action")
            waitUntil(timeoutMillis = 5_000) { engines.size > before && engines.last().opened.isNotEmpty() }
            engines.last().seekTo(7_000_000)
            waitForIdle()
            pressBack()
            waitForText("Delete the download?")
            rest()
        }
    }

    @Test
    fun `episodes without a matching stream`() {
        withCinema = true
        withDownloads = true
        // The samples wait, or the queue would look for their streams and ask before the test does.
        unmetered.value = false
        onTravellingWindows("download-no-match") {
            waitForTag("hero-action")
            useTouch()
            // On a phone the hero has what goes on next.
            if (it.size == Phone) openCard("hero-action-1") else openPage("home-continue-salt")
            waitForTag("details-action")
            GlobalContext.get().get<UserStore>().write<Unit> {
                listOf(6L, 7L).forEach { id -> downloadQueriesQueries.askForStream(id) }
            }
            waitForText("No matching stream")
            rest()
        }
    }

    private fun SkikoComposeUiTest.openDownloads(window: Window) {
        waitForTag("hero-action")
        useTouch()
        press("${window.chrome}-library")
        click("Downloads")
        waitForIdle()
    }

    private fun SkikoComposeUiTest.openHistory(window: Window) {
        waitForTag("hero-action")
        if (window.touch) useTouch() else useRemote()
        press("${window.chrome}-library")
        waitForText("Nothing in My List yet")
        click("History")
        waitForText("Neon Monsoon")
        if (!window.touch) {
            onNode(hasText("Neon Monsoon") and hasClickAction()).requestFocus()
            rest()
        }
    }

    /** Without a [card] the title of the hero. */
    private fun SkikoComposeUiTest.openDetails(
        window: Window,
        card: String? = null,
    ) {
        waitForTag("hero-action")
        if (window.touch) useTouch() else useRemote()
        when {
            card == null -> openCard(if (window.touch) "hero-action-1" else "hero-details")
            card.startsWith("home-continue") -> openPage(card)
            else -> openCard(card)
        }
        waitForTag("details-action")
        if (!window.touch) waitUntilFocused("details-action")
    }

    @Test
    fun `home without an add-on that offers titles`() =
        onEveryWindow("home-empty", AppChannel.Release) {
            waitForTag("home-install")
            if (it.touch) useTouch() else useRemote()
        }

    @Test
    fun `gallery with the active theme focused`() =
        onEveryWindow("gallery") { window ->
            press("${window.chrome}-gallery")
            useRemote()
            onNodeWithTag("gallery-preset-sapphire").requestFocus()
        }

    @Test
    fun panel() =
        onEveryWindow("panel") { window ->
            press("${window.chrome}-gallery")
            onNodeWithTag("gallery-list").performScrollToNode(hasTestTag("gallery-section-overlays"))
            useRemote()
            onNodeWithTag("gallery-open-panel").requestFocus()
            press("gallery-open-panel")
            waitUntilFocused("gallery-panel-push")
        }

    @Test
    fun `setup, the name`() =
        onEveryWindow("setup-name", people = emptyList()) {
            waitForTag("profile-form")
            useRemote()
            waitUntilFocused("profile-form-name")
        }

    @Test
    fun `setup, an address without an add-on`() =
        onEveryWindow("setup-addon", people = emptyList()) {
            waitForTag("profile-form")
            field("profile-form-name").performTextInput("Mia")
            press("profile-form-confirm")
            waitForTag("setup-addon")
            field("setup-addon-address").performTextInput("https://nothing.invalid/manifest.json")
            press("setup-addon-add")
            waitUntil(
                timeoutMillis = 5_000,
            ) { onAllNodes(hasText("No add-on answers", substring = true)).fetchSemanticsNodes().isNotEmpty() }
            onNode(hasTestTag("setup-addon-add") and hasRequestFocusAction()).requestFocus()
        }

    @Test
    fun `the choice of color and symbol`() =
        onEveryWindow("avatar-panel", people = emptyList()) {
            waitForTag("profile-form")
            useRemote()
            onNode(hasAnyAncestor(hasTestTag("profile-form-avatar")) and hasClickAction()).performSemanticsAction(SemanticsActions.OnClick)
            waitUntilFocused("avatar-symbol-cat")
            press("avatar-color-violet")
            press("avatar-symbol-rocket")
        }

    @Test
    fun `who is watching`() =
        onEveryWindow("profile-picker", people = listOf("Mia", "Jonas", "Lena")) {
            useRemote()
            waitUntilFocused("profile-3")
        }

    @Test
    fun `the profile switcher`() =
        onEveryWindow("profile-switcher", people = listOf("Mia", "Jonas", "Lena")) { window ->
            onNode(hasAnyAncestor(hasTestTag("profile-3")) and hasClickAction()).performSemanticsAction(SemanticsActions.OnClick)
            waitForTag("${window.chrome}-home")
            useRemote()
            press("nav-profile")
            waitUntilFocused("switch-2")
        }

    @Test
    fun `a new profile`() =
        onEveryWindow("profile-new") {
            press("nav-profile")
            waitForTag("switch-add")
            press("switch-add")
            waitForTag("profile-form")
            field("profile-form-name").performTextInput("Jonas")
            useRemote()
            onNode(hasTestTag("profile-form-confirm") and hasRequestFocusAction()).requestFocus()
        }

    @Test
    fun `the add-ons and who uses them`() =
        onEveryWindow("addons", people = listOf("Mia", "Jonas", "Lena")) { window ->
            openAddons(window)
            if (window.touch) waitForTag("addons") else waitUntilFocused("addon-1")
        }

    @Test
    fun settings() =
        onEveryWindow("settings") { window ->
            install(ProfileId(1), "main", "overlap", "streams")
            if (window.touch) useTouch() else useRemote()
            press("${window.chrome}-settings")
            waitForTag("settings-addons")
            if (!window.touch) {
                onNodeWithTag("settings-profile").requestFocus()
                waitUntilFocused("settings-profile")
            }
        }

    @Test
    fun `the page of the profile`() =
        onEveryWindow("settings-profile") { window ->
            openSettings(window, "profile")
            if (!window.touch) waitUntilFocused("profile-edit")
        }

    /** The longest texts. */
    @Test
    fun `the page of the profile in another theme and in Portuguese`() =
        onEveryWindow("settings-profile-portuguese") { window ->
            val profiles = GlobalContext.get().get<ProfileStore>()
            profiles.setTheme(ProfileId(1), "amethyst")
            profiles.setLanguage(ProfileId(1), AppLanguage.Portuguese)
            openSettings(window, "profile")
            if (!window.touch) waitUntilFocused("profile-edit")
        }

    @Test
    fun `a first PIN`() =
        onEveryWindow("profile-pin-new") { window ->
            openSettings(window, "profile")
            press("profile-pin")
            waitForTag("pin-panel")
            if (!window.touch) waitUntilFocused("pin-5")
            press("pin-5")
            press("pin-2")
        }

    @Test
    fun `the PIN after too many attempts`() =
        onEveryWindow("profile-pin-pause", people = listOf("Mia", "Jonas")) { window ->
            val profiles = GlobalContext.get().get<ProfileStore>()
            profiles.setPin(ProfileId(2), "1234")
            profiles.setLanguage(ProfileId(2), AppLanguage.Portuguese)
            repeat(3) { profiles.checkPin(ProfileId(2), "0000") }
            if (window.touch) useTouch() else useRemote()
            onNode((hasTestTag("profile-2") or hasAnyAncestor(hasTestTag("profile-2"))) and hasClickAction())
                .performSemanticsAction(SemanticsActions.OnClick)
            waitForTag("pin-panel")
            if (!window.touch) waitUntilFocused("pin-5")
            waitUntil(timeoutMillis = 5_000) { onAllNodes(hasText("Demasiadas", substring = true)).fetchSemanticsNodes().isNotEmpty() }
            // Always the same second, however long the database took.
            while (onAllNodes(hasText("0:20", substring = true)).fetchSemanticsNodes().isEmpty()) {
                mainClock.advanceTimeBy(500)
                waitForIdle()
            }
        }

    /** The longest text. */
    @Test
    fun `the question before the last profile is deleted`() =
        onEveryWindow("profile-delete") { window ->
            GlobalContext.get().get<ProfileStore>().setLanguage(ProfileId(1), AppLanguage.Portuguese)
            openSettings(window, "profile")
            press("profile-delete")
            waitForText("Eliminar Mia?")
            rest()
        }

    @Test
    fun `the settings of playback`() =
        onEveryWindow("settings-playback") { window ->
            openSettings(window, "playback")
            GlobalContext.get().get<SettingsStore>().changePlayback {
                it.copy(
                    startsFirstStream = true,
                    audioLanguages = listOf("ja", "de"),
                )
            }
            waitForText("Japanese, German")
            if (!window.touch) waitUntilFocused("playback-first-stream")
        }

    @Test
    fun `the choice of languages`() =
        onEveryWindow("settings-languages") { window ->
            openSettings(window, "playback")
            GlobalContext.get().get<SettingsStore>().changePlayback { it.copy(subtitleLanguages = listOf("ja", "de")) }
            waitForText("Japanese, German")
            press("playback-subtitles")
            waitForTag("language-ja")
            if (!window.touch) waitUntilFocused("language-ja")
        }

    @Test
    fun `the settings of subtitles`() =
        onEveryWindow("settings-subtitles") { window ->
            openSettings(window, "subtitles")
            waitForTag("subtitles-advanced")
            if (!window.touch) waitUntilFocused("subtitles-preset-0")
        }

    @Test
    fun `the look of subtitles in detail`() =
        onEveryWindow("settings-subtitles-advanced") { window ->
            openSettings(window, "subtitles")
            waitForTag("subtitles-advanced")
            press("subtitles-advanced")
            waitForTag("subtitles-font-0")
            press("subtitles-preset-1")
            waitForTag("subtitles-background-color-0")
            press("subtitles-size-2")
            press("subtitles-text-color-2")
            waitUntil(
                timeoutMillis = 5_000,
            ) { onAllNodes(hasTestTag("subtitles-text-color-2") and isSelected()).fetchSemanticsNodes().isNotEmpty() }
            if (window.touch) {
                onNodeWithTag("subtitles-text-color-2").performScrollTo()
            } else {
                onNodeWithTag("subtitles-text-color-2").requestFocus()
                waitUntilFocused("subtitles-text-color-2")
            }
        }

    @Test
    fun about() =
        onEveryWindow("settings-about") { window ->
            openSettings(window, "about")
            if (!window.touch) waitUntilFocused("about-Bug")
        }

    @Test
    fun `a link of About`() =
        // A finger opens the browser instead.
        onEveryWindow("about-code", touch = false) { window ->
            openSettings(window, "about")
            press("about-Bug")
            waitForTag("qr-panel")
        }

    @Test
    fun licenses() =
        onEveryWindow("licenses") { window ->
            openSettings(window, "about")
            press("about-licenses")
            waitForTag("license-Gpl3")
            if (!window.touch) waitUntilFocused("license-Gpl3")
        }

    @Test
    fun `the text of a license`() =
        onEveryWindow("license-text") { window ->
            openSettings(window, "about")
            press("about-licenses")
            waitForTag("license-Mit")
            press("license-Mit")
            waitForTag("whole-text")
        }

    private fun SkikoComposeUiTest.openSettings(
        window: Window,
        page: String,
    ) {
        if (window.touch) useTouch() else useRemote()
        press("${window.chrome}-settings")
        waitForTag("settings-$page")
        press("settings-$page")
        waitForTag("settings-$page-page")
    }

    @Test
    fun `one add-on`() =
        onEveryWindow("addon-panel", people = listOf("Mia", "Jonas", "Lena")) { window ->
            openAddons(window)
            press("addon-2")
            if (window.touch) waitForTag("addon-user-3") else waitUntilFocused("addon-user-3")
        }

    @Test
    fun `a new add-on`() =
        onEveryWindow("addon-new", people = listOf("Mia", "Jonas", "Lena")) { window ->
            openAddons(window)
            press("addon-new")
            waitForTag("setup-addon-address")
            if (!window.touch) waitUntilFocused("setup-addon-address")
        }

    @Test
    fun `the add-ons of a new profile`() =
        onEveryWindow("profile-addons") {
            install(ProfileId(1), "main", "overlap", "streams")
            press("nav-profile")
            waitForTag("switch-add")
            press("switch-add")
            waitForTag("profile-form")
            field("profile-form-name").performTextInput("Jonas")
            useRemote()
            press("profile-form-confirm")
            waitUntilFocused("profile-addon-1")
        }

    /** Of three add-ons, one does not answer and one is for a single person. */
    private suspend fun SkikoComposeUiTest.openAddons(window: Window) {
        onNode(hasAnyAncestor(hasTestTag("profile-3")) and hasClickAction()).performSemanticsAction(SemanticsActions.OnClick)
        waitForTag("${window.chrome}-home")
        val store = GlobalContext.get().get<AddonStore>()
        install(ProfileId(3), "main", "streams", "overlap")
        store.setUsed(ProfileId(1), AddonId(1), true)
        store.setUsed(ProfileId(2), AddonId(1), true)
        store.setUsed(ProfileId(1), AddonId(2), true)
        checkNotNull(
            userStore,
        ).write { addonQueriesQueries.setFailing(NOW_MILLIS - 2 * 60 * 60_000L, "https://streams.test/manifest.json") }
        if (window.touch) useTouch() else useRemote()
        press("${window.chrome}-settings")
        waitForTag("settings-addons")
        press("settings-addons")
        waitForTag("addon-3")
    }

    @Test
    fun `a moved or missing detail is a difference, anti-aliasing is not`() {
        val image = BufferedImage(200, 100, BufferedImage.TYPE_INT_ARGB)
        val softer = BufferedImage(200, 100, BufferedImage.TYPE_INT_ARGB).apply { setRGB(3, 3, 0x080808) }
        val withLine = BufferedImage(200, 100, BufferedImage.TYPE_INT_ARGB).apply { (0..9).forEach { setRGB(it, 5, 0xFFFFFF) } }
        assertNull(difference(image, softer))
        assertNotNull(difference(image, withLine))
        assertNotNull(difference(image, BufferedImage(100, 100, BufferedImage.TYPE_INT_ARGB)))
    }

    @Test
    fun `on another system only the edges of letters may differ`() {
        val stem = BufferedImage(200, 100, BufferedImage.TYPE_INT_ARGB).apply { column(50, 0xFFFFFF, 0xFFFFFF, 0x404040) }
        val smoother = BufferedImage(200, 100, BufferedImage.TYPE_INT_ARGB).apply { column(50, 0xC0C0C0, 0xFFFFFF, 0x909090) }
        val moved = BufferedImage(200, 100, BufferedImage.TYPE_INT_ARGB).apply { column(53, 0xFFFFFF, 0xFFFFFF, 0x404040) }
        val missing = BufferedImage(200, 100, BufferedImage.TYPE_INT_ARGB)
        assertNotNull(difference(stem, smoother))
        assertNull(difference(stem, smoother, sameLetters = false))
        assertNotNull(difference(stem, moved, sameLetters = false))
        assertNotNull(difference(stem, missing, sameLetters = false))
        assertNotNull(difference(missing, stem, sameLetters = false))
    }

    private fun BufferedImage.column(
        x: Int,
        vararg colors: Int,
    ) = colors.forEachIndexed { index, color -> (0 until height).forEach { y -> setRGB(x + index, y, color) } }

    private fun onEveryWindow(
        name: String,
        channel: AppChannel = AppChannel.Dev,
        people: List<String> = listOf("Mia"),
        touch: Boolean = true,
        prepare: suspend SkikoComposeUiTest.(window: Window) -> Unit,
    ) = onWindows(Windows.filter { touch || !it.touch }, name, channel, people, prepare)

    /** Without the TV, which has no downloads. */
    private fun onTravellingWindows(
        name: String,
        prepare: suspend SkikoComposeUiTest.(window: Window) -> Unit,
    ) = onWindows(Windows.filter { it.size != Tv }, name, prepare = prepare)

    private fun onWindows(
        windows: List<Window>,
        name: String,
        channel: AppChannel = AppChannel.Dev,
        people: List<String> = listOf("Mia"),
        prepare: suspend SkikoComposeUiTest.(window: Window) -> Unit,
    ) {
        windows.forEach { window ->
            runApp(window.size, channel, density = SCREENSHOT_DENSITY, people = people) {
                prepare(window)
                assertScreenshot("${window.name}/$name")
            }
            forgetEverything()
        }
    }

    private fun SkikoComposeUiTest.pressKeys(
        key: Key,
        times: Int = 1,
    ) = repeat(times) {
        pressKey(key)
        waitForIdle()
    }

    /** Long enough on one card for the stage to show it. */
    private fun SkikoComposeUiTest.rest() {
        mainClock.advanceTimeBy(2_000)
        waitForIdle()
    }

    private class Window(
        val name: String,
        val size: Size,
        val chrome: String,
    ) {
        val touch get() = size == Phone
    }

    private companion object {
        const val SCREENSHOT_DENSITY = 2f
        val Windows = listOf(Window("tv", Tv, "nav"), Window("tablet", TabletLandscape, "nav"), Window("phone", Phone, "tab"))
    }
}
