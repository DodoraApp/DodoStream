package app.dodora.dodostream.shared.feature.about

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.dodora.dodostream.core.data.update.UpdateReminder
import app.dodora.dodostream.core.designsystem.component.DodoDialog
import app.dodora.dodostream.core.designsystem.component.DodoDialogAction
import app.dodora.dodostream.core.designsystem.component.DodoText
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.settings_update_available
import app.dodora.dodostream.core.designsystem.resources.update_later
import app.dodora.dodostream.core.designsystem.resources.update_open_settings
import app.dodora.dodostream.core.designsystem.resources.update_version
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/** Speaks of an update when the app opens. Closing it any way means later. */
@Composable
internal fun UpdateDialog(onOpenSettings: () -> Unit) {
    val reminder = koinInject<UpdateReminder>()
    val scope = rememberCoroutineScope()
    val due by reminder.due.collectAsStateWithLifecycle(null)
    val update = due ?: return
    val answer: () -> Unit = { scope.launch { reminder.answered(update) } }
    DodoDialog(
        title = stringResource(Res.string.settings_update_available),
        onDismissRequest = answer,
        confirm =
            DodoDialogAction(stringResource(Res.string.update_open_settings)) {
                answer()
                onOpenSettings()
            },
        modifier = Modifier.testTag("update-dialog"),
        dismiss = DodoDialogAction(stringResource(Res.string.update_later), answer),
    ) {
        DodoText(stringResource(Res.string.update_version, update.version.toString()))
    }
}
