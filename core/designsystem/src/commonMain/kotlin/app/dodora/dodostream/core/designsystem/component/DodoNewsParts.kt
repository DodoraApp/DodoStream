package app.dodora.dodostream.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoMotion
import app.dodora.dodostream.core.designsystem.theme.DodoTheme

/** Lets the parts of a page appear one after the other, once. What scrolls in later is simply there. */
@Stable
class DodoArrival internal constructor() {
    internal val steps = Animatable(0f)

    /** How far the part in place [step] has arrived, from 0 to 1. */
    internal fun of(step: Int): Float = DodoMotion.easing.transform(((steps.value - step) / STEPS_PER_PART).coerceIn(0f, 1f))
}

@Composable
fun rememberDodoArrival(): DodoArrival {
    val arrival = remember { DodoArrival() }
    LaunchedEffect(arrival) { arrival.steps.animateTo(ALL_STEPS, tween(ARRIVAL_MILLIS, easing = LinearEasing)) }
    return arrival
}

/** Fades in and rises into its place. Only drawn, never laid out anew. */
private fun Modifier.arriving(
    arrival: DodoArrival,
    step: Int,
): Modifier =
    graphicsLayer {
        val there = arrival.of(step)
        alpha = there
        translationY = (1f - there) * DodoDimens.spacing.l.toPx()
    }

/** The newest version, large, with the logo on a shape of its own. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun DodoNewsHero(
    title: String,
    arrival: DodoArrival,
    modifier: Modifier = Modifier,
) {
    val colors = DodoTheme.colors
    val spacing = DodoDimens.spacing
    Row(
        modifier
            .fillMaxWidth()
            .arriving(arrival, 0)
            .background(
                Brush.linearGradient(listOf(colors.primaryContainer, colors.tertiaryContainer)),
                RoundedCornerShape(DodoDimens.borderRadii.xl),
            ).padding(horizontal = spacing.l, vertical = spacing.m),
        horizontalArrangement = Arrangement.spacedBy(spacing.l),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DodoText(
            title,
            style = DodoTheme.typography.headline,
            color = colors.onPrimaryContainer,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        Box(
            Modifier
                .size(DodoDimens.components.newsLogoDisc)
                .graphicsLayer {
                    val there = arrival.of(1)
                    scaleX = there
                    scaleY = there
                    rotationZ = (1f - there) * LOGO_TURN
                }.background(colors.background, MaterialShapes.Cookie9Sided.toShape()),
            contentAlignment = Alignment.Center,
        ) {
            DodoLogo(Modifier.size(DodoDimens.components.aboutLogo))
        }
    }
}

/** Colors that take turns, so that neighbours differ. */
@Composable
private fun newsTone(index: Int): Pair<Color, Color> {
    val colors = DodoTheme.colors
    return when (index % TONES) {
        0 -> colors.primaryContainer to colors.onPrimaryContainer
        1 -> colors.tertiaryContainer to colors.onTertiaryContainer
        else -> colors.secondaryContainer to colors.onSecondaryContainer
    }
}

/**
 * One thing that is new. [index] is its place on the page: it picks the color and when the tile arrives. [upright]
 * puts the icon above the text, for tiles beside each other.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun DodoNewsTile(
    icon: ImageVector,
    title: String,
    text: String,
    index: Int,
    upright: Boolean,
    arrival: DodoArrival,
    modifier: Modifier = Modifier,
) {
    val colors = DodoTheme.colors
    val spacing = DodoDimens.spacing
    val (container, content) = newsTone(index)
    val disc: @Composable () -> Unit = {
        Box(
            Modifier.size(DodoDimens.components.newsIconDisc).background(container, MaterialShapes.Cookie9Sided.toShape()),
            contentAlignment = Alignment.Center,
        ) {
            DodoIcon(icon, contentDescription = null, tint = content)
        }
    }
    val words: @Composable (Modifier) -> Unit = { wordsModifier ->
        Column(wordsModifier, verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
            DodoText(title, style = DodoTheme.typography.subtitle)
            DodoText(text, style = DodoTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
    }
    val tile =
        modifier
            .arriving(arrival, index + 1)
            .background(colors.surfaceContainer, RoundedCornerShape(DodoDimens.borderRadii.l))
            .padding(spacing.m)
    if (upright) {
        Column(tile, verticalArrangement = Arrangement.spacedBy(spacing.m)) {
            disc()
            words(Modifier)
        }
    } else {
        Row(tile, horizontalArrangement = Arrangement.spacedBy(spacing.m)) {
            disc()
            words(Modifier.weight(1f))
        }
    }
}

private const val TONES = 3

/** Parts that move at the same time. */
private const val STEPS_PER_PART = 4f

/** Enough for all parts in the first window. */
private const val ALL_STEPS = 16f
private const val ARRIVAL_MILLIS = 1_200

/** Degrees the logo turns while it arrives. */
private const val LOGO_TURN = -120f
