package app.dodora.dodostream.core.designsystem.focus

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import kotlinx.coroutines.channels.Channel

/** A focusable control of a screen: a single control has no [list], a list item also knows where it was. */
internal data class FocusTarget(
    val list: String?,
    val key: String,
    val index: Int = 0,
)

/**
 * Where focus belongs on one screen: its first target, and the control that was focused last. The rules are the same
 * everywhere:
 *
 * - A screen that opens focuses its first target; a screen that comes back focuses the control that was left.
 * - If that item is gone, or disappears while it has focus, its neighbour takes over.
 * - Content that arrives late may take focus only while nothing on the screen has had it yet, or if the control that had
 *   it is gone: "Try again" leaves with the failure it belongs to.
 *
 * Nothing here is snapshot state, so moving focus never recomposes a screen.
 */
@Stable
internal class ScreenFocus(
    var last: FocusTarget? = null,
) {
    /** Controls and lists on screen; [arrivals] signals a new one to a screen that still waits for its target. */
    private val requesters = mutableMapOf<Pair<String?, String>, FocusRequester>()
    private val lists = mutableMapOf<String, ListFocus>()
    private val arrivals = Channel<Unit>(Channel.CONFLATED)
    var initial: FocusRequester? = null

    /** The rows of the page, if it has some. */
    var rows: RowFocus? = null
    var hasFocus = false

    /** What focus just left. */
    private val left = Channel<FocusTarget>(Channel.CONFLATED)

    fun onLeft(target: FocusTarget) {
        left.trySend(target)
    }

    /** A list looks after its items itself, as long as it is there. */
    private fun isGone(target: FocusTarget) = requesters[target.list to target.key] == null && lists[target.list] == null

    /** Finds a new place for focus each time the control that had it is gone, and not just left by the user. */
    suspend fun replaceLost(mayTake: () -> Boolean) {
        for (target in left) {
            withFrameNanos {}
            if (!hasFocus && isGone(target)) focusOnArrival(mayTake)
        }
    }

    fun startAt(requester: FocusRequester) {
        initial = requester
        arrivals.trySend(Unit)
    }

    fun register(
        list: String?,
        key: String,
        requester: FocusRequester,
    ) {
        requesters[list to key] = requester
        arrivals.trySend(Unit)
    }

    fun unregister(
        list: String?,
        key: String,
        requester: FocusRequester,
    ) {
        if (requesters[list to key] === requester) requesters.remove(list to key)
    }

    fun register(list: ListFocus) {
        lists[list.id] = list
        arrivals.trySend(Unit)
    }

    fun unregister(list: ListFocus) {
        if (lists[list.id] === list) lists.remove(list.id)
    }

    /**
     * Waits until the last or the first target is there and focuses it, unless something else got focus before or
     * [mayTake] says that the user is somewhere else by now.
     */
    suspend fun focusOnArrival(mayTake: () -> Boolean) {
        withFrameNanos {}
        while (!hasFocus && mayTake()) {
            if (focusLast() || focusNextRow() || initial.tryFocus()) return
            arrivals.receive()
            withFrameNanos {}
        }
    }

    /** For focus that enters the screen by D-pad. */
    fun enter(): Boolean = last?.let { requesters[it.list to it.key] }.tryFocus() || initial.tryFocus()

    private suspend fun focusLast(): Boolean {
        val target = last ?: return false
        if (requesters[target.list to target.key].tryFocus()) return true
        val list = lists[target.list] ?: return false
        return focusItem(list, list.keys.indexOf(target.key).takeIf { it >= 0 } ?: target.index)
    }

    /** A card that is gone together with its row; without a row, such as "Try again", the page begins anew. */
    private suspend fun focusNextRow(): Boolean = last?.list != null && rows?.focusHeir() == true

    /** Focuses the item at [index], or the last one of a shorter list. A heading there passes focus on to its neighbours. */
    suspend fun focusItem(
        list: ListFocus,
        index: Int,
    ): Boolean {
        if (list.keys.isEmpty()) return false
        val position = index.coerceIn(list.keys.indices)
        if (requesters[list.id to list.keys[position]] == null) {
            list.scrollToItem(position + list.firstIndex)
            withFrameNanos {}
        }
        return listOf(position, position + 1, position - 1, position - 2).any { near ->
            list.keys.getOrNull(near)?.let { requesters[list.id to it] }.tryFocus()
        }
    }

    companion object {
        val Saver =
            listSaver<ScreenFocus, Any>(
                save = { focus -> focus.last?.let { listOf(it.list.orEmpty(), it.key, it.index) }.orEmpty() },
                restore = { saved ->
                    ScreenFocus(
                        if (saved.isEmpty()) {
                            null
                        } else {
                            FocusTarget((saved[0] as String).ifEmpty { null }, saved[1] as String, saved[2] as Int)
                        },
                    )
                },
            )
    }
}

private fun FocusRequester?.tryFocus(): Boolean =
    try {
        this?.requestFocus() == true
    } catch (_: IllegalStateException) {
        // The control is registered but not attached yet, or it is just leaving.
        false
    }

private val LocalScreenFocus = staticCompositionLocalOf<ScreenFocus?> { null }

/** Knows the screen that had focus last, so a layer in the same window can give it back to exactly that place. */
@Stable
internal class FocusReturn {
    /** The group of the screen; entering it by any direction restores its focused item. */
    var screen: FocusRequester? = null
}

/** The screen in a panel, so that the panel knows whether its content looks for its first focus itself. */
internal class LayerFocus {
    var screen: ScreenFocus? = null

    val isLookedAfter: Boolean get() = screen?.initial != null
}

internal val LocalLayerFocus = staticCompositionLocalOf<LayerFocus?> { null }

internal val LocalFocusReturn = staticCompositionLocalOf<FocusReturn?> { null }

/**
 * The root of every page, tab and panel. It gives the screen its first focus, restores the last one, and lets the D-pad
 * re-enter it where it was left. [takesFocus] is asked before the screen takes focus by itself: who moves through the
 * rail keeps it there. Another [request] asks the screen to take focus once more, as when its tab is chosen again. Controls take part through [screenFocus], list items through [rememberListFocus].
 */
@Composable
fun DodoScreenFocus(
    modifier: Modifier = Modifier,
    takesFocus: () -> Boolean = { true },
    request: Any = Unit,
    content: @Composable () -> Unit,
) {
    val screen = rememberSaveable(saver = ScreenFocus.Saver) { ScreenFocus() }
    val currentTakesFocus by rememberUpdatedState(takesFocus)
    val group = remember { FocusRequester() }
    val focusReturn = LocalFocusReturn.current
    DisposableEffect(focusReturn, group) {
        onDispose { if (focusReturn?.screen === group) focusReturn.screen = null }
    }
    val layer = LocalLayerFocus.current
    DisposableEffect(layer, screen) {
        layer?.screen = screen
        onDispose { if (layer?.screen === screen) layer.screen = null }
    }
    LaunchedEffect(screen, request) {
        screen.focusOnArrival { currentTakesFocus() }
        screen.replaceLost { currentTakesFocus() }
    }
    Box(
        modifier
            .onFocusChanged {
                screen.hasFocus = it.hasFocus
                if (it.hasFocus) focusReturn?.screen = group
            }.directionalFocusEntry(group) { screen.enter() }
            .focusGroup(),
    ) {
        CompositionLocalProvider(LocalScreenFocus provides screen, content = content)
    }
}

/** Focuses the first target of the screen, if it is there. */
@Composable
internal fun screenStart(): () -> Boolean {
    val screen = LocalScreenFocus.current
    return { screen?.initial.tryFocus() }
}

/**
 * Lets the screen return to this control. [id] is stable and unique on the screen. Give it to every control that opens
 * something; [initial] marks the first target of the screen.
 */
@Composable
fun Modifier.screenFocus(
    id: String,
    initial: Boolean = false,
): Modifier {
    val screen = LocalScreenFocus.current ?: return this
    return focusTarget(screen, FocusTarget(list = null, key = id), initial)
}

/** For a control that leaves together with its [row] of the page. The row that takes its place gets the focus then. */
@Composable
internal fun Modifier.rowFocus(
    row: String,
    id: String,
): Modifier {
    val screen = LocalScreenFocus.current ?: return this
    return focusTarget(screen, FocusTarget(list = row, key = id))
}

/** The first target of the screen is whatever comes first in this group, if [enabled]. */
@Composable
internal fun Modifier.screenFocusStart(enabled: Boolean): Modifier {
    val screen = LocalScreenFocus.current ?: return this
    val requester = remember { FocusRequester() }
    DisposableEffect(screen, enabled) {
        if (enabled) screen.startAt(requester)
        onDispose { if (screen.initial === requester) screen.initial = null }
    }
    return focusRequester(requester)
}

@Composable
private fun Modifier.focusTarget(
    screen: ScreenFocus,
    target: FocusTarget,
    initial: Boolean = false,
): Modifier {
    val requester = remember { FocusRequester() }
    val currentTarget by rememberUpdatedState(target)
    DisposableEffect(screen, target.list, target.key, initial) {
        if (initial) screen.initial = requester
        screen.register(target.list, target.key, requester)
        onDispose {
            screen.unregister(target.list, target.key, requester)
            if (screen.initial === requester) screen.initial = null
        }
    }
    return this
        .onFocusChanged {
            if (it.hasFocus) {
                screen.last = currentTarget
            } else if (screen.last == currentTarget) {
                screen.onLeft(currentTarget)
            }
        }.focusRequester(requester)
}

/** The items of one lazy list on a screen; see [rememberListFocus]. */
@Stable
class ListFocus internal constructor(
    private val screen: ScreenFocus?,
    internal val id: String,
    /** How many items the list shows before the first of [keys]. */
    internal val firstIndex: Int,
    internal val scrollToItem: suspend (index: Int) -> Unit,
) {
    internal var keys: List<String> = emptyList()

    /** The item that was removed while it had focus, and the neighbour that took over. */
    internal var removed: Pair<String, String?>? = null

    /** Applied to the item at [index]. [initial] marks the first target of the screen. */
    @Composable
    fun item(
        index: Int,
        initial: Boolean = false,
    ): Modifier {
        val key = keys.getOrNull(index)
        return if (screen == null || key == null) Modifier else Modifier.focusTarget(screen, FocusTarget(id, key, index), initial)
    }
}

/**
 * Focus for the items of a lazy list or rail with the given [state]. [keys] are the stable item keys in display order;
 * [id] is unique on the screen. If the focused item is removed, focus goes to the one that takes its place, and back to
 * the item if it returns (undo) before focus has moved on.
 */
@Composable
fun rememberListFocus(
    id: String,
    keys: List<Any>,
    state: LazyListState,
): ListFocus = rememberListFocus(id, keys, state, firstIndex = 0) { state.scrollToItem(it) }

/** The same for a grid, which may show [firstIndex] items of its own before the first of [keys]. */
@Composable
fun rememberListFocus(
    id: String,
    keys: List<Any>,
    state: LazyGridState,
    firstIndex: Int = 0,
): ListFocus = rememberListFocus(id, keys, state, firstIndex) { state.scrollToItem(it) }

@Composable
private fun rememberListFocus(
    id: String,
    keys: List<Any>,
    state: ScrollableState,
    firstIndex: Int,
    scrollToItem: suspend (index: Int) -> Unit,
): ListFocus {
    val screen = LocalScreenFocus.current
    val list = remember(screen, id, state, firstIndex) { ListFocus(screen, id, firstIndex, scrollToItem) }
    val names = remember(keys) { keys.map(Any::toString) }
    // Decided while composing, before the removed item leaves and the platform hands its focus to someone else.
    val gone =
        remember(names) {
            screen?.last?.takeIf { screen.hasFocus && it.list == id && it.key !in names }
        }
    list.keys = names
    DisposableEffect(screen, list) {
        screen?.register(list)
        onDispose { screen?.unregister(list) }
    }
    LaunchedEffect(names) {
        if (screen == null) return@LaunchedEffect
        if (gone != null) {
            withFrameNanos {}
            if (!screen.focusItem(list, gone.index)) screen.enter()
            list.removed = gone.key to screen.last?.key
            return@LaunchedEffect
        }
        val (key, neighbour) = list.removed ?: return@LaunchedEffect
        val index = names.indexOf(key)
        if (index < 0) return@LaunchedEffect
        list.removed = null
        if (screen.last?.key != neighbour) return@LaunchedEffect
        screen.last = FocusTarget(id, key, index)
        if (screen.hasFocus) {
            withFrameNanos {}
            screen.focusItem(list, index)
        }
    }
    return list
}

/** Which row of a page has focus. Each row has a list of its own; this is for the case that a whole row goes. */
@Stable
internal class RowFocus(
    private var current: String? = null,
    private var index: Int = 0,
) {
    var keys: List<String> = emptyList()
    var scrollToRow: suspend (index: Int) -> Unit = {}
    private val requesters = mutableMapOf<String, FocusRequester>()

    val isGone: Boolean get() = current != null && current !in keys

    /** The place of the row that had focus and is gone now. */
    val lostPlace: Int? get() = index.takeIf { isGone }

    /** Applied to the row [key], which is the one at [place]. */
    fun row(
        key: String,
        place: Int,
    ): Modifier =
        Modifier
            .onFocusChanged {
                if (it.hasFocus) {
                    current = key
                    index = place
                }
            }.focusRequester(requesters.getOrPut(key) { FocusRequester() })

    /** Focuses the row that took the place of the one that is gone, or the nearest one with something to focus. */
    suspend fun focusHeir(): Boolean = isGone && focusRowAt(index)

    suspend fun focusRowAt(index: Int): Boolean {
        if (keys.isEmpty()) return false
        val place = index.coerceAtMost(keys.lastIndex)
        scrollToRow(place)
        withFrameNanos {}
        return listOf(place, place - 1, place + 1).any { near -> keys.getOrNull(near)?.let { requesters[it] }.tryFocus() }
    }

    companion object {
        val Saver =
            listSaver<RowFocus, Any>(
                save = { listOf(it.current.orEmpty(), it.index) },
                restore = { RowFocus((it[0] as String).ifEmpty { null }, it[1] as Int) },
            )
    }
}

/**
 * Focus for the rows of a page with the given [keys]. When a row goes together with the card that has focus, the row that
 * takes its place gets it, also when that happened while another page was open.
 */
@Composable
internal fun rememberRowFocus(
    keys: List<String>,
    scrollToRow: suspend (index: Int) -> Unit,
): RowFocus {
    val screen = LocalScreenFocus.current
    val rows = rememberSaveable(saver = RowFocus.Saver) { RowFocus() }
    rows.keys = keys
    rows.scrollToRow = scrollToRow
    // Decided while composing: a frame later, Android has handed the focus of the row to a neighbour.
    val lostPlace = remember(keys) { rows.lostPlace.takeIf { screen != null && screen.hasFocus && screen.last?.list != null } }
    DisposableEffect(screen, rows) {
        screen?.rows = rows
        onDispose { if (screen?.rows === rows) screen.rows = null }
    }
    LaunchedEffect(keys) {
        if (lostPlace != null) {
            withFrameNanos {}
            rows.focusRowAt(lostPlace)
        }
    }
    return rows
}
