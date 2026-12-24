package app.dodora.dodostream.shared.feature.details

import app.dodora.dodostream.core.model.EpisodeKey
import app.dodora.dodostream.core.model.library.JournalEpisode
import app.dodora.dodostream.core.model.library.TitleJournal
import app.dodora.dodostream.core.model.library.TitleKind
import app.dodora.dodostream.core.model.rules.mainAction
import kotlin.test.Test
import kotlin.test.assertEquals

class OpeningSeasonTest {
    private val now = 1_000_000L

    /** Three seasons with two episodes each, and the specials last. */
    private val episodes =
        listOf(1, 1, 2, 2, 3, 3, 0).mapIndexed { index, season ->
            JournalEpisode.of(EpisodeKey.of(season, index % 2 + 1)).copy(releasedAt = 1)
        }

    private fun season(
        watched: Int,
        all: List<JournalEpisode> = episodes,
    ): Int? {
        val journal = TitleJournal(all, all.take(watched).map { it.key }.toSet())
        return journal.openingSeason(mainAction(TitleKind.Series, null, journal, now))
    }

    @Test
    fun `it is the season somebody is in the middle of`() = assertEquals(listOf(1, 2, 2, 3, 3), (1..5).map { season(it) })

    @Test
    fun `nothing or everything watched begins with the first`() = assertEquals(listOf(1, 1), listOf(0, 6).map { season(it) })

    @Test
    fun `a season that goes on later stays, one that has not begun does not count`() {
        fun ahead(from: Int) = episodes.mapIndexed { index, it -> if (index in from..5) it.copy(releasedAt = now + index) else it }
        assertEquals(3, season(5, ahead(5)))
        assertEquals(1, season(4, ahead(4)))
        assertEquals(1, season(0, ahead(0)))
    }
}
