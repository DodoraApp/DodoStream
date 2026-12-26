package app.dodora.dodostream.core.data.library

import app.dodora.dodostream.core.data.db.JdbcDatabaseDrivers
import app.dodora.dodostream.core.data.db.UserStore
import app.dodora.dodostream.core.data.db.user.UserDatabase
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.TitleId
import app.dodora.dodostream.core.model.library.HistoryCursor
import app.dodora.dodostream.core.model.library.HistoryEntry
import app.dodora.dodostream.core.model.library.HistoryFilter
import app.dodora.dodostream.core.model.library.TitleAnswer
import app.dodora.dodostream.core.model.library.TitleKind
import app.dodora.dodostream.core.model.library.TitleSource
import kotlinx.coroutines.flow.first
import okio.FileSystem
import okio.Path.Companion.toPath
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.measureTime

/** The library of [VolumeLibrary] on real SQLite: what every screen reads, and how much of the file it touches. */
class VolumeTest : LibraryTest() {
    private val library = VolumeLibrary(NOW_MILLIS)
    private val profile = ProfileId(1)
    private val titles = library.titles.filter { it.profile == profile.value }
    private val livePlays = library.plays.filter { it.title.profile == profile.value && it.removedAt == null }

    /** The longest series that shares its show with another series. */
    private val longest =
        titles
            .filter { title ->
                title.kind == "series" &&
                    titles.any { it !== title && it.kind == "series" && it.show != null && it.show == title.show }
            }.maxBy { it.episodes.size }

    private fun withLibrary(block: suspend (UserStore) -> Unit) =
        withStore { store ->
            files.createDirectories(directory)
            files.write(userFile) { write(filledFile) }
            block(store)
        }

    @Test
    fun `the generator gives the promised volume and the same library every time`() {
        assertEquals(VolumeLibrary.TITLES, titles.size)
        assertEquals(VolumeLibrary.PLAYS, livePlays.size)
        assertEquals(3, library.titles.distinctBy { it.profile }.size)
        assertTrue(livePlays.distinctBy { it.title to it.episode }.size < livePlays.size, "nothing is repeated")
        assertTrue(library.positions.isNotEmpty() && library.hidden.isNotEmpty() && library.plays.any { it.removedAt != null })

        val again = VolumeLibrary(NOW_MILLIS)
        assertEquals(library.titles, again.titles)
        assertEquals(library.plays, again.plays)
        assertEquals(library.positions, again.positions)
        assertEquals(library.listed, again.listed)
        assertEquals(library.hidden, again.hidden)
    }

    @Test
    fun `every screen gets all its rows`() =
        withLibrary { store ->
            val journal = JournalStore(store) { now }

            val lastPlays = livePlays.groupBy { it.title }.mapValues { (_, plays) -> plays.maxOf { it.at } }
            val validPositions =
                library.positions.filter { position ->
                    position.title in titles &&
                        livePlays.none {
                            it.title == position.title && it.episode == position.episode && it.at >= position.updatedAt
                        }
                }
            val facts = journal.continueFacts(profile).first()
            // Finished titles are left out: there is nothing to resume and nothing to start.
            val rows = facts.map { it.title.id.value }.toSet()
            assertTrue(facts.size < lastPlays.size / 2, "${facts.size} rows of ${lastPlays.size} started titles")
            assertEquals(emptySet(), validPositions.map { it.title.id }.toSet() - rows)
            facts.forEach { row -> assertEquals(lastPlays[titles.single { it.id == row.title.id.value }], row.lastPlay?.at) }
            assertEquals(validPositions.size, facts.count { it.stopped != null })

            val timeline = mutableListOf<HistoryEntry>()
            var cursor: HistoryCursor? = null
            do {
                val page = journal.history(profile, before = cursor)
                timeline += page
                cursor = page.lastOrNull()?.cursor
            } while (cursor != null)
            assertEquals(livePlays.filter { it.timeKind == "exact" }.map { it.at }.sortedDescending(), timeline.map { it.playedAt })
            assertEquals(timeline.size, timeline.distinctBy { it.id }.size)

            val seasons = longest.episodes.map { it.season }.distinct()
            val watched = livePlays.filter { it.title == longest }.groupingBy { it.episode?.key }.eachCount()
            val states = seasons.flatMap { journal.season(TitleId(longest.id), it).first() }
            assertEquals(longest.episodes.map { watched[it.key] ?: 0 }, states.map { it.timesWatched })

            val listed = library.listed.filter { it.first in titles }.sortedByDescending { it.second }
            assertEquals(listed.map { it.first.id }, ListStore(store) { now }.myList(profile).first().map { it.title.id.value })
        }

    /** A query plan does not depend on how fast or busy the computer is. */
    @Test
    fun `every query of a screen searches only what it shows`() =
        withLibrary { store ->
            val statements = mutableSetOf<String>()
            watchedDrivers.onStatement = { statements += it }
            readAllScreens(store)
            watchedDrivers.onStatement = {}

            val queries = statements.filter { it.trimStart().startsWith("SELECT") }
            assertTrue(queries.size >= 10, "only ${queries.size} queries were seen")
            val broad =
                queries
                    .associateWith { sql ->
                        store.plan(sql).filter { it.readsTable() && !it.isNarrow() }
                    }.filterValues { it.isNotEmpty() }
            assertEquals(emptyMap(), broad)
        }

    private suspend fun readAllScreens(store: UserStore) {
        val journal = JournalStore(store) { now }
        val lists = ListStore(store) { now }
        val titleStore = TitleStore(store) { now }
        journal.continueWatching(profile).first()
        journal.season(TitleId(longest.id), 1).first()
        val page = journal.history(profile)
        journal.history(profile, HistoryFilter(TitleKind.Series, "lantern", from = 1), page.last().cursor)
        journal.historyChanges(profile).first()
        lists.myList(profile).first()
        lists.caughtUp(profile).first()
        lists.isInMyList(TitleId(longest.id)).first()
        titleStore.title(TitleId(longest.id)).first()
        store.read {
            with(fillingQueriesQueries) {
                val _ = shownTitles(profile.value, listOf(longest.id)).executeAsList()
                val _ = begunTitles(profile.value, 20).executeAsList()
                val _ = listedTitles(profile.value, 20).executeAsList()
                val _ = playedTitles(profile.value, 20).executeAsList()
                val _ = runningSeries(profile.value, playedAfter = now - A_YEAR).executeAsList()
            }
        }
        val imdb = "tt${10_000_000 + longest.id}"
        val found = titleStore.ensure(profile, TitleSource.Hint(TitleAnswer(TitleKind.Series, "series", imdb)))
        assertEquals(longest.id, found.value)
        store.read { journalQueriesQueries.watchedEpisodes(longest.id).executeAsList() }
    }

    private fun String.readsTable() = (startsWith("SCAN") && this != "SCAN CONSTANT ROW") || startsWith("SEARCH")

    /** One title, one place or one known row. Everything else has to be on the list of steps that may read more. */
    private fun String.isNarrow() = NARROW.containsMatchIn(this) || WHOLE_PROFILE.any { it.matches(this) }

    /**
     * The limit is the target for the Chromecast HD. This computer needs a small part of it, so only a query that got far
     * slower reaches it, never a busy computer. One transaction keeps the connection open, as on Android.
     */
    @Test
    fun `every query of a screen answers in time`() =
        withLibrary { store ->
            val report =
                store.write {
                    timedQueries().map { (name, query) ->
                        var rows = 0
                        val times = List(RUNS) { measureTime { rows = query() } }.sorted()
                        Measured(name, rows, fastest = times.first(), median = times[RUNS / 2])
                    }
                }
            report.forEach { println("${it.name}: ${it.rows} rows, fastest ${it.fastest}, median ${it.median}") }
            assertEquals(emptyList(), report.filter { it.fastest > TARGET })
        }

    private class Measured(
        val name: String,
        val rows: Int,
        val fastest: Duration,
        val median: Duration,
    ) {
        override fun toString() = "$name: $fastest"
    }

    private fun UserDatabase.timedQueries(): Map<String, () -> Int> {
        fun history(
            kind: String? = null,
            name: String? = null,
            before: Long = Long.MAX_VALUE,
            size: Long = 100,
        ) = journalQueriesQueries.history(profile.value, before, Long.MAX_VALUE, 0, kind, name, size).executeAsList().size
        return mapOf(
            "Continue Watching" to { journalQueriesQueries.continueFacts(now, 0, profile.value, null).executeAsList().size },
            "History, first page" to { history() },
            "History, page from eight years ago" to { history(before = now - EIGHT_YEARS) },
            "History, movies" to { history(kind = "movie") },
            "History, name found" to { history(name = "lantern") },
            "History, name not found" to { history(name = "no such name") },
            "History, twenty pages at once" to { history(size = 2_000) },
            "History, its start" to { journalQueriesQueries.historyStart(profile.value).executeAsList().size },
            "History, its kinds" to { journalQueriesQueries.historyKinds(profile.value).executeAsList().size },
            "My List" to { journalQueriesQueries.myList(profile.value).executeAsList().size },
            "My List, caught up" to { journalQueriesQueries.caughtUp(profile.value, now).executeAsList().size },
            "Season" to { journalQueriesQueries.season(longest.id, 1).executeAsList().size },
            "Watched through another title" to { journalQueriesQueries.watchedElsewhere(longest.id).executeAsList().size },
            "Watched episodes of a title" to { journalQueriesQueries.watchedEpisodes(longest.id).executeAsList().size },
            "Title" to { titleQueriesQueries.title(longest.id).executeAsList().size },
            "Title of an ID" to {
                titleQueriesQueries.titleOfAlias(profile.value, "series", "imdb", "tt${10_000_000 + longest.id}").executeAsList().size
            },
            "Filling, on the screen" to
                { fillingQueriesQueries.shownTitles(profile.value, titles.take(20).map { it.id }).executeAsList().size },
            "Filling, begun" to { fillingQueriesQueries.begunTitles(profile.value, 20).executeAsList().size },
            "Filling, My List" to { fillingQueriesQueries.listedTitles(profile.value, 20).executeAsList().size },
            "Filling, History" to { fillingQueriesQueries.playedTitles(profile.value, 20).executeAsList().size },
            "Filling, running series" to { fillingQueriesQueries.runningSeries(profile.value, now - A_YEAR).executeAsList().size },
        )
    }

    /** Not a check: writes the library as a file for the measurement on a device, see docs/volume-measurement.md. */
    @Test
    fun `the library can be written to a file`() {
        val target = System.getenv("DODO_VOLUME_FILE")?.toPath() ?: return
        files.createDirectories(checkNotNull(target.parent))
        files.write(target) { write(filledFile) }
    }

    private companion object {
        const val RUNS = 15
        const val A_YEAR = 365 * 86_400_000L
        const val EIGHT_YEARS = 8 * 365 * 86_400_000L
        val TARGET = 50.milliseconds

        /** Filled once for all tests, each of which gets a copy. Closing it leaves everything in the one file. */
        val filledFile: ByteArray by lazy {
            val directory = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "dodo-volume-${Random.nextLong()}"
            try {
                val driver = JdbcDatabaseDrivers(directory).openUser().driver
                UserDatabase(driver).transaction { VolumeLibrary(NOW_MILLIS).writeTo(driver) }
                driver.close()
                check(!FileSystem.SYSTEM.exists(directory / "user.db-wal")) { "the file is incomplete without its log" }
                FileSystem.SYSTEM.read(directory / "user.db") { readByteArray() }
            } finally {
                FileSystem.SYSTEM.deleteRecursively(directory, mustExist = false)
            }
        }

        val NARROW = Regex("""title_id=\?|rowid=\?|list_id=\?|season=\? AND number=\?|external_id=\?|source=\? AND value=\?""")

        /** The rows of a profile, which the screen shows. Of the journal only the timeline, which stops after a page. */
        val WHOLE_PROFILE =
            listOf(
                Regex("""SEARCH t USING (COVERING )?INDEX title_refresh \(profile_id=\?.*\)"""),
                Regex("""SEARCH l USING COVERING INDEX user_list_mine \(profile_id=\?\)"""),
                Regex("""SEARCH p USING INDEX play_history \(profile_id=\? AND played_at>\? AND played_at<\?\)"""),
                // The oldest entry: the first row in the order of the index.
                Regex("""SEARCH p USING INDEX play_history \(profile_id=\?\)"""),
            )
    }
}
