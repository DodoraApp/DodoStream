package app.dodora.dodostream.core.data.start

import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.core.okio.OkioSerializer
import androidx.datastore.core.okio.OkioStorage
import co.touchlab.kermit.Logger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okio.BufferedSink
import okio.BufferedSource
import okio.FileSystem
import okio.IOException
import okio.Path
import kotlin.concurrent.atomics.AtomicBoolean
import kotlin.concurrent.atomics.ExperimentalAtomicApi

private val log = Logger.withTag("StartSettings")

/**
 * What the first frame needs and nothing else; everything the app can load behind it lives in the database. Every
 * field has a default, so a missing or damaged file never keeps the app from starting.
 */
@Serializable
data class StartSettings(
    /** A copy of the profiles in `user.db`, or null when nobody has read them yet. */
    val profiles: List<StartProfile>? = null,
)

@Serializable
data class StartProfile(
    val id: Long,
    val name: String,
    val avatar: String,
    val locked: Boolean,
    val lastUsedAt: Long,
    val theme: String? = null,
    val language: String? = null,
)

private object StartSettingsSerializer : OkioSerializer<StartSettings> {
    private val json =
        Json {
            ignoreUnknownKeys = true
            coerceInputValues = true
        }

    override val defaultValue = StartSettings()

    override suspend fun readFrom(source: BufferedSource): StartSettings =
        try {
            json.decodeFromString(StartSettings.serializer(), source.readUtf8())
        } catch (error: SerializationException) {
            throw CorruptionException("start settings are damaged", error)
        }

    override suspend fun writeTo(
        t: StartSettings,
        sink: BufferedSink,
    ) {
        sink.writeUtf8(json.encodeToString(StartSettings.serializer(), t))
    }
}

/** The small settings file. It starts reading when it is created, before the first screen exists. */
@OptIn(ExperimentalAtomicApi::class)
class StartSettingsRepository(
    path: Path,
    scope: CoroutineScope,
    fileSystem: FileSystem = FileSystem.SYSTEM,
) {
    private val resetToReport = AtomicBoolean(false)

    private val store =
        DataStoreFactory.create(
            storage =
                OkioStorage(fileSystem, StartSettingsSerializer) {
                    path.also { it.parent?.let(fileSystem::createDirectories) }
                },
            corruptionHandler =
                ReplaceFileCorruptionHandler { error ->
                    log.w(error) { "Start settings are damaged; using defaults" }
                    resetToReport.store(true)
                    StartSettings()
                },
            scope = scope,
        )

    /** `null` until the file is read; the app shows nothing before that, so the theme never changes on screen. */
    val settings: StateFlow<StartSettings?> =
        store.data
            .catch { error ->
                log.w(error) { "Start settings could not be read; using defaults" }
                emit(StartSettings())
            }.stateIn(scope, SharingStarted.Eagerly, null)

    /** Whether damaged settings were replaced. True only once, so the user is told once. */
    fun takeResetNotice(): Boolean = resetToReport.exchange(false)

    suspend fun setProfiles(profiles: List<StartProfile>) = save { it.copy(profiles = profiles) }

    private suspend fun save(change: (StartSettings) -> StartSettings) {
        try {
            store.updateData { change(it) }
        } catch (error: IOException) {
            log.w(error) { "The start settings could not be saved" }
        }
    }
}
