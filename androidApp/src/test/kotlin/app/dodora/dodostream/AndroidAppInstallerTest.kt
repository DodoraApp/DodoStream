package app.dodora.dodostream

import android.app.Application
import android.content.Intent
import okio.FileSystem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class AndroidAppInstallerTest {
    private val app = RuntimeEnvironment.getApplication()
    private val installer = AndroidAppInstaller(app)
    private val file =
        (installer.directory / "update.apk").also {
            FileSystem.SYSTEM.createDirectories(installer.directory)
            FileSystem.SYSTEM.write(it) { writeUtf8("app") }
        }

    /** One test for both, because the provider remembers its directory for the whole process and every test has another one. */
    @Test
    fun `the installer of the system may read the file, and a device without one says so`() {
        assertTrue(installer.install(file))
        val intent = shadowOf(app).nextStartedActivity
        val address = checkNotNull(intent.data)
        assertEquals("application/vnd.android.package-archive", intent.type)
        assertEquals("content://${app.packageName}.files/updates/update.apk", address.toString())
        assertNotEquals(0, intent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION)
        assertEquals("app", app.contentResolver.openInputStream(address)?.use { it.readBytes().decodeToString() })
        shadowOf(app).checkActivities(true)
        assertFalse(installer.install(file))
    }
}
