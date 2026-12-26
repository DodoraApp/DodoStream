package app.dodora.dodostream.shared.feature.addons

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import app.dodora.dodostream.core.data.addons.AddonStore
import app.dodora.dodostream.core.data.addons.FoundAddon
import app.dodora.dodostream.core.designsystem.component.DodoAddonLogo
import app.dodora.dodostream.core.designsystem.component.DodoButton
import app.dodora.dodostream.core.designsystem.component.DodoButtonVariant
import app.dodora.dodostream.core.designsystem.component.DodoNotice
import app.dodora.dodostream.core.designsystem.component.DodoPanel
import app.dodora.dodostream.core.designsystem.component.DodoPanelState
import app.dodora.dodostream.core.designsystem.component.DodoText
import app.dodora.dodostream.core.designsystem.focus.DodoScreenFocus
import app.dodora.dodostream.core.designsystem.focus.screenFocus
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.addons_install
import app.dodora.dodostream.core.designsystem.resources.addons_link_title
import app.dodora.dodostream.core.designsystem.resources.addons_no_browser
import app.dodora.dodostream.core.designsystem.resources.addons_p2p_install
import app.dodora.dodostream.core.designsystem.resources.addons_website
import app.dodora.dodostream.core.designsystem.resources.common_cancel
import app.dodora.dodostream.core.designsystem.resources.setup_addon_install
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import app.dodora.dodostream.core.model.offersP2p
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/** Asks whether to install the add-on behind the [link] of a website. */
@Composable
internal fun AddonLinkPanel(
    link: String,
    onInstall: suspend (FoundAddon) -> Unit,
    onClose: () -> Unit,
) {
    val store = koinInject<AddonStore>()
    val scope = rememberCoroutineScope()
    val panel = remember { DodoPanelState() }
    var answer by remember { mutableStateOf<AddonSearch?>(null) }
    var installing by remember { mutableStateOf(false) }
    LaunchedEffect(store, link) { answer = searchAddon(link, store::find) }
    val close: () -> Unit = {
        if (!installing) {
            scope.launch {
                panel.hide()
                onClose()
            }
        }
    }
    DodoPanel(onDismissRequest = close, state = panel, modifier = Modifier.testTag("addon-link")) {
        val problem = answer as? AddonSearch.Problem
        val found = (answer as? AddonSearch.Found)?.addon
        // Other buttons, so the focus starts anew.
        key(problem != null) {
            DodoScreenFocus {
                val spacing = DodoDimens.spacing
                Column(
                    Modifier.fillMaxWidth().padding(start = spacing.l, end = spacing.l, bottom = spacing.l),
                    verticalArrangement = Arrangement.spacedBy(spacing.m),
                ) {
                    if (problem == null) Question(found) else Refusal(problem)
                    if (problem == null && found != null && found.manifest.offersP2p) {
                        DodoNotice(text = stringResource(Res.string.addons_p2p_install))
                    }
                    if (problem == null) {
                        DodoButton(
                            text = stringResource(Res.string.setup_addon_install),
                            onClick = {
                                if (found != null && !installing) {
                                    installing = true
                                    scope.launch {
                                        onInstall(found)
                                        panel.hide()
                                        onClose()
                                    }
                                }
                            },
                            loading = found == null || installing,
                            modifier = Modifier.fillMaxWidth().screenFocus("install", initial = true).testTag("addon-link-install"),
                        )
                    }
                    DodoButton(
                        text = stringResource(Res.string.common_cancel),
                        onClick = close,
                        enabled = !installing,
                        variant = DodoButtonVariant.Secondary,
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .screenFocus("cancel", initial = problem != null && problem.setupPage == null)
                                .testTag("addon-link-cancel"),
                    )
                }
            }
        }
    }
}

@Composable
private fun Question(found: FoundAddon?) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(DodoDimens.spacing.m)) {
        DodoAddonLogo(found?.manifest?.logo)
        Column {
            DodoText(
                text =
                    if (found == null) {
                        stringResource(Res.string.addons_install)
                    } else {
                        stringResource(Res.string.addons_link_title, found.manifest.name)
                    },
                style = DodoTheme.typography.title,
            )
            found?.manifest?.offerStatus()?.text()?.let {
                DodoText(text = it, style = DodoTheme.typography.bodySmall, color = DodoTheme.colors.onSurfaceVariant)
            }
        }
    }
}

/** Why the add-on cannot be installed, and the way to its website when that helps. */
@Composable
private fun Refusal(problem: AddonSearch.Problem) {
    val browser = LocalUriHandler.current
    var hasNoBrowser by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.m)) {
        DodoText(text = stringResource(Res.string.addons_install), style = DodoTheme.typography.title)
        DodoText(
            text = stringResource(if (hasNoBrowser) Res.string.addons_no_browser else problem.text),
            style = DodoTheme.typography.body,
            color = DodoTheme.colors.error,
        )
        problem.setupPage?.let { page ->
            DodoButton(
                text = stringResource(Res.string.addons_website),
                onClick = {
                    try {
                        browser.openUri(page)
                    } catch (_: IllegalArgumentException) {
                        hasNoBrowser = true
                    }
                },
                modifier = Modifier.fillMaxWidth().screenFocus("website", initial = true).testTag("addon-website"),
            )
        }
    }
}
