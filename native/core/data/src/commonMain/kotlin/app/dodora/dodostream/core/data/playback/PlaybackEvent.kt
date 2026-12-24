package app.dodora.dodostream.core.data.playback

import app.dodora.dodostream.core.model.AddonId
import app.dodora.dodostream.core.model.EpisodeKey
import app.dodora.dodostream.core.model.TitleId
import app.dodora.dodostream.core.model.library.PlaybackKind

/** What the player tells the [PlaybackRecorder]. Times are positions in the video. */
sealed interface PlaybackEvent {
    /**
     * The first picture of [item] is visible, so [kind] is known. Attempts that never get here leave no trace. Also sent
     * when another stream of the same item takes over, and for the next episode.
     */
    data class FirstPicture(
        val item: PlayedItem,
        val kind: PlaybackKind,
        val positionMs: Long,
    ) : PlaybackEvent

    /** A chapter marks the credits. May arrive at any time after the first picture. */
    data class CreditsFound(
        val startMs: Long,
    ) : PlaybackEvent

    /** Only while the picture moves, as often as the player likes; the recorder decides when to save. */
    data class Progress(
        val positionMs: Long,
    ) : PlaybackEvent

    /** Paused by the user, or because the app went to the background. */
    data class Paused(
        val positionMs: Long,
    ) : PlaybackEvent

    data class Seeked(
        val positionMs: Long,
    ) : PlaybackEvent

    /** The player closes. */
    data class Left(
        val positionMs: Long,
    ) : PlaybackEvent
}

/** The title must be in the library already. */
data class PlayedItem(
    val title: TitleId,
    /** [EpisodeKey.Title] for a movie or a channel. */
    val episode: EpisodeKey,
    /** Null when there is nothing to remember, for example for a downloaded file. */
    val stream: PlayedStream?,
)

/** What is needed to play the same stream again and to find its sibling for the next episode. */
data class PlayedStream(
    val addon: AddonId,
    /** Finds the same stream in a fresh list. */
    val key: String,
    val bingeGroup: String? = null,
    val label: String? = null,
    val url: String? = null,
    /** JSON */
    val headers: String? = null,
    val filename: String? = null,
    val videoHash: String? = null,
    val videoSize: Long? = null,
    /** Until then [url] can be used without asking the add-on. */
    val validUntil: Long,
)
