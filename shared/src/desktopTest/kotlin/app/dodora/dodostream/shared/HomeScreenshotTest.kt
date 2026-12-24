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

/** How Home looks: its stage, its rows and how they are edited. */
@OptIn(ExperimentalTestApi::class)
class HomeScreenshotTest : WindowScreenshotTest() {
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
}
