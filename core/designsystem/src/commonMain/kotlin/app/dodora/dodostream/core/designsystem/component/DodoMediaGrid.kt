package app.dodora.dodostream.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.DpSize
import app.dodora.dodostream.core.designsystem.focus.rememberListFocus
import app.dodora.dodostream.core.designsystem.focus.scrollsAsWhole
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoTheme

/**
 * A page of cards in as many columns as fit, at least two; the cards share the width, so the last column ends at the
 * margin. [cardSize] is the shape of all cards of this grid. [itemContent] gets the size of the artwork for its
 * [DodoGridCard]; a card with lower artwork keeps its caption on the line of the others. The screen returns to the card that was left, or to
 * its neighbour when it is gone; [initialFocus] makes the first card the first target of the screen.
 *
 * [header] is a full-width line above the cards that scrolls with them. A card that arrives at the start while the page
 * rests there is shown, not hidden above it.
 */
@Composable
fun <T> DodoMediaGrid(
    items: List<T>,
    key: (T) -> String,
    focusId: String,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    cardSize: MediaCardSize = MediaCardSize.Poster,
    state: LazyGridState = rememberLazyGridState(),
    initialFocus: Boolean = false,
    header: (@Composable () -> Unit)? = null,
    itemContent: @Composable (item: T, artwork: DpSize) -> Unit,
) {
    val layoutDirection = LocalLayoutDirection.current
    val gap = DodoDimens.spacing.m
    val sizes = DodoDimens.cardSizes
    val compact = DodoTheme.windowSizeClass.usesCompactCards
    val minWidth =
        when (cardSize) {
            MediaCardSize.Poster, MediaCardSize.Square -> if (compact) sizes.gridPosterCompact else sizes.gridPoster
            MediaCardSize.Landscape -> if (compact) sizes.gridLandscapeCompact else sizes.gridLandscape
        }
    val ratio =
        when (cardSize) {
            MediaCardSize.Poster -> POSTER_RATIO
            MediaCardSize.Square -> SQUARE_RATIO
            MediaCardSize.Landscape -> LANDSCAPE_RATIO
        }
    val keys = remember(items) { items.map(key) }
    val focus = rememberListFocus(focusId, keys, state, firstIndex = if (header == null) 0 else 1)
    StayAtTop(keys, isAtTop = { !state.canScrollBackward }, toTop = { state.requestScrollToItem(0) })
    BoxWithConstraints(modifier.fillMaxSize()) {
        val width = maxWidth - contentPadding.calculateStartPadding(layoutDirection) - contentPadding.calculateEndPadding(layoutDirection)
        val columns = ((width + gap) / (minWidth + gap)).toInt().coerceAtLeast(2)
        val cardWidth = (width - gap * (columns - 1)) / columns
        val artwork = DpSize(cardWidth, cardWidth * ratio)
        val itemHeight = artwork.height + DodoDimens.spacing.s + sizes.captionHeight
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            state = state,
            modifier = Modifier.fillMaxSize(),
            contentPadding = contentPadding,
            horizontalArrangement = Arrangement.spacedBy(gap),
            verticalArrangement = Arrangement.spacedBy(gap),
        ) {
            if (header != null) item(key = HEADER, span = { GridItemSpan(maxLineSpan) }, contentType = HEADER) { header() }
            itemsIndexed(items, key = { index, _ -> keys[index] }, contentType = { _, _ -> "card" }) { index, item ->
                Box(
                    Modifier
                        .fadesInPlace(this)
                        .then(focus.item(index, initial = initialFocus && index == 0))
                        .heightIn(min = itemHeight)
                        .scrollsAsWhole(),
                    contentAlignment = Alignment.BottomStart,
                ) {
                    itemContent(item, artwork)
                }
            }
        }
    }
}

/**
 * Artwork with its name and one more line below it, for a [DodoMediaGrid]. The lines have a reserved height, so focus
 * and artwork never move the grid.
 */
@Composable
fun DodoGridCard(
    imageUrl: String?,
    title: String,
    artwork: DpSize,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    animatedUrl: String? = null,
    badge: String? = null,
    progress: Float? = null,
    watched: Boolean = false,
    onLongClick: (() -> Unit)? = null,
) {
    val colors = DodoTheme.colors
    Column(
        modifier = modifier.width(artwork.width).semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.s),
    ) {
        MediaArtSurface(
            size = artwork,
            imageUrl = imageUrl,
            title = title,
            accessibleName = title,
            onClick = onClick,
            onLongClick = onLongClick,
            animatedUrl = animatedUrl,
            overlay = { ArtworkMarks(badge = badge, progress = progress, watched = watched) },
        )
        Column(Modifier.heightIn(min = DodoDimens.cardSizes.captionHeight).padding(horizontal = DodoDimens.spacing.xs)) {
            DodoText(text = title, style = DodoTheme.typography.bodySmall, color = colors.onSurface, maxLines = 1)
            if (subtitle != null) {
                DodoText(text = subtitle, style = DodoTheme.typography.bodySmall, color = colors.onSurfaceVariant, maxLines = 1)
            }
        }
    }
}

/** A lazy list holds on to its first visible item. At the very top that would hide what arrives before it. */
@Composable
internal fun StayAtTop(
    keys: List<String>,
    isAtTop: () -> Boolean,
    toTop: () -> Unit,
) {
    val shown = remember { mutableListOf<String>() }
    SideEffect {
        if (shown == keys) return@SideEffect
        if (shown.isNotEmpty() && isAtTop()) toTop()
        shown.clear()
        shown.addAll(keys)
    }
}

private const val HEADER = "dodo-grid-header"
private const val POSTER_RATIO = 1.5f
private const val SQUARE_RATIO = 1f
private const val LANDSCAPE_RATIO = 9f / 16f
