package app.dodora.dodostream.shared.message

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.systemBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.dodora.dodostream.core.data.platform.Connectivity
import app.dodora.dodostream.core.designsystem.component.DodoToast
import app.dodora.dodostream.core.designsystem.component.DodoToastHost
import app.dodora.dodostream.core.designsystem.component.tabBarReserve
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.common_undo
import app.dodora.dodostream.core.designsystem.resources.message_offline
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** Shows [AppMessages] above every page in [content]. [overTabBar] keeps them clear of the tab bar while the tabs are on top. */
@Composable
internal fun AppMessageHost(
    messages: AppMessages,
    overTabBar: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val latest by messages.current.collectAsStateWithLifecycle()
    // Of this composition: when the time of a message ends just as the next one comes, only the old one may go.
    val message = latest
    // Lives as long as the app, so that something can be undone after leaving its page.
    val scope = rememberCoroutineScope()
    val undo = stringResource(Res.string.common_undo)
    DodoToastHost(
        toast =
            message?.let { current ->
                DodoToast(
                    id = current,
                    text =
                        current.literal
                            ?: current.plural?.let { plural ->
                                pluralStringResource(plural, current.count, current.count, *current.args)
                            } ?: stringResource(requireNotNull(current.text), *current.args),
                    isError = current.isError,
                    actionLabel = undo.takeIf { current.undo != null },
                )
            },
        onDismiss = { message?.let(messages::dismiss) },
        onAction = { message?.undo?.let { scope.launch { it() } } },
        modifier = modifier,
        bottomInset = if (overTabBar) tabBarReserve() else WindowInsets.systemBars.asPaddingValues().calculateBottomPadding(),
        content = content,
    )
}

/** Says once that the device went offline. A short drop, such as changing networks, is not worth a message. */
@Composable
internal fun OfflineMessageEffect(
    connectivity: Connectivity,
    messages: AppMessages,
) {
    LaunchedEffect(connectivity, messages) {
        connectivity.online.distinctUntilChanged().collectLatest { online ->
            if (!online) {
                delay(OFFLINE_GRACE_MILLIS)
                messages.show(AppMessage(Res.string.message_offline, isError = true))
            }
        }
    }
}

private const val OFFLINE_GRACE_MILLIS = 2_000L
