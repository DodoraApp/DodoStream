package app.dodora.dodostream.core.model.rules

import app.dodora.dodostream.core.model.library.ContinueItem
import app.dodora.dodostream.core.model.library.JournalEpisode
import app.dodora.dodostream.core.model.library.JournalTitle
import app.dodora.dodostream.core.model.library.SavedPosition

/** What the database knows about one title that was started. */
data class ContinueFacts(
    val title: JournalTitle,
    /** The latest viewing, whatever its time is worth. */
    val lastPlay: LastPlay? = null,
    /** The latest position. One whose episode was watched afterwards, for example on another device, is not among the facts. */
    val stopped: Stopped? = null,
    /** The released episode that follows the last viewing. */
    val next: JournalEpisode? = null,
    /** Where playback of [next] stopped earlier. */
    val nextPosition: SavedPosition? = null,
    val hidden: Hidden? = null,
    /** The show in a show database. Several anime titles can belong to the same one. */
    val show: String? = null,
) {
    data class LastPlay(
        val at: Long,
        val hasExactTime: Boolean,
    )

    /** [episode] is null for a movie. */
    data class Stopped(
        val episode: JournalEpisode?,
        val position: SavedPosition,
    )

    data class Hidden(
        val at: Long,
        /** A regular episode was released since then. */
        val hasNewEpisode: Boolean,
    )
}

/** The Continue Watching row, and what somebody took out of it. */
data class ContinueRow(
    /** Latest activity first. */
    val shown: List<ContinueItem> = emptyList(),
    /** What would be in the row if it was not hidden, the latest hidden first. */
    val hidden: List<ContinueItem> = emptyList(),
)

/** The Continue Watching row: what to resume or start for every title, latest activity first. */
fun continueWatching(facts: List<ContinueFacts>): ContinueRow {
    val (hidden, shown) =
        facts
            .mapNotNull { fact -> fact.toItem()?.let { fact to it } }
            .sortedWith(
                compareByDescending<Pair<ContinueFacts, ContinueItem>> { it.second.activeAt }.thenByDescending { it.first.title.id.value },
            )
            // Before hiding: otherwise hiding a show would bring up its other title.
            .distinctBy { (fact, _) -> fact.show ?: fact.title.id }
            .partition { (fact, _) -> fact.isHidden() }
    return ContinueRow(
        shown = shown.map { (_, item) -> item },
        hidden = hidden.sortedByDescending { (fact, _) -> fact.hidden?.at }.map { (_, item) -> item },
    )
}

/** What to resume or start for this title, whether it is hidden or not. */
fun ContinueFacts.toItem(): ContinueItem? {
    val playedAt = lastPlay?.at
    val stopped = stopped
    val next = next
    val userActiveAt = maxOf(playedAt ?: 0, stopped?.position?.updatedAt ?: 0)
    return when {
        stopped != null && (next == null || playedAt == null || stopped.position.updatedAt > playedAt) -> {
            ContinueItem(title, stopped.episode, stopped.position, activeAt = userActiveAt, isNewEpisode = false)
        }

        next != null -> {
            val releasedAt = next.releasedAt ?: 0
            // Without a real time of the viewing nobody knows whether the release came later.
            val isNew = playedAt != null && playedAt > 0 && releasedAt > playedAt
            ContinueItem(title, next, nextPosition, activeAt = maxOf(userActiveAt, releasedAt), isNewEpisode = isNew)
        }

        else -> {
            null
        }
    }
}

/** Hidden until the user plays the title again or a new episode is released. Marking by hand is not playing. */
private fun ContinueFacts.isHidden(): Boolean {
    val hidden = hidden ?: return false
    val playedSince = lastPlay != null && lastPlay.hasExactTime && lastPlay.at > hidden.at
    val stoppedSince = stopped != null && stopped.position.updatedAt > hidden.at
    return !hidden.hasNewEpisode && !playedSince && !stoppedSince
}
