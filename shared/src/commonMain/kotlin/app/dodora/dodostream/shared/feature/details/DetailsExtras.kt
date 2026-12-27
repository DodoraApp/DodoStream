package app.dodora.dodostream.shared.feature.details

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import app.dodora.dodostream.core.data.trakt.FilmSeries
import app.dodora.dodostream.core.data.trakt.RatingSource
import app.dodora.dodostream.core.data.trakt.SeriesStatus
import app.dodora.dodostream.core.data.trakt.SourceRating
import app.dodora.dodostream.core.data.trakt.TraktFacts
import app.dodora.dodostream.core.data.trakt.TraktTitle
import app.dodora.dodostream.core.designsystem.component.DodoDialog
import app.dodora.dodostream.core.designsystem.component.DodoDialogAction
import app.dodora.dodostream.core.designsystem.component.DodoMediaRail
import app.dodora.dodostream.core.designsystem.component.DodoNotice
import app.dodora.dodostream.core.designsystem.component.DodoOfferCard
import app.dodora.dodostream.core.designsystem.component.DodoRating
import app.dodora.dodostream.core.designsystem.component.DodoStageTitle
import app.dodora.dodostream.core.designsystem.component.DodoText
import app.dodora.dodostream.core.designsystem.component.titlePageGutter
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.extras_dialog
import app.dodora.dodostream.core.designsystem.resources.extras_dialog_adds
import app.dodora.dodostream.core.designsystem.resources.extras_dialog_adds_about
import app.dodora.dodostream.core.designsystem.resources.extras_dialog_keeps
import app.dodora.dodostream.core.designsystem.resources.extras_dialog_keeps_about
import app.dodora.dodostream.core.designsystem.resources.extras_dialog_scope
import app.dodora.dodostream.core.designsystem.resources.extras_dialog_sends
import app.dodora.dodostream.core.designsystem.resources.extras_dialog_sends_about
import app.dodora.dodostream.core.designsystem.resources.extras_no
import app.dodora.dodostream.core.designsystem.resources.extras_off
import app.dodora.dodostream.core.designsystem.resources.extras_question
import app.dodora.dodostream.core.designsystem.resources.extras_question_about
import app.dodora.dodostream.core.designsystem.resources.extras_status_cancelled
import app.dodora.dodostream.core.designsystem.resources.extras_status_ended
import app.dodora.dodostream.core.designsystem.resources.extras_status_running
import app.dodora.dodostream.core.designsystem.resources.extras_yes
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoRatingTone
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import app.dodora.dodostream.shared.title.ShownTitle
import app.dodora.dodostream.shared.title.TitleCard
import com.composables.icons.lucide.Info
import com.composables.icons.lucide.Lucide
import org.jetbrains.compose.resources.StringResource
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
        val similar: List<ShownTitle> = emptyList(),
        /** What was answered with a yes on this page. It stays until the rows that take its place are known. */
        val answered: DetailsExtras? = null,
    ) : DetailsExtras
}

@Immutable
internal data class TitleRow(
    val name: String,
    val titles: List<ShownTitle>,
)

/** The rows as they are shown: only [isKnown] titles, none twice, and a series only with another film than [imdbId]. */
internal fun DetailsExtras.On.withRows(
    imdbId: String,
    type: String,
    series: FilmSeries?,
    similar: List<TraktTitle>,
    isKnown: (type: String, id: String) -> Boolean,
): DetailsExtras.On {
    fun List<TraktTitle>.shown() = filter { it.imdbId != imdbId && isKnown(type, it.imdbId) }.map { it.toShownTitle(type) }
    val films = series?.films.orEmpty().shown()
    return copy(
        series = if (series != null && films.isNotEmpty()) TitleRow(series.name, films) else null,
        similar = similar.shown().filter { title -> films.none { it.key == title.key } },
    )
}

private fun TraktTitle.toShownTitle(type: String) =
    ShownTitle(type = type, id = imdbId, name = name, posterUrl = posterUrl, year = year?.toString())

/**
 * The facts and ratings of Trakt beside those of the add-on, which come first. The [certification] is always the one of
 * the add-on, because Trakt knows only that of the USA.
 */
@Composable
internal fun DodoStageTitle.with(
    certification: String?,
    extras: DetailsExtras,
): DodoStageTitle {
    if (extras !is DetailsExtras.On) return copy(facts = facts.take(2) + listOfNotNull(certification) + facts.drop(2))
    val status = extras.facts?.status?.text()
    val own = rating?.let { DodoRating("IMDb", "IMDb", it, DodoRatingTone.Imdb) }
    val others = extras.ratings.filter { own == null || it.source != RatingSource.Imdb }.map { it.shown() }
    // The genres stay last: they are the first to go when room is short.
    val more = listOfNotNull(certification, extras.facts?.network, status)
    return copy(rating = null, facts = facts.take(2) + more + facts.drop(2), ratings = listOfNotNull(own) + others)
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

private fun SourceRating.shown(): DodoRating =
    when (source) {
        RatingSource.Imdb -> DodoRating("IMDb", "IMDb", value.oneDecimal(), DodoRatingTone.Imdb)
        RatingSource.RottenTomatoes -> DodoRating("Rotten Tomatoes", "RT", "${value.roundToInt()}%", DodoRatingTone.RottenTomatoes)
        RatingSource.Metacritic -> DodoRating("Metacritic", "MC", value.roundToInt().toString(), DodoRatingTone.Metacritic)
        RatingSource.Letterboxd -> DodoRating("Letterboxd", "LB", "${value.oneDecimal()}/5", DodoRatingTone.Letterboxd)
        RatingSource.Trakt -> DodoRating("Trakt", "Trakt", "${(value * PERCENT_PER_POINT).roundToInt()}%", DodoRatingTone.Trakt)
    }

private const val PERCENT_PER_POINT = 10

private fun Double.oneDecimal(): String = (this * 10).roundToInt().let { "${it / 10}.${it % 10}" }

/** Two rows, so that focus finds its way from one to the other. */
internal const val OFFER_ROW = "extras-offer"
internal const val OFF_ROW = "extras-off"

@Composable
internal fun ExtrasOffer(
    isLoading: Boolean,
    onAnswer: (Boolean) -> Unit,
) = DodoOfferCard(
    title = stringResource(Res.string.extras_question),
    text = stringResource(Res.string.extras_question_about),
    acceptLabel = stringResource(Res.string.extras_yes),
    onAccept = { onAnswer(true) },
    declineLabel = stringResource(Res.string.extras_no),
    onDecline = { onAnswer(false) },
    focusRow = OFFER_ROW,
    loading = isLoading,
    modifier = Modifier.padding(horizontal = titlePageGutter()).testTag("details-extras-offer"),
)

@Composable
internal fun ExtrasOff(
    isLoading: Boolean,
    onTurnOn: () -> Unit,
) {
    var isAsking by rememberSaveable { mutableStateOf(false) }
    DodoNotice(
        text = stringResource(Res.string.extras_off),
        icon = Lucide.Info,
        actionLabel = stringResource(Res.string.extras_yes),
        onRetry = { isAsking = true },
        loading = isLoading,
        focusRow = OFF_ROW,
        modifier = Modifier.padding(horizontal = titlePageGutter()).testTag("details-extras-off"),
    )
    if (isAsking) ExtrasDialog(onTurnOn, onClose = { isAsking = false })
}

/** Says in full what Trakt gets, before somebody who has declined turns it on after all. */
@Composable
private fun ExtrasDialog(
    onTurnOn: () -> Unit,
    onClose: () -> Unit,
) = DodoDialog(
    title = stringResource(Res.string.extras_dialog),
    onDismissRequest = onClose,
    confirm =
        DodoDialogAction(stringResource(Res.string.extras_yes)) {
            onClose()
            onTurnOn()
        },
    modifier = Modifier.testTag("extras-dialog"),
    dismiss = DodoDialogAction(stringResource(Res.string.extras_no), onClose),
    wide = true,
) {
    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.m)) {
        ExtrasTerm(Res.string.extras_dialog_adds, Res.string.extras_dialog_adds_about)
        ExtrasTerm(Res.string.extras_dialog_sends, Res.string.extras_dialog_sends_about)
        ExtrasTerm(Res.string.extras_dialog_keeps, Res.string.extras_dialog_keeps_about)
        DodoText(
            stringResource(Res.string.extras_dialog_scope),
            style = DodoTheme.typography.bodySmall,
            color = DodoTheme.colors.onSurfaceVariant,
        )
    }
}

@Composable
private fun ExtrasTerm(
    name: StringResource,
    about: StringResource,
) = Column(verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.xs)) {
    DodoText(stringResource(name), style = DodoTheme.typography.subtitle, color = DodoTheme.colors.onSurface)
    DodoText(stringResource(about), style = DodoTheme.typography.bodySmall, color = DodoTheme.colors.onSurfaceVariant)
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
