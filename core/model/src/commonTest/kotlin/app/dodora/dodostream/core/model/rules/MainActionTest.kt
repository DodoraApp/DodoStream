package app.dodora.dodostream.core.model.rules

import app.dodora.dodostream.core.model.EpisodeKey
import app.dodora.dodostream.core.model.TitleId
import app.dodora.dodostream.core.model.library.ContinueItem
import app.dodora.dodostream.core.model.library.JournalEpisode
import app.dodora.dodostream.core.model.library.JournalTitle
import app.dodora.dodostream.core.model.library.NOT_RELEASED_YET
import app.dodora.dodostream.core.model.library.SavedPosition
import app.dodora.dodostream.core.model.library.TitleJournal
import app.dodora.dodostream.core.model.library.TitleKind
import app.dodora.dodostream.core.model.library.TitleKind.Channel
import app.dodora.dodostream.core.model.library.TitleKind.Movie
import app.dodora.dodostream.core.model.library.TitleKind.Series
import app.dodora.dodostream.core.model.rules.MainAction.Play
import app.dodora.dodostream.core.model.rules.MainAction.Wait
import app.dodora.dodostream.core.model.rules.MainAction.WatchLive
import kotlin.test.Test
import kotlin.test.assertEquals

class MainActionTest {
    private val now = 1_000L
    private val position = SavedPosition(10, 100, updatedAt = 50)
    private val special = episode(0, 1)
    private val first = episode(1, 1)
    private val second = episode(1, 2)
    private val soon = episode(1, 3, releasedAt = 2_000)
    private val someday = episode(1, 3, releasedAt = NOT_RELEASED_YET)

    @Test
    fun `the main action is always the right one`() {
        val cases =
            listOf(
                Case("a new movie", Movie, TitleJournal(), Play()),
                Case("a started movie", Movie, next(null, position), Play(position = position)),
                Case("a watched movie", Movie, TitleJournal(watched = setOf(EpisodeKey.Title)), Play()),
                Case("a movie that comes out later", Movie, TitleJournal(), Wait(at = 2_000), releasedAt = 2_000),
                Case("a movie without a day", Movie, TitleJournal(), Wait(), releasedAt = NOT_RELEASED_YET),
                Case("a started movie with a wrong day", Movie, next(null, position), Play(position = position), releasedAt = 2_000),
                Case("a channel", Channel, TitleJournal(), WatchLive),
                Case("a channel that says it is live", Channel, TitleJournal(), WatchLive, isLive = true),
                Case("a channel that is a recording", Channel, TitleJournal(), Play(), isLive = false),
                Case("a started channel that is a recording", Channel, next(null, position), Play(position = position), isLive = false),
                Case(
                    "a channel recording that comes out later",
                    Channel,
                    TitleJournal(),
                    Wait(at = 2_000),
                    releasedAt = 2_000,
                    isLive = false,
                ),
                Case("a movie that says it is live", Movie, TitleJournal(), Play(), isLive = true),
                Case("a new series", Series, series(first, second, soon, special), Play(first)),
                Case("a series somebody is in the middle of", Series, next(second, position), Play(second, position)),
                Case("the next episode", Series, next(second, null), Play(second)),
                Case(
                    "an episode left out, and nothing after the last one",
                    Series,
                    series(first, second, watched = listOf(second)),
                    Play(first),
                ),
                Case("all seen, the next one has a day", Series, series(first, soon, watched = listOf(first)), Wait(soon, 2_000)),
                Case("all seen, the next one has none", Series, series(first, someday, watched = listOf(first)), Play(first)),
                Case("all seen", Series, series(first, second, special, watched = listOf(first, second)), Play(first)),
                Case("a series that starts later", Series, series(soon), Wait(soon, 2_000)),
                Case("a series that starts someday", Series, series(someday), Wait(someday)),
                Case("only specials", Series, series(special), Play(special)),
                Case("a series without a list", Series, TitleJournal(), Play()),
            )
        cases.forEach {
            assertEquals(it.expected, mainAction(it.kind, it.releasedAt, it.journal, now, it.isLive), it.name)
        }
    }

    private class Case(
        val name: String,
        val kind: TitleKind,
        val journal: TitleJournal,
        val expected: MainAction,
        val releasedAt: Long? = null,
        val isLive: Boolean? = null,
    )

    private fun episode(
        season: Int,
        number: Int,
        releasedAt: Long = 0,
    ) = JournalEpisode(EpisodeKey.of(season, number), season, number, releasedAt = releasedAt)

    private fun series(
        vararg episodes: JournalEpisode,
        watched: List<JournalEpisode> = emptyList(),
    ) = TitleJournal(episodes.toList(), watched.mapTo(mutableSetOf()) { it.key })

    private fun next(
        episode: JournalEpisode?,
        position: SavedPosition?,
    ): TitleJournal {
        val title = JournalTitle(TitleId(1), Series, type = "series", contentId = "one", name = "One")
        return series(first, second).copy(next = ContinueItem(title, episode, position, activeAt = 60, isNewEpisode = false))
    }
}
