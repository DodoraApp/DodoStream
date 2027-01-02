package app.dodora.dodostream.core.data.profile

import app.dodora.dodostream.core.data.db.UserStore
import app.dodora.dodostream.core.data.db.user.UserDatabase
import app.dodora.dodostream.core.data.start.StartProfile
import app.dodora.dodostream.core.data.start.StartSettingsRepository
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.profile.Avatar
import app.dodora.dodostream.core.model.profile.Pin
import app.dodora.dodostream.core.model.profile.PinCheck
import app.dodora.dodostream.core.model.profile.Profile
import app.dodora.dodostream.core.model.profile.Profiles
import app.dodora.dodostream.core.model.settings.AppLanguage
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okio.ByteString.Companion.encodeUtf8
import okio.ByteString.Companion.toByteString
import kotlin.concurrent.Volatile
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.uuid.Uuid
import app.dodora.dodostream.core.data.db.user.Profile as ProfileRow

/**
 * The profiles and who is watching. `user.db` holds the truth. The start settings hold a copy, so the first frame does
 * not wait for the database to open; [load] corrects the copy when the two differ.
 */
class ProfileStore(
    private val store: UserStore,
    private val start: StartSettingsRepository,
    /** Decides which Portuguese a profile of an older version means. */
    private val isBrazilianDevice: () -> Boolean = { false },
    private val nowMillis: () -> Long,
) {
    private val state = MutableStateFlow<Profiles?>(null)

    /** Keeps the order of write, read and copy, so an older list never replaces a newer one. */
    private val order = Mutex()

    /** Whose PIN was entered since the app started. It stays open until someone else is watching. */
    @Volatile
    private var entered: ProfileId? = null

    /** `null` until [load] knows them; the app shows nothing before that. */
    val profiles: StateFlow<Profiles?> = state.asStateFlow()

    /** Who is watching, or null while nobody is. */
    val active: Flow<ProfileId?> = state.map { it?.active?.id }.distinctUntilChanged()

    /**
     * Called when the app opens. [resume] is who was watching when Android ended the app in the background, so that
     * coming back does not ask again. A profile with a PIN is asked for in any case.
     */
    suspend fun load(resume: ProfileId? = null) {
        val copy =
            start.settings
                .filterNotNull()
                .first()
                .profiles
                ?.map { it.toProfile(isBrazilianDevice()) }
        if (copy != null) state.compareAndSet(null, Profiles(copy, resume.openIn(copy)))
        // Someone may have switched already while the database was opening; that counts more than [resume].
        order.withLock { publish(store.read { all() }) { it ?: resume } }
    }

    /** The stored profiles, for work while the app is closed. The app itself follows [profiles]. */
    suspend fun stored(): List<Profile> = store.read { all() }

    /** Creates a profile and makes it the active one, unless [makeActive] is false. */
    suspend fun create(
        name: String,
        avatar: Avatar,
        makeActive: Boolean = true,
    ): ProfileId =
        change {
            val before = state.value
            val all =
                store.write {
                    val had = profilesQueries.profiles().executeAsList()
                    val now = had.nextUse()
                    val position = had.maxOfOrNull { it.sort_order + 1 } ?: 0
                    profilesQueries.insertProfile(name.trim(), avatar.key, position, now, now)
                    all()
                }
            val created = all.maxBy { it.id.value }.id
            if (makeActive) {
                entered = null
                publish(all) { created }
            } else {
                // Even a single profile was only active by being alone; keep who is watching.
                val watching = before?.active?.id
                publish(all) { watching }
            }
            created
        }

    /** Makes [id] the active profile at once. False when it does not exist or first needs its PIN. */
    suspend fun choose(id: ProfileId): Boolean {
        if (id.openIn(state.value?.all.orEmpty()) == null) return false
        if (id != entered) entered = null
        state.update { it?.copy(chosen = id) }
        change {
            val all =
                store.write {
                    profileQueriesQueries.useProfile(usedAt = profilesQueries.profiles().executeAsList().nextUse(), id = id.value)
                    all()
                }
            // Not [id] again: someone may have switched on while this was written.
            publish(all)
        }
        return true
    }

    suspend fun edit(
        id: ProfileId,
        name: String,
        avatar: Avatar,
    ) = update { profileQueriesQueries.editProfile(name.trim(), avatar.key, id.value) }

    /** Gives the profile the theme with this ID, or the default one. */
    suspend fun setTheme(
        id: ProfileId,
        theme: String?,
    ) = update { set(id, THEME, theme) }

    /** Null for the language of the device. */
    suspend fun setLanguage(
        id: ProfileId,
        language: AppLanguage?,
    ) = update { set(id, LANGUAGE, language?.code) }

    /** Sets, changes or, with null, removes the PIN. Whoever is watching stays. */
    suspend fun setPin(
        id: ProfileId,
        pin: String?,
    ) = change {
        val salt = pin?.let { Uuid.random().toByteArray() }
        val all =
            store.write {
                profileQueriesQueries.setPin(salt?.let { pin.hash(it) }, salt, id.value)
                all()
            }
        if (state.value?.active?.id == id) {
            entered = id
            // The only profile is active without being chosen, but with a PIN it would not be.
            publish(all) { id }
        } else {
            publish(all)
        }
    }

    /**
     * Deletes the profile and everything it has. The add-ons stay for the others and go with the last profile, so the
     * app then starts like a new one.
     */
    suspend fun delete(id: ProfileId) =
        change {
            val all =
                store.write {
                    // By a statement of its own, because a cascade tells nobody and a running download would go on.
                    downloadQueriesQueries.deleteDownloadsOfProfile(id.value)
                    profilesQueries.deleteProfile(id.value)
                    all().also { if (it.isEmpty()) titleQueriesQueries.deleteUnusedAddons() }
                }
            if (entered == id) entered = null
            publish(all)
        }

    /** Whether [pin] is right. A wrong one counts, and after some of them the next attempt has to wait. */
    suspend fun checkPin(
        id: ProfileId,
        pin: String,
    ): PinCheck = change { store.write { check(id, pin) } }

    /** Makes the profile with this [pin] the active one. */
    suspend fun enter(
        id: ProfileId,
        pin: String,
    ): PinCheck =
        change {
            var all: List<Profile>? = null
            val result =
                store.write {
                    check(id, pin).also {
                        if (it == PinCheck.Right) {
                            profileQueriesQueries.useProfile(profilesQueries.profiles().executeAsList().nextUse(), id.value)
                            all = all()
                        }
                    }
                }
            all?.let {
                entered = id
                publish(it) { id }
            }
            result
        }

    /** How long the next attempt still has to wait. */
    suspend fun pinPause(id: ProfileId): Duration = store.read { row(id)?.pause() ?: Duration.ZERO }

    private fun UserDatabase.check(
        id: ProfileId,
        pin: String,
    ): PinCheck {
        val row = row(id) ?: return PinCheck.Wrong(Duration.ZERO)
        val waiting = row.pause()
        // Not even the right one, or guessing would not have to wait.
        if (waiting > Duration.ZERO) return PinCheck.Wrong(waiting)
        val salt = row.pin_salt
        if (salt == null || pin.hash(salt).contentEquals(row.pin_hash)) {
            profileQueriesQueries.setPinFailures(0, null, id.value)
            return PinCheck.Right
        }
        val failures = row.pin_failures + 1
        val pause = Pin.pauseAfter(failures.toInt())
        profileQueriesQueries.setPinFailures(failures, nowMillis() + pause.inWholeMilliseconds, id.value)
        return PinCheck.Wrong(pause)
    }

    private fun UserDatabase.row(id: ProfileId): ProfileRow? = profilesQueries.profiles().executeAsList().firstOrNull { it.id == id.value }

    /** Never longer than the pause was, should the clock have been set back. */
    private fun ProfileRow.pause(): Duration {
        val left = ((pin_locked_until ?: 0) - nowMillis()).milliseconds
        return left.coerceIn(Duration.ZERO, Pin.pauseAfter(pin_failures.toInt()))
    }

    private fun ProfileId?.openIn(all: List<Profile>): ProfileId? =
        takeIf { id -> all.any { it.id == id && (!it.locked || id == entered) } }

    private suspend fun update(write: UserDatabase.() -> Unit) =
        change {
            publish(
                store.write {
                    write()
                    all()
                },
            )
        }

    private fun UserDatabase.set(
        id: ProfileId,
        name: String,
        value: String?,
    ) {
        if (value == null) {
            settingQueriesQueries.deleteProfileSetting(id.value, name)
        } else {
            settingQueriesQueries.setProfileSetting(id.value, name, value)
        }
    }

    /** Leaving the screen must not separate the database from what the app shows. */
    private suspend fun <T> change(block: suspend () -> T): T = withContext(NonCancellable) { order.withLock { block() } }

    private suspend fun publish(
        all: List<Profile>,
        choose: (chosen: ProfileId?) -> ProfileId? = { it },
    ) {
        state.update { Profiles(all, choose(it?.chosen).openIn(all)) }
        val copy = all.map { it.toStart() }
        val saved = start.settings.value?.profiles
        if (copy != saved.orEmpty()) start.setProfiles(copy)
    }

    private fun UserDatabase.all(): List<Profile> {
        val faces = profileQueriesQueries.faces().executeAsList().associate { (it.profile_id to it.name) to it.value_ }
        return profilesQueries.profiles().executeAsList().map { row ->
            Profile(
                id = ProfileId(row.id),
                name = row.name,
                avatar = Avatar.stored(row.avatar),
                locked = row.pin_hash != null,
                lastUsedAt = row.last_used_at,
                theme = faces[row.id to THEME],
                language = AppLanguage.stored(faces[row.id to LANGUAGE], isBrazilianDevice()),
            )
        }
    }

    /** The present, but always after the last use, so the order survives a clock that was set back. */
    private fun List<ProfileRow>.nextUse(): Long = maxOf(nowMillis(), maxOfOrNull { it.last_used_at + 1 } ?: 0)

    private companion object {
        const val THEME = "theme"
        const val LANGUAGE = "language"
    }
}

/**
 * The salt only keeps equal PINs from looking equal. A slow hash would protect nothing here: whoever can read the file
 * tries the ten thousand PINs in no time, and the data beside it is not encrypted anyway.
 */
internal fun String.hash(salt: ByteArray): ByteArray = encodeUtf8().hmacSha256(salt.toByteString()).toByteArray()

private fun Profile.toStart() = StartProfile(id.value, name, avatar.key, locked, lastUsedAt, theme, language?.code)

private fun StartProfile.toProfile(isBrazilianDevice: Boolean) =
    Profile(ProfileId(id), name, Avatar.stored(avatar), locked, lastUsedAt, theme, AppLanguage.stored(language, isBrazilianDevice))
