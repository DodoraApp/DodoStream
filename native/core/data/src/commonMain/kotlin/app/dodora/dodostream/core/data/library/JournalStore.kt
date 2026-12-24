package app.dodora.dodostream.core.data.library

import app.dodora.dodostream.core.data.db.UserStore
import app.dodora.dodostream.core.data.db.user.StartedEpisodes
import app.dodora.dodostream.core.data.db.user.UserDatabase
import app.dodora.dodostream.core.model.EpisodeKey
import app.dodora.dodostream.core.model.PlayId
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.TitleId
import app.dodora.dodostream.core.model.library.ContinueItem
import app.dodora.dodostream.core.model.library.EpisodeState
import app.dodora.dodostream.core.model.library.HistoryCursor
import app.dodora.dodostream.core.model.library.HistoryEntry
import app.dodora.dodostream.core.model.library.HistoryFilter
import app.dodora.dodostream.core.model.library.HistoryOverview
import app.dodora.dodostream.core.model.library.JournalEpisode
import app.dodora.dodostream.core.model.library.MarkScope
import app.dodora.dodostream.core.model.library.TitleJournal
import app.dodora.dodostream.core.model.library.TitleKind
import app.dodora.dodostream.core.model.rules.ContinueFacts
import app.dodora.dodostream.core.model.rules.ContinueRow
import app.dodora.dodostream.core.model.rules.SPECIALS
import app.dodora.dodostream.core.model.rules.continueWatching
import app.dodora.dodostream.core.model.rules.episodesToMark
import app.dodora.dodostream.core.model.rules.includes
import app.dodora.dodostream.core.model.rules.toItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import app.dodora.dodostream.core.data.db.user.ContinueFacts as FactsRow

/** The journal in `user.db`. Every action is one transaction together with what the services have to hear of it. */
class JournalStore(
    private val store: UserStore,
    private val nowMillis: () -> Long,
) : JournalRepository {
    override fun continueWatching(profile: ProfileId): Flow<List<ContinueItem>> =
        continueRow(profile).map { it.shown }.distinctUntilChanged()

    override fun continueRow(profile: ProfileId): Flow<ContinueRow> =
        continueFacts(profile).map { continueWatching(it) }.distinctUntilChanged()

    override fun upNext(profile: ProfileId): Flow<Map<TitleId, ContinueItem>> =
        continueFacts(profile)
            .map { facts -> facts.mapNotNull { it.toItem() }.associateBy { it.title.id } }
            .distinctUntilChanged()

    internal fun continueFacts(profile: ProfileId): Flow<List<ContinueFacts>> =
        flow {
            val now = nowMillis()
            val rows = store.observe { journalQueriesQueries.continueFacts(now, 0, profile.value, null) }
            emitAll(
                rows.map { titles ->
                    titles.map { row ->
                        if (row.endsWithSpecial) store.read { complete(row, profile, now) } else row.toFacts()
                    }
                },
            )
        }

    override fun journal(
        profile: ProfileId,
        title: TitleId,
    ): Flow<TitleJournal> {
        val now = nowMillis()
        return store
            .observeTogether(
                queries = {
                    listOf(
                        journalQueriesQueries.continueFacts(now, 0, profile.value, title.value),
                        journalQueriesQueries.watchedElsewhere(title.value),
                    )
                },
            ) {
                val row = journalQueriesQueries.continueFacts(now, 0, profile.value, title.value).executeAsOneOrNull()
                val elsewhere = journalQueriesQueries.watchedElsewhere(title.value).executeAsList().map(EpisodeKey::stored)
                TitleJournal(
                    episodes = journalQueriesQueries.listedEpisodes(title.value).executeAsList().map { it.toEpisode() },
                    watched = watchedKeys(title) + elsewhere,
                    next = row?.let { complete(it, profile, now).toItem() },
                )
            }.distinctUntilChanged()
    }

    override fun season(
        title: TitleId,
        season: Int?,
    ): Flow<List<EpisodeState>> =
        combine(
            store.observe { journalQueriesQueries.season(title.value, season?.toLong()) },
            store.observe { journalQueriesQueries.watchedElsewhere(title.value) }.map { it.toSet() },
        ) { episodes, watchedElsewhere -> episodes.map { it.toState(watchedElsewhere) } }.distinctUntilChanged()

    override suspend fun history(
        profile: ProfileId,
        filter: HistoryFilter,
        before: HistoryCursor?,
        size: Int,
    ): List<HistoryEntry> =
        store.read {
            journalQueriesQueries
                .history(
                    profile = profile.value,
                    beforeAt = before?.playedAt ?: filter.until?.minus(1) ?: Long.MAX_VALUE,
                    beforeId = before?.id?.value ?: Long.MAX_VALUE,
                    from = filter.from ?: 0,
                    kind = filter.kind?.key,
                    name = filter.name,
                    size = size.toLong(),
                ).executeAsList()
                .map { it.toEntry() }
        }

    override fun historyChanges(profile: ProfileId): Flow<HistoryOverview?> =
        store.observeTogether(
            // The page itself is not read here, but its tables count.
            queries = {
                listOf(
                    journalQueriesQueries.historyStart(profile.value),
                    journalQueriesQueries.history(profile.value, 0, 0, 0, null, null, 0),
                )
            },
        ) {
            journalQueriesQueries.historyStart(profile.value).executeAsOneOrNull()?.let { firstAt ->
                val kinds = journalQueriesQueries.historyKinds(profile.value).executeAsList()
                HistoryOverview(firstAt, kinds.mapTo(mutableSetOf(), TitleKind::stored))
            }
        }

    override suspend fun markWatched(
        title: TitleId,
        scope: MarkScope,
    ): Undo =
        store.write {
            val now = nowMillis()
            val stamp = newStamp(title, now)
            val marked = episodesToMark(markable(title), watchedKeys(title), scope, now)
            marked.forEach { episode ->
                journalQueriesQueries.insertMark(
                    episodeKey = episode.key.value,
                    season = episode.season?.toLong(),
                    number = episode.number?.toLong(),
                    playedAt = now,
                    stamp = stamp,
                    title = title.value,
                )
            }
            journalQueriesQueries.reportMarks(title.value, stamp)
            val keys = marked.mapTo(mutableSetOf()) { it.key.value }
            val positions = takePositions(title) { it.episode_key in keys }
            Undo {
                store.write {
                    val removedAt = newStamp(title, nowMillis())
                    journalQueriesQueries.removeMarks(removedAt = removedAt, title = title.value, stamp = stamp)
                    journalQueriesQueries.withdrawPlays(title.value, removedAt)
                    restorePositions(positions)
                }
            }
        }

    override suspend fun markUnwatched(
        title: TitleId,
        scope: MarkScope,
    ): Undo =
        store.write {
            val stamp = newStamp(title, nowMillis())
            journalQueriesQueries
                .watchedEpisodes(title.value)
                .executeAsList()
                .filter { scope.includes(it.episode_key, it.season) }
                .forEach { journalQueriesQueries.removeEpisodePlays(stamp = stamp, title = title.value, episodeKey = it.episode_key) }
            journalQueriesQueries.withdrawPlays(title.value, stamp)
            val positions = takePositions(title) { scope.includes(it.episode_key, it.season) }
            Undo {
                store.write {
                    restorePlays(title.value, stamp)
                    restorePositions(positions)
                }
            }
        }

    override suspend fun removePlays(ids: List<PlayId>): Undo =
        store.write {
            val stamps =
                ids
                    .groupBy { journalQueriesQueries.titleOfPlay(it.value).executeAsOneOrNull() }
                    .mapNotNull { (title, plays) ->
                        if (title == null) return@mapNotNull null
                        val stamp = newStamp(TitleId(title), nowMillis())
                        plays.forEach { journalQueriesQueries.removePlay(stamp = stamp, id = it.value) }
                        journalQueriesQueries.withdrawPlays(title, stamp)
                        title to stamp
                    }
            Undo { store.write { stamps.forEach { (title, stamp) -> restorePlays(title, stamp) } } }
        }

    override suspend fun removeHistory(
        profile: ProfileId,
        from: Long,
    ): Undo =
        store.write {
            val latest = journalQueriesQueries.latestStampOfProfile(profile.value).executeAsOne().stamp ?: 0
            val stamp = maxOf(nowMillis(), latest + 1)
            journalQueriesQueries.removeHistory(stamp = stamp, profile = profile.value, from = from)
            val titles = journalQueriesQueries.titlesWithStamp(profile.value, stamp).executeAsList()
            titles.forEach { journalQueriesQueries.withdrawPlays(it, stamp) }
            Undo { store.write { titles.forEach { restorePlays(it, stamp) } } }
        }

    override suspend fun hide(title: TitleId): Undo =
        store.write {
            val before = journalQueriesQueries.hiddenAt(title.value).executeAsOneOrNull()
            val hiddenAt = nowMillis()
            journalQueriesQueries.hide(hiddenAt = hiddenAt, title = title.value)
            Undo {
                store.write {
                    // Played in the meantime: the title is back already.
                    val isStillHidden = journalQueriesQueries.unhide(title = title.value, hiddenAt = hiddenAt).value > 0
                    if (isStillHidden && before != null) journalQueriesQueries.hide(hiddenAt = before, title = title.value)
                }
            }
        }

    override suspend fun showAgain(title: TitleId) {
        store.write { journalQueriesQueries.showAgain(title.value) }
    }
}

/** Such a series goes on where its regular episodes stopped. */
private val FactsRow.endsWithSpecial get() = last_season == SPECIALS.toLong() && next_key == null

private fun UserDatabase.complete(
    row: FactsRow,
    profile: ProfileId,
    now: Long,
): ContinueFacts {
    val facts = row.toFacts()
    if (!row.endsWithSpecial) return facts
    val regular = journalQueriesQueries.continueFacts(now, 1, profile.value, row.id).executeAsOneOrNull()?.toFacts()
    return facts.copy(next = regular?.next, nextPosition = regular?.nextPosition)
}

/** The time of an action, moved on if needed so that it is unique within the title. Undo finds its rows by it. */
private fun UserDatabase.newStamp(
    title: TitleId,
    now: Long,
): Long {
    val latest = journalQueriesQueries.latestStamp(title.value).executeAsOne().stamp ?: return now
    return maxOf(now, latest + 1)
}

private fun UserDatabase.markable(title: TitleId): List<JournalEpisode> =
    when (journalQueriesQueries.titleKind(title.value).executeAsOneOrNull()?.let(TitleKind::stored)) {
        TitleKind.Movie -> listOf(JournalEpisode(EpisodeKey.Title))
        TitleKind.Series -> journalQueriesQueries.listedEpisodes(title.value).executeAsList().map { it.toEpisode() }
        TitleKind.Channel, null -> emptyList()
    }

private fun UserDatabase.watchedKeys(title: TitleId): Set<EpisodeKey> =
    journalQueriesQueries.watchedEpisodes(title.value).executeAsList().mapTo(mutableSetOf()) { EpisodeKey.stored(it.episode_key) }

private fun MarkScope.includes(
    key: String,
    season: Long?,
): Boolean {
    val known = JournalEpisode.of(EpisodeKey.stored(key))
    return includes(known.copy(season = season?.toInt() ?: known.season))
}

private fun UserDatabase.takePositions(
    title: TitleId,
    predicate: (StartedEpisodes) -> Boolean,
): List<StartedEpisodes> =
    journalQueriesQueries.startedEpisodes(title.value).executeAsList().filter(predicate).onEach {
        journalQueriesQueries.deletePosition(it.title_id, it.episode_key)
    }

/** A position saved in the meantime wins. */
private fun UserDatabase.restorePositions(positions: List<StartedEpisodes>) =
    positions.forEach {
        journalQueriesQueries.restorePosition(
            episodeKey = it.episode_key,
            positionMs = it.position_ms,
            durationMs = it.duration_ms,
            updatedAt = it.updated_at,
            title = it.title_id,
        )
    }

private fun UserDatabase.restorePlays(
    title: Long,
    stamp: Long,
) {
    journalQueriesQueries.reportRestoredPlays(title = title, stamp = stamp, now = stamp)
    journalQueriesQueries.restorePlays(title = title, stamp = stamp)
}
