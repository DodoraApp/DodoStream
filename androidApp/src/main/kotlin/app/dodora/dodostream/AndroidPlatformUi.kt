package app.dodora.dodostream

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.edit
import androidx.core.net.toUri
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import app.dodora.dodostream.core.data.platform.ExternalPlayerResult
import app.dodora.dodostream.core.data.platform.PlatformUi
import kotlinx.coroutines.suspendCancellableCoroutine
import java.lang.ref.WeakReference
import kotlin.coroutines.resume
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Window-level effects for the single activity: keep-awake, immersive playback, and exiting from the root. */
class AndroidPlatformUi : PlatformUi {
    private var activityRef: WeakReference<ComponentActivity>? = null
    private var externalLauncher: ActivityResultLauncher<Intent>? = null
    private var externalListener: ((String, ExternalPlayerResult) -> Unit)? = null
    private var undeliveredExternal: Pair<String, ExternalPlayerResult>? = null
    override val smallWindow = PictureInPictureWindow()

    /** The activity while there is one. */
    val activity: ComponentActivity? get() = activityRef?.get()

    fun attach(activity: ComponentActivity) {
        if (activityRef?.get() === activity) return
        activityRef?.get()?.let(::detach)
        activityRef = WeakReference(activity)
        smallWindow.attach(activity)
        val appContext = activity.applicationContext
        externalLauncher =
            activity.activityResultRegistry.register(
                EXTERNAL_PLAYER_KEY,
                ActivityResultContracts.StartActivityForResult(),
            ) { result ->
                deliverExternalResult(appContext, externalPlayerResult(result.data))
            }
    }

    fun detach(activity: ComponentActivity) {
        smallWindow.detach(activity)
        if (activityRef?.get() !== activity) return
        externalLauncher?.unregister()
        externalLauncher = null
        activityRef = null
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

    private val audio get() = activity?.getSystemService(AudioManager::class.java)

    override fun volume(): Float? {
        val audio = audio?.takeUnless { it.isVolumeFixed } ?: return null
        return audio.getStreamVolume(AudioManager.STREAM_MUSIC) / audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).toFloat()
    }

    override fun setVolume(level: Float) {
        val audio = audio ?: return
        val step = (level * audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)).roundToInt()
        if (step == audio.getStreamVolume(AudioManager.STREAM_MUSIC)) return
        // Without the bar of the system, because the player shows its own.
        audio.setStreamVolume(AudioManager.STREAM_MUSIC, step, 0)
    }

    override fun brightness(): Float {
        val activity = activity ?: return 1f
        val ofWindow = activity.window.attributes.screenBrightness
        val light =
            if (ofWindow >= 0) {
                ofWindow
            } else {
                Settings.System.getInt(activity.contentResolver, Settings.System.SCREEN_BRIGHTNESS, SYSTEM_BRIGHTEST) /
                    SYSTEM_BRIGHTEST.toFloat()
            }
        return sqrt(light.coerceIn(0f, 1f))
    }

    override fun setBrightness(level: Float?) {
        val window = activity?.window ?: return
        // The eye tells dark tones apart far better than bright ones, so equal steps of light would jump at the dark end.
        val light = level?.let { (it * it).coerceAtLeast(DARKEST) } ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        window.attributes = window.attributes.apply { screenBrightness = light }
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

    override fun setExternalPlayerResultListener(listener: (pendingKey: String, result: ExternalPlayerResult) -> Unit) {
        externalListener = listener
        undeliveredExternal?.let { (pendingKey, result) ->
            undeliveredExternal = null
            listener(pendingKey, result)
        }
    }

    override fun openExternalPlayer(
        url: String,
        title: String,
        positionMs: Long?,
        pendingKey: String,
    ): Boolean {
        val activity = activityRef?.get() ?: return false
        val launcher = externalLauncher ?: return false
        val intent = externalPlayerIntent(url, title, positionMs) ?: return false
        val prefs = externalPrefs(activity.applicationContext)
        prefs.edit(commit = true) { putString(KEY_PENDING, pendingKey) }
        // Clear PiP before launching so onUserLeaveHint (API < 31) and auto-enter (API 31+) do not shrink DodoStream.
        val previousSmallVideo = smallWindow.clearForExternalLaunch()
        return try {
            launcher.launch(intent)
            true
        } catch (_: ActivityNotFoundException) {
            prefs.edit(commit = true) { remove(KEY_PENDING) }
            previousSmallVideo?.let(smallWindow::offer)
            false
        } catch (_: SecurityException) {
            prefs.edit(commit = true) { remove(KEY_PENDING) }
            previousSmallVideo?.let(smallWindow::offer)
            false
        }
    }

    private fun deliverExternalResult(
        context: Context,
        result: ExternalPlayerResult,
    ) {
        val prefs = externalPrefs(context)
        val pendingKey = prefs.getString(KEY_PENDING, null)
        prefs.edit(commit = true) { remove(KEY_PENDING) }
        if (pendingKey.isNullOrEmpty()) return
        val listener = externalListener
        if (listener != null) {
            listener(pendingKey, result)
        } else {
            undeliveredExternal = pendingKey to result
        }
    }

    private fun externalPrefs(context: Context) = context.getSharedPreferences(EXTERNAL_PREFS, Context.MODE_PRIVATE)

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
        /** Some devices switch the light off at zero. */
        const val DARKEST = 0.01f
        const val SYSTEM_BRIGHTEST = 255

        /** Android TV answers for a missing browser with a package of this name, which only shows a message. */
        const val PLACEHOLDER = ".frameworkpackagestubs"
        const val EXTERNAL_PLAYER_KEY = "external-player"
        const val EXTERNAL_PREFS = "external_player"
        const val KEY_PENDING = "pending_video"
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

/**
 * Reads what a player returned: `end_by = "playback_completion"` marks the video finished even without a position.
 * VLC uses `extra_position`; MX Player, Just Player, Next Player and mpv use `position`.
 */
internal fun externalPlayerResult(data: Intent?): ExternalPlayerResult {
    val extras = data?.extras ?: return ExternalPlayerResult.None
    if (data.getStringExtra("end_by") == END_BY_COMPLETION) return ExternalPlayerResult.Completed
    val position =
        (extras.readPosition("position", longFirst = false) ?: extras.readPosition("extra_position", longFirst = true))
            ?.takeIf { it > 0L }
    return if (position != null) ExternalPlayerResult.Position(position) else ExternalPlayerResult.None
}

private const val END_BY_COMPLETION = "playback_completion"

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
