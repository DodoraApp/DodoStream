package app.dodora.dodostream.core.data.library

import app.dodora.dodostream.core.data.db.user.UserDatabase
import app.dodora.dodostream.core.model.AddonId
import app.dodora.dodostream.core.model.EpisodeKey
import app.dodora.dodostream.core.model.TitleId
import app.dodora.dodostream.core.model.library.Episode
import app.dodora.dodostream.core.model.library.EpisodeListChange
import app.dodora.dodostream.core.model.library.EpisodePlace
import app.dodora.dodostream.core.model.library.EpisodeRef
import app.dodora.dodostream.core.model.library.IdSource
import app.dodora.dodostream.core.model.library.NOT_RELEASED_YET
import app.dodora.dodostream.core.model.library.compareEpisodeLists
import co.touchlab.kermit.Logger
import app.dodora.dodostream.core.data.db.user.Episode as EpisodeRow

private val log = Logger.withTag("Titles")

/** The stored episodes of a title. [listed] are those its source still names, in order. */
internal class StoredEpisodes(
    val listed: List<Episode>,
    val unlisted: List<Episode>,
) {
    val all get() = listed + unlisted
}

internal fun UserDatabase.hasEpisodeList(title: TitleId): Boolean = titleQueriesQueries.hasEpisodeList(title.value).executeAsOne()

internal fun UserDatabase.storedEpisodes(title: TitleId): StoredEpisodes {
    val refs =
        titleQueriesQueries.episodeRefs(title.value).executeAsList().groupBy({ it.episode_key }) { row ->
            val series = row.series
            val season = row.season
            val number = row.number
            val place =
                if (series != null && season != null && number != null) EpisodePlace(series, season.toInt(), number.toInt()) else null
            EpisodeRef(IdSource.of(row.source), place, row.external_id)
        }
    val (listed, unlisted) = titleQueriesQueries.episodes(title.value).executeAsList().partition { it.ordinal != null }

    fun convert(rows: List<EpisodeRow>) =
        rows.map { row ->
            Episode(
                key = EpisodeKey.stored(row.episode_key),
                videoId = row.video_id,
                season = row.season?.toInt(),
                number = row.number?.toInt(),
                name = row.name,
                releasedAt = row.released_at,
                image = row.image,
                runtimeMs = row.runtime_ms,
                refs = refs[row.episode_key].orEmpty(),
            )
        }
    return StoredEpisodes(convert(listed), convert(unlisted))
}

/** The episodes with a play, a position or a download. */
internal fun UserDatabase.episodesInUse(title: TitleId): Set<EpisodeKey> =
    titleQueriesQueries.episodesInUse(title.value).executeAsList().map(EpisodeKey::stored).toSet()

/**
 * Takes over a new list as a whole. Episodes in use that it does not name stay as they are, without a place in the
 * order. If the list numbers known episodes differently, everything stored about them moves along; if one of them cannot
 * be found again, the old list stays and the answer is false.
 */
internal fun UserDatabase.replaceEpisodes(
    title: TitleId,
    episodes: List<Episode>,
    addon: AddonId?,
): Boolean {
    val stored = storedEpisodes(title)
    val change = compareEpisodeLists(stored.all, episodes, episodesInUse(title))
    val storedByKey = stored.all.associateBy { it.key }
    val before: Map<EpisodeKey, Episode?> =
        when (change) {
            EpisodeListChange.Unclear -> {
                log.w { "title ${title.value}: the new episode list has other numbers and does not fit; the old one stays" }
                return false
            }

            EpisodeListChange.SameNumbers -> {
                storedByKey
            }

            is EpisodeListChange.Renumbered -> {
                log.i { "title ${title.value}: episodes have new numbers" }
                moveEpisodeData(title, change.moves, episodes)
                titleQueriesQueries.deleteEpisodes(title.value)
                titleQueriesQueries.deleteEpisodeRefs(title.value)
                change.moves.entries.associate { (from, to) -> to to storedByKey[from] }
            }
        }

    val complete = episodes.map { it.filledWith(before[it.key]) }
    titleQueriesQueries.setEpisodeAddon(addon?.value, title.value)
    // Most refreshes bring nothing new. Then no screen has to load the episodes again.
    if (change == EpisodeListChange.SameNumbers && complete == stored.listed) return true

    titleQueriesQueries.unlistEpisodes(title.value)
    complete.forEachIndexed { index, episode -> writeEpisode(title, episode, index) }
    titleQueriesQueries.deleteUnlistedEpisodes(title.value)
    titleQueriesQueries.deleteRefsWithoutEpisode(title.value)
    return true
}

/** A value the new list lacks stays, so an incomplete answer erases nothing. */
private fun Episode.filledWith(before: Episode?): Episode {
    val refs = refs + before?.refs.orEmpty().filter { old -> refs.none { it.source == old.source } }
    return copy(
        name = name ?: before?.name,
        releasedAt = releasedAt ?: before?.releasedAt?.takeIf { it != NOT_RELEASED_YET },
        image = image ?: before?.image,
        runtimeMs = runtimeMs ?: before?.runtimeMs,
        refs = refs.sortedBy { it.source.key },
    )
}

private fun UserDatabase.writeEpisode(
    title: TitleId,
    episode: Episode,
    ordinal: Int,
) {
    val key = episode.key.value
    titleQueriesQueries.insertEpisode(
        title_id = title.value,
        episode_key = key,
        video_id = episode.videoId,
        season = episode.season?.toLong(),
        number = episode.number?.toLong(),
        ordinal = ordinal.toLong(),
        name = episode.name,
        released_at = episode.releasedAt,
        image = episode.image,
        runtime_ms = episode.runtimeMs,
    )
    episode.refs.forEach { ref ->
        titleQueriesQueries.insertEpisodeRef(
            title_id = title.value,
            episode_key = key,
            source = ref.source.key,
            series = ref.place?.series,
            season = ref.place?.season?.toLong(),
            number = ref.place?.number?.toLong(),
            external_id = ref.externalId,
        )
    }
}

/**
 * Gives plays, positions, remembered streams and downloads the numbers of the new list [episodes]. The viewing itself
 * does not change. A remembered stream whose episode is unknown goes, because it would start the wrong episode.
 */
internal fun UserDatabase.moveEpisodeData(
    title: TitleId,
    moves: Map<EpisodeKey, EpisodeKey>,
    episodes: List<Episode>,
) {
    val targets = episodes.associateBy { it.key }
    val withStream =
        titleQueriesQueries
            .episodesWithStream(title.value)
            .executeAsList()
            .map(EpisodeKey::stored)
            .toSet()
    withStream.filter { it !in moves }.forEach { titleQueriesQueries.deleteStreamChoice(title.value, it.value) }

    fun move(
        from: EpisodeKey,
        to: EpisodeKey,
        target: Episode?,
    ) = with(titleQueriesQueries) {
        movePlays(to.value, target?.season?.toLong(), target?.number?.toLong(), title.value, from.value)
        movePosition(to.value, title.value, from.value)
        moveStreamChoice(to.value, title.value, from.value)
        moveDownload(to.value, title.value, from.value)
    }
    // Two steps, because episodes may swap places.
    val withData = withStream + episodesInUse(title)
    val moving = moves.filter { (from, to) -> from != to && from in withData }
    moving.forEach { (from, to) -> move(from, to.inTransit(), target = null) }
    moving.values.forEach { to -> move(to.inTransit(), to, targets.getValue(to)) }
}

private fun EpisodeKey.inTransit() = EpisodeKey.ofVideo("moving:$value")
