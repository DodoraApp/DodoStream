package app.dodora.dodostream

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import android.content.ComponentName
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import androidx.work.NetworkType
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.WorkManagerTestInitHelper
import app.dodora.dodostream.shared.feature.downloads.DownloadNotice
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class AndroidDownloadHostTest {
    private val app = RuntimeEnvironment.getApplication()
    private val host = AndroidDownloadHost(app)
    private val notifications = app.getSystemService(NotificationManager::class.java)

    @Before
    fun prepare() = WorkManagerTestInitHelper.initializeTestWorkManager(app)

    private fun works() =
        WorkManager
            .getInstance(app)
            .getWorkInfosForUniqueWork(AndroidDownloadHost.WORK)
            .get()
            .filter { it.state != WorkInfo.State.CANCELLED }

    @Test
    fun `the work waits for a network that costs nothing and the next one comes behind it`() {
        host.start(anyNetwork = false)
        host.start(anyNetwork = false)
        assertEquals(listOf(NetworkType.UNMETERED, NetworkType.UNMETERED), works().map { it.constraints.requiredNetworkType })
        assertEquals(setOf(WorkInfo.State.ENQUEUED, WorkInfo.State.BLOCKED), works().map { it.state }.toSet())
    }

    @Test
    fun `a new condition replaces what waits`() {
        host.start(anyNetwork = false)
        host.start(anyNetwork = true, anew = true)
        assertEquals(listOf(NetworkType.CONNECTED), works().map { it.constraints.requiredNetworkType })
    }

    @Test
    fun `only a device with a touch screen that is no TV keeps downloads`() {
        val features = shadowOf(app.packageManager)
        features.setSystemFeature(PackageManager.FEATURE_TOUCHSCREEN, true)
        features.setSystemFeature(PackageManager.FEATURE_LEANBACK, false)
        assertTrue(AndroidDownloadHost(app).isSupported)
        features.setSystemFeature(PackageManager.FEATURE_LEANBACK, true)
        assertFalse(AndroidDownloadHost(app).isSupported)
        features.setSystemFeature(PackageManager.FEATURE_LEANBACK, false)
        features.setSystemFeature(PackageManager.FEATURE_TOUCHSCREEN, false)
        assertFalse(AndroidDownloadHost(app).isSupported)
    }

    @Test
    fun `the service of the work has the type of a transfer`() {
        val service = ComponentName(app, "androidx.work.impl.foreground.SystemForegroundService")
        assertEquals(ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC, app.packageManager.getServiceInfo(service, 0).foregroundServiceType)
    }

    @Test
    fun `a notification comes only with the permission and goes with the work`() =
        runTest {
            val notification = DownloadNotification(app)
            val notice = DownloadNotice("Ferry", "Downloading · 40%", progress = 0.4f)
            shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
            notification.show(notice)
            assertEquals(0, notifications.activeNotifications.size)

            shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
            notification.show(notice)
            val shown = notifications.activeNotifications.single().notification
            assertEquals("Ferry", shown.extras.getString("android.title"))
            assertEquals(40, shown.extras.getInt("android.progress"))
            notification.clear()
            assertEquals(0, notifications.activeNotifications.size)
        }
}
