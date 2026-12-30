package app.dodora.dodostream.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement

/** Shared Stremio JSON configuration: tolerant of extra fields and nulls across addons. */
val DodoJson: Json =
    Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
        explicitNulls = false
    }

@Serializable
data class Manifest(
    val id: String = "",
    val name: String = "",
    val description: String = "",
    val version: String = "",
    val types: List<String> = emptyList(),
    /** Short string resources or full resource objects; use [resourceEntries] to inspect both forms. */
    val resources: List<JsonElement> = emptyList(),
    val catalogs: List<ManifestCatalog> = emptyList(),
    val idPrefixes: List<String>? = null,
    val addonCatalogs: List<ManifestCatalog>? = null,
    val logo: String? = null,
    val background: String? = null,
    val behaviorHints: ManifestBehaviorHints? = null,
)

@Serializable
data class ManifestBehaviorHints(
    val configurable: Boolean? = null,
    val configurationRequired: Boolean? = null,
    /** The add-on offers peer-to-peer content such as BitTorrent; DodoStream refuses those streams and warns about it. */
    val p2p: Boolean? = null,
)

@Serializable
data class ManifestCatalog(
    val type: String = "",
    val id: String = "",
    val name: String = "",
    val extra: List<ManifestExtra>? = null,
    /** The IDs the catalog knows, for one that takes the ID of a title. */
    @Serializable(with = LenientTexts::class) val idPrefixes: List<String>? = null,
)

@Serializable
data class ManifestExtra(
    val name: String = "",
    val options: List<String>? = null,
    val isRequired: Boolean = false,
)

@Serializable
data class ManifestConfig(
    val key: String = "",
    val title: String = "",
    val type: String = "",
    val default: String? = null,
)

data class ManifestResource(
    val name: String = "",
    val types: List<String>? = null,
    val idPrefixes: List<String>? = null,
)

@Serializable
data class MetaPreview(
    val id: String = "",
    val type: String = "",
    val name: String = "",
    val poster: String? = null,
    val posterShape: String? = null,
    val background: String? = null,
    val logo: String? = null,
    val description: String? = null,
    val releaseInfo: String? = null,
    val genres: List<String>? = null,
    @Serializable(with = LenientText::class) val landscapePoster: String? = null,
    /** Sent by extended add-ons: a moving version of the poster. */
    @Serializable(with = LenientText::class) val animatedPoster: String? = null,
    // Not part of the protocol, but many add-ons send them with a catalog. They save a request for the details.
    val runtime: String? = null,
    val imdbRating: String? = null,
    val behaviorHints: MetaBehaviorHints? = null,
    @Serializable(with = CollectionBlockSerializer::class) val collection: CollectionBlock? = null,
)

@Serializable
data class MetaLink(
    val name: String = "",
    val category: String = "",
    val url: String = "",
)

@Serializable
data class CastMember(
    val name: String = "",
    val character: String? = null,
    val photo: String? = null,
)

@Serializable
data class TrailerStream(
    val title: String = "",
    val ytId: String = "",
    val lang: String? = null,
    val thumbnail: String? = null,
)

/** A trailer as extended add-ons name it: [source] is a video of YouTube or an address. */
@Serializable
data class MetaTrailer(
    val source: String,
    val type: String? = null,
    val name: String? = null,
)

@Serializable
data class AppExtras(
    val cast: List<CastMember>? = null,
    val directors: List<CastMember>? = null,
    val writers: List<CastMember>? = null,
    val certification: String? = null,
    /** Poster addresses by season number. */
    val seasonPosters: Map<Int, String>? = null,
)

@Serializable
data class MetaVideo(
    val id: String = "",
    val title: String = "",
    val name: String? = null,
    val released: String? = null,
    val thumbnail: String? = null,
    val streams: List<Stream>? = null,
    val available: Boolean? = null,
    val episode: Int? = null,
    val season: Int? = null,
    val trailer: String? = null,
    val overview: String? = null,
    /** Not part of the protocol: the show and the numbers of this episode at IMDb, named by the Kitsu add-on. */
    @SerialName("imdb_id") val imdbId: String? = null,
    val imdbSeason: Int? = null,
    val imdbEpisode: Int? = null,
    /** Not part of the protocol: the ID of this episode at TVDB, named by Cinemeta. */
    @SerialName("tvdb_id") val tvdbId: String? = null,
    // Sent by extended add-ons. A wrong value is left out on its own.
    @Serializable(with = LenientIds::class) val ids: Map<String, String>? = null,
    /** From 0 to 10. */
    @Serializable(with = LenientNumber::class) val rating: Double? = null,
    @Serializable(with = LenientFlag::class) val filler: Boolean? = null,
    @Serializable(with = LenientFlag::class) val recap: Boolean? = null,
    @Serializable(with = LenientPeople::class) val people: List<MetaPerson>? = null,
)

@Serializable
data class MetaBehaviorHints(
    /** The one video of a title without episodes. */
    val defaultVideoId: String? = null,
    val isLive: Boolean? = null,
)

/** What [source] thinks of a title, on its own [scale]. */
@Serializable
data class MetaRating(
    val source: String,
    val value: Double,
    val scale: Double? = null,
)

/** In the words of the protocol, whose case does not matter. */
enum class PersonRole { Actor, Director, Writer, Producer, Composer, Creator, GuestStar }

/** Somebody an extended add-on names with what they did. */
@Serializable
data class MetaPerson(
    val name: String,
    val role: PersonRole,
    val character: String? = null,
    val photo: String? = null,
    val id: String? = null,
)

/** What an extended add-on says about one season. */
@Serializable
data class MetaSeason(
    val season: Int,
    val name: String? = null,
    val overview: String? = null,
    val poster: String? = null,
)

@Serializable
data class MetaDetail(
    val id: String = "",
    val type: String = "",
    val name: String = "",
    val poster: String? = null,
    val posterShape: String? = null,
    val background: String? = null,
    val logo: String? = null,
    val description: String? = null,
    val releaseInfo: String? = null,
    val genres: List<String>? = null,
    val director: List<String>? = null,
    val cast: List<String>? = null,
    val imdbRating: String? = null,
    val released: String? = null,
    val links: List<MetaLink>? = null,
    val videos: List<MetaVideo>? = null,
    val runtime: String? = null,
    val language: String? = null,
    val country: String? = null,
    val awards: String? = null,
    val website: String? = null,
    val status: String? = null,
    val trailerStreams: List<TrailerStream>? = null,
    @Serializable(with = LenientText::class) val landscapePoster: String? = null,
    @Serializable(with = LenientText::class) val animatedPoster: String? = null,
    val behaviorHints: MetaBehaviorHints? = null,
    @Serializable(with = CollectionBlockSerializer::class) val collection: CollectionBlock? = null,
    @SerialName("app_extras")
    @Serializable(with = LenientAppExtras::class)
    val appExtras: AppExtras? = null,
    // Sent by extended add-ons. A wrong value is left out on its own.
    @Serializable(with = LenientIds::class) val ids: Map<String, String>? = null,
    @Serializable(with = LenientText::class) val originalTitle: String? = null,
    @Serializable(with = LenientText::class) val tagline: String? = null,
    @Serializable(with = LenientText::class) val certification: String? = null,
    @Serializable(with = LenientText::class) val certificationLocal: String? = null,
    @Serializable(with = LenientRatings::class) val ratings: List<MetaRating>? = null,
    @Serializable(with = LenientNumber::class) val criticRating: Double? = null,
    @Serializable(with = LenientTexts::class) val studios: List<String>? = null,
    @Serializable(with = LenientTexts::class) val networks: List<String>? = null,
    @Serializable(with = LenientText::class) val endDate: String? = null,
    @Serializable(with = LenientTexts::class) val airDays: List<String>? = null,
    @Serializable(with = LenientText::class) val airTime: String? = null,
    @Serializable(with = LenientPeople::class) val people: List<MetaPerson>? = null,
    @Serializable(with = LenientSeasons::class) val seasons: List<MetaSeason>? = null,
    @Serializable(with = LenientTexts::class) val countries: List<String>? = null,
    @Serializable(with = LenientTrailers::class) val trailers: List<MetaTrailer>? = null,
    // Not part of the protocol: other IDs of the same title.
    @SerialName("imdb_id") val imdbId: String? = null,
    @SerialName("moviedb_id") val tmdbId: String? = null,
    @SerialName("tvdb_id") val tvdbId: String? = null,
    @SerialName("kitsu_id") val kitsuId: String? = null,
    @SerialName("mal_id") val malId: String? = null,
    @SerialName("anilist_id") val aniListId: String? = null,
    @SerialName("anidb_id") val aniDbId: String? = null,
) {
    fun toPreview(): MetaPreview =
        MetaPreview(
            id = id,
            type = type,
            name = name,
            poster = poster,
            posterShape = posterShape,
            background = background,
            logo = logo,
            description = description,
            releaseInfo = releaseInfo,
            genres = genres,
            landscapePoster = landscapePoster,
            animatedPoster = animatedPoster,
            runtime = runtime,
            imdbRating = imdbRating,
            behaviorHints = behaviorHints,
            collection = collection,
        )
}

/** What the player must send, and may expect to get, when it opens the stream. */
@Serializable
data class ProxyHeaders(
    val request: Map<String, String>? = null,
    val response: Map<String, String>? = null,
)

@Serializable
data class StreamBehaviorHints(
    val countryWhitelist: List<String>? = null,
    val notWebReady: Boolean? = null,
    /** Streams of one group are alike, so the next episode takes the one of the same group. */
    val bingeGroup: String? = null,
    val proxyHeaders: ProxyHeaders? = null,
    val filename: String? = null,
    val videoHash: String? = null,
    val videoSize: Long? = null,
    // Sent by extended add-ons. A wrong value is left out on its own.
    @Serializable(with = LenientText::class) val service: String? = null,
    @Serializable(with = LenientFlag::class) val cached: Boolean? = null,
    @Serializable(with = LenientText::class) val indexer: String? = null,
    @Serializable(with = LenientText::class) val publishDate: String? = null,
    /** In seconds. */
    @Serializable(with = LenientNumber::class) val duration: Double? = null,
    @Serializable(with = LenientText::class) val folderName: String? = null,
)

@Serializable
data class Stream(
    val url: String? = null,
    val ytId: String? = null,
    val infoHash: String? = null,
    val fileIdx: Int? = null,
    val externalUrl: String? = null,
    val title: String? = null,
    val name: String? = null,
    val subtitles: List<Subtitle>? = null,
    val description: String? = null,
    val behaviorHints: StreamBehaviorHints? = null,
    val addonId: String? = null,
    val addonName: String? = null,
    val addonManifestUrl: String? = null,
)

@Serializable
data class Subtitle(
    val id: String = "",
    val url: String = "",
    val lang: String = "",
    // Sent by extended add-ons. A wrong value is left out on its own.
    @Serializable(with = LenientText::class) val label: String? = null,
    @Serializable(with = LenientFlag::class) val forced: Boolean? = null,
    @Serializable(with = LenientFlag::class) val hearingImpaired: Boolean? = null,
    val addonId: String? = null,
    val addonName: String? = null,
    val addonManifestUrl: String? = null,
)

@Serializable
data class CatalogResponse(
    val metas: List<MetaPreview> = emptyList(),
)

@Serializable
data class MetaResponse(
    val meta: MetaDetail,
)

@Serializable
data class StreamResponse(
    val streams: List<Stream> = emptyList(),
)

@Serializable
data class SubtitlesResponse(
    val subtitles: List<Subtitle> = emptyList(),
)
