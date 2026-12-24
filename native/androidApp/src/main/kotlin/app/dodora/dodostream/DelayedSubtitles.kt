package app.dodora.dodostream

import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ForwardingRenderer
import androidx.media3.exoplayer.Renderer

/** How much later the subtitles of the file come. Written by the engine, read by the thread that plays. */
class SubtitleDelay {
    @Volatile
    var micros = 0L
}

@OptIn(UnstableApi::class)
internal class DelayedRenderer(
    renderer: Renderer,
    private val delay: SubtitleDelay,
) : ForwardingRenderer(renderer) {
    override fun render(
        positionUs: Long,
        elapsedRealtimeUs: Long,
    ) = super.render(positionUs - delay.micros, elapsedRealtimeUs)
}
