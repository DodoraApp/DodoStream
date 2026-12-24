package app.dodora.dodostream.core.model.rules

import app.dodora.dodostream.core.model.EpisodeKey
import app.dodora.dodostream.core.model.library.JournalEpisode
import app.dodora.dodostream.core.model.library.MarkScope

private const val MIN_POSITION_MS = 2 * 60_000L
private const val MIN_POSITION_PERCENT = 3
private const val WATCHED_PERCENT = 90
private const val EARLIEST_CREDITS_PERCENT = 80

/**
 * From here on a video counts as watched: at the credits if a chapter marks them and they start after 80 %, else at
 * 90 % of [durationMs].
 */
fun watchedMarkMs(
    durationMs: Long,
    creditsAtMs: Long?,
): Long =
    creditsAtMs?.takeIf { it > durationMs.percent(EARLIEST_CREDITS_PERCENT) && it < durationMs }
        ?: durationMs.percent(WATCHED_PERCENT)

/** A position below two minutes and below 3 % is only a look inside and is not saved. */
fun isWorthResuming(
    positionMs: Long,
    durationMs: Long,
): Boolean = positionMs >= MIN_POSITION_MS || (positionMs > 0 && positionMs >= durationMs.percent(MIN_POSITION_PERCENT))

private fun Long.percent(percent: Int): Long = this / 100 * percent + this % 100 * percent / 100

/** An unknown release date counts as released, because many add-ons send none. */
fun JournalEpisode.isReleased(now: Long): Boolean = releasedAt.let { it == null || it <= now }

/**
 * The episodes that "Mark as watched" adds to the journal: released ones without a viewing. Specials are left out of
 * a whole series; a single special or the season of the specials was chosen on purpose.
 */
fun episodesToMark(
    episodes: List<JournalEpisode>,
    watched: Set<EpisodeKey>,
    scope: MarkScope,
    now: Long,
): List<JournalEpisode> =
    episodes.filter { episode ->
        scope.includes(episode) &&
            (scope != MarkScope.WholeTitle || episode.season != SPECIALS) &&
            episode.isReleased(now) &&
            episode.key !in watched
    }

fun MarkScope.includes(episode: JournalEpisode): Boolean =
    when (this) {
        is MarkScope.Episode -> episode.key == key
        is MarkScope.Season -> episode.season == number
        MarkScope.WholeTitle -> true
    }

/** The season that holds specials. */
const val SPECIALS = 0
