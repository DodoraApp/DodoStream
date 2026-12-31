package app.dodora.dodostream.core.data.streams

import app.dodora.dodostream.core.data.addons.AddonStore
import app.dodora.dodostream.core.data.addons.InstalledAddon
import app.dodora.dodostream.core.data.cache.Cached
import app.dodora.dodostream.core.data.cache.ResponseCache
import app.dodora.dodostream.core.data.db.UserStore
import app.dodora.dodostream.core.data.db.user.Stream_choice
import app.dodora.dodostream.core.data.playback.PlayedStream
import app.dodora.dodostream.core.data.request.Importance
import app.dodora.dodostream.core.data.stremio.StremioQueries
import app.dodora.dodostream.core.model.AddonId
import app.dodora.dodostream.core.model.DodoJson
import app.dodora.dodostream.core.model.EpisodeKey
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.Stream
import app.dodora.dodostream.core.model.TitleId
import app.dodora.dodostream.core.model.attempts.RememberedStream
import app.dodora.dodostream.core.model.attempts.StreamFile
import app.dodora.dodostream.core.model.attempts.StreamKey
import app.dodora.dodostream.core.model.attempts.StreamLink
import app.dodora.dodostream.core.model.attempts.StreamOption
import app.dodora.dodostream.core.model.streams.ListedStream
import app.dodora.dodostream.core.model.streams.StreamFilter
import app.dodora.dodostream.core.model.streams.StreamSort
import app.dodora.dodostream.core.model.supportsResource
import co.touchlab.kermit.Logger
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer

/** One video as an add-on knows it. */
data class VideoRequest(
    val profile: ProfileId,
    val type: String,
    val videoId: String,
)

/** The place of one add-on in the list of streams. */
data class AddonStreams(
    val addon: AddonId,
    val name: String,
    val answer: Cached<List<Stream>>,
)

/** What played last: this video, and another one of the same series. */
data class RememberedStreams(
    val forVideo: RememberedStream? = null,
    val forSeries: RememberedStream? = null,
)

private val log = Logger.withTag("Streams")

/** The streams of a video: one request for each add-on, kept in memory only. */
class StreamStore(
    private val addons: AddonStore,
    private val cache: ResponseCache,
    private val store: UserStore,
) {
    /** Every add-on with streams for [video] from the start, in the user's order. Each one fills its own place. */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun streams(video: VideoRequest): Flow<List<AddonStreams>> =
        asked(video)
            .flatMapLatest { asked ->
                val places = places(video, asked)
                if (asked.isEmpty()) return@flatMapLatest flowOf(emptyList())
                val logged = mutableMapOf<AddonId, String>()
                combine(asked.map { cache.observe(query(it.url, video), Importance.Opened) }) { answers ->
                    asked.zip(answers.asList()) { addon, answer ->
                        val line = answerLine(places.getValue(addon.id), answer)
                        if (line != null && logged.put(addon.id, line) != line) log.i { line }
                        AddonStreams(addon.id, addon.name, answer)
                    }
                }
            }.distinctUntilChanged()

    /** The place of every add-on as the Add-ons page lists them, and a line about which of them are asked. */
    private suspend fun places(
        video: VideoRequest,
        asked: List<Asked>,
    ): Map<AddonId, Int> {
        val installed = addons.installed.first()
        val places = installed.mapIndexed { index, addon -> addon.id to index + 1 }.toMap()
        val ids = asked.map { it.id }.toSet()
        val (used, off) = installed.partition { video.profile in it.users }
        val (with, without) = used.map { it.id }.partition { it in ids }
        log.i { askedLine(video, with.map(places::getValue), without.map(places::getValue), off.map { places.getValue(it.id) }) }
        return places
    }

    /**
     * The streams of [video] as they were answered last, also when that answer no longer counts as fresh: the list the
     * user chose from. An add-on may name other addresses in every answer. Asks nobody.
     */
    suspend fun lastAnswers(video: VideoRequest): List<AddonStreams> =
        asked(video).first().mapNotNull { addon ->
            cache.last(query(addon.url, video))?.let { AddonStreams(addon.id, addon.name, Cached.Found(it)) }
        }

    /** The add-ons with streams for [video], in the user's order. Asks none of them. */
    suspend fun addons(video: VideoRequest): List<AddonId> = asked(video).first().map { it.id }

    /** Asks [addon] again although its answer is still fresh, because a link in it does not work. Null if that fails. */
    suspend fun renewed(
        video: VideoRequest,
        addon: AddonId,
    ): List<Stream>? {
        val url = asked(video).first().find { it.id == addon }?.url ?: return null
        return when (val answer = cache.renew(query(url, video), Importance.Opened)) {
            is Cached.Found -> answer.value.takeIf { answer.error == null }
            Cached.NothingFound -> emptyList()
            is Cached.Failed, Cached.Loading -> null
        }
    }

    suspend fun retry(
        video: VideoRequest,
        addon: AddonId,
    ) {
        asked(video).first().find { it.id == addon }?.let { cache.retry(it.url) }
    }

    suspend fun remembered(
        title: TitleId,
        episode: EpisodeKey,
    ): RememberedStreams =
        store.read {
            RememberedStreams(
                forVideo = streamQueriesQueries.streamOfVideo(title.value, episode.value).executeAsOneOrNull()?.toRemembered(),
                forSeries = streamQueriesQueries.streamOfSeries(title.value, episode.value).executeAsOneOrNull()?.toRemembered(),
            )
        }

    /** Where playback goes on, or null to begin at the start. */
    suspend fun position(
        title: TitleId,
        episode: EpisodeKey,
    ): Long? = store.read { streamQueriesQueries.positionOf(title.value, episode.value).executeAsOneOrNull() }

    /** What the recorder keeps of [listed] once it has played. */
    suspend fun played(
        video: VideoRequest,
        listed: ListedStream,
        nowMillis: Long,
    ): PlayedStream {
        val hints = listed.stream.behaviorHints
        val link = listed.option.link
        val url = asked(video).first().find { it.id == listed.key.addon }?.url
        return PlayedStream(
            addon = listed.key.addon,
            key = listed.key.value,
            bingeGroup = listed.option.bingeGroup,
            label = listed.stream.name ?: listed.stream.title,
            url = link?.url,
            headers = link?.headers?.takeIf { it.isNotEmpty() }?.let { DodoJson.encodeToString(HEADERS, it) },
            filename = hints?.filename,
            videoHash = hints?.videoHash,
            videoSize = hints?.videoSize,
            validUntil = url?.let { cache.freshUntil(query(it, video)) } ?: nowMillis,
        )
    }

    fun filter(title: TitleId): Flow<StreamFilter> =
        store
            .observe { streamQueriesQueries.streamFilter(title.value) }
            .map { rows ->
                val row = rows.firstOrNull() ?: return@map StreamFilter()
                StreamFilter(
                    addon = row.filter_addon_id?.let(::AddonId),
                    resolution = row.filter_resolution?.toInt(),
                    maxBytes = row.filter_max_bytes,
                    readyOnly = row.filter_ready == 1L,
                    service = row.filter_service?.takeIf { it.isNotBlank() },
                    source = row.filter_source?.takeIf { it.isNotBlank() },
                    maxAgeDays = row.filter_max_age_days?.toInt()?.takeIf { it > 0 },
                    maxBitsPerSecond = row.filter_max_bits?.takeIf { it > 0 },
                    sort = SORTS.entries.find { it.value == row.stream_order }?.key ?: StreamSort.AsSent,
                )
            }.distinctUntilChanged()

    suspend fun setFilter(
        title: TitleId,
        filter: StreamFilter,
    ) = store.write<Unit> {
        streamQueriesQueries.setStreamFilter(
            title = title.value,
            // No add-on has this number, which makes it NULL.
            addon = filter.addon?.value ?: 0,
            resolution = filter.resolution?.toLong(),
            maxBytes = filter.maxBytes,
            ready = 1L.takeIf { filter.readyOnly },
            service = filter.service,
            source = filter.source,
            maxAgeDays = filter.maxAgeDays?.toLong(),
            maxBits = filter.maxBitsPerSecond,
            sort = SORTS[filter.sort],
        )
    }

    private class Asked(
        val id: AddonId,
        val url: String,
        val name: String,
    ) {
        // A manifest that is renewed asks nobody again.
        override fun equals(other: Any?) = other is Asked && id == other.id && url == other.url && name == other.name

        override fun hashCode() = id.hashCode()
    }

    private fun asked(video: VideoRequest): Flow<List<Asked>> =
        addons
            .addons(video.profile)
            .map { list -> list.filter { it.knows(video) }.map { Asked(it.id, it.url, it.manifest.name) } }
            .distinctUntilChanged()

    private fun InstalledAddon.knows(video: VideoRequest) = manifest.supportsResource("stream", video.type, video.videoId)

    private fun query(
        url: String,
        video: VideoRequest,
    ) = StremioQueries.streams(url, video.type, video.videoId)
}

/** As they are stored. The order of the add-on is NULL. */
private val SORTS = mapOf(StreamSort.Largest to "largest", StreamSort.Smallest to "smallest", StreamSort.Newest to "newest")

private val HEADERS = MapSerializer(String.serializer(), String.serializer())

private fun Stream_choice.toRemembered(): RememberedStream {
    val sent = headers?.let { runCatching { DodoJson.decodeFromString(HEADERS, it) }.getOrNull() }
    return RememberedStream(
        stream =
            StreamOption(
                key = StreamKey(AddonId(addon_id), stream_key),
                link = url?.let { StreamLink(it, sent.orEmpty()) },
                bingeGroup = binge_group,
                file = filename?.let { StreamFile(it, video_size) },
            ),
        validUntil = valid_until,
    )
}
