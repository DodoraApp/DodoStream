package app.dodora.dodostream.core.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/** The brand color of a service that rates titles, which stays the same in every theme, and the [edge] of its dot. */
@Immutable
enum class DodoRatingTone(
    val color: Color,
    val edge: Color = color,
) {
    Imdb(Color(0xFFF5C518)),
    RottenTomatoes(Color(0xFFFA320A)),

    /** Black, which needs an edge on the dark page. */
    Metacritic(Color.Black, edge = Color.White),

    /** The green of its logo. Its dark blue would vanish on the page. */
    Letterboxd(Color(0xFF00E054)),

    /** The color of its logo. */
    Trakt(Color(0xFF6438D0)),
}
