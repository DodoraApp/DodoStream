package app.dodora.dodostream

import android.app.Activity
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.Looper
import android.view.Display
import android.view.FrameMetrics
import android.view.Window
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.roundToInt

/** What a screen can be switched to. */
data class ScreenMode(
    val id: Int,
    val width: Int,
    val height: Int,
    val refreshRate: Float,
)

/**
 * The mode in which every picture of a video with [frameRate] stays equally long, or null if there is none. The size
 * stays as it is. The current mode wins against others that are as good, because switching makes the screen black.
 */
fun List<ScreenMode>.bestFor(
    frameRate: Float,
    current: ScreenMode,
): ScreenMode? {
    if (frameRate <= 0) return null
    return filter { it.width == current.width && it.height == current.height && it.errorFor(frameRate) < ACCEPTED_ERROR }
        .sortedWith(
            compareBy<ScreenMode> { it.errorFor(frameRate) > EXACT_ERROR }
                .thenBy { it.id != current.id }
                .thenBy { it.refreshRate > SMOOTH_RATE }
                .thenByDescending { it.refreshRate },
        ).firstOrNull()
}

/** How far the rate of the screen is from a multiple of [frameRate]. */
private fun ScreenMode.errorFor(frameRate: Float): Float {
    val times = (refreshRate / frameRate).roundToInt()
    return if (times == 0) 1f else abs(refreshRate / frameRate / times - 1)
}

// 23.976 on 24 Hz repeats a picture every 42 seconds, which is still far better than 60 Hz.
private const val ACCEPTED_ERROR = 0.002f
private const val EXACT_ERROR = 0.0005f
private const val SMOOTH_RATE = 61f

/** The screen as far as a video needs it. Shared by all players: only the last one that switched it switches it back. */
class VideoDisplay(
    private val activity: () -> Activity?,
) {
    private var owner: Any? = null

    private val display: Display? get() = activity()?.window?.decorView?.display

    /** For example "3840×2160 · 24 Hz". */
    val description: String?
        get() = display?.mode?.let { "${it.physicalWidth}×${it.physicalHeight} · ${it.refreshRate.shortRate()} Hz" }

    /** Returns when the screen shows a picture again, at the latest after a few seconds. */
    suspend fun match(
        frameRate: Float,
        owner: Any,
    ) {
        val window = activity()?.window ?: return
        val display = display ?: return
        val current = display.mode.toScreenMode()
        val best = display.supportedModes.map { it.toScreenMode() }.bestFor(frameRate, current) ?: return
        this.owner = owner
        val isThere = best.id == current.id
        // Also if it is there: nothing else may switch it away now.
        window.prefer(best.id)
        if (isThere) return
        val displays = window.context.getSystemService(DisplayManager::class.java)
        val switched = CompletableDeferred<Unit>()
        val listener =
            object : DisplayManager.DisplayListener {
                override fun onDisplayAdded(displayId: Int) = Unit

                override fun onDisplayRemoved(displayId: Int) = Unit

                override fun onDisplayChanged(displayId: Int) {
                    if (displayId == display.displayId && display.mode.modeId == best.id) switched.complete(Unit)
                }
            }
        displays.registerDisplayListener(listener, Handler(Looper.getMainLooper()))
        try {
            // The TV needs a moment longer than the box.
            if (withTimeoutOrNull(SWITCH_MILLIS) { switched.await() } != null) delay(SETTLE_MILLIS)
        } finally {
            displays.unregisterDisplayListener(listener)
        }
    }

    fun restore(owner: Any) {
        if (this.owner !== owner) return
        this.owner = null
        activity()?.window?.prefer(0)
    }

    fun watchFrames(): FrameWatch? = activity()?.window?.let(::FrameWatch)

    private fun Window.prefer(mode: Int) {
        attributes = attributes.apply { preferredDisplayModeId = mode }
    }

    private companion object {
        const val SWITCH_MILLIS = 2_500L
        const val SETTLE_MILLIS = 700L
    }
}

private fun Display.Mode.toScreenMode() = ScreenMode(modeId, physicalWidth, physicalHeight, refreshRate)

/** Counts frames of the interface that came much too late. Used on the main thread only. */
class FrameWatch(
    private val window: Window,
) {
    var slowFrames = 0
        private set
    var slowestMillis = 0L
        private set

    private val listener =
        Window.OnFrameMetricsAvailableListener { _, metrics, _ ->
            val millis = TimeUnit.NANOSECONDS.toMillis(metrics.getMetric(FrameMetrics.TOTAL_DURATION))
            if (millis >= SLOW_MILLIS) slowFrames++
            slowestMillis = maxOf(slowestMillis, millis)
        }

    init {
        window.addOnFrameMetricsAvailableListener(listener, Handler(Looper.getMainLooper()))
    }

    fun stop() = window.removeOnFrameMetricsAvailableListener(listener)

    private companion object {
        const val SLOW_MILLIS = 50L
    }
}
