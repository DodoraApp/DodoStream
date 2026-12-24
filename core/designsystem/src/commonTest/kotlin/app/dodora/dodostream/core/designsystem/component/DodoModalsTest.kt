package app.dodora.dodostream.core.designsystem.component

import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import app.dodora.dodostream.core.designsystem.TestWindows
import app.dodora.dodostream.core.designsystem.setDodoContent
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class DodoModalsTest {
    private val options =
        listOf(
            DodoPickerOption("en", "English"),
            DodoPickerOption("de", "Deutsch", description = "German"),
            DodoPickerOption("pt", "Português"),
        )

    @Test
    fun `a dialog focuses its confirm action first and runs the actions it is given`() =
        runComposeUiTest {
            var confirmed = 0
            var dismissed = 0
            setDodoContent {
                DodoDialog(
                    title = "Reset settings",
                    onDismissRequest = {},
                    confirm = DodoDialogAction("Reset") { confirmed++ },
                    dismiss = DodoDialogAction("Not now") { dismissed++ },
                    content = { Text("This restores every default.") },
                )
            }
            onNodeWithText("Reset settings").assertExists()
            onNodeWithText("This restores every default.").assertExists()
            onNodeWithText("Reset").assertIsFocused()

            onNodeWithText("Not now").performClick()
            onNodeWithText("Reset").performClick()
            waitForIdle()
            assertEquals(1, dismissed)
            assertEquals(1, confirmed)
        }

    @Test
    fun `a destructive confirmation focuses the cancel action so a stray select deletes nothing`() =
        runComposeUiTest {
            setDodoContent {
                DodoDialog(
                    title = "Delete history",
                    onDismissRequest = {},
                    confirm = DodoDialogAction("Delete") {},
                    dismiss = DodoDialogAction("Cancel") {},
                    destructive = true,
                )
            }
            onNodeWithText("Cancel").assertIsFocused()
        }

    @Test
    fun `a picker on a wide window is a dialog whose selected option is focused and selectable`() =
        runComposeUiTest {
            var selected by mutableStateOf<String?>("de")
            setDodoContent(TestWindows.Tv) {
                PickerModal(
                    title = "Language",
                    options = options,
                    selectedKey = selected,
                    onSelect = { selected = it },
                    onDismissRequest = {},
                )
            }
            onNodeWithText("Language").assertExists()
            onNodeWithText("Deutsch").assertIsFocused().assertIsSelected()
            onNodeWithText("English").assertIsNotSelected()

            onNodeWithText("Português").performClick()
            waitForIdle()
            assertEquals("pt", selected)
            onNodeWithText("Português").assertIsSelected()
            onNodeWithText("Deutsch").assertIsNotSelected()
        }

    @Test
    fun `a picker on a compact window is a bottom sheet with the same focus and selection`() =
        runComposeUiTest {
            var selected by mutableStateOf<String?>("pt")
            setDodoContent(TestWindows.Phone) {
                PickerModal(
                    title = "Language",
                    options = options,
                    selectedKey = selected,
                    onSelect = { selected = it },
                    onDismissRequest = {},
                )
            }
            waitUntil(
                timeoutMillis = 5_000,
            ) { onAllNodes(androidx.compose.ui.test.hasText("Português")).fetchSemanticsNodes().isNotEmpty() }
            onNodeWithText("Português").assertIsSelected()
            onNodeWithText("Português").assertIsFocused()

            onNodeWithText("English").performClick()
            waitForIdle()
            assertEquals("en", selected)
        }

    @Test
    fun `a bottom sheet focuses its first control instead of the drag handle`() =
        runComposeUiTest {
            setDodoContent(TestWindows.Tv) {
                DodoBottomSheet(onDismissRequest = {}) {
                    Text("Sheet title")
                    DodoButton(text = "First", onClick = {})
                    DodoButton(text = "Second", onClick = {})
                }
            }
            waitForIdle()
            onNodeWithText("First").assertIsFocused()
        }
}
