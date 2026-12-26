package app.dodora.dodostream.shared.feature.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.dodora.dodostream.core.data.library.Undo
import app.dodora.dodostream.core.designsystem.component.DodoButton
import app.dodora.dodostream.core.designsystem.component.DodoButtonVariant
import app.dodora.dodostream.core.designsystem.component.DodoIcon
import app.dodora.dodostream.core.designsystem.component.DodoIconButton
import app.dodora.dodostream.core.designsystem.component.DodoListItem
import app.dodora.dodostream.core.designsystem.component.DodoMessageState
import app.dodora.dodostream.core.designsystem.component.DodoPosterThumbnail
import app.dodora.dodostream.core.designsystem.component.DodoSearchPage
import app.dodora.dodostream.core.designsystem.component.DodoSectionHeader
import app.dodora.dodostream.core.designsystem.focus.rememberListFocus
import app.dodora.dodostream.core.designsystem.focus.screenFocus
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.search_all_forgotten
import app.dodora.dodostream.core.designsystem.resources.search_empty
import app.dodora.dodostream.core.designsystem.resources.search_for
import app.dodora.dodostream.core.designsystem.resources.search_forget
import app.dodora.dodostream.core.designsystem.resources.search_forget_all
import app.dodora.dodostream.core.designsystem.resources.search_forgotten
import app.dodora.dodostream.core.designsystem.resources.search_hint
import app.dodora.dodostream.core.designsystem.resources.search_recent
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.shared.message.AppMessage
import app.dodora.dodostream.shared.message.AppMessages
import app.dodora.dodostream.shared.title.ShownTitle
import app.dodora.dodostream.shared.title.kindText
import com.composables.icons.lucide.History
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Search
import com.composables.icons.lucide.X
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/** Searching, from the first letter to the title. As a tab it has no [onBack]. */
@Composable
internal fun SearchScreen(
    viewModel: SearchViewModel,
    onOpen: (ShownTitle) -> Unit,
    onInstallAddon: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val field = rememberTextFieldState(viewModel.start.orEmpty())
    LaunchedEffect(field, viewModel) { snapshotFlow { field.text.toString() }.collect(viewModel::onType) }
    val inMyList by viewModel.inMyList.collectAsStateWithLifecycle()
    val actions = rememberSearchActions(viewModel, field, onOpen, onInstallAddon)
    DodoSearchPage(
        state = field,
        placeholder = stringResource(Res.string.search_hint),
        onSearch = { actions.search(field.text.toString()) },
        contentPadding = contentPadding,
        modifier = modifier.testTag("search"),
        onBack = onBack,
    ) { padding ->
        when (val state = state) {
            SearchState.Opening -> {}

            is SearchState.Start -> {
                if (state.recent.isEmpty()) NothingTyped(padding) else RecentSearches(state.recent, actions, padding)
            }

            is SearchState.Typing -> {
                Suggestions(state, actions, padding)
            }

            is SearchState.Found -> {
                SearchResultRows(state.results, inMyList, actions, padding)
            }
        }
    }
}

internal class SearchActions(
    val open: (ShownTitle) -> Unit,
    val toggleMyList: (ShownTitle) -> Unit,
    val installAddon: () -> Unit,
    /** Asks the add-ons once more that did not answer. */
    val retry: () -> Unit,
    val search: (String) -> Unit,
    val forget: (String) -> Unit,
    val forgetAll: () -> Unit,
)

@Composable
private fun rememberSearchActions(
    viewModel: SearchViewModel,
    field: TextFieldState,
    onOpen: (ShownTitle) -> Unit,
    onInstallAddon: () -> Unit,
): SearchActions {
    val messages = koinInject<AppMessages>()
    val keyboard = LocalSoftwareKeyboardController.current
    return remember(viewModel, field, messages, keyboard, onOpen, onInstallAddon) {
        fun withUndo(
            forget: suspend () -> Undo,
            message: (undo: suspend () -> Unit) -> AppMessage,
        ) {
            viewModel.viewModelScope.launch { messages.show(message(forget()::undo)) }
        }
        SearchActions(
            open = onOpen,
            toggleMyList = viewModel::toggleMyList,
            installAddon = onInstallAddon,
            retry = viewModel::retry,
            search = { text ->
                keyboard?.hide()
                field.setTextAndPlaceCursorAtEnd(text)
                viewModel.search(text)
            },
            forget = { text -> withUndo({ viewModel.forget(text) }) { AppMessage(Res.string.search_forgotten, text, undo = it) } },
            forgetAll = { withUndo(viewModel::forgetAll) { AppMessage(Res.string.search_all_forgotten, undo = it) } },
        )
    }
}

@Composable
private fun NothingTyped(contentPadding: PaddingValues) {
    Box(Modifier.fillMaxSize().padding(contentPadding), contentAlignment = Alignment.Center) {
        DodoMessageState(icon = Lucide.Search, title = stringResource(Res.string.search_empty))
    }
}

@Composable
private fun RecentSearches(
    recent: List<String>,
    actions: SearchActions,
    contentPadding: PaddingValues,
) {
    val list = rememberLazyListState()
    val focus = rememberListFocus("search-recent", recent, list)
    LazyColumn(
        state = list,
        modifier = Modifier.fillMaxSize().testTag("search-recent"),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.s),
    ) {
        itemsIndexed(recent, key = { _, text -> text }, contentType = { _, _ -> "recent" }) { index, text ->
            // The title belongs to the first row, so that Up from there shows it again.
            if (index == 0) DodoSectionHeader(stringResource(Res.string.search_recent), Modifier.padding(bottom = DodoDimens.spacing.s))
            RecentRow(text, actions, focus.item(index), onForget = { actions.forget(text) })
        }
        item(key = "forget-all") {
            DodoButton(
                text = stringResource(Res.string.search_forget_all),
                onClick = actions.forgetAll,
                variant = DodoButtonVariant.Tertiary,
                modifier = Modifier.screenFocus("search-forget-all").testTag("search-forget-all"),
            )
        }
    }
}

@Composable
private fun RecentRow(
    text: String,
    actions: SearchActions,
    modifier: Modifier = Modifier,
    onForget: (() -> Unit)? = null,
) {
    DodoListItem(
        title = text,
        onClick = { actions.search(text) },
        leading = { DodoIcon(Lucide.History, contentDescription = null) },
        action =
            onForget?.let {
                {
                    DodoIconButton(
                        icon = Lucide.X,
                        contentDescription = stringResource(Res.string.search_forget, text),
                        onClick = it,
                        modifier = Modifier.testTag("search-forget-$text"),
                    )
                }
            },
        modifier = modifier.testTag("search-recent-$text"),
    )
}

@Composable
private fun Suggestions(
    state: SearchState.Typing,
    actions: SearchActions,
    contentPadding: PaddingValues,
) {
    val list = rememberLazyListState()
    val keys = remember(state) { listOf("search") + state.recent.map { "recent-$it" } + state.titles.map { it.key } }
    val focus = rememberListFocus("search-suggestions", keys, list)
    LazyColumn(
        state = list,
        modifier = Modifier.fillMaxSize().testTag("search-suggestions"),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.s),
    ) {
        // On a TV nobody finds the search key of the keyboard once it is closed.
        item(key = "search", contentType = "search") {
            DodoListItem(
                title = stringResource(Res.string.search_for, state.text),
                onClick = { actions.search(state.text) },
                leading = { DodoIcon(Lucide.Search, contentDescription = null) },
                modifier = focus.item(0).testTag("search-submit"),
            )
        }
        itemsIndexed(state.recent, key = { _, text -> "recent-$text" }, contentType = { _, _ -> "recent" }) { index, text ->
            RecentRow(text, actions, focus.item(1 + index))
        }
        itemsIndexed(state.titles, key = { _, title -> title.key }, contentType = { _, _ -> "title" }) { index, title ->
            DodoListItem(
                title = title.name,
                description = listOfNotNull(title.year, title.kindText()).joinToString(" · "),
                onClick = { actions.open(title) },
                leading = { DodoPosterThumbnail(title.posterUrl, title.name) },
                modifier = focus.item(1 + state.recent.size + index).testTag("search-title-${title.id}"),
            )
        }
    }
}
