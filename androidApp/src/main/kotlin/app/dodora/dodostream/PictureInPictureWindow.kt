package app.dodora.dodostream

import android.app.AppOpsManager
import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Rect
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Process
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.core.app.AppOpsManagerCompat
import androidx.core.app.PictureInPictureModeChangedInfo
import androidx.core.content.ContextCompat
import androidx.core.util.Consumer
import app.dodora.dodostream.core.data.platform.SmallVideo
import app.dodora.dodostream.core.data.platform.SmallWindow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Android's picture-in-picture of the single activity, with play or pause as its button. */
class PictureInPictureWindow : SmallWindow {
    private val active = MutableStateFlow(false)
    override val isActive = active.asStateFlow()

    private var activity: ComponentActivity? = null
    private var video: SmallVideo? = null

    /** The picture at full size; what is measured in the small window says nothing about its shape there. */
    private var bounds: Rect? = null
    private var receiver: BroadcastReceiver? = null
    private val onModeChanged =
        Consumer<PictureInPictureModeChangedInfo> { active.value = it.isInPictureInPictureMode }

    /** Before Android 12 the app has to go small itself as the user leaves. */
    private val onUserLeave = Runnable { if (video?.entersByItself == true) enter() }

    fun attach(activity: ComponentActivity) {
        this.activity?.let(::detach)
        this.activity = activity
        active.value = isSupported(activity) && activity.isInPictureInPictureMode
        activity.addOnPictureInPictureModeChangedListener(onModeChanged)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) activity.addOnUserLeaveHintListener(onUserLeave)
    }

    fun detach(activity: ComponentActivity) {
        if (this.activity !== activity) return
        stopListening(activity)
        activity.removeOnPictureInPictureModeChangedListener(onModeChanged)
        activity.removeOnUserLeaveHintListener(onUserLeave)
        this.activity = null
        video = null
        bounds = null
        active.value = false
    }

    override fun isAvailable(): Boolean {
        val activity = activity ?: return false
        if (!isSupported(activity)) return false
        // The switch of Android's settings. The compat call is the one that exists on every version without a warning.
        val mode =
            AppOpsManagerCompat.noteOpNoThrow(activity, AppOpsManager.OPSTR_PICTURE_IN_PICTURE, Process.myUid(), activity.packageName)
        return mode == AppOpsManagerCompat.MODE_ALLOWED
    }

    override fun offer(video: SmallVideo) {
        val activity = activity ?: return
        if (!isSupported(activity)) return
        this.video = video
        val measured = Rect(video.left, video.top, video.right, video.bottom)
        if (!activity.isInPictureInPictureMode && !measured.isEmpty) bounds = measured
        listen(activity)
        activity.setPictureInPictureParams(params(activity, video))
    }

    override fun withdraw(owner: Any) {
        val activity = activity ?: return
        if (video?.owner !== owner) return
        video = null
        stopListening(activity)
        val none = PictureInPictureParams.Builder().setActions(emptyList())
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) none.setAutoEnterEnabled(false)
        activity.setPictureInPictureParams(none.build())
    }

    /** Clears the active video before launching another player so leaving does not enter picture-in-picture. */
    internal fun clearForExternalLaunch(): SmallVideo? {
        val current = video ?: return null
        withdraw(current.owner)
        return current
    }

    override fun enter() {
        val activity = activity ?: return
        val video = video ?: return
        if (!isAvailable()) return
        val _ = activity.enterPictureInPictureMode(params(activity, video))
    }

    override fun close() {
        val activity = activity ?: return
        if (isSupported(activity) && activity.isInPictureInPictureMode) {
            val _ = activity.moveTaskToBack(true)
        }
    }

    /** Not on a TV, even if it has the feature: there, leaving the app ends the film. */
    private fun isSupported(context: Context): Boolean {
        val packages = context.packageManager
        return packages.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE) &&
            !packages.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
    }

    private fun params(
        activity: ComponentActivity,
        video: SmallVideo,
    ): PictureInPictureParams {
        val toggle =
            PendingIntent.getBroadcast(
                activity,
                0,
                Intent(ACTION_TOGGLE_PLAY).setPackage(activity.packageName),
                PendingIntent.FLAG_IMMUTABLE,
            )
        val icon = Icon.createWithResource(activity, if (video.isPlaying) R.drawable.ic_pause else R.drawable.ic_play)
        val builder = PictureInPictureParams.Builder().setActions(listOf(RemoteAction(icon, video.toggleLabel, video.toggleLabel, toggle)))
        bounds?.let { builder.setSourceRectHint(it).setAspectRatio(smallWindowRatio(it.width(), it.height())) }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setAutoEnterEnabled(video.entersByItself && isAvailable()).setSeamlessResizeEnabled(true)
        }
        return builder.build()
    }

    private fun listen(activity: ComponentActivity) {
        if (receiver != null) return
        val toggles =
            object : BroadcastReceiver() {
                override fun onReceive(
                    context: Context,
                    intent: Intent,
                ) {
                    video?.onTogglePlay?.invoke()
                }
            }
        val _ = ContextCompat.registerReceiver(activity, toggles, IntentFilter(ACTION_TOGGLE_PLAY), ContextCompat.RECEIVER_NOT_EXPORTED)
        receiver = toggles
    }

    private fun stopListening(activity: ComponentActivity) {
        receiver?.let(activity::unregisterReceiver)
        receiver = null
    }

    internal companion object {
        const val ACTION_TOGGLE_PLAY = "app.dodora.dodostream.TOGGLE_PLAY"
    }
}

/** The shape of the picture, kept just inside what Android takes (1:2.39 to 2.39:1), outside of which it throws. */
internal fun smallWindowRatio(
    width: Int,
    height: Int,
): Rational {
    val ratio = width.toFloat() / height
    return when {
        ratio > WIDEST -> Rational(238, 100)
        ratio < 1 / WIDEST -> Rational(100, 238)
        else -> Rational(width, height)
    }
}

private const val WIDEST = 2.38f
