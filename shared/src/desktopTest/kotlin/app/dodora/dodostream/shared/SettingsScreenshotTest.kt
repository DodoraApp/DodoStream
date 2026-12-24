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

/** How the settings and the add-ons look. */
@OptIn(ExperimentalTestApi::class)
class SettingsScreenshotTest : WindowScreenshotTest() {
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
                timeoutMillis = PATIENCE_MILLIS,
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
}
