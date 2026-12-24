package app.dodora.dodostream.shared.feature.library

import app.dodora.dodostream.core.model.CalendarDay
import app.dodora.dodostream.core.model.EpisodeKey
import app.dodora.dodostream.core.model.PlayId
import app.dodora.dodostream.core.model.TitleId
import app.dodora.dodostream.core.model.library.HistoryEntry
import app.dodora.dodostream.core.model.library.JournalEpisode
import app.dodora.dodostream.core.model.library.JournalTitle
import app.dodora.dodostream.core.model.library.TitleKind
import app.dodora.dodostream.core.model.rules.TimelineDay
import app.dodora.dodostream.core.model.rules.TimelineItem
import app.dodora.dodostream.shared.time.localMillis
import kotlin.test.Test
import kotlin.test.assertEquals

class HistoryContentTest {
    private val today = CalendarDay(2027, 1, 15)

    @Test
    fun `an open group shows its episodes below itself`() {
        fun entry(id: Long) =
            HistoryEntry(
                id = PlayId(id),
                playedAt = id,
                title = JournalTitle(TitleId(1), TitleKind.Series, "series", "tt1", name = "Title"),
                episode = JournalEpisode.of(EpisodeKey.of(1, id.toInt())),
            )
        val days = listOf(TimelineDay(today, listOf(TimelineItem("a", listOf(entry(3), entry(2))), TimelineItem("b", listOf(entry(1))))))

        fun rows(vararg open: String) = historyRows(days, open.toSet()).drop(1).map { it.key }
        assertEquals(listOf("a", "b"), rows())
        assertEquals(listOf("a", "a-3", "a-2", "b"), rows("a"))
        // A single entry has nothing to open, also when it once was a group.
        assertEquals(listOf("a", "b"), rows("b"))
    }

    @Test
    fun `only periods that leave something out are offered`() {
        fun offered(first: CalendarDay) = periods(first, today).drop(1)
        assertEquals(emptyList(), offered(CalendarDay(2027, 1, 10)))
        assertEquals(listOf(HistoryPeriod.Days(7), HistoryPeriod.Year(2027), HistoryPeriod.Year(2026)), offered(CalendarDay(2026, 12, 31)))
        assertEquals(5, offered(CalendarDay(2025, 6, 1)).size)
    }

    @Test
    fun `a year begins and ends at midnight of the user`() {
        val filter = HistoryChoice(period = HistoryPeriod.Year(2026)).toFilter(now = 0)
        assertEquals(CalendarDay(2026, 1, 1).startMillis, localMillis(checkNotNull(filter.from)))
        assertEquals(CalendarDay(2027, 1, 1).startMillis, localMillis(checkNotNull(filter.until)))
    }

    @Test
    fun `the name is compared without accents and case`() {
        assertEquals("amelie", HistoryChoice(name = " Amélie ").toFilter(now = 0).name)
        assertEquals(null, HistoryChoice(name = " ").toFilter(now = 0).name)
    }
}
