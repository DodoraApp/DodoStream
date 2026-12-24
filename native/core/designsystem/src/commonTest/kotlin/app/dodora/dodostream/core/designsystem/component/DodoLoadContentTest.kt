package app.dodora.dodostream.core.designsystem.component

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import app.dodora.dodostream.core.designsystem.focus.DodoScreenFocus
import app.dodora.dodostream.core.designsystem.setDodoContent
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class DodoLoadContentTest {
    private var state by mutableStateOf<DodoLoadState<String>>(DodoLoadState.Loading)
    private var retries = 0

    @Test
    fun `each state shows its own part and nothing else`() =
        runLoad {
            val tags = listOf("dodo-loading", "empty", "dodo-try-again", "value")
            val states = listOf(DodoLoadState.Loading, DodoLoadState.Empty, DodoLoadState.Failed, DodoLoadState.Ready("value"))
            states.forEachIndexed { index, next ->
                state = next
                waitForIdle()
                tags.forEachIndexed { tag, name ->
                    if (tag == index) onNodeWithTag(name).assertExists() else onNodeWithTag(name).assertDoesNotExist()
                }
            }
        }

    @Test
    fun `try again has focus on a screen that failed`() =
        runLoad {
            state = DodoLoadState.Failed
            waitForIdle()
            onNodeWithTag("dodo-try-again").assertIsFocused()
            onNodeWithTag("dodo-try-again").performClick()
            assertEquals(1, retries)
        }

    private fun runLoad(block: suspend ComposeUiTest.() -> Unit) =
        runComposeUiTest {
            setDodoContent {
                DodoScreenFocus {
                    DodoLoadContent(
                        state = state,
                        onRetry = { retries++ },
                        loading = { DodoSkeleton() },
                        empty = { DodoText("Empty", Modifier.testTag("empty")) },
                    ) { DodoText(it, Modifier.testTag("value")) }
                }
            }
            block()
        }
}
