package app.dodora.dodostream.shared.feature.downloads

import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.downloads_finished
import app.dodora.dodostream.core.designsystem.resources.downloads_left
import app.dodora.dodostream.core.designsystem.resources.downloads_title
import app.dodora.dodostream.core.designsystem.resources.library_episode
import app.dodora.dodostream.core.model.download.Download
import app.dodora.dodostream.core.model.download.DownloadId
import app.dodora.dodostream.core.model.download.DownloadState
import org.jetbrains.compose.resources.getString

/** What the system shows while the app may be closed. */
class DownloadNotice(
    val title: String,
    val text: String,
    /** From 0 to 1, or null if it has ended. */
    val progress: Float? = null,
)

/** Puts one run of the queue into words. It remembers what came by, so that what is finished still counts. */
class DownloadNotices {
    private val seen = mutableSetOf<DownloadId>()

    /** Null while nothing is on its way. */
    suspend fun underWay(downloads: List<Download>): DownloadNotice? {
        val open = downloads.filter { it.isOnItsWay }
        seen += open.map { it.id }
        val ours = downloads.filter { it.id in seen }
        val only = ours.singleOrNull()
        return when {
            open.isEmpty() -> {
                null
            }

            only != null -> {
                DownloadNotice(
                    only.title.name,
                    listOfNotNull(only.episodeLabel(), only.statusLabel()).joinToString(" · "),
                    only.progress ?: 0f,
                )
            }

            else -> {
                val done = ours.sumOf { if (it.isOnItsWay) (it.progress ?: 0f).toDouble() else 1.0 }
                DownloadNotice(
                    title = getString(Res.string.downloads_title),
                    text = getString(Res.string.downloads_left, open.size),
                    progress = (done / ours.size).toFloat(),
                )
            }
        }
    }

    /** Null if nothing came to an end, for example because the user paused or removed it. */
    suspend fun ended(downloads: List<Download>): DownloadNotice? {
        val ours = downloads.filter { it.id in seen && (it.state == DownloadState.Done || it.wantsAttention) }
        // What needs the user goes first, because the rest is as expected.
        val told = ours.filter { it.wantsAttention }.ifEmpty { ours }
        val first = told.firstOrNull() ?: return null
        return when {
            told.size == 1 -> {
                DownloadNotice(first.title.name, listOfNotNull(first.episodeLabel(), first.statusLabel()).joinToString(" · "))
            }

            first.wantsAttention -> {
                DownloadNotice(getString(Res.string.downloads_title), first.statusLabel())
            }

            else -> {
                DownloadNotice(getString(Res.string.downloads_title), getString(Res.string.downloads_finished, told.size))
            }
        }
    }
}

private val Download.isOnItsWay get() = state == DownloadState.Queued || state == DownloadState.Running
private val Download.wantsAttention get() = state == DownloadState.Failed || state == DownloadState.NeedsStream

private suspend fun Download.episodeLabel(): String? {
    val season = episode?.season ?: return null
    val number = episode?.number ?: return null
    return getString(Res.string.library_episode, season, number)
}

internal suspend fun Download.statusLabel(): String =
    statusResource().let { (text, percent) -> if (percent == null) getString(text) else getString(text, percent) }
