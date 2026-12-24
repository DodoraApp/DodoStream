package app.dodora.dodostream.core.designsystem.component

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import app.dodora.dodostream.core.designsystem.TestWindows
import app.dodora.dodostream.core.designsystem.setDodoContent
import app.dodora.dodostream.core.designsystem.theme.DodoColors
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import app.dodora.dodostream.core.designsystem.theme.DodoWindowSizeClass
import com.composables.icons.lucide.House
import com.composables.icons.lucide.Library
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Search
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class DodoNavigationTest {
    private val items =
        listOf(
            DodoNavItem("home", "Home", Lucide.House),
            DodoNavItem("search", "Search", Lucide.Search),
            DodoNavItem("library", "Library", Lucide.Library),
        )
    private lateinit var focusManager: FocusManager
    private var selected by mutableStateOf("search")
    private var navFocused = false
    private var contentAt: Alignment = Alignment.Center

    @Test
    fun `wide windows get the rail and other windows get the tab bar`() {
        mapOf(
            TestWindows.Tv to "nav-home",
            TestWindows.TabletLandscape to "nav-home",
            TestWindows.TabletPortrait to "tab-home",
            TestWindows.Phone to "tab-home",
        ).forEach { (window, tag) ->
            runComposeUiTest {
                setShell(window)
                onNodeWithTag(tag).assertExists()
                onNodeWithTag(if (tag == "nav-home") "tab-home" else "nav-home").assertDoesNotExist()
            }
        }
    }

    @Test
    fun `focus enters the rail on the selected item and moving focus never selects`() =
        runComposeUiTest {
            setShell(TestWindows.Tv)
            onNodeWithTag("content").requestFocus()
            waitForIdle()
            assertEquals(false, navFocused)

            move(FocusDirection.Left)
            onNodeWithTag("nav-search").assertIsFocused().assertIsSelected()
            assertEquals(true, navFocused)

            move(FocusDirection.Down)
            onNodeWithTag("nav-library").assertIsFocused().assertIsNotSelected()
            assertEquals("search", selected)

            move(FocusDirection.Right)
            onNodeWithTag("content").assertIsFocused()
            assertEquals(false, navFocused)

            // Library was only passed over, so the rail opens on the selected item again.
            move(FocusDirection.Left)
            onNodeWithTag("nav-search").assertIsFocused()
        }

    @Test
    fun `a row beside the account leads to the selected item and the account stays in reach`() =
        runComposeUiTest {
            contentAt = Alignment.BottomCenter
            setShell(TestWindows.Tv)
            onNodeWithTag("content").requestFocus()
            waitForIdle()

            move(FocusDirection.Left)
            onNodeWithTag("nav-search").assertIsFocused()

            move(FocusDirection.Down)
            move(FocusDirection.Down)
            onNodeWithTag("account").assertIsFocused()
            move(FocusDirection.Up)
            onNodeWithTag("nav-search").assertIsFocused()
        }

    @Test
    fun `the end of the content is no way into the rail`() {
        // Above the account, and scrolled a little over the top of the rail.
        listOf(Alignment.Center, BiasAlignment(horizontalBias = 0f, verticalBias = -1.1f)).forEach { place ->
            runComposeUiTest {
                contentAt = place
                setShell(TestWindows.Tv)
                onNodeWithTag("content").requestFocus()
                waitForIdle()

                move(FocusDirection.Down)
                onNodeWithTag("content").assertIsFocused()
            }
        }
    }

    @Test
    fun `the light focus pill travels with the D-pad while the selected item keeps its own pill`() =
        runComposeUiTest {
            setShell(TestWindows.Tv)
            val colors = DodoColors.Emerald

            // 2 dp inside the item's left edge, level with its middle: on the pill, clear of icon and label.
            fun pillColor(tag: String): Color {
                val image = onNodeWithTag(tag).captureToImage().toPixelMap()
                return image[(2 * density.density).toInt(), image.height / 2]
            }
            onNodeWithTag("content").requestFocus()
            waitForIdle()
            assertEquals(colors.primaryContainer, pillColor("nav-search"))

            move(FocusDirection.Left)
            assertEquals(colors.onSurface, pillColor("nav-search"))
            move(FocusDirection.Down)
            assertEquals(colors.onSurface, pillColor("nav-library"))
            assertEquals(colors.primaryContainer, pillColor("nav-search"))

            move(FocusDirection.Right)
            assertEquals(colors.background, pillColor("nav-library"))
        }

    @Test
    fun `focus enters the tab bar on the selected item and a click selects`() =
        runComposeUiTest {
            setShell(TestWindows.Phone)
            onNodeWithTag("content").requestFocus()
            move(FocusDirection.Down)
            onNodeWithTag("tab-search").assertIsFocused().assertIsSelected()

            onNodeWithTag("tab-library").performClick()
            waitForIdle()
            assertEquals("library", selected)
            onNodeWithTag("tab-library").assertIsSelected()
            onNodeWithTag("tab-search").assertIsNotSelected()
        }

    @Test
    fun `the tab bar layout reserves padding so padded content ends above the bar`() =
        runComposeUiTest {
            setShell(TestWindows.Phone)
            val content = onNodeWithTag("padded").getBoundsInRoot()
            val bar = onNodeWithTag("tab-home").getBoundsInRoot()
            assertTrue(content.bottom <= bar.top, "content ends at ${content.bottom}, the bar starts at ${bar.top}")
            assertTrue(bar.bottom < onRoot().getBoundsInRoot().bottom)
        }

    @Test
    fun `content state survives switching between the rail and the tab bar`() =
        runComposeUiTest {
            var window by mutableStateOf(TestWindows.TabletLandscape)
            var created = 0
            setContent {
                DodoTheme(windowSizeClass = window) {
                    DodoNavigationScaffold(items = items, selectedKey = "home", onSelect = {}) {
                        remember { created++ }
                    }
                }
            }
            waitForIdle()
            window = TestWindows.TabletPortrait
            waitForIdle()
            onNodeWithTag("tab-home").assertExists()
            assertEquals(1, created)
        }

    private fun ComposeUiTest.setShell(window: DodoWindowSizeClass) {
        setDodoContent(window) {
            focusManager = LocalFocusManager.current
            DodoNavigationScaffold(
                items = items,
                selectedKey = selected,
                onSelect = { selected = it },
                onNavigationFocusChange = { navFocused = it },
                avatar = { Box(Modifier.size(40.dp).testTag("account").focusable()) },
            ) { padding ->
                Box(Modifier.fillMaxSize().padding(padding).testTag("padded"), contentAlignment = contentAt) {
                    Box(Modifier.size(100.dp).testTag("content").focusable())
                }
            }
        }
        waitForIdle()
    }

    /** Android maps a D-pad press to this focus move. */
    private fun ComposeUiTest.move(direction: FocusDirection) {
        runOnIdle { focusManager.moveFocus(direction) }
        waitForIdle()
    }
}
