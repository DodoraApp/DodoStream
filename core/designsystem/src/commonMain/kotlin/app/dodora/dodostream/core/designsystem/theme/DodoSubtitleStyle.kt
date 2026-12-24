package app.dodora.dodostream.core.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily

/** The fonts of subtitles. They come from the system, because films are in scripts the fonts of the app do not have. */
@Immutable
enum class DodoSubtitleFont(
    internal val family: FontFamily,
) {
    Standard(FontFamily.SansSerif),
    Serif(FontFamily.Serif),
    Typewriter(FontFamily.Monospace),
}

/** The colors of subtitles. They lie on a film, so they are the same in every theme. */
object DodoSubtitleColors {
    val white = Color(0xFFFFFFFF)
    val cream = Color(0xFFFFF4D6)
    val yellow = Color(0xFFFFE24A)
    val cyan = Color(0xFF7DE8FF)

    val black = Color(0xFF000000)
    val gray = Color(0xFF3A3A3A)
    val blue = Color(0xFF10245C)

    internal val outline = black
}

/** How subtitles look. [textHeight] and [bottom] are shares of the height of the video, opacities go from 0 to 1. */
@Immutable
data class DodoSubtitleStyle(
    val textHeight: Float,
    val bottom: Float,
    val font: DodoSubtitleFont = DodoSubtitleFont.Standard,
    val textColor: Color = DodoSubtitleColors.white,
    val textOpacity: Float = 1f,
    val backgroundColor: Color = DodoSubtitleColors.black,
    val backgroundOpacity: Float = 0f,
)

/** The scene behind the preview of subtitles: bright and dark parts, because both have to work. */
internal object DodoSceneColors {
    val skyTop = Color(0xFF2B4A73)
    val skyBottom = Color(0xFFF2C79A)
    val sun = Color(0xFFFFF1D0)
    val hillsFar = Color(0xFF7C7F8F)
    val hillsNear = Color(0xFF3C5148)
    val water = Color(0xFFB9C4C9)
    val shore = Color(0xFF1D2B26)
}
