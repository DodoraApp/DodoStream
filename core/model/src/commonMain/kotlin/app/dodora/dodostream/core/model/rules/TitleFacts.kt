package app.dodora.dodostream.core.model.rules

import app.dodora.dodostream.core.model.CalendarDay
import app.dodora.dodostream.core.model.MetaDetail
import app.dodora.dodostream.core.model.library.TitleKind
import app.dodora.dodostream.core.model.library.hasEnded
import app.dodora.dodostream.core.model.library.parseTime
import app.dodora.dodostream.core.model.library.yearsPattern

/** Who rates titles, and the scale people know its values in. */
enum class RatingSource(
    val key: String,
    val scale: Double,
) {
    Imdb("imdb", 10.0),
    Tomatoes("tomatoes", 100.0),
    TomatoesAudience("tomatoesAudience", 100.0),
    Metacritic("metacritic", 100.0),
    Letterboxd("letterboxd", 5.0),
    RogerEbert("rogerebert", 4.0),
    Trakt("trakt", 100.0),
    Tmdb("tmdb", 10.0),
    Mal("mal", 10.0),
}

/** What the people or critics at [source] think, on the scale of the source. */
data class SourceRating(
    val source: RatingSource,
    val value: Double,
)

/** What the details of a title say beyond what a card knows, free of any wording. */
data class TitleFacts(
    /** The year a title ended, unless it still runs. */
    val endYear: Int? = null,
    val certification: String? = null,
    /** The network of a series, the studio of a film. */
    val company: String? = null,
    /** From 0 for Monday. Empty if there are too many to name. */
    val airDays: List<Int> = emptyList(),
    val airTime: String? = null,
    /** Null if the add-on does not say. */
    val isRunning: Boolean? = null,
    val originalTitle: String? = null,
    val tagline: String? = null,
    /** Empty if the add-on names no more than the IMDb rating. */
    val ratings: List<SourceRating> = emptyList(),
)

/** [name] and [imdbRating] are those on the screen, which the card may have brought. */
fun MetaDetail.titleFacts(
    kind: TitleKind,
    name: String,
    imdbRating: String?,
): TitleFacts {
    val isSeries = kind == TitleKind.Series
    val network = networks?.firstOrNull()
    val studio = studios?.firstOrNull()
    val days =
        airDays
            .orEmpty()
            .map { Weekdays.indexOf(it.trim().lowercase()) }
            .filter { it >= 0 }
            .distinct()
    val isListed = isSeries && days.size <= MOST_AIR_DAYS
    return TitleFacts(
        endYear = parseTime(endDate)?.takeIf { hasEnded(status, null) != false }?.let { CalendarDay.of(it).year },
        certification = listOf(certificationLocal, certification, appExtras?.certification).firstOrNull { !it.isNullOrBlank() },
        company = if (isSeries) network ?: studio else studio ?: network,
        airDays = if (isListed) days else emptyList(),
        airTime = airTime?.takeIf { isListed && days.isNotEmpty() && clockTime.matches(it) },
        isRunning = hasEnded(status, releaseInfo?.let(yearsPattern::find)?.groupValues)?.not(),
        originalTitle = originalTitle?.trim()?.takeIf { it.isNotEmpty() && it.folded() != name.folded() },
        tagline = tagline?.trim()?.ifEmpty { null },
        ratings = ownRatings(imdbRating),
    )
}

/** The poster of [season]: the one of `seasons` first, then the one of `app_extras`. */
fun MetaDetail.seasonPoster(season: Int?): String? {
    if (season == null) return null
    val named = seasons?.find { it.season == season }?.poster
    return listOf(named, appExtras?.seasonPosters?.get(season)).firstNotNullOfOrNull { it?.trim()?.ifEmpty { null } }
}

/** The names of the seasons that say more than their number, by number. */
fun MetaDetail.seasonNames(): Map<Int?, String> =
    seasons
        .orEmpty()
        .distinctBy { it.season }
        .mapNotNull { season ->
            val name = season.name?.trim().orEmpty()
            (season.season to name).takeIf { name.isNotEmpty() && !name.onlyCounts(season.season) }
        }.toMap()

/** "2", "Season 2", "2. Staffel" and "第2季", and "Specials" for those without a number. */
private fun String.onlyCounts(number: Int): Boolean {
    if (number == SPECIALS && equals("specials", ignoreCase = true)) return true
    val counted = "0*$number"
    return listOf("(\\p{L}+\\s*)?$counted", "$counted\\.\\s*\\p{L}+", "第\\s*$counted\\s*[季部期]").any { Regex(it).matches(this) }
}

/** "2019–2023" for a shown year that names only the start, or null if the shown one stays. */
fun yearRange(
    shown: String?,
    endYear: Int?,
): String? {
    val start = shown?.let(startYear::matchEntire)?.groupValues?.get(1)?.toInt() ?: return null
    return when {
        endYear == null || endYear < start -> null
        endYear == start -> "$start"
        else -> "$start–$endYear"
    }
}

/**
 * The ratings in the order of the add-on. The single fields win over the same source in the list and keep its place
 * there; without one, IMDb comes first and the critics after it.
 */
private fun MetaDetail.ownRatings(imdbRating: String?): List<SourceRating> {
    val listed =
        ratings
            .orEmpty()
            .mapNotNull { rating ->
                val source = RatingSource.entries.find { it.key.equals(rating.source, ignoreCase = true) } ?: return@mapNotNull null
                val scale = rating.scale?.takeIf { it > 0 } ?: source.scale
                SourceRating(source, rating.value * source.scale / scale).takeIf { rating.value in 0.0..scale }
            }.distinctBy { it.source }
    val critics = criticRating?.takeIf { it in 0.0..RatingSource.Tomatoes.scale }
    if (listed.isEmpty() && critics == null) return emptyList()
    val all = listed.toMutableList()

    fun put(
        source: RatingSource,
        value: Double?,
        otherwise: Int,
    ) {
        if (value == null) return
        val place = all.indexOfFirst { it.source == source }
        if (place >= 0) all[place] = SourceRating(source, value) else all.add(otherwise, SourceRating(source, value))
    }
    put(RatingSource.Imdb, imdbRating?.toDoubleOrNull()?.takeIf { it in 0.0..RatingSource.Imdb.scale }, 0)
    put(RatingSource.Tomatoes, critics, all.indexOfFirst { it.source == RatingSource.Imdb } + 1)
    return all
}

private fun String.folded() = filterNot(Char::isWhitespace).lowercase()

private val Weekdays = listOf("monday", "tuesday", "wednesday", "thursday", "friday", "saturday", "sunday")
private const val MOST_AIR_DAYS = 3
private val clockTime = Regex("([01]\\d|2[0-3]):[0-5]\\d")

private val startYear = Regex("(\\d{4})\\s*[-–—]?")
