package app.dodora.dodostream.core.data.download

import app.dodora.dodostream.core.data.db.UserStore
import app.dodora.dodostream.core.data.db.user.Download
import app.dodora.dodostream.core.data.db.user.DownloadWork
import app.dodora.dodostream.core.data.db.user.Downloads
import app.dodora.dodostream.core.data.library.episode
import app.dodora.dodostream.core.data.streams.VideoRequest
import app.dodora.dodostream.core.model.AddonId
import app.dodora.dodostream.core.model.DodoJson
import app.dodora.dodostream.core.model.EpisodeKey
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.TitleId
import app.dodora.dodostream.core.model.attempts.StreamKey
import app.dodora.dodostream.core.model.attempts.StreamLink
import app.dodora.dodostream.core.model.attempts.StreamOption
import app.dodora.dodostream.core.model.download.DownloadFailure
import app.dodora.dodostream.core.model.download.DownloadId
import app.dodora.dodostream.core.model.download.DownloadState
import app.dodora.dodostream.core.model.library.JournalTitle
import app.dodora.dodostream.core.model.library.TitleKind
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import app.dodora.dodostream.core.model.download.Download as DownloadEntry

/** A title or an episode of the library to download. */
data class DownloadTarget(
    val title: TitleId,
    val episode: EpisodeKey = EpisodeKey.Title,
)

/** All that is needed to fetch one file. */
internal class Work(
    val id: DownloadId,
    val video: VideoRequest,
    /** Null for an episode that follows the first choice of its season and has not found its stream yet. */
    val key: StreamKey?,
    val bingeGroup: String?,
    val link: StreamLink?,
    val file: String,
    val bytesTotal: Long?,
)

internal data class QueueEntry(
    val id: DownloadId,
    val state: DownloadState,
    val hasLink: Boolean,
)

internal class FinishedFile(
    val id: DownloadId,
    val file: String,
    val bingeGroup: String?,
)

/** The rows of the downloads. The files are the business of [FileFetcher]. */
internal class DownloadStore(
    private val store: UserStore,
    private val now: () -> Long,
) {
    /** Those of [profile], or of everybody. Ordered by title and episode. */
    fun downloads(profile: ProfileId?): Flow<List<DownloadEntry>> =
        store.observe { downloadQueriesQueries.downloads(profile?.value) }.map { rows -> rows.map { it.toEntry() } }.distinctUntilChanged()

    /** What waits, runs, or holds up the others because the device is full. */
    fun queue(): Flow<List<QueueEntry>> =
        store
            .observe { downloadQueriesQueries.downloadQueue() }
            .map { rows -> rows.map { QueueEntry(DownloadId(it.id), DownloadState.stored(it.state), it.has_link) } }
            .distinctUntilChanged()

    suspend fun work(id: DownloadId): Work? =
        store.read { downloadQueriesQueries.downloadWork(id.value).executeAsOneOrNull() }?.let { it.toWork() }

    /**
     * Puts [target] at the end of the queue. A download of it that is there or on its way stays as it is, any other begins
     * anew with this choice. Without [stream] it looks for one of [bingeGroup] itself.
     */
    suspend fun add(
        targets: List<DownloadTarget>,
        stream: StreamOption?,
        addon: AddonId?,
        bingeGroup: String?,
    ) = store.write<Unit> {
        val now = now()
        targets.forEach { target ->
            val existing = downloadQueriesQueries.downloadOf(target.title.value, target.episode.value).executeAsOneOrNull()
            if (existing != null && DownloadState.stored(existing.state) in KEPT) return@forEach
            existing?.let { downloadQueriesQueries.deleteDownload(it.id) }
            downloadQueriesQueries.insertDownload(
                title = target.title.value,
                episode = target.episode.value,
                addon = (stream?.key?.addon ?: addon)?.value ?: 0,
                streamKey = stream?.key?.value,
                bingeGroup = bingeGroup,
                url = stream?.link?.url,
                headers = stream?.link?.storedHeaders(),
                // Never used twice, so a file on the disk belongs to one choice and not to an earlier one.
                fileName = "${target.title.value}-${target.episode.value.filter { it.isLetterOrDigit() }}-$now",
                now = now,
            )
        }
    }

    /** The episodes of [title] that wait for a choice. */
    suspend fun withoutStream(title: TitleId): List<DownloadTarget> =
        store.read {
            downloadQueriesQueries
                .downloadsWithoutStream(title.value)
                .executeAsList()
                .map { DownloadTarget(title, EpisodeKey.stored(it)) }
        }

    suspend fun remove(ids: Collection<DownloadId>): List<Download> =
        store.write {
            ids.mapNotNull { id ->
                downloadQueriesQueries.downloadRow(id.value).executeAsOneOrNull()?.also { downloadQueriesQueries.deleteDownload(id.value) }
            }
        }

    suspend fun restore(rows: List<Download>) =
        store.write<Unit> {
            rows.forEach { row ->
                downloadQueriesQueries.restoreDownload(
                    id = row.id,
                    title = row.title_id,
                    episode = row.episode_key,
                    addon = row.addon_id ?: 0,
                    streamKey = row.stream_key,
                    bingeGroup = row.binge_group,
                    url = row.url,
                    headers = row.headers,
                    fileName = row.file_name,
                    state = if (row.state == DownloadState.Running.key) DownloadState.Queued.key else row.state,
                    failure = row.failure,
                    bytesDone = row.bytes_done,
                    bytesTotal = row.bytes_total,
                    createdAt = row.created_at,
                    finishedAt = row.finished_at,
                )
            }
        }

    suspend fun requeueRunning() = store.write<Unit> { downloadQueriesQueries.requeueRunning() }

    suspend fun requeue(id: DownloadId) = store.write<Unit> { downloadQueriesQueries.requeue(id.value) }

    suspend fun start(id: DownloadId) = store.write<Unit> { downloadQueriesQueries.startDownload(id.value) }

    suspend fun pause(ids: Collection<DownloadId>) = store.write<Unit> { ids.forEach { downloadQueriesQueries.pauseDownload(it.value) } }

    suspend fun resume(ids: Collection<DownloadId>) = store.write<Unit> { ids.forEach { downloadQueriesQueries.resumeDownload(it.value) } }

    suspend fun progress(
        id: DownloadId,
        done: Long,
        total: Long,
    ) = store.write<Unit> { downloadQueriesQueries.setDownloadProgress(done, total, id.value) }

    suspend fun setStream(
        id: DownloadId,
        stream: StreamOption,
    ) = store.write<Unit> {
        downloadQueriesQueries.setDownloadLink(
            addon = stream.key.addon.value,
            streamKey = stream.key.value,
            url = stream.link?.url,
            headers = stream.link?.storedHeaders(),
            id = id.value,
        )
    }

    suspend fun finish(
        id: DownloadId,
        size: Long,
    ) = store.write<Unit> { downloadQueriesQueries.finishDownload(size, now(), id.value) }

    suspend fun fail(
        id: DownloadId,
        failure: DownloadFailure,
    ) = store.write<Unit> { downloadQueriesQueries.failDownload(failure.key, id.value) }

    suspend fun askForStream(id: DownloadId) = store.write<Unit> { downloadQueriesQueries.askForStream(id.value) }

    suspend fun finished(
        title: TitleId,
        episode: EpisodeKey,
    ): FinishedFile? =
        store.read { downloadQueriesQueries.finishedDownload(title.value, episode.value, ::finishedFile).executeAsOneOrNull() }

    suspend fun finished(): List<FinishedFile> = store.read { downloadQueriesQueries.finishedDownloads(::finishedFile).executeAsList() }

    /** The file is gone from the disk. */
    suspend fun lose(id: DownloadId) = store.write<Unit> { downloadQueriesQueries.loseDownload(id.value) }

    suspend fun files(): Set<String> =
        store.read {
            downloadQueriesQueries
                .downloadFiles()
                .executeAsList()
                .toSet()
        }

    private companion object {
        val KEPT = setOf(DownloadState.Queued, DownloadState.Running, DownloadState.Done)
    }
}

/** The database makes sure that a finished one has its file. */
private fun finishedFile(
    id: Long,
    file: String?,
    bingeGroup: String?,
) = FinishedFile(DownloadId(id), file.orEmpty(), bingeGroup)

private val HEADERS = MapSerializer(String.serializer(), String.serializer())

private fun StreamLink.storedHeaders(): String? = headers.takeIf { it.isNotEmpty() }?.let { DodoJson.encodeToString(HEADERS, it) }

private fun DownloadWork.toWork(): Work? {
    val sent = headers?.let { runCatching { DodoJson.decodeFromString(HEADERS, it) }.getOrNull() }
    val videoId =
        when {
            episode_key == EpisodeKey.Title.value -> default_video_id ?: content_id
            else -> video_id ?: "$content_id:$season:$number"
        }
    return Work(
        id = DownloadId(id),
        video = VideoRequest(ProfileId(profile_id), type, videoId),
        key = addon_id?.let { addon -> stream_key?.let { StreamKey(AddonId(addon), it) } },
        bingeGroup = binge_group,
        link = url?.let { StreamLink(it, sent.orEmpty()) },
        file = file_name ?: return null,
        bytesTotal = bytes_total,
    )
}

private fun Downloads.toEntry() =
    DownloadEntry(
        id = DownloadId(download_id),
        title =
            JournalTitle(
                id = TitleId(id),
                kind = TitleKind.stored(kind),
                type = type,
                contentId = content_id,
                defaultVideoId = default_video_id,
                name = name,
                year = year?.toInt(),
                poster = poster,
                posterShape = poster_shape,
                background = background,
                logo = logo,
            ),
        episode = episode(episode_key, season, number, video_id, episode_name, image, released_at, runtime_ms),
        state = DownloadState.stored(state),
        failure = failure?.let(DownloadFailure::stored),
        bytesDone = bytes_done,
        bytesTotal = bytes_total,
    )
