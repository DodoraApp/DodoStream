package app.dodora.dodostream

import app.cash.sqldelight.db.SqlDriver
import app.dodora.dodostream.core.data.db.queryText
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.FileNotFoundException

/** The measurement for a real device with a tiny library: it runs through and leaves the data of the user alone. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28, 35], application = android.app.Application::class)
class VolumeMeasurementTest {
    private val context = RuntimeEnvironment.getApplication()
    private val userFile = context.getDatabasePath("user.db")

    @Test
    fun `every query is timed on a copy and the user's library stays as it is`() {
        val library =
            AndroidDatabaseDrivers(context).openUser().driver.run {
                run("INSERT INTO profile(id,name,avatar,sort_order,created_at,last_used_at) VALUES(1,'Ada','fox',0,1,1)")
                run(
                    "INSERT INTO title(id,profile_id,kind,type,content_id,name,search_name,refresh_at,created_at) " +
                        "VALUES(1,1,'series','series','tt1','North','north',0,1)",
                )
                listOf(1, 2).forEach {
                    run("INSERT INTO episode(title_id,episode_key,video_id,season,number,ordinal) VALUES(1,'s1e$it','tt1:1:$it',1,$it,$it)")
                }
                run(
                    "INSERT INTO play(profile_id,title_id,episode_key,season,number,played_at,time_kind,origin,created_at) " +
                        "VALUES(1,1,'s1e1',1,1,5,'exact','trakt',5)",
                )
                close()
                userFile.readBytes()
            }
        AndroidDatabaseDrivers(context).openUser().driver.run {
            run("DELETE FROM profile")
            run("INSERT INTO profile(id,name,avatar,sort_order,created_at,last_used_at) VALUES(9,'Mine','fox',0,1,1)")
            close()
        }

        val report = runBlocking { VolumeMeasurement(context) { library.inputStream() }.report() }

        listOf("Continue Watching: 1 /", "History, first page: 1 /", "Season: 2 /", "Title: 1 /", "Filling, History: 1 /").forEach {
            assertTrue("$it is missing in\n$report", it in report)
        }
        AndroidDatabaseDrivers(context).openUser().driver.run {
            assertEquals("Mine", queryText("SELECT group_concat(name) FROM profile"))
            close()
        }
        assertEquals(false, context.cacheDir.resolve("volume").exists())
    }

    @Test
    fun `a build without the library says so`() {
        val report = runBlocking { VolumeMeasurement(context) { throw FileNotFoundException() }.report() }
        assertTrue(report, "docs/volume-measurement.md" in report)
    }

    private fun SqlDriver.run(sql: String) = execute(null, sql, 0)
}
