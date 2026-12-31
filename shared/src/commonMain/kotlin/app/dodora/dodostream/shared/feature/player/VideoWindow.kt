package app.dodora.dodostream.shared.feature.player

import app.dodora.dodostream.core.data.platform.PlatformUi
import app.dodora.dodostream.core.designsystem.component.DodoPlayerLevel
import app.dodora.dodostream.core.designsystem.component.DodoPlayerLevels

/**
 * The window during a film, or while a phone sets up the device. Two players are there for a moment when another stream is chosen, and the one that leaves must
 * not take the whole screen away from the one that comes. So each counts, and only the last one gives it back.
 */
internal class VideoWindow(
    platform: PlatformUi,
) {
    val wholeScreen =
        Hold { isWhole ->
            platform.setImmersive(isWhole)
            // What suits a film in the dark does not suit the rest of the app.
            if (!isWhole) platform.setBrightness(null)
        }
    val screenOn = Hold(platform::setKeepScreenOn)

    val levels =
        DodoPlayerLevels(
            volume = DodoPlayerLevel(platform::volume, platform::setVolume),
            brightness = DodoPlayerLevel(platform::brightness, platform::setBrightness),
        )

    class Hold(
        private val set: (Boolean) -> Unit,
    ) {
        private var holders = 0

        fun take() {
            if (holders++ == 0) set(true)
        }

        fun release() {
            if (--holders == 0) set(false)
        }
    }
}
