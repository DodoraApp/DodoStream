package app.dodora.dodostream.shared.feature.downloads

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.dodora.dodostream.core.designsystem.component.DodoDialog
import app.dodora.dodostream.core.designsystem.component.DodoDialogAction
import app.dodora.dodostream.core.designsystem.component.DodoText
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.download_removed
import app.dodora.dodostream.core.designsystem.resources.download_stopped
import app.dodora.dodostream.core.designsystem.resources.downloads_delete
import app.dodora.dodostream.core.designsystem.resources.downloads_delete_one
import app.dodora.dodostream.core.designsystem.resources.downloads_delete_some
import app.dodora.dodostream.core.designsystem.resources.downloads_keep
import app.dodora.dodostream.core.designsystem.resources.downloads_no_match
import app.dodora.dodostream.core.designsystem.resources.library_episodes
import app.dodora.dodostream.core.designsystem.resources.streams_choose
import app.dodora.dodostream.core.designsystem.resources.update_later
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.download.AfterWatching
import app.dodora.dodostream.core.model.download.Download
import app.dodora.dodostream.shared.message.AppMessage
import app.dodora.dodostream.shared.message.AppMessages
import app.dodora.dodostream.shared.title.PlayTarget
import app.dodora.dodostream.shared.title.episodeText
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/** Asks one thing at a time about the downloads of [profile]. */
@Composable
internal fun DownloadDialogs(
    profile: ProfileId,
    onChooseStream: (PlayTarget) -> Unit,
) {
    val questions = koinInject<DownloadQuestions>()
    val watched by remember(questions, profile) { questions.watched(profile) }.collectAsStateWithLifecycle(null)
    val withoutStream by remember(questions, profile) { questions.withoutStream(profile) }.collectAsStateWithLifecycle(emptyList())
    val files = watched?.files.orEmpty()
    val messages = koinInject<AppMessages>()
    // Of this composable, because the question itself is gone as soon as it is answered.
    val scope = rememberCoroutineScope()
    val delete: (List<Download>) -> Unit = { gone ->
        scope.launch {
            val undo = questions.delete(gone)
            messages.show(AppMessage(Res.string.download_removed, gone.first().title.name, undo = undo::undo))
        }
    }
    // The page of a title has no room for the reason, and the user may be anywhere by then.
    LaunchedEffect(questions, profile, messages) {
        questions.stopped(profile).collect { stopped ->
            val one = stopped.first()
            messages.show(AppMessage(Res.string.download_stopped, one.title.name, one.statusLabel(), isError = true))
        }
    }
    when {
        files.isNotEmpty() -> WatchedFiles(files, watched?.then ?: AfterWatching.Ask, onDelete = delete, onKeep = questions::keep)
        withoutStream.isNotEmpty() -> WithoutStream(withoutStream, questions, onChooseStream)
    }
}

@Composable
private fun WatchedFiles(
    files: List<Download>,
    then: AfterWatching,
    onDelete: (List<Download>) -> Unit,
    onKeep: (List<Download>) -> Unit,
) {
    if (then != AfterWatching.Ask) {
        val currentOnDelete by rememberUpdatedState(onDelete)
        val currentOnKeep by rememberUpdatedState(onKeep)
        LaunchedEffect(files, then) { if (then == AfterWatching.Delete) currentOnDelete(files) else currentOnKeep(files) }
        return
    }
    DodoDialog(
        title =
            if (files.size == 1) {
                stringResource(Res.string.downloads_delete_one)
            } else {
                pluralStringResource(Res.plurals.downloads_delete_some, files.size, files.size)
            },
        onDismissRequest = { onKeep(files) },
        confirm = DodoDialogAction(stringResource(Res.string.downloads_delete)) { onDelete(files) },
        modifier = Modifier.testTag("download-watched"),
        dismiss = DodoDialogAction(stringResource(Res.string.downloads_keep)) { onKeep(files) },
        destructive = true,
    ) {
        DodoText(whatText(files))
    }
}

/** One choice is enough: the other episodes that wait follow it. */
@Composable
private fun WithoutStream(
    episodes: List<Download>,
    questions: DownloadQuestions,
    onChooseStream: (PlayTarget) -> Unit,
) {
    DodoDialog(
        title = stringResource(Res.string.downloads_no_match),
        onDismissRequest = { questions.answered(episodes) },
        confirm =
            DodoDialogAction(stringResource(Res.string.streams_choose)) {
                questions.answered(episodes)
                onChooseStream(episodes.first().target())
            },
        modifier = Modifier.testTag("download-no-match"),
        dismiss = DodoDialogAction(stringResource(Res.string.update_later)) { questions.answered(episodes) },
    ) {
        DodoText(whatText(episodes))
    }
}

/** "Salt & Static · S1 E4 · Ninety Fathoms", or how many episodes there are. */
@Composable
private fun whatText(downloads: List<Download>): String {
    val what =
        if (downloads.size == 1) {
            downloads.single().episode?.let { episodeText(it.season, it.number, it.name) }
        } else {
            pluralStringResource(
                Res.plurals.library_episodes,
                downloads.size,
                downloads.size,
            ).takeIf { downloads.all { it.episode != null } }
        }
    val titles = downloads.map { it.title.name }.distinct().joinToString()
    return listOfNotNull(titles, what).joinToString(" · ")
}
