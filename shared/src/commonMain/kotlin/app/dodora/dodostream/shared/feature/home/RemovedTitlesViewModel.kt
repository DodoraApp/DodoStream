package app.dodora.dodostream.shared.feature.home

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.dodora.dodostream.core.data.library.JournalRepository
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.rules.ContinueRow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.runningFold
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** [isBack] when it is in Continue Watching again. */
@Immutable
internal data class RemovedTitle(
    val card: HomeResumeCard,
    val isBack: Boolean,
)

/** What [profile] took out of Continue Watching. */
internal class RemovedTitlesViewModel(
    profile: ProfileId,
    private val journal: JournalRepository,
) : ViewModel() {
    /**
     * Null until the database has answered. A title that is back keeps its place, so that no row moves under the focus and
     * a second press takes the first one back.
     */
    val titles: StateFlow<List<RemovedTitle>?> =
        journal
            .continueRow(profile)
            .runningFold(emptyList(), ::follow)
            .drop(1)
            .stateIn(viewModelScope, SharingStarted.Lazily, null)

    fun toggle(title: RemovedTitle) {
        val id = title.card.item.title.id
        viewModelScope.launch {
            if (title.isBack) {
                val _ = journal.hide(id)
            } else {
                journal.showAgain(id)
            }
        }
    }
}

/** The titles of the list so far as they are in [row] now, then those that were removed in the meantime. */
internal fun follow(
    before: List<RemovedTitle>,
    row: ContinueRow,
): List<RemovedTitle> {
    val hidden = row.hidden.map { RemovedTitle(it.toCard(), isBack = false) }
    val now = (hidden + row.shown.map { RemovedTitle(it.toCard(), isBack = true) }).associateBy { it.card.item.title.id }
    val kept = before.mapNotNull { now[it.card.item.title.id] }
    val known = kept.mapTo(mutableSetOf()) { it.card.item.title.id }
    return kept + hidden.filterNot { it.card.item.title.id in known }
}
