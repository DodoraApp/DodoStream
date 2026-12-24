package app.dodora.dodostream.core.designsystem.component

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import app.dodora.dodostream.core.designsystem.TestWindows
import app.dodora.dodostream.core.designsystem.focus.ProvideFocusScrollMargin
import app.dodora.dodostream.core.designsystem.setDodoContent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class DodoScrollAwayPageTest {
    private lateinit var focusManager: FocusManager
    private lateinit var list: LazyListState

    @Test
    fun `focus in the header leaves the list at its start`() =
        runComposeUiTest {
            setPage()
            listOf("tabs", "filters").forEach { tag ->
                onNodeWithTag(tag).requestFocus()
                waitForIdle()
                assertAtStart()
            }
        }

    @Test
    fun `up from the first row brings the header back`() =
        runComposeUiTest {
            setPage()
            onNodeWithTag("row-0").requestFocus()
            repeat(12) { move(FocusDirection.Down) }
            onNodeWithTag("row-12").assertIsFocused()
            assertTrue(list.canScrollBackward)

            repeat(12) { move(FocusDirection.Up) }
            onNodeWithTag("row-0").assertIsFocused()
            move(FocusDirection.Up)
            onNodeWithTag("filters").assertIsFocused().assertIsDisplayed()
            assertAtStart()
        }

    @Test
    fun `a finger on the header scrolls the list`() =
        runComposeUiTest {
            setPage()
            onNodeWithTag("filters").performTouchInput { swipeUp() }
            waitForIdle()
            assertTrue(list.canScrollBackward)
        }

    private fun assertAtStart() = assertEquals(0 to 0, list.firstVisibleItemIndex to list.firstVisibleItemScrollOffset)

    private fun ComposeUiTest.move(direction: FocusDirection) {
        runOnIdle { focusManager.moveFocus(direction) }
        waitForIdle()
    }

    private fun ComposeUiTest.setPage() {
        setDodoContent(TestWindows.Tv) {
            focusManager = LocalFocusManager.current
            ProvideFocusScrollMargin {
                val scroll = remember { DodoScrollAwayState() }
                DodoScrollAwayPage(
                    state = scroll,
                    header = {
                        Column {
                            Row("tabs")
                            Row("filters")
                        }
                    },
                ) { headerHeight ->
                    list = rememberLazyListState()
                    scroll.Follow(list)
                    LazyColumn(state = list, contentPadding = PaddingValues(top = headerHeight)) {
                        items(count = 20) { Row("row-$it") }
                    }
                }
            }
        }
    }

    @Composable
    private fun Row(tag: String) = Box(Modifier.testTag(tag).fillMaxWidth().height(80.dp).focusable())
}
