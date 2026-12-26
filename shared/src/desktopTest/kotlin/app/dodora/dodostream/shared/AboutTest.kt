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
    fun `without a browser a link becomes a code for the phone`() =
        runApp(Tv) {
            window.hasBrowser = false
            useRemote()
            openAbout("nav")
            waitUntilFocused("about-report")
            onNodeWithTag("about-version").assertTextContains("Version 0.0.1 (0dd0c0de)")
            pressKey(Key.Enter)
            waitUntilFocused("about-Bug")
            pressKey(Key.Enter)
            waitForTag("qr-panel")
            onNodeWithText("github.com/DodoraApp/DodoStream/issues/new").assertExists()
            assertEquals(emptyList(), opened)
            pressBack()
            waitUntilFocused("about-Bug")
        }

    @Test
    fun `with the remote a link opens the browser and the button beside it shows the code`() =
        runApp(Tv) {
            useRemote()
            openAbout("nav")
            waitUntilFocused("about-report")
            pressKey(Key.DirectionDown)
            waitUntilFocused("about-Feature")
            pressKey(Key.DirectionDown)
            waitUntilFocused("about-Discord")
            pressKey(Key.Enter)
            assertEquals(listOf("https://discord.gg/fMSNVmxKfN"), opened)
            pressKey(Key.DirectionRight)
            waitUntilFocused("about-Discord-code")
            pressKey(Key.Enter)
            waitForTag("qr-panel")
            onNodeWithText("discord.gg/fMSNVmxKfN").assertExists()
            assertEquals(1, opened.size)
            pressBack()
            waitUntilFocused("about-Discord-code")
        }

    @Test
    fun `a report about a problem knows the version and the device but not its name`() =
        runApp(Phone) {
            useTouch()
            openAbout("tab")
            press("about-report")
            waitForTag("report-problem-page")
            press("about-Bug")
            assertEquals(
                listOf(
                    "https://github.com/DodoraApp/DodoStream/issues/new?template=bug_report.yml" +
                        "&version=0.0.1%20%280dd0c0de%29&device=Dodo%20Box%20%26%20Co%2C%20Android%2014",
                ),
                opened,
            )
        }

    @Test
    fun `with a finger a link opens the browser`() =
        runApp(Phone) {
            useTouch()
            openAbout("tab")
            press("about-Discord")
            assertEquals(listOf("https://discord.gg/fMSNVmxKfN"), opened)
            assertTrue(onAllNodes(hasTestTag("about-Discord-code")).fetchSemanticsNodes().isEmpty())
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
