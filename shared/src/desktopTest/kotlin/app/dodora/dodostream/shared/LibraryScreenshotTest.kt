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
import androidx.compose.ui.test.isFocused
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

/** How My List and the history look. */
@OptIn(ExperimentalTestApi::class)
class LibraryScreenshotTest : WindowScreenshotTest() {
    @Test
    fun `the tabs of the library in German, where a name has two words`() =
        onEveryWindow("library-german") { window ->
            GlobalContext.get().get<ProfileStore>().setLanguage(ProfileId(1), AppLanguage.German)
            if (window.touch) useTouch() else useRemote()
            press("${window.chrome}-library")
            waitForText("Titel entdecken")
            if (!window.touch) {
                waitUntil(timeoutMillis = PATIENCE_MILLIS) {
                    onAllNodes(isFocused() and hasText("Titel entdecken")).fetchSemanticsNodes().isNotEmpty()
                }
            }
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
}
