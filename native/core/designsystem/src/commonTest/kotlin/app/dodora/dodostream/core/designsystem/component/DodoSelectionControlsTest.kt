package app.dodora.dodostream.core.designsystem.component

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.isFocusable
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
class DodoSelectionControlsTest {
    @Test
    fun `a badge is a plain label that never takes focus or clicks`() =
        runComposeUiTest {
            setDodoContent { DodoBadge(text = "2024") }
            onNodeWithText("2024").assertExists().assertHasNoClickAction()
            onAllNodes(isFocusable()).assertCountEquals(0)
        }

    @Test
    fun `an interactive chip shows its selected state and reports clicks`() =
        runComposeUiTest {
            var selectedSeason by mutableIntStateOf(1)
            setDodoContent {
                Column {
                    DodoChip(text = "Season 1", selected = selectedSeason == 1, onClick = { selectedSeason = 1 })
                    DodoChip(text = "Season 2", selected = selectedSeason == 2, onClick = { selectedSeason = 2 })
                    DodoChip(text = "Specials", onClick = {}, enabled = false)
                }
            }
            onNodeWithText("Season 1").assertIsSelected()
            onNodeWithText("Season 2").assertIsNotSelected().assertHasClickAction()

            onNodeWithText("Season 2").performClick()
            waitForIdle()
            assertEquals(2, selectedSeason)
            onNodeWithText("Season 2").assertIsSelected()
            onNodeWithText("Season 1").assertIsNotSelected()
            onNodeWithText("Specials").assertIsNotEnabled()
        }

    @Test
    fun `a segmented control moves focus between segments but only selects on activation`() =
        runComposeUiTest {
            var index by mutableIntStateOf(0)
            lateinit var focusManager: FocusManager
            setDodoContent {
                focusManager = LocalFocusManager.current
                DodoSegmentedControl(
                    options = listOf("History", "My List", "Downloads"),
                    selectedIndex = index,
                    onSelectedIndexChange = { index = it },
                )
            }
            onNodeWithText("History").assertIsSelected()
            onNodeWithText("My List").assertIsNotSelected()

            onNodeWithText("History").requestFocus()
            onNodeWithText("History").assertIsFocused()
            // Android maps a D-pad Right press to this focus move.
            runOnIdle { focusManager.moveFocus(FocusDirection.Right) }
            waitForIdle()
            onNodeWithText("My List").assertIsFocused()
            // Focus alone never selects: the selected segment stays until another one is activated.
            onNodeWithText("History").assertIsSelected()
            assertEquals(0, index)

            onNodeWithText("My List").performClick()
            waitForIdle()
            assertEquals(1, index)
            onNodeWithText("My List").assertIsSelected()
            onNodeWithText("History").assertIsNotSelected()
        }
}
