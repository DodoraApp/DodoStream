package app.dodora.dodostream.shared.feature.collection

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.dodora.dodostream.core.data.catalog.CollectionAnswer
import app.dodora.dodostream.core.data.catalog.CollectionStore
import app.dodora.dodostream.core.data.request.Importance
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.rules.CollectionParts
import app.dodora.dodostream.shared.feature.catalog.CatalogViewModel
import app.dodora.dodostream.shared.title.MyListTitles
import app.dodora.dodostream.shared.title.ShownTitle
import app.dodora.dodostream.shared.title.filledWith
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The metadata and resolved parts of one collection. Catalog pages themselves are separate [CatalogViewModel]s. */
internal class CollectionViewModel(
    private val profile: ProfileId,
    title: ShownTitle,
    private val collections: CollectionStore,
    private val myList: MyListTitles,
) : ViewModel() {
    private val mutableState = MutableStateFlow(CollectionState(title))
    val state: StateFlow<CollectionState> = mutableState.asStateFlow()
    val inMyList: StateFlow<Set<String>> = myList.keys.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())
    private var loading: Job? = null

    init {
        load()
    }

    fun retry() {
        loading?.cancel()
        loading =
            viewModelScope.launch {
                collections.retry(profile, mutableState.value.title.type, mutableState.value.title.id)
                load()
            }
    }

    fun toggleMyList(title: ShownTitle) {
        viewModelScope.launch { myList.toggle(title) }
    }

    private fun load() {
        mutableState.update { it.copy(status = CollectionStatus.Loading) }
        loading =
            viewModelScope.launch {
                collections
                    .collection(
                        profile,
                        mutableState.value.title.type,
                        mutableState.value.title.id,
                        Importance.Opened,
                        mutableState.value.title.fromCollectionCatalog,
                    ).collect { answer ->
                        mutableState.update {
                            val ready = answer as? CollectionAnswer.Ready
                            it.copy(
                                title = ready?.let { found -> it.title.filledWith(found.title) } ?: it.title,
                                parts = ready?.parts ?: it.parts,
                                status =
                                    when (answer) {
                                        CollectionAnswer.Loading -> CollectionStatus.Loading
                                        is CollectionAnswer.Ready -> CollectionStatus.Ready
                                        CollectionAnswer.Empty -> CollectionStatus.Empty
                                        CollectionAnswer.NotInstalled -> CollectionStatus.NotInstalled
                                        is CollectionAnswer.Failed -> CollectionStatus.Failed
                                    },
                            )
                        }
                    }
            }
    }
}

internal data class CollectionState(
    val title: ShownTitle,
    val parts: CollectionParts = CollectionParts(),
    val status: CollectionStatus = CollectionStatus.Loading,
)

internal enum class CollectionStatus {
    Loading,
    Ready,
    Empty,
    NotInstalled,
    Failed,
}
