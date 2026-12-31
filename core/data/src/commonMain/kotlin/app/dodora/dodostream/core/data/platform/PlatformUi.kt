package app.dodora.dodostream.core.data.platform

/** What only the window of the platform can do. */
interface PlatformUi {
    fun setKeepScreenOn(enabled: Boolean)

    /** The whole screen for a film: no system bars, and turned to its wide side on a phone. */
    fun setImmersive(enabled: Boolean)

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
     * Hands a video stream over to another player app for a result. Calls [onResult] with the watched position in
     * milliseconds when the player returns one, or null when it returns nothing. Returns false when no app can open it.
     */
    fun openExternalPlayer(
        url: String,
        title: String,
        positionMs: Long?,
        onResult: (Long?) -> Unit,
    ): Boolean
}
