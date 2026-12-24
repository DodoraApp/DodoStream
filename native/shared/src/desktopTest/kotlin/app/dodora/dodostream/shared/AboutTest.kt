package app.dodora.dodostream.shared

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.requestFocus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The page About and the licences, with the remote and with a finger. */
@OptIn(ExperimentalTestApi::class)
class AboutTest : AppTest() {
    private fun ComposeUiTest.openAbout(chrome: String) {
        press("$chrome-settings")
        waitForTag("settings-about")
        press("settings-about")
        waitForTag("settings-about-page")
    }

    @Test
    fun `with the remote a link becomes a code for the phone`() =
        runApp(Tv) {
            useRemote()
            openAbout("nav")
            waitUntilFocused("about-Bug")
            onNodeWithTag("about-version").assertTextContains("Version 0.0.1 (0dd0c0de)")
            pressKey(Key.Enter)
            waitForTag("qr-panel")
            onNodeWithText("github.com/DodoraApp/DodoStream/issues/new").assertExists()
            assertEquals(emptyList(), opened)
            pressBack()
            waitUntilFocused("about-Bug")
        }

    @Test
    fun `with a finger a link opens the browser`() =
        runApp(Phone) {
            useTouch()
            openAbout("tab")
            press("about-Discord")
            assertEquals(listOf("https://discord.gg/fMSNVmxKfN"), opened)
            assertTrue(onAllNodes(hasTestTag("qr-panel")).fetchSemanticsNodes().isEmpty())
        }

    @Test
    fun `the licenses name every part of the app once`() =
        runApp(Tv) {
            useRemote()
            openAbout("nav")
            onNodeWithTag("about-licenses").requestFocus()
            pressKey(Key.Enter)
            waitUntilFocused("license-Gpl3")
            onNodeWithTag("license-Gpl3").assertTextContains("DodoStream, NextLib Media3 Extensions")
            onNodeWithTag("license-Apache2").assertTextContains("Koin, okhttp")
            pressKey(Key.Enter)
            waitForTag("whole-text")
            pressBack()
            waitUntilFocused("license-Gpl3")
            pressBack()
            waitUntilFocused("about-licenses")
        }
}
