package app.dodora.dodostream.core.designsystem.component

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoMotion
import app.dodora.dodostream.core.designsystem.theme.DodoTheme

/**
 * The DodoStream mark with a slow pulse, for loading states. The pulse only changes `graphicsLayer` alpha and
 * scale, so it never relayouts. [contentDescription] announces the loading state.
 */
@Composable
fun LoadingIndicator(
    contentDescription: String,
    modifier: Modifier = Modifier,
    size: Dp = DodoDimens.iconSizes.xLarge,
) {
    val transition = rememberInfiniteTransition(label = "loadingIndicator")
    val pulse =
        transition.animateFloat(
            initialValue = LOADING_MIN,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(DodoMotion.LONG_MILLIS * 2, easing = DodoMotion.easing), RepeatMode.Reverse),
            label = "loadingPulse",
        )
    DodoLogo(
        modifier =
            modifier.size(size).graphicsLayer {
                alpha = pulse.value
                scaleX = LOADING_SCALE_BASE + (1f - LOADING_SCALE_BASE) * pulse.value
                scaleY = scaleX
            },
        contentDescription = contentDescription,
    )
}

private const val LOADING_MIN = 0.55f
private const val LOADING_SCALE_BASE = 0.9f

private object FullAlpha : State<Float> {
    override val value: Float = 1f
}

internal val LocalDodoSkeletonPulse = staticCompositionLocalOf<State<Float>> { FullAlpha }

/**
 * Provides one shared skeleton pulse for everything below it, so a screen of skeleton cards runs a single
 * animation. Skeletons read the pulse in the draw phase, so it never recomposes them.
 */
@Composable
fun ProvideSkeletonPulse(content: @Composable () -> Unit) {
    val transition = rememberInfiniteTransition(label = "skeletonPulse")
    val pulse =
        transition.animateFloat(
            initialValue = SKELETON_MIN,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(DodoMotion.LONG_MILLIS * 2, easing = DodoMotion.easing), RepeatMode.Reverse),
            label = "skeletonAlpha",
        )
    CompositionLocalProvider(LocalDodoSkeletonPulse provides pulse, content = content)
}

private const val SKELETON_MIN = 0.35f

/** A placeholder block that holds the exact bounds of the content it stands in for and pulses with its siblings. */
@Composable
fun DodoSkeleton(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(DodoDimens.borderRadii.m),
) {
    val pulse = LocalDodoSkeletonPulse.current
    val color = DodoTheme.colors.surfaceContainerHighest
    Box(
        modifier.drawBehind {
            drawOutline(shape.createOutline(size, layoutDirection, this), color, alpha = pulse.value)
        },
    )
}
