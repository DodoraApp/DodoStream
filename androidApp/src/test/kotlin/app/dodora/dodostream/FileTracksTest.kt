package app.dodora.dodostream

import android.app.Application
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.ColorInfo
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.TrackGroup
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.Tracks
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ForwardingRenderer
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.RendererCapabilities
import androidx.media3.test.utils.FakeRenderer
import app.dodora.dodostream.core.model.tracks.AudioTrack
import app.dodora.dodostream.core.model.tracks.DynamicRange
import app.dodora.dodostream.core.model.tracks.SubtitleFormat
import app.dodora.dodostream.core.model.tracks.SubtitleOption
import app.dodora.dodostream.shared.feature.player.PlayerTracks
import io.github.anilbeesetti.nextlib.media3ext.renderer.OffsetRenderer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class FileTracksTest {
    private fun group(
        id: String,
        type: String,
        language: String?,
        isSelected: Boolean = false,
        isSupported: Boolean = true,
        change: Format.Builder.() -> Unit = {},
    ): Tracks.Group {
        val format = Format.Builder().setSampleMimeType(type).setLanguage(language).apply(change).build()
        val support = if (isSupported) C.FORMAT_HANDLED else C.FORMAT_UNSUPPORTED_TYPE
        return Tracks.Group(TrackGroup(id, format), false, intArrayOf(support), booleanArrayOf(isSelected))
    }

    private val file =
        Tracks(
            listOf(
                group("0", MimeTypes.VIDEO_H265, null, isSelected = true),
                group("1", MimeTypes.AUDIO_E_AC3, "en", isSelected = true) {
                    setChannelCount(6).setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                },
                group("2", MimeTypes.AUDIO_AAC, "de") { setChannelCount(2).setLabel("Deutsch") },
                group("3", MimeTypes.AUDIO_AAC, "en") { setRoleFlags(C.ROLE_FLAG_COMMENTARY) },
                group("4", MimeTypes.AUDIO_DTS, "en", isSupported = false),
                group("5", MimeTypes.APPLICATION_SUBRIP, "de") { setSelectionFlags(C.SELECTION_FLAG_FORCED) },
                group("6", MimeTypes.APPLICATION_PGS, "en") { setRoleFlags(C.ROLE_FLAG_CAPTION) },
                group("7", MimeTypes.APPLICATION_CEA608, null),
            ),
        )

    @Test
    fun `the range of the picture is read from its format`() {
        fun format(
            type: String,
            transfer: Int,
        ) = Format
            .Builder()
            .setSampleMimeType(type)
            .setColorInfo(ColorInfo.Builder().setColorTransfer(transfer).build())
            .build()

        assertEquals(DynamicRange.DolbyVision, format(MimeTypes.VIDEO_DOLBY_VISION, C.COLOR_TRANSFER_ST2084).dynamicRange())
        assertEquals(DynamicRange.Hdr10, format(MimeTypes.VIDEO_H265, C.COLOR_TRANSFER_ST2084).dynamicRange())
        assertEquals(DynamicRange.Hlg, format(MimeTypes.VIDEO_H265, C.COLOR_TRANSFER_HLG).dynamicRange())
        assertNull(format(MimeTypes.VIDEO_H264, C.COLOR_TRANSFER_SDR).dynamicRange())
        assertNull(Format.Builder().setSampleMimeType(MimeTypes.VIDEO_H264).build().dynamicRange())
    }

    @Test
    fun `a file offers what this device can play, and no captions that may be empty`() {
        assertEquals(
            PlayerTracks(
                id = 7,
                audio =
                    listOf(
                        AudioTrack.of("1", "en", isDefault = true, channels = 6),
                        AudioTrack.of("2", "de", "Deutsch", channels = 2),
                        AudioTrack.of("3", "en", isExtra = true),
                    ),
                audioKey = "1",
                subtitles =
                    listOf(
                        SubtitleOption.inFile("5", "de", isForced = true, format = SubtitleFormat.Srt),
                        SubtitleOption.inFile("6", "en", isForHardOfHearing = true, format = SubtitleFormat.Pgs),
                    ),
            ),
            file.toPlayerTracks(7),
        )
    }

    @Test
    fun `only subtitles that keep their look count as styled`() {
        val texts =
            Tracks(
                listOf(
                    group("1", MimeTypes.APPLICATION_SUBRIP, "en"),
                    group("2", MimeTypes.TEXT_SSA, "en"),
                    group("3", MimeTypes.APPLICATION_MEDIA3_CUES, "en") { setCodecs(MimeTypes.TEXT_SSA) },
                ),
            )
        assertEquals(listOf(false, true, false), texts.toPlayerTracks(1).subtitles.map { it.isStyled })
    }

    @Test
    fun `subtitles say their format, also when their text was already read`() {
        val texts =
            Tracks(
                listOf(
                    group("1", MimeTypes.APPLICATION_MEDIA3_CUES, "en") { setCodecs(MimeTypes.APPLICATION_SUBRIP) },
                    group("2", MimeTypes.TEXT_SSA, "en"),
                    group("3", MimeTypes.APPLICATION_MEDIA3_CUES, "en") { setCodecs(MimeTypes.TEXT_SSA) },
                    group("4", MimeTypes.APPLICATION_PGS, "en"),
                    group("5", MimeTypes.APPLICATION_MEDIA3_CUES, "en"),
                ),
            )
        assertEquals(
            listOf(SubtitleFormat.Srt, SubtitleFormat.Ass, SubtitleFormat.Ass, SubtitleFormat.Pgs, null),
            texts.toPlayerTracks(1).subtitles.map { it.format },
        )
    }

    @Test
    fun `sound changes to a track of the file, and only to one that is there`() {
        val chosen = file.withAudio(TrackSelectionParameters.DEFAULT, "2")
        assertEquals(setOf("2"), chosen?.overrides?.keys?.map { it.id }?.toSet())
        assertNull(file.withAudio(TrackSelectionParameters.DEFAULT, "4"))
    }

    @Test
    fun `subtitles go on and off without touching the sound`() {
        val sound = file.withAudio(TrackSelectionParameters.DEFAULT, "2") ?: error("no sound")
        val on = file.withSubtitles(sound, SubtitleOption.inFile("6", "en").key)
        assertEquals(setOf("2", "6"), on.overrides.keys.map { it.id }.toSet())
        assertTrue(C.TRACK_TYPE_TEXT !in on.disabledTrackTypes)
        val off = file.withSubtitles(on, null)
        assertEquals(setOf("2"), off.overrides.keys.map { it.id }.toSet())
        assertTrue(C.TRACK_TYPE_TEXT in off.disabledTrackTypes)
    }

    @Test
    fun `choices stay when another reader numbers the tracks differently`() {
        val before =
            file.withSubtitles(
                file.withAudio(TrackSelectionParameters.DEFAULT, "2") ?: error("no sound"),
                SubtitleOption.inFile("6", "en").key,
            )
        val again =
            Tracks(
                listOf(
                    group("2", MimeTypes.AUDIO_AAC, "en"),
                    group("3", MimeTypes.AUDIO_AAC, "de"),
                    group("6", MimeTypes.APPLICATION_PGS, "en"),
                ),
            )
        val same = again.withSameChoices(before)
        assertEquals(setOf("3", "6"), same.overrides.keys.map { it.id }.toSet())
        assertTrue(C.TRACK_TYPE_TEXT !in same.disabledTrackTypes)

        val without = Tracks(listOf(group("3", MimeTypes.AUDIO_AAC, "de"))).withSameChoices(before)
        assertEquals(setOf("3"), without.overrides.keys.map { it.id }.toSet())
        assertTrue(C.TRACK_TYPE_TEXT in without.disabledTrackTypes)
    }

    @Test
    fun `a delay lets the text live behind the picture`() {
        val positions = mutableListOf<Long>()
        val text =
            object : ForwardingRenderer(FakeRenderer(C.TRACK_TYPE_TEXT)) {
                override fun render(
                    positionUs: Long,
                    elapsedRealtimeUs: Long,
                ) {
                    positions += positionUs
                }
            }
        val delay = SubtitleDelay()
        val renderer = DelayedRenderer(text, delay)
        renderer.render(10_000_000, 0)
        delay.micros = 1_500_000
        renderer.render(10_000_000, 0)
        delay.micros = -500_000
        renderer.render(10_000_000, 0)
        assertEquals(listOf(10_000_000L, 8_500_000L, 10_500_000L), positions)
    }

    @Test
    fun `only subtitles with their own look are drawn as pictures`() {
        val everything =
            object : FakeRenderer(C.TRACK_TYPE_TEXT) {
                override fun supportsFormat(format: Format) =
                    RendererCapabilities.create(
                        if (MimeTypes.isVideo(format.sampleMimeType)) C.FORMAT_UNSUPPORTED_TYPE else C.FORMAT_HANDLED,
                    )
            }
        val renderer = StyledSubtitlesRenderer(everything, OffsetRenderer(), SubtitleDelay(), PictureArea(), StyledPictures())

        fun support(type: String) =
            RendererCapabilities.getFormatSupport(
                renderer.capabilities.supportsFormat(Format.Builder().setSampleMimeType(type).build()),
            )
        assertEquals(C.FORMAT_HANDLED, support(MimeTypes.TEXT_SSA))
        assertEquals(C.FORMAT_UNSUPPORTED_SUBTYPE, support(MimeTypes.APPLICATION_SUBRIP))
        assertEquals(C.FORMAT_UNSUPPORTED_SUBTYPE, support(MimeTypes.APPLICATION_PGS))
        assertEquals(C.FORMAT_UNSUPPORTED_TYPE, support(MimeTypes.VIDEO_H264))
    }

    @Test
    fun `styled subtitles hear of the delay, and of the size of the picture once`() {
        val sizes = mutableListOf<Any?>()
        val positions = mutableListOf<Long>()
        val drawing =
            object : ForwardingRenderer(FakeRenderer(C.TRACK_TYPE_TEXT)) {
                override fun render(
                    positionUs: Long,
                    elapsedRealtimeUs: Long,
                ) {
                    positions += positionUs
                }

                override fun handleMessage(
                    messageType: Int,
                    message: Any?,
                ) {
                    if (messageType == Renderer.MSG_SET_VIDEO_OUTPUT_RESOLUTION) sizes += message
                }
            }
        val offset = OffsetRenderer()
        val delay = SubtitleDelay()
        val area = PictureArea()
        val renderer = StyledSubtitlesRenderer(drawing, offset, delay, area, StyledPictures())
        renderer.render(10_000_000, 0)
        area.size = Size(1920, 800)
        delay.micros = 1_500_000
        renderer.render(10_000_000, 0)
        renderer.render(10_000_000, 0)
        assertEquals(listOf<Any?>(Size(1920, 800)), sizes)
        assertEquals(1_500L, offset.syncOffsetMilliseconds)
        assertEquals(List(3) { 10_000_000L }, positions)
    }
}
