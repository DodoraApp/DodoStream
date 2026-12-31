package app.dodora.dodostream.core.data.stremio

import app.dodora.dodostream.core.data.cache.AddonQuery
import app.dodora.dodostream.core.data.cache.CachePolicy
import app.dodora.dodostream.core.data.cache.Look
import app.dodora.dodostream.core.data.request.AddonRequest
import app.dodora.dodostream.core.data.request.RequestKind
import app.dodora.dodostream.core.model.DodoJson
import app.dodora.dodostream.core.model.MetaDetail
import app.dodora.dodostream.core.model.MetaPreview
import app.dodora.dodostream.core.model.MetaVideo
import app.dodora.dodostream.core.model.Stream
import app.dodora.dodostream.core.model.Subtitle
import app.dodora.dodostream.core.model.baseType
import app.dodora.dodostream.core.model.library.externalIdOf
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

/** What a Stremio add-on can be asked. One unusable entry or field of an answer never takes the others with it. */
object StremioQueries {
    /** One page. [extra] holds `skip`, `genre` or `search`. */
    fun catalog(
        manifestUrl: String,
        type: String,
        id: String,
        extra: Map<String, String> = emptyMap(),
    ): AddonQuery<List<MetaPreview>> {
        val search = "search" in extra
        val policy = if (search) CachePolicy.Search else CachePolicy.Catalog
        return AddonQuery(
            request = request(manifestUrl, if (search) RequestKind.Search else RequestKind.Catalog, "catalog", type, id, extra),
            policy = { policy },
            nothingFound = policy.bounds.start,
        ) { answer ->
            answer.entries("metas", MetaPreview.serializer()).filter { it.id.isNotBlank() }.map { meta ->
                if (meta.type.isBlank()) meta.copy(type = type) else meta
            }
        }
    }

    fun meta(
        manifestUrl: String,
        type: String,
        id: String,
    ): AddonQuery<MetaDetail> =
        AddonQuery(
            request = request(manifestUrl, RequestKind.Meta, "meta", type, id),
            policy = ::policyOf,
            nothingFound = 1.hours,
            look = { meta -> lookOf(meta, id) },
        ) { answer ->
            val meta = answer["meta"]
            when {
                // Some add-ons say it this way that they do not know a title.
                meta == null || meta == JsonNull || (meta as? JsonObject)?.isEmpty() == true -> {
                    null
                }

                meta !is JsonObject -> {
                    throw SerializationException("The metadata is no object")
                }

                else -> {
                    val answered = (meta["id"] as? JsonPrimitive)?.contentOrNull.orEmpty()
                    if (isAnotherTitle(id, answered)) throw SerializationException("The metadata is about another title")
                    val videos = if (meta["videos"] is JsonArray) meta.entries("videos", MetaVideo.serializer()) else null
                    val detail = decodeWhatFits(MetaDetail.serializer(), JsonObject(meta - "videos"))
                    detail.copy(
                        id = detail.id.ifBlank { id },
                        type = detail.type.ifBlank { type },
                        videos = videos?.filter { it.id.isNotBlank() },
                    )
                }
            }
        }

    /** In the order of the add-on. Only in memory, because links expire and may hold personal keys. */
    fun streams(
        manifestUrl: String,
        type: String,
        id: String,
    ): AddonQuery<List<Stream>> =
        AddonQuery(
            request = request(manifestUrl, RequestKind.Streams, "stream", type, id),
            policy = { CachePolicy.Streams },
            nothingFound = 1.minutes,
            onDisk = false,
        ) { answer ->
            answer.entries("streams", Stream.serializer()).filter { stream ->
                listOf(stream.url, stream.infoHash, stream.ytId, stream.externalUrl).any { !it.isNullOrBlank() }
            }
        }

    /** Only in memory, like streams, whose links they share. [extra] holds `videoHash`, `videoSize` or `filename`. */
    fun subtitles(
        manifestUrl: String,
        type: String,
        id: String,
        extra: Map<String, String> = emptyMap(),
    ): AddonQuery<List<Subtitle>> =
        AddonQuery(
            request = request(manifestUrl, RequestKind.Subtitles, "subtitles", type, id, extra),
            policy = { CachePolicy.Subtitles },
            nothingFound = CachePolicy.Subtitles.fresh,
            onDisk = false,
        ) { answer -> answer.entries("subtitles", Subtitle.serializer()).filter { it.url.isNotBlank() } }

    /** Only IDs of the same database can be compared: an add-on may answer with the ID of another one. */
    private fun isAnotherTitle(
        asked: String,
        answered: String,
    ): Boolean {
        val one = externalIdOf(asked) ?: return false
        val other = externalIdOf(answered) ?: return false
        return one.source == other.source && one.value != other.value
    }

    /** Null for an answer with the ID of another database: several seasons of an anime may be one show there. */
    private fun lookOf(
        meta: MetaDetail,
        asked: String,
    ): Look? =
        Look(meta.name, meta.description, meta.poster)
            .takeIf { meta.name.isNotBlank() && (meta.id == asked || externalIdOf(meta.id) == null) }

    private fun policyOf(meta: MetaDetail): CachePolicy =
        when {
            baseType(meta.type) == "tv" -> CachePolicy.Programme
            baseType(meta.type) in setOf("movie", "film") -> CachePolicy.Finished
            meta.status?.lowercase() in ENDED || meta.releaseInfo.orEmpty().trim().matches(CLOSED_YEARS) -> CachePolicy.Finished
            else -> CachePolicy.RunningSeries
        }

    private fun request(
        manifestUrl: String,
        kind: RequestKind,
        resource: String,
        type: String,
        id: String,
        extra: Map<String, String> = emptyMap(),
    ): AddonRequest {
        val more = extra.entries.joinToString("&") { (name, value) -> "$name=${encode(value)}" }
        val path = listOf(resource, encode(type, ":"), encode(id, ":"), more).filter { it.isNotEmpty() }
        return AddonRequest(manifestUrl, kind, path.joinToString("/", prefix = "/", postfix = ".json"))
    }

    /** Like `encodeURIComponent` in JavaScript, which add-ons expect. [also] stays readable, as in `tt1:2:3`. */
    private fun encode(
        value: String,
        also: String = "",
    ): String =
        buildString {
            for (byte in value.encodeToByteArray()) {
                val char = (byte.toInt() and 0xff).toChar()
                if (char in 'a'..'z' || char in 'A'..'Z' || char in '0'..'9' || char in "-_.!~*'()" || char in also) {
                    append(char)
                } else {
                    append('%').append(char.code.toString(16).uppercase().padStart(2, '0'))
                }
            }
        }

    /** The usable entries of the list [name]. A missing list is an unreadable answer, an empty one is an answer. */
    private fun <T> JsonObject.entries(
        name: String,
        serializer: DeserializationStrategy<T>,
    ): List<T> {
        val list = this[name] as? JsonArray ?: throw SerializationException("The answer has no list of $name")
        return list.filterIsInstance<JsonObject>().map { decodeWhatFits(serializer, it) }
    }

    /** Leaves out fields of the wrong type. Every field of the add-on's types has a default. */
    private fun <T> decodeWhatFits(
        serializer: DeserializationStrategy<T>,
        entry: JsonObject,
    ): T =
        try {
            DodoJson.decodeFromJsonElement(serializer, entry)
        } catch (_: SerializationException) {
            DodoJson.decodeFromJsonElement(serializer, JsonObject(entry.filter { (name, value) -> fits(serializer, name, value) }))
        }

    private fun fits(
        serializer: DeserializationStrategy<*>,
        name: String,
        value: JsonElement,
    ): Boolean = runCatching { DodoJson.decodeFromJsonElement(serializer, JsonObject(mapOf(name to value))) }.isSuccess

    private val ENDED = setOf("ended", "canceled", "cancelled")

    /** `2008-2013`, but not `2008-`, which is still running. */
    private val CLOSED_YEARS = Regex("""\d{4}\s*[-–]\s*\d{4}""")
}
