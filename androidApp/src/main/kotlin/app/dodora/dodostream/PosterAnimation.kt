package app.dodora.dodostream

import android.app.ActivityManager
import android.content.ComponentCallbacks2
import android.content.Context
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import app.dodora.dodostream.core.designsystem.component.AnimatedPictures
import app.dodora.dodostream.core.model.rules.DeviceFacts
import app.dodora.dodostream.core.model.rules.canAnimatePosters
import coil3.gif.AnimatedImageDecoder

/** Gives [pictures] the system's decoder for GIF and animated WebP, on devices that can afford moving posters. */
class PosterAnimation(
    private val context: Context,
    private val pictures: AnimatedPictures,
) {
    private var hasRunLow = false

    /** Asks the device again. */
    fun refresh() {
        // The rule says the same about the version; Lint needs to see it here.
        val isCapable = !hasRunLow && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && canAnimatePosters(facts())
        pictures.decoder =
            if (isCapable) pictures.decoder ?: AnimatedImageDecoder.Factory() else null
    }

    /** Once the system runs out of memory, posters stay still until the next start of the process. */
    fun onLowMemory() {
        hasRunLow = true
        pictures.decoder = null
    }

    // Android 14 and newer no longer send these two levels, but [onLowMemory] still arrives there.
    @Suppress("DEPRECATION")
    fun onTrimMemory(level: Int) {
        // The other levels only say that the app is hidden or in the background.
        if (level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW || level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL) {
            onLowMemory()
        }
    }

    private fun facts(): DeviceFacts {
        val activities = context.getSystemService(ActivityManager::class.java)
        val memory = ActivityManager.MemoryInfo().also(activities::getMemoryInfo)
        return DeviceFacts(
            sdk = Build.VERSION.SDK_INT,
            isLowRamDevice = activities.isLowRamDevice,
            totalMemoryBytes = memory.totalMem,
            animatorScale = Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f),
            isPowerSaving = context.getSystemService(PowerManager::class.java).isPowerSaveMode,
        )
    }
}
