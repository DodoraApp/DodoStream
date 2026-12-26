package app.dodora.dodostream.shared.feature.library

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.dodora.dodostream.core.data.library.Undo
import app.dodora.dodostream.core.designsystem.component.DodoDialog
import app.dodora.dodostream.core.designsystem.component.DodoDialogAction
import app.dodora.dodostream.core.designsystem.component.DodoFilterChip
import app.dodora.dodostream.core.designsystem.component.DodoLoadContent
import app.dodora.dodostream.core.designsystem.component.DodoLoadState
import app.dodora.dodostream.core.designsystem.component.DodoMediaListItem
import app.dodora.dodostream.core.designsystem.component.DodoMenuAnchor
import app.dodora.dodostream.core.designsystem.component.DodoMenuItem
import app.dodora.dodostream.core.designsystem.component.DodoMessageState
import app.dodora.dodostream.core.designsystem.component.DodoOverflowMenu
import app.dodora.dodostream.core.designsystem.component.DodoScrollAwayState
import app.dodora.dodostream.core.designsystem.component.DodoSearchField
import app.dodora.dodostream.core.designsystem.component.DodoText
import app.dodora.dodostream.core.designsystem.component.DodoTimeline
import app.dodora.dodostream.core.designsystem.focus.screenFocus
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.common_cancel
import app.dodora.dodostream.core.designsystem.resources.common_more_options
import app.dodora.dodostream.core.designsystem.resources.library_clear_all
import app.dodora.dodostream.core.designsystem.resources.library_clear_all_text
import app.dodora.dodostream.core.designsystem.resources.library_clear_all_title
import app.dodora.dodostream.core.designsystem.resources.library_clear_day
import app.dodora.dodostream.core.designsystem.resources.library_clear_week
import app.dodora.dodostream.core.designsystem.resources.library_cleared_all
import app.dodora.dodostream.core.designsystem.resources.library_cleared_day
import app.dodora.dodostream.core.designsystem.resources.library_cleared_week
import app.dodora.dodostream.core.designsystem.resources.library_episodes
import app.dodora.dodostream.core.designsystem.resources.library_history_empty
import app.dodora.dodostream.core.designsystem.resources.library_period
import app.dodora.dodostream.core.designsystem.resources.library_period_any
import app.dodora.dodostream.core.designsystem.resources.library_period_month
import app.dodora.dodostream.core.designsystem.resources.library_period_week
import app.dodora.dodostream.core.designsystem.resources.library_remove
import app.dodora.dodostream.core.designsystem.resources.library_removed
import app.dodora.dodostream.core.designsystem.resources.library_search_history
import app.dodora.dodostream.core.designsystem.resources.library_today
import app.dodora.dodostream.core.designsystem.resources.library_watch_again
import app.dodora.dodostream.core.designsystem.resources.library_yesterday
import app.dodora.dodostream.core.designsystem.resources.title_details
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import app.dodora.dodostream.core.model.CalendarDay
import app.dodora.dodostream.core.model.PlayId
import app.dodora.dodostream.shared.library.FillWhileShown
import app.dodora.dodostream.shared.message.AppMessage
import app.dodora.dodostream.shared.message.AppMessages
import app.dodora.dodostream.shared.time.rememberTimeFormat
import app.dodora.dodostream.shared.title.PlayTarget
import app.dodora.dodostream.shared.title.ShownTitle
import app.dodora.dodostream.shared.title.dayText
import app.dodora.dodostream.shared.title.episodeText
import com.composables.icons.lucide.History
import com.composables.icons.lucide.Info
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.RotateCcw
import com.composables.icons.lucide.Trash2
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

private class HistoryActions(
    val open: (ShownTitle) -> Unit,
    val play: (PlayTarget) -> Unit,
    val toggle: (HistoryRow.Group) -> Unit,
    val remove: (ShownTitle, List<PlayId>) -> Unit,
)

@Composable
private fun rememberActions(
    viewModel: HistoryViewModel,
    onOpen: (ShownTitle) -> Unit,
    onPlay: (PlayTarget) -> Unit,
): HistoryActions {
    val messages = koinInject<AppMessages>()
    return remember(viewModel, messages, onOpen, onPlay) {
        HistoryActions(
            open = onOpen,
            play = onPlay,
            toggle = { viewModel.toggle(it.key) },
            remove = { title, ids ->
                viewModel.viewModelScope.launch {
                    val undo = viewModel.remove(ids)
                    messages.show(AppMessage(Res.string.library_removed, title.name, undo = undo::undo))
                }
            },
        )
    }
}

/** Search and filters of History. An empty one needs none of them. */
@Composable
internal fun historyControls(viewModel: HistoryViewModel): LibraryControls {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val shown = state?.takeIf { !it.isEmpty }
    return LibraryControls(
        search =
            shown?.let {
                { modifier ->
                    DodoSearchField(
                        state = viewModel.search,
                        placeholder = stringResource(Res.string.library_search_history),
                        onSearch = {},
                        modifier = modifier.screenFocus("history-search").testTag("history-search"),
                    )
                }
            },
        menu = shown?.let { { ClearMenu(viewModel.viewModelScope, onClear = viewModel::clear) } },
        filters = shown?.takeIf { it.kinds.isNotEmpty() || it.periods.size > 1 }?.let { { Filters(it, onChoose = viewModel::choose) } },
    )
}

/** The last day and week come back with undo; everything is asked for first. */
@Composable
private fun ClearMenu(
    scope: CoroutineScope,
    onClear: suspend (days: Int?) -> Undo,
) {
    val messages = koinInject<AppMessages>()
    var isAsking by rememberSaveable { mutableStateOf(false) }

    fun clear(
        days: Int,
        message: StringResource,
    ) {
        scope.launch {
            val undo = onClear(days)
            messages.show(AppMessage(message, undo = undo::undo))
        }
    }
    DodoOverflowMenu(
        items =
            listOf(
                DodoMenuItem(stringResource(Res.string.library_clear_day), { clear(1, Res.string.library_cleared_day) }),
                DodoMenuItem(stringResource(Res.string.library_clear_week), { clear(LAST_WEEK, Res.string.library_cleared_week) }),
                DodoMenuItem(stringResource(Res.string.library_clear_all), { isAsking = true }, destructive = true),
            ),
        contentDescription = stringResource(Res.string.common_more_options),
        modifier = Modifier.screenFocus("history-menu").testTag("history-menu"),
    )
    if (isAsking) {
        DodoDialog(
            title = stringResource(Res.string.library_clear_all_title),
            onDismissRequest = { isAsking = false },
            confirm =
                DodoDialogAction(stringResource(Res.string.library_clear_all)) {
                    isAsking = false
                    scope.launch {
                        val _ = onClear(null)
                        messages.show(AppMessage(Res.string.library_cleared_all))
                    }
                },
            dismiss = DodoDialogAction(stringResource(Res.string.common_cancel)) { isAsking = false },
            destructive = true,
        ) {
            DodoText(stringResource(Res.string.library_clear_all_text))
        }
    }
}

@Composable
private fun Filters(
    state: HistoryState,
    onChoose: ((HistoryChoice) -> HistoryChoice) -> Unit,
) {
    KindChips(state.kinds, state.choice.kind, "history") { kind -> onChoose { it.copy(kind = kind) } }
    if (state.periods.size > 1) {
        DodoFilterChip(
            name = stringResource(Res.string.library_period),
            options = state.periods.map { it.label() },
            selectedIndex = state.periods.indexOf(state.choice.period),
            onSelectedIndexChange = { index -> onChoose { it.copy(period = state.periods[index]) } },
            modifier = Modifier.screenFocus("history-period").testTag("history-period"),
        )
    }
}

@Composable
private fun HistoryPeriod.label(): String =
    when (this) {
        HistoryPeriod.AnyTime -> stringResource(Res.string.library_period_any)
        is HistoryPeriod.Days -> stringResource(if (count == LAST_WEEK) Res.string.library_period_week else Res.string.library_period_month)
        is HistoryPeriod.Year -> number.toString()
    }

@Composable
internal fun HistoryPage(
    viewModel: HistoryViewModel,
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
                shown.rows.isEmpty() -> DodoLoadState.Empty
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
                        icon = Lucide.History,
                        title = stringResource(Res.string.library_history_empty),
                        action = { BrowseButton(onBrowse) },
                    )
                }
            }
        },
        modifier = Modifier.fillMaxSize(),
    ) { ready ->
        key(ready.choice) {
            val list = rememberLazyListState()
            scroll.Follow(list)
            DodoTimeline(
                items = ready.rows,
                key = { it.key },
                isHeading = { it is HistoryRow.Day },
                focusId = "history",
                state = list,
                contentPadding = contentPadding,
                initialFocus = true,
                onEndNear = viewModel::loadMore,
                modifier = Modifier.testTag("history"),
            ) { row -> Row(row, ready.today, actions) }
        }
    }
}

@Composable
private fun Row(
    row: HistoryRow,
    today: CalendarDay,
    actions: HistoryActions,
) {
    when (row) {
        is HistoryRow.Day -> DayHeading(row.day, today)
        is HistoryRow.Single -> EntryRow(row, actions)
        is HistoryRow.Group -> GroupRow(row, actions)
    }
}

@Composable
private fun DayHeading(
    day: CalendarDay,
    today: CalendarDay,
) {
    val text =
        when ((today.startMillis - day.startMillis) / DAY_MILLIS) {
            0L -> stringResource(Res.string.library_today)
            1L -> stringResource(Res.string.library_yesterday)
            else -> dayText(day, today.year)
        }
    DodoText(
        text = text,
        style = DodoTheme.typography.subtitle,
        modifier = Modifier.padding(top = DodoDimens.spacing.m, bottom = DodoDimens.spacing.xs),
    )
}

@Composable
private fun EntryRow(
    row: HistoryRow.Single,
    actions: HistoryActions,
) {
    FillWhileShown(row.entry.title.id)
    val time = rememberTimeFormat()
    val episode = row.entry.episode?.let { episodeText(it.season, it.number, it.name) }
    val menu =
        listOf(
            DodoMenuItem(stringResource(Res.string.library_watch_again), { actions.play(row.target()) }, icon = Lucide.RotateCcw),
            DodoMenuItem(stringResource(Res.string.title_details), { actions.open(row.title) }, icon = Lucide.Info),
            removeItem { actions.remove(row.title, listOf(row.entry.id)) },
        )
    DodoMenuAnchor(items = menu, modifier = if (row.isInGroup) Modifier.padding(start = DodoDimens.spacing.l) else Modifier) { openMenu ->
        DodoMediaListItem(
            imageUrl = row.imageUrl,
            title = if (row.isInGroup && episode != null) episode else row.title.name,
            meta = if (row.isInGroup) null else episode ?: row.title.year,
            time = time(row.entry.playedAt),
            onClick = { actions.open(row.title) },
            onLongClick = openMenu,
            action = { DodoOverflowMenu(menu, stringResource(Res.string.common_more_options)) },
            modifier = Modifier.testTag("history-${row.key}"),
        )
    }
}

@Composable
private fun GroupRow(
    row: HistoryRow.Group,
    actions: HistoryActions,
) {
    FillWhileShown(row.entries.first().title.id)
    val time = rememberTimeFormat()
    val menu =
        listOf(
            DodoMenuItem(stringResource(Res.string.title_details), { actions.open(row.title) }, icon = Lucide.Info),
            removeItem { actions.remove(row.title, row.ids) },
        )
    DodoMenuAnchor(items = menu) { openMenu ->
        DodoMediaListItem(
            imageUrl = row.imageUrl,
            title = row.title.name,
            meta = pluralStringResource(Res.plurals.library_episodes, row.entries.size, row.entries.size),
            time = time(row.entries.first().playedAt),
            isOpen = row.isOpen,
            onClick = { actions.toggle(row) },
            onLongClick = openMenu,
            action = { DodoOverflowMenu(menu, stringResource(Res.string.common_more_options)) },
            modifier = Modifier.testTag("history-${row.key}"),
        )
    }
}

@Composable
private fun removeItem(onRemove: () -> Unit) = DodoMenuItem(stringResource(Res.string.library_remove), onRemove, icon = Lucide.Trash2)
