package app.dodora.dodostream

import android.app.Application
import android.media.AudioManager
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.ComponentActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class AndroidPlatformUiTest {
    private val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
    private val platform = AndroidPlatformUi().also { it.attach(activity) }

    @Test
    fun `the volume is that of films and music`() {
        val audio = activity.getSystemService(AudioManager::class.java)
        platform.setVolume(1f)
        assertEquals(audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC), audio.getStreamVolume(AudioManager.STREAM_MUSIC))
        platform.setVolume(0f)
        assertEquals(0f, platform.volume())
    }

    @Test
    fun `the brightness starts at that of the system, never gets black and goes back`() {
        Settings.System.putInt(activity.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 255)
        assertEquals(1f, platform.brightness(), 0.01f)
        platform.setBrightness(0.5f)
        assertEquals(0.5f, platform.brightness(), 0.01f)
        platform.setBrightness(0f)
        assertTrue(activity.window.attributes.screenBrightness > 0)
        platform.setBrightness(null)
        assertEquals(WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE, activity.window.attributes.screenBrightness)
    }
}
