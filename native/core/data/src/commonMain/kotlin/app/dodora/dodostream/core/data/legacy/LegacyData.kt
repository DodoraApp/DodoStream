package app.dodora.dodostream.core.data.legacy

import app.dodora.dodostream.core.model.DodoJson
import app.dodora.dodostream.core.model.Manifest
import app.dodora.dodostream.core.model.manifestAddress
import app.dodora.dodostream.core.model.profile.Avatar
import app.dodora.dodostream.core.model.profile.Pin
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull

internal class LegacyProfile(
    val key: String,
    val name: String,
    val avatar: Avatar,
    val pin: String?,
    val pinWasLonger: Boolean,
    val createdAt: Long,
    val lastUsedAt: Long,
)

/** [users] are the keys of the profiles that use it. */
internal class LegacyAddon(
    val name: String,
    val url: String,
    val manifest: String,
    val installedAt: Long,
    val users: Set<String>,
)

/** The add-ons in their order, and the names of those that cannot be taken over. */
internal class LegacyAddons(
    val taken: List<LegacyAddon>,
    val lost: List<String>,
)

/** The profiles in the order in which the old app showed them. Null when [json] is damaged. */
internal fun legacyProfiles(json: String): List<LegacyProfile>? {
    val entries = stateOf(json)?.let { it["profiles"].asObject() ?: JsonObject(emptyMap()) } ?: return null
    val sorted =
        entries
            .mapNotNull { (key, value) ->
                value.asObject()?.let { key to it }
            }.sortedByDescending { it.second.time("lastUsedAt") }
    return sorted.mapIndexed { index, (key, profile) ->
        // It took any text, but its own page asked for four to eight digits.
        val pin = profile.text("pin")?.takeIf { it.length >= Pin.LENGTH && it.all { digit -> digit in '0'..'9' } }
        LegacyProfile(
            key = key,
            name = profile.text("name")?.trim()?.ifEmpty { null } ?: "Profile ${index + 1}",
            avatar = legacyAvatar(profile.text("avatarIcon"), profile.text("avatarColor")),
            pin = pin?.take(Pin.LENGTH),
            pinWasLonger = pin != null && pin.length > Pin.LENGTH,
            createdAt = profile.time("createdAt"),
            lastUsedAt = profile.time("lastUsedAt"),
        )
    }
}

/**
 * The add-ons for [profiles], in the order of whoever watched last. The oldest versions had no choice for each profile:
 * there, everybody uses all of them. Null when [json] is damaged.
 */
internal fun legacyAddons(
    json: String,
    profiles: List<LegacyProfile>,
): LegacyAddons? {
    val state = stateOf(json) ?: return null
    val choices = state["configsByProfile"].asObject().orEmpty().mapValues { it.value.asObject().orEmpty() }
    val hasChoices = choices.values.any { it.isNotEmpty() }
    val orders = state["addonOrderByProfile"].asObject().orEmpty()
    val order = profiles.flatMap { (orders[it.key] as? JsonArray).orEmpty() }.mapNotNull { it.text() }.distinct()
    val places = order.withIndex().associate { it.value to it.index }
    val lost = mutableListOf<String>()
    val taken =
        state["addons"]
            .asObject()
            .orEmpty()
            .mapNotNull { (id, value) ->
                val addon = value.asObject() ?: return@mapNotNull null.also { lost += id }
                val manifest = addon["manifest"].asObject()
                val name = manifest?.text("name")?.trim()?.ifEmpty { null }
                val url = addon.text("manifestUrl")?.let(::manifestAddress)
                if (manifest == null || name == null || url == null || !manifest.isManifest()) {
                    lost += name ?: id
                    return@mapNotNull null
                }
                val users = profiles.map { it.key }.filter { !hasChoices || choices[it]?.get(id).asObject()?.flag("isActive") == true }
                id to LegacyAddon(name, url, manifest.toString(), addon.time("installedAt"), users.toSet())
            }.sortedWith(compareBy({ places[it.first] ?: Int.MAX_VALUE }, { it.second.installedAt }))
            .map { it.second }
    return LegacyAddons(taken.once(), lost)
}

/** Two entries can have the same address. The first keeps its place, and everybody who used either uses it. */
private fun List<LegacyAddon>.once(): List<LegacyAddon> =
    groupBy { it.url }.values.map { same ->
        val first = same.first()
        LegacyAddon(first.name, first.url, first.manifest, first.installedAt, same.flatMap { it.users }.toSet())
    }

/** The old app wrapped each store as `{"state":…,"version":…}`. */
private fun stateOf(json: String): JsonObject? =
    try {
        Json.parseToJsonElement(json).asObject()?.get("state").asObject()
    } catch (_: SerializationException) {
        null
    }

private fun JsonObject.isManifest() =
    try {
        val _ = DodoJson.decodeFromJsonElement(Manifest.serializer(), this)
        true
    } catch (_: IllegalArgumentException) {
        false
    }

private fun JsonElement?.asObject(): JsonObject? = this as? JsonObject

private fun JsonElement.text(): String? = (this as? JsonPrimitive)?.contentOrNull

private fun JsonObject.text(name: String): String? = this[name]?.text()

private fun JsonObject.flag(name: String): Boolean? = (this[name] as? JsonPrimitive)?.booleanOrNull

private fun JsonObject.time(name: String): Long = (this[name] as? JsonPrimitive)?.doubleOrNull?.toLong()?.coerceAtLeast(0) ?: 0
