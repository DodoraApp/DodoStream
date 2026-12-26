package app.dodora.dodostream.core.data.db

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import app.dodora.dodostream.core.data.db.user.UserDatabase
import okio.FileSystem
import okio.Path
import java.sql.SQLException
import java.util.Properties

/** SQLite on the JVM, for tests and the desktop run of the app. Behaves like the Android files as far as SQL goes. */
class JdbcDatabaseDrivers(
    private val directory: Path,
    private val nowMillis: () -> Long = System::currentTimeMillis,
) : DatabaseDrivers {
    override fun openUser(): OpenedUserDatabase {
        val path = directory / "user.db"
        return openUserDatabase(path, nowMillis(), ::isDamage) {
            // Without foreign keys, like on Android: a migration that rebuilds a table must not empty its children.
            prepare(path) { url -> JdbcSqliteDriver(url, Properties(), UserDatabase.Schema) }
            JdbcSqliteDriver(url(path), pragmas("synchronous" to "FULL", "foreign_keys" to "true"))
        }
    }

    override fun openCache(): SqlDriver {
        val path = directory / "cache.db"
        try {
            prepareCache(path)
        } catch (error: SQLException) {
            if (!isDamage(error)) throw error
            listOf("", "-wal", "-shm").forEach { FileSystem.SYSTEM.delete(directory / "cache.db$it", mustExist = false) }
            prepareCache(path)
        }
        return JdbcSqliteDriver(url(path), pragmas("synchronous" to "NORMAL"))
    }

    private fun prepareCache(path: Path) =
        prepare(path) { url ->
            JdbcSqliteDriver(url).also { driver ->
                if (driver.queryText("PRAGMA user_version") != CACHE_VERSION.toString()) {
                    CacheSchema.recreate(driver)
                    driver.execute(null, "PRAGMA user_version=$CACHE_VERSION", 0)
                }
            }
        }

    private fun prepare(
        path: Path,
        open: (String) -> SqlDriver,
    ) {
        FileSystem.SYSTEM.createDirectories(directory)
        val driver = open(url(path))
        // The file keeps this mode. If its first two connections both had to change it, one would fail at once.
        driver.queryText("PRAGMA journal_mode=WAL")
        driver.close()
    }

    private fun url(path: Path) = "jdbc:sqlite:$path"

    private fun pragmas(vararg values: Pair<String, String>) =
        Properties().apply {
            put("journal_mode", "WAL")
            put("busy_timeout", "5000")
            values.forEach { (name, value) -> put(name, value) }
        }

    private fun isDamage(error: Throwable): Boolean =
        generateSequence(error) { it.cause }.filterIsInstance<SQLException>().any { it.errorCode and PRIMARY_CODE in DAMAGED }

    private companion object {
        const val PRIMARY_CODE = 0xff

        /** SQLITE_CORRUPT and SQLITE_NOTADB. */
        val DAMAGED = setOf(11, 26)
    }
}
