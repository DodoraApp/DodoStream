package app.dodora.dodostream.core.model.streams

import app.dodora.dodostream.core.model.AddonId

/** What somebody wants to see of the streams of a title. Null means everything. */
data class StreamFilter(
    val addon: AddonId? = null,
    val resolution: Int? = null,
    val maxBytes: Long? = null,
) {
    val isActive: Boolean get() = this != StreamFilter()

    fun fit(
        streamAddon: AddonId,
        facts: StreamFacts,
    ): Fit {
        val isKnownToDiffer =
            (addon != null && addon != streamAddon) ||
                (resolution != null && facts.resolution != null && facts.resolution != resolution) ||
                (maxBytes != null && facts.bytes != null && facts.bytes > maxBytes)
        val isUnknown = (resolution != null && facts.resolution == null) || (maxBytes != null && facts.bytes == null)
        return when {
            isKnownToDiffer -> Fit.Hidden
            isUnknown -> Fit.NotSpecified
            else -> Fit.Matches
        }
    }

    enum class Fit {
        Matches,

        /** The add-on does not say what the filter asks for. It stays visible in a group of its own. */
        NotSpecified,
        Hidden,
    }
}

/** The filters worth offering: only those that would separate the streams that are there, and those in use. */
data class StreamFilterChoices(
    val addons: List<AddonId> = emptyList(),
    /** Best first. */
    val resolutions: List<Int> = emptyList(),
    val maxBytes: List<Long> = emptyList(),
) {
    val isEmpty: Boolean get() = addons.isEmpty() && resolutions.isEmpty() && maxBytes.isEmpty()
}

fun filterChoices(
    streams: Map<AddonId, List<StreamFacts>>,
    filter: StreamFilter,
): StreamFilterChoices {
    val facts = streams.values.flatten()
    val addons = streams.filterValues { it.isNotEmpty() }.keys + setOfNotNull(filter.addon)
    val resolutions = facts.mapNotNull { it.resolution }.toSet() + setOfNotNull(filter.resolution)
    val sizes = facts.mapNotNull { it.bytes }
    val limits = SIZE_LIMITS.filter { limit -> sizes.any { it <= limit } && sizes.any { it > limit } } + listOfNotNull(filter.maxBytes)
    return StreamFilterChoices(
        addons = if (addons.size > 1 || filter.addon != null) addons.toList() else emptyList(),
        resolutions = if (resolutions.size > 1 || filter.resolution != null) resolutions.sortedDescending() else emptyList(),
        maxBytes = limits.distinct().sorted(),
    )
}

/** Start values. */
private val SIZE_LIMITS = listOf(2L, 5L, 10L, 20L, 40L).map { it * GIGABYTE }
