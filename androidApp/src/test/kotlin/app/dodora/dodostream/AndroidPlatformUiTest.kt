package app.dodora.dodostream

import android.app.Application
import android.content.Intent
import androidx.activity.ComponentActivity
import org.junit.Assert.assertArrayEquals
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
    fun `externalPlayerIntent builds a video VIEW intent with title, position and headers`() {
        val intent =
            checkNotNull(
                externalPlayerIntent(
                    url = "https://video.example/stream.mkv",
                    title = "Harbor · S2 E4",
                    headers = mapOf("User-Agent" to "Dodo"),
                    positionMs = 95_000L,
                ),
            )
        assertEquals(Intent.ACTION_VIEW, intent.action)
        assertEquals("https://video.example/stream.mkv", intent.dataString)
        assertEquals("video/*", intent.type)
        assertNotEquals(0, intent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION)
        assertEquals("Harbor · S2 E4", intent.getStringExtra(Intent.EXTRA_TITLE))
        assertEquals(95_000, intent.getIntExtra("position", -1))
        assertArrayEquals(arrayOf("User-Agent", "Dodo"), intent.getStringArrayExtra("headers"))
    }

    @Test
    fun `externalPlayerIntent rejects non-HTTP schemes and clamps negative position`() {
        assertNull(externalPlayerIntent("file:///storage/movie.mkv", "Movie", emptyMap(), 0L))
        assertNull(externalPlayerIntent("content://example/video", "Movie", emptyMap(), 0L))

        val intent = checkNotNull(externalPlayerIntent("http://video.example/stream.mp4", "Movie", emptyMap(), -500L))
        assertEquals(0, intent.getIntExtra("position", -1))
        assertNull(intent.getStringArrayExtra("headers"))
    }

    @Test
    fun `openExternalPlayer starts the intent and returns false when no player handles it`() {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val ui = AndroidPlatformUi().apply { attach(activity) }

        assertTrue(ui.openExternalPlayer("https://video.example/stream.mkv", "Movie", emptyMap(), 12_000L))
        val launched = shadowOf(activity).nextStartedActivity
        assertEquals(Intent.ACTION_VIEW, launched.action)
        assertEquals("video/*", launched.type)

        shadowOf(activity.application).checkActivities(true)
        assertFalse(ui.openExternalPlayer("https://video.example/stream.mkv", "Movie", emptyMap(), 12_000L))
    }
}
