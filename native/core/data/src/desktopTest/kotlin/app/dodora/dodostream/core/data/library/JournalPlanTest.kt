package app.dodora.dodostream.core.data.library

import app.dodora.dodostream.core.data.playback.PlaybackEvent
import app.dodora.dodostream.core.data.playback.PlaybackRecorder
import app.dodora.dodostream.core.data.playback.PlaybackReporter
import app.dodora.dodostream.core.data.playback.PlayedItem
import app.dodora.dodostream.core.data.playback.PlayedStream
import app.dodora.dodostream.core.model.AddonId
import app.dodora.dodostream.core.model.EpisodeKey
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.TitleId
import app.dodora.dodostream.core.model.library.HistoryFilter
import app.dodora.dodostream.core.model.library.MarkScope
import app.dodora.dodostream.core.model.library.PlaybackKind
import app.dodora.dodostream.core.model.library.TitleKind
import kotlinx.coroutines.flow.first
import kotlin.test.Test
import kotlin.test.assertEquals

class JournalPlanTest : LibraryTest() {
    /** The journal only grows. A query that reads all of it gets slower with every evening. */
    @Test
    fun `no statement reads the whole journal`() =
        withStore { store ->
            store.addProfile()
            store.addTitle(1, "series")
            store.addTitle(2, "movie")
            store.addEpisodes(1, "s1e1", "s0e1")
            store.addPlay(1, "s0e1", at = 1)
            val journal = JournalStore(store) { now }
            val lists = ListStore(store) { now }

            val statements = mutableSetOf<String>()
            watchedDrivers.onStatement = { statements += it }
            journal.continueWatching(ProfileId(1)).first()
            journal.season(TitleId(1), 1).first()
            journal.history(ProfileId(1), HistoryFilter(TitleKind.Series, "t", 1))
            val play = journal.history(ProfileId(1)).first().id
            journal.removePlays(listOf(play)).undo()
            journal.removeHistory(ProfileId(1), from = 1).undo()
            journal.historyChanges(ProfileId(1)).first()
            journal.markWatched(TitleId(1), MarkScope.WholeTitle).undo()
            journal.markUnwatched(TitleId(1), MarkScope.WholeTitle).undo()
            journal.hide(TitleId(1)).undo()
            TitleStore(store) { now }.cleanUp()
            lists.add(TitleId(1))
            lists.myList(ProfileId(1)).first()
            lists.caughtUp(ProfileId(1)).first()
            lists.remove(TitleId(1)).undo()
            val recorder = PlaybackRecorder(store, PlaybackReporter.None, "session", { now }, { error("not saved") })
            val movie = PlayedItem(TitleId(2), EpisodeKey.Title, PlayedStream(AddonId(1), "key", validUntil = 1))
            recorder.onEvent(PlaybackEvent.FirstPicture(movie, PlaybackKind.OnDemand(1_000), 0))
            recorder.onEvent(PlaybackEvent.Seeked(500))
            recorder.onEvent(PlaybackEvent.Left(950))
            watchedDrivers.onStatement = {}

            val planned = statements.filter { sql -> PLANNED.any { sql.trimStart().startsWith(it) } }
            assertEquals(true, planned.size > 20, "only ${planned.size} statements were seen")
            // `play` goes by these names in the queries.
            val scan = Regex("""SCAN (TABLE )?(play|p|last|r|w|o)\b.*""")
            val slow = planned.associateWith { sql -> store.plan(sql).filter(scan::matches) }.filterValues { it.isNotEmpty() }
            assertEquals(emptyMap(), slow)

            val history = planned.first { "p.played_at<=" in it }
            assertEquals(emptyList(), store.plan(history).filter { "TEMP B-TREE" in it }, "history is sorted by its index")
        }

    private companion object {
        val PLANNED = listOf("SELECT", "INSERT", "UPDATE", "DELETE")
    }
}
