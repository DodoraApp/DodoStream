package app.dodora.dodostream.core.model.library

import app.dodora.dodostream.core.model.EpisodeKey

/** An episode under the number its source gives it. */
data class Episode(
    val key: EpisodeKey,
    /** The add-on's own ID, for requests. */
    val videoId: String,
    val season: Int? = null,
    val number: Int? = null,
    val name: String? = null,
    val releasedAt: Long? = null,
    val image: String? = null,
    val runtimeMs: Long? = null,
    val refs: List<EpisodeRef> = emptyList(),
) {
    val isSpecial get() = season == 0
}

/** The same episode in a show database: its [place] there, the database's own [externalId] of the episode, or both. */
data class EpisodeRef(
    val source: IdSource,
    val place: EpisodePlace? = null,
    val externalId: String? = null,
) {
    init {
        require(place != null || externalId != null) { "a reference has to point somewhere" }
    }
}

data class EpisodePlace(
    val series: String,
    val season: Int,
    val number: Int,
)

/** A video of an add-on before it has a key. */
data class ListedVideo(
    val videoId: String,
    val season: Int? = null,
    val number: Int? = null,
    val name: String? = null,
    val releasedAt: Long? = null,
    val image: String? = null,
    val runtimeMs: Long? = null,
    val refs: List<EpisodeRef> = emptyList(),
)

/**
 * Release time of an entry that a source lists before the episode exists. It lies after every real date (year 9999), so
 * the entry counts as not released everywhere. A missing date would count as released.
 */
const val NOT_RELEASED_YET = 253_402_300_799_000L

/** So many entries of one kind at the end of a list are placeholders (start value). */
const val PLACEHOLDER_RUN = 30

/**
 * The episodes of the title [contentId] in the order they are watched, specials last. Seasons stay as the add-on cuts
 * them. A second video with the same numbers is kept under its video ID.
 */
fun episodeList(
    contentId: String,
    videos: List<ListedVideo>,
): List<Episode> {
    val taken = mutableSetOf<EpisodeKey>()
    val episodes =
        videos
            .filter { it.videoId.isNotBlank() }
            .distinctBy { it.videoId }
            .map { video ->
                val numbered = if (video.season != null && video.number != null) EpisodeKey.of(video.season, video.number) else null
                val key = numbered?.takeIf(taken::add) ?: EpisodeKey.ofVideo(video.videoId)
                Episode(
                    key = key,
                    videoId = video.videoId,
                    season = video.season,
                    number = video.number,
                    name = video.name?.trim()?.ifEmpty { null },
                    releasedAt = video.releasedAt,
                    image = video.image?.ifBlank { null },
                    runtimeMs = video.runtimeMs?.takeIf { it > 0 },
                    refs = video.refs.withOwnPlace(contentId, video.videoId),
                )
            }
    val (specials, regular) = episodes.partition { it.isSpecial }
    return regular.inOrder().withoutFalseDates() + specials.inOrder()
}

/** Add-ons list episodes in any order. Numbers decide where all have them, else the order of the add-on. */
private fun List<Episode>.inOrder(): List<Episode> =
    if (all { it.season != null && it.number != null }) sortedWith(compareBy({ it.season }, { it.number })) else this

/**
 * A run at the end of the list with one release time and no real names is a row of placeholders. If the whole list looks
 * like that, it is a series released in one go whose episodes have no names.
 */
private fun List<Episode>.withoutFalseDates(): List<Episode> {
    val time = lastOrNull()?.releasedAt ?: return this
    val run = takeLastWhile { it.releasedAt == time && !it.hasRealName }.size
    if (run < PLACEHOLDER_RUN || run == size) return this
    return dropLast(run) + takeLast(run).map { it.copy(releasedAt = NOT_RELEASED_YET) }
}

private val notInWord = Regex("[^\\p{L}\\d]+")
private val numberWithLabel = Regex("\\p{L}*\\d+(\\p{L}\\d*)?")

/** "Episode 12", "Folge 3", "S01E04" and "第12話" only repeat the number and identify nothing. */
val Episode.hasRealName: Boolean
    get() {
        val words = name.orEmpty().split(notInWord).filter { it.isNotEmpty() }
        return words.isNotEmpty() && (words.size > 2 || !numberWithLabel.matches(words.joinToString("")))
    }

private val placeInVideoId = Regex("(.+):(\\d+):(\\d+)")

/**
 * An add-on that lists a show under the show's own ID also names the place of each episode: `tt2560140:3:13`. Only then:
 * an add-on that borrows the ID of another database may still count seasons its own way.
 */
private fun List<EpisodeRef>.withOwnPlace(
    contentId: String,
    videoId: String,
): List<EpisodeRef> {
    val own = ownPlace(contentId, videoId) ?: return this
    val named = find { it.source == own.source }
    if (named?.place != null) return this
    return filter { it.source != own.source } + own.copy(externalId = named?.externalId)
}

/** The place that the IDs of a title and its video name by themselves. */
fun ownPlace(
    contentId: String,
    videoId: String,
): EpisodeRef? {
    val show = externalIdOf(contentId)?.takeIf { it.source in refSources } ?: return null
    val (id, season, number) = placeInVideoId.matchEntire(videoId)?.destructured ?: return null
    if (id != contentId) return null
    return EpisodeRef(show.source, EpisodePlace(show.value, season.toIntOrNull() ?: return null, number.toIntOrNull() ?: return null))
}

/** The databases an [EpisodeRef] can point to. */
val refSources = setOf(IdSource.Imdb, IdSource.Tmdb, IdSource.Tvdb)
