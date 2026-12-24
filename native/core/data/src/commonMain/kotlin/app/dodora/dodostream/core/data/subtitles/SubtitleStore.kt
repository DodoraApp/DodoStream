package app.dodora.dodostream.core.data.subtitles

import app.dodora.dodostream.core.data.addons.AddonStore
import app.dodora.dodostream.core.data.addons.InstalledAddon
import app.dodora.dodostream.core.data.cache.Cached
import app.dodora.dodostream.core.data.cache.ResponseCache
import app.dodora.dodostream.core.data.request.Importance
import app.dodora.dodostream.core.data.streams.VideoRequest
import app.dodora.dodostream.core.data.stremio.StremioQueries
import app.dodora.dodostream.core.model.AddonId
import app.dodora.dodostream.core.model.Subtitle
import app.dodora.dodostream.core.model.supportsResource
import app.dodora.dodostream.core.model.tracks.SubtitleOption
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/** A video and the file that plays. What is known about the file helps an add-on to find subtitles that fit. */
data class SubtitleRequest(
    val video: VideoRequest,
    val videoHash: String? = null,
    val videoSize: Long? = null,
    val filename: String? = null,
) {
    internal val extra: Map<String, String>
        get() =
            buildMap {
                videoHash?.takeIf { it.isNotBlank() }?.let { put("videoHash", it) }
                videoSize?.takeIf { it > 0 }?.let { put("videoSize", it.toString()) }
                filename?.takeIf { it.isNotBlank() }?.let { put("filename", it) }
            }
}

/** The place of one add-on in the list of subtitles. */
data class AddonSubtitles(
    val addon: AddonId,
    val name: String,
    val answer: Cached<List<SubtitleOption>>,
) {
    val options: List<SubtitleOption> get() = (answer as? Cached.Found)?.value.orEmpty()
}

/** Everything to choose from: [known] is in the file or came with the stream. An add-on may send a file a second time. */
fun allSubtitles(
    known: List<SubtitleOption>,
    addons: List<AddonSubtitles>,
): List<SubtitleOption> =
    (known + addons.flatMap { it.options })
        .distinctBy { it.key }
        .distinctBy { (it.source as? SubtitleOption.Source.Addon)?.address ?: it.key }

/**
 * The subtitles that the add-ons have for a video.
 *
 * Nothing is asked for until somebody collects [subtitles]: when `startSubtitles` says so, or when the panel opens. Then
 * every add-on with subtitles gets one request for each file that plays. The answers stay in memory longer than a film
 * lasts, so collecting again is free. Only "Try again", and an add-on that failed while somebody still collects, cost
 * another one.
 */
class SubtitleStore(
    private val addons: AddonStore,
    private val cache: ResponseCache,
) {
    /** Every active add-on with subtitles for the video from the start, in the user's order. Each one fills its own place. */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun subtitles(request: SubtitleRequest): Flow<List<AddonSubtitles>> =
        asked(request.video)
            .flatMapLatest { asked ->
                if (asked.isEmpty()) return@flatMapLatest flowOf(emptyList())
                combine(
                    asked.map { addon ->
                        cache.observe(query(addon, request), Importance.Opened).map { addon.place(it) }
                    },
                ) { it.asList() }
            }.distinctUntilChanged()

    /** "Try again" for one add-on. */
    suspend fun retry(
        video: VideoRequest,
        addon: AddonId,
    ) {
        asked(video).first().find { it.id == addon }?.let { cache.retry(it.url) }
    }

    private class Asked(
        val id: AddonId,
        val url: String,
        val name: String,
    ) {
        fun place(answer: Cached<List<Subtitle>>) =
            AddonSubtitles(
                addon = id,
                name = name,
                answer =
                    when (answer) {
                        is Cached.Found -> Cached.Found(SubtitleOption.fromAddon(id, name, answer.value), answer.refreshing, answer.error)
                        is Cached.Failed -> answer
                        Cached.Loading -> Cached.Loading
                        Cached.NothingFound -> Cached.NothingFound
                    },
            )

        // A manifest that is renewed asks nobody again.
        override fun equals(other: Any?) = other is Asked && id == other.id && url == other.url && name == other.name

        override fun hashCode() = id.hashCode()
    }

    private fun asked(video: VideoRequest): Flow<List<Asked>> =
        addons
            .addons(video.profile)
            .map { list -> list.filter { it.knows(video) }.map { Asked(it.id, it.url, it.manifest.name) } }
            .distinctUntilChanged()

    private fun InstalledAddon.knows(video: VideoRequest) = manifest.supportsResource("subtitles", video.type, video.videoId)

    private fun query(
        addon: Asked,
        request: SubtitleRequest,
    ) = StremioQueries.subtitles(addon.url, request.video.type, request.video.videoId, request.extra)
}
