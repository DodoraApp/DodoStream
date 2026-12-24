package app.dodora.dodostream.core.data.library

import app.dodora.dodostream.core.data.addons.AddonStore
import app.dodora.dodostream.core.data.addons.InstalledAddon
import app.dodora.dodostream.core.data.cache.Cached
import app.dodora.dodostream.core.data.cache.ResponseCache
import app.dodora.dodostream.core.data.db.UserStore
import app.dodora.dodostream.core.data.request.Importance
import app.dodora.dodostream.core.data.request.RequestError.Reason
import app.dodora.dodostream.core.data.stremio.StremioQueries
import app.dodora.dodostream.core.model.MetaDetail
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.TitleId
import app.dodora.dodostream.core.model.library.ExternalId
import app.dodora.dodostream.core.model.library.IdSource
import app.dodora.dodostream.core.model.library.TitleSource
import app.dodora.dodostream.core.model.library.toTitleAnswer
import app.dodora.dodostream.core.model.supportsResource
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

/**
 * Loads what the titles of the library lack, and renews them when they are due, so that no card waits until somebody opens
 * Details. [now] is the clock in epoch milliseconds.
 */
class Filling(
    private val store: UserStore,
    private val titles: TitleStore,
    private val addonStore: AddonStore,
    private val cache: ResponseCache,
    private val online: Flow<Boolean>,
    private val now: () -> Long,
) {
    /**
     * Works in the background until it is cancelled. Cancel it while the app is not visible and during playback; it goes on
     * where it stopped.
     */
    suspend fun run(profile: ProfileId) =
        coroutineScope {
            val addons = addonStore.addons(profile).stateIn(this)
            while (true) {
                awaitWork(profile, addons)
                // Read together with the due titles, because a change of the add-ons makes titles due.
                val current = addonStore.addons(profile).first()
                val postponedUntil =
                    titles
                        .due(profile, AT_ONCE)
                        .map { title -> async { fill(title, current) } }
                        .awaitAll()
                        .filterNotNull()
                        .maxOrNull()
                if (postponedUntil != null) delay((postponedUntil - now()).coerceAtLeast(SHORTEST_PAUSE))
            }
        }

    /** Returns when a title is due, an add-on is there to ask, the device is online and the limit of the day allows it. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private suspend fun awaitWork(
        profile: ProfileId,
        addons: StateFlow<List<InstalledAddon>>,
    ) {
        val nextRefresh = store.observe { fillingQueriesQueries.nextRefresh(profile.value) }.map { it.firstOrNull()?.at }
        combine(nextRefresh, addons, online) { at, installed, isOnline -> at.takeIf { isOnline && installed.isNotEmpty() } }
            .distinctUntilChanged()
            .mapLatest { at ->
                if (at == null) awaitCancellation()
                while (true) {
                    val wait = maxOf(at, limitEndsAt()) - now()
                    if (wait <= 0) break
                    // In small steps, because the time a device sleeps does not count.
                    delay(wait.coerceAtMost(LONGEST_PAUSE))
                }
            }.first()
    }

    private suspend fun limitEndsAt(): Long {
        val tried = store.read { fillingQueriesQueries.triedBefore(newer = A_DAY - 1L).executeAsOneOrNull() }
        return tried?.plus(1.days.inWholeMilliseconds) ?: 0
    }

    /** Returns null when the title was dealt with, or the time to come back when nobody could be asked. */
    private suspend fun fill(
        id: TitleId,
        addons: List<InstalledAddon>,
    ): Long? {
        val title = titles.title(id).first() ?: return null
        val names = listOf(title.contentId) + store.read { aliases(id) }.map { it.asContentId() }
        val asked =
            addons.mapNotNull { addon ->
                val name = names.find { addon.manifest.supportsResource("meta", title.type, it) }
                name?.let { addon to StremioQueries.meta(addon.url, title.type, it) }
            }
        // What is stored and fresh costs no request and does not count for the limit of the day.
        var fromNetwork = false
        val results =
            coroutineScope {
                asked
                    .map { (addon, query) ->
                        async {
                            val result =
                                cache
                                    .observe(query, Importance.Background)
                                    .onEach { if (!it.settled) fromNetwork = true }
                                    .first { it.settled }
                            addon to result
                        }
                    }.awaitAll()
            }

        val errors = results.mapNotNull { (_, result) -> result.error }
        val nobodyAsked = results.isNotEmpty() && results.all { (_, it) -> it is Cached.Failed && it.error.reason == Reason.Resting }
        // Neither says anything about the title, so it does not count as a try.
        if (nobodyAsked || errors.any { it.reason == Reason.Offline }) return errors.mapNotNull { it.retryAt }.minOrNull() ?: now()

        val answers =
            results.mapNotNull { (addon, result) ->
                (result as? Cached.Found)?.value?.toTitleAnswer(title.kind, addon.id)
            }
        val _ = titles.refresh(id, TitleSource.Loaded(answers, everyAddonAnswered = errors.isEmpty(), asked = fromNetwork))
        return null
    }

    private val Cached<MetaDetail>.error
        get() =
            when (this) {
                is Cached.Failed -> error
                is Cached.Found -> error
                Cached.Loading, Cached.NothingFound -> null
            }

    /** As add-ons write it: `tt2560140` or `kitsu:41982`. */
    private fun ExternalId.asContentId() = if (source == IdSource.Addon || source == IdSource.Imdb) value else "${source.key}:$value"

    // All start values.
    companion object {
        const val AT_ONCE = 2

        /** Titles in 24 hours, so that a large import does not flood the add-ons. */
        const val A_DAY = 200
        private val SHORTEST_PAUSE = 1.minutes.inWholeMilliseconds
        private val LONGEST_PAUSE = 1.hours.inWholeMilliseconds
    }
}
