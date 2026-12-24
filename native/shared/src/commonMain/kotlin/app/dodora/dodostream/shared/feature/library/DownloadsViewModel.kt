package app.dodora.dodostream.shared.feature.library

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.dodora.dodostream.core.data.download.Downloads
import app.dodora.dodostream.core.data.platform.Connectivity
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.download.Download
import app.dodora.dodostream.core.model.download.DownloadFailure
import app.dodora.dodostream.core.model.download.DownloadState
import app.dodora.dodostream.shared.artwork.libraryArtwork
import app.dodora.dodostream.shared.title.ShownTitle
import app.dodora.dodostream.shared.title.toShownTitle
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** How all that still has to come stands. */
@Immutable
internal sealed interface QueueState {
    data object NoConnection : QueueState

    /** There is a network, but it costs. */
    data object NoWifi : QueueState

    data class NoSpace(
        val missingBytes: Long,
    ) : QueueState

    data class Running(
        val count: Int,
    ) : QueueState

    data object Paused : QueueState
}

/** A line of the page. */
@Immutable
internal sealed interface DownloadRow {
    val key: String

    data class Hint(
        val queue: QueueState,
    ) : DownloadRow {
        override val key = "hint"
    }

    /** [isInGroup] marks an episode below the open row of its series, which has the name of the title. */
    data class Single(
        val download: Download,
        val isInGroup: Boolean = false,
    ) : DownloadRow {
        override val key = "download-${download.id.value}"
        val title: ShownTitle = download.title.toShownTitle()
        val imageUrl: String? = download.run { episode?.image ?: title.background ?: title.poster }?.let(::libraryArtwork)
    }

    /** Several episodes of a series. */
    data class Group(
        val downloads: List<Download>,
        val isOpen: Boolean,
    ) : DownloadRow {
        override val key = "title-${downloads.first().title.id.value}"
        val title: ShownTitle = downloads.first().title.toShownTitle()
        val imageUrl: String? =
            downloads
                .first()
                .run { title.background ?: episode?.image ?: title.poster }
                ?.let(::libraryArtwork)
    }
}

internal fun downloadRows(
    downloads: List<Download>,
    open: Set<String>,
    queue: QueueState?,
): List<DownloadRow> =
    buildList {
        queue?.let { add(DownloadRow.Hint(it)) }
        downloads.groupBy { it.title.id }.values.forEach { ofTitle ->
            if (ofTitle.size == 1) {
                add(DownloadRow.Single(ofTitle.single()))
            } else {
                val group = DownloadRow.Group(ofTitle, isOpen = false)
                val isOpen = group.key in open
                add(group.copy(isOpen = isOpen))
                if (isOpen) ofTitle.forEach { add(DownloadRow.Single(it, isInGroup = true)) }
            }
        }
    }

@Immutable
internal data class DownloadsState(
    val downloads: List<Download>,
    val rows: List<DownloadRow>,
)

/** The downloads of [profile] and what holds them up. */
internal class DownloadsViewModel(
    profile: ProfileId,
    private val downloads: Downloads,
    private val connectivity: Connectivity,
    io: CoroutineDispatcher,
) : ViewModel() {
    private val open = MutableStateFlow(emptySet<String>())

    /** Null until the database has answered. */
    val state: StateFlow<DownloadsState?> =
        combine(downloads.downloads(profile), open, connectivity.online, downloads.waitsForNetwork) { all, open, online, waits ->
            val isFull = all.any { it.state == DownloadState.Failed && it.failure == DownloadFailure.Storage }
            val count = all.count { it.isOpen }
            val queue =
                when {
                    isFull -> QueueState.NoSpace(downloads.missingBytes(all))

                    count > 0 && waits && online -> QueueState.NoWifi

                    count > 0 && waits -> QueueState.NoConnection

                    // A single one says it in its own row.
                    count > 1 -> QueueState.Running(count)

                    count == 0 && all.count { it.canResume } > 1 -> QueueState.Paused

                    else -> null
                }
            DownloadsState(all, downloadRows(all, open, queue))
        }.flowOn(io).stateIn(viewModelScope, SharingStarted.WhileSubscribed(KEEP_MILLIS), null)

    /** Whether nothing but downloads can be watched now, and there are some. */
    suspend fun isAllThereIs(): Boolean = !connectivity.online.first() && state.first { it != null }?.downloads?.isNotEmpty() == true

    suspend fun isOnline(): Boolean = connectivity.online.first()

    fun toggle(key: String) = open.update { if (key in it) it - key else it + key }

    fun useMobileData() {
        viewModelScope.launch { downloads.setAnywhere(true) }
    }

    private companion object {
        const val KEEP_MILLIS = 5_000L
    }
}
