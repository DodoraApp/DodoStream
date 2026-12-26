package app.dodora.dodostream.core.data.db

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.SqlSchema
import app.dodora.dodostream.core.data.db.cache.CacheDatabase
import co.touchlab.kermit.Logger
import okio.FileSystem
import okio.Path

private val log = Logger.withTag("Database")

/** Opens the two SQLite files. Both calls touch the disk, so they never run on the main thread. */
interface DatabaseDrivers {
    /** `user.db`: what the user did. Every commit is on the disk before it returns, and foreign keys are enforced. */
    fun openUser(): OpenedUserDatabase

    /** `cache.db`: answers of the add-ons. A damaged or outdated file is replaced without a word. */
    fun openCache(): SqlDriver
}

/** [startedAnew] is true when the file was damaged and an empty one took its place. */
class OpenedUserDatabase(
    val driver: SqlDriver,
    val startedAnew: Boolean,
)

/** Raised when the answer cache changes its table; its content is then thrown away instead of migrated. */
const val CACHE_VERSION = 1L

/** The schema of `cache.db`. It has no migrations: every other version is dropped and created anew. */
object CacheSchema : SqlSchema<QueryResult.Value<Unit>> by CacheDatabase.Schema {
    override val version = CACHE_VERSION

    fun recreate(driver: SqlDriver) {
        driver.execute(null, "DROP TABLE IF EXISTS response", 0)
        create(driver)
    }
}

/**
 * Opens `user.db` at [path] with [open]. A file that SQLite calls damaged ([isDamage]) is moved aside and never deleted,
 * because it may still be rescued; an empty database takes its place.
 *
 * Damage can also show up while the app runs. The platform then calls [markSuspect], and the next start examines the
 * whole file once. A check at every start would cost a slow device too much time.
 */
fun openUserDatabase(
    path: Path,
    nowMillis: Long,
    isDamage: (Throwable) -> Boolean,
    fileSystem: FileSystem = FileSystem.SYSTEM,
    open: () -> SqlDriver,
): OpenedUserDatabase {
    val suspect = suspectMarker(path)
    val healthy =
        try {
            val driver = open()
            if (!fileSystem.exists(suspect) || driver.isHealthy(isDamage)) {
                driver
            } else {
                driver.close()
                null
            }
        } catch (error: Exception) {
            // Only damage starts anew. After any other error, such as a full disk, the file is still good.
            if (!isDamage(error)) throw error
            null
        }
    if (healthy == null) {
        log.e { "user.db is damaged; it is kept aside and an empty one takes its place" }
        setAside(path, nowMillis, fileSystem)
    }
    fileSystem.delete(suspect, mustExist = false)
    return OpenedUserDatabase(driver = healthy ?: open(), startedAnew = healthy == null)
}

/** Remembers that SQLite reported damage in the database at [path], for the next start. */
fun markSuspect(
    path: Path,
    fileSystem: FileSystem = FileSystem.SYSTEM,
) = fileSystem.write(suspectMarker(path)) {}

private fun suspectMarker(path: Path): Path = path.sibling("${path.name}-suspect")

private fun Path.sibling(name: String): Path = checkNotNull(parent) / name

private fun SqlDriver.isHealthy(isDamage: (Throwable) -> Boolean): Boolean =
    try {
        queryText("PRAGMA quick_check(1)") == "ok"
    } catch (error: Exception) {
        if (!isDamage(error)) throw error
        false
    }

/** The write-ahead log belongs to the file: it may hold the latest commits. The shared memory file is only an index. */
private fun setAside(
    path: Path,
    nowMillis: Long,
    fileSystem: FileSystem,
) {
    val target = path.sibling("${path.name.removeSuffix(".db")}.damaged-$nowMillis.db")
    fileSystem.atomicMove(path, target)
    val writeAheadLog = path.sibling("${path.name}-wal")
    if (fileSystem.exists(writeAheadLog)) fileSystem.atomicMove(writeAheadLog, target.sibling("${target.name}-wal"))
    fileSystem.delete(path.sibling("${path.name}-shm"), mustExist = false)
}

/** The first column of the first row as text, or null without a row. For pragmas, which SQLDelight does not cover. */
fun SqlDriver.queryText(sql: String): String? =
    executeQuery(
        identifier = null,
        sql = sql,
        mapper = { cursor -> QueryResult.Value(if (cursor.next().value) cursor.getString(0) else null) },
        parameters = 0,
    ).value
