package app.dodora.dodostream.core.model.subtitles

/**
 * Says what to show at a time. Everything is prepared once, so that [linesAt] only looks it up and may be called for
 * every picture; as long as the text stays the same it returns the same list.
 */
class SubtitleTimeline(
    cues: List<SubtitleCue>,
) {
    /** From `starts[i]` on `texts[i]` is shown, until the next start. */
    private val starts: LongArray
    private val texts: List<List<String>>

    init {
        val sorted = cues.filter { it.endMs > it.startMs }.sortedBy { it.startMs }
        val times = sorted.flatMap { listOf(it.startMs, it.endMs) }.distinct().sorted()
        val changes = mutableListOf<Pair<Long, List<String>>>()
        var next = 0
        var open = emptyList<SubtitleCue>()
        for (time in times) {
            val begin = next
            while (next < sorted.size && sorted[next].startMs == time) next++
            // A broken file may let every cue run to the end. Nobody reads more than the latest ones.
            open = (open + sorted.subList(begin, next)).filter { it.endMs > time }.takeLast(AT_ONCE)
            val lines = open.flatMap { it.lines }.distinct()
            if (lines != changes.lastOrNull()?.second.orEmpty()) changes += time to lines
        }
        starts = LongArray(changes.size) { changes[it].first }
        texts = changes.map { it.second }
    }

    val isEmpty: Boolean get() = texts.isEmpty()

    /** What to show at [positionMs] of the video. A positive [delayMs] shows everything later. */
    fun linesAt(
        positionMs: Long,
        delayMs: Long = 0,
    ): List<String> {
        val time = positionMs - delayMs
        var low = 0
        var high = starts.size
        while (low < high) {
            val middle = (low + high) ushr 1
            if (starts[middle] <= time) low = middle + 1 else high = middle
        }
        return if (low == 0) emptyList() else texts[low - 1]
    }

    private companion object {
        const val AT_ONCE = 4
    }
}
