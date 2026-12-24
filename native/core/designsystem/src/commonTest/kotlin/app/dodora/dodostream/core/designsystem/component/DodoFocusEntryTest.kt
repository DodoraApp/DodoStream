package app.dodora.dodostream.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.dp
import app.dodora.dodostream.core.designsystem.TestWindows
import app.dodora.dodostream.core.designsystem.focus.ProvideFocusScrollMargin
import app.dodora.dodostream.core.designsystem.setDodoContent
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import com.composables.icons.lucide.Ellipsis
import com.composables.icons.lucide.Lucide
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Where D-pad focus goes: into rails and chip rows, to a second control in a row, and out of a search field. */
@OptIn(ExperimentalTestApi::class)
class DodoFocusEntryTest {
    private lateinit var focusManager: FocusManager

    @Test
    fun `focus enters a rail on its first card, not below the control above, and later returns to the card it left`() =
        runComposeUiTest {
            setDodoContent {
                focusManager = LocalFocusManager.current
                Column(Modifier.width(960.dp)) {
                    // A full-width row is centred over the middle of the rail.
                    DodoListItem(title = "Above", onClick = {}, modifier = Modifier.testTag("above"))
                    Rail(count = 10)
                }
            }
            onNodeWithTag("above").requestFocus()
            move(FocusDirection.Down)
            onNodeWithTag("card-0").assertIsFocused()

            move(FocusDirection.Right)
            move(FocusDirection.Right)
            move(FocusDirection.Up)
            onNodeWithTag("above").assertIsFocused()
            move(FocusDirection.Down)
            onNodeWithTag("card-2").assertIsFocused()
        }

    @Test
    fun `focus stays in the second place while a rail has more cards, then moves on to the last one`() =
        runComposeUiTest {
            setDodoContent {
                focusManager = LocalFocusManager.current
                Column(Modifier.width(960.dp)) { Rail(count = 10) }
            }
            onNodeWithTag("card-0").requestFocus()
            waitForIdle()

            fun centre(index: Int) = onNodeWithTag("card-$index").getBoundsInRoot().let { (it.left + it.right) / 2 }
            move(FocusDirection.Right)
            val second = centre(1)
            repeat(3) { step ->
                move(FocusDirection.Right)
                onNodeWithTag("card-${step + 2}").assertIsFocused()
                assertEquals(second.value, centre(step + 2).value, absoluteTolerance = 1f)
            }
            move(FocusDirection.Left)
            assertEquals(second.value, centre(3).value, absoluteTolerance = 1f)

            repeat(6) { move(FocusDirection.Right) }
            onNodeWithTag("card-9").assertIsFocused()
            val last = onNodeWithTag("card-9").getBoundsInRoot()
            assertTrue(centre(9) > second, "The last card is not pulled to the second place")
            assertTrue(last.right < 960.dp, "The last card is whole: $last")
        }

    @Test
    fun `moving up and down brings every rail to rest at the same height`() =
        runComposeUiTest {
            setDodoContent {
                focusManager = LocalFocusManager.current
                ProvideFocusScrollMargin {
                    LazyColumn(Modifier.size(960.dp, 540.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        items(6) { rail ->
                            // Different heights: posters, and landscape cards with captions.
                            val size = if (rail % 2 == 0) MediaCardSize.Poster else MediaCardSize.Landscape
                            DodoMediaRail(title = "Rail $rail", items = listOf(0, 1), key = { it }, cardSize = size) {
                                MediaCard(null, "$rail-$it", onClick = {}, Modifier.testTag("$rail-$it"), size = size)
                            }
                        }
                    }
                }
            }
            onNodeWithTag("0-0").requestFocus()
            waitForIdle()

            fun titleTop(rail: Int) = onNodeWithText("Rail $rail").getBoundsInRoot().top.value

            for (rail in 1..3) {
                move(FocusDirection.Down)
                onNodeWithTag("$rail-0").assertIsFocused()
                assertEquals(DodoDimens.focus.scrollMargin.value, titleTop(rail), absoluteTolerance = 1f)
            }
            for (rail in 2 downTo 1) {
                move(FocusDirection.Up)
                assertEquals(DodoDimens.focus.scrollMargin.value, titleTop(rail), absoluteTolerance = 1f)
            }
        }

    @Test
    fun `focus enters a rail that was scrolled by touch on a card that is visible`() =
        runComposeUiTest {
            lateinit var scrollTo: suspend (Int) -> Unit
            setDodoContent {
                focusManager = LocalFocusManager.current
                Column(Modifier.width(960.dp)) {
                    DodoListItem(title = "Above", onClick = {}, modifier = Modifier.testTag("above"))
                    val state = rememberLazyListState()
                    scrollTo = { state.scrollToItem(it) }
                    DodoMediaRail(title = "Rail", items = (0..19).toList(), key = { it }, state = state) {
                        MediaCard(imageUrl = null, title = "$it", onClick = {}, modifier = Modifier.testTag("card-$it"))
                    }
                }
            }
            runOnIdle { runBlocking { scrollTo(8) } }
            onNodeWithTag("above").requestFocus()
            move(FocusDirection.Down)
            onNodeWithTag("card-8").assertIsFocused()
        }

    @Test
    fun `a rail offers show all as its last tile on wide windows and beside the title on phones`() {
        var shown = 0
        runComposeUiTest {
            setDodoContent(TestWindows.Tv) {
                focusManager = LocalFocusManager.current
                Box(Modifier.width(960.dp)) { Rail(count = 2, onShowAll = { shown++ }) }
            }
            onNodeWithTag("card-1").requestFocus()
            onNodeWithTag("card-1").assertIsFocused()
            move(FocusDirection.Right)
            onNode(isFocused()).performClick()
            assertEquals(1, shown)
        }
        runComposeUiTest {
            setDodoContent(TestWindows.Phone) { Box(Modifier.width(412.dp)) { Rail(count = 2, onShowAll = { shown++ }) } }
            onNodeWithContentDescription("Rail", substring = true).performClick()
            assertEquals(2, shown)
        }
    }

    @Test
    fun `focus enters a chip row on the selected chip`() =
        runComposeUiTest {
            setDodoContent {
                focusManager = LocalFocusManager.current
                Column(Modifier.width(960.dp)) {
                    DodoListItem(title = "Above", onClick = {}, modifier = Modifier.testTag("above"))
                    DodoChipRow(options = (1..20).map { "S$it" }, selectedIndex = 6, onSelectedIndexChange = {})
                }
            }
            onNodeWithTag("above").requestFocus()
            move(FocusDirection.Down)
            onNodeWithText("S7").assertIsFocused()
        }

    @Test
    fun `down from tabs on the left reaches the switch row, and up returns to the tabs`() =
        runComposeUiTest {
            setDodoContent {
                focusManager = LocalFocusManager.current
                Column(Modifier.width(960.dp)) {
                    DodoSegmentedControl(options = listOf("A", "B", "C"), selectedIndex = 1, onSelectedIndexChange = {})
                    DodoSwitchRow(title = "Switch", checked = true, onCheckedChange = {}, modifier = Modifier.testTag("switch"))
                    DodoValueRow(title = "Value", onClick = {}, modifier = Modifier.testTag("value"))
                }
            }
            onNodeWithTag("value").requestFocus()
            move(FocusDirection.Up)
            onNodeWithTag("switch").assertIsFocused()
            move(FocusDirection.Up)
            onNodeWithText("B").assertIsFocused()
            move(FocusDirection.Down)
            onNodeWithTag("switch").assertIsFocused()
        }

    @Test
    fun `right moves from a list row to its overflow button and left moves back`() =
        runComposeUiTest {
            setDodoContent {
                focusManager = LocalFocusManager.current
                Column(Modifier.width(600.dp)) {
                    DodoListItem(title = "Row", onClick = {}, modifier = Modifier.testTag("row"), action = {
                        DodoIconButton(Lucide.Ellipsis, contentDescription = "More", onClick = {})
                    })
                    DodoMediaListItem(imageUrl = null, title = "Media", onClick = {}, modifier = Modifier.testTag("media"), action = {
                        DodoIconButton(Lucide.Ellipsis, contentDescription = "More media", onClick = {})
                    })
                }
            }
            mapOf("row" to "More", "media" to "More media").forEach { (row, action) ->
                onNodeWithTag(row).requestFocus()
                move(FocusDirection.Right)
                onNodeWithContentDescription(action).assertIsFocused()
                move(FocusDirection.Left)
                onNodeWithTag(row).assertIsFocused()
            }
        }

    @Test
    fun `right at the end of a search text reaches clear, which empties the field and gives focus back`() =
        runComposeUiTest {
            lateinit var state: TextFieldState
            setDodoContent {
                state = rememberTextFieldState("dodo")
                DodoSearchField(state = state, placeholder = "Search", onSearch = {}, modifier = Modifier.testTag("field"))
            }
            field("field").requestFocus()
            runOnIdle { state.edit { selection = TextRange(3) } }
            press("field", Key.DirectionRight)
            field("field").assertIsFocused()
            press("field", Key.DirectionRight)
            onNode(isFocused()).performClick()
            waitForIdle()
            assertEquals("", state.text.toString())
            field("field").assertIsFocused()
        }

    @Test
    fun `left at the start of a field leaves it`() =
        runComposeUiTest {
            setDodoContent {
                Row {
                    DodoIconButton(Lucide.Ellipsis, contentDescription = "Before", onClick = {})
                    DodoTextField(state = TextFieldState(), placeholder = "Field", modifier = Modifier.testTag("field"))
                }
            }
            field("field").requestFocus()
            press("field", Key.DirectionLeft)
            onNodeWithContentDescription("Before").assertIsFocused()
        }

    @Test
    fun `a long press opens the actions of a card without playing it`() =
        runComposeUiTest {
            var clicks = 0
            var longClicks = 0
            setDodoContent {
                MediaCard(
                    imageUrl = null,
                    title = "Card",
                    onClick = { clicks++ },
                    onLongClick = { longClicks++ },
                    modifier = Modifier.testTag("card"),
                )
            }
            onNodeWithTag("card").performTouchInput { longClick() }
            waitForIdle()
            assertEquals(0 to 1, clicks to longClicks)
        }

    @Test
    fun `chips are as tall as they look and keep room for a neighbour's focus ring`() =
        runComposeUiTest {
            setDodoContent {
                DodoChipRow(options = listOf("One", "Two"), selectedIndex = 0, onSelectedIndexChange = {})
            }
            val one = onNodeWithText("One").getBoundsInRoot()
            val two = onNodeWithText("Two").getBoundsInRoot()
            assertEquals(40.dp, one.bottom - one.top)
            assertEquals(12.dp, two.left - one.right)
        }

    @Composable
    private fun Rail(
        count: Int,
        onShowAll: (() -> Unit)? = null,
    ) {
        DodoMediaRail(title = "Rail", items = (0 until count).toList(), key = { it }, onShowAll = onShowAll) {
            MediaCard(imageUrl = null, title = "$it", onClick = {}, modifier = Modifier.testTag("card-$it"))
        }
    }

    private fun ComposeUiTest.move(direction: FocusDirection) {
        runOnIdle { focusManager.moveFocus(direction) }
        waitForIdle()
    }

    private fun ComposeUiTest.press(
        tag: String,
        key: Key,
    ) {
        field(tag).performKeyInput { pressKey(key) }
        waitForIdle()
    }

    private fun ComposeUiTest.field(tag: String) = onNode(hasSetTextAction() and hasAnyAncestor(hasTestTag(tag)))
}
