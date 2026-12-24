package app.dodora.dodostream.core.data.download

import app.dodora.dodostream.core.data.cache.Cached
import app.dodora.dodostream.core.data.db.UserStore
import app.dodora.dodostream.core.data.library.Undo
import app.dodora.dodostream.core.data.platform.Connectivity
import app.dodora.dodostream.core.data.settings.SettingsStore
import app.dodora.dodostream.core.data.streams.AddonStreams
import app.dodora.dodostream.core.data.streams.StreamStore
import app.dodora.dodostream.core.model.AddonId
import app.dodora.dodostream.core.model.EpisodeKey
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.TitleId
import app.dodora.dodostream.core.model.attempts.StreamKey
import app.dodora.dodostream.core.model.attempts.StreamLink
import app.dodora.dodostream.core.model.attempts.StreamOption
import app.dodora.dodostream.core.model.download.Download
import app.dodora.dodostream.core.model.download.DownloadFailure
import app.dodora.dodostream.core.model.download.DownloadId
import app.dodora.dodostream.core.model.download.DownloadState
import app.dodora.dodostream.core.model.download.chosenBefore
import app.dodora.dodostream.core.model.streams.listStreams
import co.touchlab.kermit.Logger
import io.ktor.client.HttpClient
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.takeWhile
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okio.FileSystem
import okio.SYSTEM
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

private val log = Logger.withTag("Downloads")

/**
 * Titles and episodes on the device. The rows in the database are the queue, so it survives the end of the app: whatever is
 * decided is written there, and [run] works off what it finds.
 */
class Downloads(
    client: HttpClient,
    store: UserStore,
    private val streams: StreamStore,
    private val settings: SettingsStore,
    private val connectivity: Connectivity,
    private val host: DownloadHost,
    private val now: () -> Long,
    elapsedMillis: () -> Long,
    private val io: CoroutineDispatcher,
    private val fileSystem: FileSystem = FileSystem.SYSTEM,
) : AutoCloseable {
    private val rows = DownloadStore(store, now)
    private val fetcher = FileFetcher(client, host, fileSystem, elapsedMillis)

    /** Outlives a page, for what must happen after its button was pressed. */
    private val scope = CoroutineScope(SupervisorJob() + io)
    private val oneRun = Mutex()
    private val oneSearch = Mutex()

    /** Files of removed downloads that the user can still have back. */
    private val undoable = MutableStateFlow(emptySet<String>())

    val isSupported: Boolean = host.isSupported

    private val searching = MutableStateFlow(false)

    /** Whether episodes that follow a first choice still look for their stream. */
    val isSearching: StateFlow<Boolean> = searching.asStateFlow()

    private val allowed: Flow<Boolean> =
        combine(connectivity.online, connectivity.unmetered, settings.downloadsAnywhere) { online, unmetered, anywhere ->
            online && (unmetered || anywhere)
        }.distinctUntilChanged()

    /** Whether the queue waits for a network it may use. */
    val waitsForNetwork: Flow<Boolean> = allowed.map { !it }

    fun downloads(profile: ProfileId): Flow<List<Download>> = rows.downloads(profile)

    /** Of all profiles, for a notification. */
    fun all(): Flow<List<Download>> = rows.downloads(null)

    /** Downloads the file behind [stream]. Its address must not be a playlist. */
    suspend fun add(
        target: DownloadTarget,
        stream: StreamOption,
    ) {
        // The other episodes that wait for a choice get the same one: the user is asked only once.
        val others = rows.withoutStream(target.title) - target
        rows.add(listOf(target), stream, stream.key.addon, stream.bingeGroup)
        if (others.isNotEmpty() && stream.bingeGroup != null) rows.add(others, null, stream.key.addon, stream.bingeGroup)
        begin()
    }

    /** Downloads [first] from [stream] and the [others] from streams of the same group. */
    suspend fun addSeason(
        first: DownloadTarget,
        stream: StreamOption,
        others: List<DownloadTarget>,
    ) {
        rows.add(listOf(first), stream, stream.key.addon, stream.bingeGroup)
        rows.add(others - first, null, stream.key.addon, stream.bingeGroup)
        begin()
    }

    suspend fun pause(ids: Collection<DownloadId>) = rows.pause(ids)

    /** Goes on with what was paused, or tries again what failed. */
    suspend fun resume(ids: Collection<DownloadId>) {
        rows.resume(ids)
        begin()
    }

    /** The files go a little later, so [Undo] can bring everything back. */
    suspend fun remove(ids: Collection<DownloadId>): Undo {
        val removed = rows.remove(ids)
        val files = removed.mapNotNull { it.file_name }.toSet()
        undoable.update { it + files }
        scope.launch {
            delay(UNDO_TIME)
            undoable.update { it - files }
            cleanUp()
            // There may be space again for one that waits for it.
            startIfNeeded()
        }
        return Undo {
            rows.restore(removed)
            begin()
        }
    }

    /** A finished download as a stream for the player, or null. It belongs to no add-on. */
    suspend fun localStream(
        title: TitleId,
        episode: EpisodeKey,
    ): StreamOption? =
        withContext(io) {
            val row = rows.finished(title, episode) ?: return@withContext null
            if (fetcher.isThere(row.file)) {
                return@withContext StreamOption(LocalKey, StreamLink("file://${host.directory / row.file}"), row.bingeGroup)
            }
            rows.lose(row.id)
            null
        }

    /** How much space is missing for everything in [downloads] that still has to come. Zero if it fits. */
    fun missingBytes(downloads: List<Download>): Long {
        val open = downloads.filter { it.state in WAITING || it.failure == DownloadFailure.Storage }
        return fetcher.missing(open.sumOf { (it.bytesTotal ?: 0) - it.bytesDone }).coerceAtLeast(0)
    }

    /** After a start of the app: goes on where it ended and clears up. */
    suspend fun recover() =
        withContext(io) {
            cleanUp()
            rows.finished().filterNot { fetcher.isThere(it.file) }.forEach { rows.lose(it.id) }
            retryIfThereIsSpace()
            startIfNeeded()
        }

    /** Goes on with what stopped because the device was full. */
    suspend fun retryIfThereIsSpace() =
        withContext(io) {
            val all = rows.downloads(null).first()
            val full = all.filter { it.failure == DownloadFailure.Storage && it.state == DownloadState.Failed }
            if (full.isNotEmpty() && missingBytes(all) == 0L) {
                rows.resume(full.map { it.id })
                startIfNeeded()
            }
        }

    /** After a change of the setting, because a waiting run keeps its old condition. */
    suspend fun setAnywhere(anywhere: Boolean) {
        settings.setDownloadsAnywhere(anywhere)
        if (rows.queue().first().isNotEmpty()) host.start(anywhere, anew = true)
    }

    /** Removes every file that belongs to no download, for example one of a deleted profile. */
    suspend fun cleanUp() =
        withContext(io) {
            // First the files: one that comes in between has its row already.
            val files = fileSystem.listOrNull(host.directory).orEmpty()
            val needed = rows.files() + undoable.value
            files.filter { it.name.removeSuffix(FileFetcher.UNFINISHED) !in needed }.forEach { file ->
                runCatching { fileSystem.delete(file) }.onFailure { log.w { "A file without a download could not be removed" } }
            }
        }

    /**
     * Works off the queue, at most two files at a time, and returns when nothing is left that can go on. It waits while there
     * is no network it may use. If it is cancelled, the next call goes on at the same byte.
     */
    suspend fun run() =
        withContext(io) {
            oneRun.withLock {
                rows.requeueRunning()
                try {
                    workOff()
                } finally {
                    withContext(NonCancellable) { rows.requeueRunning() }
                }
            }
        }

    private suspend fun workOff() =
        coroutineScope {
            val jobs = mutableMapOf<DownloadId, Job>()
            val ended = MutableStateFlow(0)
            var search: Job? = null
            combine(rows.queue(), allowed, ended) { queue, allowed, _ -> queue to allowed }
                .takeWhile { (queue, allowed) ->
                    jobs.values.removeAll { it.isCompleted }
                    val open = queue.filter { it.state != DownloadState.Failed }
                    val wanted = open.map { it.id }.toSet()
                    jobs.forEach { (id, job) -> if (!allowed || id !in wanted) job.cancel() }

                    if (search?.isActive != true && allowed && open.any { !it.hasLink }) {
                        search = launch { findStreams() }.also { it.invokeOnCompletion { ended.update { count -> count + 1 } } }
                    }
                    val isFull = queue.any { it.state == DownloadState.Failed }
                    val ready = open.filter { it.hasLink && it.id !in jobs }
                    if (allowed && !isFull) {
                        ready.take((AT_ONCE - jobs.size).coerceAtLeast(0)).forEach { entry ->
                            rows.start(entry.id)
                            jobs[entry.id] =
                                launch { download(entry.id) }.also { it.invokeOnCompletion { ended.update { count -> count + 1 } } }
                        }
                    }
                    jobs.isNotEmpty() || search?.isActive == true || (open.isNotEmpty() && !isFull)
                }.collect {}
        }

    private suspend fun download(id: DownloadId) {
        try {
            val work = rows.work(id) ?: return
            when (val failure = fetch(work)) {
                null -> rows.finish(id, fetcher.size(work.file))
                else -> rows.fail(id, failure).also { log.i { "A download failed: ${failure.key}" } }
            }
        } finally {
            // Only if it was cancelled: then it is still marked as running, unless the user paused it.
            withContext(NonCancellable) { rows.requeue(id) }
        }
    }

    /** Null once the whole file is there. */
    private suspend fun fetch(work: Work): DownloadFailure? {
        var link = work.link ?: return DownloadFailure.Gone
        var total = work.bytesTotal
        var isRenewed = false
        var failures = 0
        var restarts = 0
        while (true) {
            val fetched =
                fetcher.fetch(link, work.file, total) { done, all ->
                    total = all
                    rows.progress(work.id, done, all)
                }
            when (fetched) {
                is Fetched.Complete -> {
                    return null
                }

                Fetched.NotSavable -> {
                    return DownloadFailure.NotSavable
                }

                Fetched.Full -> {
                    return DownloadFailure.Storage
                }

                Fetched.Changed -> {
                    total = null
                    if (++restarts > MOST_RESTARTS) return DownloadFailure.Connection
                }

                Fetched.Refused -> {
                    // Many links work only for some hours. A fresh answer of the add-on has a new one.
                    if (isRenewed) return DownloadFailure.Gone
                    isRenewed = true
                    link = renewed(work) ?: return DownloadFailure.Gone
                }

                is Fetched.Broken -> {
                    if (fetched.gotFurther) failures = 0
                    if (++failures > PAUSES.size) return DownloadFailure.Connection
                    delay(PAUSES[failures - 1])
                }
            }
        }
    }

    private suspend fun renewed(work: Work): StreamLink? {
        val addon = work.key?.addon ?: return null
        val fresh = streams.renewed(work.video, addon) ?: return null
        val stream = listStreams(addon, fresh).map { it.option }.chosenBefore(work.key, work.bingeGroup) ?: return null
        rows.setStream(work.id, stream)
        return stream.link
    }

    /** Gives every episode that follows the first choice its stream, or marks it as one the user has to choose for. */
    private suspend fun findStreams() =
        oneSearch.withLock {
            searching.value = true
            try {
                findEachStream()
            } finally {
                searching.value = false
            }
        }

    private suspend fun findEachStream() {
        while (true) {
            val id =
                rows
                    .queue()
                    .first()
                    .find { !it.hasLink && it.state == DownloadState.Queued }
                    ?.id ?: return
            val work = rows.work(id) ?: return
            val answers = streams.streams(work.video).first { list -> list.none { it.answer == Cached.Loading } }
            val stream = answers.flatMap { it.options() }.chosenBefore(work.key, work.bingeGroup)
            when {
                stream != null -> rows.setStream(id, stream)
                answers.isNotEmpty() && answers.all { it.answer is Cached.Failed } -> rows.fail(id, DownloadFailure.Connection)
                else -> rows.askForStream(id)
            }
        }
    }

    private fun AddonStreams.options(): List<StreamOption> =
        (answer as? Cached.Found)?.let { found -> listStreams(addon, found.value).map { it.option } }.orEmpty()

    private suspend fun begin() {
        host.start(settings.downloadsAnywhere.first())
        // Right away, so the user is asked now and not when the turn of the episode comes.
        scope.launch { if (connectivity.online.first()) findStreams() }
    }

    private suspend fun startIfNeeded() {
        if (rows.queue().first().any { it.state != DownloadState.Failed }) host.start(settings.downloadsAnywhere.first())
    }

    override fun close() = scope.cancel()

    companion object {
        const val AT_ONCE = 2

        /** No add-on has this number. */
        val LocalKey = StreamKey(AddonId(0), "download")
        private const val MOST_RESTARTS = 3
        private val WAITING = setOf(DownloadState.Queued, DownloadState.Running)

        /** Longer than the message with the offer is on the screen. */
        private val UNDO_TIME = 30.seconds

        /** Before each new connection after one that brought nothing. */
        private val PAUSES: List<Duration> = listOf(2.seconds, 5.seconds, 15.seconds, 30.seconds, 1.minutes, 2.minutes)
    }
}
