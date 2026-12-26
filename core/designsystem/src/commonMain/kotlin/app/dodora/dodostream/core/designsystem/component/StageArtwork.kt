package app.dodora.dodostream.core.designsystem.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import coil3.PlatformContext
import coil3.compose.AsyncImagePainter
import coil3.compose.LocalPlatformContext
import coil3.compose.rememberAsyncImagePainter
import coil3.request.ImageRequest
import kotlin.math.roundToInt

/** A picture on its way: [painter] once it is there, and [settled] when nothing more will come. */
internal class Artwork(
    val painter: Painter?,
    val settled: Boolean,
)

/**
 * Loads [url] at no more than [maxSize] pixels. [readable] keeps the pixels in normal memory, so [sampleColors] can
 * look at them.
 */
@Composable
internal fun rememberArtwork(
    url: String?,
    maxSize: IntSize,
    readable: Boolean = false,
): Artwork {
    if (url.isNullOrBlank()) return remember { Artwork(painter = null, settled = true) }
    val context = LocalPlatformContext.current
    val request =
        remember(context, url, maxSize, readable) {
            artworkRequest(ImageRequest.Builder(context), url, maxSize).let { if (readable) it.keepPixelsReadable() else it }.build()
        }
    val state by rememberAsyncImagePainter(request).state.collectAsState()
    return remember(state) {
        Artwork(
            painter = (state as? AsyncImagePainter.State.Success)?.painter,
            settled = state is AsyncImagePainter.State.Success || state is AsyncImagePainter.State.Error,
        )
    }
}

/** The size in which a logo is loaded; a preloaded one is found again only under the same size. */
@Composable
internal fun DpSize.toPixels(): IntSize = with(LocalDensity.current) { IntSize(width.roundToPx(), height.roundToPx()) }

/** The same request as [rememberArtwork] makes for a logo. */
internal fun logoRequest(
    context: PlatformContext,
    url: String,
    maxSize: IntSize,
): ImageRequest = artworkRequest(ImageRequest.Builder(context), url, maxSize).keepPixelsReadable().build()

internal fun artworkRequest(
    builder: ImageRequest.Builder,
    url: String,
    maxSize: IntSize,
): ImageRequest.Builder = builder.data(url).size(maxSize.width, maxSize.height)

/** Android may keep pictures in graphics memory only, where their pixels cannot be read. */
internal expect fun ImageRequest.Builder.keepPixelsReadable(): ImageRequest.Builder

/** A coarse grid of the colours in this picture. */
internal fun Painter.sampleColors(): List<Color> {
    val bitmap = ImageBitmap(SAMPLE_SIZE, SAMPLE_SIZE)
    val size = Size(SAMPLE_SIZE.toFloat(), SAMPLE_SIZE.toFloat())
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(bitmap), size) { draw(size) }
    val pixels = bitmap.toPixelMap()
    return List(SAMPLE_SIZE * SAMPLE_SIZE) { pixels[it % SAMPLE_SIZE, it / SAMPLE_SIZE] }
}

private const val SAMPLE_SIZE = 24

/** Keeps the point at [focus] (0 is the left edge of the picture) in the middle, as far as the picture goes. */
internal class PictureFocusAlignment(
    private val focus: Float,
) : Alignment {
    override fun align(
        size: IntSize,
        space: IntSize,
        layoutDirection: LayoutDirection,
    ): IntOffset {
        val hidden = (space.width - size.width).coerceAtMost(0)
        val x = (space.width / 2f - focus * size.width).roundToInt().coerceIn(hidden, 0)
        return IntOffset(x, (space.height - size.height) / 2)
    }
}
