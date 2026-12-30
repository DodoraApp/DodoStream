package app.dodora.dodostream.core.model

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.nullable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.time.Instant

/** The optional block that marks a title as a collection and describes where its titles come from. */
@Serializable
data class CollectionBlock(
    val items: List<MetaPreview> = emptyList(),
    val sources: List<CollectionSource> = emptyList(),
    val layout: CollectionLayout? = null,
    val showAll: Boolean? = true,
    val merge: CollectionMerge? = null,
    val shuffle: Boolean? = null,
) {
    val effectiveLayout: CollectionLayout get() = layout ?: CollectionLayout.Tabs
}

@Serializable
data class CollectionSource(
    val type: String,
    val catalogId: String,
    val genre: String? = null,
    val addonId: String? = null,
    val name: String? = null,
)

@Serializable
enum class CollectionLayout {
    @SerialName("tabs")
    Tabs,

    @SerialName("rows")
    Rows,
}

@Serializable
enum class CollectionMerge {
    @SerialName("sequential")
    Sequential,

    @SerialName("interleaved")
    Interleaved,
}

/** Whether [type] marks a collection, whatever case the add-on uses. */
fun isCollectionType(type: String): Boolean = type.equals("collection", ignoreCase = true)

/** A collection is present even when its block is empty; the type alone also marks it. */
val MetaPreview.isCollection: Boolean
    get() = collection != null || isCollectionType(type)

/** A collection is present even when its block is empty; the type alone also marks it. */
val MetaDetail.isCollection: Boolean
    get() = collection != null || isCollectionType(type)

/** The older movie form, recognized only with provenance from a catalog whose identity names collections. */
fun MetaDetail.olderCollectionBlock(fromCollectionCatalog: Boolean): CollectionBlock? {
    if (!fromCollectionCatalog || collection != null || !type.equals("movie", ignoreCase = true)) return null
    val items =
        videos.orEmpty().mapNotNull { video ->
            if (video.id.isBlank() || video.id == id) {
                null
            } else {
                MetaPreview(
                    id = video.id,
                    type = "movie",
                    name = video.title.ifBlank { video.name.orEmpty() }.ifBlank { video.id },
                    poster = video.thumbnail,
                    description = video.overview,
                    releaseInfo = video.released.asReleaseInfo(),
                )
            }
        }
    return CollectionBlock(items = items).takeIf { items.isNotEmpty() }
}

/** ISO release dates become the year cards show; other add-on values stay as they are. */
private fun String?.asReleaseInfo(): String? {
    val text = this?.trim() ?: return null
    val releasedAt = Instant.parseOrNull(text) ?: Instant.parseOrNull("${text}T00:00:00Z")
    return releasedAt?.let { CalendarDay.of(it.toEpochMilliseconds()).year.toString() } ?: this
}

/** Reads the optional block without letting a wrong value take the title or another field with it. */
object CollectionBlockSerializer : KSerializer<CollectionBlock?> {
    private val delegate = CollectionBlock.serializer().nullable
    override val descriptor: SerialDescriptor = delegate.descriptor

    override fun deserialize(decoder: Decoder): CollectionBlock? {
        val obj = (decoder as JsonDecoder).decodeJsonElement() as? JsonObject ?: return null
        return CollectionBlock(
            items = (obj["items"] as? JsonArray)?.mapNotNull(::decodePreview)?.filter { it.id.isNotBlank() }.orEmpty(),
            sources = (obj["sources"] as? JsonArray)?.mapNotNull(::decodeSource).orEmpty(),
            layout =
                when (obj.string("layout")) {
                    "tabs" -> CollectionLayout.Tabs
                    "rows" -> CollectionLayout.Rows
                    else -> null
                },
            showAll = if ("showAll" in obj) obj.boolean("showAll") else true,
            merge =
                when (obj.string("merge")) {
                    "sequential" -> CollectionMerge.Sequential
                    "interleaved" -> CollectionMerge.Interleaved
                    else -> null
                },
            shuffle = obj.boolean("shuffle"),
        )
    }

    override fun serialize(
        encoder: Encoder,
        value: CollectionBlock?,
    ) {
        (encoder as JsonEncoder).encodeSerializableValue(delegate, value)
    }
}

private fun decodeSource(element: JsonElement): CollectionSource? {
    val obj = element as? JsonObject ?: return null
    val type = obj.string("type")?.takeIf { it.isNotBlank() } ?: return null
    val catalogId = obj.string("catalogId")?.takeIf { it.isNotBlank() } ?: return null
    return CollectionSource(
        type = type,
        catalogId = catalogId,
        genre = obj.string("genre"),
        addonId = obj.string("addonId"),
        name = obj.string("name"),
    )
}

/** The same field-by-field recovery as catalog and metadata answers, also for collections nested in items. */
private fun decodePreview(element: JsonElement): MetaPreview? {
    val obj = element as? JsonObject ?: return null
    return runCatching { DodoJson.decodeFromJsonElement(MetaPreview.serializer(), obj) }.getOrElse {
        val fitting =
            obj.filter { (name, value) ->
                runCatching {
                    DodoJson.decodeFromJsonElement(MetaPreview.serializer(), JsonObject(mapOf(name to value)))
                }.isSuccess
            }
        runCatching { DodoJson.decodeFromJsonElement(MetaPreview.serializer(), JsonObject(fitting)) }.getOrNull()
    }
}

private fun JsonObject.string(name: String): String? = (this[name] as? JsonPrimitive)?.takeIf { it.isString }?.content

private fun JsonObject.boolean(name: String): Boolean? =
    (this[name] as? JsonPrimitive)
        ?.takeIf { !it.isString }
        ?.content
        ?.toBooleanStrictOrNull()
