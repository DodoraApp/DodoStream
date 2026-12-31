package app.dodora.dodostream.shared.title

import androidx.compose.runtime.Immutable
import app.dodora.dodostream.core.model.EpisodeKey
import app.dodora.dodostream.core.model.TitleId
import app.dodora.dodostream.core.model.library.JournalEpisode
import kotlinx.serialization.Serializable

/** One video to play: a movie, a channel or an episode, with all that its streams, the player and the library need. */
@Immutable
@Serializable
internal data class PlayTarget(
    val title: ShownTitle,
    val titleId: Long,
    /** The ID of the add-on, for requests. */
    val videoId: String,
    val episodeKey: String = EpisodeKey.Title.value,
    val season: Int? = null,
    val number: Int? = null,
    val episodeName: String? = null,
    val episodeImage: String? = null,
    /** At most a few, as the page of the title knows them. */
    val guestStars: List<String> = emptyList(),
) {
    val library: TitleId get() = TitleId(titleId)
    val episode: EpisodeKey get() = EpisodeKey.stored(episodeKey)
}

internal fun playTarget(
    title: ShownTitle,
    library: TitleId,
    defaultVideoId: String?,
    episode: JournalEpisode?,
) = PlayTarget(
    title = title,
    titleId = library.value,
    videoId =
        when {
            episode == null -> defaultVideoId ?: title.id

            // The usual form, until the list of episodes is there.
            else -> episode.videoId ?: "${title.id}:${episode.season}:${episode.number}"
        },
    episodeKey = (episode?.key ?: EpisodeKey.Title).value,
    season = episode?.season,
    number = episode?.number,
    episodeName = episode?.name,
    episodeImage = episode?.image,
)
