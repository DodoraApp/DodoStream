package app.dodora.dodostream.core.designsystem.theme

import androidx.compose.ui.graphics.Brush

/**
 * The scrims of the Home hero and the pinned stage. They are stronger than [DodoScrim] under the text and end sooner,
 * so text stays readable over bright artwork while the subject on the right stays clear. All of them are fades into the
 * canvas colour, which costs a weak GPU far less than masking the artwork.
 */
object DodoStageScrim {
    /** Alpha of the canvas colour by position. Between two stops it changes evenly. */
    internal class Fade(
        private vararg val stops: Pair<Float, Float>,
    ) {
        val positions: List<Float> get() = stops.map { it.first }

        fun alphaAt(position: Float): Float {
            val next = stops.indexOfFirst { it.first >= position }
            return when (next) {
                -1 -> {
                    stops.last().second
                }

                0 -> {
                    stops.first().second
                }

                else -> {
                    val (start, from) = stops[next - 1]
                    val (end, to) = stops[next]
                    from + (to - from) * (position - start) / (end - start)
                }
            }
        }
    }

    // Full hero: under the text, and where the rows begin.
    private val heroAcross = Fade(0f to 0.9f, 0.42f to 0.75f, 0.54f to 0.6f, 0.78f to 0f)
    private val heroDown = Fade(0.6f to 0f, 0.8f to 0.7f, 1f to 1f)

    // Pinned stage: the picture ends softly at its left and lower edge.
    private val pinnedAcross = Fade(0.22f to 1f, 0.58f to 0f)
    private val pinnedDown = Fade(0.6f to 0f, 0.96f to 1f)

    private val touchDown = Fade(0.45f to 0f, 0.7f to 0.7f, 1f to 1f)
    private val narrowDown = Fade(0f to 0.55f, 0.18f to 0f, 0.42f to 0f, 0.72f to 0.7f, 1f to 1f)

    /** By this share of the way to the stage the picture has soft edges; only then do the hero's scrims leave. */
    private const val EDGES_READY = 0.35f

    /** From left to right over the TV picture on its way from the hero (0) to the pinned stage (1). [flat] is the share of a plain colour field, which needs no side scrim. */
    fun across(
        colors: DodoColors,
        progress: Float,
        flat: Float,
    ): Brush = brush(colors, stopsAcross(progress, flat), horizontal = true)

    /** From top to bottom, see [across]. */
    fun down(
        colors: DodoColors,
        progress: Float,
    ): Brush = brush(colors, stopsDown(progress), horizontal = false)

    /** Under a touch hero on a wide window. */
    fun touchDown(colors: DodoColors): Brush = brush(colors, listOf(touchDown to 1f), horizontal = false)

    /** Under a touch hero on a narrow window, with a dark start behind the status bar. */
    fun narrowDown(colors: DodoColors): Brush = brush(colors, listOf(narrowDown to 1f), horizontal = false)

    internal fun stopsAcross(
        progress: Float,
        flat: Float,
    ) = listOf(heroAcross to heroStrength(progress) * (1f - flat), pinnedAcross to pinnedStrength(progress))

    internal fun stopsDown(progress: Float) = listOf(heroDown to heroStrength(progress), pinnedDown to pinnedStrength(progress))

    /** What several fades on top of each other hide at [position]. */
    internal fun alphaAt(
        fades: List<Pair<Fade, Float>>,
        position: Float,
    ): Float = 1f - fades.fold(1f) { visible, (fade, strength) -> visible * (1f - fade.alphaAt(position) * strength) }

    private fun pinnedStrength(progress: Float) = (progress / EDGES_READY).coerceIn(0f, 1f)

    private fun heroStrength(progress: Float) = (1f - (progress - EDGES_READY) / (1f - EDGES_READY)).coerceIn(0f, 1f)

    private fun brush(
        colors: DodoColors,
        fades: List<Pair<Fade, Float>>,
        horizontal: Boolean,
    ): Brush {
        val positions = (fades.flatMap { it.first.positions } + listOf(0f, 1f)).distinct().sorted()
        val stops = positions.map { it to colors.background.copy(alpha = alphaAt(fades, it)) }.toTypedArray()
        return if (horizontal) Brush.horizontalGradient(*stops) else Brush.verticalGradient(*stops)
    }
}
