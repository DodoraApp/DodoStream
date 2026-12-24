package app.dodora.dodostream.shared.feature.connections

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.dodora.dodostream.core.data.sync.SignInStep
import app.dodora.dodostream.core.designsystem.component.DodoButton
import app.dodora.dodostream.core.designsystem.component.DodoPanel
import app.dodora.dodostream.core.designsystem.component.DodoPanelState
import app.dodora.dodostream.core.designsystem.component.DodoQrCode
import app.dodora.dodostream.core.designsystem.component.DodoText
import app.dodora.dodostream.core.designsystem.component.LoadingIndicator
import app.dodora.dodostream.core.designsystem.focus.DodoScreenFocus
import app.dodora.dodostream.core.designsystem.focus.RequestInitialFocusEffect
import app.dodora.dodostream.core.designsystem.focus.screenFocus
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.addons_no_browser
import app.dodora.dodostream.core.designsystem.resources.common_loading
import app.dodora.dodostream.core.designsystem.resources.common_try_again
import app.dodora.dodostream.core.designsystem.resources.connections_about
import app.dodora.dodostream.core.designsystem.resources.connections_connect
import app.dodora.dodostream.core.designsystem.resources.connections_declined
import app.dodora.dodostream.core.designsystem.resources.connections_expired
import app.dodora.dodostream.core.designsystem.resources.connections_new_code
import app.dodora.dodostream.core.designsystem.resources.connections_open
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import app.dodora.dodostream.shared.message.AppMessage
import app.dodora.dodostream.shared.message.AppMessages
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/** The code to enter at the service, for the phone beside a TV or for the browser of this device. Closing it gives up. */
@Composable
internal fun SignInPanel(viewModel: ConnectionsViewModel) {
    val current by viewModel.signIn.collectAsStateWithLifecycle()
    val signIn = current ?: return
    val panel = remember { DodoPanelState() }
    val scope = rememberCoroutineScope()
    LaunchedEffect(signIn.step) {
        if (signIn.step is SignInStep.Connected) {
            panel.hide()
            viewModel.endSignIn()
        }
    }
    val content = remember { FocusRequester() }
    val again = remember { FocusRequester() }
    val hasEnded = signIn.step is SignInStep.Declined || signIn.step is SignInStep.Expired || signIn.step is SignInStep.Failed
    // A TV has no browser worth the name, but whoever holds its remote has a phone.
    val withRemote = LocalInputModeManager.current.inputMode == InputMode.Keyboard && DodoTheme.windowSizeClass.usesNavRail
    DodoPanel(
        onDismissRequest = {
            scope.launch {
                panel.hide()
                viewModel.endSignIn()
            }
        },
        state = panel,
        modifier = Modifier.testTag("sign-in-panel"),
    ) {
        (if (hasEnded) again else content).RequestInitialFocusEffect()
        DodoScreenFocus {
            Column(
                // Until there is a button, the focus must be inside for Back to work.
                Modifier
                    .screenFocus("sign-in", initial = true)
                    .focusRequester(content)
                    .focusable()
                    .fillMaxWidth()
                    // With the remote nothing scrolls: the QR code takes the room that is left.
                    .then(if (withRemote) Modifier else Modifier.verticalScroll(rememberScrollState()))
                    .padding(start = DodoDimens.spacing.l, end = DodoDimens.spacing.l, bottom = DodoDimens.spacing.l),
                verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.m),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(DodoDimens.spacing.m),
                ) {
                    ServiceLogo(signIn.service)
                    DodoText(stringResource(Res.string.connections_connect, signIn.service.name), style = DodoTheme.typography.title)
                }
                when (val step = signIn.step) {
                    is SignInStep.EnterCode -> {
                        if (!signIn.isAgain) {
                            DodoText(
                                stringResource(Res.string.connections_about, signIn.service.name),
                                style = DodoTheme.typography.bodySmall,
                                color = DodoTheme.colors.onSurfaceVariant,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        Code(step, withRemote)
                    }

                    SignInStep.Declined -> {
                        Ended(
                            stringResource(Res.string.connections_declined),
                            stringResource(Res.string.connections_new_code),
                            again,
                            onAgain = { viewModel.startSignIn(signIn.service) },
                        )
                    }

                    SignInStep.Expired -> {
                        Ended(
                            stringResource(Res.string.connections_expired),
                            stringResource(Res.string.connections_new_code),
                            again,
                            onAgain = { viewModel.startSignIn(signIn.service) },
                        )
                    }

                    is SignInStep.Failed -> {
                        Ended(
                            stringResource(step.reason.text(), signIn.service.name),
                            stringResource(Res.string.common_try_again),
                            again,
                            onAgain = { viewModel.startSignIn(signIn.service) },
                        )
                    }

                    SignInStep.Preparing, is SignInStep.Connected -> {
                        LoadingIndicator(stringResource(Res.string.common_loading), Modifier.padding(DodoDimens.spacing.xl))
                    }
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.Code(
    step: SignInStep.EnterCode,
    withRemote: Boolean,
) {
    val address = step.address.substringAfter("://")
    if (withRemote) {
        DodoQrCode(step.quickAddress, Modifier.weight(1f, fill = false))
        DodoText(address, style = DodoTheme.typography.body, color = DodoTheme.colors.onSurfaceVariant)
    }
    DodoText(step.code, style = DodoTheme.typography.pin, modifier = Modifier.testTag("sign-in-code"))
    if (!withRemote) {
        val browser = LocalUriHandler.current
        val messages = koinInject<AppMessages>()
        DodoButton(
            stringResource(Res.string.connections_open, address),
            onClick = {
                try {
                    browser.openUri(step.quickAddress)
                } catch (_: IllegalArgumentException) {
                    messages.show(AppMessage(Res.string.addons_no_browser, isError = true))
                }
            },
            modifier = Modifier.fillMaxWidth().testTag("sign-in-open"),
        )
    }
}

@Composable
private fun ColumnScope.Ended(
    text: String,
    buttonText: String,
    focus: FocusRequester,
    onAgain: () -> Unit,
) {
    DodoText(text, modifier = Modifier.fillMaxWidth())
    DodoButton(buttonText, onClick = onAgain, modifier = Modifier.fillMaxWidth().focusRequester(focus).testTag("sign-in-again"))
}
