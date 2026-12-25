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

/** How the setup and the profiles look. */
@OptIn(ExperimentalTestApi::class)
class ProfilesScreenshotTest : WindowScreenshotTest() {
    @Test
    fun `setup, the name`() =
        onEveryWindow("setup-name", people = emptyList()) { window ->
            waitForTag("profile-form")
            if (window.name == "tablet") useTouch() else useRemote()
            if (window.name != "tablet") waitUntilFocused("profile-form-name")
        }

    @Test
    fun `setup, an address without an add-on`() =
        onEveryWindow("setup-addon", people = emptyList()) { window ->
            waitForTag("profile-form")
            if (window.name == "tablet") useTouch()
            field("profile-form-name").performTextInput("Mia")
            press("profile-form-confirm")
            waitForTag("setup-addon")
            field("setup-addon-address").performTextInput("https://nothing.invalid/manifest.json")
            press("setup-addon-add")
            waitUntil(
                timeoutMillis = PATIENCE_MILLIS,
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
    fun `the choice of the language`() =
        onEveryWindow("profile-language") { window ->
            GlobalContext.get().get<ProfileStore>().setLanguage(ProfileId(1), AppLanguage.Romanian)
            openSettings(window, "profile")
            press("profile-language")
            waitForTag("profile-language-10")
            if (!window.touch) waitUntilFocused("profile-language-10")
        }

    @Test
    fun `the choice of the theme`() =
        onEveryWindow("profile-theme") { window ->
            openSettings(window, "profile")
            press("profile-theme")
            waitForTag("profile-theme-0")
            if (!window.touch) waitUntilFocused("profile-theme-0")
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
            waitUntil(
                timeoutMillis = PATIENCE_MILLIS,
            ) { onAllNodes(hasText("Demasiadas", substring = true)).fetchSemanticsNodes().isNotEmpty() }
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
}
