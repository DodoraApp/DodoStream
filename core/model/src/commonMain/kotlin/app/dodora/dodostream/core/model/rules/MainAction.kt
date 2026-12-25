package app.dodora.dodostream.core.model.rules

import app.dodora.dodostream.core.model.library.JournalEpisode
import app.dodora.dodostream.core.model.library.NOT_RELEASED_YET
import app.dodora.dodostream.core.model.library.SavedPosition
import app.dodora.dodostream.core.model.library.TitleJournal
import app.dodora.dodostream.core.model.library.TitleKind

/** The one thing the page of a title offers first. */
sealed interface MainAction {
    /** Without an [episode] the title itself is played. With a [position] it goes on there. */
    data class Play(
        val episode: JournalEpisode? = null,
        val position: SavedPosition? = null,
    ) : MainAction

    data object WatchLive : MainAction

    /** There is nothing left to play before [at], which is null if nobody knows the day. */
    data class Wait(
        val episode: JournalEpisode? = null,
        val at: Long? = null,
    ) : MainAction
}

/**
 * What [journal] leads to: go on, else the first regular episode nobody has seen, else wait for the next one, else start
 * again. [releasedAt] counts for a movie. A series without a list of episodes is played like a movie.
 */
fun mainAction(
    kind: TitleKind,
    releasedAt: Long?,
    journal: TitleJournal,
    now: Long,
    isLive: Boolean? = null,
): MainAction {
    if (kind == TitleKind.Channel && isLive != false) return MainAction.WatchLive
    journal.next?.let { return MainAction.Play(it.episode, it.position) }
    if (kind == TitleKind.Movie || journal.episodes.isEmpty()) {
        val isAhead = releasedAt != null && releasedAt > now
        return if (isAhead) MainAction.Wait(at = releasedAt.known()) else MainAction.Play()
    }
    val regular = journal.episodes.filter { it.season != SPECIALS }.ifEmpty { journal.episodes }
    val (released, ahead) = regular.partition { it.isReleased(now) }
    val unseen = released.find { it.key !in journal.watched }
    val upcoming = ahead.minByOrNull { it.releasedAt ?: NOT_RELEASED_YET }
    return when {
        unseen != null -> {
            MainAction.Play(unseen)
        }

        // Seen all there is: a day to look forward to says more than starting again, a placeholder does not.
        upcoming != null && (released.isEmpty() || upcoming.releasedAt.known() != null) -> {
            MainAction.Wait(upcoming, upcoming.releasedAt.known())
        }

        else -> {
            MainAction.Play(released.first())
        }
    }
}

private fun Long?.known(): Long? = takeIf { it != NOT_RELEASED_YET }
