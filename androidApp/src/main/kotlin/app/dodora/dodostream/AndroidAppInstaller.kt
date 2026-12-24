package app.dodora.dodostream

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import app.dodora.dodostream.core.data.update.AppInstaller
import okio.Path
import okio.Path.Companion.toOkioPath

/**
 * Hands an update to the installer of Android. The installer asks for the permission to install from this app when it is
 * missing, asks before it replaces the app, and offers to open the new version.
 */
class AndroidAppInstaller(
    private val context: Context,
) : AppInstaller {
    override val directory: Path = context.cacheDir.resolve("updates").toOkioPath()

    override fun install(file: Path): Boolean {
        val address = FileProvider.getUriForFile(context, "${context.packageName}.files", file.toFile())
        val intent =
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(address, "application/vnd.android.package-archive")
                // In a task of its own, because Android closes the tasks of an app it replaces.
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        return try {
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        }
    }
}
