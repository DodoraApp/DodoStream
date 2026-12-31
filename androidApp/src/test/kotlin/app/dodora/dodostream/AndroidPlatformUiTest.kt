package app.dodora.dodostream

import android.app.Activity
import android.app.Application
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class AndroidPlatformUiTest {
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
    fun `externalPlayerPosition reads position and extra_position in Int or Long and ignores missing or zero`() {
        assertNull(externalPlayerPosition(null))
        assertNull(externalPlayerPosition(Intent()))
        assertNull(externalPlayerPosition(Intent().putExtra("position", 0)))
        assertNull(externalPlayerPosition(Intent().putExtra("extra_position", 0L)))
        assertEquals(284_000L, externalPlayerPosition(Intent().putExtra("position", 284_000)))
        assertEquals(284_000L, externalPlayerPosition(Intent().putExtra("position", 284_000L)))
        assertEquals(312_500L, externalPlayerPosition(Intent().putExtra("extra_position", 312_500L)))
        assertEquals(312_500L, externalPlayerPosition(Intent().putExtra("extra_position", 312_500)))
    }

    @Test
    fun `openExternalPlayer starts for result and returns the reported position`() {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val ui = AndroidPlatformUi().apply { attach(activity) }

        var reported: Long? = null
        assertTrue(ui.openExternalPlayer("https://video.example/stream.mkv", "Movie", 12_000L) { reported = it })
        val started = shadowOf(activity).nextStartedActivityForResult
        assertEquals(Intent.ACTION_VIEW, started.intent.action)
        assertEquals("video/*", started.intent.type)
        assertEquals("Movie", started.intent.getStringExtra("title"))
        assertTrue(started.intent.getBooleanExtra("return_result", false))

        shadowOf(activity).receiveResult(
            started.intent,
            Activity.RESULT_OK,
            Intent().putExtra("position", 284_000),
        )
        assertEquals(284_000L, reported)

        shadowOf(activity.application).checkActivities(true)
        assertFalse(ui.openExternalPlayer("https://video.example/stream.mkv", "Movie", 12_000L) {})
    }

    @Test
    fun `openExternalPlayer returns false when launching throws SecurityException`() {
        val activity = Robolectric.buildActivity(SecurityExceptionActivity::class.java).setup().get()
        val ui = AndroidPlatformUi().apply { attach(activity) }

        assertFalse(ui.openExternalPlayer("https://video.example/stream.mkv", "Movie", 12_000L) {})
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
