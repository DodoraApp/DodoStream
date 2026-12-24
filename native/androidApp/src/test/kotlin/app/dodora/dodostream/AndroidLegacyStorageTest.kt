package app.dodora.dodostream

import android.app.Application
import android.database.sqlite.SQLiteDatabase
import app.dodora.dodostream.core.data.legacy.LegacyContent
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

/** Reads the file as AsyncStorage of the old app makes it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 35], application = Application::class)
class AndroidLegacyStorageTest {
    private val context = RuntimeEnvironment.getApplication()
    private val file: File = context.getDatabasePath("RKStorage")
    private val storage = AndroidLegacyStorage(context)

    private fun write(vararg entries: Pair<String, String>) {
        checkNotNull(file.parentFile).mkdirs()
        SQLiteDatabase.openOrCreateDatabase(file, null).use { database ->
            database.version = 1
            database.execSQL("CREATE TABLE catalystLocalStorage (key TEXT PRIMARY KEY, value TEXT NOT NULL)")
            entries.forEach { (key, value) -> database.execSQL("INSERT INTO catalystLocalStorage VALUES(?,?)", arrayOf(key, value)) }
        }
    }

    @Test
    fun `a device without the old app has nothing, and no file appears`() {
        assertEquals(LegacyContent.None, storage.read())
        assertFalse(file.exists())
    }

    @Test
    fun `both stores are read, also when they are longer than Android reads at once`() {
        val long = "Ärger 🦤 ".repeat(400_000)
        write("profiles-registry" to "{}", "addon-storage" to long, "other" to "x")
        val found = storage.read() as LegacyContent.Found
        assertEquals("{}", found.profiles)
        assertEquals(long, found.addons)
    }

    @Test
    fun `a store that was never written is missing`() {
        write("profiles-registry" to "{}")
        assertNull((storage.read() as LegacyContent.Found).addons)
    }

    @Test
    fun `a damaged file is left as it is`() {
        val content = ByteArray(4096) { 0x55 }
        checkNotNull(file.parentFile).mkdirs()
        file.writeBytes(content)
        assertEquals(LegacyContent.Unreadable, storage.read())
        assertArrayEquals(content, file.readBytes())
    }

    @Test
    fun `a file without the table cannot be read`() {
        checkNotNull(file.parentFile).mkdirs()
        SQLiteDatabase.openOrCreateDatabase(file, null).use { it.execSQL("CREATE TABLE other(a)") }
        assertEquals(LegacyContent.Unreadable, storage.read())
    }
}
