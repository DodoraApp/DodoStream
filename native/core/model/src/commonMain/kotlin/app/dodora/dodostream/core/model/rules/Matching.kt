package app.dodora.dodostream.core.model.rules

import app.dodora.dodostream.core.model.EpisodeKey
import app.dodora.dodostream.core.model.PlayId
import app.dodora.dodostream.core.model.library.TimeKind
import kotlin.math.abs

/** What decides whether two entries of the journal are the same viewing. */
data class Viewing(
    val id: PlayId,
    val episode: EpisodeKey,
    val playedAt: Long,
    val timeKind: TimeKind,
    /** Set only if it was played on this device. */
    val session: String? = null,
    val removed: Boolean = false,
)

/** Two exact times closer than this are one viewing: services store the start or the end (start value). */
const val SAME_VIEWING_MS = 6 * 60 * 60 * 1000L

/** An entry that a service has already linked to a local one needs no comparison; the caller handles it first. */
fun isSameViewing(
    first: Viewing,
    second: Viewing,
): Boolean =
    first.episode == second.episode &&
        (
            first.timeKind != TimeKind.Exact ||
                second.timeKind != TimeKind.Exact ||
                (first.session != null && first.session == second.session) ||
                abs(first.playedAt - second.playedAt) < SAME_VIEWING_MS
        )

data class SameViewing(
    val kept: Viewing,
    val dropped: Viewing,
)

/**
 * The viewings that two journals both hold. Each entry has at most one counterpart, so two real viewings never shrink to
 * one, and entries of the same journal are never compared. A removed entry only equals another removed one: an entry the
 * user still sees must not disappear.
 */
fun findSameViewings(
    first: List<Viewing>,
    second: List<Viewing>,
): List<SameViewing> {
    val candidates =
        second.groupBy { it.episode }.let { byEpisode ->
            first.flatMap { one ->
                byEpisode[one.episode].orEmpty().filter { it.removed == one.removed && isSameViewing(one, it) }.map { one to it }
            }
        }
    val used = mutableSetOf<PlayId>()
    return candidates
        .sortedWith(
            compareBy(
                { (one, other) -> one.session == null || one.session != other.session },
                // Exact pairs first, then the surest ones.
                { (one, other) -> one.timeKind.ordinal + other.timeKind.ordinal },
                { (one, other) -> abs(one.playedAt - other.playedAt) },
                { (one, _) -> one.id.value },
                { (_, other) -> other.id.value },
            ),
        ).mapNotNull { (one, other) ->
            if (one.id in used || other.id in used) return@mapNotNull null
            used += one.id
            used += other.id
            // The session guards against a second entry while the same playback goes on, so its entry stays.
            val (kept, dropped) = listOf(one, other).sortedWith(compareBy({ it.timeKind }, { it.session == null }, { it.id.value }))
            SameViewing(kept, dropped)
        }
}
