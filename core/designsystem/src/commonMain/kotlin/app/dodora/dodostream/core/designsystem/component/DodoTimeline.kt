package app.dodora.dodostream.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import app.dodora.dodostream.core.designsystem.focus.rememberListFocus
import app.dodora.dodostream.core.designsystem.focus.scrollsAsWhole
import app.dodora.dodostream.core.designsystem.theme.DodoDimens

/**
 * A long list of rows below headings, which [isHeading] names; it may grow at its end while somebody scrolls. [onEndNear]
 * asks for more, again for each new list: more entries may hide in a row that is already there. The screen returns to the row that was left, or to its neighbour when
 * it is gone; [initialFocus] makes the first row the first target of the screen.
 */
@Composable
fun <T> DodoTimeline(
    items: List<T>,
    key: (T) -> String,
    isHeading: (T) -> Boolean,
    focusId: String,
    contentPadding: PaddingValues,
    onEndNear: () -> Unit,
    modifier: Modifier = Modifier,
    state: LazyListState = rememberLazyListState(),
    initialFocus: Boolean = false,
    itemContent: @Composable (item: T) -> Unit,
) {
    val keys = remember(items) { items.map(key) }
    val focus = rememberListFocus(focusId, keys, state)
    val currentOnEndNear by rememberUpdatedState(onEndNear)
    StayAtTop(keys, isAtTop = { !state.canScrollBackward }, toTop = { state.requestScrollToItem(0) })
    LaunchedEffect(state, items) {
        snapshotFlow {
            val last =
                state.layoutInfo.visibleItemsInfo
                    .lastOrNull()
                    ?.index ?: 0
            last >= items.size - ROWS_AHEAD
        }.collect { isNear -> if (isNear) currentOnEndNear() }
    }
    LazyColumn(
        state = state,
        modifier = modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.s),
    ) {
        itemsIndexed(items, key = { index, _ -> keys[index] }, contentType = { _, item -> isHeading(item) }) { index, item ->
            val target = if (isHeading(item)) Modifier else focus.item(index, initial = initialFocus && index <= 1).scrollsAsWhole()
            Box(target) { itemContent(item) }
        }
    }
}

/** Far enough for a page to arrive before somebody who holds the key down reaches the end. */
private const val ROWS_AHEAD = 40
