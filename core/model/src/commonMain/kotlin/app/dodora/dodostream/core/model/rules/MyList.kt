package app.dodora.dodostream.core.model.rules

import app.dodora.dodostream.core.model.TitleId
import app.dodora.dodostream.core.model.library.ContinueItem
import app.dodora.dodostream.core.model.library.ListEntry
import app.dodora.dodostream.core.model.library.TitleKind
import app.dodora.dodostream.core.model.library.searchName

/** A title of My List and how far somebody is with it. */
data class ListedTitle(
    val entry: ListEntry,
    /** What to resume or start next. Null for a title nobody has begun, and for one with nothing left. */
    val next: ContinueItem? = null,
    /** Everything released so far was watched. */
    val isCaughtUp: Boolean = false,
    /** Nothing more will come either. */
    val isFinished: Boolean = false,
) {
    val id: TitleId get() = entry.title.id
    val hasNewEpisode: Boolean get() = next?.isNewEpisode == true
    val isBegun: Boolean get() = entry.isStarted || next != null

    /** Kept, because typing in the search compares it again with every letter. */
    internal val searchName: String by lazy { searchName(entry.title.name) }
}

enum class ListOrder {
    /** New episodes first, then what was added last. */
    Automatic,
    RecentlyAdded,
    Title,
    Year,
}

enum class ListProgress {
    /** Nobody has begun it. */
    Unwatched,

    /** Begun, with something left to watch. */
    Started,
}

data class ListFilter(
    val kind: TitleKind? = null,
    val progress: ListProgress? = null,
    /** As the user typed it. */
    val name: String = "",
) {
    val isEmpty: Boolean get() = kind == null && progress == null && name.isBlank()
}

fun List<ListedTitle>.filteredBy(filter: ListFilter): List<ListedTitle> {
    val name = searchName(filter.name)
    return filter { listed ->
        (filter.kind == null || listed.entry.title.kind == filter.kind) &&
            when (filter.progress) {
                ListProgress.Unwatched -> !listed.isBegun
                ListProgress.Started -> listed.isBegun && !listed.isCaughtUp
                null -> true
            } &&
            (name.isEmpty() || name in listed.searchName)
    }
}

fun List<ListedTitle>.sortedBy(order: ListOrder): List<ListedTitle> {
    val latest = compareByDescending<ListedTitle> { it.entry.addedAt }.thenByDescending { it.id.value }
    return when (order) {
        ListOrder.Automatic -> {
            sortedWith(
                compareByDescending<ListedTitle> { it.hasNewEpisode }
                    .thenByDescending { if (it.hasNewEpisode) it.next?.activeAt else null }
                    .then(latest),
            )
        }

        ListOrder.RecentlyAdded -> {
            sortedWith(latest)
        }

        ListOrder.Title -> {
            sortedWith(compareBy<ListedTitle> { it.searchName }.then(latest))
        }

        ListOrder.Year -> {
            sortedWith(compareByDescending<ListedTitle> { it.entry.title.year ?: Int.MIN_VALUE }.then(latest))
        }
    }
}
