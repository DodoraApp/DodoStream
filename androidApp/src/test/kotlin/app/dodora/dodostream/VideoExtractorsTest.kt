package app.dodora.dodostream

import android.app.Application
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.ExtractorsFactory
import androidx.media3.extractor.metadata.Chapter
import androidx.media3.extractor.metadata.id3.BinaryFrame
import androidx.media3.extractor.mkv.MatroskaExtractor
import androidx.media3.test.utils.FakeExtractorInput
import androidx.media3.test.utils.FakeExtractorOutput
import androidx.media3.test.utils.TestUtil
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.FfmpegSubtitleExtractorsFactory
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
    private fun read(
        name: String,
        extractors: ExtractorsFactory,
    ): FakeExtractorOutput {
        val file = checkNotNull(javaClass.getResourceAsStream(name)).use { it.readBytes() }
        val extractor =
            extractors
                .createExtractors(Uri.parse("https://example.com/film.mkv"), emptyMap())
                .first { it.sniff(FakeExtractorInput.Builder().setData(file).build()) }
        assertTrue(extractor.underlyingImplementation is MatroskaExtractor)
        return TestUtil.extractAllSamplesFromByteArray(extractor, file)
    }

    private fun FakeExtractorOutput.styled() =
        (0 until trackOutputs.size()).map { trackOutputs.valueAt(it) }.first { it.lastFormat?.sampleMimeType == MimeTypes.TEXT_SSA }

    private fun Format.fonts(): Map<String, String> {
        val metadata = metadata ?: return emptyMap()
        return (0 until metadata.length())
            .map { metadata[it] }
            .filterIsInstance<BinaryFrame>()
            .associate { it.id to it.data.decodeToString(startIndex = 4) }
    }

    @Test
    fun `subtitles with their own look go on untouched, with the fonts of the file`() {
        val late = SubtitlesReadEarly { true }
        val output = read("/styled.mkv", VideoExtractorsFactory { false }.setSubtitleParserFactory(late))
        val format = checkNotNull(output.styled().lastFormat)
        // The first part tells the order of the fields, the second is the head of the script.
        assertTrue(format.initializationData[1].decodeToString().contains("Style: Default,Outfit"))
        assertTrue(
            output
                .styled()
                .getSampleData(0)
                .decodeToString()
                .contains("{\\pos(640,200)}Lantern Row"),
        )
        // The cover beside the font is left out.
        assertEquals(mapOf(FileFonts.FONT_ID to "not a real font"), format.fonts())
        assertEquals(
            23.976f,
            checkNotNull(output.trackOutputs.valueAt(0).lastFormat).frameRate,
            0.001f,
        )
    }

    @Test
    fun `the library still hands over fonts under the same name`() {
        val library = FfmpegSubtitleExtractorsFactory().setSubtitleParserFactory(SubtitlesReadEarly { true })
        val format = checkNotNull(read("/styled.mkv", library).styled().lastFormat)
        assertEquals(setOf(FileFonts.FONT_ID), format.fonts().keys)
    }

    @Test
    fun `a Matroska file tells its frame rate and its chapters`() {
        val output = read("/chapters.mkv", VideoExtractorsFactory { false })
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
        fun isEarly(
            type: String,
            drawsStyles: Boolean = true,
        ) = SubtitlesReadEarly { drawsStyles }.supportsFormat(Format.Builder().setSampleMimeType(type).build())
        assertTrue(isEarly(MimeTypes.APPLICATION_SUBRIP))
        assertFalse(isEarly(MimeTypes.TEXT_SSA))
        // Plain text is better than nothing.
        assertTrue(isEarly(MimeTypes.TEXT_SSA, drawsStyles = false))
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
