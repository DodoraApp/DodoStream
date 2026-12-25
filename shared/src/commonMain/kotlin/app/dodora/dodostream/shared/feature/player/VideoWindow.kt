package app.dodora.dodostream.shared.feature.player

import app.dodora.dodostream.core.data.platform.PlatformUi

/**
 * The window during a film, or while a phone sets up the device. Two players are there for a moment when another stream is chosen, and the one that leaves must
 * not take the whole screen away from the one that comes. So each counts, and only the last one gives it back.
 */
internal class VideoWindow(
    platform: PlatformUi,
) {
    val wholeScreen = Hold(platform::setImmersive)
    val screenOn = Hold(platform::setKeepScreenOn)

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
