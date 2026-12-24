package app.dodora.dodostream.core.designsystem.focus

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.boundingRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.currentValueOf
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoMotion
import app.dodora.dodostream.core.designsystem.theme.LocalDodoColors
import kotlinx.coroutines.launch

/**
 * The focus language of cards and controls: a ring in `onSurface`, which contrasts with every surface and every filled
 * control (an emerald ring would vanish on an emerald button). Selected state is always a fill or a check, never a
 * ring. Focus arrives on a spring and leaves on a short fade; a press gives way under the finger or the OK button.
 * Everything animates in the draw phase, so focus never recomposes or relayouts.
 *
 * - [outline]: for controls that float on a surface (cards, buttons, chips). The control grows by
 *   [DodoDimens.Focus.controlGrowth] and the ring sits outside it with a small gap. Leave room around the control.
 * - [inset]: for full-width rows (list, setting and menu rows) that butt against their container. The ring is drawn
 *   inside the bounds over a faint fill, and the row does not grow.
 * - [pressOnly]: for navigation items, whose focus is the travelling highlight of the chrome.
 *
 * Custom foundation controls pass one of these as their indication and get a pressed overlay for touch. Stock Material
 * 3 controls keep their own press feedback and use [Modifier.dodoFocusRing].
 */
object DodoFocusIndication {
    private val defaultShape = RoundedCornerShape(DodoDimens.borderRadii.l)

    /** [grows] is off for controls that scale themselves, such as media cards. */
    fun outline(
        shape: Shape = defaultShape,
        showPressed: Boolean = true,
        grows: Boolean = true,
    ): IndicationNodeFactory = FocusIndication(RingPlacement.Outside, shape, showPressed, grows)

    fun inset(
        shape: Shape = defaultShape,
        showPressed: Boolean = true,
    ): IndicationNodeFactory = FocusIndication(RingPlacement.Inside, shape, showPressed, grows = false)

    fun pressOnly(shape: Shape = defaultShape): IndicationNodeFactory =
        FocusIndication(RingPlacement.None, shape, showPressed = true, grows = false)
}

/**
 * Adds the Dodo focus ring to a stock Material 3 control that shares [interactionSource] with it. The control keeps
 * its own press feedback; only the ring is added, outside the bounds, or inside them when [inside] is set.
 */
fun Modifier.dodoFocusRing(
    interactionSource: MutableInteractionSource,
    shape: Shape,
    inside: Boolean = false,
): Modifier =
    indication(
        interactionSource,
        if (inside) DodoFocusIndication.inset(shape, showPressed = false) else DodoFocusIndication.outline(shape, showPressed = false),
    )

private enum class RingPlacement { Outside, Inside, None }

private data class FocusIndication(
    val placement: RingPlacement,
    val shape: Shape,
    val showPressed: Boolean,
    val grows: Boolean,
) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = FocusIndicationNode(interactionSource, this)
}

private class FocusIndicationNode(
    private val interactionSource: InteractionSource,
    private val spec: FocusIndication,
) : Modifier.Node(),
    DrawModifierNode,
    CompositionLocalConsumerModifierNode {
    private val focusProgress = Animatable(0f)
    private val pressProgress = Animatable(0f)

    override fun onAttach() {
        coroutineScope.launch {
            var focusCount = 0
            var pressCount = 0
            interactionSource.interactions.collect { interaction ->
                val wasFocused = focusCount > 0
                val wasPressed = pressCount > 0
                when (interaction) {
                    is FocusInteraction.Focus -> focusCount++
                    is FocusInteraction.Unfocus -> focusCount--
                    is PressInteraction.Press -> pressCount++
                    is PressInteraction.Release, is PressInteraction.Cancel -> pressCount--
                    else -> return@collect
                }
                val focused = focusCount > 0
                val pressed = pressCount > 0
                if (focused != wasFocused) launch { focusProgress.animateFocusTo(focused) }
                if (pressed != wasPressed) launch { pressProgress.animateFocusTo(pressed) }
            }
        }
    }

    override fun ContentDrawScope.draw() {
        // The springs overshoot a little; lengths follow them, opacities stay within 0..1.
        val focus = focusProgress.value
        val press = pressProgress.value
        if (focus == 0f && press == 0f) {
            drawContent()
            return
        }
        val dimens = DodoDimens.focus
        val color = currentValueOf(LocalDodoColors).onSurface
        val growth = if (spec.grows) dimens.controlGrowth.toPx() * focus else 0f
        val depth = if (spec.placement == RingPlacement.Inside) 0f else dimens.pressDepth.toPx() * press
        scale(1f + 2 * (growth - depth) / size.maxDimension.coerceAtLeast(1f)) {
            this@draw.drawContent()
            val fill =
                (if (spec.showPressed) dimens.PRESSED_OVERLAY_ALPHA * press.coerceIn(0f, 1f) else 0f) +
                    (if (spec.placement == RingPlacement.Inside) dimens.ROW_FILL_ALPHA * focus.coerceIn(0f, 1f) else 0f)
            if (fill > 0f) drawOutline(spec.shape.createOutline(size, layoutDirection, this), color, alpha = fill)
            if (spec.placement != RingPlacement.None && focus > 0f) drawRing(color, focus)
        }
    }

    /**
     * The stroke is centred on the control's outline grown (or, inside, shrunk) so that the whole stroke clears the
     * bounds. The corner radii change by the same amount, which keeps the ring parallel to the control in the corners.
     */
    private fun DrawScope.drawRing(
        color: Color,
        focus: Float,
    ) {
        val width = DodoDimens.focus.borderWidth.toPx()
        val offset =
            if (spec.placement == RingPlacement.Outside) DodoDimens.focus.ringGap.toPx() * focus + width / 2 else -width / 2
        val outline = spec.shape.createOutline(size, layoutDirection, this)
        drawOutline(outline.grownBy(offset), color, alpha = focus.coerceIn(0f, 1f), style = Stroke(width))
    }
}

/** This outline moved outwards by [offset] on every side, or inwards when it is negative. Square corners stay square. */
internal fun Outline.grownBy(offset: Float): Outline {
    fun CornerRadius.grown() =
        if (x == 0f && y == 0f) this else CornerRadius((x + offset).coerceAtLeast(0f), (y + offset).coerceAtLeast(0f))
    return when (this) {
        is Outline.Rectangle -> {
            Outline.Rectangle(rect.inflate(offset))
        }

        is Outline.Rounded -> {
            Outline.Rounded(
                RoundRect(
                    rect = roundRect.boundingRect.inflate(offset),
                    topLeft = roundRect.topLeftCornerRadius.grown(),
                    topRight = roundRect.topRightCornerRadius.grown(),
                    bottomRight = roundRect.bottomRightCornerRadius.grown(),
                    bottomLeft = roundRect.bottomLeftCornerRadius.grown(),
                ),
            )
        }

        is Outline.Generic -> {
            this
        }
    }
}

/** Springs in and fades out; see [DodoMotion.focusIn]. */
private suspend fun Animatable<Float, AnimationVector1D>.animateFocusTo(active: Boolean) {
    animateTo(if (active) 1f else 0f, if (active) DodoMotion.focusIn() else DodoMotion.short())
}
