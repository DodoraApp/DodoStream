package app.dodora.dodostream.core.data.addons

import app.dodora.dodostream.core.data.db.UserStore
import app.dodora.dodostream.core.data.db.user.InstalledAddons
import app.dodora.dodostream.core.data.db.user.UserDatabase
import app.dodora.dodostream.core.data.request.Importance
import app.dodora.dodostream.core.data.request.RequestError
import app.dodora.dodostream.core.data.request.RequestLayer
import app.dodora.dodostream.core.data.stremio.StremioClient
import app.dodora.dodostream.core.model.AddonId
import app.dodora.dodostream.core.model.DodoJson
import app.dodora.dodostream.core.model.Manifest
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.isInHomeNetwork
import app.dodora.dodostream.core.model.manifestAddress
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds

/**
 * An add-on, installed once for everybody. [users] are the profiles that use it. [url] is its identity and may hold a
 * personal key, so it never gets into a log.
 */
data class InstalledAddon(
    val id: AddonId,
    val url: String,
    val manifest: Manifest,
    val users: Set<ProfileId>,
    /** Since when it does not answer, or null when it does. */
    val failingSince: Long?,
)

/** What it takes to undo a removal. */
class RemovedAddon internal constructor(
    internal val id: AddonId,
    internal val users: Set<ProfileId>,
    internal val order: List<AddonId>,
)

/** An add-on that answered and can be installed. [json] is its manifest as it was sent. */
class FoundAddon(
    val url: String,
    val manifest: Manifest,
    internal val json: String,
) {
    /** It does nothing until it is set up on its own page, which leads to another address. */
    val needsSetup: Boolean get() = manifest.behaviorHints?.configurationRequired == true
}

/**
 * The add-ons of the app, in one order for everybody. [now] is the clock in epoch milliseconds. [allowHomeNetwork] asks the
 * user where the system wants that, and tells whether the app may reach servers at home.
 */
class AddonStore(
    private val store: UserStore,
    private val client: StremioClient,
    private val requests: RequestLayer,
    private val allowHomeNetwork: suspend () -> Boolean = { true },
    private val now: () -> Long,
) {
    val installed: Flow<List<InstalledAddon>> =
        store
            .observe { addonQueriesQueries.installedAddons() }
            .distinctUntilChanged()
            .map { it.toAddons() }

    /** The add-ons that [profile] uses. */
    fun addons(profile: ProfileId): Flow<List<InstalledAddon>> = installed.map { list -> list.filter { profile in it.users } }

    private fun List<InstalledAddons>.toAddons() =
        groupBy { it.id }.values.mapNotNull { rows ->
            val addon = rows.first()
            val manifest = runCatching { DodoJson.decodeFromString(Manifest.serializer(), addon.manifest) }.getOrNull()
            val users = rows.filter { it.enabled == 1L }.map { ProfileId(it.profile_id) }.toSet()
            manifest?.let { InstalledAddon(AddonId(addon.id), addon.url, it, users, addon.failing_since) }
        }

    /** Asks for the add-on at [address], as people paste it. Throws a [RequestError] that says why there is none. */
    suspend fun find(address: String): FoundAddon {
        val url = manifestAddress(address) ?: throw RequestError(RequestError.Reason.BadAddress)
        // Without it such a request only ends in silence.
        if (isInHomeNetwork(url) && !allowHomeNetwork()) throw RequestError(RequestError.Reason.HomeNetworkForbidden)
        return client.fetchManifest(url)
    }

    /**
     * Installs [addon] at the end of the list, used by [profile] only. Two settings of one add-on have two addresses and
     * stand side by side. One that is already there keeps its place and its users.
     */
    suspend fun install(
        profile: ProfileId,
        addon: FoundAddon,
    ): AddonId =
        writeAddons {
            save(addon).also { id ->
                addonQueriesQueries.insertForEverybody(id.value)
                addonQueriesQueries.setEnabled(1, profile.value, id.value)
            }
        }

    /** Installs [addon] at the end of the list, used by nobody until somebody switches it on. */
    suspend fun install(addon: FoundAddon): AddonId =
        writeAddons {
            save(addon).also { id -> addonQueriesQueries.insertForEverybody(id.value) }
        }

    /** Sets whether [profile] uses the add-on. */
    suspend fun setUsed(
        profile: ProfileId,
        addon: AddonId,
        used: Boolean,
    ) {
        writeAddons {
            if (order().contains(addon)) {
                addonQueriesQueries.insertForEverybody(addon.value)
                addonQueriesQueries.setEnabled(if (used) 1 else 0, profile.value, addon.value)
            }
        }
    }

    /** Puts the add-ons in this [order]. One that is missing there, because it is new, follows at the end. */
    suspend fun reorder(order: List<AddonId>) = writeAddons { place(order) }

    /** Removes the add-on for everybody and gives back what [restore] needs. Null when it was not there. */
    suspend fun remove(addon: AddonId): RemovedAddon? =
        writeAddons {
            val order = order()
            if (addon !in order) return@writeAddons null
            val removed = RemovedAddon(addon, usersOf(addon), order)
            addonQueriesQueries.deleteForEverybody(addon.value)
            removed
        }

    /** Undoes a removal: the add-on is back in its place, with its users. Nothing happens when its address is in use again. */
    suspend fun restore(removed: RemovedAddon) =
        writeAddons {
            addonQueriesQueries.insertForEverybody(removed.id.value)
            removed.users.forEach { addonQueriesQueries.setEnabled(1, it.value, removed.id.value) }
            place(removed.order)
        }

    /** For how long the add-on has not answered, or null when it does. */
    fun silence(addon: InstalledAddon): Duration? = addon.failingSince?.let { (now() - it).coerceAtLeast(0).milliseconds }

    /** Asks the add-on at once, even while it rests. Throws a [RequestError] when it still does not answer. */
    suspend fun retry(addon: InstalledAddon) = renew(addon.url, Importance.Opened)

    /** The add-on was set up anew on its page: its manifest is loaded, and titles it told about are asked for again. */
    suspend fun refresh(addon: InstalledAddon) {
        renew(addon.url, Importance.Opened)
        store.write { addon.users.forEach { fillingQueriesQueries.askAgainForLoaded(it.value) } }
    }

    /** Remembers which add-ons answer, until it is cancelled. */
    suspend fun watchHealth() {
        var known = emptyMap<String, Long?>()
        requests.health.collect { health ->
            val changed = health.filter { (url, since) -> url !in known || known[url] != since }
            known = health
            if (changed.isEmpty()) return@collect
            store.write {
                changed.forEach { (url, since) ->
                    with(addonQueriesQueries) { if (since == null) setWorking(now(), url) else setFailing(since, url) }
                }
            }
        }
    }

    /** Loads the manifests that are older than an hour, so that a new catalog of an add-on appears by itself. */
    suspend fun renewManifests() {
        val old = store.read { addonQueriesQueries.oldManifests(now() - MANIFEST_AGE).executeAsList() }
        for (url in old) {
            try {
                renew(url, Importance.Background)
            } catch (_: RequestError) {
                // The old one stays in use, and the next start asks again.
            }
        }
    }

    private suspend fun renew(
        url: String,
        importance: Importance,
    ) {
        val found = client.fetchManifest(url, importance)
        store.write { addonQueriesQueries.updateManifest(found.json, now(), url) }
    }

    /** Changes the add-ons. Profiles that use others afterwards, or in another order, get their titles merged anew. */
    private suspend fun <T> writeAddons(change: UserDatabase.() -> T): T =
        store.write {
            val before = usedAddresses()
            val result = change()
            usedAddresses().forEach { (profile, now) ->
                val known = before[profile].orEmpty()
                when {
                    now == known -> Unit

                    // One at the end can only fill gaps.
                    now.take(known.size) == known -> fillingQueriesQueries.askAgainForIncomplete(profile)

                    else -> fillingQueriesQueries.askAgainForLoaded(profile)
                }
            }
            result
        }

    private fun UserDatabase.usedAddresses(): Map<Long, List<String>> =
        rows().groupBy({ it.profile_id }) { row -> row.url.takeIf { row.enabled == 1L } }.mapValues { (_, urls) -> urls.filterNotNull() }

    private fun UserDatabase.save(addon: FoundAddon): AddonId {
        addonQueriesQueries.insertAddon(addon.url, addon.json, now())
        addonQueriesQueries.updateManifest(addon.json, now(), addon.url)
        return AddonId(addonQueriesQueries.idOfAddon(addon.url).executeAsOne())
    }

    private fun UserDatabase.rows() = addonQueriesQueries.installedAddons().executeAsList()

    private fun UserDatabase.order(): List<AddonId> = rows().map { AddonId(it.id) }.distinct()

    private fun UserDatabase.usersOf(addon: AddonId): Set<ProfileId> =
        rows().filter { it.id == addon.value && it.enabled == 1L }.map { ProfileId(it.profile_id) }.toSet()

    private fun UserDatabase.place(order: List<AddonId>) {
        val present = order()
        (order.filter { it in present } + (present - order.toSet())).forEachIndexed { place, addon ->
            addonQueriesQueries.setPlace(place.toLong(), addon.value)
        }
    }

    private companion object {
        val MANIFEST_AGE = 1.hours.inWholeMilliseconds
    }
}
