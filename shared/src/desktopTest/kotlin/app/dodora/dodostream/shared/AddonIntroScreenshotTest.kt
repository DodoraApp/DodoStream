package app.dodora.dodostream.shared

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SkikoComposeUiTest
import app.dodora.dodostream.core.data.addons.AddonLinks
import app.dodora.dodostream.core.model.ProfileId
import org.koin.core.context.GlobalContext
import kotlin.test.Test

/** How the places of add-ons, their short guide and a link from a website look. */
@OptIn(ExperimentalTestApi::class)
class AddonIntroScreenshotTest : WindowScreenshotTest() {
    private fun SkikoComposeUiTest.openAddons(window: Window) {
        if (window.touch) useTouch() else useRemote()
        press("${window.chrome}-settings")
        waitForTag("settings-addons")
        press("settings-addons")
        waitForTag("addons")
    }

    @Test
    fun `the add-ons page shows what is missing`() =
        onEveryWindow("addons-places") { window ->
            install(ProfileId(1), "streams")
            openAddons(window)
            waitForTag("addon-places")
            if (!window.touch) waitUntilFocused("addon-1")
        }

    @Test
    fun `the help to add-ons over the new add-on panel`() =
        onEveryWindow("addon-help") { window ->
            openAddons(window)
            press("addon-new")
            waitForTag("setup-addon-address")
            press("addon-help-open")
            waitForTag("addon-help")
            if (!window.touch) waitUntilFocused("addon-help-done")
        }

    @Test
    fun `a link from a website asks before installing`() =
        onEveryWindow("addon-link") { window ->
            if (window.touch) useTouch() else useRemote()
            waitForTag("home-install")
            GlobalContext.get().get<AddonLinks>().open("stremio://main.test/manifest.json")
            waitForTag("addon-link")
            waitForText("Install main?")
            if (!window.touch) waitUntilFocused("addon-link-install")
        }
}
