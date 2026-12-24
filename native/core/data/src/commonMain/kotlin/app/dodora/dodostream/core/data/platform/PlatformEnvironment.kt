package app.dodora.dodostream.core.data.platform

/** Facts about the running app that its platform entry point knows at startup. */
data class PlatformEnvironment(
    /** `versionName` from the native `version.properties`. */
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
)

/** Release channel, picked by the build type. */
enum class AppChannel {
    /** `debug` and `e2e` builds: debug-signed, with the UI kit gallery. */
    Dev,

    /** `release` builds: DodoStream, `app.dodora.dodostream`. */
    Next,
}
