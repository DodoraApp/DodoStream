package app.dodora.dodostream.core.designsystem.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import app.dodora.dodostream.core.designsystem.TestWindows
import app.dodora.dodostream.core.designsystem.setDodoContent
import app.dodora.dodostream.core.designsystem.theme.DodoColors
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class DodoListAndToastTest {
    private val colors = DodoColors.Emerald

    @Test
    fun `a list row reports clicks, its selected state, and ignores clicks when disabled`() =
        runComposeUiTest {
            var clicked = 0
            setDodoContent {
                Column {
                    DodoListItem(title = "Playback", onClick = { clicked++ }, selected = true, modifier = Modifier.testTag("selected"))
                    DodoListItem(
                        title = "Appearance",
                        onClick = { clicked++ },
                        description = "Theme and layout",
                        modifier = Modifier.testTag("plain"),
                    )
                    DodoListItem(title = "Integrations", onClick = { clicked++ }, enabled = false, modifier = Modifier.testTag("disabled"))
                }
            }
            onNodeWithTag("selected").assertIsSelected()
            onNodeWithTag("plain").assertIsNotSelected()
            onNodeWithTag("disabled").assertIsNotEnabled()
            onNodeWithText("Theme and layout").assertExists()

            onNodeWithTag("plain").performClick()
            onNodeWithTag("selected").performClick()
            onNodeWithTag("disabled").performClick()
            waitForIdle()
            assertEquals(2, clicked)
        }

    @Test
    fun `a focused list row shows the inset ring while a selected row keeps its own cue`() =
        runComposeUiTest {
            setDodoContent {
                Column(Modifier.testTag("column")) {
                    DodoListItem(
                        title = "Playback",
                        onClick = {},
                        selected = true,
                        modifier = Modifier.testTag("row").height(56.dp).width(240.dp),
                    )
                }
            }
            val bounds = onNodeWithTag("row").getBoundsInRoot()
            val probeX = ((bounds.right.value - 1.5f) * density.density).roundToInt()
            val probeY = (((bounds.top + bounds.bottom) / 2).value * density.density).roundToInt()
            val container = onNodeWithTag("column")

            assertNear(colors.surfaceContainer, container.captureToImage().toPixelMap()[probeX, probeY])
            onNodeWithTag("row").requestFocus()
            waitForIdle()
            assertNear(colors.onSurface, container.captureToImage().toPixelMap()[probeX, probeY])
            // Selection is a title colour and a check, not the ring: the row is still selected while focused.
            onNodeWithTag("row").assertIsSelected()
        }

    @Test
    fun `a toast shows its message and dismisses itself after the display time`() =
        runComposeUiTest {
            var message by mutableStateOf<String?>("Add-on installed")
            var dismissed = 0
            mainClock.autoAdvance = false
            setDodoContent {
                DodoToastHost(toast = message?.let { DodoToast(id = it, text = it) }, onDismiss = {
                    dismissed++
                    message = null
                })
            }
            mainClock.advanceTimeBy(600)
            onNodeWithText("Add-on installed").assertExists()
            assertEquals(0, dismissed)

            mainClock.advanceTimeBy(3_000)
            assertEquals(1, dismissed)
            mainClock.advanceTimeBy(600)
            onNodeWithTag("dodo-toast").assertDoesNotExist()
        }

    @Test
    fun `a toast sits at the top on the rail layout`() =
        runComposeUiTest {
            mainClock.autoAdvance = false
            setDodoContent(TestWindows.Tv) { DodoToastHost(toast = DodoToast(id = 1, text = "Saved"), onDismiss = {}) }
            mainClock.advanceTimeBy(600)
            val bounds = onNodeWithTag("dodo-toast").getBoundsInRoot()
            assertTrue(bounds.top < 80.dp, "TV toast should sit at the top, was $bounds")
        }

    @Test
    fun `a phone toast sits in the lower half and keeps clear of the tab bar by the given inset`() =
        runComposeUiTest {
            mainClock.autoAdvance = false
            setDodoContent(TestWindows.Phone) {
                DodoToastHost(toast = DodoToast(id = 1, text = "Saved"), onDismiss = {}, bottomInset = 96.dp)
            }
            mainClock.advanceTimeBy(600)
            val bounds = onNodeWithTag("dodo-toast").getBoundsInRoot()
            val rootHeight = onRoot().getBoundsInRoot().bottom
            assertTrue(bounds.bottom <= rootHeight - 96.dp, "toast bottom ${bounds.bottom} must clear the 96 dp inset of $rootHeight")
            assertTrue(bounds.top > rootHeight / 2, "phone toast should sit in the lower half, was $bounds")
        }

    private fun assertNear(
        expected: Color,
        actual: Color,
    ) {
        val matches =
            abs(actual.red - expected.red) < 0.03f && abs(actual.green - expected.green) < 0.03f && abs(actual.blue - expected.blue) < 0.03f
        assertTrue(matches, "expected $expected but was $actual")
    }
}
