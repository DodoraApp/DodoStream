package app.dodora.dodostream.shared.feature.about

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.dodora.dodostream.core.data.update.AppUpdate
import app.dodora.dodostream.core.data.update.AppUpdates
import app.dodora.dodostream.core.data.update.UpdateReminder
import app.dodora.dodostream.core.data.update.UpdateState
import app.dodora.dodostream.core.data.update.waiting
import app.dodora.dodostream.core.designsystem.component.DodoIcon
import app.dodora.dodostream.core.designsystem.component.DodoLinearProgress
import app.dodora.dodostream.core.designsystem.component.DodoListItem
import app.dodora.dodostream.core.designsystem.focus.screenFocus
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.about_update
import app.dodora.dodostream.core.designsystem.resources.about_update_check
import app.dodora.dodostream.core.designsystem.resources.about_update_check_failed
import app.dodora.dodostream.core.designsystem.resources.about_update_failed
import app.dodora.dodostream.core.designsystem.resources.about_update_none
import app.dodora.dodostream.core.designsystem.resources.about_update_progress
import app.dodora.dodostream.core.designsystem.resources.about_update_ready
import app.dodora.dodostream.core.designsystem.resources.about_update_size
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import com.composables.icons.lucide.Download
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.RefreshCw
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/**
 * One row for the whole way to a new version: look, download, install. After a download the installation opens by itself
 * while the user is still here, and never over a film. [onNoInstaller] gets the page of the release instead.
 */
@Composable
internal fun UpdateRow(
    updates: AppUpdates,
    onNoInstaller: (page: String) -> Unit,
) {
    val state by updates.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val reminder = koinInject<UpdateReminder>()
    val waiting = state.waiting
    LaunchedEffect(reminder, waiting) { if (waiting != null) reminder.answered(waiting) }
    var isAwaited by remember { mutableStateOf(false) }
    val install: (AppUpdate) -> Unit = { if (!updates.install()) onNoInstaller(it.page) }
    LaunchedEffect(state) {
        val now = state
        if (now is UpdateState.Ready && isAwaited) {
            isAwaited = false
            install(now.update)
        }
    }
    DodoListItem(
        title = state.title(),
        description = state.description(),
        descriptionIsError = (state as? UpdateState.Available)?.failed == true || (state as? UpdateState.None)?.failed == true,
        onClick = {
            when (val now = state) {
                is UpdateState.None -> {
                    scope.launch { updates.check() }
                }

                is UpdateState.Available -> {
                    isAwaited = true
                    updates.download()
                }

                is UpdateState.Downloading -> {
                    isAwaited = true
                }

                is UpdateState.Ready -> {
                    install(now.update)
                }
            }
        },
        leading = { DodoIcon(if (state is UpdateState.None) Lucide.RefreshCw else Lucide.Download, contentDescription = null) },
        trailing =
            (state as? UpdateState.Downloading)?.let {
                { DodoLinearProgress(it.percent / PERCENT, Modifier.width(DodoDimens.components.rowProgress)) }
            },
        modifier = Modifier.screenFocus("update", initial = true).testTag("about-update"),
    )
}

@Composable
private fun UpdateState.title(): String =
    when (this) {
        is UpdateState.None -> stringResource(Res.string.about_update_check)
        is UpdateState.Available -> stringResource(Res.string.about_update, update.version.toString())
        is UpdateState.Downloading -> stringResource(Res.string.about_update, update.version.toString())
        is UpdateState.Ready -> stringResource(Res.string.about_update_ready, update.version.toString())
    }

@Composable
private fun UpdateState.description(): String =
    when (this) {
        is UpdateState.None -> stringResource(if (failed) Res.string.about_update_check_failed else Res.string.about_update_none)
        is UpdateState.Available -> if (failed) stringResource(Res.string.about_update_failed) else update.size()
        is UpdateState.Downloading -> stringResource(Res.string.about_update_progress, percent)
        is UpdateState.Ready -> update.size()
    }

@Composable
private fun AppUpdate.size(): String = stringResource(Res.string.about_update_size, (bytes / BYTES_PER_MEGABYTE).toInt())

private const val PERCENT = 100f
private const val BYTES_PER_MEGABYTE = 1_000_000
