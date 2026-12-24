package app.dodora.dodostream.core.model.attempts

import app.dodora.dodostream.core.model.AddonId

/** A stream of one add-on. [value] finds it again in a fresh list. */
data class StreamKey(
    val addon: AddonId,
    val value: String,
)

/** What the player opens. */
data class StreamLink(
    val url: String,
    val headers: Map<String, String> = emptyMap(),
) {
    /** Addresses and headers can contain personal keys, which must not reach a log. */
    override fun toString() = "StreamLink"
}

/** One entry of the stream list, reduced to what the attempts need. */
data class StreamOption(
    val key: StreamKey,
    /** Null for everything the player cannot open itself: another app, a website, a torrent. Never tried automatically. */
    val link: StreamLink?,
    val bingeGroup: String? = null,
    /** The file, to recognise the stream when its [key] contains an address that changes with every request. */
    val file: StreamFile? = null,
    /** False if an active filter hides it. "Not specified" is not hidden. */
    val passesFilters: Boolean = true,
)

data class StreamFile(
    val name: String,
    val size: Long? = null,
)

/** The place of one add-on in the stream list. */
data class StreamSection(
    val addon: AddonId,
    /** In the order of the add-on. Null until it has answered, empty if it failed. */
    val streams: List<StreamOption>?,
)

/** The entry of a fresh list that is the same stream as [wanted]. */
internal fun List<StreamOption>.sameStreamAs(wanted: StreamOption): StreamOption? =
    find { it.key == wanted.key } ?: find { it.key.addon == wanted.key.addon && isSameFile(it.file, wanted.file) }

private fun isSameFile(
    one: StreamFile?,
    other: StreamFile?,
): Boolean = one != null && other != null && one.name == other.name && (one.size == null || other.size == null || one.size == other.size)
