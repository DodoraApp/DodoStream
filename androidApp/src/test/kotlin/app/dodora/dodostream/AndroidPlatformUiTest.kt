package app.dodora.dodostream

import android.app.Activity
import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.ComponentActivity
import app.dodora.dodostream.core.data.platform.ExternalPlayerResult
import app.dodora.dodostream.core.data.platform.SmallVideo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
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
@Config(sdk = [26, 35], application = Application::class)
class AndroidPlatformUiTest {
    private val app = RuntimeEnvironment.getApplication()
    private val activity by lazy { Robolectric.buildActivity(ComponentActivity::class.java).setup().get() }
    private val platform by lazy { AndroidPlatformUi().also { it.attach(activity) } }

    @Before
    fun setUp() {
        shadowOf(app.packageManager).addActivityIfNotPresent(ComponentName(app, ComponentActivity::class.java))
        shadowOf(app.packageManager).setSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE, true)
        shadowOf(app).grantPermissions("${app.packageName}.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION")
    }

    @Test
    fun `externalPlayerIntent builds a video VIEW intent with title, return_result and position`() {
        val intent =
            checkNotNull(
                externalPlayerIntent(
                    url = "https://video.example/stream.mkv",
                    title = "Harbor · S2 E4",
                    positionMs = 95_000L,
                ),
            )
        assertEquals(Intent.ACTION_VIEW, intent.action)
        assertEquals("https://video.example/stream.mkv", intent.dataString)
        assertEquals("video/*", intent.type)
        assertNotEquals(0, intent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION)
        assertEquals("Harbor · S2 E4", intent.getStringExtra("title"))
        assertNull(intent.getStringExtra(Intent.EXTRA_TITLE))
        assertTrue(intent.getBooleanExtra("return_result", false))
        assertEquals(95_000, intent.getIntExtra("position", -1))
        assertFalse(intent.hasExtra("headers"))
    }

    @Test
    fun `externalPlayerIntent rejects non-HTTP schemes, omits null position and clamps negative position`() {
        assertNull(externalPlayerIntent("file:///storage/movie.mkv", "Movie", 0L))
        assertNull(externalPlayerIntent("content://example/video", "Movie", 0L))

        val live = checkNotNull(externalPlayerIntent("https://video.example/live.m3u8", "Live", null))
        assertFalse(live.hasExtra("position"))

        val clamped = checkNotNull(externalPlayerIntent("http://video.example/stream.mp4", "Movie", -500L))
        assertEquals(0, clamped.getIntExtra("position", -1))
    }

    @Test
    fun `externalPlayerResult parses completion, position and extra_position`() {
        assertEquals(ExternalPlayerResult.None, externalPlayerResult(null))
        assertEquals(ExternalPlayerResult.None, externalPlayerResult(Intent()))
        assertEquals(ExternalPlayerResult.None, externalPlayerResult(Intent().putExtra("position", 0)))
        assertEquals(ExternalPlayerResult.None, externalPlayerResult(Intent().putExtra("extra_position", 0L)))
        assertEquals(
            ExternalPlayerResult.Completed,
            externalPlayerResult(Intent().putExtra("end_by", "playback_completion")),
        )
        assertEquals(
            ExternalPlayerResult.Position(284_000L),
            externalPlayerResult(Intent().putExtra("position", 284_000)),
        )
        assertEquals(
            ExternalPlayerResult.Position(284_000L),
            externalPlayerResult(Intent().putExtra("position", 284_000L)),
        )
        assertEquals(
            ExternalPlayerResult.Position(312_500L),
            externalPlayerResult(Intent().putExtra("extra_position", 312_500L)),
        )
        assertEquals(
            ExternalPlayerResult.Position(312_500L),
            externalPlayerResult(Intent().putExtra("extra_position", 312_500)),
        )
    }

    @Test
    fun `openExternalPlayer preserves pending video across recreated activity and never mixes it with the next video`() {
        val controller1 = Robolectric.buildActivity(ComponentActivity::class.java).create()
        val ui1 = AndroidPlatformUi().apply { attach(controller1.get()) }
        controller1.start().resume()

        assertTrue(ui1.openExternalPlayer("https://video.example/film-a.mkv", "Film A", 12_000L, "film-A"))
        val launchedA = shadowOf(controller1.get()).nextStartedActivityForResult
        assertEquals("video/*", launchedA.intent.type)
        assertEquals("Film A", launchedA.intent.getStringExtra("title"))
        assertTrue(launchedA.intent.getBooleanExtra("return_result", false))

        // Simulate process death and recreation while the external player is open.
        val savedState = Bundle()
        controller1.saveInstanceState(savedState).pause().stop().destroy()
        ui1.detach(controller1.get())

        val delivered = mutableListOf<Pair<String, ExternalPlayerResult>>()
        val ui2 = AndroidPlatformUi().apply { setExternalPlayerResultListener { key, result -> delivered += key to result } }
        val controller2 = Robolectric.buildActivity(ComponentActivity::class.java).create(savedState)
        ui2.attach(controller2.get())
        controller2.start().resume()

        shadowOf(controller2.get()).receiveResult(
            launchedA.intent,
            Activity.RESULT_OK,
            Intent().putExtra("position", 284_000),
        )
        assertEquals(listOf("film-A" to ExternalPlayerResult.Position(284_000L)), delivered)

        // Next video receives its own result.
        assertTrue(ui2.openExternalPlayer("https://video.example/film-b.mkv", "Film B", 5_000L, "film-B"))
        val launchedB = shadowOf(controller2.get()).nextStartedActivityForResult
        shadowOf(controller2.get()).receiveResult(
            launchedB.intent,
            Activity.RESULT_OK,
            Intent().putExtra("end_by", "playback_completion"),
        )
        assertEquals("film-B" to ExternalPlayerResult.Completed, delivered.last())
        ui2.detach(controller2.get())
        controller2.pause().stop().destroy()
    }

    @Test
    fun `openExternalPlayer returns false on missing player or SecurityException and restores PiP offer`() {
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).create()
        val ui = AndroidPlatformUi().apply { attach(controller.get()) }
        controller.start().resume()
        var toggled = 0
        ui.smallWindow.offer(SmallVideo(this, true, true, 0, 0, 1920, 1080, "Pause") { toggled++ })

        shadowOf(controller.get().application).checkActivities(true)
        assertFalse(ui.openExternalPlayer("https://video.example/stream.mkv", "Movie", 12_000L, "film-A"))
        app.sendBroadcast(Intent(PictureInPictureWindow.ACTION_TOGGLE_PLAY).setPackage(app.packageName))
        ShadowLooper.idleMainLooper()
        assertEquals(1, toggled)
        ui.detach(controller.get())
        controller.pause().stop().destroy()

        val refusing = Robolectric.buildActivity(SecurityExceptionActivity::class.java).create()
        val refusingUi = AndroidPlatformUi().apply { attach(refusing.get()) }
        refusing.start().resume()
        assertFalse(refusingUi.openExternalPlayer("https://video.example/stream.mkv", "Movie", 12_000L, "film-B"))
        refusingUi.detach(refusing.get())
        refusing.pause().stop().destroy()
    }

    @Test
    fun `openExternalPlayer suppresses picture-in-picture on user leave before Android 12`() {
        val controller = Robolectric.buildActivity(UserLeaveActivity::class.java).create()
        val ui = AndroidPlatformUi().apply { attach(controller.get()) }
        controller.start().resume()
        ui.smallWindow.offer(SmallVideo(this, true, true, 0, 0, 1920, 1080, "Pause") {})

        assertTrue(ui.openExternalPlayer("https://video.example/stream.mkv", "Movie", 12_000L, "film-A"))
        controller.get().triggerUserLeave()
        assertFalse(controller.get().isInPictureInPictureMode)
        ui.detach(controller.get())
        controller.pause().stop().destroy()
    }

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

    class UserLeaveActivity : ComponentActivity() {
        fun triggerUserLeave() = onUserLeaveHint()
    }

    class SecurityExceptionActivity : ComponentActivity() {
        @Deprecated("Overrides framework launch hook for Robolectric SecurityException test")
        override fun startActivityForResult(
            intent: Intent,
            requestCode: Int,
            options: Bundle?,
        ): Unit = throw SecurityException("Activity is not exported")
    }
}
