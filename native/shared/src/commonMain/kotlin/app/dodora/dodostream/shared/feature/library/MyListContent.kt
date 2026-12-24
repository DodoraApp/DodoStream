package app.dodora.dodostream.shared.feature.library

import androidx.compose.runtime.Immutable
import app.dodora.dodostream.core.model.TitleId
import app.dodora.dodostream.core.model.library.TitleKind
import app.dodora.dodostream.core.model.rules.ListFilter
import app.dodora.dodostream.core.model.rules.ListOrder
import app.dodora.dodostream.core.model.rules.ListProgress
import app.dodora.dodostream.core.model.rules.ListedTitle
import app.dodora.dodostream.core.model.rules.filteredBy
import app.dodora.dodostream.core.model.rules.sortedBy
import app.dodora.dodostream.shared.title.ShownTitle
import app.dodora.dodostream.shared.title.toShownTitle

/** A card of My List, free of any wording. */
@Immutable
internal data class MyListCard(
    val listed: ListedTitle,
) {
    val key: String = listed.id.value.toString()
    val title: ShownTitle = listed.entry.title.toShownTitle()

    /** A series nobody has begun is played from its page, because only that knows the first episode. */
    val canPlay: Boolean = title.kind != TitleKind.Series || listed.next != null

    /** Without its episodes a series cannot be marked. Those of a begun one are known. */
    val canMark: Boolean =
        !listed.isCaughtUp && (title.kind == TitleKind.Movie || (title.kind == TitleKind.Series && listed.next?.episode?.videoId != null))
}

/** The whole page of My List. */
@Immutable
internal data class MyListState(
    /** What the filter leaves, in order. */
    val cards: List<MyListCard>,
    val filter: ListFilter,
    val order: ListOrder,
    val isEmpty: Boolean,
    /** The filters that would separate something, and the chosen ones. */
    val kinds: List<TitleKind>,
    val progresses: List<ListProgress>,
    /** How many titles are watched and could go. Zero while they are too few to bother anybody. */
    val watchedTitles: Int,
) {
    /** Another view of the list starts at its top. */
    val view: Any = filter to order
}

internal fun myListState(
    titles: List<ListedTitle>,
    filter: ListFilter,
    order: ListOrder,
): MyListState {
    val kinds = titles.mapTo(mutableSetOf()) { it.entry.title.kind }
    val watched = titles.count { it.isFinished }
    return MyListState(
        cards = titles.filteredBy(filter).map(::MyListCard),
        filter = filter,
        order = order,
        isEmpty = titles.isEmpty(),
        kinds = TitleKind.entries.filter { (it in kinds && kinds.size > 1) || it == filter.kind },
        progresses =
            ListProgress.entries.filter { progress ->
                progress == filter.progress || titles.filteredBy(ListFilter(progress = progress)).size in 1..<titles.size
            },
        watchedTitles = if (watched >= WORTH_CLEARING && filter.isEmpty) watched else 0,
    )
}

private const val WORTH_CLEARING = 3

/**
 * [titles] in the order somebody sees since they opened the page: [shown] stays as it is, and what is new follows at the
 * end. A title that was just removed keeps its place for undo, so the result may name more than there are.
 */
internal fun keepOrder(
    shown: List<TitleId>,
    titles: List<ListedTitle>,
    order: ListOrder,
): List<TitleId> {
    val known = shown.toSet()
    return shown + titles.sortedBy(order).map { it.id }.filter { it !in known }
}
