package app.dodora.dodostream.shared.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import androidx.lifecycle.viewModelScope
import app.dodora.dodostream.core.designsystem.component.ContinueWatchingCard
import app.dodora.dodostream.core.designsystem.component.DodoButton
import app.dodora.dodostream.core.designsystem.component.DodoButtonVariant
import app.dodora.dodostream.core.designsystem.component.DodoHeroItem
import app.dodora.dodostream.core.designsystem.component.DodoLoadContent
import app.dodora.dodostream.core.designsystem.component.DodoLoadState
import app.dodora.dodostream.core.designsystem.component.DodoLoadingFade
import app.dodora.dodostream.core.designsystem.component.DodoMediaRail
import app.dodora.dodostream.core.designsystem.component.DodoMediaRailSkeleton
import app.dodora.dodostream.core.designsystem.component.DodoMenuAnchor
import app.dodora.dodostream.core.designsystem.component.DodoMenuItem
import app.dodora.dodostream.core.designsystem.component.DodoMessageState
import app.dodora.dodostream.core.designsystem.component.DodoNotice
import app.dodora.dodostream.core.designsystem.component.DodoStagePage
import app.dodora.dodostream.core.designsystem.component.DodoStageState
import app.dodora.dodostream.core.designsystem.component.MediaCard
import app.dodora.dodostream.core.designsystem.component.MediaCardSize
import app.dodora.dodostream.core.designsystem.component.rememberDodoStageState
import app.dodora.dodostream.core.designsystem.focus.screenFocus
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.addons_install
import app.dodora.dodostream.core.designsystem.resources.home_all_hidden
import app.dodora.dodostream.core.designsystem.resources.home_edit
import app.dodora.dodostream.core.designsystem.resources.home_empty
import app.dodora.dodostream.core.designsystem.resources.home_hidden
import app.dodora.dodostream.core.designsystem.resources.home_hide
import app.dodora.dodostream.core.designsystem.resources.home_new_episode
import app.dodora.dodostream.core.designsystem.resources.home_row
import app.dodora.dodostream.core.designsystem.resources.home_row_hidden
import app.dodora.dodostream.core.designsystem.resources.home_silent
import app.dodora.dodostream.core.designsystem.resources.title_details
import app.dodora.dodostream.core.designsystem.resources.title_my_list_add
import app.dodora.dodostream.core.designsystem.resources.title_my_list_remove
import app.dodora.dodostream.core.designsystem.resources.title_play
import app.dodora.dodostream.core.designsystem.resources.title_resume
import app.dodora.dodostream.core.designsystem.resources.title_resume_episode
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import app.dodora.dodostream.core.model.MetaDetail
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.TitleId
import app.dodora.dodostream.shared.feature.addons.AddonPlaces
import app.dodora.dodostream.shared.library.FillWhileShown
import app.dodora.dodostream.shared.message.AppMessage
import app.dodora.dodostream.shared.message.AppMessages
import app.dodora.dodostream.shared.navigation.RenameRowRoute
import app.dodora.dodostream.shared.title.PlayTarget
import app.dodora.dodostream.shared.title.ShownTitle
import app.dodora.dodostream.shared.title.animatedPicture
import app.dodora.dodostream.shared.title.cardSize
import app.dodora.dodostream.shared.title.episodeText
import app.dodora.dodostream.shared.title.filledWith
import app.dodora.dodostream.shared.title.picture
import app.dodora.dodostream.shared.title.timeLeft
import app.dodora.dodostream.shared.title.toStageTitle
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.EyeOff
import com.composables.icons.lucide.Info
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Plus
import com.composables.icons.lucide.SlidersHorizontal
import com.composables.icons.lucide.X
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/** Home of the active profile: the hero, Continue Watching, My List and the catalogs of its add-ons. */
@Composable
internal fun HomeScreen(
    viewModel: HomeViewModel,
    profile: ProfileId,
    onOpen: (ShownTitle) -> Unit,
    onPlay: (PlayTarget) -> Unit,
    onShowAll: (catalog: String, title: String) -> Unit,
    onInstallAddon: () -> Unit,
    onEdit: () -> Unit,
    onRenameRow: (RenameRowRoute) -> Unit,
    onRemovedTitles: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val inMyList by viewModel.inMyList.collectAsStateWithLifecycle()
    val hide = rememberHide(viewModel)
    val more by viewModel.moreDetails.collectAsStateWithLifecycle()
    val actions =
        remember(viewModel, onOpen, onPlay, hide) {
            val play: (ShownTitle) -> Unit = { title ->
                viewModel.viewModelScope.launch { viewModel.target(title)?.let(onPlay) ?: onOpen(title) }
            }
            HomeActions(onOpen, play, viewModel::toggleMyList, hide, viewModel::onStay, viewModel::onRowNear, viewModel::retry)
        }
    val rowActions = rememberRowActions(viewModel, onEdit, onRenameRow, onRemovedTitles)
    val load =
        when (val state = state) {
            HomeState.Loading -> DodoLoadState.Loading
            HomeState.NothingToShow, HomeState.AllHidden -> DodoLoadState.Empty
            HomeState.Failed -> DodoLoadState.Failed
            is HomeState.Ready -> DodoLoadState.Ready(state.content)
        }
    DodoLoadContent(
        state = load,
        onRetry = viewModel::retry,
        loading = { HomeSkeleton(contentPadding) },
        empty = {
            if (state == HomeState.AllHidden) {
                DodoMessageState(
                    icon = Lucide.EyeOff,
                    title = stringResource(Res.string.home_all_hidden),
                    action = { EditHomeButton(onEdit, Modifier.screenFocus("home-edit", initial = true)) },
                )
                return@DodoLoadContent
            }
            DodoMessageState(
                picture = { AddonPlaces(profile) },
                title = stringResource(Res.string.home_empty),
                action = {
                    DodoButton(
                        text = stringResource(Res.string.addons_install),
                        onClick = onInstallAddon,
                        icon = Lucide.Plus,
                        modifier = Modifier.screenFocus("home-install", initial = true).testTag("home-install"),
                    )
                },
            )
        },
        modifier = modifier.fillMaxSize(),
    ) { content -> HomeRows(content, more, inMyList, actions, rowActions, onShowAll, contentPadding) }
}

@Composable
private fun EditHomeButton(
    onEdit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    DodoButton(
        text = stringResource(Res.string.home_edit),
        onClick = onEdit,
        icon = Lucide.SlidersHorizontal,
        variant = DodoButtonVariant.Secondary,
        modifier = modifier.testTag("home-edit"),
    )
}

@Composable
private fun rememberRowActions(
    viewModel: HomeViewModel,
    onEdit: () -> Unit,
    onRename: (RenameRowRoute) -> Unit,
    onRemovedTitles: () -> Unit,
): HomeRowActions {
    val messages = koinInject<AppMessages>()
    return remember(viewModel, messages, onEdit, onRename, onRemovedTitles) {
        HomeRowActions(
            move = viewModel::moveRow,
            hide = { row, name ->
                viewModel.viewModelScope.launch {
                    val undo = viewModel.hideRow(row)
                    messages.show(AppMessage(Res.string.home_row_hidden, name, undo = undo::undo))
                }
            },
            rename = onRename,
            removedTitles = onRemovedTitles,
            edit = onEdit,
        )
    }
}

@Composable
private fun rememberHide(viewModel: HomeViewModel): (HomeResumeCard) -> Unit {
    val messages = koinInject<AppMessages>()
    val scope = viewModel.viewModelScope
    return remember(viewModel, messages) {
        { card ->
            scope.launch {
                val undo = viewModel.hide(card)
                messages.show(AppMessage(Res.string.home_hidden, card.title.name, undo = undo::undo))
            }
        }
    }
}

@Composable
private fun HomeRows(
    content: HomeContent,
    more: Map<String, MetaDetail>,
    inMyList: Set<String>,
    actions: HomeActions,
    rowActions: HomeRowActions,
    onShowAll: (catalog: String, title: String) -> Unit,
    contentPadding: PaddingValues,
) {
    val stage = rememberDodoStageState()
    val follow = remember(rowActions, stage) { rowActions.following(stage) }
    val touch = LocalInputModeManager.current.inputMode == InputMode.Touch
    val heroes = content.heroes.map { hero -> hero.toHeroItem(inMyList = hero.title.key in inMyList, actions = actions) }
    val known = remember(content) { content.allTitles().associateBy { it.key } }
    val resting = stage.restingOn?.let { known[it] }
    LaunchedEffect(resting) { resting?.let(actions.stay) }
    val complete = resting?.let { title -> more[title.key]?.let { title.filledWith(it).toStageTitle() } }
    // Not below a panel or while another page covers it.
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    DodoStagePage(
        heroes = heroes,
        contentPadding = contentPadding,
        modifier = Modifier.testTag("home"),
        state = stage,
        restingTitle = complete,
        turnsByItself = lifecycle.isAtLeast(Lifecycle.State.RESUMED),
    ) {
        content.sections.forEachIndexed { place, section ->
            val key = section.id.key
            row(key) {
                val originalName = section.originalName()
                val name = section.givenName ?: originalName
                val menu =
                    rowMenu(
                        row = section.id,
                        name = name,
                        originalName = originalName,
                        canMoveUp = place > 0,
                        canMoveDown = place < content.sections.lastIndex,
                        hasRemoved = section is HomeSection.Continue && section.hasRemoved,
                        actions = follow,
                    )
                val rail = RailContext(name, menu, touch, stage, inMyList, actions)
                when (section) {
                    is HomeSection.Continue -> ContinueRail(section.cards, rail)
                    is HomeSection.MyList -> MyListRail(key, section.cards, rail)
                    is HomeSection.Titles -> CatalogRail(section.row, rail, onShowAll = { onShowAll(key, name) })
                }
            }
        }
        if (content.silentAddons.isNotEmpty()) {
            row("silent") {
                DodoNotice(
                    text = stringResource(Res.string.home_silent, content.silentAddons.joinToString(", ")),
                    onRetry = actions.retry,
                    modifier = Modifier.padding(horizontal = DodoTheme.windowSizeClass.pageGutter).testTag("home-silent"),
                )
            }
        }
        row("edit") {
            EditHomeButton(
                rowActions.edit,
                Modifier
                    .padding(horizontal = DodoTheme.windowSizeClass.pageGutter)
                    .padding(top = DodoDimens.spacing.l)
                    .screenFocus("home-edit"),
            )
        }
    }
}

@Composable
private fun CatalogRail(
    row: HomeRow,
    rail: RailContext,
    onShowAll: () -> Unit,
) {
    LaunchedEffect(row.key) { rail.actions.comeNear(row.key) }
    DodoLoadingFade(
        isLoading = row.titles == null,
        placeholder = { DodoMediaRailSkeleton(Modifier.testTag("home-loading-${row.key}"), named = true, hasMenu = rail.touch) },
        waits = false,
    ) { TitleRail(row.key, row.titles.orEmpty(), row.isLandscape, rail, onShowAll.takeIf { row.hasMore }) }
}

/** The place of the first rows, below the room for the hero. */
@Composable
private fun HomeSkeleton(contentPadding: PaddingValues) {
    Column(Modifier.fillMaxSize().padding(contentPadding), verticalArrangement = Arrangement.Bottom) { DodoMediaRailSkeleton(named = true) }
}

/** Where a title is in several places, the hero and the library know most about it and come last. */
private fun HomeContent.allTitles(): List<ShownTitle> {
    val catalogs = sections.filterIsInstance<HomeSection.Titles>().flatMap { it.row.titles.orEmpty() }
    val myList = sections.filterIsInstance<HomeSection.MyList>().flatMap { row -> row.cards.map { it.title } }
    return catalogs + myList + continueWatching.map { it.title } + heroes.map { it.title }
}

/** What every row needs. */
private class RailContext(
    val name: String,
    private val menu: List<DodoMenuItem>,
    val touch: Boolean,
    val stage: DodoStageState,
    val myList: Set<String>,
    val actions: HomeActions,
) {
    /** The actions of the row beside its title. With a remote they are in the menu of each card instead. */
    val titleMenu get() = if (touch) menu else emptyList()

    @Composable
    fun cardMenu(items: List<DodoMenuItem>): List<DodoMenuItem> =
        if (touch) {
            items
        } else {
            items + DodoMenuItem(stringResource(Res.string.home_row), onClick = {}, icon = Lucide.SlidersHorizontal, submenu = menu)
        }
}

private class HomeActions(
    val open: (ShownTitle) -> Unit,
    /** Goes on with a title or starts it. */
    val play: (ShownTitle) -> Unit,
    val toggleMyList: (ShownTitle) -> Unit,
    val hide: (HomeResumeCard) -> Unit,
    val stay: (ShownTitle) -> Unit,
    val comeNear: (String) -> Unit,
    val retry: () -> Unit,
)

@Composable
private fun ContinueRail(
    cards: List<HomeResumeCard>,
    rail: RailContext,
) {
    val actions = rail.actions
    val hide = stringResource(Res.string.home_hide)
    DodoMediaRail(
        title = rail.name,
        items = cards,
        key = { it.title.key },
        cardSize = MediaCardSize.Landscape,
        focusId = "home-continue",
        menu = rail.titleMenu,
    ) { card ->
        FillWhileShown(card.item.title.id)
        val stageTitle = card.title.toStageTitle()
        val items =
            titleActions(card.title, inMyList = card.title.key in rail.myList, actions = actions) +
                DodoMenuItem(label = hide, onClick = { actions.hide(card) }, icon = Lucide.X)
        DodoMenuAnchor(items = rail.cardMenu(items)) { openMenu ->
            ContinueWatchingCard(
                imageUrl = card.imageUrl,
                title = card.title.name,
                subtitle = card.episode?.let { episodeText(it.season, it.number, it.name) } ?: card.minutesLeft?.let { timeLeft(it) },
                progress = card.progress,
                badge = if (card.isNew) stringResource(Res.string.home_new_episode) else null,
                onClick = { actions.play(card.title) },
                onLongClick = openMenu,
                onFocusChanged = { rail.stage.onCardFocusChange(stageTitle, it) },
                modifier = Modifier.testTag("home-continue-${card.title.id}"),
            )
        }
    }
}

@Composable
private fun MyListRail(
    key: String,
    cards: List<HomeListCard>,
    rail: RailContext,
) {
    val ids = remember(cards) { cards.associate { it.title.key to it.id } }
    TitleRail(key, cards.map { it.title }, isLandscape = false, rail, idOf = { ids[it.key] })
}

/** [idOf] names the title in the library if the row comes from there. */
@Composable
private fun TitleRail(
    key: String,
    titles: List<ShownTitle>,
    isLandscape: Boolean,
    rail: RailContext,
    onShowAll: (() -> Unit)? = null,
    idOf: (ShownTitle) -> TitleId? = { null },
) {
    val actions = rail.actions
    val rowSize = if (isLandscape) MediaCardSize.Landscape else MediaCardSize.Poster
    DodoMediaRail(
        title = rail.name,
        items = titles,
        key = { it.key },
        cardSize = rowSize,
        modifier = Modifier.testTag("home-$key"),
        focusId = "home-$key",
        onShowAll = onShowAll,
        menu = rail.titleMenu,
    ) { title ->
        val size = title.cardSize(rowSize)
        idOf(title)?.let { FillWhileShown(it) }
        val stageTitle = title.toStageTitle()
        val items = titleActions(title, inMyList = title.key in rail.myList, actions = actions)
        DodoMenuAnchor(items = rail.cardMenu(items)) { openMenu ->
            MediaCard(
                imageUrl = title.picture(size),
                animatedUrl = title.animatedPicture,
                title = title.name,
                size = size,
                onClick = { actions.open(title) },
                onLongClick = openMenu,
                onFocusChanged = { rail.stage.onCardFocusChange(stageTitle, it) },
                modifier = Modifier.testTag("home-$key-${title.id}"),
            )
        }
    }
}

@Composable
private fun HomeHero.toHeroItem(
    inMyList: Boolean,
    actions: HomeActions,
) = DodoHeroItem(
    title = title.toStageTitle(),
    actionLabel =
        when {
            resume != null -> stringResource(Res.string.title_resume_episode, resume.season, resume.number)
            isStarted -> stringResource(Res.string.title_resume)
            else -> stringResource(Res.string.title_play)
        },
    onAction = { actions.play(title) },
    details = detailsAction(title, actions),
    actions = titleActions(title, inMyList, actions),
    source = source.text(),
    badge = if (hasNewEpisode) stringResource(Res.string.home_new_episode) else null,
    note = minutesLeft?.let { timeLeft(it) },
)

@Composable
private fun titleActions(
    title: ShownTitle,
    inMyList: Boolean,
    actions: HomeActions,
): List<DodoMenuItem> {
    val myList =
        DodoMenuItem(
            label = stringResource(if (inMyList) Res.string.title_my_list_remove else Res.string.title_my_list_add),
            onClick = { actions.toggleMyList(title) },
            icon = if (inMyList) Lucide.Check else Lucide.Plus,
        )
    return listOfNotNull(myList.takeIf { !title.isCollection }, detailsAction(title, actions))
}

@Composable
private fun detailsAction(
    title: ShownTitle,
    actions: HomeActions,
) = DodoMenuItem(label = stringResource(Res.string.title_details), onClick = { actions.open(title) }, icon = Lucide.Info)
