package app.dodora.dodostream.core.data.platform

/** Facts about the running app that its platform entry point knows at startup. */
data class PlatformEnvironment(
    /** `versionName` from `version.properties`. */
    val appVersion: String,
    /** The commit it was built from, short. */
    val commit: String,
    val channel: AppChannel,
    /** Where GitHub lists the releases of the app. Null for a build that nobody publishes, which then never looks. */
    val releasesUrl: String? = null,
    /** The ID of the app at Trakt. It is no secret, but a build without one does not offer Trakt. */
    val traktClientId: String? = null,
    /** The same for Simkl. */
    val simklClientId: String? = null,
    /** What the owner calls the device, such as "Living room". */
    val deviceName: String = "DodoStream",
    /** Maker, model and version of the system, for a report about a problem. Nothing in it is personal. */
    val deviceModel: String = "",
    /** Only for defaults that depend on the screen, such as the frame rate. The layout follows the window, never this. */
    val isTelevision: Boolean = false,
)

/** Release channel, picked by the build type. */
enum class AppChannel {
    /** `debug` builds, with the UI kit gallery. */
    Dev,

    /** `release` builds: DodoStream, `app.dodora.dodostream`. */
    Release,
}
