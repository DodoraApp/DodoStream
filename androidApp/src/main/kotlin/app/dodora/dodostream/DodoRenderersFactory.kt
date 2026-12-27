package app.dodora.dodostream

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.ExperimentalApi
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ForwardingRenderer
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.RendererCapabilities
import androidx.media3.exoplayer.audio.AudioRendererEventListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.text.TextOutput
import androidx.media3.exoplayer.text.TextRenderer
import androidx.media3.exoplayer.video.VideoRendererEventListener
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.FfmpegAudioRenderer
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.FfmpegTextRenderer
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.FfmpegVideoRenderer

/**
 * The renderers of Media3 first, because the device decodes best. FFmpeg follows for what it cannot decode, such as
 * TrueHD and DTS, and libass for subtitles with their own look. Subtitles come [delay] behind the picture, or ahead of it.
 */
@OptIn(UnstableApi::class, ExperimentalApi::class)
internal class DodoRenderersFactory(
    context: Context,
    private val delay: SubtitleDelay,
    choice: FfmpegChoice,
    private val area: PictureArea,
    private val pictures: StyledPictures,
) : DefaultRenderersFactory(context) {
    init {
        val _ = setEnableDecoderFallback(true)
        val _ =
            setMediaCodecSelector { type, isSecure, isTunneling ->
                if (choice.decodesPicture && MimeTypes.isVideo(type)) {
                    emptyList()
                } else {
                    MediaCodecSelector.DEFAULT.getDecoderInfos(type, isSecure, isTunneling)
                }
            }
    }

    override fun buildVideoRenderers(
        context: Context,
        extensionRendererMode: Int,
        mediaCodecSelector: MediaCodecSelector,
        enableDecoderFallback: Boolean,
        eventHandler: Handler,
        eventListener: VideoRendererEventListener,
        allowedVideoJoiningTimeMs: Long,
        out: ArrayList<Renderer>,
    ) {
        super.buildVideoRenderers(
            context,
            extensionRendererMode,
            mediaCodecSelector,
            enableDecoderFallback,
            eventHandler,
            eventListener,
            allowedVideoJoiningTimeMs,
            out,
        )
        val ffmpeg = FfmpegVideoRenderer(allowedVideoJoiningTimeMs, eventHandler, eventListener, MAX_DROPPED_VIDEO_FRAME_COUNT_TO_NOTIFY)
        out += SmallPicturesRenderer(ffmpeg)
    }

    override fun buildAudioRenderers(
        context: Context,
        extensionRendererMode: Int,
        mediaCodecSelector: MediaCodecSelector,
        enableDecoderFallback: Boolean,
        audioSink: AudioSink,
        eventHandler: Handler,
        eventListener: AudioRendererEventListener,
        out: ArrayList<Renderer>,
    ) {
        super.buildAudioRenderers(
            context,
            extensionRendererMode,
            mediaCodecSelector,
            enableDecoderFallback,
            audioSink,
            eventHandler,
            eventListener,
            out,
        )
        out += FfmpegAudioRenderer(eventHandler, eventListener, audioSink)
    }

    override fun buildTextRenderers(
        context: Context,
        output: TextOutput,
        outputLooper: Looper,
        extensionRendererMode: Int,
        out: ArrayList<Renderer>,
    ) {
        // Before the one of Media3, which would show these subtitles as plain text.
        // Without the detour over the main thread, which would bring them too late.
        val styled = FfmpegTextRenderer(context, pictures, null)
        out += StyledSubtitlesRenderer(styled, styled, delay, area, pictures)
        val text = TextRenderer(output, outputLooper)
        // The only way to unpack subtitles that are pictures when they are shown, see SubtitlesReadEarly.
        @Suppress("DEPRECATION")
        text.experimentalSetLegacyDecodingEnabled(true)
        out += DelayedRenderer(text, delay)
    }
}

/** Leaves out the formats it does not [take][takes], even if [renderer] could. */
@OptIn(UnstableApi::class)
internal open class LimitedRenderer(
    renderer: Renderer,
    takes: (Format) -> Boolean,
) : ForwardingRenderer(renderer) {
    private val capabilities = Limited(renderer.capabilities, takes)

    override fun getCapabilities(): RendererCapabilities = capabilities

    private class Limited(
        private val all: RendererCapabilities,
        private val takes: (Format) -> Boolean,
    ) : RendererCapabilities by all {
        override fun supportsFormat(format: Format): Int {
            val support = all.supportsFormat(format)
            // A format of another kind keeps its answer, or it would count as one of this renderer's.
            val isOwnKind = RendererCapabilities.getFormatSupport(support) != C.FORMAT_UNSUPPORTED_TYPE
            return if (isOwnKind && !takes(format)) RendererCapabilities.create(C.FORMAT_UNSUPPORTED_SUBTYPE) else support
        }

        // Kotlin does not pass on what Java gives a default.
        override fun setListener(listener: RendererCapabilities.Listener) = all.setListener(listener)

        override fun clearListener() = all.clearListener()
    }
}

/** A processor alone is too slow for 4K. Better no picture at once, so the next stream gets its chance. */
@OptIn(UnstableApi::class)
internal class SmallPicturesRenderer(
    renderer: Renderer,
) : LimitedRenderer(renderer, { it.width.toLong() * it.height <= MOST_PIXELS }) {
    private companion object {
        const val MOST_PIXELS = 1920L * 1200
    }
}
