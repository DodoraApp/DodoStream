package app.dodora.dodostream.core.data.update

import app.dodora.dodostream.core.data.platform.PlatformEnvironment
import app.dodora.dodostream.core.model.DodoJson
import co.touchlab.kermit.Logger
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeoutConfig
import io.ktor.client.plugins.timeout
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.bodyAsChannel
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess
import io.ktor.utils.io.readAvailable
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import okio.FileSystem
import okio.HashingSink
import okio.HashingSource
import okio.IOException
import okio.Path
import okio.SYSTEM
import okio.blackholeSink
import okio.buffer
import okio.use
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds

private val log = Logger.withTag("AppUpdates")

sealed interface UpdateState {
    /** There is nothing newer, as far as the app knows. [failed] if it could not ask. */
    data class None(
        val failed: Boolean = false,
    ) : UpdateState

    /** [failed] if a download of it broke off. */
    data class Available(
        val update: AppUpdate,
        val failed: Boolean = false,
    ) : UpdateState

    data class Downloading(
        val update: AppUpdate,
        val percent: Int,
    ) : UpdateState

    /** The checked file waits for the user. */
    data class Ready(
        val update: AppUpdate,
    ) : UpdateState
}

/** Looks for a newer version of the app, downloads it and hands it to the system. Nothing is downloaded unasked. */
class AppUpdates(
    private val client: HttpClient,
    private val environment: PlatformEnvironment,
    private val installer: AppInstaller,
    private val elapsedMillis: () -> Long,
    private val io: CoroutineDispatcher,
    private val fileSystem: FileSystem = FileSystem.SYSTEM,
) {
    /** Outlives the page, so a download goes on while the user watches something. */
    private val scope = CoroutineScope(SupervisorJob() + io)
    private val oneAtATime = Mutex()
    private var checkedAt: Long? = null
    private val current = MutableStateFlow<UpdateState>(UpdateState.None())

    val state: StateFlow<UpdateState> = current.asStateFlow()

    /** False for a build that nobody publishes. */
    val isSupported: Boolean = environment.releasesUrl != null

    /** [check], unless it was done a short while ago. */
    suspend fun checkSometimes() {
        val last = checkedAt
        if (last == null || elapsedMillis() - last >= CHECK_EVERY.inWholeMilliseconds) check()
    }

    suspend fun check() {
        val url = environment.releasesUrl ?: return
        val version = AppVersion.parse(environment.appVersion) ?: return
        withContext(io) {
            oneAtATime.withLock {
                if (current.value is UpdateState.Downloading) return@withLock
                try {
                    val update = releases(url).updateFor(version)
                    current.value = found(update)
                    checkedAt = elapsedMillis()
                } catch (error: IOException) {
                    failedToCheck(error)
                } catch (error: SerializationException) {
                    failedToCheck(error)
                }
            }
        }
    }

    fun download() {
        val available = current.value as? UpdateState.Available ?: return
        val update = available.update
        if (!current.compareAndSet(available, UpdateState.Downloading(update, 0))) return
        scope.launch {
            current.value =
                try {
                    fetch(update)
                    UpdateState.Ready(update)
                } catch (error: IOException) {
                    log.w(error) { "The update could not be downloaded" }
                    UpdateState.Available(update, failed = true)
                }
        }
    }

    /** False if the device cannot install it. */
    fun install(): Boolean {
        val update = (current.value as? UpdateState.Ready)?.update ?: return true
        // The system may have cleaned up in the meantime.
        if (!fileSystem.exists(installer.directory / update.file)) {
            current.value = UpdateState.Available(update)
            return true
        }
        return installer.install(installer.directory / update.file)
    }

    private suspend fun releases(url: String): List<GithubRelease> {
        val response =
            client.get(url) {
                header(HttpHeaders.Accept, "application/vnd.github+json")
                timeout { requestTimeoutMillis = CHECK_TIMEOUT.inWholeMilliseconds }
            }
        if (!response.status.isSuccess()) throw IOException("GitHub answers ${response.status.value}")
        return DodoJson.decodeFromString(ListSerializer(GithubRelease.serializer()), response.bodyAsText())
    }

    /** Removes every other file, also the one this version was installed from. */
    private fun found(update: AppUpdate?): UpdateState {
        fileSystem.listOrNull(installer.directory).orEmpty().filter { it.name != update?.file }.forEach(fileSystem::delete)
        if (update == null) return UpdateState.None()
        val file = installer.directory / update.file
        val isThere = fileSystem.metadataOrNull(file)?.size == update.bytes && checksum(file) == update.sha256
        return if (isThere) UpdateState.Ready(update) else UpdateState.Available(update)
    }

    private fun checksum(file: Path): String =
        HashingSource.sha256(fileSystem.source(file)).use { source ->
            source.buffer().readAll(blackholeSink())
            source.hash.hex()
        }

    /** The file gets its name only when it is whole and right. */
    private suspend fun fetch(update: AppUpdate) {
        fileSystem.createDirectories(installer.directory)
        val unfinished = installer.directory / "${update.file}.part"
        try {
            val sha256 =
                HashingSink.sha256(fileSystem.sink(unfinished)).use { sink ->
                    val file = sink.buffer()
                    client
                        .prepareGet(update.url) {
                            timeout {
                                requestTimeoutMillis = HttpTimeoutConfig.INFINITE_TIMEOUT_MS
                                socketTimeoutMillis = SILENCE_TIMEOUT.inWholeMilliseconds
                            }
                        }.execute { response ->
                            if (!response.status.isSuccess()) throw IOException("The download answers ${response.status.value}")
                            val body = response.bodyAsChannel()
                            val part = ByteArray(PART_BYTES)
                            var received = 0L
                            while (true) {
                                val count =
                                    withTimeoutOrNull(SILENCE_TIMEOUT) { body.readAvailable(part) }
                                        ?: throw IOException("The download stands still")
                                if (count < 0) break
                                received += count
                                if (received > update.bytes) throw IOException("The download is longer than announced")
                                file.write(part, 0, count)
                                current.value = UpdateState.Downloading(update, (received * 100 / update.bytes).toInt())
                            }
                        }
                    file.flush()
                    sink.hash.hex()
                }
            if (sha256 != update.sha256) throw IOException("The download has another checksum than announced")
            fileSystem.atomicMove(unfinished, installer.directory / update.file)
        } finally {
            fileSystem.delete(unfinished)
        }
    }

    private fun failedToCheck(error: Exception) {
        log.i(error) { "The releases could not be read" }
        // What was found before still counts.
        if (current.value is UpdateState.None) current.value = UpdateState.None(failed = true)
    }

    private companion object {
        val CHECK_EVERY = 12.hours
        val CHECK_TIMEOUT = 15.seconds

        /** Without a single byte. The whole download may take as long as it needs. */
        val SILENCE_TIMEOUT = 30.seconds
        const val PART_BYTES = 64 * 1024
    }
}
