package app.dodora.dodostream.shared.feature.library

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.viewmodel.compose.viewModel
import app.dodora.dodostream.core.designsystem.component.DodoPageControls
import app.dodora.dodostream.core.designsystem.component.DodoScrollAwayPage
import app.dodora.dodostream.core.designsystem.component.DodoScrollAwayState
import app.dodora.dodostream.core.designsystem.component.DodoSegmentedControl
import app.dodora.dodostream.core.designsystem.focus.screenFocus
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.downloads_title
import app.dodora.dodostream.core.designsystem.resources.home_my_list
import app.dodora.dodostream.core.designsystem.resources.library_history
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.shared.feature.downloads.offersDownloads
import app.dodora.dodostream.shared.feature.downloads.rememberDownloadActions
import app.dodora.dodostream.shared.title.PlayTarget
import app.dodora.dodostream.shared.title.ShownTitle
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.currentKoinScope
import org.koin.core.parameter.parametersOf

/** Everything the app remembers for [profile]. It shows the database and asks no add-on. */
@Composable
internal fun LibraryScreen(
    profile: ProfileId,
    onOpen: (ShownTitle) -> Unit,
    onPlay: (PlayTarget) -> Unit,
    onDownload: (PlayTarget) -> Unit,
    onBrowse: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val koin = currentKoinScope()
    val myList = viewModel(key = "my-list-${profile.value}") { koin.get<MyListViewModel> { parametersOf(profile) } }
    val history = viewModel(key = "history-${profile.value}") { koin.get<HistoryViewModel> { parametersOf(profile) } }
    val downloads = viewModel(key = "downloads-${profile.value}") { koin.get<DownloadsViewModel> { parametersOf(profile) } }
    val downloadActions = rememberDownloadActions(onChooseStream = onDownload)
    val tabs = LibraryTab.entries.filter { it != LibraryTab.Downloads || offersDownloads() }
    var chosen by rememberSaveable { mutableStateOf(LibraryTab.MyList) }
    val tab = chosen.takeIf { it in tabs } ?: LibraryTab.MyList
    OpenOffline(downloads, isOffered = LibraryTab.Downloads in tabs, open = { chosen = LibraryTab.Downloads })
    val tabStates = rememberSaveableStateHolder()
    val scroll = remember { DodoScrollAwayState() }
    DodoScrollAwayPage(
        header = {
            val controls =
                when (tab) {
                    LibraryTab.MyList -> myListControls(myList)
                    LibraryTab.History -> historyControls(history)
                    LibraryTab.Downloads -> LibraryControls(search = null, filters = null)
                }
            DodoPageControls(
                // Outside of what changes with the tab, so that the pressed one keeps its focus.
                tabs = { Tabs(tabs, tab, onSelect = { chosen = it }) },
                contentPadding = contentPadding,
                search = controls.search,
                menu = controls.menu,
                filters = controls.filters,
            )
        },
        modifier = modifier.testTag("library"),
        state = scroll,
    ) { headerHeight ->
        val belowHeader = contentPadding.withTop(headerHeight)
        tabStates.SaveableStateProvider(tab) {
            when (tab) {
                LibraryTab.MyList -> {
                    MyListPage(myList, onOpen, onPlay, onBrowse, scroll, belowHeader)
                }

                LibraryTab.History -> {
                    HistoryPage(history, onOpen, onPlay, onBrowse, scroll, belowHeader)
                }

                LibraryTab.Downloads -> {
                    DownloadsPage(downloads, DownloadsPageActions(onOpen, onPlay, onBrowse, downloadActions), scroll, belowHeader)
                }
            }
        }
    }
}

/** Without a connection the library opens on what can be watched. Once, so another tab stays where somebody chose it. */
@Composable
private fun OpenOffline(
    viewModel: DownloadsViewModel,
    isOffered: Boolean,
    open: () -> Unit,
) {
    val currentOpen by rememberUpdatedState(open)
    var wasOpened by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(viewModel, isOffered) {
        if (viewModel.isOnline()) {
            wasOpened = false
        } else if (isOffered && !wasOpened && viewModel.isAllThereIs()) {
            wasOpened = true
            currentOpen()
        }
    }
}

/** What a tab adds to the controls at the top; null while there is nothing to use it on. */
internal class LibraryControls(
    val search: (@Composable (Modifier) -> Unit)?,
    val filters: (@Composable RowScope.() -> Unit)?,
    val menu: (@Composable () -> Unit)? = null,
)

/** Downloads only on windows that travel with somebody. */
private enum class LibraryTab(
    val label: StringResource,
) {
    MyList(Res.string.home_my_list),
    History(Res.string.library_history),
    Downloads(Res.string.downloads_title),
}

@Composable
private fun Tabs(
    tabs: List<LibraryTab>,
    selected: LibraryTab,
    onSelect: (LibraryTab) -> Unit,
) {
    DodoSegmentedControl(
        options = tabs.map { stringResource(it.label) },
        selectedIndex = tabs.indexOf(selected),
        onSelectedIndexChange = { onSelect(tabs[it]) },
        modifier = Modifier.screenFocus("library-tabs").testTag("library-tabs"),
    )
}

@Composable
private fun PaddingValues.withTop(top: Dp): PaddingValues {
    val direction = LocalLayoutDirection.current
    return PaddingValues(calculateStartPadding(direction), top, calculateEndPadding(direction), calculateBottomPadding())
}
