package app.dodora.dodostream.core.model.chapters

/** A chapter as the file has it. */
data class ChapterMark(
    val startMs: Long,
    /** Many files leave it out: then it ends where the next one begins. */
    val endMs: Long? = null,
    val title: String? = null,
)

enum class ChapterKind {
    Recap,
    Preview,
    Intro,
    Credits,

    /** The film itself. */
    Story,
}

data class Chapter(
    val startMs: Long,
    val endMs: Long,
    val title: String?,
    val kind: ChapterKind,
) {
    val durationMs: Long get() = endMs - startMs
}

/** The chapters of a video of [durationMs] in their order. Empty if there is nothing to divide. */
fun chaptersOf(
    marks: List<ChapterMark>,
    durationMs: Long,
): List<Chapter> {
    val starts = marks.filter { it.startMs in 0..<durationMs }.sortedBy { it.startMs }.distinctBy { it.startMs }
    if (starts.size < 2) return emptyList()
    return starts.mapIndexed { index, mark ->
        val next = starts.getOrNull(index + 1)?.startMs ?: durationMs
        val end = mark.endMs?.takeIf { it > mark.startMs }?.coerceAtMost(next) ?: next
        val title = mark.title?.trim()?.ifEmpty { null }
        Chapter(mark.startMs, end, title, kindOf(title, mark.startMs, end, durationMs))
    }
}

/**
 * What a chapter is, by its name. Its place and length must fit as well, because a film may call its first scene "The
 * Opening" and its last one "Happy Ending".
 */
private fun kindOf(
    title: String?,
    startMs: Long,
    endMs: Long,
    durationMs: Long,
): ChapterKind {
    if (title == null) return ChapterKind.Story
    val length = endMs - startMs
    val start = startMs.toDouble() / durationMs
    return when {
        Recap in title && start <= LATEST_RECAP && length <= LONGEST_OPENING_MS -> ChapterKind.Recap
        Preview in title && length <= LONGEST_PREVIEW_MS -> ChapterKind.Preview
        Intro in title && start <= LATEST_INTRO && length <= LONGEST_OPENING_MS -> ChapterKind.Intro
        Credits in title && start > EARLIEST_CREDITS && length <= LONGEST_CREDITS_MS -> ChapterKind.Credits
        else -> ChapterKind.Story
    }
}

/** The chapter at [positionMs]. */
fun List<Chapter>.at(positionMs: Long): Chapter? = lastOrNull { it.startMs <= positionMs }

/** What can be skipped at [positionMs]: something before the story that is long enough to be worth a press. */
fun List<Chapter>.skippableAt(positionMs: Long): Chapter? =
    find { it.isWorthSkippingAt(positionMs) }?.takeIf { chapter ->
        chapter.kind in BeforeStory && any { it.kind == ChapterKind.Story && it.startMs >= chapter.endMs }
    }

private fun Chapter.isWorthSkippingAt(positionMs: Long) =
    positionMs in startMs..<endMs && durationMs >= SHORTEST_SKIP_MS && endMs - positionMs >= SHORTEST_REST_MS

/** When the intro of an episode plays, from somebody else than the file. */
data class IntroTimes(
    val startMs: Long,
    val endMs: Long,
) {
    /** The intro at [positionMs] of a video of [durationMs], if the times can be right for it. They count for another file. */
    fun skippableAt(
        positionMs: Long,
        durationMs: Long,
    ): Chapter? {
        val length = endMs - startMs
        val fits = startMs >= 0 && length <= LONGEST_OPENING_MS && startMs <= durationMs * LATEST_INTRO && endMs < durationMs
        return Chapter(startMs, endMs, title = null, ChapterKind.Intro).takeIf { fits && it.isWorthSkippingAt(positionMs) }
    }
}

/** Where the credits begin. */
val List<Chapter>.creditsAtMs: Long? get() = find { it.kind == ChapterKind.Credits }?.startMs

/** Where nothing but credits and a preview is left. Null if a scene follows the credits, which nobody should miss. */
val List<Chapter>.lastCreditsAtMs: Long?
    get() = creditsAtMs?.takeIf { credits -> none { it.startMs >= credits && it.kind == ChapterKind.Story } }

private operator fun Regex.contains(title: String) = containsMatchIn(title)

private val Recap = Regex("""\b(recap|previously|rückblick)\b""", RegexOption.IGNORE_CASE)
private val Preview = Regex("""\b(preview|vorschau)\b""", RegexOption.IGNORE_CASE)
private val Intro =
    Regex(
        """\b(intro|title sequence|vorspann)\b|^opening( (credits|titles?|theme|song|sequence))?$|^op ?\d*$""",
        RegexOption.IGNORE_CASE,
    )
private val Credits =
    Regex("""\b(outro|credits|abspann)\b|^ending( (credits|theme|song))?$|^ed ?\d*$""", RegexOption.IGNORE_CASE)

private val BeforeStory = setOf(ChapterKind.Recap, ChapterKind.Intro, ChapterKind.Preview)

private const val LATEST_RECAP = 0.2
private const val LATEST_INTRO = 0.3

// From here on they count as the end of the film, see watchedMarkMs.
private const val EARLIEST_CREDITS = 0.8
private const val LONGEST_OPENING_MS = 5 * 60_000L
private const val LONGEST_PREVIEW_MS = 3 * 60_000L
private const val LONGEST_CREDITS_MS = 15 * 60_000L
private const val SHORTEST_SKIP_MS = 10_000L
private const val SHORTEST_REST_MS = 3_000L
