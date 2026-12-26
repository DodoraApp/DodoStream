package app.dodora.dodostream.core.designsystem.component

import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import app.dodora.dodostream.core.designsystem.theme.DodoTheme

/** Basic text on DodoStream typography tokens; feature code uses this instead of platform text primitives. */
@Composable
fun DodoText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = DodoTheme.typography.body,
    color: Color = Color.Unspecified,
    maxLines: Int = Int.MAX_VALUE,
    /** Keeps the room for so many lines, also when the text is shorter. */
    minLines: Int = 1,
    overflow: TextOverflow = TextOverflow.Ellipsis,
) {
    BasicText(
        text = text,
        modifier = modifier,
        style = if (color == Color.Unspecified) style else style.copy(color = color),
        maxLines = maxLines,
        minLines = minLines,
        overflow = overflow,
    )
}

/** For labels in places of a fixed width: a long word of some language becomes a little smaller instead of being cut off. */
@Composable
internal fun TextStyle.shrinking(): TextAutoSize =
    remember(fontSize) { TextAutoSize.StepBased(minFontSize = fontSize * SMALLEST_SHARE, maxFontSize = fontSize, stepSize = 0.5.sp) }

private const val SMALLEST_SHARE = 0.75f

/**
 * The width that [text] needs whatever its digits are. The digits of our fonts are not equally wide, so a text that counts
 * would push what stands beside it.
 */
@Composable
internal fun widthOf(
    text: String,
    style: TextStyle,
): Dp {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(measurer, density, text, style) {
        val widest = ('0'..'9').maxBy { measurer.measure(it.toString().repeat(DIGITS_TO_MEASURE), style).size.width }
        val width = measurer.measure(text.map { if (it.isDigit()) widest else it }.joinToString(""), style, maxLines = 1).size.width
        with(density) { width.toDp() }
    }
}

/** Enough to see a difference below one pixel. */
private const val DIGITS_TO_MEASURE = 10
