package app.dodora.dodostream.shared.feature.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.dodora.dodostream.core.data.catalog.CatalogStore
import app.dodora.dodostream.core.data.library.Undo
import app.dodora.dodostream.core.data.search.KnownTitle
import app.dodora.dodostream.core.data.search.SearchStore
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.search.NameIndex
import app.dodora.dodostream.core.model.search.searchKey
import app.dodora.dodostream.shared.artwork.libraryArtwork
import app.dodora.dodostream.shared.title.MyListTitles
import app.dodora.dodostream.shared.title.ShownTitle
import app.dodora.dodostream.shared.title.toShownTitle
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The search of [profile]. Typing never asks an add-on; that takes [search]. With a [start] it searches for that at once. */
internal class SearchViewModel(
    private val profile: ProfileId,
    private val store: SearchStore,
    private val catalogs: CatalogStore,
    private val myList: MyListTitles,
    val start: String? = null,
) : ViewModel() {
    private val typed = MutableStateFlow("")

    // Outside the flow below, so that coming back from a title shows what was there.
    private val results = MutableStateFlow<SearchResults?>(null)
    private var searching: Job? = null

    val state: StateFlow<SearchState> =
        combine(typed, store.recent(profile), store.known(profile), results, ::stateOf)
            .stateIn(viewModelScope, WhileVisible, SearchState.Opening)

    val inMyList: StateFlow<Set<String>> = myList.keys.stateIn(viewModelScope, WhileVisible, emptySet())

    init {
        start?.let(::search)
    }

    /** Another text calls the search off and goes back to suggesting. */
    fun onType(text: String) {
        typed.value = text.trim()
        if (results.value?.text == typed.value) return
        searching?.cancel()
        results.value = null
    }

    /** Asks every catalog that can search. The search before it is called off. */
    fun search(text: String) {
        val wanted = text.trim()
        searching?.cancel()
        typed.value = wanted
        results.value = if (wanted.isEmpty()) null else SearchResults(wanted)
        if (wanted.isEmpty()) return
        searching =
            viewModelScope.launch {
                store.remember(profile, wanted)
                val asked = catalogs.searchable(profile).first()
                results.update { it?.copy(waiting = asked, hasNobodyToAsk = asked.isEmpty()) }
                store.ask(asked, wanted).collect { (catalog, answer) -> results.update { it?.with(catalog, answer) } }
            }
    }

    /** Asks the catalogs that failed once more; what the others found stays. */
    fun retry() {
        val now = results.value?.takeIf { it.isDone && it.failed.isNotEmpty() } ?: return
        results.value = now.copy(waiting = now.failed)
        searching =
            viewModelScope.launch {
                store.askAgain(now.failed, now.text).collect { (catalog, answer) -> results.update { it?.with(catalog, answer) } }
            }
    }

    fun toggleMyList(title: ShownTitle) {
        viewModelScope.launch { myList.toggle(title) }
    }

    suspend fun forget(text: String): Undo = store.forget(profile, text)

    suspend fun forgetAll(): Undo = store.forgetAll(profile)

    private fun stateOf(
        text: String,
        recent: List<String>,
        known: NameIndex<KnownTitle>,
        results: SearchResults?,
    ): SearchState {
        if (results != null && results.text == text) return SearchState.Found(results)
        if (text.isEmpty()) return SearchState.Start(recent)
        val key = searchKey(text)
        return SearchState.Typing(
            text = text,
            recent = NameIndex(recent.filter { searchKey(it) != key }) { it }.find(text, MOST_RECENT),
            titles = known.find(text, MOST_TITLES).map { it.toShownTitle() },
        )
    }

    private fun KnownTitle.toShownTitle(): ShownTitle {
        val shown = title.toShownTitle()
        if (!inLibrary) return shown
        return shown.copy(
            backdropUrl = shown.backdropUrl?.let(::libraryArtwork),
            posterUrl = shown.posterUrl?.let(::libraryArtwork),
            logoUrl = shown.logoUrl?.let(::libraryArtwork),
        )
    }

    // Start values.
    private companion object {
        const val MOST_RECENT = 3
        const val MOST_TITLES = 8

        /** A turn of the device keeps everything as it is. */
        val WhileVisible = SharingStarted.WhileSubscribed(5_000)
    }
}
