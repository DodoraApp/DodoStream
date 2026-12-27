package app.dodora.dodostream.core.data.intro

import app.dodora.dodostream.core.data.cache.AddonQuery
import app.dodora.dodostream.core.data.cache.CachePolicy
import app.dodora.dodostream.core.data.cache.Cached
import app.dodora.dodostream.core.data.cache.ResponseCache
import app.dodora.dodostream.core.data.catalog.DetailsStore
import app.dodora.dodostream.core.data.db.UserStore
import app.dodora.dodostream.core.data.request.AddonRequest
import app.dodora.dodostream.core.data.request.Importance
import app.dodora.dodostream.core.data.request.RequestKind
import app.dodora.dodostream.core.model.DodoJson
import app.dodora.dodostream.core.model.EpisodeKey
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.TitleId
import app.dodora.dodostream.core.model.chapters.ChapterKind
import app.dodora.dodostream.core.model.chapters.TimedPart
import app.dodora.dodostream.core.model.library.AnimeBlock
import app.dodora.dodostream.core.model.library.ExternalId
import app.dodora.dodostream.core.model.library.IdScope
import app.dodora.dodostream.core.model.library.IdSource
import app.dodora.dodostream.core.model.library.blockOf
import app.dodora.dodostream.core.model.library.externalIdOf
import app.dodora.dodostream.core.model.library.isAnime
import kotlinx.coroutines.flow.first
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.decodeFromJsonElement
import kotlin.math.roundToLong
import kotlin.time.Duration.Companion.days

/** An episode as its add-on names it. */
data class AskedEpisode(
    val title: TitleId,
    val episode: EpisodeKey,
    val contentId: String,
    val videoId: String,
    val season: Int?,
    val number: Int?,
)

/**
 * When recap, opening and ending of an anime episode play, as [AniSkip](https://aniskip.com) knows it. AniSkip counts by
 * MyAnimeList, so [ARM](https://arm.haglund.dev) translates the ID of the title first. ARM learns that ID; AniSkip learns
 * the one of MyAnimeList, the number of the episode and the length of the file. Both answers stay on the disk.
 */
class AniSkipStore(
    private val store: UserStore,
    private val cache: ResponseCache,
    private val details: DetailsStore,
) {
    /** By its ID or by what the add-ons say. Neither service is asked for it. */
    suspend fun isAnime(
        profile: ProfileId,
        type: String,
        contentId: String,
        title: TitleId,
    ): Boolean =
        blockIds(title, contentId).isNotEmpty() ||
            details
                .details(profile, type, contentId, Importance.Opened)
                .first { it.settled }
                .merged
                ?.isAnime == true

    /** Empty if nobody knows anything, nobody answers, or it is not certain which anime the episode belongs to. */
    suspend fun parts(
        asked: AskedEpisode,
        durationMs: Long,
    ): List<TimedPart> {
        val (id, number) = malEpisode(asked) ?: return emptyList()
        return ask(skipTimes(id, number, durationMs)).orEmpty()
    }

    private suspend fun malEpisode(asked: AskedEpisode): Pair<Long, Int>? {
        val block = blockIds(asked.title, asked.contentId).firstOrNull()
        if (block != null) {
            // A block has one season. An add-on that lists more under its ID counts in its own way.
            val number = asked.number?.takeIf { asked.season == null || asked.season == 1 } ?: return null
            val id = if (block.source == IdSource.Mal) block.value.toLongOrNull() else ask(malId(block))
            return id?.let { it to number }
        }
        val place = store.imdbPlace(asked.title, asked.episode, asked.contentId, asked.videoId) ?: return null
        return ask(blocks(place.series))?.blockOf(place.season)?.let { it to place.number }
    }

    /** The IDs that mean one broadcast block, the one of MyAnimeList first. */
    private suspend fun blockIds(
        title: TitleId,
        contentId: String,
    ): List<ExternalId> {
        val known =
            store.read {
                titleQueriesQueries
                    .aliasesOfTitle(title.value) { source, value -> ExternalId(IdSource.of(source), value) }
                    .executeAsList()
            }
        return (known + listOfNotNull(externalIdOf(contentId)))
            .filter { it.source.scope == IdScope.Block }
            .sortedBy { BlockSources.indexOf(it.source) }
    }

    private suspend fun <T : Any> ask(query: AddonQuery<T>): T? =
        (cache.observe(query, Importance.Opened).first { it.settled } as? Cached.Found)?.value

    @Serializable
    private class ArmEntry(
        @SerialName("myanimelist") val malId: Long? = null,
        @SerialName("thetvdb-season") val season: Int? = null,
        val media: String? = null,
    )

    @Serializable
    private class SkipAnswer(
        val results: List<Part> = emptyList(),
    ) {
        @Serializable
        class Part(
            val interval: Interval,
            val skipType: String,
            val episodeLength: Double,
        )

        @Serializable
        class Interval(
            val startTime: Double,
            val endTime: Double,
        )
    }

    companion object {
        const val ARM_URL = "https://arm.haglund.dev/api/v2"
        const val URL = "https://api.aniskip.com/v2"

        private val BlockSources = listOf(IdSource.Mal, IdSource.Kitsu, IdSource.AniList, IdSource.AniDb)

        private fun malId(id: ExternalId) =
            AddonQuery(
                request = AddonRequest(ARM_URL, RequestKind.AnimeIds, "/ids?source=${id.source.key}&id=${id.value}&include=myanimelist"),
                policy = { CachePolicy.AnimeIds },
                nothingFound = 3.days,
            ) { DodoJson.decodeFromJsonElement<ArmEntry>(it).malId }

        private fun blocks(imdbId: String) =
            AddonQuery(
                request =
                    AddonRequest(ARM_URL, RequestKind.AnimeIds, "/imdb?id=$imdbId&include=myanimelist,thetvdb-season,media"),
                policy = { CachePolicy.AnimeIds },
                nothingFound = 3.days,
                isList = true,
            ) { answer ->
                DodoJson
                    .decodeFromJsonElement<List<ArmEntry>>(answer.getValue(AddonQuery.LIST))
                    .map { AnimeBlock(it.malId, it.season, it.media) }
                    .ifEmpty { null }
            }

        /** The server leaves out times of files with a very different length. */
        private fun skipTimes(
            malId: Long,
            number: Int,
            durationMs: Long,
        ) = AddonQuery(
            request =
                AddonRequest(
                    URL,
                    RequestKind.SkipTimes,
                    "/skip-times/$malId/$number?types=op&types=ed&types=recap&episodeLength=${(durationMs / MILLIS).roundToLong()}",
                ),
            policy = { CachePolicy.Intro },
            // For a new episode somebody enters them soon.
            nothingFound = 1.days,
        ) { answer ->
            DodoJson
                .decodeFromJsonElement<SkipAnswer>(answer)
                .results
                .mapNotNull { part ->
                    val kind = Kinds[part.skipType] ?: return@mapNotNull null
                    TimedPart(kind, part.interval.startTime.millis(), part.interval.endTime.millis(), part.episodeLength.millis())
                }.ifEmpty { null }
        }

        /** An opening or ending over scenes of the story (`mixed-op`, `mixed-ed`) is not asked for: nobody should miss it. */
        private val Kinds = mapOf("op" to ChapterKind.Intro, "ed" to ChapterKind.Credits, "recap" to ChapterKind.Recap)

        private const val MILLIS = 1_000.0

        private fun Double.millis() = (this * MILLIS).roundToLong()
    }
}
