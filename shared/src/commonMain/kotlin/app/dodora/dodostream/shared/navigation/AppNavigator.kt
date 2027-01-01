package app.dodora.dodostream.shared.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberNavBackStack

/** The primary destinations. [Gallery] exists in dev builds only. */
enum class AppTab(
    val key: String,
) {
    Home("home"),
    Search("search"),
    Library("library"),
    Settings("settings"),
    Gallery("gallery"),
}

/** What Back does while the tabs are on top. Layers and pushed pages are closed before this is asked. */
internal enum class TabsBackAction {
    /** Remote or keyboard, focus in the content: go to the rail or tab bar. */
    FocusNavigation,

    /** Touch, on another tab: return to Home. */
    SelectHome,

    /** Nothing left to do inside the app; the system leaves it. */
    LeaveApp,
}

/** The input decides, not the window: a tablet used by touch has the rail but no focus to move there. */
internal fun tabsBackAction(
    touch: Boolean,
    navigationFocused: Boolean,
    tab: AppTab,
): TabsBackAction =
    when {
        touch -> if (tab == AppTab.Home) TabsBackAction.LeaveApp else TabsBackAction.SelectHome
        navigationFocused -> TabsBackAction.LeaveApp
        else -> TabsBackAction.FocusNavigation
    }

/** Where the user is: the selected tab and the pages and panels above it. Survives rotation and process death. */
@Stable
internal class AppNavigator(
    val backStack: MutableList<NavKey>,
    selectedTab: MutableState<AppTab>,
) {
    var tab by selectedTab
        private set

    val navigationFocusRequester = FocusRequester()
    var navigationFocused by mutableStateOf(false)

    /** Back leads from this page to a panel that is still open below it. */
    val isPageOverPanel: Boolean
        get() = backStack.last() !is ShownAsPanel && backStack.getOrNull(backStack.lastIndex - 1) is ShownAsPanel

    fun selectTab(tab: AppTab) {
        this.tab = tab
    }

    /** Opens [route] on top. A second press while the first one is still animating does not open it twice. */
    fun open(route: NavKey) {
        if (backStack.lastOrNull() != route) backStack.add(route)
    }

    /** Starts the player where the list of streams or another player is, so Back leads to the page before both. */
    fun play(route: PlayerRoute) {
        if (route in backStack) {
            // The stream that is playing was picked again.
            while (backStack.last() != route) back()
            return
        }
        closePlayer()
        backStack.add(route)
    }

    /** Shows the list of streams instead of the player. */
    fun chooseStream(route: StreamsRoute) {
        closePlayer()
        backStack.add(route)
    }

    /** Closes the player with the panels over it, and the list of streams it was started from. */
    fun closePlayer() {
        while (backStack.last().let { it is StreamsRoute || it is PlayerRoute || it is TracksRoute || it is EpisodesRoute }) back()
    }

    /** Leaves everything that is open, for something that was chosen outside the app. */
    fun closeAll() {
        while (backStack.size > 1) back()
    }

    /** Closes the top page or panel; the tabs themselves always stay. */
    fun back() {
        if (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
    }
}

@Composable
internal fun rememberAppNavigator(): AppNavigator {
    val backStack = rememberNavBackStack(RouteStateConfiguration, TabsRoute)
    val selectedTab = rememberSaveable { mutableStateOf(AppTab.Home) }
    return remember(backStack, selectedTab) { AppNavigator(backStack, selectedTab) }
}
