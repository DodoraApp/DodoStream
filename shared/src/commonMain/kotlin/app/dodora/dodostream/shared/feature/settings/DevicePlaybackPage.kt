package app.dodora.dodostream.shared.feature.settings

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
import app.dodora.dodostream.core.data.settings.SettingsStore
import app.dodora.dodostream.core.designsystem.component.DodoSwitchRow
import app.dodora.dodostream.core.designsystem.focus.screenFocus
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.settings_playback_aniskip
import app.dodora.dodostream.core.designsystem.resources.settings_playback_aniskip_about
import app.dodora.dodostream.core.designsystem.resources.settings_playback_frame_rate
import app.dodora.dodostream.core.designsystem.resources.settings_playback_frame_rate_about
import app.dodora.dodostream.core.designsystem.resources.settings_playback_introdb
import app.dodora.dodostream.core.designsystem.resources.settings_playback_introdb_about
import app.dodora.dodostream.core.designsystem.resources.settings_playback_title
import app.dodora.dodostream.core.designsystem.resources.settings_playback_tunnel
import app.dodora.dodostream.core.designsystem.resources.settings_playback_tunnel_about
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/** What holds for playback on this device, whoever watches. */
@Composable
internal fun DevicePlaybackPage(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val store = koinInject<SettingsStore>()
    val scope = rememberCoroutineScope()
    val matchesFrameRate by store.matchesFrameRate.collectAsStateWithLifecycle(null)
    val tunnelsVideo by store.tunnelsVideo.collectAsStateWithLifecycle(null)
    val asksAniSkip by store.asksAniSkip.collectAsStateWithLifecycle(null)
    val asksIntroDb by store.asksIntroDb.collectAsStateWithLifecycle(null)
    SettingsPage(stringResource(Res.string.settings_playback_title), onBack, modifier.testTag("settings-device-playback-page")) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = DodoDimens.spacing.m),
            verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.s),
        ) {
            DodoSwitchRow(
                title = stringResource(Res.string.settings_playback_frame_rate),
                description = stringResource(Res.string.settings_playback_frame_rate_about),
                checked = matchesFrameRate == true,
                onCheckedChange = { scope.launch { store.setMatchesFrameRate(it) } },
                modifier = Modifier.screenFocus("frame-rate", initial = true).testTag("playback-frame-rate"),
            )
            DodoSwitchRow(
                title = stringResource(Res.string.settings_playback_tunnel),
                description = stringResource(Res.string.settings_playback_tunnel_about),
                checked = tunnelsVideo == true,
                onCheckedChange = { scope.launch { store.setTunnelsVideo(it) } },
                modifier = Modifier.screenFocus("tunnel").testTag("playback-tunnel"),
            )
            DodoSwitchRow(
                title = stringResource(Res.string.settings_playback_aniskip),
                description = stringResource(Res.string.settings_playback_aniskip_about),
                checked = asksAniSkip == true,
                onCheckedChange = { scope.launch { store.setAsksAniSkip(it) } },
                modifier = Modifier.screenFocus("aniskip").testTag("playback-aniskip"),
            )
            DodoSwitchRow(
                title = stringResource(Res.string.settings_playback_introdb),
                description = stringResource(Res.string.settings_playback_introdb_about),
                checked = asksIntroDb == true,
                onCheckedChange = { scope.launch { store.setAsksIntroDb(it) } },
                modifier = Modifier.screenFocus("introdb").testTag("playback-introdb"),
            )
        }
    }
}
