package app.dodora.dodostream.core.model.sync

import app.dodora.dodostream.core.model.EpisodeKey
import app.dodora.dodostream.core.model.TitleId
import app.dodora.dodostream.core.model.library.TimeKind

/** A service that keeps the history and My List of a profile in step with other apps. */
enum class TrackingService(
    /** The text in the database. */
    val key: String,
) {
    Trakt("trakt"),
    Simkl("simkl"),
    ;

    companion object {
        fun stored(key: String): TrackingService = entries.first { it.key == key }
    }
}

/** What a service still has to hear about an entry. */
enum class Wanted(
    val key: String,
) {
    Present("present"),
    Absent("absent"),
    ;

    companion object {
        fun stored(key: String): Wanted = entries.first { it.key == key }
    }
}

/** A viewing at a service. [key] is unique there and never changes. */
data class RemotePlay(
    val key: String,
    val title: TitleId,
    val episode: EpisodeKey,
    val playedAt: Long,
    val timeKind: TimeKind,
)

/** A title on the list of a service that stands for My List. */
data class RemoteListItem(
    val key: String,
    val title: TitleId,
    val addedAt: Long,
)
