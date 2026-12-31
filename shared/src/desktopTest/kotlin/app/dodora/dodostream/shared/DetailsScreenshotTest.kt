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
import androidx.compose.ui.test.swipeUp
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

/** How the page of a title and its streams look. */
@OptIn(ExperimentalTestApi::class)
class DetailsScreenshotTest : WindowScreenshotTest() {
    @Test
    fun `the page of a series`() {
        withCinema = true
        onEveryWindow("details-series") {
            openDetails(it)
            waitForTag("details-episode-s2e4")
        }
    }

    @Test
    fun `the page of a series with all an extended add-on says`() {
        withCinema = true
        withRich = true
        onEveryWindow("details-rich") {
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
    fun `the episodes of a series of an extended add-on`() {
        withCinema = true
        withExtended = true
        onWindows(Windows.filter { it.size == Tv || it.size == Phone }, "details-episodes-rich") { window ->
            openDetails(window)
            waitForTag("details-episode-s2e4")
            if (window.touch) {
                onNodeWithTag("title-scroll").performScrollToNode(hasTestTag("details-episodes"))
                onNodeWithTag("title-scroll").performTouchInput { swipeUp(startY = centerY, endY = centerY * 0.55f) }
            } else {
                pressKeys(Key.DirectionDown, times = 3)
            }
            rest()
        }
    }

    @Test
    fun `the poster of a season behind the page of its episodes`() {
        withCinema = true
        withExtended = true
        seasonPosters = Cinema.SeasonPosters.Both
        // Not on a phone, which has no room for it.
        onEveryWindow("details-season-art", touch = false) { window ->
            openDetails(window)
            waitForTag("details-episode-s2e4")
            // The tablet is higher and reaches the episodes one press earlier.
            pressKeys(Key.DirectionDown, times = if (window.size == Tv) 3 else 2)
            waitUntilFocused("details-episode-s2e4")
            rest()
        }
    }

    @Test
    fun `the people of a series of an extended add-on`() {
        withCinema = true
        withExtended = true
        onWindows(Windows.filter { it.size == Tv || it.size == Phone }, "details-people-rich") { window ->
            openDetails(window)
            waitForTag("details-episode-s2e4")
            if (window.touch) {
                onNodeWithTag("title-scroll").performScrollToNode(hasTestTag("details-trailers"))
            } else {
                pressKeys(Key.DirectionDown, times = 4)
            }
            rest()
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
    fun `a movie with what Trakt adds`() {
        withCinema = true
        withTrakt = true
        asksTrakt = true
        onEveryWindow("details-extras") { window ->
            openDetails(window, "home-continue-ferry")
            waitForTag("details-people")
            rest()
        }
        onEveryWindow("details-extras-rows") { window ->
            openDetails(window, "home-continue-ferry")
            waitForTag("details-people")
            rest()
            showEnd(window, "details-related", downs = 4)
        }
    }

    @Test
    fun `a series with what Trakt adds`() {
        withCinema = true
        withTrakt = true
        asksTrakt = true
        onEveryWindow("details-extras-series") { window ->
            openDetails(window)
            waitForTag("details-episode-s2e4")
            rest()
        }
    }

    @Test
    fun `the similar titles an add-on lists`() {
        withCinema = true
        withSimilar = true
        onWindows(Windows.filter { it.size == Tv || it.size == Phone }, "details-similar") { window ->
            openDetails(window, "home-continue-ferry")
            waitForTag("details-people")
            rest()
            // The row is asked for only once it has come near.
            if (window.touch) {
                onNodeWithTag("title-scroll").performScrollToNode(hasTestTag("details-related"))
            } else {
                pressKeys(Key.DirectionDown, times = 2)
            }
            waitForTag("details-related-thunder")
            if (!window.touch) {
                pressKeys(Key.DirectionDown)
                waitUntilFocused("details-related-thunder")
            } else {
                onNodeWithTag("title-scroll").performScrollToNode(hasTestTag("details-related"))
            }
            rest()
        }
    }

    @Test
    fun `the offer of Trakt`() {
        withCinema = true
        withTrakt = true
        onEveryWindow("details-extras-offer") { window ->
            openDetails(window, "home-continue-ferry")
            waitForTag("details-people")
            rest()
            showEnd(window, "details-extras-offer", downs = 3)
        }
    }

    @Test
    fun `a movie without what Trakt adds`() {
        withCinema = true
        withTrakt = true
        asksTrakt = false
        onEveryWindow("details-extras-off") { window ->
            openDetails(window, "home-continue-ferry")
            waitForTag("details-people")
            rest()
        }
        onEveryWindow("details-extras-off-end") { window ->
            openDetails(window, "home-continue-ferry")
            waitForTag("details-people")
            rest()
            showEnd(window, "details-extras-off", downs = 3)
        }
        onEveryWindow("details-extras-dialog") { window ->
            openDetails(window, "home-continue-ferry")
            waitForTag("details-people")
            rest()
            showEnd(window, "details-extras-off", downs = 3)
            if (window.touch) onNodeWithText("Turn on").performClick() else pressKeys(Key.DirectionCenter)
            waitForTag("extras-dialog")
            rest()
        }
    }

    private fun SkikoComposeUiTest.showEnd(
        window: Window,
        tag: String,
        downs: Int,
    ) {
        if (window.touch) {
            onNodeWithTag("title-scroll").performScrollToNode(hasTestTag(tag))
        } else {
            pressKeys(Key.DirectionDown, times = downs)
        }
        rest()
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
    fun `the streams of an episode with all filters`() {
        withCinema = true
        withStreams = true
        withExtendedStreams = true
        onWindows(Windows.filter { it.size == Tv || it.size == Phone }, "streams-filters") { window ->
            openDetails(window)
            waitForText("Resume S2 E4 · 18 min left")
            press("details-action")
            waitForText("Lantern\n4K HDR")
            press("streams-filter-ready")
            onNode(hasClickAction() and hasAnyAncestor(hasTestTag("streams-filter-sort")))
                .performSemanticsAction(SemanticsActions.OnClick)
            waitForIdle()
            click("Largest first")
            // The end of the row, with the chips of an extended add-on.
            onNodeWithTag("streams-filters").performScrollToNode(hasTestTag("streams-filter-clear"))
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
}
