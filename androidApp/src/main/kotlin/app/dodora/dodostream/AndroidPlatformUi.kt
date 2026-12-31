package app.dodora.dodostream

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.net.toUri
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import app.dodora.dodostream.core.data.platform.PlatformUi
import kotlinx.coroutines.suspendCancellableCoroutine
import java.lang.ref.WeakReference
import kotlin.coroutines.resume

/** Window-level effects for the single activity: keep-awake, immersive playback, and exiting from the root. */
class AndroidPlatformUi : PlatformUi {
    private var activityRef: WeakReference<ComponentActivity>? = null

    /** The activity while there is one. */
    val activity: ComponentActivity? get() = activityRef?.get()

    fun attach(activity: ComponentActivity) {
        activityRef = WeakReference(activity)
    }

    fun detach(activity: ComponentActivity) {
        if (activityRef?.get() === activity) activityRef = null
    }

    override fun setKeepScreenOn(enabled: Boolean) {
        val window = activityRef?.get()?.window ?: return
        if (enabled) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    override fun setImmersive(enabled: Boolean) {
        val activity = activityRef?.get() ?: return
        // A film is wide; a phone may be turned to either side. A large screen may ignore this.
        activity.requestedOrientation =
            if (enabled) ActivityInfo.SCREEN_ORIENTATION_USER_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        val window = activity.window
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (enabled) {
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    override fun hasBrowser(): Boolean {
        val packages = activityRef?.get()?.packageManager ?: return false
        val page = Intent(Intent.ACTION_VIEW, "https://example.com".toUri()).addCategory(Intent.CATEGORY_BROWSABLE)
        val browser = packages.resolveActivity(page, PackageManager.MATCH_DEFAULT_ONLY) ?: return false
        return !browser.activityInfo.packageName.endsWith(PLACEHOLDER)
    }

    override fun shareText(
        text: String,
        label: String,
    ) {
        val activity = activityRef?.get() ?: return
        val send =
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
            }
        activity.startActivity(Intent.createChooser(send, label))
    }

    private var externalLaunch = 0

    override fun openExternalPlayer(
        url: String,
        title: String,
        positionMs: Long?,
        onResult: (Long?) -> Unit,
    ): Boolean {
        val activity = activityRef?.get() ?: return false
        val intent = externalPlayerIntent(url, title, positionMs) ?: return false
        var launcher: ActivityResultLauncher<Intent>? = null
        launcher =
            activity.activityResultRegistry.register(
                "external-player-${++externalLaunch}",
                ActivityResultContracts.StartActivityForResult(),
            ) { result ->
                launcher?.unregister()
                onResult(externalPlayerPosition(result.data))
            }
        return try {
            launcher.launch(intent)
            true
        } catch (_: ActivityNotFoundException) {
            launcher.unregister()
            false
        } catch (_: SecurityException) {
            launcher.unregister()
            false
        }
    }

    override suspend fun allowHomeNetwork(): Boolean {
        // Older versions of Android do not guard it.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.CINNAMON_BUN) return true
        return ask(Manifest.permission.ACCESS_LOCAL_NETWORK)
    }

    override suspend fun askForNotifications() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val _ = ask(Manifest.permission.POST_NOTIFICATIONS)
    }

    /** True if the user allows it or did so before. Android itself stops asking after the second no. */
    private suspend fun ask(permission: String): Boolean {
        val activity = activityRef?.get() ?: return false
        if (activity.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED) return true
        return suspendCancellableCoroutine { answer ->
            var launcher: ActivityResultLauncher<String>? = null
            launcher =
                activity.activityResultRegistry.register(permission, ActivityResultContracts.RequestPermission()) { isAllowed ->
                    launcher?.unregister()
                    if (answer.isActive) answer.resume(isAllowed)
                }
            answer.invokeOnCancellation { launcher.unregister() }
            launcher.launch(permission)
        }
    }

    private companion object {
        /** Android TV answers for a missing browser with a package of this name, which only shows a message. */
        const val PLACEHOLDER = ".frameworkpackagestubs"
    }
}

/** Builds an ACTION_VIEW intent for an HTTP(S) video stream, or null for unsupported schemes. */
internal fun externalPlayerIntent(
    url: String,
    title: String,
    positionMs: Long?,
): Intent? {
    val uri = url.toUri()
    if (uri.scheme?.lowercase() !in setOf("http", "https")) return null
    return Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, "video/*")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        putExtra("title", title)
        putExtra("return_result", true)
        if (positionMs != null) {
            putExtra("position", positionMs.coerceIn(0L, Int.MAX_VALUE.toLong()).toInt())
        }
    }
}

/** Reads the position a player returned: VLC uses `extra_position`; MX Player, Just Player, Next Player and mpv use `position`. */
internal fun externalPlayerPosition(data: Intent?): Long? {
    val extras = data?.extras ?: return null
    return (extras.readPosition("position", longFirst = false) ?: extras.readPosition("extra_position", longFirst = true))
        ?.takeIf { it > 0L }
}

private fun Bundle.readPosition(
    key: String,
    longFirst: Boolean,
): Long? {
    if (!containsKey(key)) return null
    return if (longFirst) {
        getLong(key, Long.MIN_VALUE).takeIf { it != Long.MIN_VALUE }
            ?: getInt(key, Int.MIN_VALUE).takeIf { it != Int.MIN_VALUE }?.toLong()
    } else {
        getInt(key, Int.MIN_VALUE).takeIf { it != Int.MIN_VALUE }?.toLong()
            ?: getLong(key, Long.MIN_VALUE).takeIf { it != Long.MIN_VALUE }
    }
}
