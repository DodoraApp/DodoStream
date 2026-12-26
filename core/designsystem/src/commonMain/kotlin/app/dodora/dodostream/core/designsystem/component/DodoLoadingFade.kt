package app.dodora.dodostream.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.IntSize
import app.dodora.dodostream.core.designsystem.theme.DodoMotion
import kotlinx.coroutines.delay

/**
 * Shows [placeholder] while [isLoading] and lets it melt into [content] when that arrives. Content that is there from the
 * start does not fade. The content has its place at once: the placeholder on its way out takes no room any more.
 *
 * With [waits] the placeholder holds its room but stays invisible for a moment, so a fast answer does not flash it.
 */
@Composable
fun DodoLoadingFade(
    isLoading: Boolean,
    placeholder: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    contentAlignment: Alignment = Alignment.TopStart,
    waits: Boolean = true,
    content: @Composable () -> Unit,
) {
    val arrival = remember { Animatable(if (isLoading) 0f else 1f) }
    LaunchedEffect(isLoading) { if (isLoading) arrival.snapTo(0f) else arrival.animateTo(1f, DodoMotion.medium()) }
    val isArriving by remember { derivedStateOf { arrival.value < 1f } }
    Box(modifier, contentAlignment) {
        if (isLoading || isArriving) {
            Placeholder(isLeaving = !isLoading, arrival = { arrival.value }, contentAlignment, waits, placeholder)
        }
        if (!isLoading) Box(Modifier.graphicsLayer { fadeTo(arrival.value) }) { content() }
    }
}

@Composable
private fun Placeholder(
    isLeaving: Boolean,
    arrival: () -> Float,
    alignment: Alignment,
    waits: Boolean,
    content: @Composable () -> Unit,
) {
    val presence = remember { Animatable(if (waits) 0f else 1f) }
    LaunchedEffect(isLeaving) {
        if (isLeaving || !waits) return@LaunchedEffect
        delay(DodoMotion.PLACEHOLDER_DELAY_MILLIS)
        presence.animateTo(1f, DodoMotion.medium())
    }
    Box(
        Modifier
            .then(if (isLeaving) Modifier.withoutRoom(alignment).clearAndSetSemantics {} else Modifier)
            .graphicsLayer { alpha = if (isLeaving) presence.value * (1f - arrival()) else presence.value },
    ) { ProvideSkeletonPulse(content) }
}

/** Stays as large as it is and where [alignment] had put it, but the parent counts it as nothing. */
private fun Modifier.withoutRoom(alignment: Alignment): Modifier =
    layout { measurable, constraints ->
        val placeable = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
        val place = alignment.align(IntSize(placeable.width, placeable.height), IntSize.Zero, layoutDirection)
        layout(0, 0) { placeable.place(place) }
    }
