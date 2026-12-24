package app.dodora.dodostream

import app.cash.sqldelight.db.SqlDriver
import app.dodora.dodostream.core.data.db.queryText
import app.dodora.dodostream.core.data.db.user.UserDatabase
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

/** What only Android's SQLite classes decide: pragmas, and that a damaged file is never deleted. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 35], application = android.app.Application::class)
class AndroidDatabaseDriversTest {
    private val context = RuntimeEnvironment.getApplication()
    private val drivers = AndroidDatabaseDrivers(context)
    private val userFile: File = context.getDatabasePath("user.db")

    @Test
    fun `every commit reaches the disk and references are enforced`() {
        // The second time the file exists already and is not created.
        repeat(2) {
            val driver = drivers.openUser().driver
            assertEquals("wal", driver.queryText("PRAGMA journal_mode"))
            assertEquals("1", driver.queryText("PRAGMA foreign_keys"))
            UserDatabase(driver).transaction { assertEquals("2", driver.queryText("PRAGMA synchronous")) }
            driver.close()
        }
    }

    @Test
    fun `data survives a restart and a deleted profile takes its titles along`() {
        drivers.openUser().driver.apply {
            run("INSERT INTO profile(id,name,avatar,sort_order,created_at,last_used_at) VALUES(1,'Ada','fox',0,1,1)")
            run(
                "INSERT INTO title(profile_id,kind,type,content_id,name,search_name,refresh_at,created_at) " +
                    "VALUES(1,'movie','movie','tt1','North','north',0,1)",
            )
            close()
        }
        val driver = drivers.openUser().driver
        assertEquals("1", driver.queryText("SELECT count(*) FROM title"))
        driver.run("DELETE FROM profile")
        assertEquals("0", driver.queryText("SELECT count(*) FROM title"))
        driver.close()
    }

    @Test
    fun `a damaged file is kept aside and the app starts anew`() {
        val content = ByteArray(4096) { 0x55 }
        checkNotNull(userFile.parentFile).mkdirs()
        userFile.writeBytes(content)

        val opened = drivers.openUser()
        assertTrue(opened.startedAnew)
        opened.driver.close()

        val kept = checkNotNull(userFile.parentFile?.listFiles()).single { it.name.startsWith("user.damaged-") && it.name.endsWith(".db") }
        assertArrayEquals(content, kept.readBytes())
        assertFalse(drivers.openUser().also { it.driver.close() }.startedAnew)
    }

    @Test
    fun `a damaged or newer answer cache is replaced`() {
        val cacheFile = context.getDatabasePath("cache.db")
        checkNotNull(cacheFile.parentFile).mkdirs()
        cacheFile.writeBytes(ByteArray(4096) { 0x55 })
        drivers.openCache().apply {
            assertEquals("0", queryText("SELECT count(*) FROM response"))
            run("PRAGMA user_version=99")
            run("DROP TABLE response")
            close()
        }
        drivers.openCache().apply {
            assertEquals("0", queryText("SELECT count(*) FROM response"))
            close()
        }
    }

    private fun SqlDriver.run(sql: String) = execute(null, sql, 0)
}
