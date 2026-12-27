package app.dodora.dodostream.core.data.intro

import app.dodora.dodostream.core.data.cache.AddonQuery
import app.dodora.dodostream.core.data.cache.CachePolicy
import app.dodora.dodostream.core.data.cache.Cached
import app.dodora.dodostream.core.data.cache.ResponseCache
import app.dodora.dodostream.core.data.db.UserStore
import app.dodora.dodostream.core.data.request.AddonRequest
import app.dodora.dodostream.core.data.request.Importance
import app.dodora.dodostream.core.data.request.RequestKind
import app.dodora.dodostream.core.model.EpisodeKey
import app.dodora.dodostream.core.model.TitleId
import app.dodora.dodostream.core.model.chapters.IntroTimes
import app.dodora.dodostream.core.model.library.EpisodePlace
import app.dodora.dodostream.core.model.library.IdSource
import app.dodora.dodostream.core.model.library.ownPlace
import kotlinx.coroutines.flow.first
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlin.time.Duration.Companion.days

/**
 * When the intro of an episode plays, as [IntroDB](https://introdb.app) knows it. It learns the IMDb ID, season and
 * number of the episode and nothing else. Each episode is asked for once, and the answer stays on the disk, also that
 * there is none.
 */
class IntroStore(
    private val store: UserStore,
    private val cache: ResponseCache,
) {
    /** Null if IntroDB knows nothing or does not answer, and without a request if the episode is not known at IMDb. */
    suspend fun intro(
        title: TitleId,
        episode: EpisodeKey,
        contentId: String,
        videoId: String,
    ): IntroTimes? {
        val place = store.imdbPlace(title, episode, contentId, videoId) ?: return null
        return (cache.observe(query(place), Importance.Opened).first { it.settled } as? Cached.Found)?.value
    }

    companion object {
        const val URL = "https://api.introdb.app"

        internal fun query(place: EpisodePlace) =
            AddonQuery(
                request =
                    AddonRequest(
                        URL,
                        RequestKind.Intro,
                        "/intro?imdb_id=${place.series}&season=${place.season}&episode=${place.number}",
                    ),
                policy = { CachePolicy.Intro },
                nothingFound = 3.days,
            ) { IntroTimes(it.millis("start_ms"), it.millis("end_ms")) }

        private fun JsonObject.millis(name: String): Long =
            (this[name] as? JsonPrimitive)?.doubleOrNull?.toLong() ?: throw SerializationException("The answer has no $name")
    }
}

/** The numbers of an episode at IMDb, from the add-on that names them or from the IDs themselves. */
internal suspend fun UserStore.imdbPlace(
    title: TitleId,
    episode: EpisodeKey,
    contentId: String,
    videoId: String,
): EpisodePlace? =
    read {
        val row = titleQueriesQueries.imdbPlace(title.value, episode.value).executeAsOneOrNull()
        // The query asks for a place, and the table knows only whole ones.
        if (row == null) null else EpisodePlace(row.series, row.season!!.toInt(), row.number!!.toInt())
    } ?: ownPlace(contentId, videoId)?.takeIf { it.source == IdSource.Imdb }?.place
