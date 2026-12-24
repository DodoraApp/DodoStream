package app.dodora.dodostream.core.data.db

import app.cash.sqldelight.db.SqlDriver
import app.dodora.dodostream.core.data.db.user.UserDatabase
import app.dodora.dodostream.core.model.EpisodeKey
import java.sql.SQLException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class UserDatabaseTest : DatabaseTest() {
    private fun withUserDatabase(block: SqlDriver.() -> Unit) {
        val opened = drivers.openUser()
        try {
            opened.driver.block()
        } finally {
            opened.driver.close()
        }
    }

    @Test
    fun `every table takes a row and keeps it over a restart`() {
        lateinit var before: Map<String, Int>
        withUserDatabase {
            fill(version = 1)
            before = counts()
        }
        assertEquals(emptySet(), before.filterValues { it == 0 }.keys)
        withUserDatabase { assertEquals(before, counts()) }
    }

    @Test
    fun `deleting a profile leaves nothing of it and nothing else is lost`() =
        withUserDatabase {
            fill(version = 1)
            UserDatabase(this).profilesQueries.deleteProfile(1)

            // What belongs to the device or to the other profile.
            val remaining = mapOf("profile" to 1, "device_setting" to 1, "addon" to 1, "title" to 1)
            assertEquals(remaining, counts().filterValues { it > 0 })
        }

    @Test
    fun `the database refuses rows that make no sense`() =
        withUserDatabase {
            fill(version = 1)
            val play =
                "INSERT INTO play(profile_id,title_id,episode_key,season,number,played_at,time_kind,origin,session_id,created_at) VALUES"
            val refused =
                mapOf(
                    "a position in a channel" to "INSERT INTO position VALUES(2,'',5,10,1)",
                    "a play of a channel" to "$play(1,2,'',NULL,NULL,1,'exact','played','b',1)",
                    "a position without a length" to "INSERT INTO position VALUES(1,'s1e1',5,0,1)",
                    "a position after the end" to "INSERT INTO position VALUES(1,'s1e1',11,10,1)",
                    "a label that contradicts the key" to "$play(1,1,'s1e2',1,3,1,'exact','played','b',1)",
                    "the same session and episode twice" to "$play(1,1,'s1e1',1,1,2,'exact','played','a',1)",
                    "a play of another profile's title" to "$play(2,1,'s1e1',1,1,1,'exact','played','b',1)",
                    "a watched entry without a session" to "$play(1,1,'s1e1',1,1,1,'exact','played',NULL,1)",
                    "a list entry of another profile's title" to "INSERT INTO user_list_item VALUES(1,1,3,1)",
                    "one ID for two titles" to "INSERT INTO title_alias VALUES(1,'series','imdb','tt1',2)",
                    "a second My List" to "INSERT INTO user_list(profile_id,kind) VALUES(1,'my_list')",
                    "two intentions for one play" to
                        "INSERT INTO outbox(profile_id,service,area,title_id,play_id,wanted,created_at) VALUES(1,'trakt','play',1,1,'absent',1)",
                    "a finished download without a file" to
                        "INSERT INTO download(title_id,episode_key,state,created_at) VALUES(1,'s1e1','done',1)",
                )
            val accepted = refused.filterValues { sql -> runCatching { run(sql) }.exceptionOrNull() !is SQLException }.keys
            assertEquals(emptySet(), accepted)
        }

    @Test
    fun `episode keys match what the journal expects`() =
        withUserDatabase {
            fill(version = 1)
            listOf(
                Triple(EpisodeKey.of(season = 2, number = 14), 2, 14),
                Triple(EpisodeKey.ofVideo("tt1:extra"), null, null),
            ).forEachIndexed { index, (key, season, number) ->
                run(
                    "INSERT INTO play(profile_id,title_id,episode_key,season,number,played_at,time_kind,origin,session_id,created_at) " +
                        "VALUES(1,1,'${key.value}',$season,$number,1,'exact','played','key-$index',1)",
                )
            }
        }

    @Test
    fun `every commit reaches the disk and references are enforced`() =
        withUserDatabase {
            assertEquals("wal", queryText("PRAGMA journal_mode"))
            assertEquals("2", queryText("PRAGMA synchronous"))
            assertEquals("1", queryText("PRAGMA foreign_keys"))
        }

    @Test
    fun `a file that is no database is kept aside and the app starts anew`() {
        files.createDirectories(directory)
        userFile.damage()
        val content = files.read(userFile) { readByteString() }

        val opened = drivers.openUser()
        assertTrue(opened.startedAnew)
        assertEquals(0, opened.driver.count("profile"))
        opened.driver.close()

        assertEquals(content, files.read(directory / "user.damaged-$NOW_MILLIS.db") { readByteString() })
        assertFalse(drivers.openUser().also { it.driver.close() }.startedAnew)
    }

    @Test
    fun `damage reported while running is examined at the next start`() {
        withUserDatabase { fill(version = 1) }
        // A false alarm keeps the data.
        markSuspect(userFile)
        val opened = drivers.openUser()
        assertFalse(opened.startedAnew)
        assertEquals(2, opened.driver.count("profile"))
        opened.driver.run("PRAGMA wal_checkpoint(TRUNCATE)")
        opened.driver.close()

        // The header stays readable, so opening alone does not notice anything.
        val bytes = files.read(userFile) { readByteArray() }
        bytes.fill(0x55, fromIndex = bytes.size / 2)
        files.write(userFile) { write(bytes) }
        markSuspect(userFile)
        assertTrue(drivers.openUser().also { it.driver.close() }.startedAnew)
        assertFalse(files.exists(directory / "user.db-suspect"))
    }

    @Test
    fun `an error that is no damage never touches the file`() {
        files.createDirectories(directory)
        userFile.damage()
        assertFailsWith<IllegalStateException> {
            openUserDatabase(userFile, NOW_MILLIS, isDamage = { false }) { error("disk full") }
        }
        assertEquals(listOf(userFile), files.list(directory))
    }
}
