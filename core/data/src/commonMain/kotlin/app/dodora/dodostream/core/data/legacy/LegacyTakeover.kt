package app.dodora.dodostream.core.data.legacy

import app.dodora.dodostream.core.data.db.UserStore
import app.dodora.dodostream.core.data.db.user.UserDatabase
import app.dodora.dodostream.core.data.profile.hash
import app.dodora.dodostream.core.data.start.StartSettingsRepository
import app.dodora.dodostream.core.model.DodoJson
import app.dodora.dodostream.core.model.profile.Avatar
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlin.uuid.Uuid

/** What came along from the old app (up to 0.12), for the page that says so. */
@Serializable
data class TakeoverReport(
    val profiles: List<TakenProfile> = emptyList(),
    val addons: List<String> = emptyList(),
    /** Add-ons whose address or manifest was damaged. */
    val lostAddons: List<String> = emptyList(),
    /** The profiles are here, but the list of add-ons was damaged. */
    val addonsUnreadable: Boolean = false,
)

@Serializable
data class TakenProfile(
    val name: String,
    val avatar: String,
    /** The PIN had more than four digits; the first four are the new one. */
    val pinShortened: Boolean = false,
) {
    val look: Avatar get() = Avatar.stored(avatar)
}

sealed interface Takeover {
    /** Not known yet. The app shows nothing. */
    data object Checking : Takeover

    /** The user has to see this first. */
    data class Taken(
        val report: TakeoverReport,
    ) : Takeover

    /** The old app was here, but nothing of it can be read. */
    data object Failed : Takeover

    /** Nothing to do, or done. */
    data object Over : Takeover
}

/**
 * Takes the profiles and add-ons of the old app (up to 0.12) over when this app starts for the first time as its update.
 * Everything is written in one transaction together with the report, so a start that is cut off begins again, and the
 * report stays until the user has seen it. The files of the old app are never changed.
 */
class LegacyTakeover(
    private val storage: LegacyStorage,
    private val store: UserStore,
    private val start: StartSettingsRepository,
    private val nowMillis: () -> Long,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    private val current = MutableStateFlow<Takeover>(Takeover.Checking)
    val state: StateFlow<Takeover> = current.asStateFlow()

    /** Called when the app opens, before the profiles are loaded. */
    suspend fun check() {
        if (current.value != Takeover.Checking) return
        // The copy of the profiles is written after the takeover, so whoever has one is past it and need not wait for the database.
        val isPast =
            start.settings
                .filterNotNull()
                .first()
                .profiles != null
        current.compareAndSet(Takeover.Checking, if (isPast) Takeover.Over else takeOver())
    }

    /** The user has seen the page. */
    suspend fun confirm() =
        withContext(NonCancellable) {
            if (current.value is Takeover.Taken) store.write { mark(DONE) }
            current.value = Takeover.Over
        }

    private suspend fun takeOver(): Takeover {
        store.read { known() }?.let { return it }
        val content = withContext(io) { storage.read() }
        if (content == LegacyContent.Unreadable) return Takeover.Failed
        val profiles =
            when (val json = (content as? LegacyContent.Found)?.profiles) {
                null -> emptyList()
                else -> legacyProfiles(json) ?: return Takeover.Failed
            }
        if (profiles.isEmpty()) return Takeover.Over
        val json = (content as LegacyContent.Found).addons
        val addons = if (json == null) LegacyAddons(emptyList(), emptyList()) else legacyAddons(json, profiles)
        return store.write { known() ?: Takeover.Taken(save(profiles, addons)) }
    }

    /** What an earlier start found, or null when this is the first one. */
    private fun UserDatabase.known(): Takeover? {
        val mark = settingQueriesQueries.deviceSetting(MARK).executeAsOneOrNull()
        val report = mark?.takeIf { it != DONE }?.let(::reportOf)
        return when {
            report != null -> Takeover.Taken(report)
            mark != null || profilesQueries.profiles().executeAsList().isNotEmpty() -> Takeover.Over
            else -> null
        }
    }

    private fun UserDatabase.save(
        profiles: List<LegacyProfile>,
        addons: LegacyAddons?,
    ): TakeoverReport {
        val ids =
            profiles.withIndex().associate { (place, profile) ->
                val createdAt = profile.createdAt.takeIf { it > 0 } ?: nowMillis()
                profilesQueries.insertProfile(profile.name, profile.avatar.key, place.toLong(), createdAt, profile.lastUsedAt)
                val id = profilesQueries.profiles().executeAsList().maxOf { it.id }
                profile.pin?.let { pin ->
                    val salt = Uuid.random().toByteArray()
                    profileQueriesQueries.setPin(pin.hash(salt), salt, id)
                }
                profile.key to id
            }
        addons?.taken?.forEach { addon ->
            // A manifest from the beginning of time is old, so this start asks for the present one.
            addonQueriesQueries.insertAddon(addon.url, addon.manifest, 0)
            val id = addonQueriesQueries.idOfAddon(addon.url).executeAsOne()
            addonQueriesQueries.insertForEverybody(id)
            addon.users.forEach { addonQueriesQueries.setEnabled(1, ids.getValue(it), id) }
        }
        val report =
            TakeoverReport(
                profiles = profiles.map { TakenProfile(it.name, it.avatar.key, it.pinWasLonger) },
                addons = addons?.taken.orEmpty().map { it.name },
                lostAddons = addons?.lost.orEmpty(),
                addonsUnreadable = addons == null,
            )
        mark(DodoJson.encodeToString(TakeoverReport.serializer(), report))
        return report
    }

    private fun UserDatabase.mark(value: String) {
        val _ = settingQueriesQueries.setDeviceSetting(MARK, value)
    }

    private fun reportOf(json: String): TakeoverReport? =
        try {
            DodoJson.decodeFromString(TakeoverReport.serializer(), json)
        } catch (_: SerializationException) {
            null
        }

    private companion object {
        const val MARK = "legacy_takeover"
        const val DONE = "done"
    }
}
