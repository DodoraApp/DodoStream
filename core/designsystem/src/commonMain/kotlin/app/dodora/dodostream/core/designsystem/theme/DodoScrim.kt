package app.dodora.dodostream.core.designsystem.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/**
 * Scrims over artwork, derived from the active preset background. They exist only to keep text legible over real
 * artwork (hero, details, panels); the design language has no decorative gradients, glow, glass or shadows.
 */
object DodoScrim {
    const val MIDDLE_STOP = 0.55f
    const val MIDDLE_ALPHA = 0.6f
    const val HORIZONTAL_STRONG_ALPHA = 0.85f
    const val HORIZONTAL_MIDDLE_ALPHA = 0.35f

    fun verticalTopColor(colors: DodoColors): Color = colors.background.copy(alpha = 0f)

    fun verticalMiddleColor(colors: DodoColors): Color = colors.background.copy(alpha = MIDDLE_ALPHA)

    fun verticalBottomColor(colors: DodoColors): Color = colors.background

    fun vertical(colors: DodoColors): Brush =
        Brush.verticalGradient(
            0f to verticalTopColor(colors),
            MIDDLE_STOP to verticalMiddleColor(colors),
            1f to verticalBottomColor(colors),
        )

    fun horizontalStartColor(colors: DodoColors): Color = colors.background.copy(alpha = HORIZONTAL_STRONG_ALPHA)

    fun horizontalMiddleColor(colors: DodoColors): Color = colors.background.copy(alpha = HORIZONTAL_MIDDLE_ALPHA)

    fun horizontalEndColor(colors: DodoColors): Color = colors.background.copy(alpha = 0f)

    fun horizontal(colors: DodoColors): Brush =
        Brush.horizontalGradient(
            0f to horizontalStartColor(colors),
            MIDDLE_STOP to horizontalMiddleColor(colors),
            1f to horizontalEndColor(colors),
        )
}
