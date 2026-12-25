package app.dodora.dodostream.shared.feature.library

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.dodora.dodostream.core.designsystem.component.DodoLoadContent
import app.dodora.dodostream.core.designsystem.component.DodoLoadState
import app.dodora.dodostream.core.designsystem.component.DodoMediaListItem
import app.dodora.dodostream.core.designsystem.component.DodoMenuAnchor
import app.dodora.dodostream.core.designsystem.component.DodoMenuItem
import app.dodora.dodostream.core.designsystem.component.DodoMessageState
import app.dodora.dodostream.core.designsystem.component.DodoNotice
import app.dodora.dodostream.core.designsystem.component.DodoOverflowMenu
import app.dodora.dodostream.core.designsystem.component.DodoScrollAwayState
import app.dodora.dodostream.core.designsystem.component.DodoTimeline
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.common_more_options
import app.dodora.dodostream.core.designsystem.resources.common_try_again
import app.dodora.dodostream.core.designsystem.resources.download_no_space
import app.dodora.dodostream.core.designsystem.resources.download_paused
import app.dodora.dodostream.core.designsystem.resources.download_remove_season
import app.dodora.dodostream.core.designsystem.resources.downloads_empty
import app.dodora.dodostream.core.designsystem.resources.downloads_left
import app.dodora.dodostream.core.designsystem.resources.downloads_missing
import app.dodora.dodostream.core.designsystem.resources.downloads_mobile_data
import app.dodora.dodostream.core.designsystem.resources.downloads_pause_all
import app.dodora.dodostream.core.designsystem.resources.downloads_resume_all
import app.dodora.dodostream.core.designsystem.resources.downloads_waiting_connection
import app.dodora.dodostream.core.designsystem.resources.downloads_waiting_wifi
import app.dodora.dodostream.core.designsystem.resources.library_episodes
import app.dodora.dodostream.core.designsystem.resources.title_details
import app.dodora.dodostream.core.designsystem.resources.title_play
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.model.download.Download
import app.dodora.dodostream.core.model.download.DownloadFailure
import app.dodora.dodostream.core.model.download.DownloadState
import app.dodora.dodostream.shared.feature.downloads.DownloadActions
import app.dodora.dodostream.shared.feature.downloads.downloadItems
import app.dodora.dodostream.shared.feature.downloads.needsStream
import app.dodora.dodostream.shared.feature.downloads.sizeText
import app.dodora.dodostream.shared.feature.downloads.statusText
import app.dodora.dodostream.shared.feature.downloads.target
import app.dodora.dodostream.shared.title.PlayTarget
import app.dodora.dodostream.shared.title.ShownTitle
import app.dodora.dodostream.shared.title.episodeText
import com.composables.icons.lucide.HardDrive
import com.composables.icons.lucide.Info
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Pause
import com.composables.icons.lucide.Play
import com.composables.icons.lucide.Trash2
import com.composables.icons.lucide.WifiOff
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import com.composables.icons.lucide.Download as DownloadIcon

/** What the page can do beyond the downloads themselves. */
internal class DownloadsPageActions(
    val open: (ShownTitle) -> Unit,
    val play: (PlayTarget) -> Unit,
    val browse: () -> Unit,
    val downloads: DownloadActions,
)

internal val Download.isOpen get() = state == DownloadState.Queued || state == DownloadState.Running

/** What waits for the user and can go on without another choice. */
internal val Download.canResume get() = state == DownloadState.Paused || (state == DownloadState.Failed && !needsStream)

/** Stops or goes on with all of [downloads]. */
@Composable
private fun queueItems(
    downloads: List<Download>,
    actions: DownloadActions,
): List<DodoMenuItem> {
    val open = downloads.filter { it.isOpen }.map { it.id }
    val stopped = downloads.filter { it.canResume }.map { it.id }
    return listOfNotNull(
        open.takeIf { it.isNotEmpty() }?.let {
            DodoMenuItem(stringResource(Res.string.downloads_pause_all), { actions.pause(it) }, icon = Lucide.Pause)
        },
        stopped.takeIf { it.isNotEmpty() }?.let {
            DodoMenuItem(stringResource(Res.string.downloads_resume_all), { actions.resume(it) }, icon = Lucide.Play)
        },
    )
}

@Composable
internal fun DownloadsPage(
    viewModel: DownloadsViewModel,
    actions: DownloadsPageActions,
    scroll: DodoScrollAwayState,
    contentPadding: PaddingValues,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val shown = state
    DodoLoadContent(
        state =
            when {
                shown == null -> DodoLoadState.Loading
                shown.rows.isEmpty() -> DodoLoadState.Empty
                else -> DodoLoadState.Ready(shown)
            },
        onRetry = {},
        // The database answers before a skeleton would show.
        loading = {},
        empty = {
            Box(Modifier.padding(contentPadding)) {
                DodoMessageState(
                    icon = Lucide.DownloadIcon,
                    title = stringResource(Res.string.downloads_empty),
                    action = { BrowseButton(actions.browse) },
                )
            }
        },
        modifier = Modifier.fillMaxSize(),
    ) { ready ->
        val list = rememberLazyListState()
        scroll.Follow(list)
        DodoTimeline(
            items = ready.rows,
            key = { it.key },
            isHeading = { it is DownloadRow.Hint },
            focusId = "downloads",
            state = list,
            contentPadding = contentPadding,
            initialFocus = true,
            onEndNear = {},
            modifier = Modifier.testTag("downloads"),
        ) { row ->
            when (row) {
                is DownloadRow.Hint -> Hint(row.queue, ready.downloads, actions.downloads, viewModel::useMobileData)
                is DownloadRow.Single -> DownloadItem(row, actions)
                is DownloadRow.Group -> GroupItem(row, actions, onToggle = { viewModel.toggle(row.key) })
            }
        }
    }
}

/** Says how the whole queue stands, and offers the next step if there is one. */
@Composable
private fun Hint(
    queue: QueueState,
    downloads: List<Download>,
    actions: DownloadActions,
    onUseMobileData: () -> Unit,
) {
    val modifier = Modifier.testTag("downloads-hint")
    when (queue) {
        QueueState.NoConnection -> {
            DodoNotice(stringResource(Res.string.downloads_waiting_connection), modifier, icon = Lucide.WifiOff)
        }

        QueueState.NoWifi -> {
            DodoNotice(
                text = stringResource(Res.string.downloads_waiting_wifi),
                modifier = modifier,
                icon = Lucide.WifiOff,
                actionLabel = stringResource(Res.string.downloads_mobile_data),
                onRetry = onUseMobileData,
            )
        }

        is QueueState.NoSpace -> {
            val full = downloads.filter { it.failure == DownloadFailure.Storage && it.state == DownloadState.Failed }
            DodoNotice(
                text =
                    if (queue.missingBytes > 0) {
                        stringResource(Res.string.downloads_missing, sizeText(queue.missingBytes, roundUp = true))
                    } else {
                        stringResource(Res.string.download_no_space)
                    },
                modifier = modifier,
                icon = Lucide.HardDrive,
                actionLabel = stringResource(Res.string.common_try_again),
                onRetry = { actions.resume(full.map { it.id }) },
            )
        }

        is QueueState.Running -> {
            DodoNotice(
                text = stringResource(Res.string.downloads_left, queue.count),
                modifier = modifier,
                icon = Lucide.DownloadIcon,
                actionLabel = stringResource(Res.string.downloads_pause_all),
                onRetry = { actions.pause(downloads.filter { it.isOpen }.map { it.id }) },
            )
        }

        QueueState.Paused -> {
            DodoNotice(
                text = stringResource(Res.string.download_paused),
                modifier = modifier,
                icon = Lucide.Pause,
                actionLabel = stringResource(Res.string.downloads_resume_all),
                onRetry = { actions.resume(downloads.filter { it.canResume }.map { it.id }) },
            )
        }
    }
}

@Composable
private fun DownloadItem(
    row: DownloadRow.Single,
    actions: DownloadsPageActions,
) {
    val download = row.download
    val isDone = download.state == DownloadState.Done
    val episode = download.episode?.let { episodeText(it.season, it.number, it.name) }
    val status = if (isDone) sizeText(download.bytesDone) else download.statusText()
    val label = if (row.isInGroup && episode != null) episode else row.title.name
    val ownEpisode = episode.takeIf { !row.isInGroup }
    val menu =
        listOfNotNull(
            if (isDone) {
                DodoMenuItem(stringResource(Res.string.title_play), { actions.play(download.target()) }, icon = Lucide.Play)
            } else {
                null
            },
            DodoMenuItem(stringResource(Res.string.title_details), { actions.open(row.title) }, icon = Lucide.Info),
        ).plus(downloadItems(label, download, actions.downloads))
    DodoMenuAnchor(items = menu, modifier = if (row.isInGroup) Modifier.padding(start = DodoDimens.spacing.l) else Modifier) { openMenu ->
        DodoMediaListItem(
            imageUrl = row.imageUrl,
            title = label,
            meta = ownEpisode ?: status,
            time = status.takeIf { ownEpisode != null },
            progress = download.progress?.takeIf { !isDone && it > 0 },
            onClick = {
                when {
                    isDone -> actions.play(download.target())
                    download.needsStream -> actions.downloads.choose(download)
                    else -> openMenu()
                }
            },
            onLongClick = openMenu,
            action = { DodoOverflowMenu(menu, stringResource(Res.string.common_more_options)) },
            modifier = Modifier.testTag(row.key),
        )
    }
}

@Composable
private fun GroupItem(
    row: DownloadRow.Group,
    actions: DownloadsPageActions,
    onToggle: () -> Unit,
) {
    val open = row.downloads.count { it.isOpen }
    // What stands still and needs somebody counts more than what goes on by itself.
    val stuck = row.downloads.firstOrNull { it.state == DownloadState.NeedsStream || it.state == DownloadState.Failed }
    val status =
        when {
            stuck != null -> stuck.statusText()
            open > 0 -> stringResource(Res.string.downloads_left, open)
            else -> sizeText(row.downloads.sumOf { it.bytesDone })
        }
    val menu =
        queueItems(row.downloads, actions.downloads) +
            DodoMenuItem(stringResource(Res.string.title_details), { actions.open(row.title) }, icon = Lucide.Info) +
            DodoMenuItem(
                stringResource(Res.string.download_remove_season),
                { actions.downloads.remove(row.title.name, row.downloads.map { it.id }) },
                icon = Lucide.Trash2,
            )
    DodoMenuAnchor(items = menu) { openMenu ->
        DodoMediaListItem(
            imageUrl = row.imageUrl,
            title = row.title.name,
            meta = pluralStringResource(Res.plurals.library_episodes, row.downloads.size, row.downloads.size),
            time = status,
            isOpen = row.isOpen,
            onClick = onToggle,
            onLongClick = openMenu,
            action = { DodoOverflowMenu(menu, stringResource(Res.string.common_more_options)) },
            modifier = Modifier.testTag(row.key),
        )
    }
}
