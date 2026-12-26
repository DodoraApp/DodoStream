package app.dodora.dodostream

import androidx.annotation.OptIn
import androidx.media3.common.Format
import androidx.media3.common.Metadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.Renderer
import androidx.media3.extractor.ForwardingTrackOutput
import androidx.media3.extractor.TrackOutput
import androidx.media3.extractor.metadata.id3.BinaryFrame
import io.github.anilbeesetti.nextlib.media3ext.renderer.OffsetRenderer
import java.nio.ByteBuffer

/** How large the picture is on the screen. Written by the interface, read by the thread that plays. */
@OptIn(UnstableApi::class)
class PictureArea {
    @Volatile
    var size: Size = Size.UNKNOWN
}

/**
 * Draws the subtitles that bring their own look (ASS and SSA) as pictures in the size of [area]. All others stay with
 * Media3. The delay goes to [offset] and not into the time, because only then a line that already stands is drawn again.
 */
@OptIn(UnstableApi::class)
internal class StyledSubtitlesRenderer(
    renderer: Renderer,
    private val offset: OffsetRenderer,
    private val delay: SubtitleDelay,
    private val area: PictureArea,
) : LimitedRenderer(renderer, { it.sampleMimeType == MimeTypes.TEXT_SSA }) {
    private var drawnFor = Size.UNKNOWN

    override fun render(
        positionUs: Long,
        elapsedRealtimeUs: Long,
    ) {
        offset.syncOffsetMilliseconds = delay.micros / 1_000
        val size = area.size
        if (size != drawnFor) {
            drawnFor = size
            // Media3 sends this message only to the renderers of the video.
            handleMessage(Renderer.MSG_SET_VIDEO_OUTPUT_RESOLUTION, size)
        }
        super.render(positionUs, elapsedRealtimeUs)
    }
}

/**
 * The fonts inside one Matroska file. The renderer finds them in the format of the subtitles. They often come after the
 * tracks, so the formats are then told a second time.
 */
@OptIn(UnstableApi::class)
internal class FileFonts {
    // By their place, because a file is read again from the start after some jumps.
    private val fonts = linkedMapOf<Long, ByteArray>()
    private val told = mutableMapOf<TrackOutput, Format>()

    fun takes(size: Int): Boolean =
        size in SMALLEST_FONT..LARGEST_FONT && fonts.size < MOST_FONTS && fonts.values.sumOf { it.size } + size <= ALL_FONTS

    operator fun contains(place: Long) = place in fonts

    /** Files also attach covers. */
    fun add(
        place: Long,
        file: ByteArray,
    ) {
        if (ByteBuffer.wrap(file).int in FONT_STARTS) fonts[place] = file
    }

    fun tellAgain() {
        if (fonts.isNotEmpty()) told.forEach { (track, format) -> track.format(format.withFonts()) }
    }

    fun toldTo(track: TrackOutput): TrackOutput =
        object : ForwardingTrackOutput(track) {
            override fun format(format: Format) {
                if (format.sampleMimeType != MimeTypes.TEXT_SSA) return super.format(format)
                told[track] = format
                super.format(format.withFonts())
            }
        }

    private fun Format.withFonts(): Format {
        if (fonts.isEmpty()) return this
        val frames = fonts.values.map { BinaryFrame(FONT_ID, it) }.toTypedArray<Metadata.Entry>()
        return buildUpon().setMetadata((metadata ?: Metadata()).copyWithAppendedEntries(*frames)).build()
    }

    companion object {
        /** The name under which the renderer looks for them. */
        const val FONT_ID = "nextlib/matroska-font"
        private const val SMALLEST_FONT = 4
        private const val LARGEST_FONT = 16 shl 20
        private const val ALL_FONTS = 32 shl 20
        private const val MOST_FONTS = 64

        /** TrueType, OpenType, a collection, and TrueType of old Macs. */
        private val FONT_STARTS = setOf(0x00010000, 0x4F54544F, 0x74746366, 0x74727565)
    }
}
