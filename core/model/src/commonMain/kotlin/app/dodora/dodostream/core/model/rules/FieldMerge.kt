package app.dodora.dodostream.core.model.rules

import app.dodora.dodostream.core.model.library.TitleFields

/** One value per field: the first add-on in the user's order wins, the next ones fill gaps. */
fun mergeFields(answers: List<TitleFields>): TitleFields = answers.fold(TitleFields()) { merged, next -> merged.filledWith(next) }

/**
 * What to store after the add-ons were asked. If all of them answered, their values replace the stored ones. If one
 * failed, only gaps are filled: the missing answer may be the one the stored values came from. A field nobody names
 * always keeps its value.
 */
fun TitleFields.updatedWith(
    answers: List<TitleFields>,
    everyAddonAnswered: Boolean,
): TitleFields {
    val merged = mergeFields(answers)
    return if (everyAddonAnswered) merged.filledWith(this) else filledWith(merged)
}

fun TitleFields.filledWith(other: TitleFields): TitleFields {
    val ownPoster = poster.known()
    return TitleFields(
        name = name.known() ?: other.name.known(),
        year = year ?: other.year,
        releasedAt = releasedAt ?: other.releasedAt,
        runtimeMs = runtimeMs.known() ?: other.runtimeMs.known(),
        ended = ended ?: other.ended,
        poster = ownPoster ?: other.poster.known(),
        // The shape describes one certain image and never comes from another add-on than the image.
        posterShape = if (ownPoster != null) posterShape.known() else other.posterShape.known(),
        background = background.known() ?: other.background.known(),
        logo = logo.known() ?: other.logo.known(),
        defaultVideoId = defaultVideoId.known() ?: other.defaultVideoId.known(),
    )
}

private fun String?.known() = this?.trim()?.ifEmpty { null }

private fun Long?.known() = this?.takeIf { it > 0 }
