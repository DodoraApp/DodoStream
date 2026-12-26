package app.dodora.dodostream

import android.app.Application
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.metadata.Chapter
import androidx.media3.extractor.mkv.MatroskaExtractor
import androidx.media3.test.utils.FakeExtractorInput
import androidx.media3.test.utils.TestUtil
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class VideoExtractorsTest {
    @Test
    fun `a Matroska file tells its frame rate and its chapters`() {
        val file = checkNotNull(javaClass.getResourceAsStream("/chapters.mkv")).use { it.readBytes() }
        val uri = Uri.parse("https://example.com/film.mkv")
        val extractor =
            VideoExtractorsFactory { false }
                .createExtractors(uri, emptyMap())
                .first { it.sniff(FakeExtractorInput.Builder().setData(file).build()) }
        assertTrue(extractor.underlyingImplementation is MatroskaExtractor)
        val output = TestUtil.extractAllSamplesFromByteArray(extractor, file)
        val format = checkNotNull(output.trackOutputs.valueAt(0).lastFormat)
        assertEquals(23.976f, format.frameRate, 0.001f)
        val metadata = checkNotNull(format.metadata)
        val chapters = (0 until metadata.length()).map { metadata[it] }.filterIsInstance<Chapter>()
        assertEquals(listOf("Intro" to 0L, "Part A" to 1_000L), chapters.map { it.title?.value to it.startTimeMs })
    }

    private fun dolbyVision(codecs: String) =
        Format
            .Builder()
            .setSampleMimeType(MimeTypes.VIDEO_DOLBY_VISION)
            .setCodecs(codecs)
            .setWidth(3840)
            .build()

    @Test
    fun `Dolby Vision with two layers becomes HDR10 unless the device shows it`() {
        val disc = dolbyVision("dvhe.07.06")
        val picture = disc.withoutSecondLayer { false }
        assertEquals(MimeTypes.VIDEO_H265, picture.sampleMimeType)
        assertNull(picture.codecs)
        assertEquals(3840, picture.width)
        assertSame(disc, disc.withoutSecondLayer { true })
    }

    @Test
    fun `other Dolby Vision stays, and nobody asks for decoders`() {
        val stream = dolbyVision("dvhe.08.06")
        assertSame(stream, stream.withoutSecondLayer { error("not needed") })
    }

    @Test
    fun `text is read while loading, pictures are not`() {
        fun isEarly(type: String) = SubtitlesReadEarly.supportsFormat(Format.Builder().setSampleMimeType(type).build())
        assertTrue(isEarly(MimeTypes.APPLICATION_SUBRIP))
        assertTrue(isEarly(MimeTypes.TEXT_SSA))
        assertFalse(isEarly(MimeTypes.APPLICATION_PGS))
        assertFalse(isEarly(MimeTypes.APPLICATION_VOBSUB))
    }

    @Test
    fun `the numbers for the user are short`() {
        val picture =
            Format
                .Builder()
                .setSampleMimeType(MimeTypes.VIDEO_H265)
                .setWidth(3840)
                .setHeight(1600)
                .setFrameRate(24_000 / 1_001f)
                .setAverageBitrate(C.RATE_UNSET_INT)
                .build()
        assertEquals("HEVC · 3840×1600 · 23.976 fps", picture.describePicture())
        val sound = Format.Builder().setSampleMimeType(MimeTypes.AUDIO_TRUEHD).setChannelCount(8).setSampleRate(48_000).build()
        assertEquals("TrueHD · 7.1 · 48 kHz", sound.describeSound())
    }
}
