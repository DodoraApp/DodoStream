package app.dodora.dodostream.shared

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import app.dodora.dodostream.core.data.addons.AddonLinks
import app.dodora.dodostream.core.data.addons.AddonStore
import app.dodora.dodostream.core.data.addons.InstalledAddon
import app.dodora.dodostream.core.data.db.UserStore
import app.dodora.dodostream.core.data.legacy.LegacyTakeover
import app.dodora.dodostream.core.data.legacy.Takeover
import app.dodora.dodostream.core.data.platform.AppChannel
import app.dodora.dodostream.core.data.platform.Connectivity
import app.dodora.dodostream.core.data.platform.PlatformEnvironment
import app.dodora.dodostream.core.data.profile.ProfileStore
import app.dodora.dodostream.core.data.start.StartSettingsRepository
import app.dodora.dodostream.core.data.sync.Connections
import app.dodora.dodostream.core.data.update.SeenNews
import app.dodora.dodostream.core.designsystem.component.LocalAnimatedPictures
import app.dodora.dodostream.core.designsystem.focus.DodoScreenFocus
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.addons_installed
import app.dodora.dodostream.core.designsystem.resources.addons_removed
import app.dodora.dodostream.core.designsystem.resources.message_data_damaged
import app.dodora.dodostream.core.designsystem.resources.message_settings_reset
import app.dodora.dodostream.core.designsystem.theme.DodoMotion
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import app.dodora.dodostream.core.designsystem.theme.DodoThemePresets
import app.dodora.dodostream.core.model.AppLink
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.isCollectionType
import app.dodora.dodostream.core.model.profile.Avatar
import app.dodora.dodostream.core.model.profile.Profile
import app.dodora.dodostream.core.model.sync.TrackingService
import app.dodora.dodostream.shared.feature.about.AboutPage
import app.dodora.dodostream.shared.feature.about.LicensesPage
import app.dodora.dodostream.shared.feature.about.NewsPage
import app.dodora.dodostream.shared.feature.about.ReportProblemPage
import app.dodora.dodostream.shared.feature.about.UpdateDialog
import app.dodora.dodostream.shared.feature.addons.AddonLinkPanel
import app.dodora.dodostream.shared.feature.addons.AddonsPage
import app.dodora.dodostream.shared.feature.addons.rememberAddonConfiguration
import app.dodora.dodostream.shared.feature.catalog.CatalogPage
import app.dodora.dodostream.shared.feature.catalog.CatalogSource
import app.dodora.dodostream.shared.feature.catalog.CatalogViewModel
import app.dodora.dodostream.shared.feature.collection.CollectionPage
import app.dodora.dodostream.shared.feature.collection.CollectionViewModel
import app.dodora.dodostream.shared.feature.connections.ConnectionPage
import app.dodora.dodostream.shared.feature.connections.ConnectionsPage
import app.dodora.dodostream.shared.feature.connections.SyncProblemEffect
import app.dodora.dodostream.shared.feature.details.DetailsScreen
import app.dodora.dodostream.shared.feature.details.DetailsViewModel
import app.dodora.dodostream.shared.feature.devgallery.GalleryPanel
import app.dodora.dodostream.shared.feature.devgallery.GalleryPushedScreen
import app.dodora.dodostream.shared.feature.downloads.DownloadDialogs
import app.dodora.dodostream.shared.feature.downloads.rememberDownloadStart
import app.dodora.dodostream.shared.feature.home.EditHomePage
import app.dodora.dodostream.shared.feature.home.EditHomeViewModel
import app.dodora.dodostream.shared.feature.home.HomeScreen
import app.dodora.dodostream.shared.feature.home.HomeViewModel
import app.dodora.dodostream.shared.feature.home.RemovedTitlesPanel
import app.dodora.dodostream.shared.feature.home.RemovedTitlesViewModel
import app.dodora.dodostream.shared.feature.home.RenameRowPanel
import app.dodora.dodostream.shared.feature.library.LibraryScreen
import app.dodora.dodostream.shared.feature.player.ChosenStream
import app.dodora.dodostream.shared.feature.player.EpisodesPanel
import app.dodora.dodostream.shared.feature.player.EpisodesViewModel
import app.dodora.dodostream.shared.feature.player.Playback
import app.dodora.dodostream.shared.feature.player.PlayerScreen
import app.dodora.dodostream.shared.feature.player.PlayerTracksPanel
import app.dodora.dodostream.shared.feature.player.PlayerViewModel
import app.dodora.dodostream.shared.feature.profiles.DeleteProfileDialog
import app.dodora.dodostream.shared.feature.profiles.EditProfilePage
import app.dodora.dodostream.shared.feature.profiles.EnterPinPanel
import app.dodora.dodostream.shared.feature.profiles.NewProfileAddonsPage
import app.dodora.dodostream.shared.feature.profiles.NewProfilePage
import app.dodora.dodostream.shared.feature.profiles.ProfileButton
import app.dodora.dodostream.shared.feature.profiles.ProfilePage
import app.dodora.dodostream.shared.feature.profiles.ProfilePicker
import app.dodora.dodostream.shared.feature.profiles.ProfileSwitcher
import app.dodora.dodostream.shared.feature.profiles.chooseTheme
import app.dodora.dodostream.shared.feature.profiles.delete
import app.dodora.dodostream.shared.feature.remote.RemotePage
import app.dodora.dodostream.shared.feature.remote.RunRemote
import app.dodora.dodostream.shared.feature.remote.offersPhoneSetup
import app.dodora.dodostream.shared.feature.search.SearchScreen
import app.dodora.dodostream.shared.feature.search.SearchViewModel
import app.dodora.dodostream.shared.feature.settings.DevicePlaybackPage
import app.dodora.dodostream.shared.feature.settings.DownloadsSettingsPage
import app.dodora.dodostream.shared.feature.settings.OnlineServicesPage
import app.dodora.dodostream.shared.feature.settings.PlaybackPage
import app.dodora.dodostream.shared.feature.settings.SubtitlesPage
import app.dodora.dodostream.shared.feature.setup.SetupFlow
import app.dodora.dodostream.shared.feature.streams.StreamsPanel
import app.dodora.dodostream.shared.feature.streams.StreamsViewModel
import app.dodora.dodostream.shared.feature.tabs.TabsScaffold
import app.dodora.dodostream.shared.feature.takeover.TakeoverFailedPage
import app.dodora.dodostream.shared.feature.takeover.TakeoverPage
import app.dodora.dodostream.shared.language.ProvideAppLanguage
import app.dodora.dodostream.shared.launcher.LauncherLinks
import app.dodora.dodostream.shared.launcher.LauncherRows
import app.dodora.dodostream.shared.library.LibraryUpkeep
import app.dodora.dodostream.shared.message.AppMessage
import app.dodora.dodostream.shared.message.AppMessageHost
import app.dodora.dodostream.shared.message.AppMessages
import app.dodora.dodostream.shared.message.OfflineMessageEffect
import app.dodora.dodostream.shared.navigation.AboutRoute
import app.dodora.dodostream.shared.navigation.AddonsRoute
import app.dodora.dodostream.shared.navigation.AppTab
import app.dodora.dodostream.shared.navigation.CatalogRoute
import app.dodora.dodostream.shared.navigation.CollectionRoute
import app.dodora.dodostream.shared.navigation.ConnectionRoute
import app.dodora.dodostream.shared.navigation.ConnectionsRoute
import app.dodora.dodostream.shared.navigation.DetailsRoute
import app.dodora.dodostream.shared.navigation.DevicePlaybackRoute
import app.dodora.dodostream.shared.navigation.DownloadRoute
import app.dodora.dodostream.shared.navigation.DownloadSettingsRoute
import app.dodora.dodostream.shared.navigation.EditHomeRoute
import app.dodora.dodostream.shared.navigation.EditProfileRoute
import app.dodora.dodostream.shared.navigation.EpisodesRoute
import app.dodora.dodostream.shared.navigation.GalleryPanelRoute
import app.dodora.dodostream.shared.navigation.GalleryPushedRoute
import app.dodora.dodostream.shared.navigation.LicensesRoute
import app.dodora.dodostream.shared.navigation.NewProfileAddonsRoute
import app.dodora.dodostream.shared.navigation.NewProfileRoute
import app.dodora.dodostream.shared.navigation.NewsRoute
import app.dodora.dodostream.shared.navigation.OnlineServicesRoute
import app.dodora.dodostream.shared.navigation.PanelSceneStrategy
import app.dodora.dodostream.shared.navigation.PlaybackSettingsRoute
import app.dodora.dodostream.shared.navigation.PlayerRoute
import app.dodora.dodostream.shared.navigation.ProfileSettingsRoute
import app.dodora.dodostream.shared.navigation.ProfilesRoute
import app.dodora.dodostream.shared.navigation.RemoteRoute
import app.dodora.dodostream.shared.navigation.RemovedTitlesRoute
import app.dodora.dodostream.shared.navigation.RenameRowRoute
import app.dodora.dodostream.shared.navigation.ReportProblemRoute
import app.dodora.dodostream.shared.navigation.SearchRoute
import app.dodora.dodostream.shared.navigation.StreamsRoute
import app.dodora.dodostream.shared.navigation.SubtitleSettingsRoute
import app.dodora.dodostream.shared.navigation.TabsBackAction
import app.dodora.dodostream.shared.navigation.TabsRoute
import app.dodora.dodostream.shared.navigation.TracksRoute
import app.dodora.dodostream.shared.navigation.panel
import app.dodora.dodostream.shared.navigation.rememberAppNavigator
import app.dodora.dodostream.shared.navigation.tabsBackAction
import app.dodora.dodostream.shared.title.PlayTarget
import app.dodora.dodostream.shared.title.ShownTitle
import kotlinx.coroutines.launch
import org.koin.compose.currentKoinScope
import org.koin.compose.koinInject
import org.koin.core.parameter.parametersOf

/**
 * Root of the app on every platform: the themed canvas and the Navigation 3 host. Screen transitions slide on
 * compact and medium windows and fade on wide ones. Back closes the top layer, then the top page; on the tabs
 * [tabsBackAction] decides.
 */
@Composable
fun App(modifier: Modifier = Modifier) {
    val environment = koinInject<PlatformEnvironment>()
    val messages = koinInject<AppMessages>()
    val startSettings = koinInject<StartSettingsRepository>()
    val profileStore = koinInject<ProfileStore>()
    val profiles by profileStore.profiles.collectAsStateWithLifecycle()
    // Who was watching when Android ended the app in the background; coming back does not ask again.
    var resume by rememberSaveable { mutableStateOf<Long?>(null) }
    val legacyTakeover = koinInject<LegacyTakeover>()
    val takeover by legacyTakeover.state.collectAsStateWithLifecycle()
    LaunchedEffect(legacyTakeover) { legacyTakeover.check() }
    LaunchedEffect(profileStore, takeover) { if (takeover == Takeover.Over) profileStore.load(resume?.let(::ProfileId)) }
    LaunchedEffect(profiles) { profiles?.let { resume = it.active?.id?.value } }
    if (takeover == Takeover.Failed || takeover is Takeover.Taken) {
        TakeoverNotice(takeover, onContinue = legacyTakeover::confirm, modifier = modifier)
        return
    }
    // The platform holds the first frame until settings and profiles are read, so this gap is never seen.
    val people = profiles ?: return
    val active = people.active
    val presetId = DodoThemePresets.byId(people.face?.theme.orEmpty()).id
    val scope = rememberCoroutineScope()
    LaunchedEffect(startSettings, messages) {
        if (startSettings.takeResetNotice()) messages.show(AppMessage(Res.string.message_settings_reset, isError = true))
    }
    val userStore = koinInject<UserStore>()
    LaunchedEffect(userStore, messages) {
        if (userStore.startedAnew()) messages.show(AppMessage(Res.string.message_data_damaged, isError = true))
    }
    val seenNews = koinInject<SeenNews>()
    LibraryUpkeep(active?.id)
    // The profile whose PIN is asked for.
    var asking by rememberSaveable { mutableStateOf<Long?>(null) }
    // The profile to delete because nobody remembers its PIN.
    var deleting by rememberSaveable { mutableStateOf<Long?>(null) }
    val choose: (Profile) -> Unit = { profile ->
        scope.launch { if (!profileStore.choose(profile.id)) asking = profile.id.value }
    }
    val addonStore = koinInject<AddonStore>()
    val addonLinks = koinInject<AddonLinks>()
    val waitingLink by addonLinks.waiting.collectAsStateWithLifecycle()
    val remove: (InstalledAddon) -> Unit = { addon ->
        scope.launch {
            addonStore.remove(addon.id)?.let { removed ->
                messages.show(AppMessage(Res.string.addons_removed, addon.manifest.name, undo = { addonStore.restore(removed) }))
            }
        }
    }
    val configure = rememberAddonConfiguration(scope)
    val playback = koinInject<Playback>()
    SyncProblemEffect(koinInject<Connections>(), messages)
    OfflineMessageEffect(koinInject<Connectivity>(), messages)
    // Everybody starts at Home, with pages of their own.
    val navigator = key(active?.id) { rememberAppNavigator() }
    val openTitle: (ShownTitle) -> Unit = { navigator.open(pageOf(it)) }
    val play: (PlayTarget) -> Unit = { target ->
        scope.launch {
            val isKnown = playback.knowsWhatToPlay(target)
            navigator.open(if (isKnown) PlayerRoute(target) else StreamsRoute(target))
        }
    }
    val startDownload = rememberDownloadStart()
    val launcherRows = koinInject<LauncherRows>()
    val launcherLinks = koinInject<LauncherLinks>()
    val launcherLink by launcherLinks.waiting.collectAsStateWithLifecycle()
    LaunchedEffect(launcherLink, people.all.map { it.id }, navigator) {
        val link = launcherLink ?: return@LaunchedEffect
        val profile = people.all.firstOrNull { it.id.value == link.profile }
        when (profile?.id) {
            null -> {
                launcherLinks.close()
            }

            active?.id -> {
                val target = launcherRows.target(link)
                navigator.closeAll()
                if (target != null) play(target) else openTitle(link.title)
                launcherLinks.close()
            }

            else -> {
                choose(profile)
            }
        }
    }
    val panelStrategies = remember { listOf(PanelSceneStrategy<NavKey>()) }
    val inputModeManager = LocalInputModeManager.current

    AppLook(people.face, presetId) {
        val colors = DodoTheme.colors
        val windowSizeClass = DodoTheme.windowSizeClass
        RunRemote(isPageOpen = RemoteRoute in navigator.backStack || (people.all.isEmpty() && offersPhoneSetup()))
        val slideOffsetPx = with(LocalDensity.current) { DodoMotion.slideDistance.roundToPx() }
        val tabsBackAction =
            tabsBackAction(
                touch = inputModeManager.inputMode == InputMode.Touch,
                navigationFocused = navigator.navigationFocused,
                tab = navigator.tab,
            )
        // NavDisplay handles Back above the root entry. On the root, a disabled handler lets the system leave the app.
        NavigationBackHandler(
            state = rememberNavigationEventState(NavigationEventInfo.None),
            isBackEnabled = active != null && navigator.backStack.size == 1 && tabsBackAction != TabsBackAction.LeaveApp,
            onBackCompleted = {
                if (tabsBackAction == TabsBackAction.SelectHome) {
                    navigator.selectTab(AppTab.Home)
                } else {
                    try {
                        navigator.navigationFocusRequester.requestFocus()
                    } catch (_: IllegalStateException) {
                        // The rail is not composed yet (for example during a transition).
                    }
                }
            },
        )
        AppMessageHost(
            messages = messages,
            overTabBar = active != null && navigator.backStack.last() == TabsRoute && windowSizeClass.usesTabBar,
            modifier = modifier.fillMaxSize().background(colors.background),
        ) {
            people.all.firstOrNull { it.id.value == asking }?.let { profile ->
                EnterPinPanel(
                    profile = profile,
                    check = { profileStore.enter(profile.id, it) },
                    onRight = {},
                    onClose = {
                        asking = null
                        // Without the PIN the card from the home screen of the TV stays closed.
                        if (profileStore.profiles.value?.active?.id != profile.id) launcherLinks.close()
                    },
                    onDelete = if (people.mayDeleteWithoutPin(profile)) ({ deleting = profile.id.value }) else null,
                )
            }
            people.all.firstOrNull { it.id.value == deleting }?.let { profile ->
                DeleteProfileDialog(
                    profile = profile,
                    isLast = false,
                    onDelete = {
                        deleting = null
                        scope.launch { profileStore.delete(profile, messages) }
                    },
                    onClose = { deleting = null },
                )
            }
            if (people.all.isEmpty()) {
                // Who starts with this version has nothing to catch up on.
                LaunchedEffect(seenNews) { seenNews.markSeen() }
                SetupFlow()
                return@AppMessageHost
            }
            if (active == null) {
                ProfilePicker(people, onChoose = choose)
                return@AppMessageHost
            }
            // Nothing one person opened or scrolled to is there for the next.
            key(active.id) {
                val top = navigator.backStack.last()
                val link = waitingLink
                if (top == TabsRoute || top is DetailsRoute) {
                    DownloadDialogs(active.id, onChooseStream = { navigator.open(DownloadRoute(it, emptyList())) })
                }
                // Never over a film or a page somebody just opened.
                if (link is AppLink.Install) {
                    key(link) {
                        AddonLinkPanel(
                            link = link.address,
                            onInstall = {
                                val _ = addonStore.install(active.id, it)
                                messages.show(AppMessage(Res.string.addons_installed, it.manifest.name))
                            },
                            onClose = addonLinks::close,
                        )
                    }
                } else if (link == null && top == TabsRoute) {
                    UpdateDialog(
                        onOpenSettings = {
                            navigator.selectTab(AppTab.Settings)
                            navigator.open(AboutRoute)
                        },
                    )
                }
                // A page never takes the place of the player; it waits until that is closed.
                if (link != null && link !is AppLink.Install && navigator.backStack.none { it is PlayerRoute }) {
                    LaunchedEffect(link) {
                        routeOf(link)?.let(navigator::open)
                        addonLinks.close()
                    }
                }
                NavDisplay(
                    backStack = navigator.backStack,
                    modifier = Modifier.fillMaxSize(),
                    onBack = navigator::back,
                    entryDecorators =
                        listOf(
                            rememberSaveableStateHolderNavEntryDecorator(),
                            rememberViewModelStoreNavEntryDecorator(),
                        ),
                    sceneStrategies = panelStrategies,
                    transitionSpec = { DodoMotion.pushTransition(windowSizeClass.usesSlideTransitions, slideOffsetPx) },
                    popTransitionSpec = { DodoMotion.popTransition(windowSizeClass.usesSlideTransitions, slideOffsetPx) },
                    predictivePopTransitionSpec = { DodoMotion.popTransition(windowSizeClass.usesSlideTransitions, slideOffsetPx) },
                    entryProvider =
                        entryProvider {
                            entry<TabsRoute> {
                                val koin = currentKoinScope()
                                val home =
                                    viewModel(key = "home-${active.id.value}") { koin.get<HomeViewModel> { parametersOf(active.id) } }
                                TabsScaffold(
                                    navigator = navigator,
                                    showGallery = environment.channel == AppChannel.Dev,
                                    presetId = presetId,
                                    onPresetChange = { id -> scope.launch { profileStore.chooseTheme(active, id) } },
                                    avatar = { ProfileButton(active, onClick = { navigator.open(ProfilesRoute) }) },
                                    home = { contentPadding ->
                                        HomeScreen(
                                            viewModel = home,
                                            profile = active.id,
                                            onOpen = { openTitle(it) },
                                            onPlay = play,
                                            onShowAll = { key, title -> navigator.open(CatalogRoute(title, CatalogSource.Installed(key))) },
                                            onInstallAddon = { navigator.open(AddonsRoute) },
                                            onEdit = { navigator.open(EditHomeRoute) },
                                            onRenameRow = navigator::open,
                                            onRemovedTitles = { navigator.open(RemovedTitlesRoute) },
                                            contentPadding = contentPadding,
                                        )
                                    },
                                    search = { contentPadding ->
                                        SearchScreen(
                                            viewModel =
                                                viewModel(key = "search-${active.id.value}") {
                                                    koin.get<SearchViewModel> { parametersOf(active.id, null) }
                                                },
                                            onOpen = { openTitle(it) },
                                            onInstallAddon = { navigator.open(AddonsRoute) },
                                            contentPadding = contentPadding,
                                        )
                                    },
                                    library = { contentPadding ->
                                        LibraryScreen(
                                            profile = active.id,
                                            onOpen = { openTitle(it) },
                                            onPlay = play,
                                            onDownload = { navigator.open(DownloadRoute(it, emptyList())) },
                                            onBrowse = { navigator.selectTab(AppTab.Home) },
                                            contentPadding = contentPadding,
                                        )
                                    },
                                )
                            }
                            entry<DetailsRoute> { route ->
                                val koin = currentKoinScope()
                                val details =
                                    viewModel { koin.get<DetailsViewModel> { parametersOf(active.id, route.title, route.videoId) } }
                                DodoScreenFocus {
                                    DetailsScreen(
                                        viewModel = details,
                                        onPlay = play,
                                        onChooseStream = { navigator.open(StreamsRoute(it)) },
                                        onDownload = { target, others -> navigator.open(DownloadRoute(target, others.map { it.value })) },
                                        onSearch = { navigator.open(SearchRoute(it)) },
                                        onOpen = { openTitle(it) },
                                        onCollection = { title ->
                                            if (title.key == route.title.key) navigator.back()
                                            openTitle(title)
                                        },
                                        onBack = navigator::back,
                                    )
                                }
                            }
                            entry<CollectionRoute> { route ->
                                val koin = currentKoinScope()
                                val collection =
                                    viewModel {
                                        koin.get<CollectionViewModel> { parametersOf(active.id, route.title) }
                                    }
                                DodoScreenFocus {
                                    CollectionPage(
                                        viewModel = collection,
                                        profile = active.id,
                                        onOpen = { openTitle(it) },
                                        onShowAll = navigator::open,
                                        onBack = navigator::back,
                                    )
                                }
                            }
                            entry<SearchRoute> { route ->
                                val koin = currentKoinScope()
                                DodoScreenFocus {
                                    SearchScreen(
                                        viewModel = viewModel { koin.get<SearchViewModel> { parametersOf(active.id, route.text) } },
                                        onOpen = { openTitle(it) },
                                        onInstallAddon = { navigator.open(AddonsRoute) },
                                        contentPadding =
                                            WindowInsets.safeDrawing
                                                .add(WindowInsets(left = windowSizeClass.pageGutter, right = windowSizeClass.pageGutter))
                                                .asPaddingValues(),
                                        onBack = navigator::back,
                                    )
                                }
                            }
                            entry<CatalogRoute> { route ->
                                val koin = currentKoinScope()
                                val catalog =
                                    viewModel {
                                        koin.get<CatalogViewModel> {
                                            parametersOf(active.id, route.source)
                                        }
                                    }
                                DodoScreenFocus {
                                    CatalogPage(
                                        viewModel = catalog,
                                        title = route.title,
                                        onOpen = { openTitle(it) },
                                        onBack = navigator::back,
                                    )
                                }
                            }
                            entry<EditHomeRoute> {
                                val koin = currentKoinScope()
                                val edit = viewModel { koin.get<EditHomeViewModel> { parametersOf(active.id) } }
                                DodoScreenFocus {
                                    EditHomePage(
                                        viewModel = edit,
                                        onRename = navigator::open,
                                        onRemovedTitles = { navigator.open(RemovedTitlesRoute) },
                                        onBack = navigator::back,
                                    )
                                }
                            }
                            panel<RenameRowRoute> { route ->
                                DodoScreenFocus { RenameRowPanel(route, active.id, onClose = navigator::back) }
                            }
                            panel<RemovedTitlesRoute> {
                                val koin = currentKoinScope()
                                val removed = viewModel { koin.get<RemovedTitlesViewModel> { parametersOf(active.id) } }
                                DodoScreenFocus { RemovedTitlesPanel(removed) }
                            }
                            panel<StreamsRoute> { route ->
                                val koin = currentKoinScope()
                                val streams = viewModel { koin.get<StreamsViewModel> { parametersOf(active.id, route.target) } }
                                DodoScreenFocus {
                                    StreamsPanel(
                                        viewModel = streams,
                                        onChoose = { navigator.play(PlayerRoute(route.target, ChosenStream(it.key))) },
                                        onOpenAddons = { navigator.open(AddonsRoute) },
                                    )
                                }
                            }
                            panel<DownloadRoute> { route ->
                                val koin = currentKoinScope()
                                val streams = viewModel { koin.get<StreamsViewModel> { parametersOf(active.id, route.target) } }
                                DodoScreenFocus {
                                    StreamsPanel(
                                        viewModel = streams,
                                        onChoose = {
                                            navigator.back()
                                            scope.launch { startDownload(route, it.option) }
                                        },
                                        onOpenAddons = { navigator.open(AddonsRoute) },
                                        isForDownload = true,
                                    )
                                }
                            }
                            entry<PlayerRoute> { route ->
                                val koin = currentKoinScope()
                                val player =
                                    viewModel { koin.get<PlayerViewModel> { parametersOf(active.id, route.target, route.chosen) } }
                                DodoScreenFocus {
                                    PlayerScreen(
                                        viewModel = player,
                                        isCovered = navigator.backStack.lastOrNull() !is PlayerRoute,
                                        onChooseStream = { navigator.open(StreamsRoute(it)) },
                                        onChooseTracks = { navigator.open(TracksRoute(it)) },
                                        onChooseEpisode = { navigator.open(EpisodesRoute) },
                                        onListOpen = { navigator.chooseStream(StreamsRoute(it)) },
                                        onBack = navigator::closePlayer,
                                    )
                                }
                            }
                            panel<TracksRoute> { route ->
                                DodoScreenFocus { PlayerTracksPanel(route.kind) }
                            }
                            panel<EpisodesRoute> {
                                val koin = currentKoinScope()
                                val episodes = viewModel { koin.get<EpisodesViewModel> { parametersOf(active.id) } }
                                DodoScreenFocus { EpisodesPanel(episodes, onChoose = navigator::back) }
                            }
                            panel<ProfilesRoute> {
                                DodoScreenFocus {
                                    ProfileSwitcher(
                                        profiles = people,
                                        onChoose = {
                                            // Both stay on this page for now; the panel for the PIN takes the place of this one.
                                            if (it.id == active.id || it.locked) navigator.back()
                                            if (it.id != active.id) choose(it)
                                        },
                                        onAdd = { navigator.open(NewProfileRoute) },
                                    )
                                }
                            }
                            entry<NewProfileRoute> {
                                DodoScreenFocus {
                                    NewProfilePage(
                                        taken = people.all.map { it.avatar },
                                        onNext = { name, avatar -> navigator.open(NewProfileAddonsRoute(name, avatar.key)) },
                                        onBack = navigator::back,
                                    )
                                }
                            }
                            entry<NewProfileAddonsRoute> { route ->
                                DodoScreenFocus {
                                    NewProfileAddonsPage(
                                        route.name,
                                        Avatar.stored(route.avatar),
                                        creator = active.id,
                                        onBack = navigator::back,
                                    )
                                }
                            }
                            entry<AddonsRoute> {
                                DodoScreenFocus { AddonsPage(people, onRemove = remove, onConfigure = configure, onBack = navigator::back) }
                            }
                            entry<ProfileSettingsRoute> {
                                DodoScreenFocus {
                                    ProfilePage(
                                        profile = active,
                                        isLast = people.all.size == 1,
                                        onEdit = { navigator.open(EditProfileRoute) },
                                        onBack = navigator::back,
                                    )
                                }
                            }
                            entry<EditProfileRoute> {
                                DodoScreenFocus { EditProfilePage(active, onDone = navigator::back) }
                            }
                            entry<PlaybackSettingsRoute> {
                                DodoScreenFocus { PlaybackPage(onBack = navigator::back) }
                            }
                            entry<DevicePlaybackRoute> {
                                DodoScreenFocus { DevicePlaybackPage(onBack = navigator::back) }
                            }
                            entry<OnlineServicesRoute> {
                                DodoScreenFocus { OnlineServicesPage(onBack = navigator::back) }
                            }
                            entry<DownloadSettingsRoute> {
                                DodoScreenFocus { DownloadsSettingsPage(onBack = navigator::back) }
                            }
                            entry<SubtitleSettingsRoute> {
                                DodoScreenFocus { SubtitlesPage(onBack = navigator::back) }
                            }
                            entry<ConnectionsRoute> {
                                DodoScreenFocus {
                                    ConnectionsPage(
                                        profile = active.id,
                                        onOpen = { navigator.open(ConnectionRoute(it.key)) },
                                        onBack = navigator::back,
                                    )
                                }
                            }
                            entry<ConnectionRoute> { route ->
                                DodoScreenFocus {
                                    ConnectionPage(
                                        active.id,
                                        TrackingService.stored(route.service),
                                        onBack = navigator::back,
                                    )
                                }
                            }
                            entry<RemoteRoute> {
                                DodoScreenFocus { RemotePage(onBack = navigator::back) }
                            }
                            entry<AboutRoute> {
                                DodoScreenFocus {
                                    AboutPage(
                                        onNews = { navigator.open(NewsRoute) },
                                        onReport = { navigator.open(ReportProblemRoute) },
                                        onLicenses = { navigator.open(LicensesRoute) },
                                        onBack = navigator::back,
                                    )
                                }
                            }
                            entry<NewsRoute> {
                                DodoScreenFocus { NewsPage(onBack = navigator::back) }
                            }
                            entry<ReportProblemRoute> {
                                DodoScreenFocus { ReportProblemPage(onBack = navigator::back) }
                            }
                            entry<LicensesRoute> {
                                DodoScreenFocus { LicensesPage(onBack = navigator::back) }
                            }
                            entry<GalleryPushedRoute> {
                                DodoScreenFocus { GalleryPushedScreen(onBack = navigator::back) }
                            }
                            panel<GalleryPanelRoute> {
                                DodoScreenFocus {
                                    GalleryPanel(
                                        onOpenPushedScreen = { navigator.open(GalleryPushedRoute) },
                                        onClose = navigator::back,
                                    )
                                }
                            }
                        },
                )
                // The gesture would preview the panel below, whose window then takes the gesture and nothing closes.
                if (navigator.isPageOverPanel) {
                    NavigationBackHandler(
                        state = rememberNavigationEventState(NavigationEventInfo.None),
                        onBackCompleted = navigator::back,
                    )
                }
            }
        }
    }
}

/** The page of what a card shows. */
private fun pageOf(
    title: ShownTitle,
    videoId: String? = null,
): NavKey = if (title.isCollection) CollectionRoute(title) else DetailsRoute(title, videoId)

/** The page a link asks for. It knows no name; the page learns it from the add-ons. An install link asks on its own. */
private fun routeOf(link: AppLink): NavKey? =
    when (link) {
        is AppLink.Detail -> {
            val title = ShownTitle(link.type, link.id, name = "", isCollection = isCollectionType(link.type))
            pageOf(title, link.videoId)
        }

        is AppLink.Search -> {
            SearchRoute(link.text)
        }

        is AppLink.Install -> {
            null
        }
    }

/** What the update from the old app brought. It comes before everything else, in the look of a new app. */
@Composable
private fun TakeoverNotice(
    takeover: Takeover,
    onContinue: suspend () -> Unit,
    modifier: Modifier = Modifier,
) = AppLook(profile = null, presetId = DodoThemePresets.byId("").id) {
    val scope = rememberCoroutineScope()
    val done: () -> Unit = { scope.launch { onContinue() } }
    val page = modifier.fillMaxSize().background(DodoTheme.colors.background)
    if (takeover is Takeover.Taken) TakeoverPage(takeover.report, done, page) else TakeoverFailedPage(done, page)
}

/** The theme and the language of [profile]. */
@Composable
private fun AppLook(
    profile: Profile?,
    presetId: String,
    content: @Composable () -> Unit,
) = ProvideAppLanguage(profile?.language) {
    CompositionLocalProvider(LocalAnimatedPictures provides koinInject()) { DodoTheme(presetId = presetId, content = content) }
}
