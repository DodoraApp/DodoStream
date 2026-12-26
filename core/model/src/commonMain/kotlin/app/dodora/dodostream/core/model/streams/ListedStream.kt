package app.dodora.dodostream.core.model.streams

import app.dodora.dodostream.core.model.AddonId
import app.dodora.dodostream.core.model.Stream
import app.dodora.dodostream.core.model.attempts.StreamFile
import app.dodora.dodostream.core.model.attempts.StreamKey
import app.dodora.dodostream.core.model.attempts.StreamLink
import app.dodora.dodostream.core.model.attempts.StreamOption

/** One entry of the list, as the add-on sent it and as the attempts see it. */
data class ListedStream(
    val stream: Stream,
    val option: StreamOption,
    val facts: StreamFacts,
    val fit: StreamFilter.Fit,
) {
    val key: StreamKey get() = option.key

    /**
     * Opens in another app or a browser, and only by hand. Nothing of a peer-to-peer stream is ever opened, whatever
     * its addresses are.
     */
    val externalAddress: String?
        get() =
            if (option.link != null || stream.isPeerToPeer) {
                null
            } else {
                stream.ytId?.takeIf { it.isNotBlank() }?.let { "https://www.youtube.com/watch?v=$it" }
                    ?: stream.externalUrl?.takeIf { it.isNotBlank() }
            }
}

/**
 * The [streams] of [addon] in its own order, which nobody changes: only those that do not say what the [filter] asks for
 * go behind the others. Hidden ones stay in the list for the attempts, which follow a `bingeGroup` in spite of filters.
 */
fun listStreams(
    addon: AddonId,
    streams: List<Stream>,
    filter: StreamFilter = StreamFilter(),
): List<ListedStream> {
    val seen = mutableMapOf<String, Int>()
    return streams
        .map { stream ->
            val facts = stream.facts()
            val fit = filter.fit(addon, facts)
            val value = stream.keyValue()
            val count = (seen[value] ?: 0) + 1
            seen[value] = count
            val key = StreamKey(addon, if (count == 1) value else "$value#$count")
            ListedStream(stream, stream.toOption(key, fit), facts, fit)
        }.sortedBy { it.fit == StreamFilter.Fit.NotSpecified }
}

private fun Stream.toOption(
    key: StreamKey,
    fit: StreamFilter.Fit,
) = StreamOption(
    key = key,
    link = url?.takeIf(::isPlayable)?.let { StreamLink(it, behaviorHints?.proxyHeaders?.request.orEmpty()) },
    bingeGroup = behaviorHints?.bingeGroup?.takeIf { it.isNotBlank() },
    file = behaviorHints?.filename?.takeIf { it.isNotBlank() }?.let { StreamFile(it, behaviorHints.videoSize) },
    passesFilters = fit != StreamFilter.Fit.Hidden,
)

/** Only the web, and never a torrent file. */
private fun isPlayable(url: String) =
    (url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true)) && !isPeerToPeerAddress(url)

/** Is stored for good, so an address, which may hold a personal key, goes in as a number only. */
private fun Stream.keyValue(): String =
    when {
        !infoHash.isNullOrBlank() -> "torrent:${infoHash.lowercase()}:${fileIdx ?: ""}"
        !ytId.isNullOrBlank() -> "youtube:$ytId"
        else -> "url:${fingerprint(url ?: externalUrl.orEmpty())}"
    }

/** FNV-1a with 64 bits: the same in every version of the app and on every platform. */
internal fun fingerprint(text: String): String {
    var hash = 0xcbf29ce484222325uL
    for (byte in text.encodeToByteArray()) hash = (hash xor (byte.toULong() and 0xffuL)) * 0x100000001b3uL
    return hash.toString(16)
}
