package app.dodora.dodostream.core.designsystem.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import app.dodora.dodostream.core.designsystem.TestWindows
import app.dodora.dodostream.core.designsystem.setDodoContent
import app.dodora.dodostream.core.designsystem.theme.DodoColors
import kotlinx.coroutines.awaitCancellation
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
class DodoTextFieldTest {
    @Test
    fun `passing by with the D-pad starts no input and center starts it until focus leaves`() =
        runComposeUiTest {
            var activeSessions = 0
            setDodoContent {
                InterceptPlatformTextInput(
                    interceptor = { _, _ ->
                        activeSessions++
                        try {
                            awaitCancellation()
                        } finally {
                            activeSessions--
                        }
                    },
                ) {
                    Column {
                        DodoTextField(state = TextFieldState(), placeholder = "First", modifier = Modifier.testTag("first"))
                        DodoTextField(state = TextFieldState(), placeholder = "Second", modifier = Modifier.testTag("second"))
                    }
                }
            }

            fun press(
                tag: String,
                key: Key,
            ) {
                field(tag).performKeyInput { pressKey(key) }
                waitForIdle()
            }

            field("first").requestFocus()
            press("first", Key.DirectionDown)
            field("second").assertIsFocused()
            press("second", Key.DirectionUp)
            field("first").assertIsFocused()
            assertEquals(0, activeSessions)

            press("first", Key.DirectionCenter)
            assertEquals(1, activeSessions)

            press("first", Key.DirectionDown)
            assertEquals(0, activeSessions)
            press("second", Key.DirectionUp)
            field("first").assertIsFocused()
            assertEquals(0, activeSessions)
        }

    @Test
    fun `a tapped field shows its focus although touch input hides the focus ring`() =
        runComposeUiTest {
            setDodoContent(TestWindows.Phone) {
                DodoTextField(state = TextFieldState(), placeholder = "Field", modifier = Modifier.testTag("field"))
            }

            fun borderPixel(): Color {
                val image = field("field").captureToImage().toPixelMap()
                return image[image.width / 2, 0]
            }
            assertEquals(DodoColors.Emerald.outlineVariant, borderPixel())
            field("field").performClick()
            waitForIdle()
            assertEquals(DodoColors.Emerald.onSurface, borderPixel())
        }

    private fun ComposeUiTest.field(tag: String) = onNode(hasSetTextAction() and hasAnyAncestor(hasTestTag(tag)))
}
