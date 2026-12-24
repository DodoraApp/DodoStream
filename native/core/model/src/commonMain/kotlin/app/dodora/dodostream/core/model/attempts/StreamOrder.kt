package app.dodora.dodostream.core.model.attempts

/** The result of asking for the next stream. */
sealed interface NextStream {
    data class Found(
        val stream: StreamOption,
    ) : NextStream

    /** An add-on that has not answered yet may still have it. */
    data object Wait : NextStream

    data object None : NextStream
}

/**
 * Which streams follow, without ranking them: first those with the same [bingeGroup], then the remaining ones that pass
 * the filters, both in the order of the list.
 */
data class StreamOrder(
    val sections: List<StreamSection>,
    val bingeGroup: String?,
    /** The stream that failed first. The remaining ones start after it, or at the top if the list does not contain it. */
    val after: StreamKey?,
    val tried: Set<StreamKey>,
) {
    private val matching = sections.takeIf { bingeGroup != null }.orEmpty()

    private val remaining: List<StreamSection> = remainingAfter()

    /** [mayWait]: a stream is not taken while an add-on before it can still answer. */
    fun next(mayWait: Boolean): NextStream =
        first(matching, mayWait) { it.bingeGroup == bingeGroup }
            ?: first(remaining, mayWait) { it.passesFilters }
            ?: if (isComplete) NextStream.None else NextStream.Wait

    /** All that would be tried, as far as it is known. */
    fun candidates(): Set<StreamKey> =
        buildSet {
            matching.forEach { section -> section.untried().filter { it.bingeGroup == bingeGroup }.forEach { add(it.key) } }
            remaining.forEach { section -> section.untried().filter { it.passesFilters }.forEach { add(it.key) } }
        }

    /** No answer that is still missing can add a candidate. */
    val isComplete: Boolean get() = (matching + remaining).none { it.streams == null }

    private fun first(
        sections: List<StreamSection>,
        mayWait: Boolean,
        isWanted: (StreamOption) -> Boolean,
    ): NextStream? {
        for (section in sections) {
            if (section.streams == null && mayWait) return NextStream.Wait
            section.untried().find(isWanted)?.let { return NextStream.Found(it) }
        }
        return null
    }

    private fun StreamSection.untried() = streams.orEmpty().filter { it.link != null && it.key !in tried }

    private fun remainingAfter(): List<StreamSection> {
        val index = sections.indexOfFirst { it.addon == after?.addon }
        if (index < 0) return sections
        val section = sections[index]
        if (section.streams == null) return sections.drop(index)
        val position = section.streams.indexOfFirst { it.key == after }
        if (position < 0) return sections
        return listOf(section.copy(streams = section.streams.drop(position + 1))) + sections.drop(index + 1)
    }
}
