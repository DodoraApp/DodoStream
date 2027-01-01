package app.dodora.dodostream.shared.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import app.dodora.dodostream.core.designsystem.component.DodoIcon
import app.dodora.dodostream.core.designsystem.component.DodoListItem
import app.dodora.dodostream.core.designsystem.component.DodoMenuAnchor
import app.dodora.dodostream.core.designsystem.component.DodoMenuItem
import app.dodora.dodostream.core.designsystem.component.DodoReorderHandle
import app.dodora.dodostream.core.designsystem.component.DodoReorderItem
import app.dodora.dodostream.core.designsystem.component.DodoReorderState
import app.dodora.dodostream.core.designsystem.component.DodoSwitchRow
import app.dodora.dodostream.core.designsystem.component.DodoTopBar
import app.dodora.dodostream.core.designsystem.component.dodoReorderable
import app.dodora.dodostream.core.designsystem.component.rememberDodoReorderState
import app.dodora.dodostream.core.designsystem.focus.ProvideFocusScrollMargin
import app.dodora.dodostream.core.designsystem.focus.rememberListFocus
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.addons_move
import app.dodora.dodostream.core.designsystem.resources.home_continue_watching
import app.dodora.dodostream.core.designsystem.resources.home_highlights
import app.dodora.dodostream.core.designsystem.resources.home_highlights_about
import app.dodora.dodostream.core.designsystem.resources.home_launcher_add
import app.dodora.dodostream.core.designsystem.resources.home_launcher_on
import app.dodora.dodostream.core.designsystem.resources.home_launcher_remove
import app.dodora.dodostream.core.designsystem.resources.home_my_list
import app.dodora.dodostream.core.designsystem.resources.home_removed_count
import app.dodora.dodostream.core.designsystem.resources.home_removed_titles
import app.dodora.dodostream.core.designsystem.resources.home_reset
import app.dodora.dodostream.core.designsystem.resources.home_row_empty
import app.dodora.dodostream.core.designsystem.resources.home_row_hide
import app.dodora.dodostream.core.designsystem.resources.home_row_off
import app.dodora.dodostream.core.designsystem.resources.home_row_rename
import app.dodora.dodostream.core.designsystem.resources.home_row_repeated
import app.dodora.dodostream.core.designsystem.resources.home_row_show
import app.dodora.dodostream.core.designsystem.resources.home_was_reset
import app.dodora.dodostream.core.designsystem.resources.navigation_home
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import app.dodora.dodostream.core.model.library.titleKindOf
import app.dodora.dodostream.core.model.rules.HomeRowKeys
import app.dodora.dodostream.shared.message.AppMessage
import app.dodora.dodostream.shared.message.AppMessages
import app.dodora.dodostream.shared.navigation.RenameRowRoute
import app.dodora.dodostream.shared.title.pluralText
import com.composables.icons.lucide.ArrowUpDown
import com.composables.icons.lucide.Eye
import com.composables.icons.lucide.EyeOff
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.MonitorOff
import com.composables.icons.lucide.Pencil
import com.composables.icons.lucide.RotateCcw
import com.composables.icons.lucide.Tv
import com.composables.icons.lucide.Undo2
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/**
 * All rows of Home in their order, also those that are hidden. A press on one opens what can be done with it. It is the
 * page "Home" of the settings, and Home itself leads to it as well.
 */
@Composable
internal fun EditHomePage(
    viewModel: EditHomeViewModel,
    onRename: (RenameRowRoute) -> Unit,
    onRemovedTitles: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val current by viewModel.state.collectAsStateWithLifecycle()
    val state = current ?: return
    val messages = koinInject<AppMessages>()
    val touch = LocalInputModeManager.current.inputMode == InputMode.Touch
    val list = rememberLazyListState()
    val keys = remember(state.rows) { state.rows.map { it.id.key } }
    // The way back to the automatic order, and the highlights.
    val before = if (state.isAdjusted) 2 else 1
    LaunchedEffect(before) { if (list.firstVisibleItemIndex < before) list.animateScrollToItem(0) }
    val reorder = rememberDodoReorderState(list, keys, firstIndex = before, onDrop = viewModel::move)
    val shown = reorder.sorted(state.rows) { it.id.key }
    val allKeys =
        remember(keys, state.isAdjusted) { listOfNotNull(RESET.takeIf { state.isAdjusted }, HomeRowKeys.HERO) + keys }
    val focus = rememberListFocus("home-rows", allKeys, list)
    val reset = {
        viewModel.viewModelScope.launch {
            val undo = viewModel.reset()
            messages.show(AppMessage(Res.string.home_was_reset, undo = undo::undo))
        }
        Unit
    }
    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = reorder.carried != null,
        onBackCompleted = reorder::cancel,
    )
    ProvideFocusScrollMargin {
        Column(
            modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = DodoTheme.windowSizeClass.pageGutter)
                .padding(top = DodoDimens.spacing.s)
                .testTag("edit-home"),
        ) {
            DodoTopBar(title = stringResource(Res.string.navigation_home), onBack = onBack)
            LazyColumn(
                state = list,
                modifier = Modifier.weight(1f).dodoReorderable(reorder),
                contentPadding = PaddingValues(vertical = DodoDimens.spacing.m),
                verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.s),
            ) {
                if (state.isAdjusted) {
                    item(key = RESET) {
                        DodoListItem(
                            title = stringResource(Res.string.home_reset),
                            onClick = { if (reorder.carried == null) reset() else reorder.drop() },
                            leading = { DodoIcon(Lucide.RotateCcw, contentDescription = null) },
                            modifier = Modifier.animateItem().then(focus.item(0)).testTag("edit-reset"),
                        )
                    }
                }
                item(key = HomeRowKeys.HERO) {
                    DodoSwitchRow(
                        title = stringResource(Res.string.home_highlights),
                        description = stringResource(Res.string.home_highlights_about),
                        checked = state.hasHero,
                        onCheckedChange = viewModel::showHero,
                        modifier = focus.item(before - 1).testTag("edit-row-${HomeRowKeys.HERO}"),
                    )
                }
                itemsIndexed(shown, key = { _, row -> row.id.key }) { index, row ->
                    val key = row.id.key
                    DodoReorderItem(reorder, key) {
                        DodoMenuAnchor(
                            items = row.menu(viewModel, reorder.takeIf { !touch && shown.size > 1 }, onRename, onRemovedTitles),
                        ) { openMenu ->
                            RowItem(
                                row = row,
                                reorder = reorder,
                                touch = touch,
                                onClick = { if (reorder.carried == null) openMenu() else reorder.drop() },
                                modifier = focus.item(before + keys.indexOf(key), initial = index == 0).testTag("edit-row-$key"),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EditedRow.menu(
    viewModel: EditHomeViewModel,
    reorder: DodoReorderState?,
    onRename: (RenameRowRoute) -> Unit,
    onRemovedTitles: () -> Unit,
): List<DodoMenuItem> {
    val originalName = originalName()
    val name = givenName ?: originalName
    val move =
        reorder?.let {
            DodoMenuItem(stringResource(Res.string.addons_move), onClick = { it.carry(id.key) }, icon = Lucide.ArrowUpDown)
        }
    val visibility =
        if (isOn) {
            DodoMenuItem(stringResource(Res.string.home_row_hide), onClick = { viewModel.hide(this) }, icon = Lucide.EyeOff)
        } else {
            DodoMenuItem(stringResource(Res.string.home_row_show), onClick = { viewModel.show(this) }, icon = Lucide.Eye)
        }
    val rename =
        DodoMenuItem(
            stringResource(Res.string.home_row_rename),
            onClick = { onRename(RenameRowRoute(id.key, id.addon?.value, name, originalName)) },
            icon = Lucide.Pencil,
        )
    val removed =
        DodoMenuItem(stringResource(Res.string.home_removed_titles), onClick = onRemovedTitles, icon = Lucide.Undo2)
            .takeIf { removedTitles > 0 }
    val launcher =
        isOnLauncher?.let { isOn ->
            DodoMenuItem(
                stringResource(if (isOn) Res.string.home_launcher_remove else Res.string.home_launcher_add),
                onClick = { viewModel.showOnLauncher(this, !isOn) },
                icon = if (isOn) Lucide.MonitorOff else Lucide.Tv,
            )
        }
    return listOfNotNull(move, visibility, rename, launcher, removed)
}

@Composable
private fun RowItem(
    row: EditedRow,
    reorder: DodoReorderState,
    touch: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val key = row.id.key
    DodoListItem(
        title = row.givenName ?: row.originalName(),
        description = row.about(),
        onClick = onClick,
        leading = {
            DodoIcon(
                if (row.isOn) Lucide.Eye else Lucide.EyeOff,
                contentDescription = null,
                tint = if (row.isOn) DodoTheme.colors.onSurface else DodoTheme.colors.onSurfaceVariant,
            )
        },
        trailing = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                when {
                    touch -> DodoReorderHandle(reorder, key, Modifier.testTag("edit-handle-$key"))
                    reorder.carried == key -> DodoIcon(Lucide.ArrowUpDown, contentDescription = null)
                }
            }
        },
        modifier = modifier,
    )
}

@Composable
private fun EditedRow.originalName(): String =
    when (id.key) {
        HomeRowKeys.CONTINUE -> stringResource(Res.string.home_continue_watching)
        HomeRowKeys.MY_LIST -> stringResource(Res.string.home_my_list)
        else -> catalog?.name?.trim().orEmpty()
    }

/** Why the row is not on Home, what it was called, and where it comes from. */
@Composable
private fun EditedRow.about(): String? {
    val state =
        when (presence) {
            EditedRow.Presence.Shown -> null
            EditedRow.Presence.Hidden -> stringResource(Res.string.home_row_off)
            EditedRow.Presence.Repeated -> stringResource(Res.string.home_row_repeated)
            EditedRow.Presence.Empty -> stringResource(Res.string.home_row_empty)
        }
    val removed = if (removedTitles > 0) stringResource(Res.string.home_removed_count, removedTitles) else null
    val parts =
        listOf(
            state,
            if (isOnLauncher == true) stringResource(Res.string.home_launcher_on) else null,
            removed,
            originalName().takeIf { givenName != null },
            catalog?.let { titleKindOf(it.type).pluralText() },
            catalog?.addonName,
        )
    return parts.filterNotNull().joinToString(" · ").ifEmpty { null }
}

private const val RESET = "reset"
