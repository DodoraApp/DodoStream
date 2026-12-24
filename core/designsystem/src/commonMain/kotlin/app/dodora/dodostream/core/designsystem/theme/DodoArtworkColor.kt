package app.dodora.dodostream.core.designsystem.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import kotlin.math.max
import kotlin.math.min

/**
 * A flat dark field in the main hue of some artwork, for a title that has a poster but no background. White text on it
 * is always readable. Grey artwork and too few pixels give null; the caller then uses a tonal surface.
 */
internal fun artworkFieldColor(pixels: List<Color>): Color? {
    val weights = FloatArray(HUE_BINS)
    val hues = FloatArray(HUE_BINS)
    pixels.filter { it.alpha > OPAQUE }.forEach { pixel ->
        val high = max(pixel.red, max(pixel.green, pixel.blue))
        val chroma = high - min(pixel.red, min(pixel.green, pixel.blue))
        if (chroma < MIN_CHROMA) return@forEach
        val hue = pixel.hue(high, chroma)
        val bin = (hue / FULL_CIRCLE * HUE_BINS).toInt().coerceIn(0, HUE_BINS - 1)
        // Squared, so that a strong accent counts for more than a large pale area.
        weights[bin] += chroma * chroma
        hues[bin] += hue * chroma * chroma
    }
    val main = weights.indices.maxBy { weights[it] }
    if (weights[main] == 0f) return null
    val hue = (hues[main] / weights[main]).coerceIn(0f, FULL_CIRCLE)
    var lightness = FIELD_LIGHTNESS
    var field = Color.hsl(hue, FIELD_SATURATION, lightness)
    // Yellow and green look brighter than red and blue at the same lightness.
    while (field.luminance() > FIELD_LUMINANCE) {
        lightness -= LIGHTNESS_STEP
        field = Color.hsl(hue, FIELD_SATURATION, lightness)
    }
    return field
}

/** Whether a title logo would vanish on the dark canvas. */
internal fun isTooDarkOnCanvas(pixels: List<Color>): Boolean {
    val ink = pixels.filter { it.alpha > OPAQUE }
    return ink.isNotEmpty() && ink.map { it.luminance() }.average() < READABLE_LUMINANCE
}

private fun Color.hue(
    high: Float,
    chroma: Float,
): Float {
    val sector =
        when (high) {
            red -> ((green - blue) / chroma).mod(6f)
            green -> (blue - red) / chroma + 2f
            else -> (red - green) / chroma + 4f
        }
    return sector * FULL_CIRCLE / 6f
}

private const val HUE_BINS = 12
private const val FULL_CIRCLE = 360f
private const val OPAQUE = 0.5f
private const val MIN_CHROMA = 0.12f
private const val FIELD_SATURATION = 0.53f
private const val FIELD_LIGHTNESS = 0.31f
private const val LIGHTNESS_STEP = 0.01f
private const val FIELD_LUMINANCE = 0.07f
private const val READABLE_LUMINANCE = 0.12f
