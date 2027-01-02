package app.dodora.dodostream.shared

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.requestFocus
import app.dodora.dodostream.core.data.update.SeenNews
import app.dodora.dodostream.shared.feature.about.AllNews
import app.dodora.dodostream.shared.feature.about.Novelty
import org.koin.core.context.GlobalContext
import org.koin.core.context.stopKoin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/** What is new after an update: the mark on the way to it, and the page. */
@OptIn(ExperimentalTestApi::class)
class NewsTest : AppTest() {
    override var appVersion = "1.3.0"

    /** Whether somebody looked at the news of this version before the app opens. */
    private var isSeen = false

    override suspend fun prepare() {
        if (isSeen) GlobalContext.get().get<SeenNews>().markSeen()
    }

    private fun ComposeUiTest.isMarked() =
        onAllNodes(hasContentDescription("What’s new", substring = true)).fetchSemanticsNodes().isNotEmpty()

    private fun ComposeUiTest.openAbout(chrome: String) {
        press("$chrome-settings")
        waitForTag("settings-about")
        press("settings-about")
        waitForTag("settings-about-page")
    }

    private fun ComposeUiTest.shows(text: String) = onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()

    @Test
    fun `after an update a mark leads to the news, and opening them takes it away`() =
        runApp(Tv) {
            useRemote()
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { isMarked() }
            press("nav-settings")
            waitForTag("settings-about")
            onNodeWithTag("settings-about").assertTextContains("What’s new")
            press("settings-about")
            waitForTag("about-news")
            onNodeWithTag("about-news").assertTextContains("DodoStream 1.3")
            onNodeWithTag("about-news").requestFocus()
            pressKey(Key.Enter)
            waitUntilFocused("news-list")
            onNodeWithText("Collections").assertIsDisplayed()
            pressBack()
            waitUntilFocused("about-news")
            pressBack()
            waitForTag("settings-about")
            onNodeWithTag("settings-about").assertTextContains("1.3.0")
            assertFalse(isMarked())
        }

    @Test
    fun `the remote moves through the news down to the first version and back`() =
        runApp(Tv) {
            useRemote()
            openAbout("nav")
            press("about-news")
            waitUntilFocused("news-list")
            repeat(8) {
                pressKey(Key.DirectionDown)
                waitForIdle()
            }
            onNodeWithText("Each with its own add-ons, color, language and PIN.").assertIsDisplayed()
            repeat(8) {
                pressKey(Key.DirectionUp)
                waitForIdle()
            }
            onNodeWithText("DodoStream 1.3").assertIsDisplayed()
        }

    @Test
    fun `whoever installs the app is led to what it can do`() =
        runApp(Phone, people = emptyList()) {
            useTouch()
            waitForTag("profile-form")
            field("profile-form-name").performTextInput("Mia")
            press("profile-form-confirm")
            waitForTag("setup-addon")
            press("setup-addon-skip")
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { isMarked() }
        }

    @Test
    fun `a patch brings no mark`() {
        isSeen = true
        runApp(Phone) { useTouch() }
        stopKoin()
        isSeen = false
        appVersion = "1.3.1"
        runApp(Phone) {
            useTouch()
            press("tab-settings")
            waitForTag("settings-about")
            onNodeWithTag("settings-about").assertTextContains("1.3.1")
            assertFalse(isMarked())
        }
    }

    @Test
    fun `the news name only what the device can do`() {
        window.smallWindow.available = true
        runApp(Phone) {
            useTouch()
            openAbout("tab")
            press("about-news")
            waitForTag("news-list")
            onNodeWithText("Picture-in-picture").assertExists()
            onNodeWithText("Volume and brightness").assertExists()
            assertFalse(shows("Rows on the TV home screen"))
            onNodeWithTag("news-list").performScrollToNode(hasText("Downloads"))
            onNodeWithText("Downloads").assertExists()
            assertFalse(shows("Remote setup"))
        }
        window.smallWindow.available = false
        launcher.isSupported = true
        forgetEverything()
        runApp(Tv) {
            useRemote()
            openAbout("nav")
            press("about-news")
            waitUntilFocused("news-list")
            onNodeWithText("Rows on the TV home screen").assertExists()
            onNodeWithText("Open in external player").assertExists()
            assertFalse(shows("Picture-in-picture"))
            assertFalse(shows("Volume and brightness"))
            onNodeWithTag("news-list").performScrollToNode(hasText("Remote setup"))
            onNodeWithText("Remote setup").assertExists()
            assertFalse(shows("Downloads"))
        }
    }

    @Test
    fun `every novelty belongs to one version, and the newest comes first`() {
        assertEquals(Novelty.entries.toList(), AllNews.flatMap { it.novelties })
        assertEquals(AllNews.sortedByDescending { it.version }, AllNews)
    }

    @Test
    fun `the page of the news`() {
        for ((window, size, chrome) in listOf(Triple("tv", Tv, "nav"), Triple("phone", Phone, "tab"))) {
            // As on a real device of this kind.
            launcher.isSupported = chrome == "nav"
            this.window.smallWindow.available = chrome == "tab"
            runApp(size, density = 2f) {
                if (chrome == "tab") useTouch() else useRemote()
                openAbout(chrome)
                assertScreenshot("$window/news-about")
                press("about-news")
                waitForTag("news-list")
                assertScreenshot("$window/news")
                onNodeWithTag("news-list").performScrollToNode(hasTestTag("news-1.0"))
                assertScreenshot("$window/news-first-version")
            }
            forgetEverything()
        }
    }
}
