package app.dodora.dodostream.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import app.dodora.dodostream.core.designsystem.theme.DodoMotion
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import coil3.decode.DataSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** How far a picture has faded in. Read [progress] while drawing. */
@Stable
internal class PictureArrival(
    private val scope: CoroutineScope,
) {
    private val fade = Animatable(0f)
    private var isThereAtOnce by mutableStateOf(false)

    val progress: Float get() = if (isThereAtOnce) 1f else fade.value

    fun onState(state: AsyncImagePainter.State) {
        if (state !is AsyncImagePainter.State.Success) return
        // Scrolling back to a card must not look like loading it again.
        if (state.result.dataSource == DataSource.MEMORY_CACHE) {
            isThereAtOnce = true
        } else {
            scope.launch { fade.animateTo(1f, DodoMotion.medium()) }
        }
    }
}

@Composable
internal fun rememberPictureArrival(url: Any?): PictureArrival {
    val scope = rememberCoroutineScope()
    return remember(url, scope) { PictureArrival(scope) }
}

/** The picture at [url], or of the request it is, which fades in over what lies below once loaded. It fills its parent. */
@Composable
internal fun ArrivingPicture(
    url: Any,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    arrival: PictureArrival = rememberPictureArrival(url),
    alignment: Alignment = Alignment.Center,
) {
    AsyncImage(
        model = url,
        contentDescription = null,
        onState = arrival::onState,
        modifier = modifier.fillMaxSize().graphicsLayer { fadeTo(arrival.progress) },
        contentScale = contentScale,
        alignment = alignment,
    )
}
