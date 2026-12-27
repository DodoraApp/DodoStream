package app.dodora.dodostream.core.model.chapters

import kotlin.math.abs

/** A part of an episode as somebody else timed it, in a file of [lengthMs]. */
data class TimedPart(
    val kind: ChapterKind,
    val startMs: Long,
    val endMs: Long,
    val lengthMs: Long,
)

/**
 * The parts as chapters of a video of [durationMs], with the story between them. Empty if none can be right for it: the
 * same episode exists in several cuts, and in a file of another length everything is moved. What the file says itself,
 * in [own], counts more.
 */
fun List<TimedPart>.chaptersFor(
    durationMs: Long,
    own: List<Chapter>,
): List<Chapter> {
    val parts =
        filter { part -> abs(part.lengthMs - durationMs) <= SAME_CUT_MS && part.isPlausible && own.none { it.kind == part.kind } }
            .sortedBy { it.startMs }
            .map { Chapter(it.startMs, it.endMs.coerceAtMost(durationMs), title = null, it.kind) }
    if (parts.isEmpty()) return emptyList()
    val ends = listOf(0L) + parts.map { it.endMs }
    val starts = parts.map { it.startMs } + durationMs
    val story =
        ends.zip(starts).filter { (from, to) -> to - from >= SHORTEST_SKIP_MS }.map { (from, to) ->
            Chapter(from, to, title = null, ChapterKind.Story)
        }
    return (parts + story).sortedBy { it.startMs }
}

private val TimedPart.isPlausible: Boolean
    get() {
        val start = startMs.toDouble() / lengthMs
        val isInPlace =
            when (kind) {
                ChapterKind.Recap -> start <= LATEST_RECAP
                ChapterKind.Intro -> start <= LATEST_INTRO
                ChapterKind.Credits -> start > EARLIEST_CREDITS
                ChapterKind.Preview, ChapterKind.Story -> false
            }
        return isInPlace && startMs >= 0 && endMs - startMs in SHORTEST_SKIP_MS..LONGEST_OPENING_MS
    }

/** So much the length of the same cut differs between two files (start value). */
private const val SAME_CUT_MS = 3_000L
