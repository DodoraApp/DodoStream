package app.dodora.dodostream.core.model.library

import app.dodora.dodostream.core.model.AddonId
import app.dodora.dodostream.core.model.MetaDetail
import app.dodora.dodostream.core.model.MetaPreview
import app.dodora.dodostream.core.model.MetaVideo
import app.dodora.dodostream.core.model.baseType
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/** What a title of the add-on's [type] is for the app. A type nobody knows plays like a movie. */
fun titleKindOf(type: String): TitleKind =
    when (baseType(type)) {
        "series", "anime" -> TitleKind.Series
        "tv", "channel" -> TitleKind.Channel
        else -> TitleKind.Movie
    }

/** What a card of a catalog says about a title: enough for a library entry until the details arrive. */
fun MetaPreview.toTitleAnswer(addon: AddonId? = null): TitleAnswer =
    MetaDetail(
        id = id,
        type = type,
        name = name,
        poster = poster,
        posterShape = posterShape,
        background = background,
        logo = logo,
        releaseInfo = releaseInfo,
        runtime = runtime,
        collection = collection,
    ).toTitleAnswer(titleKindOf(type), addon)

/** What the metadata of one add-on says about a title. */
fun MetaDetail.toTitleAnswer(
    kind: TitleKind,
    addon: AddonId? = null,
): TitleAnswer {
    val years = releaseInfo?.let(yearsPattern::find)?.groupValues
    return TitleAnswer(
        kind = kind,
        type = type,
        contentId = id,
        ids = namedIds(),
        fields =
            TitleFields(
                name = name,
                year = years?.get(1)?.toInt(),
                releasedAt = parseTime(released),
                runtimeMs = parseRuntime(runtime),
                ended = hasEnded(status, years),
                poster = poster,
                posterShape = posterShape,
                background = background,
                logo = logo,
                defaultVideoId = behaviorHints?.defaultVideoId,
            ),
        episodes = if (kind == TitleKind.Series) episodeList(id, listedVideos()) else emptyList(),
        addon = addon,
    )
}

/** The other IDs of the title, the list of an extended add-on before the single fields. */
internal fun MetaDetail.namedIds(): List<ExternalId> =
    (
        ids.orEmpty().map { (key, value) -> IdSource.entries.find { it.key == key && it != IdSource.Addon } to value } +
            listOf(
                IdSource.Imdb to imdbId,
                IdSource.Tmdb to tmdbId,
                IdSource.Tvdb to tvdbId,
                IdSource.Kitsu to kitsuId,
                IdSource.Mal to malId,
                IdSource.AniList to aniListId,
                IdSource.AniDb to aniDbId,
            )
    ).mapNotNull { (source, value) -> if (source == null) null else value.asId()?.let { ExternalId(source, it) } }
        .distinctBy { it.source }

private fun MetaDetail.listedVideos(): List<ListedVideo> {
    val videos = videos.orEmpty()
    // An ID that several videos name is one of the show, not of an episode.
    val shared = videos.flatMap { it.ids.orEmpty().toList() }.groupingBy { it }.eachCount().filterValues { it > 1 }.keys
    return videos.map { video -> video.toListedVideo(video.ids.orEmpty().filter { it.toPair() !in shared }) }
}

private fun MetaVideo.toListedVideo(ownIds: Map<String, String>): ListedVideo {
    val show = imdbId.asId()
    val place = if (show != null && imdbSeason != null && imdbEpisode != null) EpisodePlace(show, imdbSeason, imdbEpisode) else null
    return ListedVideo(
        videoId = id,
        season = season,
        number = episode,
        name = name?.ifBlank { null } ?: title,
        releasedAt = parseTime(released),
        image = thumbnail,
        refs =
            refSources.mapNotNull { source ->
                val own = ownIds[source.key].asId() ?: tvdbId.asId().takeIf { source == IdSource.Tvdb }
                val at = place.takeIf { source == IdSource.Imdb }
                if (own == null && at == null) null else EpisodeRef(source, at, own)
            },
    )
}

/** Add-ons write 0 for an ID they do not have. */
private fun String?.asId(): String? = this?.trim()?.takeIf { it.isNotEmpty() && it != "0" }

/** "2013", "2013-2023" and, for a series that still runs, "2013-", with any kind of dash. */
internal val yearsPattern = Regex("(\\d{4})\\s*([-–—])?\\s*(\\d{4})?")

internal fun hasEnded(
    status: String?,
    years: List<String>?,
): Boolean? =
    when (status?.trim()?.lowercase()) {
        "ended", "canceled", "cancelled", "finished" -> true
        "continuing", "returning series", "current", "in production", "upcoming" -> false
        else -> if (years == null || years[2].isEmpty()) null else years[3].isNotEmpty()
    }

internal fun parseTime(value: String?): Long? {
    val text = value?.trim()?.ifEmpty { null } ?: return null
    return (Instant.parseOrNull(text) ?: Instant.parseOrNull("${text}T00:00:00Z"))?.toEpochMilliseconds()
}

private val hoursPattern = Regex("(\\d{1,3})\\s*h")
private val minutesPattern = Regex("(\\d{1,4})\\s*(m|$)")

/** "24 min", "1h 52min" or a plain number of minutes. */
fun parseRuntime(value: String?): Long? {
    val text = value?.trim()?.lowercase() ?: return null
    val hours = hoursPattern.find(text)?.groupValues?.get(1)?.toInt() ?: 0
    val minutes = minutesPattern.find(text)?.groupValues?.get(1)?.toInt() ?: 0
    return (hours.hours + minutes.minutes).inWholeMilliseconds.takeIf { it > 0 }
}
