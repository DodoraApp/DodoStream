package app.dodora.dodostream.shared

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.hasTestTag
import app.dodora.dodostream.core.data.testing.AddonReply
import app.dodora.dodostream.core.data.testing.ScriptedAddons
import kotlin.test.Test

/** How a new version of the app looks on TV and phone. */
@OptIn(ExperimentalTestApi::class)
class UpdateScreenshotTest : AppTest() {
    private val releases = ScriptedReleases()
    override val addons = ScriptedAddons(listOf(releases.host))
    override val releasesUrl = ScriptedReleases.URL

    @Test
    fun `the question at the start`() =
        onEveryWindow("update-question", isAsked = true) {
            waitForTag("update-dialog")
        }

    @Test
    fun `the settings announce an update`() =
        onEveryWindow("update-settings") { chrome ->
            press("$chrome-settings")
            waitForText("Update available")
        }

    @Test
    fun `an update waits`() =
        onEveryWindow("update-available") { chrome ->
            openAbout(chrome)
            waitForText("Update to 0.2.0")
        }

    @Test
    fun `an update on its way`() {
        releases.file = AddonReply.File(ByteArray(300_000), silentAfter = 180_000)
        onEveryWindow("update-downloading") { chrome ->
            openAbout(chrome)
            press("about-update")
            waitForText("60%")
        }
    }

    private fun SkikoComposeUiTest.openAbout(chrome: String) {
        press("$chrome-settings")
        waitForTag("settings-about")
        press("settings-about")
        waitForTag("settings-about-page")
        if (chrome == "nav") waitUntilFocused("about-update")
    }

    private fun onEveryWindow(
        name: String,
        isAsked: Boolean = false,
        prepare: suspend SkikoComposeUiTest.(chrome: String) -> Unit,
    ) {
        for ((window, size, chrome) in listOf(Triple("tv", Tv, "nav"), Triple("phone", Phone, "tab"))) {
            show(size) {
                if (chrome == "tab") useTouch() else useRemote()
                if (!isAsked) {
                    waitForTag("update-dialog")
                    click("Later")
                    waitUntil(timeoutMillis = PATIENCE_MILLIS) { onAllNodes(hasTestTag("update-dialog")).fetchSemanticsNodes().isEmpty() }
                }
                prepare(chrome)
                assertScreenshot("$window/$name")
            }
        }
    }

    private fun show(
        size: Size,
        block: suspend SkikoComposeUiTest.() -> Unit,
    ) {
        runApp(size, density = 2f, block = block)
        forgetEverything()
    }
}
