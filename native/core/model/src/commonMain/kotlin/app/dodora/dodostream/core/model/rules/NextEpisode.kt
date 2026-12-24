package app.dodora.dodostream.core.model.rules

import app.dodora.dodostream.core.model.EpisodeKey
import app.dodora.dodostream.core.model.library.TitleJournal

/** So long before the end the next episode is offered (start value). */
private const val OFFER_BEFORE_END_MS = 30_000L

/** Enough to say no (start value). */
private const val CREDITS_COUNTDOWN_MS = 15_000L

/**
 * What follows [current] in the player: the next released episode nobody has seen, or simply the following one if
 * [current] had been [watched][TitleJournal.watched] before, so watching a series again works. Specials follow only
 * specials. [this] is what was known before [current] began.
 */
fun TitleJournal.episodeAfter(
    current: EpisodeKey,
    now: Long,
) = episodes.indexOfFirst { it.key == current }.takeIf { it >= 0 }?.let { index ->
    val isSpecial = episodes[index].season == SPECIALS
    val isRepeat = current in watched
    episodes.drop(index + 1).find {
        (it.season == SPECIALS) == isSpecial && it.isReleased(now) && (isRepeat || it.key !in watched)
    }
}

/**
 * From here on the next episode is offered: at the credits if a chapter marks them, else shortly before the end. Never
 * before the current one counts as watched.
 */
fun nextEpisodeOfferMs(
    durationMs: Long,
    creditsAtMs: Long? = null,
): Long = maxOf(creditsAtMs ?: (durationMs - OFFER_BEFORE_END_MS), watchedMarkMs(durationMs, creditsAtMs))

/** Then it starts by itself: a while after the offer at [offeredAtMs] during the credits, else at the end. */
fun nextEpisodeStartMs(
    durationMs: Long,
    creditsAtMs: Long?,
    offeredAtMs: Long,
): Long = if (creditsAtMs == null) durationMs else minOf(durationMs, offeredAtMs + CREDITS_COUNTDOWN_MS)
