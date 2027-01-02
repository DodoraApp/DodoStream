package app.dodora.dodostream.core.data.platform

/** What only the window of the platform can do. */
interface PlatformUi {
    /** The small window over other apps, in which a video goes on. */
    val smallWindow: SmallWindow

    fun setKeepScreenOn(enabled: Boolean)

    /** The whole screen for a film: no system bars, and turned to its wide side on a phone. */
    fun setImmersive(enabled: Boolean)

    /** How loud films are, from 0 to 1. Null on a device whose volume no app can set. */
    fun volume(): Float?

    fun setVolume(level: Float)

    /** How bright the window is, from 0 to 1 in steps that look equal. */
    fun brightness(): Float

    /** Only for the window of the app. Null gives it back to the system. */
    fun setBrightness(level: Float?)

    /** False on many TVs, which have only a placeholder that says so. */
    fun hasBrowser(): Boolean

    /** Asks the user for the home network, where the system wants that. True if the app may use it. */
    suspend fun allowHomeNetwork(): Boolean

    /** Asks whether the app may show notifications, where the system wants that. */
    suspend fun askForNotifications()

    /** Hands [text] over to another app, such as a log for a bug report. */
    fun shareText(
        text: String,
        label: String,
    )

    /**
     * Hands a video stream over to another player app for a result. The result is delivered through the listener set by
     * [setExternalPlayerResultListener], matched with [pendingKey] so a result delivered after process death goes to the
     * video that started it. Returns false when no app can open it.
     */
    fun openExternalPlayer(
        url: String,
        title: String,
        positionMs: Long?,
        pendingKey: String,
    ): Boolean

    /** Registers the single listener for results returned by external player apps. */
    fun setExternalPlayerResultListener(listener: (pendingKey: String, result: ExternalPlayerResult) -> Unit)
}

/** What another player app reported when it closed. */
sealed interface ExternalPlayerResult {
    /** The user stopped at [positionMs] milliseconds. */
    data class Position(
        val positionMs: Long,
    ) : ExternalPlayerResult

    /** The video played to its end (`end_by = "playback_completion"`). */
    data object Completed : ExternalPlayerResult

    /** Nothing usable was returned, so the handoff position stays. */
    data object None : ExternalPlayerResult
}
