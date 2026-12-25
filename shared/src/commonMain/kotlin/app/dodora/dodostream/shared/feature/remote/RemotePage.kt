package app.dodora.dodostream.shared.feature.remote

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import app.dodora.dodostream.core.data.remote.RemoteAccess
import app.dodora.dodostream.core.data.remote.RemotePhone
import app.dodora.dodostream.core.data.remote.RemoteState
import app.dodora.dodostream.core.designsystem.component.DodoButton
import app.dodora.dodostream.core.designsystem.component.DodoIcon
import app.dodora.dodostream.core.designsystem.component.DodoNotice
import app.dodora.dodostream.core.designsystem.component.DodoQrCode
import app.dodora.dodostream.core.designsystem.component.DodoText
import app.dodora.dodostream.core.designsystem.focus.screenFocus
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.connections_disconnect
import app.dodora.dodostream.core.designsystem.resources.remote_blocked
import app.dodora.dodostream.core.designsystem.resources.remote_code
import app.dodora.dodostream.core.designsystem.resources.remote_connected
import app.dodora.dodostream.core.designsystem.resources.remote_easier
import app.dodora.dodostream.core.designsystem.resources.remote_forbidden
import app.dodora.dodostream.core.designsystem.resources.remote_no_network
import app.dodora.dodostream.core.designsystem.resources.remote_scan
import app.dodora.dodostream.core.designsystem.resources.remote_title
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import app.dodora.dodostream.shared.feature.player.VideoWindow
import app.dodora.dodostream.shared.feature.settings.SettingsPage
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Smartphone
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/** Lets a phone set up this device while [isPageOpen], and goes on wherever the user is while one is connected. */
@Composable
internal fun RunRemote(isPageOpen: Boolean) {
    val remote = koinInject<RemoteAccess>()
    val phone by remote.phone.collectAsStateWithLifecycle(RemotePhone.None)
    val isConnected = phone == RemotePhone.Connected
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    if (isPageOpen || isConnected) {
        LaunchedEffect(lifecycle, remote) { lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { remote.run() } }
    }
    if (isConnected) {
        // Nobody uses the remote meanwhile, and the screensaver would send the app to the back.
        val window = koinInject<VideoWindow>()
        DisposableEffect(window) {
            window.screenOn.take()
            onDispose { window.screenOn.release() }
        }
    }
}

/** Shows a phone the way to the page that sets up this device, and the connected one the way out. */
@Composable
internal fun RemotePage(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val remote = koinInject<RemoteAccess>()
    val state by remote.state.collectAsStateWithLifecycle()
    val phone by remote.phone.collectAsStateWithLifecycle(RemotePhone.None)
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle, remote) { lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { remote.invite() } }
    SettingsPage(stringResource(Res.string.remote_title), onBack, modifier.testTag("settings-remote-page")) {
        val isConnected = phone == RemotePhone.Connected
        Column(
            // There is nothing to press before a phone is connected, but the focus must be on the page.
            Modifier
                .then(if (isConnected) Modifier else Modifier.screenFocus("code", initial = true).focusable())
                .fillMaxSize()
                .padding(vertical = DodoDimens.spacing.m),
            verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.m, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            when {
                isConnected -> Connected(onDisconnect = remote::disconnect)
                state == RemoteState.Forbidden -> DodoNotice(stringResource(Res.string.remote_forbidden))
                state == RemoteState.NoNetwork -> DodoNotice(stringResource(Res.string.remote_no_network))
                phone == RemotePhone.Blocked -> DodoNotice(stringResource(Res.string.remote_blocked))
                else -> Invitation((state as? RemoteState.Ready)?.url, (phone as? RemotePhone.Invited)?.code)
            }
        }
    }
}

@Composable
private fun ColumnScope.Invitation(
    url: String?,
    code: String?,
) {
    // Stands behind the question of the system for the home network, and says why it asks.
    DodoText(stringResource(Res.string.remote_scan))
    Code(url, code)
}

@Composable
private fun ColumnScope.Code(
    url: String?,
    code: String?,
) {
    if (url == null || code == null) return
    // A browser keeps what is behind the # to itself.
    DodoQrCode("$url/#$code", Modifier.weight(1f, fill = false).testTag("remote-code"))
    DodoText(url.substringAfter("://"), Modifier.testTag("remote-address"), color = DodoTheme.colors.onSurfaceVariant)
    DodoText(
        stringResource(Res.string.remote_code, code),
        Modifier.testTag("remote-code-text"),
        color = DodoTheme.colors.onSurfaceVariant,
    )
}

@Composable
private fun ColumnScope.Connected(
    onDisconnect: () -> Unit,
    isInitial: Boolean = true,
) {
    DodoIcon(Lucide.Smartphone, contentDescription = null, size = DodoDimens.iconSizes.large)
    DodoText(stringResource(Res.string.remote_connected), Modifier.testTag("remote-connected"))
    DodoButton(
        text = stringResource(Res.string.connections_disconnect),
        onClick = onDisconnect,
        modifier = Modifier.screenFocus("disconnect", initial = isInitial).testTag("remote-disconnect"),
    )
}

/** Whether the setup offers the phone: where a remote would have to type, but not where a finger can. */
@Composable
internal fun offersPhoneSetup(): Boolean =
    LocalInputModeManager.current.inputMode == InputMode.Keyboard && DodoTheme.windowSizeClass.usesNavRail

/** The way to the phone beside a question of the setup, or null when there is none. The questions work without it. */
@Composable
internal fun rememberPhoneSetup(): PhoneSetup? {
    val isOffered = offersPhoneSetup()
    val remote = koinInject<RemoteAccess>()
    val state by remote.state.collectAsStateWithLifecycle()
    val phone by remote.phone.collectAsStateWithLifecycle(RemotePhone.None)
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    if (isOffered) LaunchedEffect(lifecycle, remote) { lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { remote.invite() } }
    val isConnected = phone == RemotePhone.Connected
    val isReachable = state != RemoteState.Forbidden && state != RemoteState.NoNetwork && phone != RemotePhone.Blocked
    if (!isConnected && !(isOffered && isReachable)) return null
    return PhoneSetup((state as? RemoteState.Ready)?.url, (phone as? RemotePhone.Invited)?.code, isConnected, remote::disconnect)
}

@Immutable
internal class PhoneSetup(
    val url: String?,
    val code: String?,
    val isConnected: Boolean,
    val disconnect: () -> Unit,
)

@Composable
internal fun PhoneSetupPane(
    phone: PhoneSetup,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.testTag("setup-phone"),
        verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.m, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (phone.isConnected) {
            Connected(phone.disconnect, isInitial = false)
        } else {
            DodoText(stringResource(Res.string.remote_easier), style = DodoTheme.typography.title)
            Code(phone.url, phone.code)
        }
    }
}
