package app.dodora.dodostream.core.model.rules

import app.dodora.dodostream.core.model.MetaDetail
import app.dodora.dodostream.core.model.MetaVideo

/** The details of a title from several add-ons: per field the first one in the user's order that says something. */
fun mergeMeta(answers: List<MetaDetail>): MetaDetail? = answers.reduceOrNull { merged, next -> merged.filledWith(next) }

private fun MetaDetail.filledWith(other: MetaDetail) =
    copy(
        name = name.ifBlank { other.name },
        poster = poster or other.poster,
        // The shape describes one certain image and never comes from another add-on than the image.
        posterShape = if (poster.isNullOrBlank()) other.posterShape else posterShape,
        background = background or other.background,
        logo = logo or other.logo,
        description = description or other.description,
        releaseInfo = releaseInfo or other.releaseInfo,
        genres = genres or other.genres,
        ids = ids or other.ids,
        director = director or other.director,
        cast = cast or other.cast,
        imdbRating = imdbRating or other.imdbRating,
        released = released or other.released,
        links = links or other.links,
        // Numbering differs between add-ons, so episodes come from one of them as a whole.
        videos = videos.filledWith(other.videos),
        runtime = runtime or other.runtime,
        language = language or other.language,
        country = country or other.country,
        awards = awards or other.awards,
        website = website or other.website,
        status = status or other.status,
        trailerStreams = trailerStreams or other.trailerStreams,
        landscapePoster = landscapePoster or other.landscapePoster,
        behaviorHints = behaviorHints ?: other.behaviorHints,
        appExtras = appExtras ?: other.appExtras,
    )

private fun List<MetaVideo>?.filledWith(other: List<MetaVideo>?): List<MetaVideo>? {
    if (isNullOrEmpty()) return other
    if (other.isNullOrEmpty()) return this
    return map { video ->
        val fallback = other.firstOrNull { it.id == video.id }
        video.copy(ids = video.ids or fallback?.ids, rating = video.rating ?: fallback?.rating)
    }
}

private infix fun String?.or(other: String?): String? = if (isNullOrBlank()) other else this

private infix fun <T> List<T>?.or(other: List<T>?): List<T>? = if (isNullOrEmpty()) other else this

private infix fun Map<String, String>?.or(other: Map<String, String>?): Map<String, String>? {
    val first = this
    if (first.isNullOrEmpty()) return other
    if (other.isNullOrEmpty()) return first
    return first + other.filterKeys { it !in first }
}
