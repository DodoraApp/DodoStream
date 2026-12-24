package app.dodora.dodostream

import androidx.annotation.OptIn
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.media3.common.text.Cue
import androidx.media3.common.util.UnstableApi
import kotlin.math.roundToInt

/** Draws one subtitle that is a picture, at its place in the video. Its numbers are shares of the picture area. */
@OptIn(UnstableApi::class)
internal fun DrawScope.drawCue(cue: Cue) {
    val picture = cue.bitmap ?: return
    if (cue.size == Cue.DIMEN_UNSET || cue.position == Cue.DIMEN_UNSET || picture.width == 0) return
    val width = size.width * cue.size
    val height =
        if (cue.bitmapHeight == Cue.DIMEN_UNSET) width * picture.height / picture.width else size.height * cue.bitmapHeight
    val left = size.width * cue.position - width * cue.positionAnchor.share
    val line = if (cue.line == Cue.DIMEN_UNSET) 1f else cue.line
    val top = size.height * line - height * if (cue.line == Cue.DIMEN_UNSET) 1f else cue.lineAnchor.share
    drawImage(
        image = picture.asImageBitmap(),
        dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
        dstSize = IntSize(width.roundToInt(), height.roundToInt()),
    )
}

/** How much of the picture lies before its anchor. */
private val Int.share: Float
    get() =
        when (this) {
            Cue.ANCHOR_TYPE_MIDDLE -> 0.5f
            Cue.ANCHOR_TYPE_END -> 1f
            else -> 0f
        }
