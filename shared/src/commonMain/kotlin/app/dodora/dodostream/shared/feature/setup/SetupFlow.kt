package app.dodora.dodostream.shared.feature.setup

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import app.dodora.dodostream.core.data.addons.AddonStore
import app.dodora.dodostream.core.data.addons.FoundAddon
import app.dodora.dodostream.core.data.profile.ProfileStore
import app.dodora.dodostream.core.designsystem.focus.DodoScreenFocus
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.setup_addon_install
import app.dodora.dodostream.core.designsystem.resources.setup_addon_title
import app.dodora.dodostream.core.designsystem.resources.setup_continue
import app.dodora.dodostream.core.designsystem.resources.setup_name_title
import app.dodora.dodostream.core.designsystem.resources.setup_step
import app.dodora.dodostream.core.designsystem.theme.DodoMotion
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import app.dodora.dodostream.core.model.profile.Avatar
import app.dodora.dodostream.shared.feature.addons.AddonAddressForm
import app.dodora.dodostream.shared.feature.addons.SetupAddonPlaces
import app.dodora.dodostream.shared.feature.profiles.ProfileForm
import app.dodora.dodostream.shared.feature.remote.PhoneSetupPane
import app.dodora.dodostream.shared.feature.remote.rememberPhoneSetup
import app.dodora.dodostream.shared.navigation.RouteStateConfiguration
import app.dodora.dodostream.shared.navigation.SetupAddonRoute
import app.dodora.dodostream.shared.navigation.SetupNameRoute
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/**
 * The two steps to a working app: a name, then an add-on that can wait. The profile is created at the end, which
 * leads to Home; leaving before that keeps nothing.
 */
@Composable
internal fun SetupFlow(modifier: Modifier = Modifier) {
    val profiles = koinInject<ProfileStore>()
    val addons = koinInject<AddonStore>()
    val scope = rememberCoroutineScope()
    val backStack = rememberNavBackStack(RouteStateConfiguration, SetupNameRoute)
    val slides = DodoTheme.windowSizeClass.usesSlideTransitions
    val offset = with(LocalDensity.current) { DodoMotion.slideDistance.roundToPx() }
    val phone = rememberPhoneSetup()
    val beside: (@Composable (Modifier) -> Unit)? = phone?.let { setup -> { besideModifier -> PhoneSetupPane(setup, besideModifier) } }
    var finishing by remember { mutableStateOf(false) }

    fun finish(
        route: SetupAddonRoute,
        addon: FoundAddon?,
    ) {
        if (finishing) return
        finishing = true
        scope.launch {
            // The new profile closes the setup, which must not stop the installation.
            withContext(NonCancellable) {
                val profile = profiles.create(route.name, Avatar.stored(route.avatar))
                if (addon != null) addons.install(profile, addon)
            }
        }
    }
    // Whoever holds the phone goes on there, and needs the profile for it.
    val route = backStack.last()
    LaunchedEffect(phone?.isConnected, route) {
        if (phone?.isConnected == true && route is SetupAddonRoute) finish(route, null)
    }
    NavDisplay(
        backStack = backStack,
        modifier = modifier,
        transitionSpec = { DodoMotion.pushTransition(slides, offset) },
        popTransitionSpec = { DodoMotion.popTransition(slides, offset) },
        predictivePopTransitionSpec = { DodoMotion.popTransition(slides, offset) },
        entryProvider =
            entryProvider {
                entry<SetupNameRoute> {
                    DodoScreenFocus {
                        ProfileForm(
                            title = stringResource(Res.string.setup_name_title),
                            step = stringResource(Res.string.setup_step, 1, STEPS),
                            confirm = stringResource(Res.string.setup_continue),
                            taken = emptyList(),
                            beside = beside,
                            onConfirm = { name, avatar ->
                                if (backStack.last() == SetupNameRoute) backStack.add(SetupAddonRoute(name, avatar.key))
                            },
                        )
                    }
                }
                entry<SetupAddonRoute> { route ->
                    DodoScreenFocus {
                        AddonPage(find = addons::find, onAdd = { finish(route, it) }, onSkip = { finish(route, null) }, beside = beside)
                    }
                }
            },
    )
}

@Composable
private fun AddonPage(
    find: suspend (address: String) -> FoundAddon,
    onAdd: (FoundAddon) -> Unit,
    onSkip: () -> Unit,
    beside: (@Composable (Modifier) -> Unit)?,
) {
    FormPage(
        title = stringResource(Res.string.setup_addon_title),
        step = stringResource(Res.string.setup_step, STEPS, STEPS),
        picture = { SetupAddonPlaces() },
        modifier = Modifier.testTag("setup-addon"),
        beside = beside,
    ) {
        AddonAddressForm(find = find, confirm = stringResource(Res.string.setup_addon_install), onFind = onAdd, onSkip = onSkip)
    }
}

private const val STEPS = 2
