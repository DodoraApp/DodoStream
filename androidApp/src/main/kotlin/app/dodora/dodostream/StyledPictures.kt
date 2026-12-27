package app.dodora.dodostream

import android.media.MediaFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Choreographer
import androidx.annotation.OptIn
import androidx.annotation.RequiresApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.requireView
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.text.Cue
import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.text.TextOutput
import androidx.media3.exoplayer.video.VideoFrameMetadataListener

/** A frame of the video that is on its way to the screen. */
internal data class VideoFrame(
    val positionUs: Long,
    val showsAtNanos: Long,
)

/**
 * Keeps styled subtitles in step with the video. The player hands over every frame some milliseconds before it is shown.
 * What is drawn for it waits here until the screen shows that frame.
 */
@OptIn(UnstableApi::class)
class StyledPictures :
    TextOutput,
    VideoFrameMetadataListener {
    private class Picture(
        val cues: List<Cue>,
        val showsAtNanos: Long,
    )

    /** Used only by the thread that plays, as is [showsAtNanos]. */
    internal var nextFrame = VideoFrame(C.TIME_UNSET, 0)
        private set
    private var showsAtNanos = AT_ONCE

    private val waiting = ArrayDeque<Picture>()

    /** Called by the thread that plays. */
    @Volatile
    internal var onWaiting: (() -> Unit)? = null

    override fun onVideoFrameAboutToBeRendered(
        presentationTimeUs: Long,
        releaseTimeNs: Long,
        format: Format,
        mediaFormat: MediaFormat?,
    ) {
        nextFrame = VideoFrame(presentationTimeUs, releaseTimeNs)
    }

    internal fun drawFor(
        frame: VideoFrame,
        draw: () -> Unit,
    ) {
        showsAtNanos = frame.showsAtNanos
        try {
            draw()
        } finally {
            showsAtNanos = AT_ONCE
        }
    }

    override fun onCues(cueGroup: CueGroup) {
        synchronized(waiting) {
            // A jump or another track: what was drawn before belongs nowhere.
            if (showsAtNanos == AT_ONCE) waiting.clear()
            waiting += Picture(cueGroup.cues, showsAtNanos)
            // Nobody takes them while the player has no surface.
            if (waiting.size > MOST_WAITING) waiting.removeFirst()
        }
        onWaiting?.invoke()
    }

    /** What belongs to the frame the screen shows at [nanos], or null if nothing changes. */
    internal fun takeFor(nanos: Long): List<Cue>? =
        synchronized(waiting) {
            var due: Picture? = null
            while (waiting.isNotEmpty() && waiting.first().showsAtNanos <= nanos) due = waiting.removeFirst()
            due?.cues
        }

    internal val isWaiting: Boolean get() = synchronized(waiting) { waiting.isNotEmpty() }

    private companion object {
        const val AT_ONCE = Long.MIN_VALUE
        const val MOST_WAITING = 8
    }
}

/** Draws [pictures], each in the same moment as its frame of the video. */
internal fun Modifier.styledPictures(pictures: StyledPictures): Modifier = this then StyledPicturesElement(pictures)

private data class StyledPicturesElement(
    private val pictures: StyledPictures,
) : ModifierNodeElement<StyledPicturesNode>() {
    override fun create() = StyledPicturesNode(pictures)

    override fun update(node: StyledPicturesNode) = node.follow(pictures)
}

/** Beside the state of Compose, which would reach the screen one frame later. */
@OptIn(UnstableApi::class)
private class StyledPicturesNode(
    private var pictures: StyledPictures,
) : Modifier.Node(),
    DrawModifierNode {
    private val main = Handler(Looper.getMainLooper())
    private val screen = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) ExactScreen(::show) else UsualScreen(::show)
    private val ask = Runnable { if (isAttached) screen.ask() }
    private var shown = emptyList<Cue>()

    override fun onAttach() = listen()

    override fun onDetach() {
        pictures.onWaiting = null
        main.removeCallbacks(ask)
        screen.cancel()
    }

    fun follow(pictures: StyledPictures) {
        if (pictures === this.pictures) return
        this.pictures.onWaiting = null
        this.pictures = pictures
        shown = emptyList()
        invalidateDraw()
        listen()
    }

    private fun listen() {
        pictures.onWaiting = {
            main.removeCallbacks(ask)
            main.post(ask)
        }
        ask.run()
    }

    private fun show(atNanos: Long) {
        pictures.takeFor(atNanos)?.let {
            shown = it
            invalidateDraw()
        }
        if (pictures.isWaiting) screen.ask()
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        shown.forEach(::drawCue)
    }

    /** Tells when the frame of the interface that is prepared now will be on the screen. */
    private interface Screen {
        fun ask()

        fun cancel()
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private class ExactScreen(
        private val onFrame: (Long) -> Unit,
    ) : Screen {
        private val callback = Choreographer.VsyncCallback { onFrame(it.preferredFrameTimeline.expectedPresentationTimeNanos) }

        override fun ask() {
            cancel()
            Choreographer.getInstance().postVsyncCallback(callback)
        }

        override fun cancel() = Choreographer.getInstance().removeVsyncCallback(callback)
    }

    private inner class UsualScreen(
        private val onFrame: (Long) -> Unit,
    ) : Screen {
        private val callback =
            Choreographer.FrameCallback {
                val rate = requireView().display?.refreshRate?.takeIf { rate -> rate > 0 } ?: USUAL_RATE
                onFrame(it + (FRAMES_AHEAD * NANOS_PER_SECOND / rate).toLong())
            }

        override fun ask() {
            cancel()
            Choreographer.getInstance().postFrameCallback(callback)
        }

        override fun cancel() = Choreographer.getInstance().removeFrameCallback(callback)
    }

    private companion object {
        const val USUAL_RATE = 60f
        const val NANOS_PER_SECOND = 1_000_000_000.0

        /** One to draw and one to put it together with the video. */
        const val FRAMES_AHEAD = 2
    }
}
