package app.dodora.dodostream.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import app.dodora.dodostream.core.designsystem.theme.DodoMotion
import app.dodora.dodostream.core.designsystem.theme.DodoScrim
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.request.crossfade

/** How a [BackdropScaffold] fades its artwork into the canvas so text never sits on raw artwork. */
enum class BackdropScrim {
    None,

    /** Artwork hands off to the canvas at the bottom. */
    Vertical,

    /** Artwork hands off at the bottom and fades out from the start edge, for a left-aligned info column. */
    Both,
}

/**
 * Full-bleed artwork behind content, with scrims that keep text over it legible. [backdrop] is the artwork (usually
 * a [BackdropImage]); the scrims are the only gradients in the design language and exist only over artwork.
 */
@Composable
fun BackdropScaffold(
    backdrop: @Composable BoxScope.() -> Unit,
    modifier: Modifier = Modifier,
    scrim: BackdropScrim = BackdropScrim.Both,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = DodoTheme.colors
    val vertical = remember(colors) { DodoScrim.vertical(colors) }
    val horizontal = remember(colors) { DodoScrim.horizontal(colors) }
    Box(modifier.fillMaxSize()) {
        backdrop()
        if (scrim == BackdropScrim.Both) Box(Modifier.fillMaxSize().background(horizontal))
        if (scrim != BackdropScrim.None) Box(Modifier.fillMaxSize().background(vertical))
        content()
    }
}

/**
 * Backdrop artwork from [imageUrl], or a flat tonal surface while there is none. It crossfades from one
 * title to the next; the picture of a card only fades in over its tile.
 */
@Composable
fun BackdropImage(
    imageUrl: String?,
    modifier: Modifier = Modifier,
) {
    if (imageUrl.isNullOrBlank()) {
        Box(modifier.fillMaxSize().background(DodoTheme.colors.surfaceContainer))
    } else {
        val request =
            ImageRequest
                .Builder(LocalPlatformContext.current)
                .data(imageUrl)
                .crossfade(DodoMotion.SHORT_MILLIS)
                .build()
        AsyncImage(model = request, contentDescription = null, modifier = modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
}
