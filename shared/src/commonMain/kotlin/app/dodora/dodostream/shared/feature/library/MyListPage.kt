package app.dodora.dodostream.shared.feature.library

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.DpSize
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.dodora.dodostream.core.designsystem.component.DodoChip
import app.dodora.dodostream.core.designsystem.component.DodoFilterChip
import app.dodora.dodostream.core.designsystem.component.DodoGridCard
import app.dodora.dodostream.core.designsystem.component.DodoLoadContent
import app.dodora.dodostream.core.designsystem.component.DodoLoadState
import app.dodora.dodostream.core.designsystem.component.DodoMediaGrid
import app.dodora.dodostream.core.designsystem.component.DodoMenuAnchor
import app.dodora.dodostream.core.designsystem.component.DodoMenuItem
import app.dodora.dodostream.core.designsystem.component.DodoMessageState
import app.dodora.dodostream.core.designsystem.component.DodoNotice
import app.dodora.dodostream.core.designsystem.component.DodoScrollAwayState
import app.dodora.dodostream.core.designsystem.component.DodoSearchField
import app.dodora.dodostream.core.designsystem.focus.screenFocus
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.common_watched
import app.dodora.dodostream.core.designsystem.resources.details_mark_watched
import app.dodora.dodostream.core.designsystem.resources.details_marked_watched
import app.dodora.dodostream.core.designsystem.resources.library_clear_up
import app.dodora.dodostream.core.designsystem.resources.library_cleared_up
import app.dodora.dodostream.core.designsystem.resources.library_episode
import app.dodora.dodostream.core.designsystem.resources.library_list_empty
import app.dodora.dodostream.core.designsystem.resources.library_new
import app.dodora.dodostream.core.designsystem.resources.library_next
import app.dodora.dodostream.core.designsystem.resources.library_removed_from_list
import app.dodora.dodostream.core.designsystem.resources.library_search_list
import app.dodora.dodostream.core.designsystem.resources.library_sort
import app.dodora.dodostream.core.designsystem.resources.library_sort_added
import app.dodora.dodostream.core.designsystem.resources.library_sort_automatic
import app.dodora.dodostream.core.designsystem.resources.library_sort_title
import app.dodora.dodostream.core.designsystem.resources.library_sort_year
import app.dodora.dodostream.core.designsystem.resources.library_started
import app.dodora.dodostream.core.designsystem.resources.library_unwatched
import app.dodora.dodostream.core.designsystem.resources.library_up_to_date
import app.dodora.dodostream.core.designsystem.resources.library_watched_titles
import app.dodora.dodostream.core.designsystem.resources.title_details
import app.dodora.dodostream.core.designsystem.resources.title_my_list_remove
import app.dodora.dodostream.core.designsystem.resources.title_play
import app.dodora.dodostream.core.designsystem.resources.title_resume
import app.dodora.dodostream.core.model.rules.ListFilter
import app.dodora.dodostream.core.model.rules.ListOrder
import app.dodora.dodostream.core.model.rules.ListProgress
import app.dodora.dodostream.shared.library.FillWhileShown
import app.dodora.dodostream.shared.message.AppMessage
import app.dodora.dodostream.shared.message.AppMessages
import app.dodora.dodostream.shared.title.PlayTarget
import app.dodora.dodostream.shared.title.ShownTitle
import app.dodora.dodostream.shared.title.gridArtwork
import app.dodora.dodostream.shared.title.gridShape
import app.dodora.dodostream.shared.title.minutesLeft
import app.dodora.dodostream.shared.title.progress
import app.dodora.dodostream.shared.title.timeLeft
import com.composables.icons.lucide.CircleCheck
import com.composables.icons.lucide.Eye
import com.composables.icons.lucide.Info
import com.composables.icons.lucide.ListPlus
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Play
import com.composables.icons.lucide.Trash2
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

private class MyListActions(
    val open: (ShownTitle) -> Unit,
    val play: (MyListCard) -> Unit,
    val remove: (MyListCard) -> Unit,
    val markWatched: (MyListCard) -> Unit,
    val clearUp: () -> Unit,
)

@Composable
private fun rememberActions(
    viewModel: MyListViewModel,
    onOpen: (ShownTitle) -> Unit,
    onPlay: (PlayTarget) -> Unit,
): MyListActions {
    val messages = koinInject<AppMessages>()
    return remember(viewModel, messages, onOpen, onPlay) {
        val scope = viewModel.viewModelScope
        MyListActions(
            open = onOpen,
            play = { onPlay(viewModel.target(it)) },
            remove = { card ->
                scope.launch {
                    val undo = viewModel.remove(card)
                    messages.show(AppMessage(Res.string.library_removed_from_list, card.title.name, undo = undo::undo))
                }
            },
            markWatched = { card ->
                scope.launch {
                    val undo = viewModel.markWatched(card)
                    messages.show(AppMessage(Res.string.details_marked_watched, card.title.name, undo = undo::undo))
                }
            },
            clearUp = {
                scope.launch {
                    val cleared = viewModel.clearUp()
                    messages.show(AppMessage(Res.plurals.library_cleared_up, cleared.count, undo = cleared.undo::undo))
                }
            },
        )
    }
}

/** Search, filters and the order of My List. An empty list needs none of them. */
@Composable
internal fun myListControls(viewModel: MyListViewModel): LibraryControls {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val shown = state?.takeIf { !it.isEmpty }
    return LibraryControls(
        search =
            shown?.let {
                { modifier ->
                    DodoSearchField(
                        state = viewModel.search,
                        placeholder = stringResource(Res.string.library_search_list),
                        onSearch = {},
                        modifier = modifier.screenFocus("my-list-search").testTag("my-list-search"),
                    )
                }
            },
        filters = shown?.let { { Filters(it, onFilter = viewModel::filter, onSort = viewModel::sort) } },
    )
}

@Composable
private fun Filters(
    state: MyListState,
    onFilter: ((ListFilter) -> ListFilter) -> Unit,
    onSort: (ListOrder) -> Unit,
) {
    KindChips(state.kinds, state.filter.kind, "my-list") { kind -> onFilter { it.copy(kind = kind) } }
    state.progresses.forEach { progress ->
        val isChosen = state.filter.progress == progress
        val id = "my-list-filter-${progress.name.lowercase()}"
        DodoChip(
            text = stringResource(if (progress == ListProgress.Unwatched) Res.string.library_unwatched else Res.string.library_started),
            selected = isChosen,
            onClick = { onFilter { it.copy(progress = if (isChosen) null else progress) } },
            modifier = Modifier.screenFocus(id).testTag(id),
        )
    }
    DodoFilterChip(
        name = stringResource(Res.string.library_sort),
        options = ListOrder.entries.map { stringResource(it.label) },
        selectedIndex = state.order.ordinal,
        onSelectedIndexChange = { onSort(ListOrder.entries[it]) },
        modifier = Modifier.screenFocus("my-list-sort").testTag("my-list-sort"),
    )
}

private val ListOrder.label: StringResource
    get() =
        when (this) {
            ListOrder.Automatic -> Res.string.library_sort_automatic
            ListOrder.RecentlyAdded -> Res.string.library_sort_added
            ListOrder.Title -> Res.string.library_sort_title
            ListOrder.Year -> Res.string.library_sort_year
        }

@Composable
internal fun MyListPage(
    viewModel: MyListViewModel,
    onOpen: (ShownTitle) -> Unit,
    onPlay: (PlayTarget) -> Unit,
    onBrowse: () -> Unit,
    scroll: DodoScrollAwayState,
    contentPadding: PaddingValues,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val actions = rememberActions(viewModel, onOpen, onPlay)
    val shown = state
    DodoLoadContent(
        state =
            when {
                shown == null -> DodoLoadState.Loading
                shown.cards.isEmpty() -> DodoLoadState.Empty
                else -> DodoLoadState.Ready(shown)
            },
        onRetry = {},
        // The database answers before a skeleton would show.
        loading = {},
        empty = {
            Box(Modifier.padding(contentPadding)) {
                if (shown?.isEmpty == false) {
                    NothingMatches(viewModel::clearFilter)
                } else {
                    DodoMessageState(
                        icon = Lucide.ListPlus,
                        title = stringResource(Res.string.library_list_empty),
                        action = { BrowseButton(onBrowse) },
                    )
                }
            }
        },
        modifier = Modifier.fillMaxSize(),
    ) { ready ->
        key(ready.view) {
            val grid = rememberLazyGridState()
            scroll.Follow(grid)
            DodoMediaGrid(
                items = ready.cards,
                key = { it.key },
                cardSize = remember(ready.cards) { ready.cards.map { it.title }.gridShape() },
                focusId = "my-list",
                state = grid,
                contentPadding = contentPadding,
                initialFocus = true,
                header = if (ready.watchedTitles > 0) ({ ClearUpLine(ready.watchedTitles, actions.clearUp) }) else null,
                modifier = Modifier.testTag("my-list"),
            ) { card, artwork -> TitleCard(card, artwork, actions) }
        }
    }
}

@Composable
private fun ClearUpLine(
    count: Int,
    onClear: () -> Unit,
) {
    DodoNotice(
        text = pluralStringResource(Res.plurals.library_watched_titles, count, count),
        icon = Lucide.CircleCheck,
        actionLabel = stringResource(Res.string.library_clear_up),
        onRetry = onClear,
        modifier = Modifier.testTag("my-list-clear-up"),
    )
}

@Composable
private fun TitleCard(
    card: MyListCard,
    artwork: DpSize,
    actions: MyListActions,
) {
    val listed = card.listed
    FillWhileShown(listed.id)
    DodoMenuAnchor(items = menu(card, actions)) { openMenu ->
        DodoGridCard(
            imageUrl = card.title.posterUrl,
            title = card.title.name,
            artwork = card.title.gridArtwork(artwork),
            subtitle = card.stateText() ?: card.title.year,
            badge = if (listed.hasNewEpisode) stringResource(Res.string.library_new) else null,
            progress = listed.next?.position?.progress,
            watched = listed.isFinished,
            onClick = { actions.open(card.title) },
            onLongClick = openMenu,
            modifier = Modifier.testTag("my-list-${card.title.id}"),
        )
    }
}

/** How far somebody is with the title. Null when they have not begun. */
@Composable
private fun MyListCard.stateText(): String? {
    val next = listed.next
    val season = next?.episode?.season
    val number = next?.episode?.number
    return when {
        listed.isFinished -> stringResource(Res.string.common_watched)
        listed.isCaughtUp -> stringResource(Res.string.library_up_to_date)
        next == null -> null
        season == null || number == null -> next.position?.minutesLeft?.let { timeLeft(it) } ?: next.episode?.name
        next.position != null || next.isNewEpisode -> stringResource(Res.string.library_episode, season, number)
        else -> stringResource(Res.string.library_next, season, number)
    }
}

@Composable
private fun menu(
    card: MyListCard,
    actions: MyListActions,
): List<DodoMenuItem> =
    buildList {
        if (card.canPlay) {
            val label = if (card.listed.next?.position != null) Res.string.title_resume else Res.string.title_play
            add(DodoMenuItem(stringResource(label), { actions.play(card) }, icon = Lucide.Play))
        }
        add(DodoMenuItem(stringResource(Res.string.title_details), { actions.open(card.title) }, icon = Lucide.Info))
        if (card.canMark) {
            add(DodoMenuItem(stringResource(Res.string.details_mark_watched), { actions.markWatched(card) }, icon = Lucide.Eye))
        }
        add(DodoMenuItem(stringResource(Res.string.title_my_list_remove), { actions.remove(card) }, icon = Lucide.Trash2))
    }
