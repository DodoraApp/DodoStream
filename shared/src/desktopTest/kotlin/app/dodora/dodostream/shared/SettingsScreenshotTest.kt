package app.dodora.dodostream.shared

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.requestFocus
import app.dodora.dodostream.core.data.addons.AddonStore
import app.dodora.dodostream.core.data.remote.RemotePhone
import app.dodora.dodostream.core.data.settings.SettingsStore
import app.dodora.dodostream.core.model.AddonId
import app.dodora.dodostream.core.model.ProfileId
import kotlinx.coroutines.flow.first
import org.koin.core.context.GlobalContext
import kotlin.test.Test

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
    fun `the settings of playback on the device`() =
        onEveryWindow("settings-device-playback") { window ->
            openSettings(window, "device-playback")
            GlobalContext.get().get<SettingsStore>().setMatchesFrameRate(true)
            rest()
        }

    @Test
    fun `the online services of the device`() {
        withTrakt = true
        onEveryWindow("settings-online") { window ->
            openSettings(window, "online")
            rest()
        }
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
    fun `the code for the phone`() = remotePage("settings-remote", RemotePhone.Invited("482913"), "remote-code")

    @Test
    fun `the connected phone`() = remotePage("settings-remote-connected", RemotePhone.Connected, "remote-disconnect")

    private fun remotePage(
        name: String,
        phone: RemotePhone,
        tag: String,
    ) = onWindows(Windows.filter { !it.touch }, name) { window ->
        useScriptedPhone(phone)
        openSettings(window, "remote")
        waitForTag(tag)
    }

    @Test
    fun about() =
        onEveryWindow("settings-about") { window ->
            openSettings(window, "about")
            if (!window.touch) waitUntilFocused("about-report")
        }

    @Test
    fun `a link of About`() =
        // A finger opens the browser instead.
        onEveryWindow("about-code", touch = false) { window ->
            openSettings(window, "about")
            press("about-report")
            waitForTag("report-problem-page")
            press("about-Bug-code")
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
        // The page shows for how many hours the add-on has been offline, and on a slow computer the clock runs ahead.
        stoppedAt = NOW_MILLIS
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
