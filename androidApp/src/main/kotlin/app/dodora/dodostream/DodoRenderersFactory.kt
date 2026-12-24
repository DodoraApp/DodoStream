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
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.FfmpegVideoRenderer

/** Whether the decoders of the device are left out for the picture. Written by the engine, read by the thread that plays. */
class DecoderChoice {
    @Volatile
    var decodesItself = false
}

/**
 * The renderers of Media3 first, because the device decodes best. FFmpeg follows for what it cannot decode, such as
 * TrueHD and DTS. The one for text lives [delay] behind the picture, or ahead of it.
 */
@OptIn(UnstableApi::class, ExperimentalApi::class)
internal class DodoRenderersFactory(
    context: Context,
    private val delay: SubtitleDelay,
    choice: DecoderChoice,
) : DefaultRenderersFactory(context) {
    init {
        val _ = setEnableDecoderFallback(true)
        val _ =
            setMediaCodecSelector { type, isSecure, isTunneling ->
                if (choice.decodesItself && MimeTypes.isVideo(type)) {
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
        val text = TextRenderer(output, outputLooper)
        // The only way to unpack subtitles that are pictures when they are shown, see SubtitlesReadEarly.
        @Suppress("DEPRECATION")
        text.experimentalSetLegacyDecodingEnabled(true)
        out += DelayedRenderer(text, delay)
    }
}

/** A processor alone is too slow for 4K. Better no picture at once, so the next stream gets its chance. */
@OptIn(UnstableApi::class)
internal class SmallPicturesRenderer(
    renderer: Renderer,
) : ForwardingRenderer(renderer) {
    private val capabilities = SmallPictures(renderer.capabilities)

    override fun getCapabilities(): RendererCapabilities = capabilities

    private class SmallPictures(
        private val all: RendererCapabilities,
    ) : RendererCapabilities by all {
        override fun supportsFormat(format: Format): Int =
            if (format.width.toLong() * format.height > MOST_PIXELS) {
                RendererCapabilities.create(C.FORMAT_UNSUPPORTED_SUBTYPE)
            } else {
                all.supportsFormat(format)
            }

        // Kotlin does not pass on what Java gives a default.
        override fun setListener(listener: RendererCapabilities.Listener) = all.setListener(listener)

        override fun clearListener() = all.clearListener()
    }

    private companion object {
        const val MOST_PIXELS = 1920L * 1200
    }
}
