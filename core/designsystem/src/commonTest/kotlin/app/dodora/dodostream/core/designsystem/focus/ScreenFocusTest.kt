package app.dodora.dodostream.core.designsystem.focus

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import app.dodora.dodostream.core.designsystem.component.DodoButton
import app.dodora.dodostream.core.designsystem.component.DodoMediaRail
import app.dodora.dodostream.core.designsystem.component.MediaCard
import app.dodora.dodostream.core.designsystem.setDodoContent
import kotlin.test.Test

/** One screen with a button (its first target) above a rail, and a second page to leave to. */
@OptIn(ExperimentalTestApi::class)
class ScreenFocusTest {
    private var cards by mutableStateOf((0..19).toList())
    private var page by mutableStateOf("list")
    private var buttonShown by mutableStateOf(true)

    @Test
    fun `a screen focuses its first target and later returns to the card that was left`() =
        runScreen {
            focused("button")
            leaveFrom("card-3")
            page = "list"
            focused("card-3")
        }

    @Test
    fun `a card far down the rail is still there after returning`() =
        runScreen {
            leaveFrom("card-5", "card-6", "card-7", "card-8", "card-9")
            page = "list"
            focused("card-9")
        }

    @Test
    fun `if the card is gone on return, the one in its place takes focus`() =
        runScreen {
            leaveFrom("card-3")
            cards = cards - 3
            page = "list"
            focused("card-4")
        }

    @Test
    fun `a removed card that comes back gets its focus back`() =
        runScreen {
            onNodeWithTag("card-3").requestFocus()
            waitForIdle()
            cards = cards - 3
            focused("card-4")
            cards = (0..19).toList()
            focused("card-3")
        }

    @Test
    fun `a removed card that comes back does not take focus from where the user went`() =
        runScreen {
            onNodeWithTag("card-3").requestFocus()
            waitForIdle()
            cards = cards - 3
            focused("card-4")
            onNodeWithTag("card-5").requestFocus()
            waitForIdle()
            cards = (0..19).toList()
            focused("card-5")
        }

    @Test
    fun `if the last cards are gone on return, the new last one takes focus`() =
        runScreen {
            leaveFrom("card-3")
            cards = listOf(0, 1)
            page = "list"
            focused("card-1")
        }

    @Test
    fun `removing the focused card moves focus to its neighbour, and to the first target when none is left`() =
        runScreen {
            cards = listOf(0, 1, 2)
            onNodeWithTag("card-1").requestFocus()
            cards = listOf(0, 2)
            focused("card-2")
            cards = listOf(0)
            focused("card-0")
            cards = emptyList()
            focused("button")
        }

    @Test
    fun `the row in place of the one that is gone takes focus, also when the platform gave it to another first`() =
        runComposeUiTest {
            var last by mutableStateOf("question")
            setDodoContent {
                DodoScreenFocus {
                    val keys = listOf("trailers", last)
                    val rows = rememberRowFocus(keys) {}
                    val first = remember { FocusRequester() }
                    // As Android does it as soon as the control with focus leaves.
                    LaunchedEffect(last) { if (last == "answer") first.requestFocus() }
                    Column {
                        keys.forEachIndexed { index, key ->
                            key(key) {
                                val own = if (index == 0) Modifier.focusRequester(first) else Modifier
                                Box(rows.row(key, index)) { DodoButton(key, {}, own.rowFocus(key, "button").testTag(key)) }
                            }
                        }
                    }
                }
            }
            onNodeWithTag("question").requestFocus()
            waitForIdle()
            last = "answer"
            waitForIdle()
            onNodeWithTag("answer").assertIsFocused()
        }

    @Test
    fun `cards that arrive in front do not move focus to another card`() =
        runScreen {
            onNodeWithTag("card-2").requestFocus()
            cards = listOf(100, 101) + cards
            focused("card-2")
        }

    @Test
    fun `a screen without its first target waits for it, but late content never takes focus from the user`() {
        buttonShown = false
        cards = emptyList()
        runScreen {
            cards = listOf(0, 1)
            waitForIdle()
            buttonShown = true
            focused("button")

            onNodeWithTag("card-1").requestFocus()
            buttonShown = false
            waitForIdle()
            buttonShown = true
            focused("card-1")
        }
    }

    private fun runScreen(block: suspend ComposeUiTest.() -> Unit) =
        runComposeUiTest {
            setDodoContent {
                val pages = rememberSaveableStateHolder()
                pages.SaveableStateProvider(page) {
                    DodoScreenFocus { ProvideFocusScrollMargin { if (page == "list") ListPage() else OtherPage() } }
                }
            }
            waitForIdle()
            block()
        }

    @Composable
    private fun ListPage() {
        Column(Modifier.width(960.dp)) {
            if (buttonShown) DodoButton("Button", onClick = {}, modifier = Modifier.screenFocus("button", initial = true).testTag("button"))
            DodoMediaRail(title = "Rail", items = cards, key = { it }, state = rememberLazyListState(), focusId = "rail") {
                MediaCard(imageUrl = null, title = "$it", onClick = {}, modifier = Modifier.testTag("card-$it"))
            }
        }
    }

    @Composable
    private fun OtherPage() {
        DodoButton("Other", onClick = {}, modifier = Modifier.screenFocus("other", initial = true).testTag("other"))
    }

    private fun ComposeUiTest.leaveFrom(vararg path: String) {
        path.forEach {
            onNodeWithTag(it).requestFocus()
            waitForIdle()
        }
        page = "other"
        focused("other")
    }

    private fun ComposeUiTest.focused(tag: String) {
        waitForIdle()
        onNodeWithTag(tag).assertIsFocused()
    }
}
