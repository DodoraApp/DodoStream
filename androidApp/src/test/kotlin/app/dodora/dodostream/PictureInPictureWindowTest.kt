package app.dodora.dodostream

import android.app.AppOpsManager
import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Process
import android.util.Rational
import androidx.activity.ComponentActivity
import app.dodora.dodostream.core.data.platform.SmallVideo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
// Without the application of the app, which would start all of it.
@Config(sdk = [26, 35], application = Application::class)
class PictureInPictureWindowTest {
    private val app = RuntimeEnvironment.getApplication()
    private var toggles = 0

    @Before
    fun setUp() {
        shadowOf(app.packageManager).addActivityIfNotPresent(ComponentName(app, ComponentActivity::class.java))
        feature(PackageManager.FEATURE_PICTURE_IN_PICTURE, true)
        // Before Android 13 this permission of androidx keeps the receiver to the app. A device grants it at install.
        shadowOf(app).grantPermissions("${app.packageName}.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION")
    }

    @Test
    fun `a very wide or tall picture keeps a shape Android takes`() {
        assertEquals(Rational(16, 9), smallWindowRatio(1920, 1080))
        assertEquals(Rational(238, 100), smallWindowRatio(4000, 100))
        assertEquals(Rational(100, 238), smallWindowRatio(100, 4000))
        onWindow { window ->
            window.offer(video(this, right = 4000, bottom = 100))
            window.offer(video(this, right = 100, bottom = 4000))
        }
    }

    @Test
    fun `the button of the small window toggles, until its owner takes the video back`() =
        onWindow { window ->
            val owner = Any()
            window.offer(video(owner))
            press()
            assertEquals(1, toggles)

            window.withdraw(Any())
            press()
            assertEquals(2, toggles)

            window.withdraw(owner)
            press()
            assertEquals(2, toggles)
        }

    @Test
    fun `the window goes small on request and says so`() =
        onWindow { window ->
            window.enter()
            assertFalse("nothing was offered", checkNotNull(activity).isInPictureInPictureMode)
            window.offer(video(this))
            window.enter()
            assertTrue(checkNotNull(activity).isInPictureInPictureMode)
        }

    @Test
    fun `there is none on a TV, without the feature, or when it is switched off`() =
        onWindow { window ->
            assertTrue(window.isAvailable())

            feature(PackageManager.FEATURE_LEANBACK, true)
            assertFalse(window.isAvailable())
            window.offer(video(this))
            press()
            assertEquals("a TV takes no offer", 0, toggles)
            feature(PackageManager.FEATURE_LEANBACK, false)

            feature(PackageManager.FEATURE_PICTURE_IN_PICTURE, false)
            assertFalse(window.isAvailable())
            feature(PackageManager.FEATURE_PICTURE_IN_PICTURE, true)

            shadowOf(app.getSystemService(AppOpsManager::class.java))
                .setMode(AppOpsManager.OPSTR_PICTURE_IN_PICTURE, Process.myUid(), app.packageName, AppOpsManager.MODE_IGNORED)
            assertFalse(window.isAvailable())
        }

    private var activity: ComponentActivity? = null

    private fun onWindow(block: Any.(PictureInPictureWindow) -> Unit) {
        Robolectric.buildActivity(ComponentActivity::class.java).use { controller ->
            val window = PictureInPictureWindow()
            activity = controller.setup().get()
            window.attach(controller.get())
            block(window)
            window.detach(controller.get())
        }
    }

    private fun feature(
        name: String,
        isThere: Boolean,
    ) = shadowOf(app.packageManager).setSystemFeature(name, isThere)

    private fun video(
        owner: Any,
        right: Int = 1920,
        bottom: Int = 1080,
    ) = SmallVideo(owner, true, true, 0, 0, right, bottom, "Pause") { toggles++ }

    /** What the system sends for the button. */
    private fun press() {
        app.sendBroadcast(Intent(PictureInPictureWindow.ACTION_TOGGLE_PLAY).setPackage(app.packageName))
        ShadowLooper.idleMainLooper()
    }
}
