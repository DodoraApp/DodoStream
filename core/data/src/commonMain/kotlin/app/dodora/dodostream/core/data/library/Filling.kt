package app.dodora.dodostream.core.data.library

import app.cash.sqldelight.Query
import app.dodora.dodostream.core.data.addons.AddonStore
import app.dodora.dodostream.core.data.addons.InstalledAddon
import app.dodora.dodostream.core.data.cache.Cached
import app.dodora.dodostream.core.data.cache.Look
import app.dodora.dodostream.core.data.cache.ResponseCache
import app.dodora.dodostream.core.data.db.UserStore
import app.dodora.dodostream.core.data.db.user.UserDatabase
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/**
 * Loads what the titles of the library lack. Those on the screen come first and are renewed when they are due. Behind them all
 * others are loaded once, slower, in the order of Continue Watching, My List and History: a library may hold thousands, and
 * add-ons count the requests of an address. [now] is the clock in epoch milliseconds.
 */
class Filling(
    private val store: UserStore,
    private val titles: TitleStore,
    private val addonStore: AddonStore,
    private val cache: ResponseCache,
    private val online: Flow<Boolean>,
    private val now: () -> Long,
) {
    /** In the order in which they appeared. A title that is there twice stays until both are gone. */
    private val onScreen = MutableStateFlow(emptyList<TitleId>())

    /** A card or row of [title] appeared. [hide] takes it back. */
    fun show(title: TitleId) = onScreen.update { it + title }

    fun hide(title: TitleId) = onScreen.update { it - title }

    /**
     * Works in the background until it is cancelled. Cancel it while the app is not visible; it goes on where it stopped.
     */
    suspend fun run(profile: ProfileId) =
        coroutineScope {
            launch { cache.disproved.collect(::askAgain) }
            val addons = addonStore.addons(profile).stateIn(this)
            val postponed = mutableMapOf<TitleId, Long>()
            var asked = addons.value
            var pause = SHORTEST_PAUSE
            var rest = SHORTEST_REST
            var lastRequest = 0L
            while (true) {
                val title = nextTitle(profile, addons, postponed, restUntil = lastRequest + rest.inWholeMilliseconds)
                // Read after the title was chosen, because a change of the add-ons makes titles due.
                val current = addonStore.addons(profile).first()
                if (current != asked) postponed.clear()
                asked = current
                val result = fill(title, current)
                if (result.postponedUntil != null) postponed[title] = maxOf(result.postponedUntil, now() + SHORTEST_WAIT)
                if (result.failed) {
                    pause = (pause * 2).coerceAtMost(LONGEST_PAUSE)
                    rest = (rest * 2).coerceAtMost(LONGEST_REST)
                } else if (result.fromNetwork) {
                    pause = SHORTEST_PAUSE
                    rest = SHORTEST_REST
                }
                if (result.fromNetwork) {
                    lastRequest = now()
                    delay(pause)
                }
            }
        }

    /** An add-on said [look] about several titles: those that got it are due again. */
    private suspend fun askAgain(look: Look) =
        store.write {
            fillingQueriesQueries.askAgainForNamed(look.name)
            look.poster?.let { fillingQueriesQueries.askAgainForPictured(it) }
        }

    /**
     * Returns when a title is due, an add-on is there to ask and the device is online. What nobody sees waits until
     * [restUntil]; a card that appears meanwhile does not.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    private suspend fun nextTitle(
        profile: ProfileId,
        addons: StateFlow<List<InstalledAddon>>,
        postponed: Map<TitleId, Long>,
        restUntil: Long,
    ): TitleId {
        val wanted = onScreen.map { it.distinct() }.distinctUntilChanged().flatMapLatest { observeWanted(profile, it) }
        return combine(wanted, addons, online) { titles, installed, isOnline -> titles.takeIf { isOnline && installed.isNotEmpty() } }
            .distinctUntilChanged()
            .mapLatest { titles ->
                val waiting =
                    titles.orEmpty().map {
                        it.copy(dueAt = maxOf(it.dueAt, postponed[it.id] ?: 0, if (it.isShown) 0 else restUntil))
                    }
                if (waiting.isEmpty()) awaitCancellation()
                var next: Wanted? = null
                while (next == null) {
                    val time = now()
                    next = waiting.find { it.dueAt <= time }
                    // In small steps, because the time a device sleeps does not count.
                    if (next == null) delay((waiting.minOf { it.dueAt } - time).coerceAtMost(LONGEST_WAIT))
                }
                next.id
            }.first()
    }

    /** In the order in which they are loaded. */
    private fun observeWanted(
        profile: ProfileId,
        shown: List<TitleId>,
    ): Flow<List<Wanted>> =
        store.observeTogether({ hiddenQueries(profile) }) {
            val places = shown.withIndex().associate { (place, id) -> id.value to place }
            val visible =
                fillingQueriesQueries
                    .shownTitles(profile.value, places.keys) { id, dueAt -> Wanted(TitleId(id), dueAt, isShown = true) }
                    .executeAsList()
                    .sortedBy { places[it.id.value] }
            (visible + hiddenQueries(profile).flatMap { it.executeAsList() }).distinctBy { it.id }
        }

    private fun UserDatabase.hiddenQueries(profile: ProfileId): List<Query<Wanted>> =
        with(fillingQueriesQueries) {
            val hidden = { id: Long, dueAt: Long -> Wanted(TitleId(id), dueAt, isShown = false) }
            listOf(
                begunTitles(profile.value, NEXT, hidden),
                runningSeries(profile.value, playedAfter = now() - RUNNING, mapper = hidden),
                listedTitles(profile.value, NEXT, hidden),
                playedTitles(profile.value, NEXT, hidden),
            )
        }

    private data class Wanted(
        val id: TitleId,
        val dueAt: Long,
        val isShown: Boolean,
    )

    /** [postponedUntil] is null when the title was dealt with, or the time to come back when nobody could be asked. */
    private class Filled(
        val fromNetwork: Boolean = false,
        val failed: Boolean = false,
        val postponedUntil: Long? = null,
    )

    private suspend fun fill(
        id: TitleId,
        addons: List<InstalledAddon>,
    ): Filled {
        val title = titles.title(id).first() ?: return Filled()
        val names = listOf(title.contentId) + store.read { aliases(id) }.map { it.asContentId() }
        val asked =
            addons.mapNotNull { addon ->
                val name = names.find { addon.manifest.supportsResource("meta", title.type, it) }
                name?.let { addon to StremioQueries.meta(addon.url, title.type, it) }
            }
        // What is stored and fresh costs no request, so nobody has to wait after it.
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
        if (nobodyAsked || errors.any { it.reason == Reason.Offline }) {
            return Filled(postponedUntil = errors.mapNotNull { it.retryAt }.minOrNull() ?: now())
        }

        val answers =
            results.mapNotNull { (addon, result) ->
                (result as? Cached.Found)?.value?.toTitleAnswer(title.kind, addon.id)
            }
        val _ = titles.refresh(id, TitleSource.Loaded(answers, everyAddonAnswered = errors.isEmpty()))
        return Filled(fromNetwork, failed = errors.any { it.reason != Reason.Resting })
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
    private companion object {
        /** Titles of each list that are looked at together. More than one, because some may have to wait. */
        const val NEXT = 20L

        /** A series counts as running while somebody watched it within this time. */
        val RUNNING = 365.days.inWholeMilliseconds

        /** After a request, so that there is room for what somebody opens. It doubles while requests fail. */
        val SHORTEST_PAUSE = 500.milliseconds
        val LONGEST_PAUSE = 5.seconds

        /** The same before a title that nobody sees. */
        val SHORTEST_REST = 2.seconds
        val LONGEST_REST = 1.minutes
        val SHORTEST_WAIT = 1.minutes.inWholeMilliseconds
        val LONGEST_WAIT = 1.hours.inWholeMilliseconds
    }
}
