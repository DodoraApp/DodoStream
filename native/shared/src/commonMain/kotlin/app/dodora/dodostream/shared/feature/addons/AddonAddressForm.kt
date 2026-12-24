package app.dodora.dodostream.shared.feature.addons

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import app.dodora.dodostream.core.data.addons.FoundAddon
import app.dodora.dodostream.core.data.request.RequestError
import app.dodora.dodostream.core.designsystem.component.DodoButton
import app.dodora.dodostream.core.designsystem.component.DodoButtonVariant
import app.dodora.dodostream.core.designsystem.component.DodoTextField
import app.dodora.dodostream.core.designsystem.focus.screenFocus
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.addons_no_browser
import app.dodora.dodostream.core.designsystem.resources.addons_website
import app.dodora.dodostream.core.designsystem.resources.setup_addon_failed
import app.dodora.dodostream.core.designsystem.resources.setup_addon_field
import app.dodora.dodostream.core.designsystem.resources.setup_addon_home_network
import app.dodora.dodostream.core.designsystem.resources.setup_addon_needs_setup
import app.dodora.dodostream.core.designsystem.resources.setup_addon_offline
import app.dodora.dodostream.core.designsystem.resources.setup_addon_skip
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import app.dodora.dodostream.core.model.setupPage
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * The address of an add-on and the button that adds it. [onFind] gets an add-on that answered and is ready to use; the
 * button stays busy, since the form then closes. The page where an
 * add-on is set up is offered as soon as an address turns out to need it.
 */
@Composable
internal fun AddonAddressForm(
    find: suspend (address: String) -> FoundAddon,
    confirm: String,
    onFind: (FoundAddon) -> Unit,
    modifier: Modifier = Modifier,
    onSkip: (() -> Unit)? = null,
) {
    val scope = rememberCoroutineScope()
    val browser = LocalUriHandler.current
    val field = rememberTextFieldState()
    val addFocus = remember { FocusRequester() }
    val hasText by remember { derivedStateOf { field.text.isNotBlank() } }
    var check by remember { mutableStateOf<Job?>(null) }
    var error by remember { mutableStateOf<StringResource?>(null) }
    var page by remember { mutableStateOf<String?>(null) }
    // Typing takes the error away and gives up on the old address.
    LaunchedEffect(field) {
        snapshotFlow { field.text.toString() }.drop(1).collect {
            error = null
            check?.cancel()
            check = null
        }
    }
    val add = {
        if (hasText && check == null) {
            error = null
            check =
                scope.launch {
                    try {
                        val addon = find(field.text.toString())
                        if (addon.needsSetup) {
                            error = Res.string.setup_addon_needs_setup
                            page = setupPage(addon.url)
                            check = null
                        } else {
                            onFind(addon)
                        }
                    } catch (failure: RequestError) {
                        error = failure.text
                        check = null
                    }
                }
        }
    }
    val addButton: @Composable (Modifier) -> Unit = { buttonModifier ->
        DodoButton(
            text = confirm,
            onClick = add,
            enabled = hasText,
            loading = check != null,
            modifier = buttonModifier.fillMaxWidth().focusRequester(addFocus).screenFocus("add").testTag("setup-addon-add"),
        )
    }
    val skipButton: @Composable (Modifier) -> Unit = { buttonModifier ->
        DodoButton(
            text = stringResource(Res.string.setup_addon_skip),
            onClick = {
                check?.cancel()
                onSkip?.invoke()
            },
            variant = DodoButtonVariant.Secondary,
            modifier = buttonModifier.fillMaxWidth().screenFocus("skip").testTag("setup-addon-skip"),
        )
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.m)) {
        DodoTextField(
            state = field,
            placeholder = stringResource(Res.string.setup_addon_field),
            supportingText = error?.let { stringResource(it) },
            isError = error != null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
            onSubmit = add,
            modifier =
                Modifier
                    // Both buttons are equally near.
                    .focusProperties { if (hasText) down = addFocus }
                    .screenFocus("address", initial = true)
                    .testTag("setup-addon-address"),
        )
        page?.let { url ->
            DodoButton(
                text = stringResource(Res.string.addons_website),
                onClick = {
                    try {
                        browser.openUri(url)
                    } catch (_: IllegalArgumentException) {
                        error = Res.string.addons_no_browser
                    }
                },
                variant = DodoButtonVariant.Secondary,
                modifier = Modifier.fillMaxWidth().screenFocus("website").testTag("addon-website"),
            )
        }
        when {
            onSkip == null -> {
                addButton(Modifier)
            }

            DodoTheme.windowSizeClass.usesCompactCards -> {
                Column(verticalArrangement = Arrangement.spacedBy(DodoDimens.components.controlGap)) {
                    addButton(Modifier)
                    skipButton(Modifier)
                }
            }

            else -> {
                Row(horizontalArrangement = Arrangement.spacedBy(DodoDimens.components.controlGap)) {
                    addButton(Modifier.weight(1f))
                    skipButton(Modifier.weight(1f))
                }
            }
        }
    }
}

private val RequestError.text
    get() =
        when (reason) {
            RequestError.Reason.Offline -> Res.string.setup_addon_offline
            RequestError.Reason.HomeNetworkForbidden -> Res.string.setup_addon_home_network
            else -> Res.string.setup_addon_failed
        }
