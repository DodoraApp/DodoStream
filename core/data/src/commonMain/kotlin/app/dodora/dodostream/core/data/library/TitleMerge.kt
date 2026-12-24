package app.dodora.dodostream.core.data.library

import app.dodora.dodostream.core.data.db.user.UserDatabase
import app.dodora.dodostream.core.model.EpisodeKey
import app.dodora.dodostream.core.model.PlayId
import app.dodora.dodostream.core.model.TitleId
import app.dodora.dodostream.core.model.library.EpisodeListChange
import app.dodora.dodostream.core.model.library.TimeKind
import app.dodora.dodostream.core.model.library.compareEpisodeLists
import app.dodora.dodostream.core.model.rules.Viewing
import app.dodora.dodostream.core.model.rules.filledWith
import app.dodora.dodostream.core.model.rules.findSameViewings
import co.touchlab.kermit.Logger

private val log = Logger.withTag("Titles")

/**
 * Makes one title of two that turned out to be the same. Runs inside a transaction. The lower number survives and keeps
 * its episode list and its ID for requests. Returns null and changes nothing if both have a list, the lists number the
 * episodes differently, and an episode in use cannot be found in the surviving one.
 */
internal fun UserDatabase.mergeTitles(
    first: TitleId,
    second: TitleId,
): TitleId? {
    require(first != second) { "a title cannot be merged with itself" }
    val (survivor, loser) = listOf(first, second).sortedBy { it.value }
    val kept = checkNotNull(findTitle(survivor))
    val dropped = checkNotNull(findTitle(loser))
    require(kept.profile_id == dropped.profile_id && kept.kind == dropped.kind) { "only titles of one profile and kind can be merged" }

    if (!useNumbersOf(survivor, loser)) {
        log.w { "titles ${survivor.value} and ${loser.value} are one, but their episode lists do not fit; both stay" }
        return null
    }
    mergePlays(survivor, loser)
    mergeRest(survivor, loser)
    mergeEpisodes(survivor, loser)
    with(titleQueriesQueries) {
        takeAliases(survivor = survivor.value, loser = loser.value)
        val fields = kept.toFields()
        val merged = fields.filledWith(dropped.toFields())
        if (merged != fields) writeFields(survivor, merged)
        takeDates(createdAt = dropped.created_at, refreshAt = dropped.refresh_at, survivor = survivor.value)
        deleteTitle(loser.value)
    }
    log.i { "title ${loser.value} is now part of ${survivor.value}" }
    return survivor
}

/** If both titles have a list, the data of [loser] gets the numbers of [survivor]. False if that is not possible. */
private fun UserDatabase.useNumbersOf(
    survivor: TitleId,
    loser: TitleId,
): Boolean {
    val target = storedEpisodes(survivor).listed
    val stored = storedEpisodes(loser)
    if (target.isEmpty() || stored.listed.isEmpty()) return true
    return when (val change = compareEpisodeLists(stored.all, target, episodesInUse(loser))) {
        EpisodeListChange.Unclear -> {
            false
        }

        EpisodeListChange.SameNumbers -> {
            true
        }

        is EpisodeListChange.Renumbered -> {
            moveEpisodeData(loser, change.moves, target)
            // Every episode in use is in the list of the survivor now.
            titleQueriesQueries.deleteEpisodes(loser.value)
            titleQueriesQueries.deleteEpisodeRefs(loser.value)
            true
        }
    }
}

private fun UserDatabase.viewings(title: TitleId): List<Viewing> =
    titleQueriesQueries
        .viewings(title.value) { id, key, playedAt, timeKind, session, removedAt ->
            Viewing(PlayId(id), EpisodeKey.stored(key), playedAt, TimeKind.stored(timeKind), session, removed = removedAt != null)
        }.executeAsList()

private fun UserDatabase.mergePlays(
    survivor: TitleId,
    loser: TitleId,
) = with(titleQueriesQueries) {
    findSameViewings(viewings(survivor), viewings(loser)).forEach { (kept, dropped) ->
        pointLinksToPlay(kept = kept.id.value, dropped = dropped.id.value)
        pointOutboxToPlay(kept = kept.id.value, dropped = dropped.id.value)
        // What is left are intentions the kept play already has.
        deleteOutboxOfPlay(dropped.id.value)
        deleteNeedlessOutbox(kept.id.value)
        deletePlay(dropped.id.value)
    }
    takePlays(survivor = survivor.value, loser = loser.value)
}

private fun UserDatabase.mergeRest(
    survivor: TitleId,
    loser: TitleId,
) = with(titleQueriesQueries) {
    val keep = survivor.value
    val drop = loser.value
    // The choices for a series have no time of their own; they are made while it plays, like the choice of a stream.
    val loserIsNewer = (latestStreamChoice(drop).executeAsOne().max ?: 0) > (latestStreamChoice(keep).executeAsOne().max ?: 0)
    if (loserIsNewer) takeSeriesChoice(survivor = keep, loser = drop) else keepSeriesChoice(survivor = keep, loser = drop)
    deleteSeriesChoice(drop)

    deleteOlderPositions(loser = drop, survivor = keep)
    takePositions(survivor = keep, loser = drop)
    deleteOutdatedPositions(keep)

    deleteOlderStreamChoices(loser = drop, survivor = keep)
    takeStreamChoices(survivor = keep, loser = drop)

    deleteOlderVisit(loser = drop, survivor = keep)
    takeVisit(survivor = keep, loser = drop)

    deleteOlderHiding(loser = drop, survivor = keep)
    takeHiding(survivor = keep, loser = drop)
    deleteOutdatedHiding(keep)

    deleteLaterListItems(loser = drop, survivor = keep)
    takeListItems(survivor = keep, loser = drop)

    deleteWorseDownloads(loser = drop, survivor = keep)
    takeDownloads(survivor = keep, loser = drop)

    deleteContradictingListOutbox(survivor = keep, loser = drop)
    takeOutbox(survivor = keep, loser = drop)
    deleteOutboxOfTitle(drop)
    takeLinks(survivor = keep, loser = drop)
}

private fun UserDatabase.mergeEpisodes(
    survivor: TitleId,
    loser: TitleId,
) = with(titleQueriesQueries) {
    if (hasEpisodeList(survivor)) {
        takeUnlistedEpisodes(survivor = survivor.value, loser = loser.value)
        takeUnlistedEpisodeRefs(survivor = survivor.value, loser = loser.value)
    } else {
        takeEpisodes(survivor = survivor.value, loser = loser.value)
        takeEpisodeRefs(survivor = survivor.value, loser = loser.value)
        setEpisodeAddon(checkNotNull(findTitle(loser)).episode_addon_id, survivor.value)
    }
    deleteEpisodes(loser.value)
    deleteEpisodeRefs(loser.value)
}
