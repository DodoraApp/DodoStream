package app.dodora.dodostream.core.data.playback

/**
 * Tells services what is playing right now. Never called for live or unknown length. It must return at once and may
 * forget: a finished viewing reaches the services through the journal in any case.
 */
interface PlaybackReporter {
    fun started(progress: PlaybackProgress)

    fun paused(progress: PlaybackProgress)

    /** Left after it counted as watched. */
    fun stopped(progress: PlaybackProgress)

    /** Without a connected service. */
    object None : PlaybackReporter {
        override fun started(progress: PlaybackProgress) = Unit

        override fun paused(progress: PlaybackProgress) = Unit

        override fun stopped(progress: PlaybackProgress) = Unit
    }
}

data class PlaybackProgress(
    val item: PlayedItem,
    val positionMs: Long,
    val durationMs: Long,
)
