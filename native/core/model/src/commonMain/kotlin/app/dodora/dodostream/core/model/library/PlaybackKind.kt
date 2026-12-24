package app.dodora.dodostream.core.model.library

/** What is playing, decided once the first picture is there. It decides what may be saved. */
sealed interface PlaybackKind {
    /** A file with a fixed length: the only kind that can save a position or a viewing. */
    data class OnDemand(
        val durationMs: Long,
    ) : PlaybackKind {
        init {
            require(durationMs > 0) { "a fixed length is above zero" }
        }
    }

    data object Live : PlaybackKind

    data object UnknownLength : PlaybackKind

    companion object {
        /** [isLive] comes from the add-on or the engine and wins over a length, which is then only the live window. */
        fun of(
            isLive: Boolean,
            durationMs: Long?,
        ): PlaybackKind =
            when {
                isLive -> Live
                durationMs != null && durationMs > 0 -> OnDemand(durationMs)
                else -> UnknownLength
            }
    }
}
