package app.dodora.dodostream.core.designsystem.component

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.dodora.dodostream.core.designsystem.focus.screenStart
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import app.dodora.dodostream.core.designsystem.theme.DodoWidthSizeClass
import kotlinx.coroutines.launch

/** The list or grid below the header of a [DodoScrollAwayPage]. Each content of the page says with [Follow] which one it is. */
@Stable
class DodoScrollAwayState {
    internal var scrolled: Scrolled? by mutableStateOf(null)

    internal class Scrolled(
        val state: ScrollableState,
        /** Where the first item is, or null once it has left the window. */
        val firstItem: () -> Int?,
        val toTop: suspend () -> Unit,
    )

    @Composable
    fun Follow(list: LazyListState) =
        Follow(
            remember(list) {
                Scrolled(
                    state = list,
                    firstItem = {
                        list.layoutInfo.visibleItemsInfo
                            .firstOrNull()
                            ?.takeIf { it.index == 0 }
                            ?.offset
                    },
                    toTop = { list.animateScrollToItem(0) },
                )
            },
        )

    @Composable
    fun Follow(grid: LazyGridState) =
        Follow(
            remember(grid) {
                Scrolled(
                    state = grid,
                    firstItem = {
                        grid.layoutInfo.visibleItemsInfo
                            .firstOrNull()
                            ?.takeIf { it.index == 0 }
                            ?.offset
                            ?.y
                    },
                    toTop = { grid.animateScrollToItem(0) },
                )
            },
        )

    @Composable
    private fun Follow(next: Scrolled) {
        DisposableEffect(this, next) {
            scrolled = next
            onDispose { if (scrolled === next) scrolled = null }
        }
    }
}

/**
 * A page whose [header] (tabs, search, filters) scrolls away with the list or grid below it, and comes back at its start.
 * The header is no part of the list: it keeps its focus and text while [content] changes. The content fills the page, gets
 * the height of the header to begin below it, and names its list to [state].
 */
@Composable
fun DodoScrollAwayPage(
    header: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    state: DodoScrollAwayState = remember { DodoScrollAwayState() },
    content: @Composable (headerHeight: Dp) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val body = remember { FocusRequester() }
    val start = screenStart()
    SubcomposeLayout(modifier) { constraints ->
        val head =
            subcompose(Part.Header) {
                val scrolled = state.scrolled
                Box(
                    Modifier
                        .leavesDownwardTo(body, start)
                        .onFocusChanged {
                            if (it.hasFocus && scrolled?.state?.canScrollBackward == true) scope.launch { scrolled.toTop() }
                        }
                        // A finger may start to scroll on the header too.
                        .then(
                            if (scrolled == null) {
                                Modifier
                            } else {
                                Modifier.scrollable(
                                    state = scrolled.state,
                                    orientation = Orientation.Vertical,
                                    overscrollEffect = null,
                                    reverseDirection = true,
                                    bringIntoViewSpec = StaysPut,
                                )
                            },
                        ),
                ) { header() }
            }.map { it.measure(constraints.copy(minWidth = constraints.maxWidth, minHeight = 0)) }
        val headerHeight = head.maxOfOrNull { it.height } ?: 0
        val page =
            subcompose(
                Part.Content,
            ) { Box(Modifier.entersFromAbove(body)) { content(headerHeight.toDp()) } }.map { it.measure(constraints) }
        layout(constraints.maxWidth, constraints.maxHeight) {
            page.forEach { it.place(0, 0) }
            val list = state.scrolled
            val isEmpty = list == null || !list.state.canScrollBackward
            val y = if (isEmpty) 0 else list.firstItem()?.coerceIn(-headerHeight, 0) ?: -headerHeight
            head.forEach { it.place(0, y) }
        }
    }
}

/** Focus in the header must not move the list, as a scrollable around it does to show what is focused. */
private object StaysPut : BringIntoViewSpec {
    override fun calculateScrollDistance(
        offset: Float,
        size: Float,
        containerSize: Float,
    ): Float = 0f
}

/**
 * The list below the header begins at the top of the page, behind the header. For the search of the platform it is
 * therefore not below, and Down would end in the navigation. This leads to where focus was in the list, or to its start.
 */
private fun Modifier.leavesDownwardTo(
    body: FocusRequester,
    start: () -> Boolean,
): Modifier =
    focusProperties {
        onExit = {
            if (requestedFocusDirection == FocusDirection.Down) {
                val isInside = body.restoreFocusedChild() || start() || body.requestFocus()
                if (!isInside) cancelFocusChange()
            }
        }
    }.focusGroup()

private fun Modifier.entersFromAbove(body: FocusRequester): Modifier =
    focusRequester(body).focusProperties { onExit = { body.saveFocusedChild() } }.focusGroup()

private enum class Part {
    Header,
    Content,
}

/**
 * The controls at the top of a page that is all about one list: [tabs] or a heading, a [search] field, a [menu] and a row of
 * [filters]. A wide window shows the first three side by side, a phone the search below the tabs.
 */
@Composable
fun DodoPageControls(
    tabs: @Composable () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    search: (@Composable (Modifier) -> Unit)? = null,
    menu: (@Composable () -> Unit)? = null,
    filters: (@Composable RowScope.() -> Unit)? = null,
) {
    val direction = LocalLayoutDirection.current
    val windowSizeClass = DodoTheme.windowSizeClass
    val start = contentPadding.calculateStartPadding(direction)
    val end = contentPadding.calculateEndPadding(direction)
    val isNarrow = windowSizeClass.width == DodoWidthSizeClass.Compact
    val gap = Arrangement.spacedBy(DodoDimens.components.controlGap)
    val lowestRow = remember { FocusRequester() }
    Column(
        modifier =
            modifier.entersFromBelowAt(lowestRow.takeIf { filters != null }).fillMaxWidth().padding(
                top = contentPadding.calculateTopPadding() + if (windowSizeClass.usesTabBar) DodoDimens.spacing.s else 0.dp,
                bottom = DodoDimens.spacing.m,
            ),
        verticalArrangement = Arrangement.spacedBy(DodoDimens.components.controlGap),
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = DodoDimens.components.buttonHeight).padding(start = start, end = end),
            horizontalArrangement = gap,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs()
            if (!isNarrow) {
                Spacer(Modifier.weight(1f))
                search?.invoke(Modifier.width(DodoDimens.components.searchWidth))
                menu?.invoke()
            }
        }
        if (isNarrow && (search != null || menu != null)) {
            Row(
                Modifier.fillMaxWidth().padding(start = start, end = end),
                horizontalArrangement = gap,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                search?.invoke(Modifier.weight(1f))
                menu?.invoke()
            }
        }
        if (filters != null) {
            DodoFilterRow(
                contentPadding = PaddingValues(start = start, end = end),
                modifier = Modifier.focusRequester(lowestRow),
                content = filters,
            )
        }
    }
}

/** The platform measures to the middle of a row, so from the start of the page it would pass over a wide one. */
private fun Modifier.entersFromBelowAt(row: FocusRequester?): Modifier =
    focusProperties {
        onEnter = { if (requestedFocusDirection == FocusDirection.Up) row?.requestFocus() }
    }.focusGroup()

/** Chips that narrow down or sort what a page shows, in a row that scrolls when they do not fit. It runs to the edges of its parent. */
@Composable
fun DodoFilterRow(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(horizontal = DodoTheme.windowSizeClass.pageGutter),
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier = modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(contentPadding),
        horizontalArrangement = Arrangement.spacedBy(DodoDimens.components.controlGap),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}
