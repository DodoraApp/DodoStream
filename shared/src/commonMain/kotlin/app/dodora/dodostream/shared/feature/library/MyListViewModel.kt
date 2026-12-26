package app.dodora.dodostream.shared.feature.library

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.dodora.dodostream.core.data.library.JournalRepository
import app.dodora.dodostream.core.data.library.ListRepository
import app.dodora.dodostream.core.data.library.Undo
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.TitleId
import app.dodora.dodostream.core.model.library.MarkScope
import app.dodora.dodostream.core.model.rules.ListFilter
import app.dodora.dodostream.core.model.rules.ListOrder
import app.dodora.dodostream.core.model.rules.ListedTitle
import app.dodora.dodostream.shared.title.PlayTarget
import app.dodora.dodostream.shared.title.playTarget
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

internal class ClearedUp(
    val count: Int,
    val undo: Undo,
)

/** My List of [profile], from the database alone. */
internal class MyListViewModel(
    profile: ProfileId,
    private val lists: ListRepository,
    private val journal: JournalRepository,
) : ViewModel() {
    private val titles: Flow<List<ListedTitle>> =
        combine(lists.myList(profile), journal.upNext(profile), lists.caughtUp(profile)) { entries, next, caughtUp ->
            entries.map { entry ->
                val id = entry.title.id
                ListedTitle(entry, next[id], isCaughtUp = id in caughtUp, isFinished = caughtUp[id] == true)
            }
        }

    val search = TextFieldState()
    private val filter = MutableStateFlow(ListFilter())
    private val order = MutableStateFlow(ListOrder.Automatic)

    /** Null until the database has answered. */
    val state: StateFlow<MyListState?> =
        flow {
            // Begins anew with each visit and each choice of an order, never under the eyes of the user.
            var shown = emptyList<TitleId>()
            var shownOrder = order.value
            val ordered =
                combine(titles, order) { titles, order ->
                    shown = keepOrder(if (order == shownOrder) shown else emptyList(), titles, order)
                    shownOrder = order
                    val byId = titles.associateBy { it.id }
                    shown.mapNotNull { byId[it] } to order
                }
            val name = snapshotFlow { search.text.toString() }
            emitAll(
                combine(ordered, filter, name) { (titles, order), filter, name ->
                    myListState(titles, filter.copy(name = name.trim()), order)
                },
            )
        }.distinctUntilChanged().stateIn(viewModelScope, SharingStarted.WhileSubscribed(KEEP_MILLIS), null)

    fun filter(change: (ListFilter) -> ListFilter) = filter.update(change)

    fun sort(by: ListOrder) {
        order.value = by
    }

    fun clearFilter() {
        filter.value = ListFilter()
        search.clearText()
    }

    /** Takes everything that is watched out of the list. */
    suspend fun clearUp(): ClearedUp {
        val watched = titles.first().filter { it.isFinished }.map { it.id }
        return ClearedUp(watched.size, lists.remove(watched))
    }

    fun target(card: MyListCard): PlayTarget {
        val title = card.listed.entry.title
        return playTarget(card.title, title.id, title.defaultVideoId, card.listed.next?.episode)
    }

    suspend fun remove(card: MyListCard): Undo = lists.remove(card.listed.id)

    suspend fun markWatched(card: MyListCard): Undo = journal.markWatched(card.listed.id, MarkScope.WholeTitle)

    private companion object {
        /** A turn of the device or a short look at another page keeps the order. */
        const val KEEP_MILLIS = 5_000L
    }
}
