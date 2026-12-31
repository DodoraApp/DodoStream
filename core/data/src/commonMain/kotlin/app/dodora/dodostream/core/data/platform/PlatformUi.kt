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
}
