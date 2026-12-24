package app.dodora.dodostream.shared.feature.library

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.dodora.dodostream.core.data.library.HISTORY_PAGE
import app.dodora.dodostream.core.data.library.JournalRepository
import app.dodora.dodostream.core.data.library.Undo
import app.dodora.dodostream.core.model.CalendarDay
import app.dodora.dodostream.core.model.PlayId
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.library.HistoryEntry
import app.dodora.dodostream.core.model.library.HistoryOverview
import app.dodora.dodostream.core.model.rules.timeline
import app.dodora.dodostream.shared.time.localMillis
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

/** History of [profile], read page by page as somebody goes back in time. */
@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
internal class HistoryViewModel(
    private val profile: ProfileId,
    private val journal: JournalRepository,
    private val nowMillis: () -> Long,
    io: CoroutineDispatcher,
) : ViewModel() {
    val search = TextFieldState()
    private val choice = MutableStateFlow(HistoryChoice())
    private val open = MutableStateFlow(emptySet<String>())
    private val moreWanted = Channel<Unit>(Channel.CONFLATED)

    /** How far somebody went back with a choice, to be there again after a look at another page. */
    private var reached: Pair<HistoryChoice, Int>? = null

    private class Loaded(
        val choice: HistoryChoice,
        val overview: HistoryOverview?,
        val entries: List<HistoryEntry>,
    )

    private val choices: Flow<HistoryChoice> =
        combine(
            choice,
            // An empty field answers at once, letters wait for the next one.
            snapshotFlow { search.text.toString().trim() }.debounce { if (it.isEmpty()) 0L else TYPING_MILLIS },
        ) { choice, name -> choice.copy(name = name) }.distinctUntilChanged()

    /** Null until the database has answered. */
    val state: StateFlow<HistoryState?> =
        combine(choices.flatMapLatest(::load), open) { loaded, open ->
            historyState(
                rows = historyRows(timeline(loaded.entries, ::localMillis), open),
                choice = loaded.choice,
                overview = loaded.overview,
                today = dayOf(nowMillis()),
                dayOf = ::dayOf,
            )
        }.distinctUntilChanged().flowOn(io).stateIn(viewModelScope, SharingStarted.WhileSubscribed(KEEP_MILLIS), null)

    /** The loaded part again after each change, and one page more whenever the end comes near. */
    private fun load(choice: HistoryChoice): Flow<Loaded> =
        flow {
            val filter = choice.toFilter(nowMillis())
            var overview: HistoryOverview? = null
            var entries = emptyList<HistoryEntry>()
            var isComplete = false
            val changes = journal.historyChanges(profile).conflate().map { Event.Changed(it) }
            merge(changes, moreWanted.receiveAsFlow().map { Event.MoreWanted }).collect { event ->
                when (event) {
                    is Event.Changed -> {
                        overview = event.overview
                        val size = maxOf(HISTORY_PAGE, reached?.takeIf { it.first == choice }?.second ?: 0)
                        entries = journal.history(profile, filter, size = size)
                        isComplete = entries.size < size
                    }

                    Event.MoreWanted -> {
                        if (isComplete || entries.isEmpty()) return@collect
                        val page = journal.history(profile, filter, before = entries.last().cursor)
                        entries = entries + page
                        isComplete = page.size < HISTORY_PAGE
                    }
                }
                reached = choice to entries.size
                emit(Loaded(choice, overview, entries))
            }
        }

    private sealed interface Event {
        data class Changed(
            val overview: HistoryOverview?,
        ) : Event

        data object MoreWanted : Event
    }

    private fun dayOf(at: Long) = CalendarDay.of(localMillis(at))

    fun loadMore() {
        moreWanted.trySend(Unit)
    }

    fun toggle(group: String) = open.update { if (group in it) it - group else it + group }

    fun choose(change: (HistoryChoice) -> HistoryChoice) = choice.update(change)

    fun clearFilter() {
        choice.value = HistoryChoice()
        search.clearText()
    }

    suspend fun remove(ids: List<PlayId>): Undo = journal.removePlays(ids)

    /** Removes the last [days], or everything without a number. */
    suspend fun clear(days: Int?): Undo = journal.removeHistory(profile, from = days?.let { nowMillis() - it * DAY_MILLIS } ?: 0)

    private companion object {
        const val KEEP_MILLIS = 5_000L
        const val TYPING_MILLIS = 150L
    }
}
