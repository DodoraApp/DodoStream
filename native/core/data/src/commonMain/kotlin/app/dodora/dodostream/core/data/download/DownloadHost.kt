package app.dodora.dodostream.core.data.download

import okio.Path

/** What the device gives to downloads: a place for the files and a process that lives long enough. */
interface DownloadHost {
    /** False for a TV. A device without a touch screen is never taken along. */
    val isSupported: Boolean

    val directory: Path

    /** What is left on the device for [directory]. */
    fun freeBytes(): Long

    /**
     * Calls [Downloads.run] as soon as there is a network, also when the app is closed, and does nothing if it runs already.
     * [anyNetwork] allows one that costs. With [anew] a waiting or running call gives way to one with this condition.
     */
    fun start(
        anyNetwork: Boolean,
        anew: Boolean = false,
    )
}
