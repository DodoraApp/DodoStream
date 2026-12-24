package app.dodora.dodostream.core.model.library

import app.dodora.dodostream.core.model.EpisodeKey
import app.dodora.dodostream.core.model.PlayId
import app.dodora.dodostream.core.model.TitleId

/** The part of a title that a card, a history entry and the start of playback need. Everything unknown is null. */
data class JournalTitle(
    val id: TitleId,
    val kind: TitleKind,
    /** Type and ID of the add-on, unchanged, for requests. */
    val type: String,
    val contentId: String,
    val defaultVideoId: String? = null,
    val name: String,
    val year: Int? = null,
    val poster: String? = null,
    val posterShape: String? = null,
    val background: String? = null,
    val logo: String? = null,
)

/** An episode as the journal knows it. After an import only [key], [season] and [number] are certain. */
data class JournalEpisode(
    val key: EpisodeKey,
    val season: Int? = null,
    val number: Int? = null,
    /** The add-on's own ID, for requests. */
    val videoId: String? = null,
    val name: String? = null,
    val image: String? = null,
    val releasedAt: Long? = null,
    val runtimeMs: Long? = null,
) {
    companion object {
        private val numbered = Regex("""s(\d+)e(\d+)""")

        /** All that [key] itself tells, for an episode whose list has not arrived. */
        fun of(key: EpisodeKey): JournalEpisode {
            val numbers = numbered.matchEntire(key.value)?.groupValues
            return JournalEpisode(key, season = numbers?.get(1)?.toIntOrNull(), number = numbers?.get(2)?.toIntOrNull())
        }
    }
}

/** Where playback stopped. Exists only for playback with a fixed length. */
data class SavedPosition(
    val positionMs: Long,
    val durationMs: Long,
    val updatedAt: Long,
)

/** A card in Continue Watching: resume [position], or start [episode] from the beginning. */
data class ContinueItem(
    val title: JournalTitle,
    /** Null for a movie. */
    val episode: JournalEpisode?,
    val position: SavedPosition?,
    /** Orders the row, newest first. */
    val activeAt: Long,
    /** The user had seen everything, and [episode] was released afterwards. */
    val isNewEpisode: Boolean,
)

/** What a profile did with one title: all its page needs to know what comes next. */
data class TitleJournal(
    /** In the order they are watched, specials last. */
    val episodes: List<JournalEpisode> = emptyList(),
    val watched: Set<EpisodeKey> = emptySet(),
    /** What to resume or start next, also when the title is hidden from Continue Watching. */
    val next: ContinueItem? = null,
)

data class EpisodeState(
    val episode: JournalEpisode,
    val timesWatched: Int,
    /** The same episode was watched through another title of the profile, for example an anime in another numbering. */
    val isWatchedElsewhere: Boolean,
    val position: SavedPosition?,
) {
    val isWatched: Boolean get() = timesWatched > 0 || isWatchedElsewhere
}

/** One viewing in the timeline. [episode] is null for a movie. */
data class HistoryEntry(
    val id: PlayId,
    val playedAt: Long,
    val title: JournalTitle,
    val episode: JournalEpisode?,
) {
    val cursor: HistoryCursor get() = HistoryCursor(playedAt, id)
}

/** The last entry of a page; the next page starts after it. */
data class HistoryCursor(
    val playedAt: Long,
    val id: PlayId,
)

data class HistoryFilter(
    val kind: TitleKind? = null,
    /** Part of a name, normalized like `title.search_name`: lower case, without accents. */
    val name: String? = null,
    /** Only viewings from this time on. */
    val from: Long? = null,
    /** Only viewings before this time. */
    val until: Long? = null,
)

/** What the timeline of a profile contains as a whole. */
data class HistoryOverview(
    val firstAt: Long,
    val kinds: Set<TitleKind>,
)

/** A title in My List. */
data class ListEntry(
    val title: JournalTitle,
    val addedAt: Long,
    /** At least one viewing exists. */
    val isStarted: Boolean,
)

/** What "Mark as watched" and "Mark as unwatched" apply to. */
sealed interface MarkScope {
    data class Episode(
        val key: EpisodeKey,
    ) : MarkScope

    /** [number] is null for episodes without a season. */
    data class Season(
        val number: Int?,
    ) : MarkScope

    /** A movie, or a series with all its seasons. */
    data object WholeTitle : MarkScope
}
