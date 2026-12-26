package app.dodora.dodostream.core.data.db

import app.cash.sqldelight.db.SqlDriver
import app.dodora.dodostream.core.data.db.user.UserDatabase
import okio.FileSystem
import okio.Path
import kotlin.random.Random
import kotlin.test.AfterTest

/** Real SQLite files in a directory of their own. */
abstract class DatabaseTest {
    protected val files = FileSystem.SYSTEM
    protected val directory = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "dodo-db-${Random.nextLong()}"
    protected val userFile = directory / "user.db"
    protected val drivers = JdbcDatabaseDrivers(directory, nowMillis = { NOW_MILLIS })

    @AfterTest
    fun deleteFiles() = files.deleteRecursively(directory, mustExist = false)

    protected fun resource(name: String): ByteArray =
        checkNotNull(javaClass.classLoader.getResourceAsStream(name)) { "$name is missing" }.use { it.readBytes() }

    /** One or more rows in every table, as schema [version] stored them. */
    protected fun SqlDriver.fill(version: Int) =
        resource("user-db/$version.sql")
            .decodeToString()
            .lines()
            .filter { it.isNotBlank() && !it.startsWith("--") }
            .forEach { run(it) }

    protected fun SqlDriver.run(sql: String) = execute(null, sql, 0)

    protected fun SqlDriver.count(table: String): Int = checkNotNull(queryText("SELECT count(*) FROM $table")).toInt()

    protected fun SqlDriver.counts(): Map<String, Int> = UserDatabase.allTableNames().associateWith { count(it) }

    protected fun Path.damage() {
        files.write(this) { writeUtf8("this is no database, but it is long enough to look like the header of one".repeat(20)) }
    }

    protected companion object {
        const val NOW_MILLIS = 1_800_000_000_000L
    }
}
