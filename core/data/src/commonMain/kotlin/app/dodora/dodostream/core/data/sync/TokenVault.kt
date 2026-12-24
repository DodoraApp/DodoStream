package app.dodora.dodostream.core.data.sync

import app.dodora.dodostream.core.model.DodoJson
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.sync.TrackingService
import co.touchlab.kermit.Logger
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import okio.FileSystem
import okio.IOException
import okio.Path
import okio.SYSTEM

private val log = Logger.withTag("Sync")

/** Encrypts with a key that never leaves the device. */
interface SecretBox {
    /** Throws an [IOException] if the device cannot keep secrets. */
    fun seal(content: ByteArray): ByteArray

    /** Null if [sealed] was made with another key or is damaged. */
    fun open(sealed: ByteArray): ByteArray?
}

/** The sign-ins to the services, one encrypted file each. They belong to this device and are never backed up. */
class TokenVault(
    private val directory: Path,
    private val box: SecretBox,
    private val io: CoroutineDispatcher,
    private val fileSystem: FileSystem = FileSystem.SYSTEM,
) {
    internal suspend fun load(
        profile: ProfileId,
        service: TrackingService,
    ): Tokens? =
        withContext(io) {
            val file = file(profile, service)
            try {
                if (!fileSystem.exists(file)) return@withContext null
                val content = box.open(fileSystem.read(file) { readByteArray() }) ?: return@withContext null
                DodoJson.decodeFromString(Tokens.serializer(), content.decodeToString())
            } catch (error: IOException) {
                log.w { "A sign-in could not be read: ${error::class.simpleName}" }
                null
            } catch (_: SerializationException) {
                log.w { "A sign-in is damaged" }
                null
            }
        }

    /** Replaces the file as a whole, because a lost refresh token means signing in again. */
    internal suspend fun save(
        profile: ProfileId,
        service: TrackingService,
        tokens: Tokens,
    ) = withContext(io) {
        fileSystem.createDirectories(directory)
        val file = file(profile, service)
        val unfinished = directory / "${file.name}.part"
        fileSystem.write(unfinished) { write(box.seal(DodoJson.encodeToString(Tokens.serializer(), tokens).encodeToByteArray())) }
        fileSystem.atomicMove(unfinished, file)
    }

    internal suspend fun delete(
        profile: ProfileId,
        service: TrackingService,
    ) = withContext(io) { remove(file(profile, service)) }

    /** Removes the sign-ins of deleted profiles. */
    internal suspend fun keepOnly(connected: Set<Pair<ProfileId, TrackingService>>) =
        withContext(io) {
            val names = connected.mapTo(mutableSetOf()) { (profile, service) -> file(profile, service).name }
            fileSystem.listOrNull(directory).orEmpty().filter { it.name !in names }.forEach(::remove)
        }

    private fun remove(file: Path) {
        try {
            fileSystem.delete(file, mustExist = false)
        } catch (error: IOException) {
            // Nobody can read it, and the next start tries again.
            log.w { "A sign-in could not be removed: ${error::class.simpleName}" }
        }
    }

    private fun file(
        profile: ProfileId,
        service: TrackingService,
    ): Path = directory / "${profile.value}-${service.key}"
}
