package app.dodora.dodostream.shared.title

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import app.dodora.dodostream.core.designsystem.component.DodoStageTitle
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.addons_offer_live
import app.dodora.dodostream.core.designsystem.resources.addons_offer_movies
import app.dodora.dodostream.core.designsystem.resources.addons_offer_series
import app.dodora.dodostream.core.designsystem.resources.date_day
import app.dodora.dodostream.core.designsystem.resources.date_day_year
import app.dodora.dodostream.core.designsystem.resources.date_months
import app.dodora.dodostream.core.designsystem.resources.title_episode
import app.dodora.dodostream.core.designsystem.resources.title_hours
import app.dodora.dodostream.core.designsystem.resources.title_hours_left
import app.dodora.dodostream.core.designsystem.resources.title_live
import app.dodora.dodostream.core.designsystem.resources.title_minutes
import app.dodora.dodostream.core.designsystem.resources.title_minutes_left
import app.dodora.dodostream.core.designsystem.resources.title_movie
import app.dodora.dodostream.core.designsystem.resources.title_series
import app.dodora.dodostream.core.model.CalendarDay
import app.dodora.dodostream.core.model.library.TitleKind
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringArrayResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun ShownTitle.toStageTitle(): DodoStageTitle {
    // The length of a series is that of one episode and says little.
    val length =
        when {
            isCollection -> null
            kind == TitleKind.Series -> stringResource(Res.string.title_series)
            kind == TitleKind.Channel -> stringResource(Res.string.title_live)
            minutes != null -> duration(minutes)
            else -> stringResource(Res.string.title_movie)
        }
    val facts = listOfNotNull(year, length, genres.joinToString(", ").ifEmpty { null })
    return remember(this, facts) {
        DodoStageTitle(
            id = key,
            name = name,
            backdropUrl = backdropUrl ?: widePosterUrl.takeIf { isCollection },
            posterUrl = posterUrl,
            logoUrl = logoUrl,
            rating = rating,
            facts = facts,
            description = description,
        )
    }
}

/** "Movies", "Series" or "Live TV". */
@Composable
internal fun TitleKind.pluralText(): String = stringResource(pluralName)

internal val TitleKind.pluralName: StringResource
    get() =
        when (this) {
            TitleKind.Movie -> Res.string.addons_offer_movies
            TitleKind.Series -> Res.string.addons_offer_series
            TitleKind.Channel -> Res.string.addons_offer_live
        }

/** "Movie", "Series" or "Live TV". */
@Composable
internal fun ShownTitle.kindText(): String =
    stringResource(
        when (kind) {
            TitleKind.Movie -> Res.string.title_movie
            TitleKind.Series -> Res.string.title_series
            TitleKind.Channel -> Res.string.title_live
        },
    )

@Composable
internal fun duration(minutes: Int): String =
    if (minutes < MINUTES_PER_HOUR) {
        stringResource(Res.string.title_minutes, minutes)
    } else {
        stringResource(Res.string.title_hours, minutes / MINUTES_PER_HOUR, minutes % MINUTES_PER_HOUR)
    }

@Composable
internal fun timeLeft(minutes: Int): String =
    if (minutes < MINUTES_PER_HOUR) {
        stringResource(Res.string.title_minutes_left, minutes)
    } else {
        val rest = (minutes % MINUTES_PER_HOUR).toString().padStart(2, '0')
        stringResource(Res.string.title_hours_left, minutes / MINUTES_PER_HOUR, rest)
    }

private const val MINUTES_PER_HOUR = 60

/** "January 3", with the year only when it is not the one of [now]. */
@Composable
internal fun dayText(
    at: Long,
    now: Long,
) = dayText(CalendarDay.of(at), CalendarDay.of(now).year)

/** "January 3", with the year only when it is not [thisYear]. */
@Composable
internal fun dayText(
    day: CalendarDay,
    thisYear: Int,
): String {
    val month = stringArrayResource(Res.array.date_months).getOrElse(day.month - 1) { "" }
    return if (day.year == thisYear) {
        stringResource(Res.string.date_day, day.day, month)
    } else {
        stringResource(Res.string.date_day_year, day.day, month, day.year)
    }
}

/** "S2 E4 · The Longest Wave", or as much of it as is known. Null for a movie. */
@Composable
internal fun PlayTarget.episodeText(): String? = episodeText(season, number, episodeName)

@Composable
internal fun episodeText(
    season: Int?,
    number: Int?,
    name: String?,
): String? =
    when {
        season != null && number != null -> {
            stringResource(Res.string.title_episode, season, number, name ?: "").trim().removeSuffix("·").trim()
        }

        else -> {
            name
        }
    }
