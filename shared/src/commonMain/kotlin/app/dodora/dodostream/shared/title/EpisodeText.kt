package app.dodora.dodostream.shared.title

import androidx.compose.runtime.Composable
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.details_episodes
import app.dodora.dodostream.core.designsystem.resources.details_season
import app.dodora.dodostream.core.designsystem.resources.details_specials
import app.dodora.dodostream.core.designsystem.resources.title_not_released
import app.dodora.dodostream.core.designsystem.resources.title_out_on
import app.dodora.dodostream.core.model.library.EpisodeState
import app.dodora.dodostream.core.model.library.JournalEpisode
import app.dodora.dodostream.core.model.library.NOT_RELEASED_YET
import app.dodora.dodostream.core.model.rules.SPECIALS
import app.dodora.dodostream.core.model.rules.isReleased
import org.jetbrains.compose.resources.stringResource

/** The name the add-on [sent], else "Season 2", "Specials", or "Episodes" for those without a season. */
@Composable
internal fun seasonName(
    number: Int?,
    sent: String? = null,
): String =
    sent ?: when (number) {
        null -> stringResource(Res.string.details_episodes)
        SPECIALS -> stringResource(Res.string.details_specials)
        else -> stringResource(Res.string.details_season, number)
    }

/** "4 · The Longest Wave", or as much of it as is known. */
@Composable
internal fun JournalEpisode.label(): String {
    val number = number
    return when {
        number == null -> name ?: stringResource(Res.string.details_episodes)
        name == null -> number.toString()
        else -> "$number · $name"
    }
}

/** What matters most about the episode at [now]: when it comes out, how much is left, or when it came out. */
@Composable
internal fun EpisodeState.meta(now: Long): String? {
    val releasedAt = episode.releasedAt
    val left = position?.minutesLeft
    return when {
        releasedAt == NOT_RELEASED_YET -> {
            stringResource(Res.string.title_not_released)
        }

        releasedAt != null && !episode.isReleased(now) -> {
            stringResource(Res.string.title_out_on, dayText(releasedAt, now))
        }

        left != null -> {
            timeLeft(left)
        }

        else -> {
            listOfNotNull(episode.runtimeMs?.let { duration((it / MINUTE_MILLIS).toInt()) }, releasedAt?.let { dayText(it, now) })
                .joinToString(" · ")
                .ifEmpty { null }
        }
    }
}

private const val MINUTE_MILLIS = 60_000L
