package app.dodora.dodostream.shared

import app.dodora.dodostream.core.data.platform.ExternalPlayerResult
import app.dodora.dodostream.core.data.platform.PlatformUi
import app.dodora.dodostream.core.data.platform.SmallVideo
import app.dodora.dodostream.core.data.platform.SmallWindow
import kotlinx.coroutines.flow.MutableStateFlow

/** Remembers what the app wants of the window. */
class TestWindow : PlatformUi {
    override val smallWindow = TestSmallWindow()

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

    /** Null as on a device with a fixed volume. */
    var volume: Float? = 0.5f

    /** Null while the system decides. */
    var brightness: Float? = null
        private set

    override fun volume() = volume

    override fun setVolume(level: Float) {
        volume = level
    }

    override fun brightness() = brightness ?: 0.5f

    override fun setBrightness(level: Float?) {
        brightness = level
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
        val pendingKey: String,
    )

    var hasExternalPlayer = true

    /** Result reported back when the external player finishes. */
    var externalResult: ExternalPlayerResult = ExternalPlayerResult.None

    private var externalListener: ((String, ExternalPlayerResult) -> Unit)? = null

    var externalCalls: List<ExternalCall> = emptyList()
        private set

    override fun setExternalPlayerResultListener(listener: (pendingKey: String, result: ExternalPlayerResult) -> Unit) {
        externalListener = listener
    }

    override fun openExternalPlayer(
        url: String,
        title: String,
        positionMs: Long?,
        pendingKey: String,
    ): Boolean {
        externalCalls = externalCalls + ExternalCall(url, title, positionMs, pendingKey)
        if (!hasExternalPlayer) return false
        externalListener?.invoke(pendingKey, externalResult)
        return true
    }
}

/** Without picture-in-picture unless a test says so. */
class TestSmallWindow : SmallWindow {
    override val isActive = MutableStateFlow(false)

    var available = false

    override fun isAvailable() = available

    var offered: SmallVideo? = null
        private set

    override fun offer(video: SmallVideo) {
        offered = video
    }

    override fun withdraw(owner: Any) {
        if (offered?.owner === owner) offered = null
    }

    override fun enter() {
        isActive.value = true
    }

    /** How often the app closed the small window while it was in it. */
    var closed = 0
        private set

    /** Android takes a moment to close it. */
    var closesAtOnce = true

    override fun close() {
        if (!isActive.value) return
        closed++
        if (closesAtOnce) isActive.value = false
    }
}
