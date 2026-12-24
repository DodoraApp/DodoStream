package app.dodora.dodostream.shared.feature.library

import androidx.compose.runtime.Immutable
import app.dodora.dodostream.core.model.CalendarDay
import app.dodora.dodostream.core.model.PlayId
import app.dodora.dodostream.core.model.library.HistoryEntry
import app.dodora.dodostream.core.model.library.HistoryFilter
import app.dodora.dodostream.core.model.library.HistoryOverview
import app.dodora.dodostream.core.model.library.TitleKind
import app.dodora.dodostream.core.model.library.searchName
import app.dodora.dodostream.core.model.rules.TimelineDay
import app.dodora.dodostream.shared.artwork.libraryArtwork
import app.dodora.dodostream.shared.time.timeOfLocal
import app.dodora.dodostream.shared.title.PlayTarget
import app.dodora.dodostream.shared.title.ShownTitle
import app.dodora.dodostream.shared.title.playTarget
import app.dodora.dodostream.shared.title.toShownTitle

/** Which part of History to show. */
internal sealed interface HistoryPeriod {
    data object AnyTime : HistoryPeriod

    data class Days(
        val count: Int,
    ) : HistoryPeriod

    data class Year(
        val number: Int,
    ) : HistoryPeriod
}

/** What the user chose. */
@Immutable
internal data class HistoryChoice(
    val kind: TitleKind? = null,
    val period: HistoryPeriod = HistoryPeriod.AnyTime,
    /** As typed. */
    val name: String = "",
)

internal fun HistoryChoice.toFilter(now: Long): HistoryFilter {
    fun startOf(year: Int) = timeOfLocal(CalendarDay(year, 1, 1).startMillis)
    val years = period as? HistoryPeriod.Year
    return HistoryFilter(
        kind = kind,
        name = searchName(name).ifEmpty { null },
        from = (period as? HistoryPeriod.Days)?.let { now - it.count * DAY_MILLIS } ?: years?.let { startOf(it.number) },
        until = years?.let { startOf(it.number + 1) },
    )
}

/** The periods that leave something out, for a timeline that begins at [firstDay]. */
internal fun periods(
    firstDay: CalendarDay,
    today: CalendarDay,
): List<HistoryPeriod> {
    val age = (today.startMillis - firstDay.startMillis) / DAY_MILLIS
    return buildList {
        add(HistoryPeriod.AnyTime)
        addAll(listOf(LAST_WEEK, LAST_MONTH).filter { age >= it }.map(HistoryPeriod::Days))
        if (firstDay.year < today.year) (today.year downTo firstDay.year).forEach { add(HistoryPeriod.Year(it)) }
    }
}

internal const val LAST_WEEK = 7
internal const val LAST_MONTH = 30
internal const val DAY_MILLIS = 86_400_000L

/** A line of the timeline. */
@Immutable
internal sealed interface HistoryRow {
    val key: String

    data class Day(
        val day: CalendarDay,
    ) : HistoryRow {
        override val key = "day-${day.startMillis}"
    }

    /** One viewing. [isInGroup] marks an episode below the open row of its series, which has the name of the title. */
    data class Single(
        override val key: String,
        val entry: HistoryEntry,
        val isInGroup: Boolean = false,
    ) : HistoryRow {
        val title: ShownTitle = entry.title.toShownTitle()
        val imageUrl: String? =
            entry.run { episode?.image ?: title.background ?: title.poster }?.let(::libraryArtwork)

        fun target(): PlayTarget = playTarget(title, entry.title.id, entry.title.defaultVideoId, entry.episode)
    }

    /** Several episodes of a series on one day. */
    data class Group(
        override val key: String,
        val entries: List<HistoryEntry>,
        val isOpen: Boolean,
    ) : HistoryRow {
        val title: ShownTitle = entries.first().title.toShownTitle()
        val imageUrl: String? =
            entries
                .first()
                .run { title.background ?: episode?.image ?: title.poster }
                ?.let(::libraryArtwork)
        val ids: List<PlayId> get() = entries.map { it.id }
    }
}

/** The lines below each other, with the episodes of every group whose key is in [open]. */
internal fun historyRows(
    days: List<TimelineDay>,
    open: Set<String>,
): List<HistoryRow> =
    buildList {
        days.forEach { day ->
            add(HistoryRow.Day(day.day))
            day.items.forEach { item ->
                if (item.entries.size == 1) {
                    add(HistoryRow.Single(item.key, item.latest))
                } else {
                    val isOpen = item.key in open
                    add(HistoryRow.Group(item.key, item.entries, isOpen))
                    if (isOpen) item.entries.forEach { add(HistoryRow.Single("${item.key}-${it.id.value}", it, isInGroup = true)) }
                }
            }
        }
    }

/** The whole page of History. */
@Immutable
internal data class HistoryState(
    val rows: List<HistoryRow>,
    val choice: HistoryChoice,
    /** Nothing was ever watched, whatever the filter says. */
    val isEmpty: Boolean,
    val today: CalendarDay,
    val kinds: List<TitleKind>,
    val periods: List<HistoryPeriod>,
)

internal fun historyState(
    rows: List<HistoryRow>,
    choice: HistoryChoice,
    overview: HistoryOverview?,
    today: CalendarDay,
    dayOf: (at: Long) -> CalendarDay,
): HistoryState {
    val kinds = overview?.kinds.orEmpty()
    return HistoryState(
        rows = rows,
        choice = choice,
        isEmpty = overview == null,
        today = today,
        kinds = TitleKind.entries.filter { (it in kinds && kinds.size > 1) || it == choice.kind },
        periods = overview?.let { periods(dayOf(it.firstAt), today) }.orEmpty().let { if (choice.period in it) it else it + choice.period },
    )
}
