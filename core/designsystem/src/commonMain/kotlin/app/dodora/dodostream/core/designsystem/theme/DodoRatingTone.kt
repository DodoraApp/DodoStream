package app.dodora.dodostream.core.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/** The brand color of a service that rates titles, which stays the same in every theme, for its dot. */
@Immutable
enum class DodoRatingTone(
    val color: Color,
) {
    Imdb(Color(0xFFF5C518)),
    RottenTomatoes(Color(0xFFFA320A)),

    /** The color of its logo. */
    Trakt(Color(0xFF6438D0)),

    /** For sources without a color of their own here. */
    Neutral(Color(0xFF9E9E9E)),
}
