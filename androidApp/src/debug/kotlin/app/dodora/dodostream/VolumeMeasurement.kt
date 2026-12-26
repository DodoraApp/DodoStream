package app.dodora.dodostream

import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import app.dodora.dodostream.core.data.db.UserStore
import app.dodora.dodostream.core.data.db.queryText
import app.dodora.dodostream.core.data.library.JournalStore
import app.dodora.dodostream.core.data.library.ListStore
import app.dodora.dodostream.core.data.library.TitleStore
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.library.HistoryFilter
import app.dodora.dodostream.core.model.library.TitleKind
import kotlinx.coroutines.flow.first
import java.io.File
import java.io.FileNotFoundException
import java.io.InputStream
import java.util.Locale
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.DurationUnit
import kotlin.time.measureTime

/**
 * Times the queries of the screens through the real stores, on a copy of the library that the volume test writes. The
 * library of the user is in another directory and is never opened.
 */
class VolumeMeasurement(
    private val context: Context,
    private val openLibrary: () -> InputStream = { context.assets.open("volume/user.db") },
) {
    suspend fun report(): String {
        // Before Android 9 the open helper ignores the directory below and would open the file of the user.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return "The measurement needs Android 9"
        val directory = File(context.cacheDir, "volume")
        directory.deleteRecursively()
        directory.mkdirs()
        try {
            openLibrary().use { library -> File(directory, "user.db").outputStream().use { library.copyTo(it) } }
            return measure(directory)
        } catch (_: FileNotFoundException) {
            return "The library is missing in this build, see docs/volume-measurement.md"
        } finally {
            directory.deleteRecursively()
        }
    }

    private suspend fun measure(directory: File): String {
        val drivers = AndroidDatabaseDrivers(InDirectory(context, directory))
        val version = drivers.openUser().driver.run { queryText("SELECT sqlite_version()").also { close() } }
        val store = UserStore(drivers)
        try {
            // The first query below then pays for its own pages, not for opening the file.
            val opening = measureTime { store.startedAnew() }
            val lines = lines(store)
            val device = "${Build.MODEL}, Android ${Build.VERSION.RELEASE}, SQLite $version, opened in ${opening.text()}"
            return (listOf(device, "rows / first / median / slowest of $RUNS") + lines).joinToString("\n")
        } finally {
            store.close()
        }
    }

    private suspend fun line(
        name: String,
        query: suspend () -> Int,
    ): String {
        var rows = 0
        val first = measureTime { rows = query() }
        val times = List(RUNS) { measureTime { rows = query() } }.sorted()
        return "$name: $rows / ${first.text()} / ${times[RUNS / 2].text()} / ${times.last().text()}"
    }

    private suspend fun lines(store: UserStore): List<String> {
        val journal = JournalStore(store) { LIBRARY_NOW }
        val lists = ListStore(store) { LIBRARY_NOW }
        val titles = TitleStore(store) { LIBRARY_NOW }
        val profile = ProfileId(1)
        return buildList {
            add(line("Continue Watching") { journal.continueWatching(profile).first().size })
            add(line("History, first page") { journal.history(profile).size })
            add(line("History, name found") { journal.history(profile, HistoryFilter(name = "lantern")).size })
            add(line("History, name not found") { journal.history(profile, HistoryFilter(name = "no such name")).size })
            add(line("My List") { lists.myList(profile).first().size })
            val series = journal.history(profile, HistoryFilter(TitleKind.Series)).first().title.id
            add(line("Season") { journal.season(series, 1).first().size })
            add(line("Title") { listOfNotNull(titles.title(series).first()).size })
            add(line("Filling, begun") { store.read { fillingQueriesQueries.begunTitles(1, 20).executeAsList().size } })
            add(line("Filling, My List") { store.read { fillingQueriesQueries.listedTitles(1, 20).executeAsList().size } })
            add(line("Filling, History") { store.read { fillingQueriesQueries.playedTitles(1, 20).executeAsList().size } })
            val yearAgo = LIBRARY_NOW - 365.days.inWholeMilliseconds
            add(line("Filling, running series") { store.read { fillingQueriesQueries.runningSeries(1, yearAgo).executeAsList().size } })
        }
    }

    private fun Duration.text() = String.format(Locale.ROOT, "%.1f ms", toDouble(DurationUnit.MILLISECONDS))

    /** Leads [AndroidDatabaseDrivers] to files in [directory]. */
    private class InDirectory(
        base: Context,
        private val directory: File,
    ) : ContextWrapper(base) {
        override fun getApplicationContext(): Context = this

        override fun getDatabasePath(name: String): File = File(directory, name)
    }

    private companion object {
        const val RUNS = 15

        /** The time the library was made for, as in the volume test. */
        const val LIBRARY_NOW = 1_800_000_000_000L
    }
}
