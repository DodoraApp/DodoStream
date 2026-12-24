package app.dodora.dodostream.shared.feature.devgallery

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import app.dodora.dodostream.core.designsystem.theme.DodoTheme

/**
 * Flat stand-in artwork: solid shapes in the active preset's container colours. The gallery has no photographs, so
 * scrims and chrome previews are judged over this instead of a flat fill. It uses no gradients.
 */
@Composable
internal fun GalleryArtwork(modifier: Modifier = Modifier) {
    val colors = DodoTheme.colors
    Box(
        modifier
            .fillMaxSize()
            .background(colors.surfaceContainerLow)
            .drawBehind {
                drawCircle(
                    colors.primaryContainer,
                    radius = size.minDimension * LARGE_RADIUS,
                    center =
                        Offset(
                            size.width * 0.78f,
                            size.height * 0.32f,
                        ),
                )
                drawCircle(
                    colors.tertiaryContainer,
                    radius = size.minDimension * SMALL_RADIUS,
                    center =
                        Offset(
                            size.width * 0.32f,
                            size.height * 0.72f,
                        ),
                )
                drawRect(
                    colors.secondaryContainer,
                    topLeft = Offset(size.width * 0.06f, size.height * 0.1f),
                    size = Size(size.width * 0.34f, size.height * 0.24f),
                )
            },
    )
}

private const val LARGE_RADIUS = 0.55f
private const val SMALL_RADIUS = 0.3f
