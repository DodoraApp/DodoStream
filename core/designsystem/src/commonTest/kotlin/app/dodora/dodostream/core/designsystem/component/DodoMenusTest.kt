package app.dodora.dodostream.core.designsystem.component

import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import app.dodora.dodostream.core.designsystem.setDodoContent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

@OptIn(ExperimentalTestApi::class)
class DodoMenusTest {
    @Test
    fun `the overflow button opens a menu whose first action is focused and choosing one runs it and closes the menu`() =
        runComposeUiTest {
            val chosen = mutableListOf<String>()
            setDodoContent {
                DodoOverflowMenu(
                    contentDescription = "More options",
                    items =
                        listOf(
                            DodoMenuItem("Details", onClick = { chosen += "details" }),
                            DodoMenuItem("Add to My List", onClick = { chosen += "list" }),
                            DodoMenuItem("Remove", onClick = { chosen += "remove" }, destructive = true),
                        ),
                )
            }
            onNodeWithText("Details").assertDoesNotExist()

            onNodeWithContentDescription("More options").performClick()
            waitForIdle()
            onNodeWithText("Details").assertIsFocused()
            onNodeWithText("Remove").assertExists()

            onNodeWithText("Add to My List").performClick()
            waitForIdle()
            assertEquals(listOf("list"), chosen)
            onNodeWithText("Details").assertDoesNotExist()
        }

    @Test
    fun `a menu starts focus on the first enabled action and keeps disabled ones inert`() =
        runComposeUiTest {
            val chosen = mutableListOf<String>()
            setDodoContent {
                DodoDropdownMenu(
                    expanded = true,
                    onDismissRequest = {},
                    items =
                        listOf(
                            DodoMenuItem("Share", onClick = { chosen += "share" }, enabled = false),
                            DodoMenuItem("Mark watched", onClick = { chosen += "watched" }),
                        ),
                )
            }
            onNodeWithText("Mark watched").assertIsFocused()
            onNodeWithText("Share").assertIsNotEnabled()
            assertEquals(emptyList(), chosen)
        }

    @Test
    fun `the fill of a focused action keeps to the round corners of its ring`() =
        runComposeUiTest {
            setDodoContent {
                DodoDropdownMenu(
                    expanded = true,
                    onDismissRequest = {},
                    items = listOf(DodoMenuItem("Share", onClick = {}), DodoMenuItem("Remove", onClick = {})),
                )
            }
            waitForIdle()
            onNodeWithText("Share").assertIsFocused()
            val focused = onNodeWithText("Share").captureToImage().toPixelMap()
            val resting = onNodeWithText("Remove").captureToImage().toPixelMap()
            assertNotEquals(resting[focused.width / 2, 8], focused[focused.width / 2, 8], "the middle is filled")
            assertEquals(resting[0, 0], focused[0, 0], "the corner is not")
        }
}
