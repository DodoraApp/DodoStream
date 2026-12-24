package app.dodora.dodostream.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.max
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoSceneColors
import app.dodora.dodostream.core.designsystem.theme.DodoSubtitleColors
import app.dodora.dodostream.core.designsystem.theme.DodoSubtitleStyle

/**
 * The subtitles over a video. It fills the area of the picture, because size and position are measured by its height: a
 * line takes the same part of the picture on every screen, whatever font size the device has. Without [lines] it draws
 * nothing. Raised, they stand above the controls of the player.
 */
@Composable
fun DodoSubtitles(
    lines: List<String>,
    style: DodoSubtitleStyle,
    modifier: Modifier = Modifier,
    isRaised: Boolean = false,
) {
    BoxWithConstraints(modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        if (lines.isEmpty()) return@BoxWithConstraints
        val density = LocalDensity.current
        val textHeight = maxHeight * style.textHeight
        val fontSize = with(density) { textHeight.toSp() }
        val outlineWidth = with(density) { textHeight.toPx() } * OUTLINE_SHARE
        // In a tall window part of the controls, or all of them, lie below the picture.
        val belowPicture = (with(density) { LocalWindowInfo.current.containerSize.height.toDp() } - maxHeight) / 2
        val covered = playerControlsHeight() - belowPicture
        val text = lines.joinToString("\n")
        val fill =
            TextStyle(
                color = style.textColor,
                fontSize = fontSize,
                lineHeight = fontSize * LINE_HEIGHT,
                fontFamily = style.font.family,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
            )
        Box(
            Modifier
                .padding(bottom = if (isRaised) max(maxHeight * style.bottom, covered) else maxHeight * style.bottom)
                .widthIn(max = maxWidth * WIDTH_SHARE)
                .background(
                    style.backgroundColor.copy(alpha = style.backgroundOpacity),
                    RoundedCornerShape(textHeight * CORNER_SHARE),
                ).padding(horizontal = textHeight * PADDING_SHARE, vertical = textHeight * PADDING_SHARE / 3)
                // Text and outline become fainter together, or the outline would show through the letters.
                .graphicsLayer { alpha = style.textOpacity },
        ) {
            BasicText(
                text = text,
                style =
                    fill.copy(
                        color = DodoSubtitleColors.outline,
                        drawStyle = Stroke(width = outlineWidth, join = StrokeJoin.Round),
                    ),
                modifier = Modifier.clearAndSetSemantics {},
            )
            BasicText(text = text, style = fill)
        }
    }
}

/** [DodoSubtitles] over a drawn scene in the shape of a video. */
@Composable
fun DodoSubtitlePreview(
    lines: List<String>,
    style: DodoSubtitleStyle,
    modifier: Modifier = Modifier,
) {
    Box(modifier.aspectRatio(VIDEO_RATIO).clip(RoundedCornerShape(DodoDimens.borderRadii.l))) {
        Canvas(Modifier.fillMaxSize()) { drawScene() }
        DodoSubtitles(lines, style)
    }
}

private fun DrawScope.drawScene() {
    val horizon = size.height * 0.62f
    drawRect(Brush.verticalGradient(listOf(DodoSceneColors.skyTop, DodoSceneColors.skyBottom), endY = horizon))
    drawCircle(DodoSceneColors.sun, radius = size.height * 0.08f, center = Offset(size.width * 0.68f, size.height * 0.46f))
    drawHills(DodoSceneColors.hillsFar, horizon, 0.5f, 0.38f, 0.52f)
    drawHills(DodoSceneColors.hillsNear, horizon, 0.44f, 0.6f, 0.54f)
    drawRect(DodoSceneColors.water, topLeft = Offset(0f, horizon))
    // The text lies half on the bright water and half on the dark shore.
    val shore =
        Path().apply {
            moveTo(0f, size.height * 0.68f)
            cubicTo(size.width * 0.25f, size.height * 0.7f, size.width * 0.4f, size.height * 0.92f, size.width * 0.62f, size.height)
            lineTo(0f, size.height)
            close()
        }
    drawPath(shore, DodoSceneColors.shore)
}

/** A line of hills from the left to the right edge; the numbers are heights at the edge, in the middle and at the end. */
private fun DrawScope.drawHills(
    color: Color,
    horizon: Float,
    start: Float,
    middle: Float,
    end: Float,
) {
    val path =
        Path().apply {
            moveTo(0f, size.height * start)
            quadraticTo(size.width * 0.22f, size.height * (middle - 0.08f), size.width * 0.5f, size.height * middle)
            quadraticTo(size.width * 0.78f, size.height * (middle + 0.12f), size.width, size.height * end)
            lineTo(size.width, horizon)
            lineTo(0f, horizon)
            close()
        }
    drawPath(path, color)
}

private const val VIDEO_RATIO = 16f / 9f
private const val WIDTH_SHARE = 0.9f

// Shares of the text height.
private const val OUTLINE_SHARE = 0.16f
private const val CORNER_SHARE = 0.25f
private const val PADDING_SHARE = 0.5f
private const val LINE_HEIGHT = 1.3f
