package app.dodora.dodostream.shared.feature.details

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import app.dodora.dodostream.core.designsystem.component.DodoDownloadButton
import app.dodora.dodostream.core.designsystem.component.DodoMenuAnchor
import app.dodora.dodostream.core.designsystem.component.DodoMenuItem
import app.dodora.dodostream.core.designsystem.focus.screenFocus
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.download_download
import app.dodora.dodostream.core.designsystem.resources.download_episode
import app.dodora.dodostream.core.designsystem.resources.download_remove_season
import app.dodora.dodostream.core.designsystem.resources.download_season
import app.dodora.dodostream.core.model.EpisodeKey
import app.dodora.dodostream.core.model.download.Download
import app.dodora.dodostream.core.model.download.DownloadState
import app.dodora.dodostream.core.model.rules.MainAction
import app.dodora.dodostream.shared.feature.downloads.DownloadActions
import app.dodora.dodostream.shared.feature.downloads.downloadItems
import app.dodora.dodostream.shared.feature.downloads.statusText
import app.dodora.dodostream.shared.title.seasonName
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Trash2
import org.jetbrains.compose.resources.stringResource
import com.composables.icons.lucide.Download as DownloadIcon

/** The downloads of one title, on a window that offers them. */
internal class DetailsDownloads(
    val known: Map<EpisodeKey, Download>,
    val actions: DownloadActions,
    /** Asks for a stream for the first one, which the others follow. */
    val start: (first: EpisodeKey, others: List<EpisodeKey>) -> Unit,
)

/** For a movie the button does it at once; for a series it asks what. Nothing to play means nothing to download. */
@Composable
internal fun DownloadButton(
    state: DetailsState,
    downloads: DetailsDownloads,
) {
    val action = state.action as? MainAction.Play ?: return
    val modifier = Modifier.testTag("details-download").screenFocus("download")
    val name = state.title.name
    if (action.episode == null && state.seasons == null) {
        val download = downloads.known[EpisodeKey.Title]
        val items = download?.let { downloadItems(name, it, downloads.actions) }.orEmpty()
        DodoMenuAnchor(items = items) { openMenu ->
            DodoDownloadButton(
                contentDescription = download?.statusText() ?: stringResource(Res.string.download_download),
                onClick = { if (download == null) downloads.start(EpisodeKey.Title, emptyList()) else openMenu() },
                progress = download?.takeIf { it.state != DownloadState.Done }?.let { it.progress ?: 0f },
                isDone = download?.state == DownloadState.Done,
                modifier = modifier,
            )
        }
        return
    }
    val seasons = state.seasons ?: return
    val items = seasonItems(seasons, downloads, action.episode?.key)
    if (items.isEmpty()) return
    DodoMenuAnchor(items = items) { openMenu ->
        DodoDownloadButton(
            contentDescription = stringResource(Res.string.download_download),
            onClick = openMenu,
            isDone = seasons.downloadable(downloads).isEmpty(),
            modifier = modifier,
        )
    }
}

private fun DetailsSeasons.downloadable(downloads: DetailsDownloads) = episodes.filter { it.isReleased && it.key !in downloads.known }

/** The episode that comes next, the season that is shown, and removing what is there of it. */
@Composable
internal fun seasonItems(
    seasons: DetailsSeasons,
    downloads: DetailsDownloads,
    next: EpisodeKey? = null,
): List<DodoMenuItem> {
    val missing = seasons.downloadable(downloads)
    val here = seasons.episodes.mapNotNull { downloads.known[it.key] }
    val nextEpisode = missing.find { it.key == next }
    val season = nextEpisode?.state?.episode?.season
    val number = nextEpisode?.state?.episode?.number
    val seasonName = seasonName(seasons.selected, seasons.names[seasons.selected])
    return listOfNotNull(
        if (season != null && number != null) {
            DodoMenuItem(
                stringResource(Res.string.download_episode, season, number),
                { downloads.start(nextEpisode.key, emptyList()) },
                icon = Lucide.DownloadIcon,
            )
        } else {
            null
        },
        missing.takeIf { it.isNotEmpty() }?.let { episodes ->
            val first = nextEpisode ?: episodes.first()
            DodoMenuItem(
                stringResource(Res.string.download_season),
                { downloads.start(first.key, episodes.map { it.key } - first.key) },
                icon = Lucide.DownloadIcon,
            )
        },
        here.takeIf { it.isNotEmpty() }?.let { episodes ->
            DodoMenuItem(
                stringResource(Res.string.download_remove_season),
                { downloads.actions.remove(seasonName, episodes.map { it.id }) },
                icon = Lucide.Trash2,
            )
        },
    )
}

/** For the menu of an episode. */
@Composable
internal fun episodeItems(
    name: String,
    episode: DetailsEpisode,
    downloads: DetailsDownloads,
): List<DodoMenuItem> {
    val download = downloads.known[episode.key]
    return when {
        download != null -> {
            downloadItems(name, download, downloads.actions)
        }

        episode.isReleased -> {
            listOf(
                DodoMenuItem(
                    stringResource(Res.string.download_download),
                    { downloads.start(episode.key, emptyList()) },
                    icon = Lucide.DownloadIcon,
                ),
            )
        }

        else -> {
            emptyList()
        }
    }
}
