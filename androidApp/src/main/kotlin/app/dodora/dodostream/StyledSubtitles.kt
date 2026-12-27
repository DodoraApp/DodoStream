package app.dodora.dodostream

import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.Metadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.RendererConfiguration
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.SampleStream
import androidx.media3.extractor.ForwardingTrackOutput
import androidx.media3.extractor.TrackOutput
import androidx.media3.extractor.metadata.id3.BinaryFrame
import io.github.anilbeesetti.nextlib.media3ext.renderer.OffsetRenderer
import java.nio.ByteBuffer
import kotlin.math.abs

/** How large the picture is on the screen. Written by the interface, read by the thread that plays. */
@OptIn(UnstableApi::class)
class PictureArea {
    @Volatile
    var size: Size = Size.UNKNOWN
}

/**
 * Draws the subtitles that bring their own look (ASS and SSA) as pictures in the size of [area]. All others stay with
 * Media3. The delay goes to [offset] and not into the time, because only then a line that already stands is drawn again.
 *
 * Signs often move with the video, one line for each of its frames. So they are drawn once for each frame, for the time of
 * that frame, and [pictures] shows them together with it.
 */
@OptIn(UnstableApi::class)
internal class StyledSubtitlesRenderer(
    renderer: Renderer,
    private val offset: OffsetRenderer,
    private val delay: SubtitleDelay,
    private val area: PictureArea,
    private val pictures: StyledPictures,
    private val now: () -> Long = SystemClock::elapsedRealtime,
) : LimitedRenderer(renderer, { it.sampleMimeType == MimeTypes.TEXT_SSA }) {
    private var drawnFor = Size.UNKNOWN
    private var streamOffsetUs = 0L
    private var lastFrameUs = C.TIME_UNSET
    private var lastDrawnAt = 0L

    override fun enable(
        configuration: RendererConfiguration,
        formats: Array<Format>,
        stream: SampleStream,
        positionUs: Long,
        joining: Boolean,
        mayRenderStartOfStream: Boolean,
        startPositionUs: Long,
        offsetUs: Long,
        mediaPeriodId: MediaSource.MediaPeriodId,
    ) {
        streamOffsetUs = offsetUs
        super.enable(
            configuration,
            formats,
            stream,
            positionUs,
            joining,
            mayRenderStartOfStream,
            startPositionUs,
            offsetUs,
            mediaPeriodId,
        )
    }

    override fun replaceStream(
        formats: Array<Format>,
        stream: SampleStream,
        startPositionUs: Long,
        offsetUs: Long,
        mediaPeriodId: MediaSource.MediaPeriodId,
    ) {
        streamOffsetUs = offsetUs
        super.replaceStream(formats, stream, startPositionUs, offsetUs, mediaPeriodId)
    }

    override fun render(
        positionUs: Long,
        elapsedRealtimeUs: Long,
    ) {
        val delayMs = delay.micros / 1_000
        val size = area.size
        val looksDifferent = delayMs != offset.syncOffsetMilliseconds || size != drawnFor
        offset.syncOffsetMilliseconds = delayMs
        if (size != drawnFor) {
            drawnFor = size
            // Media3 sends this message only to the renderers of the video.
            handleMessage(Renderer.MSG_SET_VIDEO_OUTPUT_RESOLUTION, size)
        }
        val frame = pictures.nextFrame
        val frameUs = frame.positionUs + streamOffsetUs
        // Without a video, before its first frame after a jump, and after its last one.
        if (frame.positionUs == C.TIME_UNSET || abs(frameUs - positionUs) > FARTHEST_FRAME_MICROS) {
            lastFrameUs = C.TIME_UNSET
            return super.render(positionUs, elapsedRealtimeUs)
        }
        val now = now()
        val sinceDrawn = now - lastDrawnAt
        // Drawing the same frame again would use up the time of the next one.
        if (frameUs == lastFrameUs && sinceDrawn < STILL_MILLIS && !looksDifferent) return
        // The library ignores what comes faster, so the frame gets another try.
        if (sinceDrawn >= FASTEST_MILLIS || looksDifferent) {
            lastFrameUs = frameUs
            lastDrawnAt = now
        }
        pictures.drawFor(frame) { super.render(frameUs, elapsedRealtimeUs) }
    }

    private companion object {
        const val FARTHEST_FRAME_MICROS = 200_000L

        /** The library draws at most every 33 ms. */
        const val FASTEST_MILLIS = 35L

        /** No new frame for so long: paused, or a video with very few. */
        const val STILL_MILLIS = 100L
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
