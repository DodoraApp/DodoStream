package app.dodora.dodostream.shared.feature.details

import androidx.compose.runtime.Immutable
import app.dodora.dodostream.core.model.EpisodeKey
import app.dodora.dodostream.core.model.MetaDetail
import app.dodora.dodostream.core.model.MetaTrailer
import app.dodora.dodostream.core.model.MetaVideo
import app.dodora.dodostream.core.model.PersonRole
import app.dodora.dodostream.core.model.library.EpisodeState
import app.dodora.dodostream.core.model.library.JournalEpisode
import app.dodora.dodostream.core.model.library.MarkScope
import app.dodora.dodostream.core.model.library.TitleJournal
import app.dodora.dodostream.core.model.library.TitleKind
import app.dodora.dodostream.core.model.rules.MainAction
import app.dodora.dodostream.core.model.rules.RatingSource
import app.dodora.dodostream.core.model.rules.SPECIALS
import app.dodora.dodostream.core.model.rules.TitleFacts
import app.dodora.dodostream.core.model.rules.episodesToMark
import app.dodora.dodostream.core.model.rules.includes
import app.dodora.dodostream.core.model.streams.isPeerToPeerAddress
import app.dodora.dodostream.shared.title.ShownTitle

/** What the page of a title shows, free of any wording. It is there at once and fills up. */
@Immutable
internal data class DetailsState(
    val title: ShownTitle,
    val facts: TitleFacts = TitleFacts(),
    /** Null until it is certain. */
    val action: MainAction? = null,
    val hasNewEpisode: Boolean = false,
    val isInMyList: Boolean = false,
    val marks: Marks = Marks(),
    val seasons: DetailsSeasons? = null,
    val people: List<DetailsPerson> = emptyList(),
    val trailers: List<DetailsTrailer> = emptyList(),
    /** Whether something more is on its way. */
    val isLoading: Boolean = true,
    /** An add-on did not answer, and that leaves a gap on the page. */
    val isIncomplete: Boolean = false,
)

/** What marking can change: nothing is offered that does nothing. */
@Immutable
internal data class Marks(
    val watched: Boolean = false,
    val unwatched: Boolean = false,
)

/**
 * [numbers] in the order of the list; null stands for episodes without a season. [names] are those the add-on gives
 * them, [overview] and [posterUrl] belong to the selected one.
 */
@Immutable
internal data class DetailsSeasons(
    val numbers: List<Int?>,
    val selected: Int?,
    val episodes: List<DetailsEpisode>,
    /** The episode the rail opens on. */
    val next: EpisodeKey?,
    val marks: Marks,
    val names: Map<Int?, String> = emptyMap(),
    val overview: String? = null,
    val posterUrl: String? = null,
)

/** [video] is what the add-on says about the episode beyond the library. */
@Immutable
internal data class DetailsEpisode(
    val state: EpisodeState,
    val isReleased: Boolean,
    private val video: MetaVideo?,
) {
    val key: EpisodeKey get() = state.episode.key
    val overview: String? get() = video?.overview?.trim()?.ifEmpty { null }
    val isFiller: Boolean get() = video?.filler == true
    val isRecap: Boolean get() = video?.recap == true

    /** From 0 to 10. Add-ons write 0 for an episode nobody has rated. */
    val rating: Double? get() = video?.rating?.takeIf { it > 0 && it <= RatingSource.Imdb.scale }
}

internal data class DetailsPerson(
    val name: String,
    val role: PersonRole,
    val character: String? = null,
    val photoUrl: String? = null,
    /** The add-on's ID of the person. Nothing uses it yet: it is for the page of a person. */
    val id: String? = null,
)

internal data class DetailsTrailer(
    /** Null for a trailer that is no video of YouTube. */
    val youTubeId: String?,
    val name: String?,
    val url: String = "https://www.youtube.com/watch?v=$youTubeId",
) {
    val imageUrl: String? get() = youTubeId?.let { "https://i.ytimg.com/vi/$it/mqdefault.jpg" }
}

/**
 * The people an extended add-on names, directors and creators first. Without them, the directors and then the cast from
 * the other fields of the add-on.
 */
internal fun MetaDetail.people(): List<DetailsPerson> {
    val named = people.orEmpty()
    if (named.isNotEmpty()) {
        return named
            .sortedBy { it.role.place }
            .distinctBy { it.name }
            .map { DetailsPerson(it.name, it.role, it.character, it.photo, it.id) }
    }
    val directors =
        appExtras?.directors.orEmpty().map { DetailsPerson(it.name, PersonRole.Director, photoUrl = it.photo) }.ifEmpty {
            director.orEmpty().ifEmpty { linked("director") }.map { DetailsPerson(it, PersonRole.Director) }
        }
    val actors =
        appExtras?.cast.orEmpty().map { DetailsPerson(it.name, PersonRole.Actor, it.character?.ifBlank { null }, it.photo) }.ifEmpty {
            cast.orEmpty().ifEmpty { linked("actor", "cast") }.map { DetailsPerson(it, PersonRole.Actor) }
        }
    return (directors + actors).filter { it.name.isNotBlank() }.distinctBy { it.name to it.role }
}

private val PersonRole.place: Int
    get() =
        when (this) {
            PersonRole.Director, PersonRole.Creator -> 0
            PersonRole.Actor -> 1
            PersonRole.GuestStar -> 2
            PersonRole.Writer -> 3
            PersonRole.Producer -> 4
            PersonRole.Composer -> 5
        }

/** Newer add-ons name people only as links, some of them in the plural. */
private fun MetaDetail.linked(vararg categories: String): List<String> =
    links.orEmpty().filter { it.category.lowercase().removeSuffix("s") in categories }.map { it.name }

internal fun MetaDetail.trailers(): List<DetailsTrailer> {
    val named = trailers.orEmpty().mapNotNull { it.shown() }
    val streams =
        trailerStreams
            .orEmpty()
            .filter { youTubeId.matches(it.ytId) }
            .map { DetailsTrailer(it.ytId, it.title.trim().ifEmpty { null }) }
    return (named + streams).distinctBy { it.url }
}

/** Null if the source is neither a video of YouTube nor an address a browser may open. */
private fun MetaTrailer.shown(): DetailsTrailer? {
    val video = youTubeAddress.matchEntire(source)?.groupValues?.get(1) ?: source.takeIf(youTubeId::matches)
    // A word such as "Teaser" says more than "Trailer".
    val word = type?.takeIf { readableWord.matches(it) && !it.equals("trailer", ignoreCase = true) }
    val title = name?.trim() ?: word?.replaceFirstChar { it.uppercase() }
    return when {
        video != null -> DetailsTrailer(video, title)
        webAddress.matches(source) && !isPeerToPeerAddress(source) -> DetailsTrailer(null, title, source)
        else -> null
    }
}

private val youTubeId = Regex("[A-Za-z0-9_-]{6,20}")
private val youTubeAddress =
    Regex(
        """https?://(?:youtu\.be/|(?:(?:www|m)\.)?youtube\.com/(?:watch\?(?:[^#]*&)?v=|embed/|shorts/))([A-Za-z0-9_-]{6,20})(?:[?&#/].*)?""",
        RegexOption.IGNORE_CASE,
    )
private val webAddress = Regex("""https?://[^\s/?#]+([/?#]\S*)?""", RegexOption.IGNORE_CASE)
private val readableWord = Regex("""\p{L}{3,20}""")

/** What "Mark as watched" and "Mark as unwatched" would do for [scope]. */
internal fun TitleJournal.marks(
    kind: TitleKind,
    scope: MarkScope,
    now: Long,
): Marks {
    val all =
        when (kind) {
            TitleKind.Movie -> listOf(JournalEpisode(EpisodeKey.Title))
            TitleKind.Series -> episodes
            TitleKind.Channel -> emptyList()
        }
    return Marks(
        watched = episodesToMark(all, watched, scope, now).isNotEmpty(),
        unwatched = all.any { it.key in watched && scope.includes(it) },
    )
}

/**
 * The season the page opens with: the one somebody is in the middle of. That is the season of what plays next, or the one
 * that goes on with an episode still to come. Whoever has seen nothing, or everything, gets the first one, and never
 * the specials if there is something else.
 */
internal fun TitleJournal.openingSeason(action: MainAction): Int? {
    val episode =
        when (action) {
            is MainAction.Play -> {
                action.episode
            }

            is MainAction.Wait -> {
                action.episode?.takeIf { coming -> episodes.any { it.season == coming.season && it.key in watched } }
            }

            MainAction.WatchLive -> {
                null
            }
        }
    val listed = episode?.let { wanted -> episodes.find { it.key == wanted.key } }
    return (listed ?: episodes.find { it.season != SPECIALS } ?: episodes.firstOrNull())?.season
}
