package app.dodora.dodostream.shared.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.dodora.dodostream.core.data.settings.SettingsStore
import app.dodora.dodostream.core.data.sync.Connections
import app.dodora.dodostream.core.designsystem.component.DodoSwitchRow
import app.dodora.dodostream.core.designsystem.focus.screenFocus
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.extras_setting
import app.dodora.dodostream.core.designsystem.resources.extras_source
import app.dodora.dodostream.core.designsystem.resources.settings_online_aniskip
import app.dodora.dodostream.core.designsystem.resources.settings_online_aniskip_about
import app.dodora.dodostream.core.designsystem.resources.settings_online_introdb
import app.dodora.dodostream.core.designsystem.resources.settings_online_introdb_about
import app.dodora.dodostream.core.designsystem.resources.settings_online_title
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.model.sync.TrackingService
import app.dodora.dodostream.shared.feature.details.ExtrasDialog
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/** The services the app asks without an account, for everybody on this device. Each one only after a yes. */
@Composable
internal fun OnlineServicesPage(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val store = koinInject<SettingsStore>()
    val scope = rememberCoroutineScope()
    val offersTrakt = TrackingService.Trakt in koinInject<Connections>().services
    val asksTrakt by store.asksTrakt.collectAsStateWithLifecycle(null)
    val asksIntroDb by store.asksIntroDb.collectAsStateWithLifecycle(null)
    val asksAniSkip by store.asksAniSkip.collectAsStateWithLifecycle(null)
    var isAskingAboutTrakt by rememberSaveable { mutableStateOf(false) }

    fun turnTrakt(on: Boolean) {
        scope.launch { store.setAsksTrakt(on) }
    }
    SettingsPage(stringResource(Res.string.settings_online_title), onBack, modifier.testTag("settings-online-page")) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = DodoDimens.spacing.m),
            verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.s),
        ) {
            if (offersTrakt) {
                DodoSwitchRow(
                    title = stringResource(Res.string.extras_setting),
                    description = stringResource(Res.string.extras_source),
                    checked = asksTrakt == true,
                    // What Trakt receives is said in the dialog, by the others right here.
                    onCheckedChange = { if (it) isAskingAboutTrakt = true else turnTrakt(on = false) },
                    modifier = Modifier.screenFocus("trakt", initial = true).testTag("online-trakt"),
                )
            }
            DodoSwitchRow(
                title = stringResource(Res.string.settings_online_introdb),
                description = stringResource(Res.string.settings_online_introdb_about),
                checked = asksIntroDb == true,
                onCheckedChange = { scope.launch { store.setAsksIntroDb(it) } },
                modifier = Modifier.screenFocus("introdb", initial = !offersTrakt).testTag("online-introdb"),
            )
            DodoSwitchRow(
                title = stringResource(Res.string.settings_online_aniskip),
                description = stringResource(Res.string.settings_online_aniskip_about),
                checked = asksAniSkip == true,
                onCheckedChange = { scope.launch { store.setAsksAniSkip(it) } },
                modifier = Modifier.screenFocus("aniskip").testTag("online-aniskip"),
            )
        }
    }
    if (isAskingAboutTrakt) ExtrasDialog(::turnTrakt, onClose = { isAskingAboutTrakt = false })
}
