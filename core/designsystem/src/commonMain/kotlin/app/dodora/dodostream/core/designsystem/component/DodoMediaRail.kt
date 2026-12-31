package app.dodora.dodostream.core.designsystem.component

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.dodora.dodostream.core.designsystem.focus.SecondPlaceBringIntoViewSpec
import app.dodora.dodostream.core.designsystem.focus.directionalFocusEntry
import app.dodora.dodostream.core.designsystem.focus.rememberListFocus
import app.dodora.dodostream.core.designsystem.focus.screenFocus
import app.dodora.dodostream.core.designsystem.focus.scrollsAsWhole
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.common_more_options
import app.dodora.dodostream.core.designsystem.resources.common_show_all
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import app.dodora.dodostream.core.designsystem.theme.DodoWidthSizeClass
import com.composables.icons.lucide.ArrowRight
import com.composables.icons.lucide.ChevronRight
import com.composables.icons.lucide.Lucide
import org.jetbrains.compose.resources.stringResource

/**
 * A titled, horizontally scrolling row of cards: the building block of Home, Search and Library. It runs to the edges
 * of its parent and lines title and first card up on [contentPadding].
 *
 * While the row has more cards, focus stays in the second place and the cards move; see [SecondPlaceBringIntoViewSpec].
 *
 * Focus entering the rail lands on its first visible card, later visits return to the card that was left. The page
 * scrolls the rail to its start, title included, so moving up and down brings every rail to rest at the same height.
 *
 * [onShowAll] offers the full list: a button beside the title on tab bar windows, and a last tile in the rail on wide
 * windows, where a button above every rail would cost a D-pad step.
 *
 * [menu] are actions of the row itself, behind a "…" beside the title. Leave it empty for a remote, where that button would
 * cost a D-pad step in every row, and offer them in the menu of the cards instead.
 *
 * With a [focusId] the screen returns to the card that was left, or to its neighbour when it is gone. [initialFocus]
 * makes the first card the first target of the screen.
 *
 * [header] takes the place of the title, for example with a choice of what the rail shows. The rail opens on the card with
 * the key [startKey], with the one before it still in view; with another [focusId] it opens anew. Another [startKey]
 * moves it there, unless somebody is in the rail.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun <T> DodoMediaRail(
    title: String,
    items: List<T>,
    key: (T) -> Any,
    modifier: Modifier = Modifier,
    cardSize: MediaCardSize = MediaCardSize.Poster,
    cardWidth: Dp = cardSize.dpSize().width,
    contentPadding: PaddingValues = PaddingValues(horizontal = DodoTheme.windowSizeClass.pageGutter),
    startKey: Any? = null,
    focusId: String? = null,
    state: LazyListState = rememberRailState(focusId, items.placeBefore(startKey, key)),
    header: (@Composable () -> Unit)? = null,
    onShowAll: (() -> Unit)? = null,
    menu: List<DodoMenuItem> = emptyList(),
    initialFocus: Boolean = false,
    itemContent: @Composable (item: T) -> Unit,
) {
    val layoutDirection = LocalLayoutDirection.current
    val keys = remember(items) { items.map(key) }
    val tileAtEnd = onShowAll != null && DodoTheme.windowSizeClass.usesNavRail
    val listFocus = focusId?.let { id -> rememberListFocus(id, if (tileAtEnd) keys + SHOW_ALL_KEY else keys, state) }
    ShowInsertedAtStart(keys, state)
    var hasFocus by remember { mutableStateOf(false) }
    val shownStart = remember(state) { mutableStateOf(startKey) }
    LaunchedEffect(state, startKey) {
        if (startKey == shownStart.value) return@LaunchedEffect
        shownStart.value = startKey
        if (!hasFocus) state.scrollToItem(items.placeBefore(startKey, key))
    }
    val scrollSpec = rememberSecondPlaceSpec(cardWidth, contentPadding.calculateStartPadding(layoutDirection))
    val style = LocalRailStyle.current
    Column(modifier.fillMaxWidth().onFocusChanged { hasFocus = it.hasFocus }.scrollsAsWhole(atStart = true)) {
        if (header != null) {
            header()
        } else {
            DodoSectionHeader(
                title = title,
                onShowAll = onShowAll.takeUnless { tileAtEnd },
                showAllId = focusId?.let { "$it-show-all" },
                menu = menu,
                menuId = focusId?.let { "$it-menu" },
                modifier =
                    Modifier.padding(
                        start = contentPadding.calculateStartPadding(layoutDirection),
                        end = contentPadding.calculateEndPadding(layoutDirection),
                    ),
            )
        }
        CompositionLocalProvider(LocalBringIntoViewSpec provides scrollSpec) {
            DodoFocusRow(
                state = state,
                contentPadding = contentPadding,
                modifier = style.cardsLayer?.let { Modifier.graphicsLayer(it) } ?: Modifier,
                entryIndex = items.indexOfFirst { key(it) == startKey }.coerceAtLeast(0),
                spacing = DodoDimens.spacing.m,
                focusRoom = if (style.dense) DodoDimens.components.controlGap else DodoDimens.spacing.m,
            ) { entryModifier ->
                itemsIndexed(items, key = { _, item -> key(item) }, contentType = { _, _ -> "card" }) { index, item ->
                    val focus = listFocus?.item(index, initial = initialFocus && index == 0) ?: Modifier
                    Box(entryModifier(index).then(focus).scrollsAsWhole()) { itemContent(item) }
                }
                if (tileAtEnd) {
                    item(key = SHOW_ALL_KEY, contentType = "show-all") {
                        val focus = listFocus?.item(items.size)?.testTag("$focusId-show-all") ?: Modifier
                        Box(focus.scrollsAsWhole()) { ShowAllCard(size = cardSize, onClick = onShowAll) }
                    }
                }
            }
        }
    }
}

@Composable
private fun rememberRailState(
    focusId: String?,
    first: Int,
): LazyListState = key(focusId) { rememberLazyListState(first) }

private fun <T> List<T>.placeBefore(
    startKey: Any?,
    key: (T) -> Any,
): Int = (indexOfFirst { key(it) == startKey } - 1).coerceAtLeast(0)

/**
 * How a page wants its rails: [dense] ones have smaller cards and less air, [cardsLayer] moves the cards of a rail as
 * one layer while the page changes.
 */
@Immutable
internal class RailStyle(
    val dense: Boolean = false,
    val cardsLayer: (GraphicsLayerScope.() -> Unit)? = null,
)

internal val LocalRailStyle = compositionLocalOf { RailStyle() }

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun rememberSecondPlaceSpec(
    cardWidth: Dp,
    startPadding: Dp,
): BringIntoViewSpec {
    val density = LocalDensity.current
    return remember(density, cardWidth, startPadding) {
        with(density) {
            SecondPlaceBringIntoViewSpec(
                secondStartPx = (startPadding + cardWidth + DodoDimens.spacing.m).toPx(),
                cardWidthPx = cardWidth.toPx(),
                marginPx = DodoDimens.focus.scrollMargin.toPx(),
            )
        }
    }
}

/**
 * A lazy list holds on to its first visible item, so a card inserted right there (undo, or a new first entry) would
 * land out of sight. This shows it instead; cards inserted further ahead still do not move the rail.
 */
@Composable
private fun ShowInsertedAtStart(
    keys: List<Any>,
    state: LazyListState,
) {
    val shown = remember(state) { mutableListOf<Any>() }
    SideEffect {
        if (shown == keys) return@SideEffect
        val first = state.firstVisibleItemIndex
        val inserted = keys.getOrNull(first)
        if (shown.isNotEmpty() && inserted != null && inserted !in shown) {
            state.requestScrollToItem(first, state.firstVisibleItemScrollOffset)
        }
        shown.clear()
        shown.addAll(keys)
    }
}

private const val SHOW_ALL_KEY = "dodo-rail-show-all"

/**
 * The title of a rail or page section, with an optional "…" for its [menu] and "show all" button at its end. The screen
 * returns to them by [menuId] and [showAllId].
 */
@Composable
fun DodoSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    onShowAll: (() -> Unit)? = null,
    showAllId: String? = null,
    menu: List<DodoMenuItem> = emptyList(),
    menuId: String? = null,
) {
    val hasButton = onShowAll != null || menu.isNotEmpty()
    Row(
        modifier = modifier.fillMaxWidth().heightIn(min = if (hasButton) DodoDimens.components.buttonHeight else Dp.Unspecified),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DodoText(
            text = title,
            style = DodoTheme.typography.title,
            maxLines = if (DodoTheme.windowSizeClass.width == DodoWidthSizeClass.Compact) 2 else 1,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        if (menu.isNotEmpty()) {
            DodoOverflowMenu(
                items = menu,
                contentDescription = "${stringResource(Res.string.common_more_options)}: $title",
                modifier = if (menuId == null) Modifier else Modifier.screenFocus(menuId).testTag(menuId),
            )
        }
        if (onShowAll != null) {
            DodoIconButton(
                icon = Lucide.ChevronRight,
                contentDescription = "${stringResource(Res.string.common_show_all)}: $title",
                onClick = onShowAll,
                modifier = if (showAllId == null) Modifier else Modifier.screenFocus(showAllId).testTag(showAllId),
            )
        }
    }
}

/** The last tile of a rail on wide windows. */
@Composable
private fun ShowAllCard(
    size: MediaCardSize,
    onClick: () -> Unit,
) {
    val colors = DodoTheme.colors
    FocusableCard(size = size.dpSize(), accessibleName = null, onClick = onClick) {
        Column(
            modifier = Modifier.fillMaxSize().background(colors.surfaceContainer, CardShape).padding(DodoDimens.spacing.s),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.s, Alignment.CenterVertically),
        ) {
            DodoIcon(imageVector = Lucide.ArrowRight, contentDescription = null, size = DodoDimens.iconSizes.large)
            DodoText(
                text = stringResource(Res.string.common_show_all),
                style = DodoTheme.typography.label.copy(textAlign = TextAlign.Center),
                color = colors.onSurface,
                maxLines = 2,
            )
        }
    }
}

/**
 * A lazy row with predictable focus: it returns to the item that was left and otherwise enters at [entryIndex], or at
 * the first visible item when that one is scrolled away. Without this, focus would enter wherever the control above
 * happens to be centred. [focusRoom] is the space above and below that the ring and growth of a focused item need. Items pass their index to `entryModifier` and apply the result.
 */
@Composable
internal fun DodoFocusRow(
    state: LazyListState,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    entryIndex: Int = 0,
    spacing: Dp = DodoDimens.components.controlGap,
    focusRoom: Dp = DodoDimens.components.controlGap,
    scrollable: Boolean = true,
    content: LazyListScope.(entryModifier: @Composable (index: Int) -> Modifier) -> Unit,
) {
    val group = remember { FocusRequester() }
    val entry = remember { FocusRequester() }
    val currentEntry by remember(state, entryIndex) {
        derivedStateOf {
            val visible = state.layoutInfo.visibleItemsInfo
            if (visible.any { it.index == entryIndex }) entryIndex else state.firstVisibleItemIndex
        }
    }
    val layoutDirection = LocalLayoutDirection.current
    LazyRow(
        state = state,
        modifier = modifier.fillMaxWidth().directionalFocusEntry(group) { entry.requestFocus() },
        contentPadding =
            PaddingValues(
                start = contentPadding.calculateStartPadding(layoutDirection),
                end = contentPadding.calculateEndPadding(layoutDirection),
                top = focusRoom,
                bottom = focusRoom,
            ),
        horizontalArrangement = Arrangement.spacedBy(spacing),
        userScrollEnabled = scrollable,
    ) {
        content { index -> if (index == currentEntry) Modifier.focusRequester(entry) else Modifier }
    }
}

/**
 * A rail of skeleton cards with the exact geometry of a loaded [DodoMediaRail], so nothing jumps when it arrives.
 * [captioned] leaves the room of [DodoGridCard], [named] that of the name below a [MediaCard], [hasMenu] that of the "…" beside the title. A [title] that is known
 * already stands in place of its skeleton.
 */
@Composable
fun DodoMediaRailSkeleton(
    modifier: Modifier = Modifier,
    cardSize: MediaCardSize = MediaCardSize.Poster,
    contentPadding: PaddingValues = PaddingValues(horizontal = DodoTheme.windowSizeClass.pageGutter),
    captioned: Boolean = false,
    named: Boolean = false,
    hasMenu: Boolean = false,
    title: String? = null,
) {
    val layoutDirection = LocalLayoutDirection.current
    val card = cardSize.dpSize()
    // Half of what the button adds to the height of the title goes above it and half below.
    val titleHeight = if (hasMenu) DodoDimens.components.buttonHeight else Dp.Unspecified
    Column(modifier.fillMaxWidth()) {
        if (title != null) {
            DodoSectionHeader(
                title,
                Modifier.padding(
                    start = contentPadding.calculateStartPadding(layoutDirection),
                    end = contentPadding.calculateEndPadding(layoutDirection),
                ),
            )
        } else {
            Box(
                Modifier
                    .padding(start = contentPadding.calculateStartPadding(layoutDirection))
                    .heightIn(min = titleHeight)
                    .wrapContentHeight()
                    .width(card.width),
            ) {
                // The empty title holds the height of the real one.
                DodoText(text = "", style = DodoTheme.typography.title)
                DodoSkeleton(Modifier.matchParentSize().padding(vertical = DodoDimens.spacing.xs))
            }
        }
        DodoFocusRow(
            state = rememberLazyListState(),
            contentPadding = contentPadding,
            spacing = DodoDimens.spacing.m,
            focusRoom = DodoDimens.spacing.m,
            scrollable = false,
        ) {
            items(SKELETON_CARDS) {
                val caption = if (captioned) DodoDimens.spacing.s + DodoDimens.cardSizes.captionHeight else 0.dp
                Column(verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.s)) {
                    DodoSkeleton(modifier = Modifier.padding(bottom = caption).size(card), shape = CardShape)
                    // The empty name holds the height of the real one.
                    if (named) DodoText(text = "", style = DodoTheme.typography.bodySmall)
                }
            }
        }
    }
}

/** More than fit on any window, so the row runs off the edge like the real one. */
private const val SKELETON_CARDS = 12
