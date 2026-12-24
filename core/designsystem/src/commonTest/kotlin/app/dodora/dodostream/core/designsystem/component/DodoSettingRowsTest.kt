package app.dodora.dodostream.core.designsystem.component

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.isFocusable
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import app.dodora.dodostream.core.designsystem.setDodoContent
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class DodoSettingRowsTest {
    @Test
    fun `a switch row toggles from the switch or from a tap on its text`() =
        runComposeUiTest {
            var checked by mutableStateOf(false)
            setDodoContent {
                DodoSwitchRow(
                    title = "Autoplay",
                    description = "Play the next episode",
                    checked = checked,
                    onCheckedChange = { checked = it },
                )
            }
            onAllNodes(isToggleable())[0].assertIsOff()

            onAllNodes(isToggleable())[0].performClick()
            waitForIdle()
            assertEquals(true, checked)
            onAllNodes(isToggleable())[0].assertIsOn()

            onNodeWithText("Autoplay").performClick()
            waitForIdle()
            assertEquals(false, checked)
        }

    @Test
    fun `the switch is the only focus target of a switch row`() =
        runComposeUiTest {
            setDodoContent {
                DodoSwitchRow(title = "Autoplay", checked = true, onCheckedChange = {})
            }
            onAllNodes(isFocusable()).assertCountEquals(1)
        }

    @Test
    fun `a disabled switch row ignores taps`() =
        runComposeUiTest {
            var checked by mutableStateOf(false)
            setDodoContent {
                DodoSwitchRow(title = "Autoplay", checked = checked, onCheckedChange = { checked = it }, enabled = false)
            }
            onAllNodes(isToggleable())[0].assertIsNotEnabled()
            onNodeWithText("Autoplay").performClick()
            waitForIdle()
            assertEquals(false, checked)
        }

    @Test
    fun `D-pad right and left adjust a focused slider by its steps and report the value`() =
        runComposeUiTest {
            var value by mutableFloatStateOf(2f)
            setDodoContent {
                DodoSliderRow(
                    title = "Subtitle size",
                    value = value,
                    onValueChange = { value = it },
                    valueRange = 0f..4f,
                    steps = 3,
                    valueLabel = "${value.toInt()}",
                )
            }
            onAllNodes(isFocusable()).assertCountEquals(1)
            onNodeWithContentDescription("Subtitle size").requestFocus()
            onNodeWithContentDescription("Subtitle size").assertIsFocused()

            onNodeWithContentDescription("Subtitle size").performKeyInput { pressKey(Key.DirectionRight) }
            waitForIdle()
            assertEquals(3f, value)
            onNodeWithText("3").assertExists()

            onNodeWithContentDescription("Subtitle size").performKeyInput {
                pressKey(Key.DirectionLeft)
                pressKey(Key.DirectionLeft)
            }
            waitForIdle()
            assertEquals(1f, value)
        }
}
