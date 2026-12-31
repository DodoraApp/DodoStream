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

    /** Calls that handed a stream over to another player app. */
    data class ExternalCall(
        val url: String,
        val title: String,
        val positionMs: Long?,
    )

    var hasExternalPlayer = true

    /** Position reported back when the external player finishes, or null for nothing returned. */
    var externalReturnedPositionMs: Long? = null

    var externalCalls: List<ExternalCall> = emptyList()
        private set

    override fun openExternalPlayer(
        url: String,
        title: String,
        positionMs: Long?,
        onResult: (Long?) -> Unit,
    ): Boolean {
        externalCalls = externalCalls + ExternalCall(url, title, positionMs)
        if (!hasExternalPlayer) return false
        onResult(externalReturnedPositionMs)
        return true
    }
}
