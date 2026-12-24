package app.dodora.dodostream.core.model.rules

import app.dodora.dodostream.core.model.EpisodeKey
import app.dodora.dodostream.core.model.PlayId
import app.dodora.dodostream.core.model.TitleId
import app.dodora.dodostream.core.model.sync.RemoteListItem
import app.dodora.dodostream.core.model.sync.RemotePlay
import app.dodora.dodostream.core.model.sync.Wanted
import kotlin.math.abs

// The comparison of three states: what the service had last time, what it has now, and what the device has. Only the
// first tells an entry that is new on one side from one that was deleted on the other.

/** An entry of the journal, also a removed one. */
data class LocalPlay(
    val title: TitleId,
    val viewing: Viewing,
    /** What the service has not heard yet. */
    val pending: Wanted? = null,
    /** Linked to an entry of the service that this comparison does not cover. */
    val isLinkedElsewhere: Boolean = false,
)

data class PlayLink(
    val remote: RemotePlay,
    val play: PlayId,
    /** The service knows the time better than the journal. */
    val takesTime: Boolean = false,
)

/** What a comparison of the history leads to. Whatever is not named stays as it is. */
data class PlayChanges(
    val add: List<RemotePlay> = emptyList(),
    val link: List<PlayLink> = emptyList(),
    /** Entries the service no longer has. */
    val gone: Set<String> = emptySet(),
    /** To remove from the journal. */
    val remove: Set<PlayId> = emptySet(),
    /** To report to the service. */
    val send: Set<PlayId> = emptySet(),
    /** To remove at the service. */
    val withdraw: Set<PlayId> = emptySet(),
    /** The service already is as wanted. */
    val settled: Set<PlayId> = emptySet(),
    /**
     * Those of [add] that were removed here before. Another service must not hear of them: with two devices and two
     * services, one device would bring back what the other removes, without end.
     */
    val returning: Set<String> = emptySet(),
)

/** Trakt cuts times to the minute, Simkl to the second. */
private const val SAME_ENTRY_MILLIS = 60_000L

/**
 * Compares the viewings of some titles. [before] and [now] are all entries the service had and has for them; the value in
 * [before] is the linked play, null if that is gone for good.
 *
 * On the [first] comparison everything the service lacks is sent. Later only a pending intention is, so an answer that
 * lags behind never makes the app report a viewing twice. A service with [oncePerEpisode] keeps no repeats: its entry
 * stands for all viewings of the episode.
 */
fun comparePlays(
    before: Map<String, PlayId?>,
    now: List<RemotePlay>,
    local: List<LocalPlay>,
    first: Boolean,
    oncePerEpisode: Boolean = false,
): PlayChanges {
    val plays = local.associateBy { it.viewing.id }
    val present = now.mapTo(mutableSetOf()) { it.key }
    val linked = before.mapNotNull { (key, play) -> plays[play]?.let { key to it } }.toMap()
    val stillLinked = linked.filterKeys { it in present }.values.mapTo(mutableSetOf()) { it.viewing.id }

    val links = findLinks(now.filter { it.key !in linked }, local.filter { it.viewing.id !in stillLinked && !it.isLinkedElsewhere })
    val add = now.filter { remote -> remote.key !in linked && links.none { it.remote.key == remote.key } }
    val relinked = now.mapNotNull { linked[it.key]?.let { play -> replacement(it, play, local, oncePerEpisode) } }
    val held =
        stillLinked + links.map { it.play } - relinked.mapNotNull { linked[it.remote.key]?.viewing?.id }.toSet() + relinked.map { it.play }

    val places = now.mapTo(mutableSetOf()) { it.title to it.episode } + local.filter { it.viewing.id in held }.map { it.place }
    val lost = linked.values.filter { it.viewing.id !in held }
    val remove =
        lost
            .flatMap { play -> if (oncePerEpisode) local.filter { it.place == play.place && it.place !in places } else listOf(play) }
            .filter { !it.viewing.removed && it.pending != Wanted.Present && !it.isLinkedElsewhere }
            .mapTo(mutableSetOf()) { it.viewing.id }

    val removed = local.filter { it.viewing.removed }.groupBy { it.place }
    val open = local.filter { !it.isLinkedElsewhere }
    val missing =
        open
            .filter { !it.viewing.removed && it.pending == null && it.viewing.id !in held && it.viewing.id !in remove }
            .filter { !oncePerEpisode || it.place !in places }
    return PlayChanges(
        add = add,
        link = links + relinked,
        gone = before.keys - present,
        remove = remove,
        send = if (first) missing.reportable(oncePerEpisode) else emptySet(),
        withdraw = open.filter { it.viewing.removed && it.pending == null && it.viewing.id in held }.ids(),
        settled =
            open
                .filter { play ->
                    when (play.pending) {
                        null -> false
                        Wanted.Present -> play.viewing.id in held || (oncePerEpisode && play.place in places)
                        Wanted.Absent -> play.viewing.id !in held
                    }
                }.ids(),
        returning = add.filter { remote -> removed[remote.title to remote.episode].orEmpty().any { it.isEntry(remote) } }.keys(),
    )
}

private val LocalPlay.place: Pair<TitleId, EpisodeKey> get() = title to viewing.episode

private fun LocalPlay.isEntry(remote: RemotePlay) = abs(viewing.playedAt - remote.playedAt) < SAME_ENTRY_MILLIS

private fun List<RemotePlay>.keys(): Set<String> = mapTo(mutableSetOf()) { it.key }

private fun List<LocalPlay>.ids(): Set<PlayId> = mapTo(mutableSetOf()) { it.viewing.id }

/** A service without repeats hears of the latest viewing. */
private fun List<LocalPlay>.reportable(oncePerEpisode: Boolean): Set<PlayId> =
    if (oncePerEpisode) {
        groupBy { it.place }.values.map { plays -> plays.maxBy { it.viewing.playedAt } }.ids()
    } else {
        ids()
    }

/** The user removed one viewing of an episode, but another one is left: then the entry of the service stands for that. */
private fun replacement(
    remote: RemotePlay,
    play: LocalPlay,
    local: List<LocalPlay>,
    oncePerEpisode: Boolean,
): PlayLink? {
    if (!oncePerEpisode || !play.viewing.removed) return null
    val other = local.filter { it.place == play.place && !it.viewing.removed }.maxByOrNull { it.viewing.playedAt }
    return other?.let { PlayLink(remote, it.viewing.id) }
}

/** First the viewings the user sees, then those whose removal may have crossed with the report of them. */
private fun findLinks(
    fresh: List<RemotePlay>,
    candidates: List<LocalPlay>,
): List<PlayLink> {
    val visible = matches(fresh, candidates.filter { !it.viewing.removed })
    val found = visible.mapTo(mutableSetOf()) { it.remote.key }
    val withdrawn = candidates.filter { it.viewing.removed && it.pending == Wanted.Absent }
    return visible + matches(fresh.filter { it.key !in found }, withdrawn)
}

private fun matches(
    fresh: List<RemotePlay>,
    candidates: List<LocalPlay>,
): List<PlayLink> {
    val byTitle = candidates.groupBy { it.title }
    return fresh.groupBy { it.title }.flatMap { (title, remotes) ->
        // Numbers below zero, so they never meet those of the journal.
        val byNumber = remotes.withIndex().associate { (index, remote) -> PlayId(-1L - index) to remote }
        val plays = byTitle[title].orEmpty().associateBy { it.viewing.id }
        val removed = plays.values.any { it.viewing.removed }
        val theirs = byNumber.map { (id, remote) -> Viewing(id, remote.episode, remote.playedAt, remote.timeKind, removed = removed) }
        findSameViewings(plays.values.map { it.viewing }, theirs).map { (one, other) ->
            val remote = checkNotNull(byNumber[one.id] ?: byNumber[other.id])
            val play = checkNotNull(plays[one.id] ?: plays[other.id])
            // A mark the app reported itself comes back with a time the service made up.
            val takesTime = remote.timeKind < play.viewing.timeKind && play.pending == null
            PlayLink(remote, play.viewing.id, takesTime)
        }
    }
}

/** A title that is on My List, or one that was and whose removal the service has not heard of. */
data class LocalListItem(
    val title: TitleId,
    val isListed: Boolean,
    val isWatched: Boolean = false,
    val pending: Wanted? = null,
    val isLinkedElsewhere: Boolean = false,
)

data class ListChanges(
    val add: List<RemoteListItem> = emptyList(),
    val link: List<RemoteListItem> = emptyList(),
    val gone: Set<String> = emptySet(),
    val remove: Set<TitleId> = emptySet(),
    val send: Set<TitleId> = emptySet(),
    val withdraw: Set<TitleId> = emptySet(),
    val settled: Set<TitleId> = emptySet(),
)

/** [comparePlays] for My List, where a title is on the list or not. */
fun compareLists(
    before: Map<String, TitleId>,
    now: List<RemoteListItem>,
    local: List<LocalListItem>,
    first: Boolean,
): ListChanges {
    val items = local.associateBy { it.title }
    val fresh = now.filter { it.key !in before }
    val known = before - (before.keys - now.mapTo(mutableSetOf()) { it.key })
    val there = known.values + fresh.map { it.title }
    val (add, link) =
        fresh
            .partition { item -> items[item.title].let { it == null || (!it.isListed && it.pending != Wanted.Absent) } }
    val open = local.filter { !it.isLinkedElsewhere }
    val gone = before.values.toSet() - there.toSet()
    return ListChanges(
        add = add.distinctBy { it.title },
        link = link + add.groupBy { it.title }.values.flatMap { it.drop(1) },
        gone = before.keys - known.keys,
        // A service that tidies up what was watched does not speak for the user.
        remove = open.filter { it.title in gone && it.isListed && it.pending != Wanted.Present && !it.isWatched }.titles(),
        send =
            if (first) {
                open
                    .filter {
                        it.isListed && it.pending == null && it.title !in there && it.title !in gone
                    }.titles()
            } else {
                emptySet()
            },
        withdraw =
            known.values.filterTo(
                mutableSetOf(),
            ) { title -> items[title].let { it == null || (!it.isListed && it.pending == null) } },
        settled = open.filter { it.pending == if (it.title in there) Wanted.Present else Wanted.Absent }.titles(),
    )
}

private fun List<LocalListItem>.titles(): Set<TitleId> = mapTo(mutableSetOf()) { it.title }

/** More than this and more than a tenth of the library at once is no tidying up any more (start values). */
private const val MANY_REMOVALS = 20
private const val MANY_REMOVALS_SHARE = 10

/** Whether to ask before the device follows a service in removing [removed] of [total] entries, of which [left] stay linked. */
fun isTooMuchToRemove(
    removed: Int,
    left: Int,
    total: Int,
): Boolean = (removed > MANY_REMOVALS && removed * MANY_REMOVALS_SHARE > total) || (removed > 1 && left == 0)
