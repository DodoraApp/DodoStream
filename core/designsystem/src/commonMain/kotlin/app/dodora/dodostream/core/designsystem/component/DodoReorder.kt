package app.dodora.dodostream.core.designsystem.component

import androidx.compose.animation.core.animate
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.zIndex
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoMotion
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import com.composables.icons.lucide.GripVertical
import com.composables.icons.lucide.Lucide
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Changes the order of a lazy list. With a finger, an item follows its [DodoReorderHandle]. With the remote, the owner
 * calls [carry]; Up and Down then move the item until OK, which the item answers with [drop], or Back with [cancel].
 */
@Stable
class DodoReorderState internal constructor(
    private val list: LazyListState,
    private val scope: CoroutineScope,
) {
    /** The movable items in the order the owner knows. */
    internal var keys: List<String> = emptyList()
    internal var onDrop: (order: List<String>, moved: String) -> Unit = { _, _ -> }

    /** How many items the list shows before the first movable one. */
    internal var firstIndex = 0

    /** The order on screen while an item moves, and until the owner has it as well. */
    internal var order by mutableStateOf<List<String>?>(null)

    /** The item that is being moved. */
    var carried by mutableStateOf<String?>(null)
        private set
    internal var offset by mutableFloatStateOf(0f)
        private set

    /** [items] in the order to show. */
    fun <T> sorted(
        items: List<T>,
        key: (T) -> String,
    ): List<T> {
        val places = order?.withIndex()?.associate { it.value to it.index } ?: return items
        return items.sortedBy { places[key(it)] ?: Int.MAX_VALUE }
    }

    fun carry(key: String) {
        if (carried != null || key !in keys) return
        order = keys
        carried = key
    }

    fun drop() {
        val next = order
        val moved = carried
        carried = null
        offset = 0f
        if (next == null || moved == null || next == keys) order = null else onDrop(next, moved)
    }

    fun cancel() {
        carried = null
        offset = 0f
        order = null
    }

    internal fun onKey(event: KeyEvent): Boolean {
        val key = carried ?: return false
        val step =
            when (event.key) {
                Key.DirectionUp -> -1

                Key.DirectionDown -> 1

                // The item stays in hand until it is put down.
                Key.DirectionLeft, Key.DirectionRight -> return true

                else -> return false
            }
        if (event.type == KeyEventType.KeyDown) {
            move(key, step)
            scope.launch { reveal(key) }
        }
        return true
    }

    private fun move(
        key: String,
        step: Int,
    ) {
        val before = order ?: return
        val from = before.indexOf(key)
        val to = (from + step).coerceIn(before.indices)
        if (from == to) return
        order = before.toMutableList().apply { add(to, removeAt(from)) }
        // Otherwise the list would follow the item at its top edge.
        if (minOf(from, to) + firstIndex <= list.firstVisibleItemIndex) {
            list.requestScrollToItem(list.firstVisibleItemIndex, list.firstVisibleItemScrollOffset)
        }
    }

    private suspend fun reveal(key: String) {
        withFrameNanos {}
        val item = find(key) ?: return
        val hidden = item.hidden(0f)
        if (hidden != 0f) list.animateScrollBy(hidden)
    }

    internal fun drag(delta: Float) {
        val key = carried ?: return
        offset += delta
        val item = find(key) ?: return
        // The last step is not laid out yet.
        if (item.index - firstIndex != order?.indexOf(key)) return
        val center = item.offset + offset + item.size / 2f
        val target =
            list.layoutInfo.visibleItemsInfo.firstOrNull {
                it.key != key && it.key in keys && center >= it.offset &&
                    center < it.offset + it.size
            }
        if (target != null) {
            val down = target.index > item.index
            move(key, target.index - item.index)
            // The item jumps to its new place, but stays under the finger.
            offset += item.offset - if (down) target.offset + target.size - item.size else target.offset
        } else {
            offset += list.dispatchRawDelta(item.hidden(offset))
        }
    }

    internal suspend fun release() {
        animate(offset, 0f, animationSpec = DodoMotion.short()) { value, _ -> offset = value }
        drop()
    }

    private fun find(key: String): LazyListItemInfo? = list.layoutInfo.visibleItemsInfo.firstOrNull { it.key == key }

    /** How far the item reaches over the edge of the list. */
    private fun LazyListItemInfo.hidden(moved: Float): Float {
        val start = offset + moved - list.layoutInfo.viewportStartOffset
        val end = offset + moved + size - list.layoutInfo.viewportEndOffset
        return if (start < 0) start else end.coerceAtLeast(0f)
    }
}

/** [keys] are the movable items, which follow the first [firstIndex] of the list. [onDrop] gets their new order and the one that was moved. */
@Composable
fun rememberDodoReorderState(
    list: LazyListState,
    keys: List<String>,
    firstIndex: Int = 0,
    onDrop: (order: List<String>, moved: String) -> Unit,
): DodoReorderState {
    val scope = rememberCoroutineScope()
    val state = remember(list, scope) { DodoReorderState(list, scope) }
    val currentOnDrop by rememberUpdatedState(onDrop)
    state.keys = keys
    state.firstIndex = firstIndex
    state.onDrop = { order, moved -> currentOnDrop(order, moved) }
    LaunchedEffect(keys) { if (state.carried == null) state.order = null }
    return state
}

/** Applied to the lazy list: moves the carried item with Up and Down. */
fun Modifier.dodoReorderable(state: DodoReorderState): Modifier = onPreviewKeyEvent(state::onKey)

/** Around each movable item. The one in hand is lifted, the others glide out of its way. */
@Composable
fun LazyItemScope.DodoReorderItem(
    state: DodoReorderState,
    key: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val lifted = state.carried == key
    Box(
        modifier
            .zIndex(if (lifted) 1f else 0f)
            .then(if (lifted) Modifier else Modifier.animateItem())
            .graphicsLayer {
                if (lifted) {
                    translationY = state.offset
                    scaleX = LIFTED_SCALE
                    scaleY = LIFTED_SCALE
                }
            },
    ) { content() }
}

/** Where a finger takes the item. It is no focus target; the remote uses [DodoReorderState.carry]. */
@Composable
fun DodoReorderHandle(
    state: DodoReorderState,
    key: String,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    Box(
        modifier.size(DodoDimens.components.chipHeight).pointerInput(state, key) {
            detectDragGestures(
                onDragStart = { state.carry(key) },
                onDragEnd = { if (state.carried == key) scope.launch { state.release() } },
                onDragCancel = { if (state.carried == key) state.cancel() },
            ) { change, amount ->
                change.consume()
                if (state.carried == key) state.drag(amount.y)
            }
        },
        contentAlignment = Alignment.Center,
    ) {
        DodoIcon(Lucide.GripVertical, contentDescription = null, tint = DodoTheme.colors.onSurfaceVariant)
    }
}

private const val LIFTED_SCALE = 1.02f
