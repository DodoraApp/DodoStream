@file:Suppress("PropertyName") // The names are those of the service.

package app.dodora.dodostream.core.data.sync

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject

// The parts of Trakt's answers the app reads.

@Serializable
internal class DeviceCode(
    val device_code: String,
    val user_code: String,
    val verification_url: String,
    val expires_in: Int,
    val interval: Int,
)

@Serializable
internal class TokenAnswer(
    val access_token: String,
    val refresh_token: String,
    val expires_in: Long,
)

@Serializable
internal class UserSettings(
    val user: User,
) {
    @Serializable
    class User(
        val username: String,
        val vip: Boolean = false,
        val ids: Ids,
    )

    @Serializable
    class Ids(
        val slug: String,
        val uuid: String? = null,
    )
}

@Serializable
internal class Activities(
    private val movies: Times,
    private val episodes: Times,
    private val shows: Times,
    private val watchlist: Times = Times(),
) {
    @Serializable
    class Times(
        val watched_at: String? = null,
        val watchlisted_at: String? = null,
        val updated_at: String? = null,
    )

    val watched get() = listOf(movies.watched_at, episodes.watched_at)
    val listed get() = listOf(movies.watchlisted_at, shows.watchlisted_at, watchlist.updated_at)
}

@Serializable
internal class MediaIds(
    val trakt: Long,
    val imdb: String? = null,
    val tmdb: Long? = null,
    val tvdb: Long? = null,
)

/** A film or a show. */
@Serializable
internal class Media(
    val title: String? = null,
    val year: Int? = null,
    val ids: MediaIds,
)

@Serializable
internal class WatchedMovie(
    val plays: Int,
    val last_watched_at: String? = null,
    val last_updated_at: String? = null,
    val movie: Media,
)

@Serializable
internal class WatchedShow(
    val last_updated_at: String? = null,
    val show: Media,
    val seasons: List<Season>? = null,
) {
    @Serializable
    class Season(
        val number: Int,
        val episodes: List<Episode>,
    )

    @Serializable
    class Episode(
        val number: Int,
        val plays: Int,
        val last_watched_at: String? = null,
    )
}

@Serializable
internal class HistoryItem(
    val id: Long,
    val watched_at: String? = null,
    val movie: Media? = null,
    val show: Media? = null,
    val episode: Episode? = null,
) {
    @Serializable
    class Episode(
        val season: Int,
        val number: Int,
    )
}

@Serializable
internal class ListedItem(
    val listed_at: String? = null,
    val movie: Media? = null,
    val show: Media? = null,
)

/** What a write could not find. A missing episode comes back as its show with only that episode. */
@Serializable
internal class Report(
    val not_found: NotFound = NotFound(),
)

@Serializable
internal class NotFound(
    private val movies: List<Item> = emptyList(),
    private val shows: List<Item> = emptyList(),
    private val seasons: List<Item> = emptyList(),
    private val episodes: List<Item> = emptyList(),
) {
    /** Whether the title with [ids] is named, or for an episode its numbers. Both services repeat what they were sent. */
    fun names(
        isMovie: Boolean,
        ids: JsonObject,
        season: Int?,
        number: Int?,
    ): Boolean {
        if (isMovie) return movies.any { it.isAbout(ids) }
        return (shows + seasons + episodes).any { show ->
            show.isAbout(ids) &&
                (
                    show.seasons.isNullOrEmpty() ||
                        show.seasons.any { one ->
                            one.number == season && (one.episodes.isNullOrEmpty() || one.episodes.any { it.number == number })
                        }
                )
        }
    }

    private fun Item.isAbout(ids: JsonObject): Boolean =
        this.ids != null && this.ids.any { (source, value) -> value !is JsonNull && ids[source] == value }

    @Serializable
    class Item(
        val ids: JsonObject? = null,
        val seasons: List<Season>? = null,
    )

    @Serializable
    class Season(
        val number: Int,
        val episodes: List<Episode>? = null,
    )

    @Serializable
    class Episode(
        val number: Int,
    )
}
