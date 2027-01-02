package app.dodora.dodostream.shared.feature.tabs

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.dodora.dodostream.core.data.profile.ProfileStore
import app.dodora.dodostream.core.data.update.AppUpdates
import app.dodora.dodostream.core.data.update.UpdateState
import app.dodora.dodostream.core.designsystem.component.DodoNavItem
import app.dodora.dodostream.core.designsystem.component.DodoNavigationScaffold
import app.dodora.dodostream.core.designsystem.focus.DodoScreenFocus
import app.dodora.dodostream.core.designsystem.focus.ProvideFocusScrollMargin
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.connections_attention
import app.dodora.dodostream.core.designsystem.resources.navigation_home
import app.dodora.dodostream.core.designsystem.resources.navigation_library
import app.dodora.dodostream.core.designsystem.resources.navigation_search
import app.dodora.dodostream.core.designsystem.resources.navigation_settings
import app.dodora.dodostream.core.designsystem.resources.news_title
import app.dodora.dodostream.core.designsystem.resources.settings_update_available
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import app.dodora.dodostream.shared.feature.about.hasUnseenNews
import app.dodora.dodostream.shared.feature.connections.rememberConnections
import app.dodora.dodostream.shared.feature.devgallery.DevGalleryScreen
import app.dodora.dodostream.shared.feature.settings.SettingsScreen
import app.dodora.dodostream.shared.navigation.AppNavigator
import app.dodora.dodostream.shared.navigation.AppTab
import app.dodora.dodostream.shared.navigation.GalleryPanelRoute
import app.dodora.dodostream.shared.navigation.GalleryPushedRoute
import com.composables.icons.lucide.Component
import com.composables.icons.lucide.House
import com.composables.icons.lucide.Library
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Search
import com.composables.icons.lucide.Settings
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/**
 * The root chrome: the Home, Search, Library and Settings destinations plus the UI kit gallery in dev builds. The window size
 * class picks the floating rail or tab bar; [avatar] opens the profiles.
 */
@Composable
internal fun TabsScaffold(
    navigator: AppNavigator,
    showGallery: Boolean,
    presetId: String,
    onPresetChange: (String) -> Unit,
    avatar: @Composable () -> Unit,
    home: @Composable (PaddingValues) -> Unit,
    library: @Composable (PaddingValues) -> Unit,
    search: @Composable (PaddingValues) -> Unit,
    modifier: Modifier = Modifier,
) {
    val homeLabel = stringResource(Res.string.navigation_home)
    val searchLabel = stringResource(Res.string.navigation_search)
    val libraryLabel = stringResource(Res.string.navigation_library)
    val settingsLabel = stringResource(Res.string.navigation_settings)
    val galleryLabel = "Gallery"
    val updateLabel = stringResource(Res.string.settings_update_available)
    val hasUpdate = koinInject<AppUpdates>().state.collectAsStateWithLifecycle().value !is UpdateState.None
    val active = koinInject<ProfileStore>().profiles.collectAsStateWithLifecycle().value?.active?.id
    val connectionLabel = stringResource(Res.string.connections_attention)
    val newsLabel = stringResource(Res.string.news_title)
    val hasNews = hasUnseenNews()
    val news =
        when {
            hasUpdate -> updateLabel
            rememberConnections(active).any { it.needsUser } -> connectionLabel
            hasNews -> newsLabel
            else -> null
        }
    val items =
        buildList {
            add(DodoNavItem(AppTab.Home.key, homeLabel, Lucide.House))
            add(DodoNavItem(AppTab.Search.key, searchLabel, Lucide.Search))
            add(DodoNavItem(AppTab.Library.key, libraryLabel, Lucide.Library))
            add(DodoNavItem(AppTab.Settings.key, settingsLabel, Lucide.Settings, news = news))
            if (showGallery) add(DodoNavItem(AppTab.Gallery.key, galleryLabel, Lucide.Component))
        }
    // Every tab keeps its scroll position and focus while another one is shown.
    val tabStates = rememberSaveableStateHolder()
    // Android may focus the navigation when the window opens. Only a user who went there keeps the focus in it, also while
    // the content still loads.
    val navigation =
        remember {
            object {
                var isUsed = false
            }
        }
    // Choosing a destination leads into it, also into the one that is open already.
    var choices by remember { mutableIntStateOf(0) }
    DodoNavigationScaffold(
        items = items,
        selectedKey = navigator.tab.key,
        onSelect = { key ->
            AppTab.entries.firstOrNull { it.key == key }?.let(navigator::selectTab)
            navigation.isUsed = false
            if (navigator.navigationFocused) choices++
        },
        modifier = modifier,
        selectedItemFocusRequester = navigator.navigationFocusRequester,
        onNavigationFocusChange = { navigator.navigationFocused = it },
        onNavigationUse = { navigation.isUsed = true },
        // Without a rail it belongs to the top of Home. The settings have it in their heading.
        avatar = avatar.takeIf { DodoTheme.windowSizeClass.usesNavRail || navigator.tab == AppTab.Home },
    ) { contentPadding ->
        tabStates.SaveableStateProvider(navigator.tab.key) {
            ProvideFocusScrollMargin {
                DodoScreenFocus(
                    modifier = Modifier.fillMaxSize(),
                    takesFocus = { !(navigation.isUsed && navigator.navigationFocused) },
                    request = choices,
                ) {
                    when (navigator.tab) {
                        AppTab.Gallery -> {
                            DevGalleryScreen(
                                presetId = presetId,
                                onPresetChange = onPresetChange,
                                contentPadding = contentPadding,
                                onOpenPushedScreen = { navigator.open(GalleryPushedRoute) },
                                onOpenPanel = { navigator.open(GalleryPanelRoute) },
                            )
                        }

                        AppTab.Search -> {
                            search(contentPadding)
                        }

                        AppTab.Library -> {
                            library(contentPadding)
                        }

                        AppTab.Settings -> {
                            SettingsScreen(onOpen = navigator::open, contentPadding = contentPadding)
                        }

                        AppTab.Home -> {
                            home(contentPadding)
                        }
                    }
                }
            }
        }
    }
}
