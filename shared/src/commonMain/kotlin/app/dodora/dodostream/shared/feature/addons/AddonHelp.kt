package app.dodora.dodostream.shared.feature.addons

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import app.dodora.dodostream.core.designsystem.component.DodoAvatar
import app.dodora.dodostream.core.designsystem.component.DodoButton
import app.dodora.dodostream.core.designsystem.component.DodoPanel
import app.dodora.dodostream.core.designsystem.component.DodoPanelState
import app.dodora.dodostream.core.designsystem.component.DodoText
import app.dodora.dodostream.core.designsystem.focus.DodoScreenFocus
import app.dodora.dodostream.core.designsystem.focus.ProvideFocusScrollMargin
import app.dodora.dodostream.core.designsystem.focus.screenFocus
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.addons_help
import app.dodora.dodostream.core.designsystem.resources.addons_help_copy
import app.dodora.dodostream.core.designsystem.resources.addons_help_copy_text
import app.dodora.dodostream.core.designsystem.resources.addons_help_find
import app.dodora.dodostream.core.designsystem.resources.addons_help_find_text
import app.dodora.dodostream.core.designsystem.resources.addons_help_need
import app.dodora.dodostream.core.designsystem.resources.addons_help_note
import app.dodora.dodostream.core.designsystem.resources.addons_help_paste
import app.dodora.dodostream.core.designsystem.resources.addons_help_paste_text
import app.dodora.dodostream.core.designsystem.resources.avatar_done
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import com.composables.icons.lucide.ClipboardPaste
import com.composables.icons.lucide.Copy
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Search
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** The way to an add-on, for whoever has never heard of them. The page on the phone shows the same. */
internal enum class AddonHelpStep(
    val icon: ImageVector,
    val title: StringResource,
    val text: StringResource,
) {
    Find(Lucide.Search, Res.string.addons_help_find, Res.string.addons_help_find_text),
    Copy(Lucide.Copy, Res.string.addons_help_copy, Res.string.addons_help_copy_text),
    Paste(Lucide.ClipboardPaste, Res.string.addons_help_paste, Res.string.addons_help_paste_text),
}

@Composable
internal fun AddonHelpPanel(onClose: () -> Unit) {
    val spacing = DodoDimens.spacing
    val typography = DodoTheme.typography
    val quiet = DodoTheme.colors.onSurfaceVariant
    val scope = rememberCoroutineScope()
    val panel = remember { DodoPanelState() }
    val close: () -> Unit = {
        scope.launch {
            panel.hide()
            onClose()
        }
    }
    DodoPanel(onDismissRequest = close, state = panel, modifier = Modifier.testTag("addon-help")) {
        DodoScreenFocus {
            ProvideFocusScrollMargin {
                Column(
                    Modifier.verticalScroll(rememberScrollState()).padding(start = spacing.l, end = spacing.l, bottom = spacing.l),
                    verticalArrangement = Arrangement.spacedBy(spacing.m),
                ) {
                    Column {
                        DodoText(text = stringResource(Res.string.addons_help), style = typography.title)
                        DodoText(
                            text = stringResource(Res.string.addons_help_need),
                            style = typography.bodySmall,
                            color = DodoTheme.colors.onSurface,
                        )
                    }
                    AddonHelpStep.entries.forEach { step ->
                        Row(horizontalArrangement = Arrangement.spacedBy(spacing.m)) {
                            DodoAvatar(icon = step.icon, contentDescription = null, size = DodoDimens.addons.logo)
                            Column {
                                DodoText(text = stringResource(step.title), style = typography.label)
                                DodoText(text = stringResource(step.text), style = typography.bodySmall, color = quiet)
                            }
                        }
                    }
                    DodoText(text = stringResource(Res.string.addons_help_note), style = typography.bodySmall, color = quiet)
                    DodoButton(
                        text = stringResource(Res.string.avatar_done),
                        onClick = close,
                        modifier = Modifier.fillMaxWidth().screenFocus("done", initial = true).testTag("addon-help-done"),
                    )
                }
            }
        }
    }
}
