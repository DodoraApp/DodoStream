package app.dodora.dodostream.core.model.library

import app.dodora.dodostream.core.model.EpisodeKey

/** What a new episode list does to the episodes stored so far. */
sealed interface EpisodeListChange {
    /** Every episode in use keeps its number, as far as anyone can tell. */
    data object SameNumbers : EpisodeListChange

    /** Episodes have other numbers now. [moves] holds every episode in use, and the others that were recognised. */
    data class Renumbered(
        val moves: Map<EpisodeKey, EpisodeKey>,
    ) : EpisodeListChange

    /** Numbers changed, but not every episode in use was found again. Taking the new list would be guessing. */
    data object Unclear : EpisodeListChange
}

/**
 * Compares two lists of the same title. [inUse] are the episodes with a play, a position or a download.
 *
 * An episode is recognised by the ID a database gives it, else by the same number with the same real name, else by a
 * release time that occurs only once in both lists.
 */
fun compareEpisodeLists(
    stored: List<Episode>,
    listed: List<Episode>,
    inUse: Set<EpisodeKey>,
): EpisodeListChange {
    val finder = EpisodeFinder(stored, listed)
    val storedByKey = stored.associateBy { it.key }
    val found = inUse.associateWith { key -> storedByKey[key]?.let(finder::find) }
    val changed = inUse.any { key -> found[key]?.let { it != key } ?: storedByKey[key]?.let(finder::isAnotherEpisode) ?: false }
    if (!changed) return EpisodeListChange.SameNumbers

    val moves = LinkedHashMap<EpisodeKey, EpisodeKey>()
    for ((key, target) in found) {
        if (target == null || target in moves.values) return EpisodeListChange.Unclear
        moves[key] = target
    }
    val taken = moves.values.toMutableSet()
    for (episode in stored) {
        if (episode.key in moves) continue
        val target = finder.find(episode) ?: continue
        if (taken.add(target)) moves[episode.key] = target
    }
    return EpisodeListChange.Renumbered(moves)
}

private class EpisodeFinder(
    stored: List<Episode>,
    listed: List<Episode>,
) {
    private val byKey = listed.associateBy { it.key }
    private val byVideoId = listed.associateBy { it.videoId }
    private val byExternalId =
        listed
            .flatMap { episode ->
                episode.externalIds.map { it to episode.key }
            }.groupBy({ it.first }, { it.second })
    private val storedTimes = stored.groupingBy { it.releasedAt }.eachCount()
    private val byTime = listed.groupBy({ it.releasedAt }, { it.key })

    fun find(episode: Episode): EpisodeKey? {
        // Without numbers the video ID is all the episode has.
        if (episode.key == EpisodeKey.ofVideo(episode.videoId)) byVideoId[episode.videoId]?.let { return it.key }

        val byId = episode.externalIds.flatMap { byExternalId[it].orEmpty() }.toSet()
        // Two databases that point to different episodes: one of them is wrong.
        if (byId.isNotEmpty()) return byId.singleOrNull()

        if (episode.hasRealName && byKey[episode.key]?.name.equals(episode.name, ignoreCase = true)) return episode.key

        val time = episode.releasedAt?.takeIf { storedTimes[it] == 1 } ?: return null
        return byTime[time]?.singleOrNull()
    }

    /** Whether the new list has a different episode under the same number, by the ID of the same database. */
    fun isAnotherEpisode(episode: Episode): Boolean {
        val listed = byKey[episode.key]?.externalIds.orEmpty().toMap()
        return episode.externalIds.any { (source, id) -> listed[source]?.let { it != id } == true }
    }

    private val Episode.externalIds: List<Pair<IdSource, String>>
        get() = refs.mapNotNull { ref -> ref.externalId?.let { ref.source to it } }
}
