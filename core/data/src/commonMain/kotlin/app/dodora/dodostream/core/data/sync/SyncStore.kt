package app.dodora.dodostream.core.data.sync

import app.dodora.dodostream.core.data.db.UserStore
import app.dodora.dodostream.core.data.db.user.OutboxDue
import app.dodora.dodostream.core.data.db.user.UserDatabase
import app.dodora.dodostream.core.data.library.aliases
import app.dodora.dodostream.core.data.library.findTitle
import app.dodora.dodostream.core.data.library.saveTitle
import app.dodora.dodostream.core.model.DodoJson
import app.dodora.dodostream.core.model.EpisodeKey
import app.dodora.dodostream.core.model.PlayId
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.TitleId
import app.dodora.dodostream.core.model.library.ExternalId
import app.dodora.dodostream.core.model.library.IdSource
import app.dodora.dodostream.core.model.library.JournalEpisode
import app.dodora.dodostream.core.model.library.TimeKind
import app.dodora.dodostream.core.model.library.TitleAnswer
import app.dodora.dodostream.core.model.library.TitleFields
import app.dodora.dodostream.core.model.library.TitleKind
import app.dodora.dodostream.core.model.library.TitleSource
import app.dodora.dodostream.core.model.rules.ListChanges
import app.dodora.dodostream.core.model.rules.LocalListItem
import app.dodora.dodostream.core.model.rules.LocalPlay
import app.dodora.dodostream.core.model.rules.PlayChanges
import app.dodora.dodostream.core.model.rules.ReportedPlay
import app.dodora.dodostream.core.model.rules.Viewing
import app.dodora.dodostream.core.model.rules.compareLists
import app.dodora.dodostream.core.model.rules.comparePlays
import app.dodora.dodostream.core.model.rules.isTooMuchToRemove
import app.dodora.dodostream.core.model.rules.timeKinds
import app.dodora.dodostream.core.model.sync.RemoteListItem
import app.dodora.dodostream.core.model.sync.RemotePlay
import app.dodora.dodostream.core.model.sync.TrackingService
import app.dodora.dodostream.core.model.sync.Wanted
import kotlinx.serialization.Serializable

private const val PLAY = "play"
private const val MY_LIST = "my_list"

/** What the app keeps about a connection beside its state. */
@Serializable
internal data class SavedConnection(
    val name: String,
    /** The [ServicePull.saved] of the last complete run, null before the first one. */
    val pull: String? = null,
)

/** What to do with entries the service no longer has when they are suspiciously many. */
internal enum class Removals { Ask, Follow, Restore }

internal sealed interface Applied {
    data object Done : Applied

    /** Nothing was changed: the user has to decide about so many removals. */
    data class TooMuch(
        val count: Int,
    ) : Applied

    /** The connection was ended or replaced meanwhile. */
    data object Disconnected : Applied
}

/** The part of a sync that happens in `user.db`, for one profile and one service. */
internal class SyncStore(
    private val store: UserStore,
    private val profile: ProfileId,
    private val service: TrackingService,
    private val nowMillis: () -> Long,
) {
    class Connected(
        val account: String,
        val saved: SavedConnection,
    )

    suspend fun connection(): Connected? = store.read { connected() }

    private fun UserDatabase.connected(): Connected? =
        syncQueriesQueries.connection(profile.value, service.key).executeAsOneOrNull()?.let {
            Connected(it.account_id, savedConnection(it.activity))
        }

    /** Keeps what is known of the same account, and nothing of another one. */
    suspend fun connect(account: ServiceAccount) =
        store.write {
            val saved = SavedConnection(account.name)
            if (connected()?.account == account.id) {
                syncQueriesQueries.setState("waiting", null, profile.value, service.key)
            } else {
                syncQueriesQueries.disconnect(profile.value, service.key)
                syncQueriesQueries.connect(
                    service.key,
                    account.id,
                    DodoJson.encodeToString(SavedConnection.serializer(), saved),
                    profile.value,
                )
            }
        }

    suspend fun disconnect() = store.write<Unit> { syncQueriesQueries.disconnect(profile.value, service.key) }

    suspend fun begin() = store.write<Unit> { syncQueriesQueries.begin(nowMillis(), profile.value, service.key) }

    suspend fun finish(
        state: String,
        reason: String? = null,
    ) = store.write<Unit> { syncQueriesQueries.finish(state, reason, nowMillis(), profile.value, service.key) }

    /** Whether something was sent whose arrival is not certain and may be looked up now. */
    suspend fun hasUnconfirmed(): Boolean = store.read { unconfirmed().any { it.next_at <= nowMillis() } }

    /** The titles at the service with something sent whose arrival is not certain. */
    suspend fun inDoubt(): Set<String> =
        store.read {
            syncQueriesQueries
                .keysInDoubt(
                    profile.value,
                    service.key,
                ).executeAsList()
                .mapTo(mutableSetOf()) { it.substringBefore(':') }
        }

    private fun UserDatabase.unconfirmed() = syncQueriesQueries.unconfirmed(profile.value, service.key).executeAsList()

    /**
     * Brings the library in line with [pull], all or nothing. [looked] means that the pull shows everything the service
     * has, so what was sent and is still missing did not arrive.
     */
    suspend fun apply(
        pull: ServicePull,
        account: String,
        oncePerEpisode: Boolean,
        looked: Boolean,
        removals: Removals,
    ): Applied {
        // In small steps, so playback can save its position in between. Without a use they vanish again.
        (pull.plays?.titles.orEmpty() + pull.list?.titles.orEmpty()).distinctBy { it.id }.chunked(TITLES_AT_ONCE).forEach { titles ->
            store.write { titles.forEach { saveTitle(profile, TitleSource.Hint(answerOf(it)), nowMillis()) } }
        }
        return store.write {
            val connected = connected()?.takeIf { it.account == account } ?: return@write Applied.Disconnected
            val first = connected.saved.pull == null
            val total = syncQueriesQueries.librarySize(profile.value).executeAsOne().toInt()
            val plays = pull.plays?.let { comparePlays(it, first, oncePerEpisode) }
            val watched = plays?.changes?.add.orEmpty().mapTo(mutableSetOf()) { it.title }
            val list = pull.list?.let { compareList(it, first, watched) }
            if (removals == Removals.Ask) {
                val lostPlays = plays?.changes?.remove?.size ?: 0
                val lostItems = list?.changes?.remove?.size ?: 0
                val isTooMuch =
                    (plays != null && isTooMuchToRemove(lostPlays, plays.left, total)) ||
                        (list != null && isTooMuchToRemove(lostItems, list.left, total))
                if (isTooMuch) return@write Applied.TooMuch(lostPlays + lostItems)
            }
            val restore = removals == Removals.Restore
            // Later than every action before it, so an undo never mixes the two.
            val now = nowMillis()
            val stamp = maxOf(now, (journalQueriesQueries.latestStampOfProfile(profile.value).executeAsOne().stamp ?: 0) + 1)
            plays?.let { applyPlays(it, stamp, restore) }
            list?.let { applyList(it, now, restore) }
            if (looked) resolveUnconfirmed(now)
            val saved = DodoJson.encodeToString(SavedConnection.serializer(), connected.saved.copy(pull = pull.saved))
            syncQueriesQueries.save(saved, profile.value, service.key)
            Applied.Done
        }
    }

    private class Compared<T>(
        val changes: T,
        /** How many entries the service still has. */
        val left: Int,
        /** What the service had last time. */
        val linked: Set<Long>,
    )

    private fun UserDatabase.comparePlays(
        area: RemoteArea,
        first: Boolean,
        oncePerEpisode: Boolean,
    ): Compared<PlayChanges> {
        val known = syncQueriesQueries.remoteItems(profile.value, service.key, PLAY).executeAsList()
        val (covered, others) = known.partition { area.covers == null || it.remote_key.substringBefore(':') in area.covers }
        val elsewhere = others.mapNotNullTo(mutableSetOf()) { it.play_id }
        val arrived = area.titles.flatMap { remote -> remotePlays(remote, titleOf(remote)) }
        val titles =
            if (area.covers == null) {
                syncQueriesQueries.journalTitles(profile.value).executeAsList().map(::TitleId)
            } else {
                // An episode of the covered shows may sit in another title, and a link may too.
                val shows = area.titles.map { titleOf(it) }
                (shows + arrived.map { it.title } + covered.map { TitleId(it.title_id) }).distinct()
            }
        val local = titles.flatMap { title -> localPlays(title, elsewhere) }
        // A linked entry belongs to where its viewing is now, whatever the numbers say.
        val places = local.associateBy { it.viewing.id.value }
        val before = covered.associate { it.remote_key to it.play_id }
        val now =
            arrived.map { remote ->
                places[before[remote.key]]?.let { remote.copy(title = it.title, episode = it.viewing.episode) } ?: remote
            }
        val changes = comparePlays(before.mapValues { (_, play) -> play?.let(::PlayId) }, now, local, first, oncePerEpisode)
        return Compared(changes, left = others.size + now.size, linked = before.values.filterNotNullTo(mutableSetOf()))
    }

    private fun UserDatabase.titleOf(remote: RemoteTitle): TitleId {
        val answer = answerOf(remote)
        return findTitle(profile, answer) ?: saveTitle(profile, TitleSource.Hint(answer), nowMillis())
    }

    /**
     * A broadcast block of an anime is the title of that block if the library has it, else a part of its show. A show the
     * library does not have either is preferred too, because most add-ons know anime by the IMDb ID of the show.
     */
    private fun UserDatabase.answerOf(remote: RemoteTitle): TitleAnswer {
        val own = remote.toAnswer(remote.ids, remote.year)
        if (remote.show.isEmpty() || findTitle(profile, own) != null) return own
        // The year of a block is not that of the show.
        val show = remote.toAnswer(remote.show, year = null)
        val fits = remote.show.first().source == IdSource.Imdb && remote.plays.all { it.place != null || it.season == 0 }
        return if (fits || findTitle(profile, show) != null) show else own
    }

    private fun UserDatabase.localPlays(
        title: TitleId,
        elsewhere: Set<Long>,
    ): List<LocalPlay> =
        syncQueriesQueries
            .playsToCompare(
                service = service.key,
                profile = profile.value,
                title = title.value,
            ) { id, key, playedAt, timeKind, session, removedAt, pending ->
                LocalPlay(
                    title = title,
                    viewing = Viewing(PlayId(id), EpisodeKey.stored(key), playedAt, TimeKind.stored(timeKind), session, removedAt != null),
                    pending = pending?.let(Wanted::stored),
                    isLinkedElsewhere = id in elsewhere,
                )
            }.executeAsList()

    private fun UserDatabase.remotePlays(
        remote: RemoteTitle,
        title: TitleId,
    ): List<RemotePlay> {
        val ids = answerOf(remote).ids
        val isPartOfShow = remote.show.isNotEmpty() && ids == remote.show
        val places =
            if (remote.kind == TitleKind.Series && remote.plays.isNotEmpty()) placesOfShow(ids, title) else emptyMap()
        val plays =
            remote.plays.mapNotNull { play ->
                if (remote.kind == TitleKind.Movie) return@mapNotNull play to (title to EpisodeKey.Title)
                // An extra that has no number in the show cannot be shown there.
                val numbers =
                    if (isPartOfShow) play.place else play.season?.let { season -> play.number?.let { season to it } }
                val (season, number) = numbers ?: return@mapNotNull null
                val place = places[season to number] ?: (title to EpisodeKey.of(season, number))
                play to place
            }
        val kinds = timeKinds(plays.map { (play, place) -> ReportedPlay(place.second, play.playedAt) })
        return plays.mapIndexed { index, (play, place) ->
            // An unknown time sorts before every known one, so such a title does not push itself to the front.
            RemotePlay("${remote.id}:${play.key}", place.first, place.second, play.playedAt?.coerceAtLeast(0) ?: 0, kinds[index])
        }
    }

    /** Which episodes of a show the library keeps in other titles, because an anime is cut into its broadcast blocks. */
    private fun UserDatabase.placesOfShow(
        ids: List<ExternalId>,
        title: TitleId,
    ): Map<Pair<Int, Int>, Pair<TitleId, EpisodeKey>> {
        val imdb = ids.find { it.source == IdSource.Imdb }?.value ?: return emptyMap()
        return syncQueriesQueries
            .placesOfShow(imdb, profile.value)
            .executeAsList()
            // The show itself comes last and so wins.
            .sortedBy { it.title_id == title.value }
            .mapNotNull { row ->
                val season = row.season?.toInt() ?: return@mapNotNull null
                val number = row.number?.toInt() ?: return@mapNotNull null
                (season to number) to (TitleId(row.title_id) to EpisodeKey.stored(row.episode_key))
            }.toMap()
    }

    private fun UserDatabase.applyPlays(
        compared: Compared<PlayChanges>,
        stamp: Long,
        restore: Boolean,
    ) {
        val changes = compared.changes
        with(syncQueriesQueries) {
            // First the links, so the removal below is not reported back to this service.
            changes.gone.forEach { deleteRemote(profile.value, service.key, PLAY, it) }
            if (restore) {
                changes.remove.forEach { intendPlay(service.key, Wanted.Present.key, stamp, it.value) }
            } else {
                changes.remove
                    .mapNotNull { play ->
                        journalQueriesQueries.removePlay(stamp, play.value)
                        journalQueriesQueries.titleOfPlay(play.value).executeAsOneOrNull()
                    }.distinct()
                    .forEach { journalQueriesQueries.withdrawPlays(it, stamp) }
            }
            changes.link.forEach { (remote, play, takesTime) ->
                putRemotePlay(remote, play)
                if (takesTime) takeTime(remote.playedAt, remote.timeKind.key, play.value)
            }
            changes.add.forEach { remote ->
                val numbers = JournalEpisode.of(remote.episode)
                insertRemotePlay(
                    episodeKey = remote.episode.value,
                    season = numbers.season?.toLong(),
                    number = numbers.number?.toLong(),
                    playedAt = remote.playedAt,
                    timeKind = remote.timeKind.key,
                    service = service.key,
                    now = stamp,
                    title = remote.title.value,
                )
                val play = PlayId(checkNotNull(lastPlay().executeAsOne().max))
                putRemotePlay(remote, play)
                if (remote.key !in changes.returning) reportPlay(stamp, play.value, service.key)
                if (remote.timeKind == TimeKind.Exact) showWatched(remote.title.value, remote.playedAt)
            }
            changes.send.forEach { intendPlay(service.key, Wanted.Present.key, stamp, it.value) }
            changes.withdraw.forEach { intendPlay(service.key, Wanted.Absent.key, stamp, it.value) }
            // A report that was withdrawn on its way may still arrive.
            val inDoubt =
                unconfirmed().filter { it.wanted == Wanted.Absent.key }.mapNotNullTo(mutableSetOf()) { it.play_id } - compared.linked
            changes.settled.filter { it.value !in inDoubt }.forEach { settlePlay(it.value, service.key) }
        }
    }

    private fun UserDatabase.putRemotePlay(
        remote: RemotePlay,
        play: PlayId,
    ) = syncQueriesQueries.putRemote(profile.value, service.key, PLAY, remote.key, remote.title.value, play.value, remote.playedAt)

    private fun UserDatabase.compareList(
        area: RemoteArea,
        first: Boolean,
        watchedNow: Set<TitleId>,
    ): Compared<ListChanges> {
        val (covered, others) =
            syncQueriesQueries
                .remoteItems(profile.value, service.key, MY_LIST)
                .executeAsList()
                .partition { area.covers == null || it.remote_key in area.covers }
        val elsewhere = others.mapTo(mutableSetOf()) { TitleId(it.title_id) }
        val before = covered.associate { it.remote_key to TitleId(it.title_id) }
        val now =
            area.titles.mapNotNull { remote ->
                remote.listedAt?.let { RemoteListItem(remote.id, before[remote.id] ?: titleOf(remote), it) }
            }
        val listed = syncQueriesQueries.listTitles(profile.value).executeAsList().mapTo(mutableSetOf(), ::TitleId)
        val pending =
            syncQueriesQueries.listIntentions(profile.value, service.key).executeAsList().associate {
                TitleId(it.title_id) to
                    Wanted.stored(it.wanted)
            }
        val local =
            (listed + pending.keys + before.values).map { title ->
                LocalListItem(
                    title = title,
                    isListed = title in listed,
                    isWatched = title in watchedNow || syncQueriesQueries.isWatched(title.value).executeAsOne(),
                    pending = pending[title],
                    isLinkedElsewhere = title in elsewhere,
                )
            }
        return Compared(
            compareLists(
                before,
                now,
                local,
                first,
            ),
            left = others.size + now.size,
            linked =
                before.values.mapTo(mutableSetOf()) {
                    it.value
                },
        )
    }

    private fun UserDatabase.applyList(
        compared: Compared<ListChanges>,
        now: Long,
        restore: Boolean,
    ) {
        val changes = compared.changes
        with(syncQueriesQueries) {
            changes.gone.forEach { deleteRemote(profile.value, service.key, MY_LIST, it) }
            changes.remove.forEach {
                if (restore) {
                    intendList(
                        service.key,
                        Wanted.Present.key,
                        now,
                        it.value,
                    )
                } else {
                    journalQueriesQueries.removeFromMyList(it.value, now)
                }
            }
            (changes.link + changes.add).forEach {
                putRemote(
                    profile.value,
                    service.key,
                    MY_LIST,
                    it.key,
                    it.title.value,
                    null,
                    it.addedAt,
                )
            }
            // Only the other services hear of it, because here the link already exists.
            changes.add.forEach { journalQueriesQueries.addToMyList(it.title.value, it.addedAt, now) }
            changes.send.forEach { intendList(service.key, Wanted.Present.key, now, it.value) }
            changes.withdraw.forEach { intendList(service.key, Wanted.Absent.key, now, it.value) }
            val inDoubt =
                unconfirmed().filter { it.wanted == Wanted.Absent.key && it.play_id == null }.mapTo(mutableSetOf()) { it.title_id } -
                    compared.linked
            changes.settled.filter { it.value !in inDoubt }.forEach { settleList(it.value, service.key) }
        }
    }

    /**
     * Everything still in doubt was looked for and not found as wanted. An answer may lag behind, so the app looks more
     * than once before it repeats a request. What the service accepted is never sent again.
     */
    private fun UserDatabase.resolveUnconfirmed(now: Long) {
        unconfirmed().filter { it.next_at <= now }.forEach { entry ->
            val isAccepted = entry.reason == ACCEPTED
            val isLinked =
                if (entry.play_id != null) {
                    syncQueriesQueries.keysOfPlay(entry.play_id, service.key).executeAsList().isNotEmpty()
                } else {
                    syncQueriesQueries.keysOfListItem(profile.value, service.key, entry.title_id).executeAsList().isNotEmpty()
                }
            val looks = if (isAccepted) LOOKS_IF_ACCEPTED else LOOKS
            with(syncQueriesQueries) {
                when {
                    // Removing twice does no harm.
                    entry.wanted == Wanted.Absent.key && isLinked && !isAccepted -> markWaiting(entry.id)

                    entry.attempts + 1 < looks -> lookAgain(now + LOOK_AGAIN_MILLIS, entry.id)

                    entry.wanted == Wanted.Absent.key && isLinked -> markWaiting(entry.id)

                    entry.wanted == Wanted.Absent.key || isAccepted -> deleteIntention(entry.id)

                    else -> markWaiting(entry.id)
                }
            }
        }
    }

    /** What to send now, in the order in which it happened. */
    suspend fun due(oncePerEpisode: Boolean): List<Pair<ChangeKind, Outgoing>> =
        store.write {
            val rows = syncQueriesQueries.outboxDue(profile.value, service.key).executeAsList()
            rows.mapNotNull { row ->
                val keys =
                    if (row.play_id != null) {
                        syncQueriesQueries.keysOfPlay(row.play_id, service.key).executeAsList()
                    } else {
                        syncQueriesQueries.keysOfListItem(profile.value, service.key, row.title_id).executeAsList()
                    }
                val isPresent = row.wanted == Wanted.Present.key
                if (!isPresent && oncePerEpisode && passOn(row, keys)) return@mapNotNull null
                if (isPresent == keys.isNotEmpty() || (isPresent && oncePerEpisode && isRepeat(row))) {
                    // The service already is as wanted.
                    syncQueriesQueries.deleteIntention(row.id)
                    return@mapNotNull null
                }
                val change =
                    outgoing(row.id, TitleId(row.title_id), row.episode_key?.let(EpisodeKey::stored) ?: EpisodeKey.Title, keys, timeOf(row))
                val kind =
                    when {
                        row.area == PLAY && isPresent -> ChangeKind.AddPlays
                        row.area == PLAY -> ChangeKind.RemovePlays
                        isPresent -> ChangeKind.AddToList
                        else -> ChangeKind.RemoveFromList
                    }
                change?.let { kind to it }
            }
        }

    private fun timeOf(row: OutboxDue): Long? = row.played_at?.takeIf { row.time_kind != TimeKind.Unknown.key }

    /** Another viewing of the same episode is already there. One that was removed here may be gone any moment. */
    private fun UserDatabase.isRepeat(row: OutboxDue): Boolean =
        otherViewings(row).any { syncQueriesQueries.keysOfPlay(it.id, service.key).executeAsList().isNotEmpty() }

    private fun UserDatabase.otherViewings(row: OutboxDue) =
        syncQueriesQueries.playsToCompare(service.key, profile.value, row.title_id).executeAsList().filter {
            it.episode_key == row.episode_key && it.id != row.play_id && it.removed_at == null
        }

    /** One viewing was removed and another is left: the entry of the service stands for that from now on, so it stays. */
    private fun UserDatabase.passOn(
        row: OutboxDue,
        keys: List<String>,
    ): Boolean {
        if (row.play_id == null || keys.isEmpty()) return false
        val other = otherViewings(row).maxByOrNull { it.played_at } ?: return false
        keys.forEach { syncQueriesQueries.putRemote(profile.value, service.key, PLAY, it, row.title_id, other.id, other.played_at) }
        syncQueriesQueries.deleteIntention(row.id)
        return true
    }

    /** The title and episode as the services know them, for a report of what is on the screen. */
    suspend fun outgoing(
        title: TitleId,
        episode: EpisodeKey,
    ): Outgoing? = store.read { outgoing(id = 0, title, episode, keys = emptyList(), playedAt = null) }

    private fun UserDatabase.outgoing(
        id: Long,
        title: TitleId,
        episode: EpisodeKey,
        keys: List<String>,
        playedAt: Long?,
    ): Outgoing? {
        val row = findTitle(title)?.takeIf { it.kind != TitleKind.Channel.key } ?: return null
        val numbers = JournalEpisode.of(episode)
        val place =
            titleQueriesQueries.imdbPlace(title.value, episode.value).executeAsOneOrNull()?.let {
                val season = it.season?.toInt()
                val number = it.number?.toInt()
                if (season == null || number == null) null else OutgoingPlace(it.series, season, number)
            }
        return Outgoing(
            id = id,
            kind = TitleKind.entries.first { it.key == row.kind },
            ids = aliases(title),
            name = row.name.orEmpty(),
            year = row.year?.toInt(),
            season = numbers.season,
            number = numbers.number,
            place = place,
            playedAt = playedAt,
            remoteKeys = keys,
            isWatched = syncQueriesQueries.isWatched(title.value).executeAsOne(),
        )
    }

    /** Before the request leaves: from now on nobody knows whether it arrived. */
    suspend fun markUnclear(changes: List<Outgoing>) = store.write { changes.forEach { syncQueriesQueries.markUnclear(it.id) } }

    /** The request certainly did not arrive. */
    suspend fun markWaiting(changes: List<Outgoing>) = store.write { changes.forEach { syncQueriesQueries.markWaiting(it.id) } }

    /** The entries themselves are still to be seen: the services do not say which they made. */
    suspend fun markAnswered(
        kind: ChangeKind,
        changes: List<Outgoing>,
        rejected: Map<Long, Rejection>,
    ) = store.write {
        val wanted = if (kind == ChangeKind.AddPlays || kind == ChangeKind.AddToList) Wanted.Present else Wanted.Absent
        changes.forEach { change ->
            when (val reason = rejected[change.id]) {
                null -> {
                    syncQueriesQueries.markAccepted(ACCEPTED, change.id, wanted.key)
                }

                // What the service does not know cannot be removed there either.
                else -> {
                    if (wanted == Wanted.Present && reason != Rejection.Needless) {
                        syncQueriesQueries.markRejected(reason.key, change.id, wanted.key)
                    } else {
                        syncQueriesQueries.deleteIntention(change.id)
                    }
                }
            }
        }
    }

    private fun RemoteTitle.toAnswer(
        ids: List<ExternalId>,
        year: Int?,
    ): TitleAnswer {
        val type = if (kind == TitleKind.Movie) "movie" else "series"
        return TitleAnswer(kind, type, contentId = contentIdOf(ids), ids = ids, fields = TitleFields(name = name, year = year))
    }

    private fun contentIdOf(ids: List<ExternalId>): String =
        ids.first().let { id -> if (id.source == IdSource.Imdb) id.value else "${id.source.key}:${id.value}" }

    private companion object {
        const val ACCEPTED = "accepted"
        const val TITLES_AT_ONCE = 50

        // Start values.
        const val LOOKS = 2
        const val LOOKS_IF_ACCEPTED = 3
        const val LOOK_AGAIN_MILLIS = 60_000L
    }
}

internal fun savedConnection(text: String?): SavedConnection =
    text?.let { DodoJson.decodeFromString(SavedConnection.serializer(), it) } ?: SavedConnection(name = "")
