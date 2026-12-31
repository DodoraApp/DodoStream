package app.dodora.dodostream.core.model.streams

import app.dodora.dodostream.core.model.AddonId

/** The order within the list of one add-on. */
enum class StreamSort {
    /** As the add-on sent them. */
    AsSent,
    Largest,
    Smallest,
    Newest,
}

/** What somebody wants to see of the streams of a title, and in which order. Null means everything. */
data class StreamFilter(
    val addon: AddonId? = null,
    val resolution: Int? = null,
    val maxBytes: Long? = null,
    /** Without those the service does not have ready. */
    val readyOnly: Boolean = false,
    val service: String? = null,
    val source: String? = null,
    val maxAgeDays: Int? = null,
    val maxBitsPerSecond: Long? = null,
    val sort: StreamSort = StreamSort.AsSent,
) {
    /** Whether anything is hidden or set apart. The order alone does neither. */
    val isActive: Boolean get() = this != StreamFilter(sort = sort)

    fun fit(
        streamAddon: AddonId,
        facts: StreamFacts,
        nowMillis: Long,
    ): Fit =
        // One known answer is enough to hide a stream, so the worst one counts.
        maxOf(
            fit(addon, streamAddon) { wanted, value -> wanted == value },
            fit(resolution, facts.resolution) { wanted, value -> wanted == value },
            fit(maxBytes, facts.bytes) { limit, value -> value <= limit },
            fit(true.takeIf { readyOnly }, facts.cached) { _, isCached -> isCached },
            fit(service, facts.service) { wanted, value -> wanted.equals(value, ignoreCase = true) },
            fit(source, facts.source) { wanted, value -> wanted.equals(value, ignoreCase = true) },
            fit(maxAgeDays, facts.publishedMillis) { days, published -> nowMillis - published <= days * MILLIS_PER_DAY },
            fit(maxBitsPerSecond, facts.bitsPerSecond) { limit, value -> value <= limit },
        )

    private fun <W : Any, V : Any> fit(
        wanted: W?,
        value: V?,
        matches: (W, V) -> Boolean,
    ): Fit =
        when {
            wanted == null -> Fit.Matches
            value == null -> Fit.NotSpecified
            matches(wanted, value) -> Fit.Matches
            else -> Fit.Hidden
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
    val readyOnly: Boolean = false,
    /** As the first stream writes them. */
    val services: List<String> = emptyList(),
    val sources: List<String> = emptyList(),
    val maxAgeDays: List<Int> = emptyList(),
    val maxBitsPerSecond: List<Long> = emptyList(),
    /** [StreamSort.AsSent] first. Empty if there is no other order to choose. */
    val sorts: List<StreamSort> = emptyList(),
) {
    val isEmpty: Boolean get() = this == StreamFilterChoices()
}

fun filterChoices(
    streams: Map<AddonId, List<StreamFacts>>,
    filter: StreamFilter,
    nowMillis: Long,
): StreamFilterChoices {
    val facts = streams.values.flatten()
    val addons = streams.filterValues { it.isNotEmpty() }.keys + setOfNotNull(filter.addon)
    val resolutions = facts.mapNotNull { it.resolution }.toSet() + setOfNotNull(filter.resolution)
    val ages = facts.mapNotNull { fact -> fact.publishedMillis?.let { nowMillis - it } }
    return StreamFilterChoices(
        addons = if (addons.size > 1 || filter.addon != null) addons.toList() else emptyList(),
        resolutions = if (resolutions.size > 1 || filter.resolution != null) resolutions.sortedDescending() else emptyList(),
        maxBytes = limits(SIZE_LIMITS, filter.maxBytes, facts.mapNotNull { it.bytes }) { it },
        readyOnly = filter.readyOnly || (facts.any { it.cached == false } && facts.any { it.cached != false }),
        services = names(facts.mapNotNull { it.service }, filter.service),
        sources = names(facts.mapNotNull { it.source }, filter.source),
        maxAgeDays = limits(AGE_LIMITS, filter.maxAgeDays, ages) { it * MILLIS_PER_DAY },
        maxBitsPerSecond = limits(RATE_LIMITS, filter.maxBitsPerSecond, facts.mapNotNull { it.bitsPerSecond }) { it },
        sorts = sorts(facts, filter.sort),
    )
}

/** The orders that would tell at least two of the streams apart, and the one in use. */
private fun sorts(
    facts: List<StreamFacts>,
    used: StreamSort,
): List<StreamSort> {
    val hasSizes = facts.mapNotNull { it.bytes }.distinct().size > 1
    val hasDates = facts.mapNotNull { it.publishedMillis }.distinct().size > 1
    val sorts =
        StreamSort.entries.filter { sort ->
            sort == used ||
                when (sort) {
                    StreamSort.AsSent -> true
                    StreamSort.Largest, StreamSort.Smallest -> hasSizes
                    StreamSort.Newest -> hasDates
                }
        }
    return if (sorts.size > 1) sorts else emptyList()
}

/** The [limits] that some of the [values] are within and others are not, and the one in use. */
private fun <T : Comparable<T>> limits(
    limits: List<T>,
    used: T?,
    values: List<Long>,
    inUnitOfValues: (T) -> Long,
): List<T> {
    val separating = limits.filter { limit -> values.any { it <= inUnitOfValues(limit) } && values.any { it > inUnitOfValues(limit) } }
    return (separating + listOfNotNull(used)).distinct().sorted()
}

/** Each name once, whatever its case. */
private fun names(
    found: List<String>,
    used: String?,
): List<String> {
    val names = (found + listOfNotNull(used)).distinctBy { it.lowercase() }
    return if (names.size > 1 || used != null) names else emptyList()
}

private const val MILLIS_PER_DAY = 86_400_000L
private const val MEGABIT = 1_000_000L

/** Start values. */
private val SIZE_LIMITS = listOf(2L, 5L, 10L, 20L, 40L).map { it * GIGABYTE }
private val AGE_LIMITS = listOf(7, 30, 365)
private val RATE_LIMITS = listOf(10L, 25L, 50L).map { it * MEGABIT }
