package app.dodora.dodostream.core.model.rules

import app.dodora.dodostream.core.model.EpisodeKey
import app.dodora.dodostream.core.model.library.TimeKind

private const val BULK_EPISODES = 3

/** A viewing as a service reports it; [playedAt] is null when it knows no time. */
data class ReportedPlay(
    val episode: EpisodeKey,
    val playedAt: Long?,
)

/**
 * How sure the times of all viewings of one title are, in the order of [plays]. Nobody watches three episodes at the
 * same moment: such a time was filled in by a service. Zero or less is a placeholder, not a date.
 */
fun timeKinds(plays: List<ReportedPlay>): List<TimeKind> {
    val episodesAt = plays.groupBy({ it.playedAt }, { it.episode }).mapValues { (_, episodes) -> episodes.toSet().size }
    return plays.map { play ->
        val at = play.playedAt
        when {
            at == null || at <= 0 -> TimeKind.Unknown
            episodesAt.getValue(at) >= BULK_EPISODES -> TimeKind.Bulk
            else -> TimeKind.Exact
        }
    }
}
