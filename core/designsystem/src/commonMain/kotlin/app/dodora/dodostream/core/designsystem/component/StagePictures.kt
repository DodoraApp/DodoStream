package app.dodora.dodostream.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntSize
import app.dodora.dodostream.core.designsystem.theme.DodoMotion
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import app.dodora.dodostream.core.designsystem.theme.artworkFieldColor

/**
 * The large picture behind the hero and the stage. A title without a background gets a flat dark field in the colour of
 * its poster, and the poster itself at its own size. [target] crossfades; two pictures exist only during that fade.
 *
 * [scrims] returns the fades over the picture, given the share of a flat field; it is read while drawing. [move] places
 * the picture, [movePoster] the poster, both without layout.
 */
@Composable
internal fun StagePictures(
    target: DodoStageTitle,
    maxPixels: IntSize,
    posterSize: DpSize,
    scrims: (flat: Float) -> List<Brush>,
    move: GraphicsLayerScope.() -> Unit,
    movePoster: GraphicsLayerScope.() -> Unit,
    modifier: Modifier = Modifier,
    posterModifier: Modifier = Modifier,
    posterAlignment: Alignment = Alignment.TopStart,
) {
    val fade = rememberStageFade(target, id = DodoStageTitle::id, awaitReady = true)
    // Titles that show a colour field instead of a picture.
    val fields = remember { mutableStateMapOf<String, Unit>() }
    Box(modifier) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer(move)
                .drawWithCache {
                    val flat = fields.share(fade)
                    val brushes = scrims(flat)
                    onDrawWithContent {
                        drawContent()
                        brushes.forEach { drawRect(it) }
                    }
                },
        ) {
            StageFadeItems(fade, id = DodoStageTitle::id) { title ->
                StagePicture(
                    title = title,
                    maxPixels = maxPixels,
                    onReady = { isField ->
                        if (isField) fields[title.id] = Unit else fields.remove(title.id)
                        fade.markReady(title)
                    },
                    // The new picture arrives over the old one, which stays whole: together they never let the canvas through.
                    modifier = Modifier.graphicsLayer { if (fade.isIncoming(title)) fadeTo(fade.progress) },
                )
            }
        }
        StageFadeItems(fade, id = DodoStageTitle::id) { title ->
            if (title.id in fields) {
                Box(posterModifier.graphicsLayer { fadeTo(fade.alpha(title)) }, contentAlignment = posterAlignment) {
                    CardArt(
                        imageUrl = title.posterUrl,
                        title = title.name,
                        shape = CardShape,
                        modifier = Modifier.size(posterSize).graphicsLayer(movePoster),
                    )
                }
            }
        }
    }
}

private fun Map<String, Unit>.share(fade: StageFade<DodoStageTitle>): Float {
    val shown = if (fade.shown.id in this) 1f else 0f
    val incoming = fade.incoming ?: return shown
    val next = if (incoming.id in this) 1f else 0f
    return shown + (next - shown) * fade.progress
}

/** Sets the opacity without an extra buffer for the whole layer. */
internal fun GraphicsLayerScope.fadeTo(value: Float) {
    alpha = value
    compositingStrategy = CompositingStrategy.ModulateAlpha
}

@Composable
private fun StagePicture(
    title: DodoStageTitle,
    maxPixels: IntSize,
    onReady: (isField: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val backdrop = rememberArtwork(title.backdropUrl, maxPixels)
    val picture = backdrop.painter
    val isField = backdrop.settled && picture == null && title.isComplete
    val fieldColor = if (isField) rememberPosterColor(title.posterUrl) else FieldColor(null, settled = false)
    val settled = picture != null || fieldColor.settled
    val currentOnReady by rememberUpdatedState(onReady)
    LaunchedEffect(settled) { if (settled) currentOnReady(isField) }
    // A late picture fades in on its own, one that is there at once does not.
    val arrival = remember { Animatable(if (picture != null) 1f else 0f) }
    LaunchedEffect(picture != null) { if (picture != null) arrival.animateTo(1f, DodoMotion.medium()) }
    val canvas = DodoTheme.colors.background
    val field = fieldColor.color ?: DodoTheme.colors.surfaceContainer
    Box(modifier.fillMaxSize().background(if (isField && fieldColor.settled) field else canvas)) {
        if (picture != null) {
            Image(
                painter = picture,
                contentDescription = null,
                modifier = Modifier.fillMaxSize().graphicsLayer { fadeTo(arrival.value) },
                alignment = remember(title.pictureFocus) { PictureFocusAlignment(title.pictureFocus) },
                contentScale = ContentScale.Crop,
            )
        }
    }
}

private class FieldColor(
    val color: Color?,
    val settled: Boolean,
)

@Composable
private fun rememberPosterColor(posterUrl: String?): FieldColor {
    val poster = rememberArtwork(posterUrl, IntSize(POSTER_SAMPLE, POSTER_SAMPLE), readable = true)
    return remember(poster) { FieldColor(poster.painter?.sampleColors()?.let(::artworkFieldColor), poster.settled) }
}

private const val POSTER_SAMPLE = 48

/** Fills the parent and also the [start] before it, which belongs to the rail. */
internal fun Modifier.reachUnderRail(start: Dp): Modifier =
    layout { measurable, constraints ->
        val extra = start.roundToPx()
        val placeable = measurable.measure(Constraints.fixed(constraints.maxWidth + extra, constraints.maxHeight))
        layout(constraints.maxWidth, constraints.maxHeight) { placeable.placeRelative(-extra, 0) }
    }
