package app.dodora.dodostream.shared.feature.downloads

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import app.dodora.dodostream.core.data.download.Downloads
import app.dodora.dodostream.core.designsystem.component.DodoMenuItem
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.common_try_again
import app.dodora.dodostream.core.designsystem.resources.download_done
import app.dodora.dodostream.core.designsystem.resources.download_gone
import app.dodora.dodostream.core.designsystem.resources.download_no_connection
import app.dodora.dodostream.core.designsystem.resources.download_no_space
import app.dodora.dodostream.core.designsystem.resources.download_not_savable
import app.dodora.dodostream.core.designsystem.resources.download_pause
import app.dodora.dodostream.core.designsystem.resources.download_paused
import app.dodora.dodostream.core.designsystem.resources.download_percent
import app.dodora.dodostream.core.designsystem.resources.download_remove
import app.dodora.dodostream.core.designsystem.resources.download_removed
import app.dodora.dodostream.core.designsystem.resources.download_resume
import app.dodora.dodostream.core.designsystem.resources.download_running
import app.dodora.dodostream.core.designsystem.resources.download_waiting
import app.dodora.dodostream.core.designsystem.resources.streams_choose
import app.dodora.dodostream.core.designsystem.theme.DodoHeightSizeClass
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import app.dodora.dodostream.core.designsystem.theme.DodoWidthSizeClass
import app.dodora.dodostream.core.model.download.Download
import app.dodora.dodostream.core.model.download.DownloadFailure
import app.dodora.dodostream.core.model.download.DownloadId
import app.dodora.dodostream.core.model.download.DownloadState
import app.dodora.dodostream.shared.message.AppMessage
import app.dodora.dodostream.shared.message.AppMessages
import app.dodora.dodostream.shared.title.PlayTarget
import app.dodora.dodostream.shared.title.playTarget
import app.dodora.dodostream.shared.title.toShownTitle
import com.composables.icons.lucide.ListVideo
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Pause
import com.composables.icons.lucide.Play
import com.composables.icons.lucide.RotateCcw
import com.composables.icons.lucide.Trash2
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/**
 * Whether this window offers downloads: only one that travels with somebody. A tablet stays one when it is turned to its
 * wide side, so its shorter side decides.
 */
@Composable
internal fun offersDownloads(): Boolean {
    val window = DodoTheme.windowSizeClass
    val isSmall = window.width != DodoWidthSizeClass.Expanded || window.height != DodoHeightSizeClass.Expanded
    return koinInject<Downloads>().isSupported && isSmall
}

/** What can be done with downloads that exist already. */
internal class DownloadActions(
    val choose: (Download) -> Unit,
    val pause: (List<DownloadId>) -> Unit,
    val resume: (List<DownloadId>) -> Unit,
    /** The name is for the message. */
    val remove: (name: String, ids: List<DownloadId>) -> Unit,
)

@Composable
internal fun rememberDownloadActions(onChooseStream: (PlayTarget) -> Unit): DownloadActions {
    val downloads = koinInject<Downloads>()
    val messages = koinInject<AppMessages>()
    val scope = rememberCoroutineScope()
    return remember(downloads, messages, scope, onChooseStream) {
        DownloadActions(
            choose = { onChooseStream(it.target()) },
            pause = { scope.launch { downloads.pause(it) } },
            resume = { scope.launch { downloads.resume(it) } },
            remove = { name, ids ->
                scope.launch {
                    val undo = downloads.remove(ids)
                    messages.show(AppMessage(Res.string.download_removed, name, undo = undo::undo))
                }
            },
        )
    }
}

internal fun Download.target(): PlayTarget = playTarget(title.toShownTitle(), title.id, title.defaultVideoId, episode)

/** Whether another stream is the only way to get this one. */
internal val Download.needsStream: Boolean
    get() =
        state == DownloadState.NeedsStream ||
            (state == DownloadState.Failed && (failure == DownloadFailure.Gone || failure == DownloadFailure.NotSavable))

@Composable
internal fun Download.statusText(): String =
    statusResource().let { (text, percent) -> if (percent == null) stringResource(text) else stringResource(text, percent) }

/** Also for a notification, which nothing composes. The number is the percentage in the text. */
internal fun Download.statusResource(): Pair<StringResource, Int?> =
    when (state) {
        DownloadState.NeedsStream -> {
            Res.string.streams_choose to null
        }

        DownloadState.Queued -> {
            Res.string.download_waiting to null
        }

        DownloadState.Running -> {
            progress?.let { Res.string.download_percent to (it * PERCENT).toInt() }
                ?: (Res.string.download_running to null)
        }

        DownloadState.Paused -> {
            Res.string.download_paused to null
        }

        DownloadState.Done -> {
            Res.string.download_done to null
        }

        DownloadState.Failed -> {
            failureText(failure) to null
        }
    }

private fun failureText(failure: DownloadFailure?): StringResource =
    when (failure) {
        DownloadFailure.Storage -> Res.string.download_no_space
        DownloadFailure.Gone -> Res.string.download_gone
        DownloadFailure.NotSavable -> Res.string.download_not_savable
        DownloadFailure.Connection, null -> Res.string.download_no_connection
    }

/** What a menu offers for [download]. */
@Composable
internal fun downloadItems(
    name: String,
    download: Download,
    actions: DownloadActions,
): List<DodoMenuItem> {
    val ids = listOf(download.id)
    val next =
        when {
            download.needsStream -> {
                DodoMenuItem(stringResource(Res.string.streams_choose), { actions.choose(download) }, icon = Lucide.ListVideo)
            }

            download.state == DownloadState.Queued || download.state == DownloadState.Running -> {
                DodoMenuItem(stringResource(Res.string.download_pause), { actions.pause(ids) }, icon = Lucide.Pause)
            }

            download.state == DownloadState.Paused -> {
                DodoMenuItem(stringResource(Res.string.download_resume), { actions.resume(ids) }, icon = Lucide.Play)
            }

            download.state == DownloadState.Failed -> {
                DodoMenuItem(stringResource(Res.string.common_try_again), { actions.resume(ids) }, icon = Lucide.RotateCcw)
            }

            else -> {
                null
            }
        }
    val remove = DodoMenuItem(stringResource(Res.string.download_remove), { actions.remove(name, ids) }, icon = Lucide.Trash2)
    return listOfNotNull(next, remove)
}

private const val PERCENT = 100
