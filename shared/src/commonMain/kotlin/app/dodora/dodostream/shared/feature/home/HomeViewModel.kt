package app.dodora.dodostream.shared.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.dodora.dodostream.core.data.cache.Cached
import app.dodora.dodostream.core.data.catalog.Catalog
import app.dodora.dodostream.core.data.catalog.CatalogStore
import app.dodora.dodostream.core.data.catalog.DetailsStore
import app.dodora.dodostream.core.data.home.HomeLayoutStore
import app.dodora.dodostream.core.data.library.JournalRepository
import app.dodora.dodostream.core.data.library.ListRepository
import app.dodora.dodostream.core.data.library.TitleRepository
import app.dodora.dodostream.core.data.library.Undo
import app.dodora.dodostream.core.data.request.Importance
import app.dodora.dodostream.core.model.MetaDetail
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.library.ListEntry
import app.dodora.dodostream.core.model.library.TitleKind
import app.dodora.dodostream.core.model.library.TitleSource
import app.dodora.dodostream.core.model.rules.ContinueRow
import app.dodora.dodostream.core.model.rules.HomeLayout
import app.dodora.dodostream.core.model.rules.HomeRowId
import app.dodora.dodostream.core.model.rules.HomeRowKeys
import app.dodora.dodostream.core.model.rules.withMoved
import app.dodora.dodostream.shared.title.PlayTarget
import app.dodora.dodostream.shared.title.ShownTitle
import app.dodora.dodostream.shared.title.filledWith
import app.dodora.dodostream.shared.title.playTarget
import app.dodora.dodostream.shared.title.toAnswer
import app.dodora.dodostream.shared.title.toShownTitle
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.random.Random

/** Home of [profile]. Only the rows that are near are loaded; the others wait until somebody comes close. */
internal class HomeViewModel(
    private val profile: ProfileId,
    private val catalogStore: CatalogStore,
    private val details: DetailsStore,
    private val titles: TitleRepository,
    private val lists: ListRepository,
    private val journal: JournalRepository,
    private val layouts: HomeLayoutStore,
    private val random: Random,
) : ViewModel() {
    // Outside the flow below, so that coming back to the app shows what was there instead of loading again.
    private val answers = MutableStateFlow(emptyMap<String, CatalogAnswer>())
    private val wanted = MutableStateFlow(HERO_ROWS)
    private val patienceIsOver = MutableStateFlow(false)
    private val moreAbout = MutableStateFlow(emptyMap<String, MetaDetail>())
    private var catalogs = emptyList<Catalog>()
    private var layout = HomeLayout()
    private var heroes = emptyList<ShownTitle>()
    private var lookingAt: Job? = null

    private val myList: Flow<List<ListEntry>> = lists.myList(profile)

    /** The keys of all titles in My List. */
    val inMyList: StateFlow<Set<String>> =
        myList
            .map { list -> list.mapTo(mutableSetOf()) { it.title.toShownTitle().key } }
            .stateIn(viewModelScope, WhileVisible, emptySet())

    /** Details of the titles somebody stayed on, by the key of the title. */
    val moreDetails: StateFlow<Map<String, MetaDetail>> = moreAbout.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: StateFlow<HomeState> =
        catalogStore
            .catalogs(profile)
            .flatMapLatest(::observe)
            .distinctUntilChanged()
            .stateIn(viewModelScope, WhileVisible, HomeState.Loading)

    init {
        viewModelScope.launch {
            delay(PATIENCE_MILLIS)
            patienceIsOver.value = true
        }
    }

    private fun observe(catalogs: List<Catalog>): Flow<HomeState> =
        channelFlow {
            this@HomeViewModel.catalogs = catalogs
            val arranged = layouts.layout(profile).shareIn(this, SharingStarted.Eagerly, replay = 1)
            val present = catalogs.mapTo(mutableSetOf()) { it.key }
            answers.update { known -> known.filterKeys { it in present } }
            launch {
                val started = mutableSetOf<String>()
                combine(answers, wanted, arranged) { answers, count, layout ->
                    visibleCatalogs(catalogs, answers, layout).take(count)
                }.collect { near ->
                    near.forEachIndexed { index, catalog ->
                        if (!started.add(catalog.key)) return@forEachIndexed
                        val importance = if (index < ROWS_IN_SIGHT) Importance.Visible else Importance.Nearby
                        launch { catalogStore.titles(catalog, importance).collect { remember(catalog, it) } }
                    }
                }
            }
            combine(
                answers,
                journal.continueRow(profile),
                myList,
                patienceIsOver,
                arranged,
            ) { answers, watching, list, isLate, layout ->
                this@HomeViewModel.layout = layout
                homeState(catalogs, answers, watching, list, isLate, layout)
            }.collect { send(it) }
        }

    private fun remember(
        catalog: Catalog,
        answer: CatalogAnswer,
    ) = answers.update { known ->
        // What is known stays until there is news, a failure too: its notice must not flicker while it is asked again.
        if (answer is Cached.Loading && catalog.key in known) known else known + (catalog.key to answer)
    }

    private fun homeState(
        catalogs: List<Catalog>,
        answers: Map<String, CatalogAnswer>,
        watching: ContinueRow,
        myList: List<ListEntry>,
        isLate: Boolean,
        layout: HomeLayout,
    ): HomeState {
        val rows = homeRows(catalogs, answers, layout)
        // The library knows what matters for watching; the catalogs often know the rest.
        val inRows = rows.flatMap { it.titles.orEmpty() }.associateBy { it.key }

        fun ShownTitle.completed() = inRows[key]?.let { filledWith(it) } ?: this
        val cards = watching.shown.map { it.toCard() }.map { it.copy(title = it.title.completed()) }
        val shown = catalogs.filterNot { layout.isHidden(it.key) }
        val failed = shown.filter { answers[it.key] is Cached.Failed }
        val listed = myList.map { HomeListCard(it.title.id, it.title.toShownTitle().completed()) }.distinctBy { it.title.key }
        val sections = homeSections(catalogs, rows, cards, listed, layout, hasRemoved = watching.hidden.isNotEmpty())
        val hasHero = !layout.isHidden(HomeRowKeys.HERO)
        // Chosen once all of its rows have answered, so that the order never depends on which add-on is faster.
        if (!hasHero) {
            heroes = emptyList()
        } else if (heroes.isNotEmpty() || isLate || rows.take(HERO_ROWS).none { it.titles == null }) {
            heroes = chooseHeroes(heroes, rows, random)
        }
        return when {
            hasHero && heroes.isEmpty() && rows.isNotEmpty() && !isLate -> {
                HomeState.Loading
            }

            sections.none { it.hasTitles } -> {
                when {
                    rows.isNotEmpty() -> HomeState.Loading
                    failed.isNotEmpty() -> HomeState.Failed
                    shown.size < catalogs.size || cards.isNotEmpty() || listed.isNotEmpty() -> HomeState.AllHidden
                    else -> HomeState.NothingToShow
                }
            }

            else -> {
                val byKey = cards.associateBy { it.title.key }
                HomeState.Ready(
                    HomeContent(
                        heroes = heroes.map { title -> title.toHero(rows, layout, byKey[title.key]) },
                        sections = sections,
                        silentAddons = failed.map { it.addonName }.distinct(),
                    ),
                )
            }
        }
    }

    private fun ShownTitle.toHero(
        rows: List<HomeRow>,
        layout: HomeLayout,
        card: HomeResumeCard?,
    ): HomeHero {
        val row = rows.first { row -> row.titles.orEmpty().any { it.key == key } }
        return HomeHero(
            title = this,
            source = layout.name(row.key)?.let { HomeRowName(it) } ?: row.name,
            resume = card?.episode,
            isStarted = card?.progress != null,
            minutesLeft = card?.minutesLeft,
            hasNewEpisode = card?.isNew == true,
        )
    }

    /** The row [key] is on the screen: the next ones get ready. */
    fun onRowNear(key: String) {
        val place = visibleCatalogs(catalogs, answers.value, layout).indexOfFirst { it.key == key }
        wanted.update { maxOf(it, place + 1 + ROWS_AHEAD) }
    }

    /** Somebody stays on [title]. What its card did not say is loaded, unless they move on before. */
    fun onStay(title: ShownTitle) {
        lookingAt?.cancel()
        if (title.description != null || title.key in moreAbout.value) return
        lookingAt =
            viewModelScope.launch {
                val found = details.details(profile, title.type, title.id, Importance.Visible).first { it.settled }.merged
                if (found != null) moreAbout.update { it + (title.key to found) }
            }
    }

    fun target(card: HomeResumeCard): PlayTarget =
        playTarget(card.title, card.item.title.id, card.item.title.defaultVideoId, card.item.episode)

    /**
     * What "Play" starts for [title]. Null for a series nobody has begun: which episode comes first is known only on its
     * page.
     */
    suspend fun target(title: ShownTitle): PlayTarget? {
        if (title.isCollection) return null
        val content = (state.value as? HomeState.Ready)?.content
        content?.continueWatching?.find { it.title.key == title.key }?.let { return target(it) }
        if (title.kind == TitleKind.Series) return null
        return playTarget(title, titles.ensure(profile, TitleSource.Hint(title.toAnswer())), defaultVideoId = null, episode = null)
    }

    fun toggleMyList(title: ShownTitle) {
        viewModelScope.launch {
            val entry = myList.first().find { it.title.toShownTitle().key == title.key }
            if (entry != null) {
                val _ = lists.remove(entry.title.id)
            } else {
                lists.add(titles.ensure(profile, TitleSource.Hint(title.toAnswer())))
            }
        }
    }

    /** Takes [card] out of Continue Watching and gives back how to undo it. */
    suspend fun hide(card: HomeResumeCard): Undo = journal.hide(card.item.title.id)

    /** Moves the row [key] past its neighbour on the page: up with a [step] of -1, down with 1. */
    fun moveRow(
        key: String,
        step: Int,
    ) {
        val shown = (state.value as? HomeState.Ready)?.content?.sections.orEmpty().map { it.id.key }
        val rows = automaticRows(catalogs)
        val order = layout.sorted(rows.map { it.key }).withMoved(key, step, shown) ?: return
        viewModelScope.launch { layouts.move(profile, rows, order, key) }
    }

    /** Takes [row] off the page and gives back how to undo it. */
    suspend fun hideRow(row: HomeRowId): Undo {
        val known = answers.value
        val rows =
            rowsToHide(row, catalogs, layout) { changed -> repeatedCatalogs(catalogs, changed) { (known[it.key] as? Cached.Found)?.value } }
        return layouts.show(profile, rows, isShown = false)
    }

    fun retry() {
        viewModelScope.launch {
            val failed = catalogs.filter { answers.value[it.key] is Cached.Failed && !layout.isHidden(it.key) }
            // With nothing else on the page it loads again as a whole.
            if (state.value is HomeState.Failed) answers.update { known -> known - failed.mapTo(mutableSetOf()) { it.key } }
            failed.distinctBy { it.manifestUrl }.forEach { catalogStore.retry(it) }
        }
    }

    // All start values.
    private companion object {
        const val ROWS_IN_SIGHT = 3
        const val ROWS_AHEAD = 2

        /** So long the page waits for a title for its hero, if there is something else to show. */
        const val PATIENCE_MILLIS = 3_000L

        /** A turn of the device or a short look at another app asks nobody again. */
        val WhileVisible = SharingStarted.WhileSubscribed(5_000)
    }
}
