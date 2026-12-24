package app.dodora.dodostream.core.model.rules

import app.dodora.dodostream.core.model.CalendarDay
import app.dodora.dodostream.core.model.EpisodeKey
import app.dodora.dodostream.core.model.PlayId
import app.dodora.dodostream.core.model.TitleId
import app.dodora.dodostream.core.model.library.HistoryEntry
import app.dodora.dodostream.core.model.library.JournalEpisode
import app.dodora.dodostream.core.model.library.JournalTitle
import app.dodora.dodostream.core.model.library.TitleKind
import kotlin.test.Test
import kotlin.test.assertEquals

class TimelineTest {
    private val hour = 3_600_000L

    private fun entry(
        id: Long,
        title: Long,
        hours: Int,
        kind: TitleKind = TitleKind.Series,
    ) = HistoryEntry(
        id = PlayId(id),
        playedAt = hours * hour,
        title = JournalTitle(TitleId(title), kind, kind.key, "tt$title", name = "Title $title"),
        episode = if (kind == TitleKind.Series) JournalEpisode.of(EpisodeKey.of(1, id.toInt())) else null,
    )

    private fun List<TimelineDay>.ids() = map { day -> day.items.map { item -> item.entries.map { it.id.value } } }

    @Test
    fun `episodes of a series on one day stand together at the place of the latest`() {
        val entries = listOf(entry(5, 1, 40), entry(4, 2, 39), entry(3, 1, 38), entry(2, 1, 20), entry(1, 1, 19))
        val days = timeline(entries) { it }
        assertEquals(listOf(listOf(listOf(5L, 3L), listOf(4L)), listOf(listOf(2L, 1L))), days.ids())
        assertEquals(listOf(CalendarDay(1970, 1, 2), CalendarDay(1970, 1, 1)), days.map { it.day })
        assertEquals(3, days.flatMap { it.items }.distinctBy { it.key }.size)
    }

    @Test
    fun `a movie seen twice on one day is two entries`() {
        val entries = listOf(entry(2, 1, 20, TitleKind.Movie), entry(1, 1, 10, TitleKind.Movie))
        assertEquals(listOf(listOf(listOf(2L), listOf(1L))), timeline(entries) { it }.ids())
    }

    @Test
    fun `the day is the one of the user`() {
        val entries = listOf(entry(2, 1, 23), entry(1, 1, 21))
        val days = timeline(entries) { it + 2 * hour }
        assertEquals(listOf(listOf(listOf(2L)), listOf(listOf(1L))), days.ids())
    }

    @Test
    fun `an entry keeps its key when another one of the day arrives`() {
        val one = timeline(listOf(entry(1, 1, 10))) { it }.single().items.single()
        val two = timeline(listOf(entry(2, 1, 12), entry(1, 1, 10))) { it }.single().items.single()
        assertEquals(one.key, two.key)
    }
}
