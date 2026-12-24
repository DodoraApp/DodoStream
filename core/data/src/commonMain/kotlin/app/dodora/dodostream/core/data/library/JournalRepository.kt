package app.dodora.dodostream.core.data.library

import app.dodora.dodostream.core.model.PlayId
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.TitleId
import app.dodora.dodostream.core.model.library.ContinueItem
import app.dodora.dodostream.core.model.library.EpisodeState
import app.dodora.dodostream.core.model.library.HistoryCursor
import app.dodora.dodostream.core.model.library.HistoryEntry
import app.dodora.dodostream.core.model.library.HistoryFilter
import app.dodora.dodostream.core.model.library.HistoryOverview
import app.dodora.dodostream.core.model.library.MarkScope
import app.dodora.dodostream.core.model.library.TitleJournal
import app.dodora.dodostream.core.model.rules.ContinueRow
import kotlinx.coroutines.flow.Flow

/** What the profile watched, and everything computed from it. Nothing here is stored twice. */
interface JournalRepository {
    /** The row on Home. An episode released while the flow is collected appears with the next collection. */
    fun continueWatching(profile: ProfileId): Flow<List<ContinueItem>>

    /** The same row together with the titles that [hide] took out of it. */
    fun continueRow(profile: ProfileId): Flow<ContinueRow>

    /** What to resume or start next for every title that was begun, also for one hidden from Continue Watching. */
    fun upNext(profile: ProfileId): Flow<Map<TitleId, ContinueItem>>

    /** What [profile] did with [title], one of its own. */
    fun journal(
        profile: ProfileId,
        title: TitleId,
    ): Flow<TitleJournal>

    /** The episodes of a season in the order of the add-on; [season] is null for episodes without one. */
    fun season(
        title: TitleId,
        season: Int?,
    ): Flow<List<EpisodeState>>

    /** One page of the timeline, newest first, starting after [before]. A page that is not full is the last one. */
    suspend fun history(
        profile: ProfileId,
        filter: HistoryFilter = HistoryFilter(),
        before: HistoryCursor? = null,
        size: Int = HISTORY_PAGE,
    ): List<HistoryEntry>

    /**
     * What the timeline contains as a whole, null when it is empty. It also emits the same value again: each time
     * something changed that the entries of [history] show.
     */
    fun historyChanges(profile: ProfileId): Flow<HistoryOverview?>

    /** Adds a viewing without a known time for every released, unwatched episode of [scope]. */
    suspend fun markWatched(
        title: TitleId,
        scope: MarkScope,
    ): Undo

    /** Removes all viewings and positions of [scope]. */
    suspend fun markUnwatched(
        title: TitleId,
        scope: MarkScope,
    ): Undo

    /** Removes single viewings. An episode stays watched while another one remains. */
    suspend fun removePlays(ids: List<PlayId>): Undo

    /** Removes all viewings of the timeline from [from] on. */
    suspend fun removeHistory(
        profile: ProfileId,
        from: Long = 0,
    ): Undo

    /** Takes a title out of Continue Watching until it is played again or a new episode is released. */
    suspend fun hide(title: TitleId): Undo

    /** Takes back [hide], however long ago that was. The title returns to the place its last activity gives it. */
    suspend fun showAgain(title: TitleId)
}

const val HISTORY_PAGE = 100

/** Takes one action back. Doing it twice changes nothing more. */
fun interface Undo {
    suspend fun undo()
}
