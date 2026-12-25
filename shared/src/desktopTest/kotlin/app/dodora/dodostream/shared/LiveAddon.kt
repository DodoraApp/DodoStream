package app.dodora.dodostream.shared

import app.dodora.dodostream.core.data.testing.AddonReply
import app.dodora.dodostream.core.data.testing.ScriptedAddon
import app.dodora.dodostream.core.model.DodoJson
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

/** Two invented channels with two streams. */
internal object LiveAddon {
    const val CARD = "home-1-tv-channels-kestrel"
    const val RECORDING_CARD = "home-1-tv-channels-recording"
    const val FIRST = "https://files.test/kestrel"
    const val SECOND = "https://files.test/kestrel-backup"
    private const val CHANNEL = """{"id":"kestrel","type":"tv","name":"Kestrel One","posterShape":"square"}"""
    private const val RECORDING = """{"id":"recording","type":"tv","name":"Kestrel Recording","posterShape":"square"}"""
    private const val RECORDING_DETAILS =
        """{"id":"recording","type":"tv","name":"Kestrel Recording","posterShape":"square","behaviorHints":{"isLive":false}}"""
    private val manifest =
        DodoJson
            .parseToJsonElement(
                """{"id":"test.air","name":"On Air","version":"1.0.0","types":["tv"],"resources":["catalog","meta","stream"],
                "catalogs":[{"type":"tv","id":"channels","name":"Channels"}]}""",
            ).jsonObject

    fun addon() =
        ScriptedAddon("air", manifest) { call ->
            when (call.resource) {
                "manifest" -> AddonReply.Json(manifest.toString())
                "catalog" -> AddonReply.Json("""{"metas":[$CHANNEL,$RECORDING]}""")
                "meta" -> AddonReply.Json("""{"meta":${if (call.id == "recording") RECORDING_DETAILS else CHANNEL}}""")
                "stream" -> AddonReply.Json(streams())
                else -> AddonReply.Status(404)
            }
        }

    private fun streams() =
        buildJsonObject {
            putJsonArray("streams") {
                listOf("Main line" to FIRST, "Backup line" to SECOND).forEach { (name, url) ->
                    add(
                        buildJsonObject {
                            put("name", name)
                            put("url", url)
                        },
                    )
                }
            }
        }.toString()
}
