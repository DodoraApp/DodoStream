package app.dodora.dodostream.core.data.db

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import app.dodora.dodostream.core.data.db.user.UserDatabase
import okio.Path.Companion.toPath
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * Every version users may have must open with its data. The build compares the tables (`verifySqlDelightMigration`);
 * this test takes a filled file of each version and checks that no row is lost.
 *
 * A new version needs three things: `<n>.sqm`, `<n + 1>.db` from `generateCommonMainUserDatabaseSchema`, and
 * `<n + 1>.sql` with a row for every table.
 */
class UserMigrationTest : DatabaseTest() {
    private val schemas = checkNotNull(System.getProperty("dodo.userSchemas")).toPath()

    @Test
    fun `files of every version open with all their rows`() {
        val versions = files.list(schemas).filter { it.name.endsWith(".db") }.map { it.name.removeSuffix(".db").toInt() }
        assertEquals((1..UserDatabase.Schema.version.toInt()).toList(), versions.sorted(), "a schema file is missing")
        versions.forEach { version ->
            files.deleteRecursively(directory, mustExist = false)
            files.createDirectories(directory)
            files.copy(schemas / "$version.db", userFile)
            val old = JdbcSqliteDriver("jdbc:sqlite:$userFile")
            old.run("PRAGMA user_version=$version")
            old.fill(version)
            val before = old.tables().associateWith { old.count(it) }
            old.close()
            assertEquals(emptySet(), before.filterValues { it == 0 }.keys, "$version.sql leaves tables empty")

            val driver = drivers.openUser().driver
            assertEquals(UserDatabase.Schema.version.toString(), driver.queryText("PRAGMA user_version"))
            val after = driver.counts()
            assertEquals(before, before.mapValues { (table, _) -> after[table] }, "from version $version")
            assertNull(driver.queryText("PRAGMA foreign_key_check"), "from version $version")
            assertEquals("ok", driver.queryText("PRAGMA integrity_check"))
            driver.close()
        }
    }

    @Test
    fun `a series choice of version 1 has no stream filter and the order of the add-on`() {
        files.createDirectories(directory)
        files.copy(schemas / "1.db", userFile)
        val old = JdbcSqliteDriver("jdbc:sqlite:$userFile")
        old.run("PRAGMA user_version=1")
        old.fill(1)
        old.close()
        val driver = drivers.openUser().driver
        val columns = "filter_ready,filter_service,filter_source,filter_max_age_days,filter_max_bits,stream_order"
        val set = columns.split(",").joinToString(" AND ") { "$it IS NULL" }
        assertEquals("de", driver.queryText("SELECT audio_language FROM series_choice WHERE $set"))
        driver.close()
    }

    private fun SqlDriver.tables(): List<String> =
        checkNotNull(queryText("SELECT group_concat(name) FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%'")).split(",")
}
