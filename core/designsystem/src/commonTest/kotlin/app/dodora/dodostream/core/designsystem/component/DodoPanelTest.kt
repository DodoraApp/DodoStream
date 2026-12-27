package app.dodora.dodostream.core.designsystem.component

import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import app.dodora.dodostream.core.designsystem.TestWindows
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import app.dodora.dodostream.core.designsystem.theme.DodoThemePresets
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class DodoPanelTest {
    @Test
    fun `an open panel stays what it is when the window changes, so its content is composed only once`() =
        runComposeUiTest {
            var windowSize by mutableStateOf(TestWindows.Phone)
            var compositions = 0
            setContent {
                DodoTheme(presetId = DodoThemePresets.DEFAULT_ID, windowSizeClass = windowSize) {
                    DodoPanel(onDismissRequest = {}) {
                        remember { ++compositions }
                        Text("Streams")
                    }
                }
            }
            onNodeWithText("Streams").assertExists()

            windowSize = TestWindows.TabletLandscape
            waitForIdle()

            onNodeWithText("Streams").assertExists()
            assertEquals(1, compositions)
        }
}
