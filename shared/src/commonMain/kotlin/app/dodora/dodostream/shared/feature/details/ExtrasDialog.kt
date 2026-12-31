package app.dodora.dodostream.shared.feature.details

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import app.dodora.dodostream.core.designsystem.component.DodoDialog
import app.dodora.dodostream.core.designsystem.component.DodoDialogAction
import app.dodora.dodostream.core.designsystem.component.DodoText
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.extras_dialog
import app.dodora.dodostream.core.designsystem.resources.extras_dialog_adds
import app.dodora.dodostream.core.designsystem.resources.extras_dialog_adds_about
import app.dodora.dodostream.core.designsystem.resources.extras_dialog_adds_about_without_similar
import app.dodora.dodostream.core.designsystem.resources.extras_dialog_keeps
import app.dodora.dodostream.core.designsystem.resources.extras_dialog_keeps_about
import app.dodora.dodostream.core.designsystem.resources.extras_dialog_scope
import app.dodora.dodostream.core.designsystem.resources.extras_dialog_sends
import app.dodora.dodostream.core.designsystem.resources.extras_dialog_sends_about
import app.dodora.dodostream.core.designsystem.resources.extras_no
import app.dodora.dodostream.core.designsystem.resources.extras_yes
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Says in full what Trakt gets. Nothing turns Trakt on without it, neither the page of a title nor the settings.
 * Leaving it with Back is no answer.
 */
@Composable
internal fun ExtrasDialog(
    onAnswer: (Boolean) -> Unit,
    onClose: () -> Unit,
    /** The add-ons already list similar titles, so Trakt does not add them. */
    hasSimilar: Boolean = false,
) {
    fun answer(isYes: Boolean) {
        onClose()
        onAnswer(isYes)
    }
    DodoDialog(
        title = stringResource(Res.string.extras_dialog),
        onDismissRequest = onClose,
        confirm = DodoDialogAction(stringResource(Res.string.extras_yes)) { answer(true) },
        modifier = Modifier.testTag("extras-dialog"),
        dismiss = DodoDialogAction(stringResource(Res.string.extras_no)) { answer(false) },
        wide = true,
    ) {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.m)) {
            val adds = if (hasSimilar) Res.string.extras_dialog_adds_about_without_similar else Res.string.extras_dialog_adds_about
            ExtrasTerm(Res.string.extras_dialog_adds, adds)
            ExtrasTerm(Res.string.extras_dialog_sends, Res.string.extras_dialog_sends_about)
            ExtrasTerm(Res.string.extras_dialog_keeps, Res.string.extras_dialog_keeps_about)
            DodoText(
                stringResource(Res.string.extras_dialog_scope),
                style = DodoTheme.typography.bodySmall,
                color = DodoTheme.colors.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ExtrasTerm(
    name: StringResource,
    about: StringResource,
) = Column(verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.xs)) {
    DodoText(stringResource(name), style = DodoTheme.typography.subtitle, color = DodoTheme.colors.onSurface)
    DodoText(stringResource(about), style = DodoTheme.typography.bodySmall, color = DodoTheme.colors.onSurfaceVariant)
}
