package app.dodora.dodostream.shared.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavKey
import app.dodora.dodostream.core.data.addons.AddonStore
import app.dodora.dodostream.core.data.platform.PlatformEnvironment
import app.dodora.dodostream.core.data.profile.ProfileStore
import app.dodora.dodostream.core.data.remote.RemoteAccess
import app.dodora.dodostream.core.data.remote.RemotePhone
import app.dodora.dodostream.core.data.sync.Connections
import app.dodora.dodostream.core.data.update.AppUpdates
import app.dodora.dodostream.core.data.update.UpdateState
import app.dodora.dodostream.core.designsystem.component.DodoIcon
import app.dodora.dodostream.core.designsystem.component.DodoListItem
import app.dodora.dodostream.core.designsystem.component.DodoNewsDot
import app.dodora.dodostream.core.designsystem.component.DodoSectionHeader
import app.dodora.dodostream.core.designsystem.component.DodoText
import app.dodora.dodostream.core.designsystem.focus.screenFocus
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.addons_title
import app.dodora.dodostream.core.designsystem.resources.connections_attention
import app.dodora.dodostream.core.designsystem.resources.connections_title
import app.dodora.dodostream.core.designsystem.resources.downloads_title
import app.dodora.dodostream.core.designsystem.resources.navigation_home
import app.dodora.dodostream.core.designsystem.resources.navigation_profile
import app.dodora.dodostream.core.designsystem.resources.navigation_settings
import app.dodora.dodostream.core.designsystem.resources.news_title
import app.dodora.dodostream.core.designsystem.resources.remote_connected
import app.dodora.dodostream.core.designsystem.resources.remote_title
import app.dodora.dodostream.core.designsystem.resources.settings_about_title
import app.dodora.dodostream.core.designsystem.resources.settings_device
import app.dodora.dodostream.core.designsystem.resources.settings_online_title
import app.dodora.dodostream.core.designsystem.resources.settings_playback_title
import app.dodora.dodostream.core.designsystem.resources.settings_subtitles_title
import app.dodora.dodostream.core.designsystem.resources.settings_update_available
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import app.dodora.dodostream.shared.feature.about.hasUnseenNews
import app.dodora.dodostream.shared.feature.connections.rememberConnections
import app.dodora.dodostream.shared.feature.downloads.offersDownloads
import app.dodora.dodostream.shared.feature.downloads.sizeText
import app.dodora.dodostream.shared.feature.profiles.ProfileButton
import app.dodora.dodostream.shared.navigation.AboutRoute
import app.dodora.dodostream.shared.navigation.AddonsRoute
import app.dodora.dodostream.shared.navigation.ConnectionsRoute
import app.dodora.dodostream.shared.navigation.DevicePlaybackRoute
import app.dodora.dodostream.shared.navigation.DownloadSettingsRoute
import app.dodora.dodostream.shared.navigation.EditHomeRoute
import app.dodora.dodostream.shared.navigation.OnlineServicesRoute
import app.dodora.dodostream.shared.navigation.PlaybackSettingsRoute
import app.dodora.dodostream.shared.navigation.ProfileSettingsRoute
import app.dodora.dodostream.shared.navigation.ProfilesRoute
import app.dodora.dodostream.shared.navigation.RemoteRoute
import app.dodora.dodostream.shared.navigation.SubtitleSettingsRoute
import com.composables.icons.lucide.Captions
import com.composables.icons.lucide.CircleUserRound
import com.composables.icons.lucide.Download
import com.composables.icons.lucide.Globe
import com.composables.icons.lucide.House
import com.composables.icons.lucide.Info
import com.composables.icons.lucide.Link
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.MonitorPlay
import com.composables.icons.lucide.Play
import com.composables.icons.lucide.Puzzle
import com.composables.icons.lucide.Smartphone
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/** What belongs to the active profile, under its name, and what belongs to the device. A page is listed once it exists. */
@Composable
internal fun SettingsScreen(
    onOpen: (NavKey) -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val profiles by koinInject<ProfileStore>().profiles.collectAsStateWithLifecycle()
    val addons by koinInject<AddonStore>().installed.collectAsStateWithLifecycle(emptyList())
    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(contentPadding)
            .padding(top = DodoDimens.spacing.l, bottom = DodoDimens.spacing.xl)
            .testTag("settings"),
        verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.s),
    ) {
        Row(Modifier.padding(bottom = DodoDimens.spacing.s), verticalAlignment = Alignment.CenterVertically) {
            DodoText(
                text = stringResource(Res.string.navigation_settings),
                style = DodoTheme.typography.headline,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            // A rail has it on every page.
            if (!DodoTheme.windowSizeClass.usesNavRail) {
                profiles?.active?.let { ProfileButton(it, onClick = { onOpen(ProfilesRoute) }) }
            }
        }
        DodoSectionHeader(profiles?.active?.name.orEmpty())
        DodoListItem(
            title = stringResource(Res.string.navigation_profile),
            onClick = { onOpen(ProfileSettingsRoute) },
            leading = { DodoIcon(Lucide.CircleUserRound, contentDescription = null) },
            modifier = Modifier.screenFocus("profile", initial = true).testTag("settings-profile"),
        )
        DodoListItem(
            title = stringResource(Res.string.settings_playback_title),
            onClick = { onOpen(PlaybackSettingsRoute) },
            leading = { DodoIcon(Lucide.Play, contentDescription = null) },
            modifier = Modifier.screenFocus("playback").testTag("settings-playback"),
        )
        DodoListItem(
            title = stringResource(Res.string.settings_subtitles_title),
            onClick = { onOpen(SubtitleSettingsRoute) },
            leading = { DodoIcon(Lucide.Captions, contentDescription = null) },
            modifier = Modifier.screenFocus("subtitles").testTag("settings-subtitles"),
        )
        DodoListItem(
            title = stringResource(Res.string.navigation_home),
            onClick = { onOpen(EditHomeRoute) },
            leading = { DodoIcon(Lucide.House, contentDescription = null) },
            modifier = Modifier.screenFocus("home").testTag("settings-home"),
        )
        DodoListItem(
            title = stringResource(Res.string.addons_title),
            description = addons.joinToString { it.manifest.name }.ifEmpty { null },
            onClick = { onOpen(AddonsRoute) },
            leading = { DodoIcon(Lucide.Puzzle, contentDescription = null) },
            modifier = Modifier.screenFocus("addons").testTag("settings-addons"),
        )
        val services = koinInject<Connections>().services
        if (services.isNotEmpty()) {
            val connected = rememberConnections(profiles?.active?.id)
            val needsUser = connected.any { it.needsUser }
            DodoListItem(
                title = stringResource(Res.string.connections_title),
                description =
                    if (needsUser) {
                        stringResource(Res.string.connections_attention)
                    } else {
                        connected.joinToString { it.service.name }.ifEmpty { null }
                    },
                onClick = { onOpen(ConnectionsRoute) },
                leading = { DodoIcon(Lucide.Link, contentDescription = null) },
                trailing = if (needsUser) ({ DodoNewsDot() }) else null,
                modifier = Modifier.screenFocus("connections").testTag("settings-connections"),
            )
        }
        DeviceSection(onOpen)
    }
}

/** What holds for this device, whoever uses it. */
@Composable
private fun DeviceSection(onOpen: (NavKey) -> Unit) {
    val update by koinInject<AppUpdates>().state.collectAsStateWithLifecycle()
    val hasUpdate = update !is UpdateState.None
    val hasNews = hasUnseenNews()
    Column(verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.s)) {
        DodoSectionHeader(stringResource(Res.string.settings_device), Modifier.padding(top = DodoDimens.spacing.l))
        if (offersDownloads()) {
            DodoListItem(
                title = stringResource(Res.string.downloads_title),
                description = rememberDownloadedBytes()?.let { sizeText(it) },
                onClick = { onOpen(DownloadSettingsRoute) },
                leading = { DodoIcon(Lucide.Download, contentDescription = null) },
                modifier = Modifier.screenFocus("downloads").testTag("settings-downloads"),
            )
        }
        // A phone types well itself.
        if (DodoTheme.windowSizeClass.usesNavRail) {
            val phone by koinInject<RemoteAccess>().phone.collectAsStateWithLifecycle(RemotePhone.None)
            DodoListItem(
                title = stringResource(Res.string.remote_title),
                description = if (phone == RemotePhone.Connected) stringResource(Res.string.remote_connected) else null,
                onClick = { onOpen(RemoteRoute) },
                leading = { DodoIcon(Lucide.Smartphone, contentDescription = null) },
                modifier = Modifier.screenFocus("remote").testTag("settings-remote"),
            )
        }
        DodoListItem(
            title = stringResource(Res.string.settings_playback_title),
            onClick = { onOpen(DevicePlaybackRoute) },
            leading = { DodoIcon(Lucide.MonitorPlay, contentDescription = null) },
            modifier = Modifier.screenFocus("device-playback").testTag("settings-device-playback"),
        )
        DodoListItem(
            title = stringResource(Res.string.settings_online_title),
            onClick = { onOpen(OnlineServicesRoute) },
            leading = { DodoIcon(Lucide.Globe, contentDescription = null) },
            modifier = Modifier.screenFocus("online").testTag("settings-online"),
        )
        DodoListItem(
            title = stringResource(Res.string.settings_about_title),
            description =
                when {
                    hasUpdate -> stringResource(Res.string.settings_update_available)
                    hasNews -> stringResource(Res.string.news_title)
                    else -> koinInject<PlatformEnvironment>().appVersion
                },
            onClick = { onOpen(AboutRoute) },
            leading = { DodoIcon(Lucide.Info, contentDescription = null) },
            trailing = if (hasUpdate || hasNews) ({ DodoNewsDot() }) else null,
            modifier = Modifier.screenFocus("about").testTag("settings-about"),
        )
    }
}
