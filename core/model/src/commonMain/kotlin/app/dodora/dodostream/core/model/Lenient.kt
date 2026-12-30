package app.dodora.dodostream.core.model

import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.nullable
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull

/** Reads what fits and counts the rest as absent, so that a wrong value never takes the title with it. */
abstract class LenientSerializer<T : Any>(
    serializer: KSerializer<T>,
    private val read: (JsonElement) -> T?,
) : KSerializer<T?> {
    private val delegate = serializer.nullable
    override val descriptor: SerialDescriptor = delegate.descriptor

    override fun deserialize(decoder: Decoder): T? = read((decoder as JsonDecoder).decodeJsonElement())

    override fun serialize(
        encoder: Encoder,
        value: T?,
    ) = encoder.encodeSerializableValue(delegate, value)
}

/** The entries of an array that [read] understands. Null if there are none. */
internal fun <T : Any> JsonElement?.listOfFitting(read: (JsonElement) -> T?): List<T>? =
    (this as? JsonArray)?.mapNotNull(read)?.ifEmpty { null }

/** A string that says something. */
internal fun JsonElement?.text(): String? = (this as? JsonPrimitive)?.takeIf { it.isString }?.content?.ifBlank { null }

private fun JsonElement?.textOrNumber(): String? = text() ?: (this as? JsonPrimitive)?.content?.takeIf { it.toDoubleOrNull() != null }

private fun JsonElement?.number(): Double? = textOrNumber()?.toDoubleOrNull()

object LenientText : LenientSerializer<String>(String.serializer(), { it.text() })

object LenientFlag : LenientSerializer<Boolean>(
    Boolean.serializer(),
    { element -> (element as? JsonPrimitive)?.takeUnless { it.isString }?.booleanOrNull },
)

object LenientNumber : LenientSerializer<Double>(Double.serializer(), { it.number() })

object LenientTexts : LenientSerializer<List<String>>(ListSerializer(String.serializer()), { list -> list.listOfFitting { it.text() } })

/** IDs by provider, as strings or numbers. Add-ons write 0 for an ID they do not have. */
object LenientIds : LenientSerializer<Map<String, String>>(
    MapSerializer(String.serializer(), String.serializer()),
    { element ->
        (element as? JsonObject)
            ?.mapNotNull { (provider, value) -> value.textOrNumber()?.takeIf { it != "0" }?.let { provider to it } }
            ?.toMap()
            ?.ifEmpty { null }
    },
)

object LenientRatings : LenientSerializer<List<MetaRating>>(
    ListSerializer(MetaRating.serializer()),
    { list ->
        list.listOfFitting { element ->
            val rating = element as? JsonObject
            val source = rating?.get("source").text()
            val value = rating?.get("value").number()
            if (source == null || value == null) null else MetaRating(source, value, rating?.get("scale").number())
        }
    },
)

object LenientPeople : LenientSerializer<List<MetaPerson>>(
    ListSerializer(MetaPerson.serializer()),
    { list ->
        list.listOfFitting { element ->
            val person = element as? JsonObject
            val name = person?.get("name").text()
            val role = person?.get("role").text()?.let { sent -> PersonRole.entries.find { it.name.equals(sent, ignoreCase = true) } }
            if (name == null || role == null) {
                null
            } else {
                MetaPerson(name, role, person?.get("character").text(), person?.get("photo").text(), person?.get("id").textOrNumber())
            }
        }
    },
)

object LenientSeasons : LenientSerializer<List<MetaSeason>>(
    ListSerializer(MetaSeason.serializer()),
    { list ->
        list.listOfFitting { element ->
            val season = element as? JsonObject
            season?.get("season").textOrNumber()?.toIntOrNull()?.let {
                MetaSeason(it, season?.get("name").text(), season?.get("overview").text(), season?.get("poster").text())
            }
        }
    },
)

/** Not part of the protocol: what many add-ons put into `app_extras`. */
object LenientAppExtras : LenientSerializer<AppExtras>(
    AppExtras.serializer(),
    { element ->
        (element as? JsonObject)?.let { extras ->
            AppExtras(
                cast = extras["cast"].castMembers(),
                directors = extras["directors"].castMembers(),
                writers = extras["writers"].castMembers(),
                certification = extras["certification"].text(),
                seasonPosters = extras["seasonPosters"].seasonPosters(),
            ).takeIf { it != AppExtras() }
        }
    },
)

private fun JsonElement?.castMembers(): List<CastMember>? =
    listOfFitting { element ->
        val member = element as? JsonObject
        member?.get("name").text()?.let { CastMember(it, member?.get("character").text(), member?.get("photo").text()) }
    }

/** How a list would be numbered is unknown, so only an object with season numbers as its keys counts. */
private fun JsonElement?.seasonPosters(): Map<Int, String>? =
    (this as? JsonObject)
        ?.mapNotNull { (season, poster) -> season.toIntOrNull()?.let { number -> poster.text()?.let { number to it } } }
        ?.toMap()
        ?.ifEmpty { null }

/** Also in the form of a stream. */
object LenientTrailers : LenientSerializer<List<MetaTrailer>>(
    ListSerializer(MetaTrailer.serializer()),
    { list ->
        list.listOfFitting { element ->
            val trailer = element as? JsonObject
            val source = listOf("source", "ytId", "url", "externalUrl").firstNotNullOfOrNull { trailer?.get(it).text() }
            source?.let {
                MetaTrailer(it, trailer?.get("type").text(), trailer?.get("name").text() ?: trailer?.get("title").text())
            }
        }
    },
)
