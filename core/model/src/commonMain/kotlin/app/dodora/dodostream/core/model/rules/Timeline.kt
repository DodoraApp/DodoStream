package app.dodora.dodostream.core.model.rules

import app.dodora.dodostream.core.model.CalendarDay
import app.dodora.dodostream.core.model.library.HistoryEntry
import app.dodora.dodostream.core.model.library.TitleKind

/** The viewings of one day, newest first. */
data class TimelineDay(
    val day: CalendarDay,
    val items: List<TimelineItem>,
)

/** One viewing, or all episodes of a series on one day. */
data class TimelineItem(
    /** Stays the same while entries come and go. */
    val key: String,
    /** Newest first, never empty. */
    val entries: List<HistoryEntry>,
) {
    val latest: HistoryEntry get() = entries.first()
}

/**
 * [entries], newest first, by the days of the user. A series has the place of its latest episode of the day. [localMillis]
 * turns a time into the one a clock on the wall shows.
 */
fun timeline(
    entries: List<HistoryEntry>,
    localMillis: (at: Long) -> Long,
): List<TimelineDay> =
    entries
        .groupBy { CalendarDay.of(localMillis(it.playedAt)) }
        .map { (day, ofDay) ->
            val items =
                ofDay
                    .groupBy { if (it.title.kind == TitleKind.Series) "${day.startMillis}-${it.title.id.value}" else "${it.id.value}" }
                    .map { (key, together) -> TimelineItem(key, together) }
            TimelineDay(day, items)
        }
