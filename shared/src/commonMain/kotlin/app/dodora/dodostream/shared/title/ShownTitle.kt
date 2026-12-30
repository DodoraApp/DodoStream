package app.dodora.dodostream.shared.title

import androidx.compose.runtime.Immutable
import app.dodora.dodostream.core.model.MetaDetail
import app.dodora.dodostream.core.model.MetaPreview
import app.dodora.dodostream.core.model.isCollection
import app.dodora.dodostream.core.model.isCollectionType
import app.dodora.dodostream.core.model.library.JournalTitle
import app.dodora.dodostream.core.model.library.SavedPosition
import app.dodora.dodostream.core.model.library.TitleAnswer
import app.dodora.dodostream.core.model.library.TitleFields
import app.dodora.dodostream.core.model.library.TitleKind
import app.dodora.dodostream.core.model.library.parseRuntime
import app.dodora.dodostream.core.model.library.titleKindOf
import app.dodora.dodostream.core.model.olderCollectionBlock
import app.dodora.dodostream.shared.artwork.libraryArtwork
import kotlinx.serialization.Serializable
import kotlin.math.ceil

/** A title with everything the hero and the stage can use. Only [id], [type] and [name] are certain. */
@Immutable
@Serializable
internal data class ShownTitle(
    /** Type and ID of the add-on, unchanged, for requests. */
    val type: String,
    val id: String,
    val name: String,
    val backdropUrl: String? = null,
    val posterUrl: String? = null,
    val posterShape: String? = null,
    /** For a landscape card, where the poster would be cropped. */
    val landscapeUrl: String? = null,
    val logoUrl: String? = null,
    /** A moving version of the poster. Only titles from add-ons have one, never the cards of the library. */
    val animatedPosterUrl: String? = null,
    val rating: String? = null,
    val year: String? = null,
    val minutes: Int? = null,
    val genres: List<String> = emptyList(),
    val description: String? = null,
    /** What the add-on says. */
    val isLive: Boolean? = null,
    val isCollection: Boolean = false,
    /** Navigation provenance for the older collection form, never written to the library. */
    val fromCollectionCatalog: Boolean = false,
) {
    /** Whether it is expected to have no beginning and no end. Only playing it shows how it is. */
    val seemsLive: Boolean get() = isLive ?: (kind == TitleKind.Channel)

    /** Never for Live TV, whichever of the two says so: a channel by its type, or an add-on about a title of another type. */
    val isDownloadable: Boolean get() = !isCollection && kind != TitleKind.Channel && isLive != true
    val kind: TitleKind get() = titleKindOf(type)
    val key: String get() = "$type/$id"

    /** The picture of the card where that is wider than high. The poster of a collection often is, and has no other picture. */
    val widePosterUrl: String? get() = landscapeUrl ?: posterUrl.takeIf { posterShape.equals("landscape", ignoreCase = true) }
}

internal fun MetaPreview.toShownTitle(fromCollectionCatalog: Boolean = false) =
    ShownTitle(
        type = type,
        id = id,
        name = name,
        backdropUrl = background.known(),
        posterUrl = poster.known(),
        posterShape = posterShape.known(),
        landscapeUrl = landscapePoster.known(),
        logoUrl = logo.known(),
        animatedPosterUrl = animatedPoster.known(),
        rating = imdbRating.known(),
        // "2022-2024" and "2025-", as add-ons write them.
        year = releaseInfo.known()?.replace('-', '–'),
        minutes = minutesOf(runtime),
        genres = genres.orEmpty().filter { it.isNotBlank() }.take(MOST_GENRES),
        description = description.known(),
        isLive = behaviorHints?.isLive,
        isCollection = isCollection,
        fromCollectionCatalog = fromCollectionCatalog,
    )

internal fun JournalTitle.toShownTitle() =
    ShownTitle(
        type = type,
        id = contentId,
        name = name,
        backdropUrl = background?.let(::libraryArtwork),
        posterUrl = poster?.let(::libraryArtwork),
        posterShape = posterShape,
        logoUrl = logo?.let(::libraryArtwork),
        year = year?.toString(),
        isCollection = isCollectionType(type),
    )

/** What the card did not know, from the details. Nothing that is on the screen already changes. */
internal fun ShownTitle.filledWith(details: MetaDetail): ShownTitle {
    val filled = filledWith(details.toPreview().toShownTitle())
    return if (details.olderCollectionBlock(fromCollectionCatalog) != null) filled.copy(isCollection = true) else filled
}

internal fun ShownTitle.filledWith(other: ShownTitle) =
    copy(
        // Only a link opens a page without a name, and then without a poster as well.
        name = name.ifBlank { other.name },
        posterUrl = posterUrl ?: other.posterUrl.takeIf { name.isBlank() },
        posterShape = posterShape ?: other.posterShape.takeIf { name.isBlank() },
        backdropUrl = backdropUrl ?: other.backdropUrl,
        logoUrl = logoUrl ?: other.logoUrl,
        landscapeUrl = landscapeUrl ?: other.landscapeUrl,
        rating = rating ?: other.rating,
        year = year ?: other.year,
        minutes = minutes ?: other.minutes,
        genres = genres.ifEmpty { other.genres },
        description = description ?: other.description,
        isLive = isLive ?: other.isLive,
        isCollection = isCollection || other.isCollection,
        fromCollectionCatalog = fromCollectionCatalog || other.fromCollectionCatalog,
    )

/** For the library, which learns the rest by itself. */
internal fun ShownTitle.toAnswer() =
    TitleAnswer(
        kind = kind,
        type = type,
        contentId = id,
        fields =
            TitleFields(
                // A page opened by a link has none yet.
                name = name.ifBlank { null },
                year = year?.take(YEAR_DIGITS)?.toIntOrNull(),
                poster = posterUrl,
                posterShape = posterShape,
                background = backdropUrl,
                logo = logoUrl,
            ),
    )

/** How much of the video was watched, from 0 to 1. */
internal val SavedPosition.progress: Float? get() = if (durationMs > 0) positionMs.toFloat() / durationMs else null

internal val SavedPosition.minutesLeft: Int? get() = if (durationMs > 0) minutes(durationMs - positionMs) else null

/** Started minutes count, so the last one is never "0 minutes left". */
private fun minutes(millis: Long) = ceil(millis / MINUTE_MILLIS.toDouble()).toInt()

private fun String?.known() = this?.trim()?.ifEmpty { null }

private fun minutesOf(runtime: String?): Int? = parseRuntime(runtime)?.let { (it / MINUTE_MILLIS).toInt() }

private const val MINUTE_MILLIS = 60_000
private const val MOST_GENRES = 3
private const val YEAR_DIGITS = 4
