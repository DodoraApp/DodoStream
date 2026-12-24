@file:Suppress("PropertyName") // The names are those of the service.

package app.dodora.dodostream.core.data.sync

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

// The parts of Simkl's answers the app reads.

@Serializable
internal class SimklCode(
    val device_code: String,
    val user_code: String,
    val verification_uri: String,
    val verification_uri_complete: String? = null,
    val expires_in: Int,
    val interval: Int = 5,
)

@Serializable
internal class SimklTokens(
    val access_token: String,
    val refresh_token: String? = null,
    val expires_in: Long,
    val scope: String = "",
)

/** Only [error] is a promise; the text beside it may change. */
@Serializable
internal class SimklError(
    val error: String = "",
)

@Serializable
internal class SimklSettings(
    val user: User,
    val account: Account,
) {
    @Serializable
    class User(
        val name: String = "",
    )

    @Serializable
    class Account(
        val id: Long,
    )
}

@Serializable
internal class SimklActivities(
    val all: String? = null,
    private val tv_shows: Times = Times(),
    private val anime: Times = Times(),
    private val movies: Times = Times(),
) {
    @Serializable
    class Times(
        val plantowatch: String? = null,
        val watching: String? = null,
        val completed: String? = null,
        val hold: String? = null,
        val dropped: String? = null,
        val removed_from_list: String? = null,
    ) {
        val library get() = listOf(plantowatch, watching, completed, hold, dropped)
    }

    /** Ratings, positions and settings move other times and do not matter here. */
    val library get() = tv_shows.library + anime.library + movies.library
    val removed get() = listOf(tv_shows.removed_from_list, anime.removed_from_list, movies.removed_from_list)
}

@Serializable
internal class SimklLibrary(
    val shows: List<SimklItem> = emptyList(),
    val movies: List<SimklItem> = emptyList(),
    val anime: List<SimklItem> = emptyList(),
)

@Serializable
internal class SimklItem(
    val status: String? = null,
    val added_to_watchlist_at: String? = null,
    val last_watched_at: String? = null,
    val anime_type: String? = null,
    private val show: SimklMedia? = null,
    private val movie: SimklMedia? = null,
    private val anime: SimklMedia? = null,
    val seasons: List<Season> = emptyList(),
) {
    val media: SimklMedia? get() = show ?: movie ?: anime

    @Serializable
    class Season(
        val number: Int,
        val episodes: List<Episode> = emptyList(),
    )

    @Serializable
    class Episode(
        val number: Int,
        val watched_at: String? = null,
        val tvdb: Place? = null,
    )

    /** Where the episode of an anime is in the show as TVDB counts it. */
    @Serializable
    class Place(
        val season: Int? = null,
        val episode: Int? = null,
    )
}

@Serializable
internal class SimklMedia(
    val title: String? = null,
    val year: Int? = null,
    /** Some are numbers, some are texts. */
    val ids: JsonObject,
)
