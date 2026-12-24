package app.dodora.dodostream.core.data.library

import app.dodora.dodostream.core.data.db.UserStore
import app.dodora.dodostream.core.model.EpisodeKey
import app.dodora.dodostream.core.model.PlayId
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.TitleId
import app.dodora.dodostream.core.model.library.EpisodeState
import app.dodora.dodostream.core.model.library.HistoryFilter
import app.dodora.dodostream.core.model.library.HistoryOverview
import app.dodora.dodostream.core.model.library.MarkScope
import app.dodora.dodostream.core.model.library.TitleKind
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class JournalStoreTest : LibraryTest() {
    private val ada = ProfileId(1)
    private val series = TitleId(1)

    private fun withJournal(block: suspend (UserStore, JournalStore) -> Unit) =
        withStore { store ->
            store.addProfile()
            store.addTitle(1, "series")
            block(store, JournalStore(store) { now })
        }

    /** The row as `title episode`, with the position if there is one. */
    private suspend fun JournalStore.row(): List<String> =
        continueWatching(ada).first().map { item ->
            listOfNotNull(item.title.id.value, item.episode?.key?.value, item.position?.positionMs).joinToString(" ")
        }

    private suspend fun JournalStore.seasonState(season: Int): Map<String, EpisodeState> =
        season(series, season).first().associateBy { it.episode.key.value }

    @Test
    fun `the next episode follows the last one watched`() {
        val episodes = arrayOf("s1e1", "s1e2", "s1e3", "s2e1", "s0e1", "s0e2")
        val soon = NOW_MILLIS + 1
        // Episodes in the order they were watched, and what comes next.
        val cases =
            listOf(
                Triple(listOf("s1e1"), emptyMap(), "s1e2"),
                Triple(listOf("s1e3"), emptyMap(), "s2e1"),
                // Watched out of order: seen episodes are skipped.
                Triple(listOf("s1e2", "s1e1"), emptyMap(), "s1e3"),
                // A repeat goes on with the following one, seen or not.
                Triple(listOf("s1e1", "s1e2", "s1e1"), emptyMap(), "s1e2"),
                Triple(listOf("s2e1"), emptyMap(), null),
                Triple(listOf("s1e3"), mapOf("s2e1" to soon), null),
                // Specials follow only a special.
                Triple(listOf("s1e1", "s0e1"), emptyMap(), "s0e2"),
                Triple(listOf("s1e1", "s0e2"), emptyMap(), "s1e2"),
                Triple(listOf("s1e1", "s0e1"), mapOf("s0e2" to soon), "s1e2"),
                Triple(listOf("s0e2"), emptyMap(), null),
            )
        cases.forEach { (plays, releases, next) ->
            deleteFiles()
            withJournal { store, journal ->
                store.addEpisodes(1, *episodes, releasedAt = releases)
                plays.forEachIndexed { index, key -> store.addPlay(1, key, at = 1000L + index) }
                assertEquals(listOfNotNull(next?.let { "1 $it" }), journal.row(), "after $plays with $releases")
            }
        }
    }

    @Test
    fun `a title knows its episodes, what was watched and what comes next, also when it is hidden`() =
        withJournal { store, journal ->
            store.addEpisodes(1, "s1e1", "s1e2", "s0e1")

            suspend fun known() = journal.journal(ada, series).first()
            assertEquals(listOf("s1e1", "s1e2", "s0e1"), known().episodes.map { it.key.value })
            assertEquals(null, known().next)

            store.addPlay(1, "s1e1", at = 1_000)
            store.addPlay(1, "s0e1", at = 2_000)
            journal.hide(series)
            assertEquals(emptyList(), journal.row())
            assertEquals(setOf("s1e1", "s0e1"), known().watched.mapTo(mutableSetOf()) { it.value })
            assertEquals("s1e2", known().next?.episode?.key?.value)
        }

    @Test
    fun `an import has its labels before any episode list arrived`() =
        withJournal { store, journal ->
            store.addPlay(1, "s1e4", at = 500)
            store.sql("INSERT INTO position VALUES(1,'s2e4',10,100,600)")
            val item = journal.continueWatching(ada).first().single()
            assertEquals(2 to 4, item.episode?.season to item.episode?.number)
            val entry = journal.history(ada).single()
            assertEquals(1 to 4, entry.episode?.season to entry.episode?.number)
        }

    @Test
    fun `movies stay while they are open and leave when they are finished`() =
        withJournal { store, journal ->
            store.addTitle(2, "movie")
            store.addTitle(3, "movie")
            store.sql("INSERT INTO position VALUES(2,'',10,100,600)", "INSERT INTO position VALUES(3,'',10,100,600)")
            // Finished on another device after it was stopped here.
            store.addPlay(3, "", at = 700)
            assertEquals(listOf("2 10"), journal.row())
            journal.markWatched(TitleId(2), MarkScope.WholeTitle)
            assertEquals(emptyList(), journal.row())
        }

    @Test
    fun `marking a season adds what is missing and undo takes exactly that back`() =
        withJournal { store, journal ->
            store.connect("trakt", "simkl")
            val keys = (1..10).map { "s1e$it" }
            store.addEpisodes(1, *keys.toTypedArray(), "s1e11", "s2e1", "s0e1", releasedAt = mapOf("s1e11" to now + 1))
            listOf("s1e1", "s1e2", "s1e3").forEachIndexed { index, key -> store.addPlay(1, key, at = 100L + index) }
            store.sql("INSERT INTO position VALUES(1,'s1e4',10,100,200)")
            val before = store.watched()

            val undo = journal.markWatched(series, MarkScope.Season(1))
            assertEquals(keys.map { "1:$it" }, store.watched())
            assertEquals(
                listOf("7"),
                store.rows("SELECT count(*) FROM play WHERE time_kind='unknown' AND origin='manual' AND played_at=$now"),
            )
            assertEquals(listOf("14"), store.rows("SELECT count(*) FROM outbox WHERE wanted='present'"))
            assertEquals(listOf("1 s2e1"), journal.row())
            assertEquals(3, journal.history(ada).size, "nothing marked by hand appears in the timeline")

            undo.undo()
            undo.undo()
            assertEquals(before, store.watched())
            assertEquals(listOf("1 s1e4 10"), journal.row())
            assertEquals(emptyList(), store.rows("SELECT id FROM outbox"))
        }

    @Test
    fun `two marks in the same moment are undone one by one`() =
        withJournal { store, journal ->
            store.addEpisodes(1, "s1e1", "s1e2")
            val first = journal.markWatched(series, MarkScope.Episode(EpisodeKey.of(1, 1)))
            journal.markWatched(series, MarkScope.Episode(EpisodeKey.of(1, 2)))
            first.undo()
            assertEquals(listOf("1:s1e2"), store.watched())
        }

    @Test
    fun `marking as unwatched removes every viewing and the position, and undo brings them back`() {
        val expected =
            mapOf(
                MarkScope.Episode(EpisodeKey.of(1, 1)) to listOf("1:s0e1", "1:s1e2", "1:s2e1"),
                MarkScope.Season(1) to listOf("1:s0e1", "1:s2e1"),
                MarkScope.WholeTitle to emptyList(),
            )
        expected.forEach { (scope, remaining) ->
            deleteFiles()
            withJournal { store, journal ->
                // s2e1 is in no list: only the journal knows its season.
                store.addEpisodes(1, "s1e1", "s1e2", "s0e1")
                store.addTitle(2, "movie")
                listOf("s1e1", "s1e1", "s1e2", "s2e1", "s0e1").forEachIndexed { index, key -> store.addPlay(1, key, at = 100L + index) }
                store.addPlay(2, "", at = 1)
                store.sql("INSERT INTO position VALUES(1,'s1e1',10,100,500)")
                val before = store.watched()

                val undo = journal.markUnwatched(series, scope)
                assertEquals(remaining + "2:", store.watched(), "$scope")
                assertEquals(emptyList(), store.rows("SELECT episode_key FROM position"))
                undo.undo()
                assertEquals(before, store.watched())
                assertEquals(listOf("s1e1"), store.rows("SELECT episode_key FROM position"))
            }
        }
    }

    @Test
    fun `removing one viewing keeps the episode watched while another remains`() =
        withJournal { store, journal ->
            store.addEpisodes(1, "s1e1")
            store.addPlay(1, "s1e1", at = 100)
            store.addPlay(1, "s1e1", at = 200)
            val undo = journal.removePlays(listOf(journal.history(ada).first().id))
            assertEquals(listOf(100L), journal.history(ada).map { it.playedAt })
            assertEquals(1, journal.seasonState(1).getValue("s1e1").timesWatched)
            undo.undo()
            assertEquals(2, journal.seasonState(1).getValue("s1e1").timesWatched)
            journal.removePlays(listOf(PlayId(99))).undo()
        }

    @Test
    fun `clearing a period removes what the timeline shows of it and undo brings exactly that back`() =
        withJournal { store, journal ->
            store.addEpisodes(1, "s1e1", "s1e2", "s1e5")
            store.addTitle(2, "movie")
            store.addProfile()
            store.addTitle(3, "movie", profile = 2)
            store.addPlay(1, "s1e1", at = 100)
            store.addPlay(1, "s1e2", at = 300)
            store.addPlay(2, "", at = 400)
            store.addPlay(3, "", at = 400)
            // Has no place in the timeline.
            journal.markWatched(series, MarkScope.Episode(EpisodeKey.of(1, 5)))
            journal.removePlays(listOf(journal.history(ada).last().id))
            store.connect("trakt")
            store.sql("INSERT INTO remote_item VALUES(1,'trakt','play','77',2,3,1)")
            val before = store.watched()

            val undo = journal.removeHistory(ada, from = 300)
            assertEquals(emptyList(), journal.history(ada))
            assertEquals(1, journal.history(ProfileId(2)).size)
            assertEquals(listOf("2 absent"), store.rows("SELECT title_id||' '||wanted FROM outbox"))
            undo.undo()
            undo.undo()
            assertEquals(before, store.watched())
            assertEquals(listOf(400L, 300L), journal.history(ada).map { it.playedAt })
            // The service never heard of the second viewing.
            assertEquals(listOf("2 present"), store.rows("SELECT play_id||' '||wanted FROM outbox"))
        }

    @Test
    fun `the timeline tells what it contains and when it changed`() =
        withJournal { store, journal ->
            assertEquals(null, journal.historyChanges(ada).first())
            store.addTitle(2, "movie")
            store.addPlay(1, "s1e1", at = 100)
            assertEquals(HistoryOverview(100, setOf(TitleKind.Series)), journal.historyChanges(ada).first())
            store.addPlay(2, "", at = 50)
            assertEquals(HistoryOverview(50, setOf(TitleKind.Movie, TitleKind.Series)), journal.historyChanges(ada).first())
        }

    @Test
    fun `services hear of a removal only if they know the viewing`() =
        withJournal { store, journal ->
            store.connect("trakt", "simkl")
            store.addEpisodes(1, "s1e1")
            val scope = MarkScope.Episode(EpisodeKey.of(1, 1))
            journal.markWatched(series, scope)
            // Trakt has it, the answer of Simkl got lost.
            store.sql(
                "DELETE FROM outbox WHERE service='trakt'",
                "INSERT INTO remote_item VALUES(1,'trakt','play','77',1,1,1)",
                "UPDATE outbox SET state='unclear',next_at=5",
            )
            val outbox = "SELECT service||' '||wanted||' '||state||' '||next_at FROM outbox ORDER BY service"
            val undo = journal.markUnwatched(series, scope)
            assertEquals(listOf("simkl absent unclear 0", "trakt absent waiting 0"), store.rows(outbox))
            undo.undo()
            assertEquals(listOf("simkl present unclear 0"), store.rows(outbox))

            // The removal arrived at Trakt before the undo.
            val later = journal.markUnwatched(series, scope)
            store.sql("DELETE FROM outbox", "DELETE FROM remote_item")
            later.undo()
            assertEquals(listOf("simkl present waiting 0", "trakt present waiting 0"), store.rows(outbox))
        }

    @Test
    fun `an action that fails halfway leaves neither the viewing nor the report`() =
        withJournal { store, journal ->
            store.connect("trakt")
            store.addEpisodes(1, "s1e1")
            watchedDrivers.onStatement = { if ("INSERT INTO outbox" in it) error("stopped") }
            assertTrue(runCatching { journal.markWatched(series, MarkScope.WholeTitle) }.isFailure)
            watchedDrivers.onStatement = {}
            assertEquals(emptyList(), store.watched())
        }

    @Test
    fun `a hidden title stays away until something new is released`() =
        withJournal { store, journal ->
            store.addEpisodes(1, "s1e1", "s1e2", "s1e3", "s0e1", releasedAt = mapOf("s1e3" to now + 100, "s0e1" to now + 50))
            store.addPlay(1, "s1e1", at = 100)
            val undo = journal.hide(series)
            assertEquals(emptyList(), journal.row())
            undo.undo()
            assertEquals(listOf("1 s1e2"), journal.row())
            journal.hide(series)
            now += 60
            assertEquals(emptyList(), journal.row(), "a new special is no reason to return")
            now += 60
            assertEquals(listOf("1 s1e2"), journal.row())
        }

    @Test
    fun `undoing a second hide keeps the first`() =
        withJournal { store, journal ->
            store.addEpisodes(1, "s1e1", "s1e2")
            store.addPlay(1, "s1e1", at = 100)
            journal.hide(series)
            now++
            journal.hide(series).undo()
            assertEquals(listOf("${now - 1}"), store.rows("SELECT hidden_at FROM cw_hidden"))
        }

    @Test
    fun `a title is shown again long after it was hidden, and nothing else changes`() =
        withJournal { store, journal ->
            store.connect("trakt")
            store.addEpisodes(1, "s1e1", "s1e2")
            store.addPlay(1, "s1e1", at = 100)
            val before = journal.row()

            suspend fun library() = listOf("play", "position", "outbox", "user_list_item").map { store.rows("SELECT count(*) FROM $it") }
            val untouched = library()
            val undo = journal.hide(series)
            now += 1_000_000
            assertEquals(listOf(series), journal.continueRow(ada).first().hidden.map { it.title.id })
            journal.showAgain(series)
            assertEquals(before, journal.row())
            assertEquals(emptyList(), journal.continueRow(ada).first().hidden)
            assertEquals(untouched, library())
            // The message of long ago has nothing left to undo.
            undo.undo()
            assertEquals(before, journal.row())
        }

    @Test
    fun `an anime episode watched in another numbering counts, its namesake does not`() =
        withJournal { store, journal ->
            // Title 1 is the show at Cinemeta; title 2 a block at Kitsu whose first episode is S3 E13 of the show.
            store.addEpisodes(1, "s1e1", "s3e13", "s3e14")
            store.addTitle(2, "series")
            store.addEpisodes(2, "s1e1", "s1e2")
            store.sql(
                "INSERT INTO episode_ref VALUES(1,'s1e1','imdb','tt1',1,1,NULL),(1,'s3e13','imdb','tt1',3,13,NULL)",
                "INSERT INTO episode_ref VALUES(1,'s3e14','tvdb',NULL,NULL,NULL,'900')",
                "INSERT INTO episode_ref VALUES(2,'s1e1','imdb','tt1',3,13,NULL),(2,'s1e2','tvdb',NULL,NULL,NULL,'900')",
            )
            store.addPlay(2, "s1e1", at = 100)
            assertEquals(true to 0, journal.seasonState(3).getValue("s3e13").let { it.isWatched to it.timesWatched })
            assertEquals(false, journal.seasonState(3).getValue("s3e14").isWatched)
            assertEquals(false, journal.seasonState(1).getValue("s1e1").isWatched)
            assertEquals(listOf("2 s1e2"), journal.row())
            store.addPlay(2, "s1e2", at = 200)
            assertEquals(true, journal.seasonState(3).getValue("s3e14").isWatched)

            // Another profile's viewings are nobody else's business.
            store.addProfile()
            store.addTitle(3, "series", profile = 2)
            store.sql("INSERT INTO episode_ref VALUES(3,'s1e1','imdb','tt1',1,1,NULL)")
            store.addPlay(3, "s1e1", at = 100)
            assertEquals(false, journal.seasonState(1).getValue("s1e1").isWatched)
        }

    @Test
    fun `history is filtered by kind, name and period`() =
        withJournal { store, journal ->
            store.addTitle(2, "movie")
            store.sql("UPDATE title SET search_name='100% wolf' WHERE id=2")
            store.addPlay(1, "s1e1", at = 100)
            store.addPlay(2, "", at = 200)

            suspend fun titles(filter: HistoryFilter) = journal.history(ada, filter).map { it.title.id.value }
            assertEquals(listOf(2L, 1L), titles(HistoryFilter()))
            assertEquals(listOf(1L), titles(HistoryFilter(kind = TitleKind.Series)))
            assertEquals(listOf(2L), titles(HistoryFilter(name = "0% w")))
            assertEquals(emptyList(), titles(HistoryFilter(name = "%title")))
            assertEquals(listOf(2L), titles(HistoryFilter(from = 200)))
            assertEquals(listOf(1L), titles(HistoryFilter(until = 200)))
        }

    @Test
    fun `removed viewings are forgotten after 90 days unless a service has to hear of them`() =
        withJournal { store, journal ->
            store.connect("trakt")
            listOf("s1e1", "s1e2", "s1e3").forEach { store.addPlay(1, it, at = 100) }
            store.sql("INSERT INTO remote_item VALUES(1,'trakt','play','77',1,2,1)")
            journal.markUnwatched(series, MarkScope.Season(1))
            now += 91 * 86_400_000L
            store.sql("UPDATE play SET removed_at=$now WHERE episode_key='s1e3'")
            TitleStore(store) { now }.cleanUp()
            assertEquals(listOf("s1e2", "s1e3"), store.rows("SELECT episode_key FROM play ORDER BY id"))
        }

    @Test
    fun `an open row follows every change, also a deleted profile`() =
        withStore { store ->
            store.addProfile()
            store.addTitle(1, "series")
            store.addEpisodes(1, "s1e1", "s1e2")
            val journal = JournalStore(store) { now }

            suspend fun changesTo(
                expected: List<String>,
                action: suspend () -> Unit,
            ) {
                val seen = async { journal.continueWatching(ada).first { row -> row.map { it.episode?.key?.value } == expected } }
                action()
                seen.await()
            }
            changesTo(listOf("s1e2")) { journal.markWatched(series, MarkScope.Episode(EpisodeKey.of(1, 1))) }
            changesTo(emptyList()) { store.write { profilesQueries.deleteProfile(1) } }
        }
}
