package app.dodora.dodostream.shared

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import app.dodora.dodostream.core.data.testing.AddonReply
import app.dodora.dodostream.core.data.testing.ScriptedAddons
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/** A new version of the app: from the question at the start to the installation of the system. */
@OptIn(ExperimentalTestApi::class)
class UpdateTest : AppTest() {
    private val releases = ScriptedReleases()
    override val addons = ScriptedAddons(listOf(releases.host))
    override val releasesUrl = ScriptedReleases.URL

    private fun ComposeUiTest.isAsked() = onAllNodes(hasTestTag("update-dialog")).fetchSemanticsNodes().isNotEmpty()

    private fun ComposeUiTest.answerLater() {
        waitForTag("update-dialog")
        click("Later")
        waitUntil(timeoutMillis = PATIENCE_MILLIS) { !isAsked() }
    }

    private fun ComposeUiTest.openAbout(chrome: String) {
        press("$chrome-settings")
        waitForTag("settings-about")
        press("settings-about")
        waitForTag("settings-about-page")
    }

    @Test
    fun `the question at the start leads to the update, and one press downloads and installs it`() =
        runApp(Tv) {
            useRemote()
            waitForTag("update-dialog")
            onNodeWithText("DodoStream 0.2.0").assertExists()
            onNode(hasText("Open settings") and hasClickAction()).assertIsFocused()
            onNodeWithTag("update-dialog").performKeyInput { pressKey(Key.Enter) }
            waitUntilFocused("about-update")
            onNodeWithTag("about-update").assertTextContains("Update to 0.2.0")
            assertEquals(1, requests.size)
            pressKey(Key.Enter)
            waitForText("Install 0.2.0")
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { updated.isNotEmpty() }
            assertEquals(listOf("DodoStream-0.2.0-universal.apk"), updated)
            // The user said no and thinks again.
            pressKey(Key.Enter)
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { updated.size == 2 }
            assertEquals(2, requests.size)
            pressBack()
            waitForTag("settings-about")
            assertFalse(isAsked())
        }

    @Test
    fun `later means a day later, and the dot stays`() =
        runApp(Phone) {
            useTouch()
            stoppedAt = NOW_MILLIS
            answerLater()
            onNode(hasContentDescription("Update available", substring = true)).assertExists()
            leaveAndReturn()
            assertFalse(isAsked())
            stoppedAt = NOW_MILLIS + 86_400_000
            leaveAndReturn()
            waitForTag("update-dialog")
            pressBack()
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { !isAsked() }
            leaveAndReturn()
            assertFalse(isAsked())
        }

    @Test
    fun `who left the page is not interrupted by the installation`() =
        runApp(Phone) {
            useTouch()
            answerLater()
            openAbout("tab")
            waitForText("Update to 0.2.0")
            releases.host.delayMillis = 5_000
            press("about-update")
            pressBack()
            waitForTag("settings-about")
            openAbout("tab")
            waitForText("Install 0.2.0")
            assertEquals(emptyList(), updated)
        }

    @Test
    fun `a download that breaks off says so and can be repeated`() =
        runApp(Phone) {
            useTouch()
            releases.file = AddonReply.Refuse
            answerLater()
            openAbout("tab")
            press("about-update")
            waitForText("The download broke off")
            releases.file = null
            press("about-update")
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { updated.isNotEmpty() }
        }

    @Test
    fun `a device that cannot install leads to the page of the release`() =
        runApp(Phone) {
            useTouch()
            hasInstaller = false
            answerLater()
            openAbout("tab")
            press("about-update")
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { opened.isNotEmpty() }
            assertEquals(listOf(ScriptedReleases.PAGE), opened)
        }

    @Test
    fun `without a newer version it looks again on request`() {
        releases.version = "0.0.1"
        runApp(Phone) {
            useTouch()
            openAbout("tab")
            waitForText("Up to date")
            onNodeWithText("Look for updates").assertExists()
            releases.version = "0.2.0"
            press("about-update")
            waitForText("Update to 0.2.0")
            // Seen here, so there is nothing to ask on the way back.
            pressBack()
            waitForTag("settings-about")
            assertFalse(isAsked())
        }
    }
}
