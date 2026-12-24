package app.dodora.dodostream.shared.feature.about

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import app.dodora.dodostream.core.designsystem.component.DodoListItem
import app.dodora.dodostream.core.designsystem.component.DodoTextPanel
import app.dodora.dodostream.core.designsystem.focus.screenFocus
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.about_licenses
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.shared.feature.settings.SettingsPage
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/** Every licence in the app with what is under it. A press shows its text. */
@Composable
internal fun LicensesPage(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val licenses = koinInject<Licenses>()
    val uses by produceState<List<LicenseUse>?>(null) { value = licenses.uses() }
    var open by rememberSaveable { mutableStateOf<License?>(null) }
    val shown = uses ?: return
    SettingsPage(stringResource(Res.string.about_licenses), onBack, modifier.testTag("licenses-page")) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = DodoDimens.spacing.m),
            verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.s),
        ) {
            shown.forEachIndexed { index, use ->
                DodoListItem(
                    title = use.license.title,
                    description = use.names.joinToString(),
                    onClick = { open = use.license },
                    modifier = Modifier.screenFocus(use.license.name, initial = index == 0).testTag("license-${use.license.name}"),
                )
            }
        }
    }
    val use = shown.firstOrNull { it.license == open } ?: return
    val text by produceState<String?>(null, use) { value = licenses.text(use.license) }
    text?.let { DodoTextPanel(use.license.title, use.names.joinToString() + "\n\n" + it, onClose = { open = null }) }
}
