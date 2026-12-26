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

    var hasBrowser = true

    override fun hasBrowser() = hasBrowser

    var allowsHomeNetwork = true

    override suspend fun allowHomeNetwork() = allowsHomeNetwork

    override suspend fun askForNotifications() {
        askedForNotifications = true
    }

    /** What was handed over to another app. */
    var shared: String? = null
        private set

    override fun shareText(
        text: String,
        label: String,
    ) {
        shared = text
    }
}
