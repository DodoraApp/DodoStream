package app.dodora.dodostream.core.model

import kotlin.jvm.JvmInline

/**
 * Identifies an episode within its title, independent of the add-on that lists it. Season and number come first,
 * because an import from Trakt or Simkl knows nothing else, and the video ID of an episode changes with the add-on.
 */
@JvmInline
value class EpisodeKey private constructor(
    val value: String,
) {
    companion object {
        /** The title itself: a movie or a channel. */
        val Title = EpisodeKey("")

        fun of(
            season: Int,
            number: Int,
        ) = EpisodeKey("s${season}e$number")

        /** For a video without season and number, or a second one with the same numbers. */
        fun ofVideo(videoId: String) = EpisodeKey("v:$videoId")

        /** A key read from the database. */
        fun stored(value: String) = EpisodeKey(value)
    }
}
