package app.dodora.dodostream.core.model.rules

import app.dodora.dodostream.core.model.AppExtras
import app.dodora.dodostream.core.model.MetaDetail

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
        director = director or other.director,
        cast = cast or other.cast,
        imdbRating = imdbRating or other.imdbRating,
        released = released or other.released,
        links = links or other.links,
        // Numbering differs between add-ons, so episodes come from one of them as a whole.
        videos = videos or other.videos,
        runtime = runtime or other.runtime,
        language = language or other.language,
        country = country or other.country,
        awards = awards or other.awards,
        website = website or other.website,
        status = status or other.status,
        trailerStreams = trailerStreams or other.trailerStreams,
        landscapePoster = landscapePoster or other.landscapePoster,
        animatedPoster = animatedPoster or other.animatedPoster,
        behaviorHints = behaviorHints ?: other.behaviorHints,
        collection = collection ?: other.collection,
        appExtras = appExtras?.filledWith(other.appExtras) ?: other.appExtras,
        // Per provider, so that each add-on adds what it knows.
        ids = (other.ids.orEmpty() + ids.orEmpty()).ifEmpty { null },
        originalTitle = originalTitle or other.originalTitle,
        tagline = tagline or other.tagline,
        certification = certification or other.certification,
        certificationLocal = certificationLocal or other.certificationLocal,
        ratings = ratings or other.ratings,
        criticRating = criticRating ?: other.criticRating,
        studios = studios or other.studios,
        networks = networks or other.networks,
        endDate = endDate or other.endDate,
        airDays = airDays or other.airDays,
        airTime = airTime or other.airTime,
        people = people or other.people,
        seasons = seasons or other.seasons,
        countries = countries or other.countries,
        trailers = trailers or other.trailers,
    )

/** The posters of seasons count like a field of their own, so another add-on can bring them. */
private fun AppExtras.filledWith(other: AppExtras?) = copy(seasonPosters = seasonPosters ?: other?.seasonPosters)

private infix fun String?.or(other: String?): String? = if (isNullOrBlank()) other else this

private infix fun <T> List<T>?.or(other: List<T>?): List<T>? = if (isNullOrEmpty()) other else this
