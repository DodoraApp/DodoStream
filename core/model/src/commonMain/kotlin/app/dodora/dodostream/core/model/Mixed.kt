package app.dodora.dodostream.core.model

import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.nullable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.serializer

/** A string, or the unchanged text of a JSON number. Other JSON values are absent. */
object TextOrNumberSerializer : KSerializer<String?> {
    override val descriptor: SerialDescriptor = serializer<String>().nullable.descriptor

    override fun deserialize(decoder: Decoder): String? = (decoder as JsonDecoder).decodeJsonElement().textOrNumberOrNull()

    override fun serialize(
        encoder: Encoder,
        value: String?,
    ) {
        encoder.encodeSerializableValue(serializer<String>().nullable, value)
    }
}

/** A number, or numeric text, as a double. Other JSON values and non-numeric text are absent. */
object DoubleTextOrNumberSerializer : KSerializer<Double?> {
    override val descriptor: SerialDescriptor = serializer<Double>().nullable.descriptor

    override fun deserialize(decoder: Decoder): Double? =
        (decoder as JsonDecoder).decodeJsonElement().textOrNumberOrNull()?.toDoubleOrNull()

    override fun serialize(
        encoder: Encoder,
        value: Double?,
    ) {
        encoder.encodeSerializableValue(serializer<Double>().nullable, value)
    }
}

/** Provider IDs of either strings or numbers; entries of any other type are left out one by one. */
object ProviderIdsSerializer : KSerializer<Map<String, String>?> {
    private val mapSerializer = MapSerializer(serializer<String>(), serializer<String>())
    override val descriptor: SerialDescriptor = mapSerializer.nullable.descriptor

    override fun deserialize(decoder: Decoder): Map<String, String>? {
        val obj = (decoder as JsonDecoder).decodeJsonElement() as? JsonObject ?: return null
        return buildMap {
            for ((provider, value) in obj) {
                value.textOrNumberOrNull()?.let { put(provider, it) }
            }
        }
    }

    override fun serialize(
        encoder: Encoder,
        value: Map<String, String>?,
    ) {
        encoder.encodeSerializableValue(mapSerializer.nullable, value)
    }
}

private fun JsonElement.textOrNumberOrNull(): String? =
    (this as? JsonPrimitive)
        ?.takeIf { it.isString || it.content.toDoubleOrNull() != null }
        ?.content
