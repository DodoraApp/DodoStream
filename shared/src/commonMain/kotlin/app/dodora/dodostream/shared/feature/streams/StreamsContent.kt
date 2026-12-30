package app.dodora.dodostream.shared.feature.streams

import androidx.compose.runtime.Immutable
import app.dodora.dodostream.core.data.cache.Cached
import app.dodora.dodostream.core.data.streams.AddonStreams
import app.dodora.dodostream.core.model.AddonId
import app.dodora.dodostream.core.model.attempts.StreamKey
import app.dodora.dodostream.core.model.streams.ListedStream
import app.dodora.dodostream.core.model.streams.StreamFilter
import app.dodora.dodostream.core.model.streams.StreamFilterChoices
import app.dodora.dodostream.core.model.streams.filterChoices
import app.dodora.dodostream.core.model.streams.isPeerToPeer
import app.dodora.dodostream.core.model.streams.listStreams

/** One line of the list, so that focus and scrolling know every place. */
@Immutable
internal sealed interface StreamsEntry {
    val key: String

    data class Heading(
        val addon: AddonId,
        val name: String,
    ) : StreamsEntry {
        override val key get() = "heading-${addon.value}"
    }

    /** Above the streams that do not say what a filter asks for. */
    data class NotSpecified(
        val addon: AddonId,
    ) : StreamsEntry {
        override val key get() = "not-specified-${addon.value}"
    }

    data class Loading(
        val addon: AddonId,
    ) : StreamsEntry {
        override val key get() = "loading-${addon.value}"
    }

    data class Failed(
        val addon: AddonId,
        val name: String,
    ) : StreamsEntry {
        override val key get() = "failed-${addon.value}"
    }

    /** Peer-to-peer streams are not listed; this counts the ones of one add-on. */
    data class P2p(
        val addon: AddonId,
        val count: Int,
    ) : StreamsEntry {
        override val key get() = "p2p-${addon.value}"
    }

    data class Item(
        val listed: ListedStream,
        val isLastUsed: Boolean,
        /** Did not play since the app started. */
        val hasFailed: Boolean = false,
    ) : StreamsEntry {
        override val key get() = entryKey(listed.key)
    }

    companion object {
        fun entryKey(stream: StreamKey) = "stream-${stream.addon.value}-${stream.value}"
    }
}

@Immutable
internal data class StreamsState(
    /** Null until the add-ons are known. */
    val entries: List<StreamsEntry>? = null,
    val filter: StreamFilter = StreamFilter(),
    val choices: StreamFilterChoices = StreamFilterChoices(),
    val addonNames: Map<AddonId, String> = emptyMap(),
    /** Everything is there, but the filters hide it. */
    val isFilteredOut: Boolean = false,
    val lastUsed: String? = null,
    /** Whether any add-on has streams at all, even if not for this title. */
    val hasStreamAddon: Boolean = true,
)

internal fun streamsState(
    sections: List<AddonStreams>,
    filter: StreamFilter,
    lastUsed: StreamKey?,
    nowMillis: Long,
    failed: Set<StreamKey> = emptySet(),
): StreamsState {
    fun item(stream: ListedStream) = StreamsEntry.Item(stream, stream.key == lastUsed, stream.key in failed)

    val found = sections.associate { it.addon to (it.answer as? Cached.Found)?.value.orEmpty() }
    val listed = found.mapValues { (addon, streams) -> listStreams(addon, streams, filter, nowMillis) }
    val entries =
        sections.flatMap { section ->
            val heading = StreamsEntry.Heading(section.addon, section.name)
            when (section.answer) {
                Cached.Loading -> {
                    listOf(heading, StreamsEntry.Loading(section.addon))
                }

                is Cached.Failed -> {
                    listOf(StreamsEntry.Failed(section.addon, section.name))
                }

                // Nobody has to read which add-ons know nothing.
                Cached.NothingFound -> {
                    emptyList()
                }

                is Cached.Found -> {
                    val visible = listed.getValue(section.addon).filter { it.fit != StreamFilter.Fit.Hidden }
                    // Peer-to-peer streams never show; one notice counts them.
                    val (p2p, playable) = visible.partition { it.stream.isPeerToPeer }
                    val (matching, unspecified) = playable.partition { it.fit == StreamFilter.Fit.Matches }
                    buildList {
                        if (visible.isNotEmpty()) add(heading)
                        matching.forEach { add(item(it)) }
                        if (unspecified.isNotEmpty()) add(StreamsEntry.NotSpecified(section.addon))
                        unspecified.forEach { add(item(it)) }
                        if (p2p.isNotEmpty()) add(StreamsEntry.P2p(section.addon, p2p.size))
                    }
                }
            }
        }
    // Only what can show may offer a filter.
    val facts = listed.mapValues { (_, streams) -> streams.filterNot { it.stream.isPeerToPeer }.map { it.facts } }
    return StreamsState(
        entries = entries,
        filter = filter,
        choices = filterChoices(facts, filter, nowMillis),
        addonNames = sections.associate { it.addon to it.name },
        isFilteredOut = entries.isEmpty() && found.values.any { it.isNotEmpty() },
        // A stream that has just failed is the last one to offer again.
        lastUsed = lastUsed?.takeIf { it !in failed }?.let(StreamsEntry::entryKey),
    )
}
