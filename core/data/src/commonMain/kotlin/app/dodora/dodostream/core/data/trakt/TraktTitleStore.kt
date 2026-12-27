package app.dodora.dodostream.core.data.trakt

import app.dodora.dodostream.core.data.cache.AddonQuery
import app.dodora.dodostream.core.data.cache.CachePolicy
import app.dodora.dodostream.core.data.cache.Cached
import app.dodora.dodostream.core.data.cache.ResponseCache
import app.dodora.dodostream.core.data.db.UserStore
import app.dodora.dodostream.core.data.platform.PlatformEnvironment
import app.dodora.dodostream.core.data.request.AddonRequest
import app.dodora.dodostream.core.data.request.Importance
import app.dodora.dodostream.core.data.request.RequestKind
import app.dodora.dodostream.core.model.DodoJson
import app.dodora.dodostream.core.model.TitleId
import app.dodora.dodostream.core.model.library.ExternalId
import app.dodora.dodostream.core.model.library.IdSource
import app.dodora.dodostream.core.model.library.externalIdOf
import kotlinx.coroutines.flow.first
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlin.time.Duration.Companion.days

enum class RatingSource { Imdb, RottenTomatoes, Metacritic, Letterboxd, Trakt }

/** What the people or critics at [source] think, on its own scale. */
data class SourceRating(
    val source: RatingSource,
    val value: Double,
)

enum class SeriesStatus { Running, Ended, Cancelled }

data class TraktFacts(
    val network: String?,
    val status: SeriesStatus?,
)

/** A movie or series at Trakt, named by its IMDb ID. */
data class TraktTitle(
    val imdbId: String,
    val name: String,
    val year: Int?,
    val posterUrl: String?,
)

/** Movies that belong together, in the order they came out. */
data class FilmSeries(
    val name: String,
    val films: List<TraktTitle>,
)

/**
 * What [Trakt](https://trakt.tv) knows about a title beyond the add-ons. It learns the IMDb ID of the title and never who
 * asks: no account is involved, also when one is connected. Only call it after the user agreed.
 */
class TraktTitleStore(
    private val store: UserStore,
    private val cache: ResponseCache,
    environment: PlatformEnvironment,
) {
    private val clientId = environment.traktClientId?.takeIf { it.isNotBlank() }
    private val headers =
        mapOf(
            "trakt-api-key" to clientId.orEmpty(),
            "trakt-api-version" to "2",
            "User-Agent" to "DodoStream/${environment.appVersion}",
        )

    /** False in a build without an ID at Trakt. */
    val isOffered: Boolean get() = clientId != null

    /** Null if neither the add-ons nor the library name one. Trakt is not asked for it. */
    suspend fun imdbId(
        title: TitleId,
        contentId: String,
    ): String? {
        val own = externalIdOf(contentId)?.takeIf { it.source == IdSource.Imdb }
        if (own != null) return own.value
        val known =
            store.read {
                titleQueriesQueries
                    .aliasesOfTitle(title.value) { source, value -> ExternalId(IdSource.of(source), value) }
                    .executeAsList()
            }
        return known.firstOrNull { it.source == IdSource.Imdb }?.value
    }

    suspend fun ratings(
        imdbId: String,
        isMovie: Boolean,
    ): List<SourceRating> =
        ask(
            query(RequestKind.TitleRatings, "/${path(isMovie)}/$imdbId/ratings?extended=all", CachePolicy.Ratings) {
                DodoJson.decodeFromJsonElement<RatingsAnswer>(it).ratings().ifEmpty { null }
            },
        ).orEmpty()

    /** Of a series. For a movie the add-ons know enough. */
    suspend fun facts(imdbId: String): TraktFacts? =
        ask(
            query(RequestKind.TitleFacts, "/shows/$imdbId?extended=full", CachePolicy.TitleExtras) { answer ->
                val facts = DodoJson.decodeFromJsonElement<FactsAnswer>(answer)
                TraktFacts(facts.network?.ifBlank { null }, facts.status?.let(Statuses::get))
            },
        )

    suspend fun similar(
        imdbId: String,
        isMovie: Boolean,
    ): List<TraktTitle> =
        ask(
            listQuery<Title, _>(RequestKind.SimilarTitles, "/${path(isMovie)}/$imdbId/related?extended=full,images&limit=$MOST_SIMILAR") {
                it.mapNotNull(Title::known).distinctBy(TraktTitle::imdbId)
            },
        ).orEmpty()

    /** The film series [imdbId] belongs to, with the film itself. */
    suspend fun filmSeries(imdbId: String): FilmSeries? {
        val list =
            ask(
                listQuery<ListEntry, _>(RequestKind.TitleLists, "/movies/$imdbId/lists/official/popular") { lists ->
                    // Charts and awards are official lists as well. Of several series the smallest says most.
                    lists.filter { it.ids.slug.orEmpty().endsWith(SERIES_SLUG) }.sortedBy { it.size }.take(1)
                },
            )?.firstOrNull() ?: return null
        val films =
            ask(
                listQuery<ListItem, _>(
                    RequestKind.FilmSeries,
                    "/lists/${list.ids.trakt}/items/movie?extended=full,images&limit=100",
                ) { items ->
                    // Dates are written year first. A film without one is still to come.
                    items.mapNotNull { it.movie }.sortedBy { it.released ?: "9" }.mapNotNull(Title::known).distinctBy(TraktTitle::imdbId)
                },
            ).orEmpty()
        return FilmSeries(list.name, films)
    }

    private suspend fun <T : Any> ask(query: AddonQuery<T>): T? =
        (cache.observe(query, Importance.Opened).first { it.settled } as? Cached.Found)?.value

    private fun <T : Any> query(
        kind: RequestKind,
        path: String,
        policy: CachePolicy,
        isList: Boolean = false,
        read: (JsonObject) -> T?,
    ) = AddonQuery(AddonRequest(URL, kind, path, headers), { policy }, nothingFound = 1.days, isList = isList, read = read)

    private inline fun <reified E, R : Any> listQuery(
        kind: RequestKind,
        path: String,
        crossinline read: (List<E>) -> List<R>,
    ) = query(kind, path, CachePolicy.TitleExtras, isList = true) { answer ->
        val list = answer[AddonQuery.LIST] ?: throw SerializationException("The answer is no list")
        read(DodoJson.decodeFromJsonElement<List<E>>(list)).ifEmpty { null }
    }

    @Serializable
    private class Rating(
        val rating: Double? = null,
    )

    @Serializable
    private class RatingsAnswer(
        val trakt: Rating? = null,
        val imdb: Rating? = null,
        val metascore: Rating? = null,
        @SerialName("rotten_tomatoes") val rottenTomatoes: Rating? = null,
        val letterboxd: Rating? = null,
    ) {
        fun ratings() =
            listOf(
                RatingSource.Imdb to imdb,
                RatingSource.RottenTomatoes to rottenTomatoes,
                RatingSource.Metacritic to metascore,
                RatingSource.Letterboxd to letterboxd,
                RatingSource.Trakt to trakt,
            ).mapNotNull { (source, rating) -> rating?.rating?.takeIf { it > 0 }?.let { SourceRating(source, it) } }
    }

    @Serializable
    private class FactsAnswer(
        val network: String? = null,
        val status: String? = null,
    )

    @Serializable
    private class Ids(
        val trakt: Long? = null,
        val imdb: String? = null,
        val slug: String? = null,
    )

    @Serializable
    private class Images(
        val poster: List<String> = emptyList(),
    )

    @Serializable
    private class Title(
        val title: String? = null,
        val year: Int? = null,
        val released: String? = null,
        val ids: Ids = Ids(),
        val images: Images? = null,
    ) {
        fun known(): TraktTitle? {
            val poster = images?.poster?.firstOrNull()
            // Trakt leaves out the "https://".
            return TraktTitle(ids.imdb ?: return null, title ?: return null, year, poster?.let { if (':' in it) it else "https://$it" })
        }
    }

    @Serializable
    private class ListEntry(
        val name: String,
        val ids: Ids,
        @SerialName("item_count") val count: Int = 0,
    ) {
        /** Trakt says 0 when it has not counted. */
        val size get() = if (count > 0) count else Int.MAX_VALUE
    }

    @Serializable
    private class ListItem(
        val movie: Title? = null,
    )

    private companion object {
        const val URL = "https://api.trakt.tv"
        const val MOST_SIMILAR = 20
        const val SERIES_SLUG = "-collection"
        val Statuses =
            mapOf(
                "returning series" to SeriesStatus.Running,
                "continuing" to SeriesStatus.Running,
                "ended" to SeriesStatus.Ended,
                "canceled" to SeriesStatus.Cancelled,
            )

        fun path(isMovie: Boolean) = if (isMovie) "movies" else "shows"
    }
}
