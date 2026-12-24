package app.dodora.dodostream.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoTheme

/**
 * Determinate linear progress on Material 3, drawn as one connected bar (no gap between the filled part and the
 * track, no stop dot); [progress] is clamped to 0..1.
 */
@Composable
fun DodoLinearProgress(
    progress: Float,
    modifier: Modifier = Modifier,
) {
    val colors = DodoTheme.colors
    LinearProgressIndicator(
        progress = { progress.coerceIn(0f, 1f) },
        modifier = modifier,
        color = colors.primary,
        trackColor = colors.surfaceContainerHighest,
        strokeCap = StrokeCap.Butt,
        gapSize = 0.dp,
        drawStopIndicator = {},
    )
}

/** Indeterminate linear progress on Material 3: a bar travelling along a connected track. */
@Composable
fun DodoLinearProgressIndeterminate(modifier: Modifier = Modifier) {
    val colors = DodoTheme.colors
    LinearProgressIndicator(
        modifier = modifier,
        color = colors.primary,
        trackColor = colors.surfaceContainerHighest,
        strokeCap = StrokeCap.Butt,
    )
}

/**
 * Compact indeterminate spinner for inline waits; [contentDescription] announces the loading state. Use
 * [LoadingIndicator] for a screen or panel that is loading.
 */
@Composable
fun DodoCircularProgress(
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(DodoDimens.iconSizes.large),
            color = DodoTheme.colors.primary,
            trackColor = DodoTheme.colors.surfaceContainerHighest,
        )
    }
}
