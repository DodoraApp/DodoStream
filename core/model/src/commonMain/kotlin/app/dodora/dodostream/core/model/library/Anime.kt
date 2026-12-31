package app.dodora.dodostream.core.model.library

import app.dodora.dodostream.core.model.MetaDetail

/**
 * Whether an add-on describes an anime: it names an ID that only anime have or the genre, or it is animation from Japan.
 * Add-ons write genres and countries in several languages, so an unknown spelling counts as no.
 */
val MetaDetail.isAnime: Boolean
    get() {
        if (namedIds().any { it.source.scope == IdScope.Block }) return true
        val names = genres.orEmpty().map { it.trim().lowercase() }
        if ("anime" in names) return true
        val origins =
            "${countries?.joinToString(",") ?: country.orEmpty()},${language.orEmpty()}".lowercase().split(',', '/', '|').map {
                it.trim()
            }
        return names.any { it.startsWith("anim") } && origins.any { it in Japan }
    }

private val Japan = setOf("japan", "jp", "jpn", "japón", "japão", "japon", "giappone", "japanese", "ja", "japanisch")

/** One broadcast block of a show in a mapping list. [season] is the one of the show, 0 for extras. */
data class AnimeBlock(
    val malId: Long?,
    val season: Int?,
    /** `TV`, `ONA`, `OVA`, `MOVIE` or `SPECIAL`. */
    val media: String?,
)

/**
 * The block that is the whole [season] of a show, so that its episodes have the same numbers. Null if the season
 * consists of several blocks, because nobody says where one ends and the next begins.
 */
fun List<AnimeBlock>.blockOf(season: Int): Long? {
    if (season < 1) return null
    val series = filter { it.media == "TV" }.ifEmpty { filter { it.media == "ONA" } }
    val matching = series.filter { it.season == season }
    // Without a season it is one long row of episodes, whose numbers agree only in the first season of the show.
    val block = if (matching.isEmpty() && season == 1) series.singleOrNull()?.takeIf { it.season == null } else matching.singleOrNull()
    return block?.malId
}
