package app.dodora.dodostream

import android.app.Application
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.text.Cue
import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ForwardingRenderer
import androidx.media3.test.utils.FakeRenderer
import io.github.anilbeesetti.nextlib.media3ext.renderer.OffsetRenderer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class StyledPicturesTest {
    private val pictures = StyledPictures()
    private val drawnFor = mutableListOf<Long>()
    private val delay = SubtitleDelay()
    private var now = 1_000L

    /** Draws something new at every call, as for a sign that moves. */
    private val drawing =
        object : ForwardingRenderer(FakeRenderer(C.TRACK_TYPE_TEXT)) {
            override fun render(
                positionUs: Long,
                elapsedRealtimeUs: Long,
            ) {
                drawnFor += positionUs
                pictures.onCues(cues("$positionUs"))
            }
        }
    private val renderer = StyledSubtitlesRenderer(drawing, OffsetRenderer(), delay, PictureArea(), pictures) { now }

    private fun cues(name: String) = CueGroup(listOf(Cue.Builder().setText(name).build()), 0)

    private fun frame(
        positionUs: Long,
        showsAtNanos: Long,
    ) = pictures.onVideoFrameAboutToBeRendered(positionUs, showsAtNanos, Format.Builder().build(), null)

    private fun shownAt(nanos: Long) = pictures.takeFor(nanos)?.map { it.text.toString() }

    @Test
    fun `a sign is drawn for the next frame and shown together with it`() {
        frame(positionUs = 2_042_000, showsAtNanos = 500)
        renderer.render(2_000_000, 0)
        assertEquals(listOf(2_042_000L), drawnFor)
        assertNull(shownAt(499))
        assertTrue(pictures.isWaiting)
        assertEquals(listOf("2042000"), shownAt(500))
        assertFalse(pictures.isWaiting)
    }

    @Test
    fun `each frame is drawn once and none too fast for the library`() {
        frame(positionUs = 2_000_000, showsAtNanos = 100)
        renderer.render(1_960_000, 0)
        now += 10
        renderer.render(1_970_000, 0)
        assertEquals(listOf(2_000_000L), drawnFor)

        // The library ignores this one, so the frame is tried again.
        now += 20
        frame(positionUs = 2_033_000, showsAtNanos = 200)
        renderer.render(1_990_000, 0)
        now += 10
        renderer.render(2_000_000, 0)
        now += 10
        renderer.render(2_010_000, 0)
        assertEquals(listOf(2_000_000L, 2_033_000L, 2_033_000L), drawnFor)
    }

    @Test
    fun `a paused picture gets a new delay at once and late subtitles soon`() {
        frame(positionUs = 2_000_000, showsAtNanos = 100)
        renderer.render(2_000_000, 0)
        now += 10
        delay.micros = 500_000
        renderer.render(2_000_000, 0)
        assertEquals(2, drawnFor.size)
        now += 100
        renderer.render(2_000_000, 0)
        assertEquals(3, drawnFor.size)
    }

    @Test
    fun `without a frame near the position the position counts`() {
        renderer.render(2_000_000, 0)
        assertEquals(listOf("2000000"), shownAt(0))
        frame(positionUs = 2_000_000, showsAtNanos = 100)
        renderer.render(60_000_000, 0)
        assertEquals(listOf("60000000"), shownAt(0))
    }

    @Test
    fun `a screen that is late skips to the newest picture`() {
        listOf(100L, 200L, 300L).forEach { time -> pictures.drawFor(VideoFrame(time, time)) { pictures.onCues(cues("$time")) } }
        assertEquals(listOf("200"), shownAt(250))
        assertEquals(listOf("300"), shownAt(300))
        assertNull(shownAt(400))
    }

    @Test
    fun `a jump throws away what is waiting`() {
        pictures.drawFor(VideoFrame(100, 100)) { pictures.onCues(cues("before")) }
        pictures.onCues(CueGroup.EMPTY_TIME_ZERO)
        assertEquals(emptyList<String>(), shownAt(0))
        assertNull(shownAt(100))
    }
}
