package app.dodora.dodostream.core.model.rules

import app.dodora.dodostream.core.model.EpisodeKey
import app.dodora.dodostream.core.model.TitleId
import app.dodora.dodostream.core.model.library.ContinueItem
import app.dodora.dodostream.core.model.library.JournalEpisode
import app.dodora.dodostream.core.model.library.JournalTitle
import app.dodora.dodostream.core.model.library.SavedPosition
import app.dodora.dodostream.core.model.library.TitleKind
import app.dodora.dodostream.core.model.rules.ContinueFacts.Hidden
import app.dodora.dodostream.core.model.rules.ContinueFacts.LastPlay
import app.dodora.dodostream.core.model.rules.ContinueFacts.Stopped
import kotlin.test.Test
import kotlin.test.assertEquals

class ContinueWatchingTest {
    private val second = episode(2)
    private val third = episode(3)

    @Test
    fun `the newer of position and last viewing decides`() {
        val position = SavedPosition(10, 100, updatedAt = 50)
        val earlier = SavedPosition(20, 100, updatedAt = 10)
        val cases =
            listOf(
                "stopped only" to facts(stopped = Stopped(second, position)) to (second to position),
                "stopped after the last viewing" to
                    facts(LastPlay(40, true), Stopped(second, position), next = third) to (second to position),
                "watched on after stopping elsewhere" to
                    facts(LastPlay(60, true), Stopped(second, position), next = third) to (third to null),
                "the next episode was started before" to
                    facts(LastPlay(60, true), Stopped(third, earlier), next = third, nextPosition = earlier) to (third to earlier),
                "everything watched but one episode left open" to
                    facts(LastPlay(60, true), Stopped(second, position)) to (second to position),
                "everything watched" to facts(LastPlay(60, true)) to null,
            )
        cases.forEach { (case, expected) ->
            val item = continueWatching(listOf(case.second)).shown.singleOrNull()
            assertEquals(expected, item?.let { it.episode to it.position }, case.first)
        }
    }

    @Test
    fun `a new release brings a finished series to the front`() {
        val items =
            continueWatching(
                listOf(
                    facts(LastPlay(500, true), next = third.copy(releasedAt = 100), id = 1),
                    facts(LastPlay(200, true), next = third.copy(releasedAt = 900), id = 2),
                    facts(stopped = Stopped(null, SavedPosition(1, 2, updatedAt = 700)), id = 3),
                    // Imported without any time: old, and nothing in it is new.
                    facts(LastPlay(0, false), next = third.copy(releasedAt = 50), id = 4),
                ),
            ).shown
        assertEquals(listOf(2L to true, 3L to false, 1L to false, 4L to false), items.map { it.id to it.isNewEpisode })
        assertEquals(listOf(900L, 700L, 500L, 50L), items.map { it.activeAt })
    }

    @Test
    fun `a hidden title returns only when it is played or something new is released`() {
        val hidden = Hidden(at = 100, hasNewEpisode = false)
        val cases =
            mapOf(
                facts(LastPlay(90, true), next = third, hidden = hidden) to false,
                facts(LastPlay(110, true), next = third, hidden = hidden) to true,
                // Marked by hand.
                facts(LastPlay(110, false), next = third, hidden = hidden) to false,
                facts(stopped = Stopped(second, SavedPosition(1, 2, 90)), hidden = hidden) to false,
                facts(stopped = Stopped(second, SavedPosition(1, 2, 110)), hidden = hidden) to true,
                facts(LastPlay(90, true), next = third, hidden = hidden.copy(hasNewEpisode = true)) to true,
            )
        assertEquals(cases, cases.mapValues { (facts, _) -> continueWatching(listOf(facts)).shown.isNotEmpty() })
    }

    @Test
    fun `an anime that is several titles appears once`() {
        val older = facts(LastPlay(100, true), next = second, id = 1, show = "tt1")
        val newer = facts(LastPlay(200, true), next = third, id = 2, show = "tt1")
        val other = facts(LastPlay(150, true), next = third, id = 3, show = "tt2")
        assertEquals(listOf(2L, 3L), continueWatching(listOf(older, newer, other)).shown.map { it.id })
        // Hiding the show must not bring up its other title.
        assertEquals(listOf(3L), continueWatching(listOf(older, newer.copy(hidden = Hidden(300, false)), other)).shown.map { it.id })
    }

    @Test
    fun `hidden titles are listed as long as showing them again would bring something back, the latest first`() {
        val early = facts(LastPlay(90, true), next = third, hidden = Hidden(100, false), id = 1)
        val late = facts(LastPlay(80, true), next = third, hidden = Hidden(200, false), id = 2)
        val finished = facts(LastPlay(80, true), hidden = Hidden(300, false), id = 3)
        val playedSince = facts(LastPlay(500, true), next = third, hidden = Hidden(400, false), id = 4)
        val row = continueWatching(listOf(early, late, finished, playedSince))
        assertEquals(listOf(2L, 1L), row.hidden.map { it.id })
        assertEquals(listOf(4L), row.shown.map { it.id })
    }

    @Test
    fun `of an anime that is several titles only the one that would return is listed as hidden`() {
        val older = facts(LastPlay(100, true), next = second, hidden = Hidden(150, false), id = 1, show = "tt1")
        val newer = facts(LastPlay(200, true), next = third, id = 2, show = "tt1")
        assertEquals(ContinueRow(shown = continueWatching(listOf(newer)).shown), continueWatching(listOf(older, newer)))
        val both = continueWatching(listOf(older, newer.copy(hidden = Hidden(300, false))))
        assertEquals(listOf(2L), both.hidden.map { it.id })
    }

    private val ContinueItem.id get() = title.id.value

    private fun episode(number: Int) = JournalEpisode(EpisodeKey.of(1, number), 1, number)

    private fun facts(
        lastPlay: LastPlay? = null,
        stopped: Stopped? = null,
        next: JournalEpisode? = null,
        nextPosition: SavedPosition? = null,
        hidden: Hidden? = null,
        show: String? = null,
        id: Long = 1,
    ) = ContinueFacts(
        JournalTitle(TitleId(id), TitleKind.Series, "series", "tt$id", name = "Title $id"),
        lastPlay,
        stopped,
        next,
        nextPosition,
        hidden,
        show,
    )
}
