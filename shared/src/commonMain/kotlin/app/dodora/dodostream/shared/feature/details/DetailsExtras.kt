package app.dodora.dodostream.shared.feature.details

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import app.dodora.dodostream.core.data.trakt.FilmSeries
import app.dodora.dodostream.core.data.trakt.SeriesStatus
import app.dodora.dodostream.core.data.trakt.TraktFacts
import app.dodora.dodostream.core.data.trakt.TraktTitle
import app.dodora.dodostream.core.designsystem.component.DodoLoadingFade
import app.dodora.dodostream.core.designsystem.component.DodoMediaRail
import app.dodora.dodostream.core.designsystem.component.DodoMediaRailSkeleton
import app.dodora.dodostream.core.designsystem.component.DodoNotice
import app.dodora.dodostream.core.designsystem.component.DodoOfferCard
import app.dodora.dodostream.core.designsystem.component.DodoRating
import app.dodora.dodostream.core.designsystem.component.DodoStageTitle
import app.dodora.dodostream.core.designsystem.component.titlePageGutter
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.date_weekdays
import app.dodora.dodostream.core.designsystem.resources.extras_no
import app.dodora.dodostream.core.designsystem.resources.extras_off
import app.dodora.dodostream.core.designsystem.resources.extras_off_without_similar
import app.dodora.dodostream.core.designsystem.resources.extras_question
import app.dodora.dodostream.core.designsystem.resources.extras_question_without_similar
import app.dodora.dodostream.core.designsystem.resources.extras_similar
import app.dodora.dodostream.core.designsystem.resources.extras_source
import app.dodora.dodostream.core.designsystem.resources.extras_status_cancelled
import app.dodora.dodostream.core.designsystem.resources.extras_status_ended
import app.dodora.dodostream.core.designsystem.resources.extras_status_running
import app.dodora.dodostream.core.designsystem.resources.extras_yes
import app.dodora.dodostream.core.designsystem.resources.rating_audience
import app.dodora.dodostream.core.designsystem.theme.DodoRatingTone
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import app.dodora.dodostream.core.designsystem.theme.DodoWidthSizeClass
import app.dodora.dodostream.core.model.rules.RatingSource
import app.dodora.dodostream.core.model.rules.SourceRating
import app.dodora.dodostream.core.model.rules.TitleFacts
import app.dodora.dodostream.core.model.rules.yearRange
import app.dodora.dodostream.shared.title.ShownTitle
import app.dodora.dodostream.shared.title.TitleCard
import com.composables.icons.lucide.Info
import com.composables.icons.lucide.Lucide
import org.jetbrains.compose.resources.stringArrayResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

/** What the page shows beyond the add-ons, and whether it may. */
internal sealed interface DetailsExtras {
    /** Not for this title, or not in this build. The page is as if there were no Trakt. */
    data object None : DetailsExtras

    /** Nobody has decided yet. */
    data object Undecided : DetailsExtras

    data object Declined : DetailsExtras

    @Immutable
    data class On(
        val ratings: List<SourceRating> = emptyList(),
        val facts: TraktFacts? = null,
        val series: TitleRow? = null,
        /** What was answered with a yes on this page. It stays until the rows that take its place are known. */
        val answered: DetailsExtras? = null,
    ) : DetailsExtras
}

@Immutable
internal data class TitleRow(
    val name: String,
    val titles: List<ShownTitle>,
)

/** The row of similar titles. */
@Immutable
internal data class SimilarRow(
    /** Null while somebody is asked. Without any there is no row. */
    val titles: List<ShownTitle>? = emptyList(),
    /** An add-on has a list of them for this title, so Trakt is not offered for them. */
    val fromAddons: Boolean = false,
    /** Whether a yes to Trakt is part of it. */
    val asksTrakt: Boolean = false,
)

/** The film series as it is shown: only [isKnown] titles, none twice, and only with another film than [imdbId]. */
internal fun DetailsExtras.On.withRows(
    imdbId: String,
    type: String,
    series: FilmSeries?,
    isKnown: (type: String, id: String) -> Boolean,
): DetailsExtras.On {
    val films = series?.films.orEmpty().shown(imdbId, type, isKnown)
    return copy(series = if (series != null && films.isNotEmpty()) TitleRow(series.name, films) else null)
}

/** Only [isKnown] titles other than [imdbId]. */
internal fun List<TraktTitle>.shown(
    imdbId: String,
    type: String,
    isKnown: (type: String, id: String) -> Boolean,
) = filter { it.imdbId != imdbId && isKnown(type, it.imdbId) }.map { it.toShownTitle(type) }

private fun TraktTitle.toShownTitle(type: String) =
    ShownTitle(type = type, id = imdbId, name = name, posterUrl = posterUrl, year = year?.toString())

/**
 * The facts and ratings of the page: what [own] says of the add-ons comes first, Trakt adds what is missing. Ratings get
 * a line of their own once an add-on names several or Trakt is on.
 */
@Composable
internal fun DodoStageTitle.with(
    title: ShownTitle,
    own: TitleFacts,
    extras: DetailsExtras,
): DodoStageTitle {
    val trakt = extras as? DetailsExtras.On
    // The year comes first, the genres are the last of what the card brought.
    val lead = facts.take(facts.size - if (title.genres.isEmpty()) 0 else 1)
    val years = yearRange(title.year, own.endYear)
    val status = trakt?.facts?.status
    val isRunning = own.isRunning ?: (status == SeriesStatus.Running)
    val airing = if (isRunning && own.airDays.isNotEmpty()) airingText(own.airDays, own.airTime) else status?.text()
    val more = listOfNotNull(own.certification, own.company ?: trakt?.facts?.network, airing)
    val line =
        (if (years == null) lead else listOf(years) + lead.drop(1)) + more + facts.drop(lead.size) +
            // The original title is the first to go when room is short.
            listOfNotNull(own.originalTitle)
    val filled = copy(facts = line, description = description ?: own.tagline.takeIf { isComplete })
    if (trakt == null && own.ratings.isEmpty()) return filled
    val imdb = rating?.let { DodoRating("IMDb", "IMDb", it, DodoRatingTone.Imdb) }
    val listed = own.ratings.map { if (it.source == RatingSource.Imdb && imdb != null) imdb else it.shown() }
    val first = listOfNotNull(imdb.takeIf { own.ratings.none { it.source == RatingSource.Imdb } })
    val missing =
        trakt
            ?.ratings
            .orEmpty()
            .filter { added -> own.ratings.none { it.source == added.source } && (imdb == null || added.source != RatingSource.Imdb) }
            .map { it.shown() }
    val all = first + listed + missing
    val isNarrow = DodoTheme.windowSizeClass.width == DodoWidthSizeClass.Compact
    return filled.copy(rating = null, ratings = if (isNarrow) all.take(MOST_NARROW_RATINGS) else all)
}

/** "Mon, Wed 21:00". */
@Composable
private fun airingText(
    days: List<Int>,
    time: String?,
): String {
    val names = stringArrayResource(Res.array.date_weekdays)
    return listOfNotNull(days.mapNotNull(names::getOrNull).joinToString(", "), time).joinToString(" ")
}

@Composable
private fun SeriesStatus.text() =
    stringResource(
        when (this) {
            SeriesStatus.Running -> Res.string.extras_status_running
            SeriesStatus.Ended -> Res.string.extras_status_ended
            SeriesStatus.Cancelled -> Res.string.extras_status_cancelled
        },
    )

@Composable
private fun SourceRating.shown(): DodoRating {
    fun percent(
        name: String,
        label: String,
        tone: DodoRatingTone,
    ) = DodoRating(name, label, "${value.roundToInt()}%", tone)

    fun decimal(
        name: String,
        label: String = name,
        tone: DodoRatingTone = DodoRatingTone.Neutral,
    ) = DodoRating(name, label, value.oneDecimal(), tone)

    return when (source) {
        RatingSource.Imdb -> {
            decimal("IMDb", tone = DodoRatingTone.Imdb)
        }

        RatingSource.Tomatoes -> {
            percent("Rotten Tomatoes", "RT", DodoRatingTone.RottenTomatoes)
        }

        RatingSource.TomatoesAudience -> {
            percent(
                stringResource(Res.string.rating_audience, "Rotten Tomatoes"),
                stringResource(Res.string.rating_audience, "RT"),
                DodoRatingTone.RottenTomatoes,
            )
        }

        RatingSource.Metacritic -> {
            DodoRating("Metacritic", "Metacritic", "${value.roundToInt()}", DodoRatingTone.Neutral)
        }

        RatingSource.Letterboxd -> {
            decimal("Letterboxd")
        }

        RatingSource.RogerEbert -> {
            decimal("Roger Ebert")
        }

        RatingSource.Trakt -> {
            percent("Trakt", "Trakt", DodoRatingTone.Trakt)
        }

        RatingSource.Tmdb -> {
            decimal("TMDB")
        }

        RatingSource.Mal -> {
            decimal("MyAnimeList", "MAL")
        }
    }
}

private const val MOST_NARROW_RATINGS = 3

internal fun Double.oneDecimal(): String = (this * 10).roundToInt().let { "${it / 10}.${it % 10}" }

/** Two rows, so that focus finds its way from one to the other. */
internal const val OFFER_ROW = "extras-offer"
internal const val OFF_ROW = "extras-off"

@Composable
internal fun ExtrasOffer(
    isLoading: Boolean,
    hasSimilar: Boolean,
    onAnswer: (Boolean) -> Unit,
) {
    var isAsking by rememberSaveable { mutableStateOf(false) }
    DodoOfferCard(
        title = stringResource(if (hasSimilar) Res.string.extras_question_without_similar else Res.string.extras_question),
        text = stringResource(Res.string.extras_source),
        acceptLabel = stringResource(Res.string.extras_yes),
        onAccept = { isAsking = true },
        declineLabel = stringResource(Res.string.extras_no),
        onDecline = { onAnswer(false) },
        focusRow = OFFER_ROW,
        loading = isLoading,
        modifier = Modifier.padding(horizontal = titlePageGutter()).testTag("details-extras-offer"),
    )
    if (isAsking) ExtrasDialog(onAnswer, onClose = { isAsking = false }, hasSimilar)
}

@Composable
internal fun ExtrasOff(
    isLoading: Boolean,
    hasSimilar: Boolean,
    onTurnOn: () -> Unit,
) {
    var isAsking by rememberSaveable { mutableStateOf(false) }
    DodoNotice(
        text = stringResource(if (hasSimilar) Res.string.extras_off_without_similar else Res.string.extras_off),
        icon = Lucide.Info,
        actionLabel = stringResource(Res.string.extras_yes),
        onRetry = { isAsking = true },
        loading = isLoading,
        focusRow = OFF_ROW,
        modifier = Modifier.padding(horizontal = titlePageGutter()).testTag("details-extras-off"),
    )
    if (isAsking) ExtrasDialog({ if (it) onTurnOn() }, onClose = { isAsking = false }, hasSimilar)
}

/** Null [titles] are still on their way: the row keeps its name and the room of its cards. */
@Composable
internal fun SimilarTitles(
    titles: List<ShownTitle>?,
    myList: Set<String>,
    onOpen: (ShownTitle) -> Unit,
    onToggleMyList: (ShownTitle) -> Unit,
) {
    val name = stringResource(Res.string.extras_similar)
    DodoLoadingFade(
        isLoading = titles == null,
        placeholder = {
            DodoMediaRailSkeleton(
                title = name,
                contentPadding = PaddingValues(horizontal = titlePageGutter()),
                captioned = true,
                modifier = Modifier.testTag("details-related-loading"),
            )
        },
        waits = false,
    ) { ExtraTitles(name, "related", titles.orEmpty(), myList, onOpen, onToggleMyList) }
}

@Composable
internal fun ExtraTitles(
    name: String,
    id: String,
    titles: List<ShownTitle>,
    myList: Set<String>,
    onOpen: (ShownTitle) -> Unit,
    onToggleMyList: (ShownTitle) -> Unit,
) = DodoMediaRail(
    title = name,
    items = titles,
    key = { it.key },
    contentPadding = PaddingValues(horizontal = titlePageGutter()),
    focusId = id,
    modifier = Modifier.testTag("details-$id"),
) { title ->
    TitleCard(title, title.key in myList, onOpen, onToggleMyList, Modifier.testTag("details-$id-${title.id}"))
}
