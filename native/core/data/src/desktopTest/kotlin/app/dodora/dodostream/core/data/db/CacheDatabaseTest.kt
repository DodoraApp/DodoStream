package app.dodora.dodostream.core.data.db

import app.cash.sqldelight.db.SqlDriver
import okio.ByteString.Companion.encodeUtf8
import kotlin.test.Test
import kotlin.test.assertEquals

class CacheDatabaseTest : DatabaseTest() {
    private val row =
        "INSERT INTO response(source,kind,request,received_at,fresh_until,usable_until,used_at,size) " +
            "VALUES('s','meta','r',1,1,1,1,0)"

    private fun <T> withCache(block: SqlDriver.() -> T): T = drivers.openCache().let { driver -> driver.block().also { driver.close() } }

    @Test
    fun `answers survive a restart`() {
        withCache { run(row) }
        assertEquals(1, withCache { count("response") })
    }

    @Test
    fun `another version is replaced`() {
        withCache {
            run("DROP TABLE response")
            run("CREATE TABLE response(old TEXT)")
            run("INSERT INTO response VALUES('x')")
            run("PRAGMA user_version=99")
        }
        assertEquals(0, withCache { count("response") })
        withCache { run(row) }
    }

    @Test
    fun `a damaged file is replaced`() {
        files.createDirectories(directory)
        (directory / "cache.db").damage()
        withCache { run(row) }
        assertEquals(1, withCache { count("response") })
    }

    @Test
    fun `a changed table raises the version`() {
        val schema = withCache { queryText("SELECT group_concat(sql) FROM sqlite_master") }.orEmpty()
        val checksum = schema.encodeUtf8().sha256().hex().take(12)
        assertEquals("1 ba53be3a560b", "$CACHE_VERSION $checksum", "The table changed: raise CACHE_VERSION, then update this line")
    }
}
