package app.dodora.dodostream.core.designsystem.theme

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Animation durations and easing. Focus and selection animate in the draw phase or `graphicsLayer`, so nothing
 * on the low-end TV relayouts while it moves.
 */
object DodoMotion {
    const val SHORT_MILLIS = 150
    const val MEDIUM_MILLIS = 250
    const val LONG_MILLIS = 400
    val easing: Easing = FastOutSlowInEasing

    /**
     * Focus arriving on a control: quick, with a barely visible settle. Focus leaving uses [short] instead, so the eye
     * follows the arrival. A spring keeps its velocity when D-pad presses interrupt it, so fast browsing stays fluid.
     */
    fun focusIn(): SpringSpec<Float> = spring(dampingRatio = 0.72f, stiffness = 750f)

    /** One highlight travelling between neighbours (navigation focus and selection). It must not bounce past them. */
    fun glide(): SpringSpec<Float> = spring(dampingRatio = 0.86f, stiffness = 650f)

    /** The hero stepping back into the pinned stage and returning. It keeps its speed when Up follows Down at once. */
    fun stage(): SpringSpec<Float> = spring(dampingRatio = 1f, stiffness = 170f)

    /** How long focus has to stay on a card before the stage shows its title. */
    const val DWELL_MILLIS = 450L

    /** How long a title of the hero stays before the next one follows by itself. Every key and every touch starts it anew. */
    const val HERO_MILLIS = 9_000L

    /** How long the controls of the player stay while nobody uses them. */
    const val PLAYER_CONTROLS_MILLIS = 4_000L

    /** How long "Skip intro" stays over the picture without the controls. */
    const val PLAYER_SKIP_MILLIS = 10_000L

    /** How long volume or brightness stay on the picture after the finger is gone. */
    const val PLAYER_LEVEL_MILLIS = 700L

    /** How long the player says what somebody got, before it fades. */
    const val PLAYER_START_MILLIS = 5_000L

    /** One part of that rising into its place, and how much later the next one follows. */
    const val RISE_MILLIS = 500
    const val STAGGER_MILLIS = 100

    /** How long a page waits for the logo of a title. After that its name stays, also if a logo still comes. */
    const val LOGO_PATIENCE_MILLIS = 2_000L

    /** Placeholders stay invisible for this long, so what is there almost at once does not flicker. */
    const val PLACEHOLDER_DELAY_MILLIS = 150L

    /** Horizontal travel of the phone/tablet screen slide. */
    val slideDistance: Dp = 24.dp

    fun <T> short(): TweenSpec<T> = tween(SHORT_MILLIS, easing = easing)

    fun <T> medium(): TweenSpec<T> = tween(MEDIUM_MILLIS, easing = easing)

    fun <T> long(): TweenSpec<T> = tween(LONG_MILLIS, easing = easing)

    /** The part at [index] of a text that comes in piece by piece. */
    fun <T> rise(index: Int): TweenSpec<T> = tween(RISE_MILLIS, delayMillis = index * STAGGER_MILLIS, easing = easing)

    /**
     * Forward navigation: the new screen fades in (with a short slide from the end when [slide]) while the old
     * one fades out. Wide layouts fade only, because sliding full-screen layers costs frames on the TV.
     */
    fun pushTransition(
        slide: Boolean,
        slideOffsetPx: Int,
    ): ContentTransform =
        if (slide) {
            ContentTransform(
                targetContentEnter = fadeIn(medium()) + slideInHorizontally(medium()) { slideOffsetPx },
                initialContentExit = fadeOut(medium()) + slideOutHorizontally(medium()) { -slideOffsetPx },
            )
        } else {
            ContentTransform(targetContentEnter = fadeIn(medium()), initialContentExit = fadeOut(medium()))
        }

    /** Back navigation: the reverse of [pushTransition]. */
    fun popTransition(
        slide: Boolean,
        slideOffsetPx: Int,
    ): ContentTransform =
        if (slide) {
            ContentTransform(
                targetContentEnter = fadeIn(medium()) + slideInHorizontally(medium()) { -slideOffsetPx },
                initialContentExit = fadeOut(medium()) + slideOutHorizontally(medium()) { slideOffsetPx },
            )
        } else {
            ContentTransform(targetContentEnter = fadeIn(medium()), initialContentExit = fadeOut(medium()))
        }
}
