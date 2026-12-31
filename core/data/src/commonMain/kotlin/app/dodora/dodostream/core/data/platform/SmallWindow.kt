package app.dodora.dodostream.core.data.platform

import kotlinx.coroutines.flow.StateFlow

/** Picture-in-picture of the platform. Used on the main thread only. */
interface SmallWindow {
    /** True while the app is shown in the small window. */
    val isActive: StateFlow<Boolean>

    /** False where the device has none, on TVs, and where the user switched it off for this app. */
    fun isAvailable(): Boolean

    /** The video that would go into the small window, or is in it. Replaces what was offered before. */
    fun offer(video: SmallVideo)

    /** Takes the offer of [owner] back. That of somebody else stays: a new player can come before the old one leaves. */
    fun withdraw(owner: Any)

    /** Makes the window small now. */
    fun enter()

    /** Closes the small window, if the app is in it. */
    fun close()
}

/** The bounds are those of the visible picture, in pixels of the window. */
data class SmallVideo(
    val owner: Any,
    val isPlaying: Boolean,
    /** Goes small when the user leaves the app. */
    val entersByItself: Boolean,
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
    /** What the one button of the small window does now. */
    val toggleLabel: String,
    val onTogglePlay: () -> Unit,
)
