package app.dodora.dodostream.core.designsystem.component

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import coil3.decode.Decoder

/** What plays the animated poster of the focused card. The platform sets [decoder]; without one nothing is loaded. */
@Stable
class AnimatedPictures {
    var decoder: Decoder.Factory? by mutableStateOf(null)
}

val LocalAnimatedPictures = staticCompositionLocalOf { AnimatedPictures() }
