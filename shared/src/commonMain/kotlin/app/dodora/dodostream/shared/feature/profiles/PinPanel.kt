package app.dodora.dodostream.shared.feature.profiles

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import app.dodora.dodostream.core.data.profile.ProfileStore
import app.dodora.dodostream.core.designsystem.component.DodoButton
import app.dodora.dodostream.core.designsystem.component.DodoButtonVariant
import app.dodora.dodostream.core.designsystem.component.DodoPanel
import app.dodora.dodostream.core.designsystem.component.DodoPanelContent
import app.dodora.dodostream.core.designsystem.component.DodoPanelState
import app.dodora.dodostream.core.designsystem.component.DodoPinPad
import app.dodora.dodostream.core.designsystem.component.DodoText
import app.dodora.dodostream.core.designsystem.focus.DodoScreenFocus
import app.dodora.dodostream.core.designsystem.focus.ProvideFocusScrollMargin
import app.dodora.dodostream.core.designsystem.focus.screenFocus
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.pin_change
import app.dodora.dodostream.core.designsystem.resources.pin_different
import app.dodora.dodostream.core.designsystem.resources.pin_enter
import app.dodora.dodostream.core.designsystem.resources.pin_new
import app.dodora.dodostream.core.designsystem.resources.pin_note
import app.dodora.dodostream.core.designsystem.resources.pin_pause
import app.dodora.dodostream.core.designsystem.resources.pin_remove
import app.dodora.dodostream.core.designsystem.resources.pin_repeat
import app.dodora.dodostream.core.designsystem.resources.pin_wrong
import app.dodora.dodostream.core.designsystem.resources.profile_delete
import app.dodora.dodostream.core.designsystem.resources.profile_pin
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import app.dodora.dodostream.core.model.profile.Pin
import app.dodora.dodostream.core.model.profile.PinCheck
import app.dodora.dodostream.core.model.profile.Profile
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * Asks for the PIN of [profile]. [check] says whether it is right; the panel then closes, with [onRight] before [onClose].
 * With [onDelete] the panel offers to delete the profile, for a PIN nobody remembers; it closes the same way.
 */
@Composable
internal fun EnterPinPanel(
    profile: Profile,
    check: suspend (pin: String) -> PinCheck,
    onRight: () -> Unit,
    onClose: () -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    PinPanel(onClose) { close ->
        DodoScreenFocus {
            EnterPin(profile, check, onRight = { close(onRight) }, onDelete = onDelete?.let { { close(it) } })
        }
    }
}

private enum class PinStep { Enter, Options, Choose }

/** Sets a PIN for [profile]. When there is one, it is asked for first and can then be changed or removed. */
@Composable
internal fun PinSettingsPanel(
    profile: Profile,
    onClose: () -> Unit,
) {
    val store = koinInject<ProfileStore>()
    val scope = rememberCoroutineScope()
    var step by remember { mutableStateOf(if (profile.locked) PinStep.Enter else PinStep.Choose) }
    PinPanel(onClose) { close ->
        val save: (String?) -> Unit = { pin ->
            scope.launch {
                store.setPin(profile.id, pin)
                close {}
            }
        }
        key(step) {
            DodoScreenFocus {
                when (step) {
                    PinStep.Enter -> {
                        EnterPin(profile, check = { store.checkPin(profile.id, it) }, onRight = { step = PinStep.Options })
                    }

                    PinStep.Options -> {
                        DodoPanelContent(title = stringResource(Res.string.profile_pin)) {
                            DodoButton(
                                text = stringResource(Res.string.pin_change),
                                onClick = { step = PinStep.Choose },
                                modifier = Modifier.screenFocus("change", initial = true).testTag("pin-change"),
                            )
                            DodoButton(
                                text = stringResource(Res.string.pin_remove),
                                onClick = { save(null) },
                                variant = DodoButtonVariant.Secondary,
                                modifier = Modifier.screenFocus("remove").testTag("pin-remove"),
                            )
                        }
                    }

                    PinStep.Choose -> {
                        ChoosePin(onChoose = save)
                    }
                }
            }
        }
    }
}

@Composable
private fun PinPanel(
    onClose: () -> Unit,
    content: @Composable (close: (then: () -> Unit) -> Unit) -> Unit,
) {
    val panel = remember { DodoPanelState() }
    val scope = rememberCoroutineScope()
    val close: (() -> Unit) -> Unit = { then ->
        scope.launch {
            panel.hide()
            then()
            onClose()
        }
    }
    DodoPanel(onDismissRequest = { close {} }, state = panel, modifier = Modifier.testTag("pin-panel")) { content(close) }
}

@Composable
private fun EnterPin(
    profile: Profile,
    check: suspend (String) -> PinCheck,
    onRight: () -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    val store = koinInject<ProfileStore>()
    var pause by remember { mutableStateOf(Duration.ZERO) }
    var isWrong by remember { mutableStateOf(false) }
    // Closing the panel does not shorten the pause.
    LaunchedEffect(store, profile.id) { pause = store.pinPause(profile.id) }
    LaunchedEffect(pause) {
        if (pause > Duration.ZERO) {
            delay(1.seconds)
            pause = (pause - 1.seconds).coerceAtLeast(Duration.ZERO)
        }
    }
    PinEntry(
        title = stringResource(Res.string.pin_enter, profile.name),
        error =
            when {
                pause > Duration.ZERO -> stringResource(Res.string.pin_pause, pause.toClock())
                isWrong -> stringResource(Res.string.pin_wrong)
                else -> null
            },
        accepts = pause == Duration.ZERO,
        onPin = { pin ->
            when (val result = check(pin)) {
                PinCheck.Right -> {
                    onRight()
                }

                is PinCheck.Wrong -> {
                    isWrong = true
                    pause = result.pause
                }
            }
        },
        onDelete = onDelete,
    )
}

@Composable
private fun ChoosePin(onChoose: (String) -> Unit) {
    var first by remember { mutableStateOf<String?>(null) }
    var isDifferent by remember { mutableStateOf(false) }
    PinEntry(
        title = stringResource(if (first == null) Res.string.pin_new else Res.string.pin_repeat),
        text = stringResource(Res.string.pin_note),
        error = if (isDifferent) stringResource(Res.string.pin_different) else null,
        accepts = true,
        onPin = { pin ->
            isDifferent = first != null && first != pin
            when (first) {
                null -> first = pin
                pin -> onChoose(pin)
                else -> first = null
            }
        },
    )
}

/** Collects the digits. The last one hands over the PIN and empties the dots. */
@Composable
private fun PinEntry(
    title: String,
    error: String?,
    accepts: Boolean,
    onPin: suspend (String) -> Unit,
    text: String? = null,
    onDelete: (() -> Unit)? = null,
) {
    val scope = rememberCoroutineScope()
    // Never saved: it would outlive the app in the state Android keeps.
    var entered by remember { mutableStateOf("") }
    val spacing = DodoDimens.spacing
    val colors = DodoTheme.colors
    ProvideFocusScrollMargin {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(start = spacing.l, end = spacing.l, bottom = spacing.l),
            verticalArrangement = Arrangement.spacedBy(spacing.s),
        ) {
            DodoText(text = title, style = DodoTheme.typography.title)
            if (text != null) DodoText(text = text, style = DodoTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            // Keeps its line, so the keys stay in place.
            DodoText(
                text = error.orEmpty(),
                style = DodoTheme.typography.bodySmall,
                color = colors.error,
                modifier = Modifier.testTag("pin-error"),
            )
            DodoPinPad(
                entered = entered.length,
                length = Pin.LENGTH,
                onDigit = { digit ->
                    // A full PIN is being checked.
                    if (accepts && entered.length < Pin.LENGTH) {
                        entered += digit
                        if (entered.length == Pin.LENGTH) {
                            scope.launch {
                                onPin(entered)
                                entered = ""
                            }
                        }
                    }
                },
                onDelete = { if (entered.length < Pin.LENGTH) entered = entered.dropLast(1) },
            )
            if (onDelete != null) {
                DodoButton(
                    text = stringResource(Res.string.profile_delete),
                    onClick = onDelete,
                    variant = DodoButtonVariant.Tertiary,
                    modifier =
                        Modifier
                            .align(Alignment.CenterHorizontally)
                            .screenFocus("delete-profile")
                            .testTag("pin-delete-profile"),
                )
            }
        }
    }
}

/** Such as `1:05`. */
private fun Duration.toClock(): String = toComponents { minutes, seconds, _ -> "$minutes:${seconds.toString().padStart(2, '0')}" }
