package app.dodora.dodostream.shared.feature.connections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.dodora.dodostream.core.data.settings.SettingsStore
import app.dodora.dodostream.core.designsystem.component.DodoListItem
import app.dodora.dodostream.core.designsystem.component.DodoNewsDot
import app.dodora.dodostream.core.designsystem.component.DodoSwitchRow
import app.dodora.dodostream.core.designsystem.focus.screenFocus
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.connections_none
import app.dodora.dodostream.core.designsystem.resources.connections_title
import app.dodora.dodostream.core.designsystem.resources.extras_setting
import app.dodora.dodostream.core.designsystem.resources.extras_setting_about
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.sync.TrackingService
import app.dodora.dodostream.shared.feature.settings.SettingsPage
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.currentKoinScope
import org.koin.compose.koinInject
import org.koin.core.parameter.parametersOf

@Composable
internal fun rememberConnectionsViewModel(profile: ProfileId): ConnectionsViewModel {
    val koin = currentKoinScope()
    return viewModel(key = "connections-${profile.value}") { koin.get<ConnectionsViewModel> { parametersOf(profile) } }
}

/** The services that keep the library in step with other apps. One that is not connected yet connects right here. */
@Composable
internal fun ConnectionsPage(
    profile: ProfileId,
    onOpen: (TrackingService) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel = rememberConnectionsViewModel(profile)
    val connected by viewModel.connected.collectAsStateWithLifecycle()
    val settings = koinInject<SettingsStore>()
    val scope = rememberCoroutineScope()
    SettingsPage(stringResource(Res.string.connections_title), onBack, modifier.testTag("connections-page")) {
        val known = connected ?: return@SettingsPage
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = DodoDimens.spacing.m),
            verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.s),
        ) {
            viewModel.services.forEachIndexed { index, service ->
                val connection = known.find { it.service == service }
                val problem = connection?.problem()
                DodoListItem(
                    title = service.name,
                    description = problem ?: connection?.accountName ?: stringResource(Res.string.connections_none),
                    descriptionIsError = problem != null,
                    onClick = { if (connection == null) viewModel.startSignIn(service) else onOpen(service) },
                    leading = { ServiceLogo(service) },
                    trailing = if (connection?.needsUser == true) ({ DodoNewsDot() }) else null,
                    modifier = Modifier.screenFocus(service.key, initial = index == 0).testTag("connection-${service.key}"),
                )
            }
            if (TrackingService.Trakt in viewModel.services) {
                val asksTrakt by settings.asksTrakt.collectAsStateWithLifecycle(null)
                DodoSwitchRow(
                    title = stringResource(Res.string.extras_setting),
                    description = stringResource(Res.string.extras_setting_about),
                    checked = asksTrakt == true,
                    onCheckedChange = { scope.launch { settings.setAsksTrakt(it) } },
                    modifier = Modifier.screenFocus("extras").testTag("connections-extras"),
                )
            }
        }
    }
    SignInPanel(viewModel)
}
