package app.dodora.dodostream.shared.feature.details

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.dodora.dodostream.core.data.catalog.Details
import app.dodora.dodostream.core.data.catalog.DetailsStore
import app.dodora.dodostream.core.data.download.Downloads
import app.dodora.dodostream.core.data.library.JournalRepository
import app.dodora.dodostream.core.data.library.ListRepository
import app.dodora.dodostream.core.data.library.TitleRepository
import app.dodora.dodostream.core.data.library.Undo
import app.dodora.dodostream.core.data.request.Importance
import app.dodora.dodostream.core.model.EpisodeKey
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.TitleId
import app.dodora.dodostream.core.model.download.Download
import app.dodora.dodostream.core.model.library.EpisodeState
import app.dodora.dodostream.core.model.library.JournalEpisode
import app.dodora.dodostream.core.model.library.MarkScope
import app.dodora.dodostream.core.model.library.TitleJournal
import app.dodora.dodostream.core.model.library.TitleKind
import app.dodora.dodostream.core.model.library.TitleSource
import app.dodora.dodostream.core.model.library.toTitleAnswer
import app.dodora.dodostream.core.model.rules.MainAction
import app.dodora.dodostream.core.model.rules.isReleased
import app.dodora.dodostream.core.model.rules.mainAction
import app.dodora.dodostream.shared.title.PlayTarget
import app.dodora.dodostream.shared.title.ShownTitle
import app.dodora.dodostream.shared.title.filledWith
import app.dodora.dodostream.shared.title.playTarget
import app.dodora.dodostream.shared.title.toAnswer
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * The page of [shown] for [profile]. The answers of the add-ons go through the library, so that episodes, their marks and
 * what comes next always come from one place, and an opened title is known without asking anybody next time.
 */
internal class DetailsViewModel(
    private val profile: ProfileId,
    private val shown: ShownTitle,
    private val details: DetailsStore,
    private val titles: TitleRepository,
    private val journal: JournalRepository,
    private val lists: ListRepository,
    private val downloads: Downloads,
    private val nowMillis: () -> Long,
) : ViewModel() {
    // Outside the flow below, so that coming back to the page shows what was there.
    private val library = MutableStateFlow<TitleId?>(null)
    private val answers = MutableStateFlow(Details())
    private val chosen = MutableStateFlow<Season?>(null)

    /** A season somebody chose, also the one without a number. */
    private data class Season(
        val number: Int?,
    )

    private class Known(
        val title: TitleId,
        val releasedAt: Long?,
        val journal: TitleJournal,
        val isInMyList: Boolean,
    )

    val state: StateFlow<DetailsState> =
        channelFlow {
            launch { askAddons() }
            page().collect { send(it) }
        }.distinctUntilChanged().stateIn(viewModelScope, SharingStarted.WhileSubscribed(KEEP_MILLIS), DetailsState(shown))

    /** What is on the device of this title, or on its way there. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val downloaded: StateFlow<Map<EpisodeKey, Download>> =
        library
            .flatMapLatest { title ->
                if (title == null) return@flatMapLatest flowOf(emptyMap())
                downloads.downloads(profile).map { all -> all.filter { it.title.id == title }.associateBy { it.episodeKey } }
            }.distinctUntilChanged()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(KEEP_MILLIS), emptyMap())

    private suspend fun askAddons() {
        var asked = false
        library.value = library.value ?: titles.ensure(profile, TitleSource.Hint(shown.toAnswer()))
        details.details(profile, shown.type, shown.id, Importance.Opened).collect { news ->
            val found = news.answers.map { (addon, meta) -> meta.toTitleAnswer(shown.kind, addon) }
            if (news.settled) {
                store(TitleSource.Loaded(found, news.everyAddonAnswered, asked))
                asked = false
            } else {
                // While others are still on their way, an answer only fills gaps.
                found.forEach { store(TitleSource.Hint(it)) }
                asked = true
            }
            // Only now, when the library knows it too.
            answers.value = news
        }
    }

    private suspend fun store(source: TitleSource) {
        val title = library.value ?: return
        // The same title as before, or the one it turned out to be.
        titles.refresh(title, source)?.let { library.value = it }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun page(): Flow<DetailsState> =
        library.filterNotNull().flatMapLatest { title ->
            val known =
                combine(titles.title(title), journal.journal(profile, title), lists.isInMyList(title)) { stored, journal, isInMyList ->
                    Known(title, stored?.fields?.releasedAt, journal, isInMyList)
                }
            combine(known, answers, chosen, ::Triple).flatMapLatest { (known, answers, chosen) ->
                val action = action(known, answers)
                val season = if (chosen == null) known.journal.openingSeason(action ?: MainAction.Play()) else chosen.number
                episodes(known, season).map { state(known, answers, action, season, it) }
            }
        }

    private fun episodes(
        known: Known,
        season: Int?,
    ): Flow<List<EpisodeState>> = if (known.journal.episodes.isEmpty()) flowOf(emptyList()) else journal.season(known.title, season)

    private fun action(
        known: Known,
        answers: Details,
    ): MainAction? {
        val mayHaveEpisodes = shown.kind == TitleKind.Series && known.journal.episodes.isEmpty() && known.journal.next == null
        // A series is played as a whole only if everybody said that it has no episodes.
        if (mayHaveEpisodes && !(answers.settled && answers.everyAddonAnswered)) return null
        val title = answers.merged?.let { shown.filledWith(it) } ?: shown
        return mainAction(title.kind, known.releasedAt, known.journal, nowMillis(), title.isLive)
    }

    private fun state(
        known: Known,
        answers: Details,
        action: MainAction?,
        season: Int?,
        episodes: List<EpisodeState>,
    ): DetailsState {
        val now = nowMillis()
        val merged = answers.merged
        val overviews = merged?.videos.orEmpty().associate { it.id to it.overview?.trim()?.ifEmpty { null } }
        val journal = known.journal
        return DetailsState(
            title = if (merged == null) shown else shown.filledWith(merged),
            action = action,
            hasNewEpisode = journal.next?.isNewEpisode == true,
            isInMyList = known.isInMyList,
            marks = journal.marks(shown.kind, MarkScope.WholeTitle, now),
            seasons =
                if (episodes.isEmpty()) {
                    null
                } else {
                    DetailsSeasons(
                        numbers = journal.episodes.map { it.season }.distinct(),
                        selected = season,
                        episodes = episodes.map { DetailsEpisode(it, it.episode.isReleased(now), overviews[it.episode.videoId]) },
                        next = (action as? MainAction.Play)?.episode?.key ?: (action as? MainAction.Wait)?.episode?.key,
                        marks = journal.marks(shown.kind, MarkScope.Season(season), now),
                    )
                },
            people = merged?.people().orEmpty(),
            trailers = merged?.trailers().orEmpty(),
            isLoading = !answers.settled,
            isIncomplete = answers.settled && !answers.everyAddonAnswered && (merged == null || action == null),
        )
    }

    fun chooseSeason(number: Int?) {
        chosen.value = Season(number)
    }

    fun toggleMyList() {
        viewModelScope.launch {
            val title = library.value ?: return@launch
            if (lists.isInMyList(title).first()) {
                val _ = lists.remove(title)
            } else {
                lists.add(title)
            }
        }
    }

    /** Marks [scope] and gives back how to undo it. The page stays with the season it shows, whatever comes next. */
    suspend fun mark(
        scope: MarkScope,
        watched: Boolean,
    ): Undo? {
        val title = library.value ?: return null
        state.value.seasons?.let { chooseSeason(it.selected) }
        return if (watched) journal.markWatched(title, scope) else journal.markUnwatched(title, scope)
    }

    /** What to play for [key], or null while the library does not know the title. */
    suspend fun target(key: EpisodeKey): PlayTarget? {
        val title = library.value ?: return null
        val fields = titles.title(title).first()?.fields
        val episode =
            if (key == EpisodeKey.Title) {
                null
            } else {
                val known = journal.journal(profile, title).first()
                known.episodes.find { it.key == key } ?: known.next?.episode?.takeIf { it.key == key } ?: JournalEpisode.of(key)
            }
        return playTarget(state.value.title, title, fields?.defaultVideoId, episode)
    }

    /** For release days in words. */
    val now: Long get() = nowMillis()

    fun retry() {
        viewModelScope.launch { details.retry(profile, shown.type, shown.id) }
    }

    private companion object {
        /** A turn of the device or a short look at another app asks nobody again. */
        const val KEEP_MILLIS = 5_000L
    }
}
