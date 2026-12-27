package app.dodora.dodostream

import android.media.MediaCodecInfo.CodecProfileLevel
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.mediacodec.MediaCodecUtil
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.Extractor
import androidx.media3.extractor.ExtractorInput
import androidx.media3.extractor.ExtractorOutput
import androidx.media3.extractor.ExtractorsFactory
import androidx.media3.extractor.ForwardingExtractor
import androidx.media3.extractor.ForwardingExtractorOutput
import androidx.media3.extractor.ForwardingTrackOutput
import androidx.media3.extractor.TrackOutput
import androidx.media3.extractor.mkv.EbmlProcessor
import androidx.media3.extractor.mkv.MatroskaExtractor
import androidx.media3.extractor.text.DefaultSubtitleParserFactory
import androidx.media3.extractor.text.SubtitleParser
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.FfmpegLibrary

/**
 * The usual readers of video files. They also tell the frame rate of Matroska files, which Media3 reads and keeps to
 * itself, and the fonts in them. Dolby Vision with two layers is passed on as the HDR10 it contains where the device
 * cannot show it.
 */
@OptIn(UnstableApi::class)
internal class VideoExtractorsFactory(
    private val showsTwoLayers: () -> Boolean = ::hasTwoLayerDecoder,
) : ExtractorsFactory {
    private val usual = DefaultExtractorsFactory()
    private var subtitles: SubtitleParser.Factory = SubtitlesReadEarly()

    override fun setSubtitleParserFactory(subtitleParserFactory: SubtitleParser.Factory): ExtractorsFactory {
        subtitles = subtitleParserFactory
        val _ = usual.setSubtitleParserFactory(subtitleParserFactory)
        return this
    }

    override fun createExtractors(): Array<Extractor> = usual.createExtractors().adapted()

    override fun createExtractors(
        uri: Uri,
        responseHeaders: Map<String, List<String>>,
    ): Array<Extractor> = usual.createExtractors(uri, responseHeaders).adapted()

    private fun Array<Extractor>.adapted(): Array<Extractor> =
        map { extractor ->
            val rates = mutableMapOf<Int, Float>()
            val fonts = FileFonts()
            val reader = if (extractor is MatroskaExtractor) MatroskaReader(subtitles, rates, fonts) else extractor
            AdaptingExtractor(reader, fonts) { track, format -> format.withFrameRate(rates[track]).withoutSecondLayer(showsTwoLayers) }
        }.toTypedArray()
}

/** Writes the frame rate of each video track into [rates] before its format is told, and collects the [fonts]. */
@OptIn(UnstableApi::class)
private class MatroskaReader(
    subtitles: SubtitleParser.Factory,
    private val rates: MutableMap<Int, Float>,
    private val fonts: FileFonts,
) : MatroskaExtractor(subtitles) {
    private var attachedAt = 0L

    override fun getElementType(id: Int): Int =
        when (id) {
            ATTACHMENTS, ATTACHED_FILE -> EbmlProcessor.ELEMENT_TYPE_MASTER
            FILE_DATA -> EbmlProcessor.ELEMENT_TYPE_BINARY
            else -> super.getElementType(id)
        }

    override fun isLevel1Element(id: Int) = id == ATTACHMENTS || super.isLevel1Element(id)

    override fun startMasterElement(
        id: Int,
        contentPosition: Long,
        contentSize: Long,
    ) {
        if (id == ATTACHED_FILE) attachedAt = contentPosition
        super.startMasterElement(id, contentPosition, contentSize)
    }

    override fun binaryElement(
        id: Int,
        contentSize: Int,
        input: ExtractorInput,
    ) {
        when {
            id != FILE_DATA -> {
                super.binaryElement(id, contentSize, input)
            }

            attachedAt in fonts || !fonts.takes(contentSize) -> {
                input.skipFully(contentSize)
            }

            else -> {
                val file = ByteArray(contentSize)
                input.readFully(file, 0, contentSize)
                fonts.add(attachedAt, file)
            }
        }
    }

    override fun endMasterElement(id: Int) {
        if (id == TRACK_ENTRY) {
            val track = getCurrentTrack(id)
            if (track.type == C.TRACK_TYPE_VIDEO && track.defaultSampleDurationNs > 0) {
                val rate = NANOS_PER_SECOND / track.defaultSampleDurationNs
                if (rate in PLAUSIBLE_RATES) rates[track.number] = rate
            }
        }
        super.endMasterElement(id)
        if (id == ATTACHMENTS) fonts.tellAgain()
    }

    private companion object {
        const val TRACK_ENTRY = 0xAE
        const val ATTACHMENTS = 0x1941A469
        const val ATTACHED_FILE = 0x61A7
        const val FILE_DATA = 0x465C
        const val NANOS_PER_SECOND = 1_000_000_000f

        // Files with a changing rate say nothing useful here.
        val PLAUSIBLE_RATES = 10f..121f
    }
}

@OptIn(UnstableApi::class)
private class AdaptingExtractor(
    extractor: Extractor,
    private val fonts: FileFonts,
    private val adapt: (track: Int, Format) -> Format,
) : ForwardingExtractor(extractor) {
    override fun init(output: ExtractorOutput) =
        super.init(
            object : ForwardingExtractorOutput(output) {
                override fun track(
                    id: Int,
                    type: Int,
                ): TrackOutput {
                    val track = super.track(id, type)
                    if (type == C.TRACK_TYPE_TEXT) return fonts.toldTo(track)
                    if (type != C.TRACK_TYPE_VIDEO) return track
                    return object : ForwardingTrackOutput(track) {
                        override fun format(format: Format) = super.format(adapt(id, format))
                    }
                }
            },
        )
}

@OptIn(UnstableApi::class)
private fun Format.withFrameRate(rate: Float?): Format = if (rate == null || frameRate > 0) this else buildUpon().setFrameRate(rate).build()

/** Profile 7 comes from discs: an HDR10 picture with a second layer that hardly any device decodes. */
@OptIn(UnstableApi::class)
internal fun Format.withoutSecondLayer(showsTwoLayers: () -> Boolean): Format {
    val hasTwoLayers = sampleMimeType == MimeTypes.VIDEO_DOLBY_VISION && TWO_LAYERS.any { codecs.orEmpty().startsWith(it) }
    if (!hasTwoLayers || showsTwoLayers()) return this
    // The name of the codec would still say Dolby Vision, and no decoder would take it.
    return buildUpon().setSampleMimeType(MimeTypes.VIDEO_H265).setCodecs(null).build()
}

private val TWO_LAYERS = listOf("dvhe.07", "dvh1.07")

@OptIn(UnstableApi::class)
private fun hasTwoLayerDecoder(): Boolean =
    try {
        MediaCodecUtil.getDecoderInfos(MimeTypes.VIDEO_DOLBY_VISION, false, false).any { decoder ->
            decoder.profileLevels.any { it.profile == CodecProfileLevel.DolbyVisionProfileDvheDtb }
        }
    } catch (_: MediaCodecUtil.DecoderQueryException) {
        false
    }

/**
 * Text is read while the file loads. Subtitles that are pictures wait until they are shown: unpacked, those of a whole
 * film ahead would take more memory than the film. Those with their own look go on as they are to what [drawsStyles].
 */
@OptIn(UnstableApi::class)
internal class SubtitlesReadEarly(
    private val drawsStyles: () -> Boolean = FfmpegLibrary::isAvailable,
) : SubtitleParser.Factory {
    private val all = DefaultSubtitleParserFactory()
    private val pictures =
        setOf(MimeTypes.APPLICATION_PGS, MimeTypes.APPLICATION_VOBSUB, MimeTypes.APPLICATION_DVBSUBS)

    override fun supportsFormat(format: Format) = !isReadLate(format.sampleMimeType) && all.supportsFormat(format)

    private fun isReadLate(type: String?) = type in pictures || (type == MimeTypes.TEXT_SSA && drawsStyles())

    override fun getCueReplacementBehavior(format: Format) = all.getCueReplacementBehavior(format)

    override fun create(format: Format): SubtitleParser = all.create(format)
}
