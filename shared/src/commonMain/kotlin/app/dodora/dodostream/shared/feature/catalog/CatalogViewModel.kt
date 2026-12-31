package app.dodora.dodostream.shared.feature.catalog

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.dodora.dodostream.core.data.cache.Cached
import app.dodora.dodostream.core.data.catalog.Catalog
import app.dodora.dodostream.core.data.catalog.CatalogStore
import app.dodora.dodostream.core.model.MetaPreview
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.shared.title.MyListTitles
import app.dodora.dodostream.shared.title.ShownTitle
import app.dodora.dodostream.shared.title.toShownTitle
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The titles of [source], page by page: the next one is asked for when the end comes near. */
internal class CatalogViewModel(
    private val profile: ProfileId,
    private val source: CatalogSource,
    private val catalogs: CatalogStore,
    private val myList: MyListTitles,
) : ViewModel() {
    private val mutableState = MutableStateFlow(CatalogState())
    val state: StateFlow<CatalogState> = mutableState.asStateFlow()
    val inMyList: StateFlow<Set<String>> = myList.keys.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())
    private var catalog: Catalog? = null
    private var loading: Job? = null

    init {
        load()
    }

    /** Shows only the genre at [index], or all with null. */
    fun choose(index: Int?) {
        if (index == mutableState.value.selected) return
        loading?.cancel()
        mutableState.update { it.copy(selected = index, content = CatalogContent()) }
        load()
    }

    fun onEndNear() {
        val content = mutableState.value.content
        if (!content.isLoading && !content.hasFailed && catalog?.hasPages == true && content.next != null) load()
    }

    fun retry() {
        val known = catalog ?: return
        loading?.cancel()
        loading =
            viewModelScope.launch {
                catalogs.retry(known)
                load()
            }
    }

    fun toggleMyList(title: ShownTitle) {
        viewModelScope.launch { myList.toggle(title) }
    }

    private fun load() {
        when (source) {
            is CatalogSource.Installed -> {
                ask { catalogs.catalog(profile, source.key) }
            }

            is CatalogSource.Part -> {
                ask { catalogs.catalog(profile, source.addonId, source.type, source.catalogId, source.genre) }
            }

            is CatalogSource.Fixed -> {
                change { withPage(0, source.titles.distinctBy { it.key }).copy(isLoading = false) }
            }
        }
    }

    /** Asks for the next page of the catalog that [find] knows. */
    private fun ask(find: suspend () -> Catalog?) {
        change { copy(isLoading = true, hasFailed = false) }
        loading =
            viewModelScope.launch {
                val found = catalog ?: find()
                if (found == null) {
                    // The add-on was removed in the meantime.
                    change { copy(isLoading = false, hasFailed = true) }
                    return@launch
                }
                catalog = found
                mutableState.update { it.copy(genres = found.genres, hasPages = found.hasPages) }
                val shown = mutableState.value
                val page = shown.content.pageCount
                val selectedGenre = shown.selected?.let { found.genres[it] }
                catalogs.page(found, selectedGenre, shown.content.next ?: 0).collect { show(page, it) }
            }
    }

    private fun show(
        page: Int,
        answer: Cached<List<MetaPreview>>,
    ) = change {
        when (answer) {
            Cached.Loading -> {
                this
            }

            is Cached.Found -> {
                withPage(
                    page,
                    answer.value.map { it.toShownTitle(catalog?.looksLikeCollection == true) },
                ).copy(isLoading = answer.refreshing)
            }

            Cached.NothingFound -> {
                withPage(page, emptyList()).copy(isLoading = false)
            }

            is Cached.Failed -> {
                copy(isLoading = false, hasFailed = true)
            }
        }
    }

    private fun change(edit: CatalogContent.() -> CatalogContent) = mutableState.update { it.copy(content = it.content.edit()) }
}
