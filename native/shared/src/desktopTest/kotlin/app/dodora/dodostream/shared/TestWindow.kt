package app.dodora.dodostream.shared

import app.dodora.dodostream.core.data.platform.PlatformUi

/** Remembers what the app wants of the window. */
class TestWindow : PlatformUi {
    var isImmersive = false
        private set
    var staysOn = false
        private set

    override fun setImmersive(enabled: Boolean) {
        isImmersive = enabled
    }

    override fun setKeepScreenOn(enabled: Boolean) {
        staysOn = enabled
    }

    var askedForNotifications = false
        private set

    override suspend fun allowHomeNetwork() = true

    override suspend fun askForNotifications() {
        askedForNotifications = true
    }
}
