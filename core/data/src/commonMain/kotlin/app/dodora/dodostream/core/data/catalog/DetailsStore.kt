package app.dodora.dodostream.core.data.catalog

import app.dodora.dodostream.core.data.addons.AddonStore
import app.dodora.dodostream.core.data.addons.InstalledAddon
import app.dodora.dodostream.core.data.cache.Cached
import app.dodora.dodostream.core.data.cache.ResponseCache
import app.dodora.dodostream.core.data.request.Importance
import app.dodora.dodostream.core.data.stremio.StremioQueries
import app.dodora.dodostream.core.model.AddonId
import app.dodora.dodostream.core.model.MetaDetail
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.rules.mergeMeta
import app.dodora.dodostream.core.model.supportsResource
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/** What the add-ons say about one title so far. [answers] are in the user's order of add-ons. */
data class Details(
    val answers: List<Pair<AddonId, MetaDetail>> = emptyList(),
    /** Whether nothing more is on its way for now. */
    val settled: Boolean = false,
    /** Whether nobody failed, also when nobody knows the title. */
    val everyAddonAnswered: Boolean = false,
) {
    val merged: MetaDetail? = mergeMeta(answers.map { it.second })
}

/** The metadata of a title from every add-on that may know it: one request each, or none when it is stored and fresh. */
class DetailsStore(
    private val addons: AddonStore,
    private val cache: ResponseCache,
) {
    @OptIn(ExperimentalCoroutinesApi::class)
    fun details(
        profile: ProfileId,
        type: String,
        id: String,
        importance: Importance,
    ): Flow<Details> =
        asked(profile, type, id)
            .flatMapLatest { asked ->
                if (asked.isEmpty()) return@flatMapLatest flowOf(Details(settled = true, everyAddonAnswered = true))
                combine(asked.map { cache.observe(StremioQueries.meta(it.second, type, id), importance) }) { answers ->
                    Details(
                        answers =
                            asked.zip(answers.asList()).mapNotNull { (addon, answer) ->
                                (answer as? Cached.Found)?.value?.let { addon.first to it }
                            },
                        settled = answers.all { it.settled },
                        everyAddonAnswered = answers.none { it is Cached.Failed || (it is Cached.Found && it.error != null) },
                    )
                }
            }.distinctUntilChanged()

    /** Whether an add-on of [profile] may know a title, by type and ID. Nobody is asked. */
    fun mayKnow(profile: ProfileId): Flow<(type: String, id: String) -> Boolean> =
        addons.addons(profile).map { list -> { type, id -> list.any { it.knows(type, id) } } }

    /** "Try again": every add-on that may know the title is asked at once. */
    suspend fun retry(
        profile: ProfileId,
        type: String,
        id: String,
    ) = asked(profile, type, id).first().forEach { (_, url) -> cache.retry(url) }

    private fun asked(
        profile: ProfileId,
        type: String,
        id: String,
    ): Flow<List<Pair<AddonId, String>>> =
        addons
            .addons(profile)
            .map { list -> list.filter { it.knows(type, id) }.map { it.id to it.url } }
            .distinctUntilChanged()

    private fun InstalledAddon.knows(
        type: String,
        id: String,
    ) = manifest.supportsResource("meta", type, id)
}
