package app.dodora.dodostream

import android.app.Application
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.TrackGroup
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ForwardingRenderer
import androidx.media3.test.utils.FakeRenderer
import app.dodora.dodostream.core.model.tracks.AudioTrack
import app.dodora.dodostream.core.model.tracks.SubtitleOption
import app.dodora.dodostream.shared.feature.player.PlayerTracks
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
                        SubtitleOption.inFile("5", "de", isForced = true),
                        SubtitleOption.inFile("6", "en", isForHardOfHearing = true),
                    ),
            ),
            file.toPlayerTracks(7),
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
}
