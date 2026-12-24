package app.dodora.dodostream.core.data.update

import okio.Path

/** How the platform replaces the app with a newer one. */
interface AppInstaller {
    /** Where a download waits for its installation. The app owns the whole directory. */
    val directory: Path

    /** Opens the installation of the system, which asks the user. False if the device has none. */
    fun install(file: Path): Boolean
}
