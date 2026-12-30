package app.dodora.dodostream.shared.feature.details

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.dodora.dodostream.core.data.catalog.CatalogStore
import app.dodora.dodostream.core.data.catalog.Details
import app.dodora.dodostream.core.data.catalog.DetailsStore
import app.dodora.dodostream.core.data.download.Downloads
import app.dodora.dodostream.core.data.library.JournalRepository
import app.dodora.dodostream.core.data.library.ListRepository
import app.dodora.dodostream.core.data.library.TitleRepository
import app.dodora.dodostream.core.data.library.Undo
import app.dodora.dodostream.core.data.request.Importance
import app.dodora.dodostream.core.data.settings.SettingsStore
import app.dodora.dodostream.core.data.trakt.TraktTitleStore
import app.dodora.dodostream.core.model.EpisodeKey
import app.dodora.dodostream.core.model.PersonRole
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.TitleId
import app.dodora.dodostream.core.model.download.Download
import app.dodora.dodostream.core.model.isCollection
import app.dodora.dodostream.core.model.library.EpisodeState
import app.dodora.dodostream.core.model.library.JournalEpisode
import app.dodora.dodostream.core.model.library.MarkScope
import app.dodora.dodostream.core.model.library.TitleJournal
import app.dodora.dodostream.core.model.library.TitleKind
import app.dodora.dodostream.core.model.library.TitleSource
import app.dodora.dodostream.core.model.library.toTitleAnswer
import app.dodora.dodostream.core.model.rules.MainAction
import app.dodora.dodostream.core.model.rules.TitleFacts
import app.dodora.dodostream.core.model.rules.isReleased
import app.dodora.dodostream.core.model.rules.mainAction
import app.dodora.dodostream.core.model.rules.seasonNames
import app.dodora.dodostream.core.model.rules.seasonPoster
import app.dodora.dodostream.core.model.rules.titleFacts
import app.dodora.dodostream.core.model.rules.titleIds
import app.dodora.dodostream.shared.title.MyListTitles
import app.dodora.dodostream.shared.title.PlayTarget
import app.dodora.dodostream.shared.title.ShownTitle
import app.dodora.dodostream.shared.title.filledWith
import app.dodora.dodostream.shared.title.playTarget
import app.dodora.dodostream.shared.title.toAnswer
import app.dodora.dodostream.shared.title.toShownTitle
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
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
    /** The episode a link asked for: the page shows its season and starts the row at it. */
    private val linkedVideoId: String?,
    private val details: DetailsStore,
    private val titles: TitleRepository,
    private val journal: JournalRepository,
    private val lists: ListRepository,
    private val downloads: Downloads,
    private val trakt: TraktTitleStore,
    private val catalogs: CatalogStore,
    private val settings: SettingsStore,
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

    private val myListTitles = MyListTitles(profile, lists, titles)
    val myList: StateFlow<Set<String>> =
        myListTitles.keys.stateIn(viewModelScope, SharingStarted.WhileSubscribed(KEEP_MILLIS), emptySet())

    fun toggleMyList(other: ShownTitle) {
        viewModelScope.launch { myListTitles.toggle(other) }
    }

    /** What Trakt adds as last shown, so that coming back to the page finds the same card, and what the yes was said to. */
    private var shownExtras: DetailsExtras.On? = null
    private var answeredExtras: DetailsExtras? = null

    fun answerExtras(wanted: Boolean) {
        if (wanted) answeredExtras = extras.value
        viewModelScope.launch { settings.setAsksTrakt(wanted) }
    }

    /** Nobody is asked for similar titles before their row has come near. */
    private val isSimilarNear = MutableStateFlow(false)

    /** The similar titles found last and whom they came from, so that coming back to the page finds the same row. */
    private var foundSimilar: Pair<Any, List<ShownTitle>>? = null

    fun askSimilar() {
        isSimilarNear.value = true
    }

    /** The add-ons first. Trakt is asked only if they have none, and only after a yes. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val similar: StateFlow<SimilarRow> =
        if (shown.kind == TitleKind.Channel) {
            MutableStateFlow(SimilarRow())
        } else {
            // The IDs of the title are what the details say, once nobody is about to add one.
            val ids =
                answers
                    .filter { it.settled }
                    .map { news ->
                        val isTitle = news.merged?.isCollection != true && news.merged?.behaviorHints?.isLive != true
                        if (isTitle) titleIds(shown.kind, shown.id, news.answers.map { it.second }) else emptyList()
                    }.distinctUntilChanged()
            combine(library.filterNotNull(), ids, settings.asksTrakt, ::Triple)
                .flatMapLatest { (title, ids, asks) -> similar(title, ids, asks == true) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(KEEP_MILLIS), SimilarRow())
        }

    /** [ids] are empty for what has no similar titles. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun similar(
        title: TitleId,
        ids: List<String>,
        asksTrakt: Boolean,
    ): Flow<SimilarRow> {
        if (ids.isEmpty()) return flowOf(SimilarRow(asksTrakt = asksTrakt))
        return catalogs.similarRequests(profile, shown.type, ids).flatMapLatest { requests ->
            flow {
                val traktId = if (asksTrakt && trakt.isOffered) trakt.imdbId(title, shown.id) else null
                val asked = requests to traktId
                // Cards stay while somebody else is asked too; that there were none holds only for the same.
                val before = foundSimilar?.let { (from, titles) -> titles.takeIf { from == asked || titles.isNotEmpty() } }
                val row = SimilarRow(before, fromAddons = requests.isNotEmpty(), asksTrakt = asksTrakt)
                if (requests.isEmpty() && traktId == null) {
                    emit(row.copy(titles = emptyList()))
                    return@flow
                }
                emit(row)
                isSimilarNear.first { it }
                val own = catalogs.similar(requests, ids).map { it.toShownTitle() }
                val found = own.ifEmpty { traktId?.let { similarAtTrakt(it) }.orEmpty() }
                foundSimilar = asked to found
                emit(row.copy(titles = found))
            }
        }
    }

    private suspend fun similarAtTrakt(imdbId: String): List<ShownTitle> {
        val found = trakt.similar(imdbId, shown.kind == TitleKind.Movie)
        return found.shown(imdbId, shown.type, details.mayKnow(profile).first())
    }

    /** The page never waits for it. Trakt is asked only after a yes. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val extras: StateFlow<DetailsExtras> =
        if (!trakt.isOffered || shown.kind == TitleKind.Channel) {
            MutableStateFlow(DetailsExtras.None)
        } else {
            combine(library.filterNotNull(), answers, settings.asksTrakt, ::Triple)
                .flatMapLatest { (title, answers, asks) -> extras(title, answers, asks) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(KEEP_MILLIS), DetailsExtras.None)
        }

    private fun extras(
        title: TitleId,
        answers: Details,
        asks: Boolean?,
    ): Flow<DetailsExtras> =
        flow {
            if (answers.merged?.isCollection == true) {
                emit(DetailsExtras.None)
                return@flow
            }
            val id = trakt.imdbId(title, shown.id)
            if (asks != true) {
                val hasQuestion = id != null && answers.settled
                emit(
                    if (!hasQuestion) {
                        DetailsExtras.None
                    } else if (asks == null) {
                        DetailsExtras.Undecided
                    } else {
                        DetailsExtras.Declined
                    },
                )
                return@flow
            }
            // The add-ons may still name the ID, and the line of the ratings keeps its room until then.
            if (id == null && answers.settled) return@flow emit(DetailsExtras.None)
            val start = shownExtras ?: DetailsExtras.On(answered = answeredExtras)
            emit(start)
            if (id == null || !answers.settled) return@flow
            val isMovie = shown.kind == TitleKind.Movie
            coroutineScope {
                val ratings = async { trakt.ratings(id, isMovie) }
                val facts = async { if (isMovie) null else trakt.facts(id) }
                val series = async { if (isMovie) trakt.filmSeries(id) else null }
                val top = start.copy(ratings = ratings.await(), facts = facts.await())
                emit(top)
                val all = top.withRows(id, shown.type, series.await(), details.mayKnow(profile).first())
                // What takes the place of the offer is known only with the row of similar titles.
                if (start.answered != null) {
                    askSimilar()
                    similar.first { it.asksTrakt && it.titles != null }
                }
                shownExtras = all.copy(answered = null)
                answeredExtras = null
                emit(all.copy(answered = null))
            }
        }

    private suspend fun askAddons() {
        library.value = library.value ?: titles.ensure(profile, TitleSource.Hint(shown.toAnswer()))
        details.details(profile, shown.type, shown.id, Importance.Opened).collect { news ->
            val found = news.answers.map { (addon, meta) -> meta.toTitleAnswer(shown.kind, addon) }
            if (news.settled) {
                store(TitleSource.Loaded(found, news.everyAddonAnswered))
            } else {
                // While others are still on their way, an answer only fills gaps.
                found.forEach { store(TitleSource.Hint(it)) }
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
                val linked = linkedVideoId?.let { wanted -> known.journal.episodes.find { it.videoId == wanted } }
                val season =
                    when {
                        chosen != null -> chosen.number
                        linked != null -> linked.season
                        else -> known.journal.openingSeason(action ?: MainAction.Play())
                    }
                episodes(known, season).map { state(known, answers, action, season, linked?.key, it) }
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
        linked: EpisodeKey?,
        episodes: List<EpisodeState>,
    ): DetailsState {
        val now = nowMillis()
        val merged = answers.merged
        val videos = merged?.videos.orEmpty().associateBy { it.id }
        val journal = known.journal
        val title = if (merged == null) shown else shown.filledWith(merged)
        return DetailsState(
            title = title,
            facts = merged?.titleFacts(title.kind, title.name, title.rating) ?: TitleFacts(),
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
                        episodes = episodes.map { DetailsEpisode(it, it.episode.isReleased(now), videos[it.episode.videoId]) },
                        next =
                            linked
                                ?: (action as? MainAction.Play)?.episode?.key
                                ?: (action as? MainAction.Wait)?.episode?.key,
                        marks = journal.marks(shown.kind, MarkScope.Season(season), now),
                        names = merged?.seasonNames().orEmpty(),
                        overview =
                            merged
                                ?.seasons
                                ?.find { it.season == season }
                                ?.overview
                                ?.trim(),
                        posterUrl = merged?.seasonPoster(season),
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
        val target = playTarget(state.value.title, title, fields?.defaultVideoId, episode)
        val video =
            answers.value.merged
                ?.videos
                ?.find { it.id == target.videoId }
        val guests = video?.people.orEmpty().filter { it.role == PersonRole.GuestStar }
        return target.copy(guestStars = guests.map { it.name }.distinct().take(MOST_GUESTS))
    }

    /** For release days in words. */
    val now: Long get() = nowMillis()

    fun retry() {
        viewModelScope.launch { details.retry(profile, shown.type, shown.id) }
    }

    private companion object {
        /** A turn of the device or a short look at another app asks nobody again. */
        const val KEEP_MILLIS = 5_000L
        const val MOST_GUESTS = 3
    }
}
