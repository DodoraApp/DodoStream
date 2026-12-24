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

/** How downloads look. */
@OptIn(ExperimentalTestApi::class)
class DownloadsScreenshotTest : WindowScreenshotTest() {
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
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { engines.size > before && engines.last().opened.isNotEmpty() }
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
}
