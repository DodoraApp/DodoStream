package app.dodora.dodostream.core.model.library

/** What an ID stands for. Both kinds of number exist for the same anime, but they do not mean the same thing. */
enum class IdScope {
    /** The whole show, with all its seasons. */
    Show,

    /** One broadcast block of an anime, often a season or half of one. */
    Block,
}

/** Whose number an ID is. A null [scope] says nothing about it: Simkl counts anime by block and the rest by show. */
enum class IdSource(
    val key: String,
    val scope: IdScope?,
) {
    /** The unchanged ID of an add-on. */
    Addon("addon", null),
    Imdb("imdb", IdScope.Show),
    Tmdb("tmdb", IdScope.Show),
    Tvdb("tvdb", IdScope.Show),
    Trakt("trakt", IdScope.Show),
    Simkl("simkl", null),
    Kitsu("kitsu", IdScope.Block),
    Mal("mal", IdScope.Block),
    AniList("anilist", IdScope.Block),
    AniDb("anidb", IdScope.Block),
    ;

    companion object {
        fun of(key: String): IdSource = entries.first { it.key == key }
    }
}

data class ExternalId(
    val source: IdSource,
    val value: String,
)

private val imdbId = Regex("tt\\d+")
private val numberedId = Regex("([a-z]+):(\\d+)")

/** The database an add-on's ID belongs to, such as `tt2560140` or `kitsu:41982`. Null for an ID of the add-on's own. */
fun externalIdOf(contentId: String): ExternalId? {
    if (imdbId.matches(contentId)) return ExternalId(IdSource.Imdb, contentId)
    val (prefix, number) = numberedId.matchEntire(contentId)?.destructured ?: return null
    val source = IdSource.entries.find { it.key == prefix && it != IdSource.Addon && it != IdSource.Imdb } ?: return null
    return ExternalId(source, number)
}

val Iterable<ExternalId>.scope: IdScope?
    get() = firstNotNullOfOrNull { it.source.scope }

/**
 * The IDs that belong to the title of this answer, its own first. An answer about a broadcast block may also name the
 * show, and the other way round. That other ID belongs to another title and is left out. A movie has no seasons, so all
 * its IDs mean the same.
 */
fun TitleAnswer.ownIds(): List<ExternalId> {
    val own = externalIdOf(contentId)
    val named = listOfNotNull(own) + ids.filter { it.value.isNotBlank() && it.source != IdSource.Addon }
    val all = listOf(ExternalId(IdSource.Addon, contentId)) + named.distinctBy { it.source }
    if (!kind.hasScopes) return all
    val scope = own?.source?.scope ?: IdScope.Block.takeIf { block -> named.any { it.source.scope == block } } ?: named.scope
    return all.filter { it.source.scope == null || it.source.scope == scope }
}

/** Only a series is cut into broadcast blocks. */
val TitleKind.hasScopes: Boolean get() = this == TitleKind.Series

/**
 * Whether two groups of IDs can stand for one title. They cannot if one means a block and the other a show, or if a
 * database gives them different numbers: then one of the sources that connected them is wrong.
 */
fun canBeOneTitle(
    kind: TitleKind,
    first: Collection<ExternalId>,
    second: Collection<ExternalId>,
): Boolean {
    val scopes = setOfNotNull(first.scope, second.scope)
    return (!kind.hasScopes || scopes.size < 2) &&
        first.none { one ->
            one.source != IdSource.Addon &&
                second.any { it.source == one.source } &&
                second.none { it == one }
        }
}
