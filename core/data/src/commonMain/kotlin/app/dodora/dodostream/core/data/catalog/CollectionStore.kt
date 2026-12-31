package app.dodora.dodostream.core.data.catalog

import app.dodora.dodostream.core.data.addons.AddonStore
import app.dodora.dodostream.core.data.addons.InstalledAddon
import app.dodora.dodostream.core.data.cache.Cached
import app.dodora.dodostream.core.data.cache.ResponseCache
import app.dodora.dodostream.core.data.request.Importance
import app.dodora.dodostream.core.data.request.RequestError
import app.dodora.dodostream.core.data.stremio.StremioQueries
import app.dodora.dodostream.core.model.MetaDetail
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.olderCollectionBlock
import app.dodora.dodostream.core.model.rules.CollectionAddon
import app.dodora.dodostream.core.model.rules.CollectionParts
import app.dodora.dodostream.core.model.rules.collectionParts
import app.dodora.dodostream.core.model.supportsResource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow

/** The first unmerged metadata answer with a collection block, and its resolved parts. */
sealed interface CollectionAnswer {
    data object Loading : CollectionAnswer

    data class Ready(
        val title: MetaDetail,
        val parts: CollectionParts,
    ) : CollectionAnswer

    data object Empty : CollectionAnswer

    data object NotInstalled : CollectionAnswer

    data class Failed(
        val error: RequestError,
    ) : CollectionAnswer
}

/** Asks one add-on at a time, in the profile's order, until one describes the title as a collection. */
class CollectionStore(
    private val addons: AddonStore,
    private val cache: ResponseCache,
) {
    fun collection(
        profile: ProfileId,
        type: String,
        id: String,
        importance: Importance,
        fromCollectionCatalog: Boolean = false,
    ): Flow<CollectionAnswer> =
        flow {
            emit(CollectionAnswer.Loading)
            val active = addons.addons(profile).first()
            if (active.isEmpty()) {
                emit(CollectionAnswer.NotInstalled)
                return@flow
            }
            var failure: RequestError? = null
            for (addon in active.filter { it.knows(type, id) }) {
                when (val answer = cache.observe(StremioQueries.meta(addon.url, type, id), importance).first { it.settled }) {
                    is Cached.Found -> {
                        val title = answer.value
                        val block = title.collection ?: title.olderCollectionBlock(fromCollectionCatalog)
                        if (block != null) {
                            val parts =
                                collectionParts(
                                    block = block,
                                    answered = addon.collectionAddon(),
                                    activeAddons = active.map { it.collectionAddon() },
                                    collectionName = title.name,
                                    collectionType = title.type,
                                )
                            if (parts.parts.isEmpty() && parts.nestedCollections.isEmpty() && block.sources.isNotEmpty()) {
                                emit(CollectionAnswer.NotInstalled)
                            } else {
                                emit(CollectionAnswer.Ready(title = title, parts = parts))
                            }
                            return@flow
                        }
                        failure = answer.error ?: failure
                    }

                    is Cached.Failed -> {
                        failure = answer.error
                    }

                    else -> {
                        // Loading never settles; NothingFound has no collection block.
                    }
                }
            }
            val error = failure
            emit(if (error == null) CollectionAnswer.Empty else CollectionAnswer.Failed(error))
        }

    /** Asks the add-ons that may know this title again, without putting their addresses in the UI state. */
    suspend fun retry(
        profile: ProfileId,
        type: String,
        id: String,
    ) {
        addons.addons(profile).first().filter { it.knows(type, id) }.forEach { cache.retry(it.url) }
    }

    private fun InstalledAddon.knows(
        type: String,
        id: String,
    ) = manifest.supportsResource("meta", type, id)

    private fun InstalledAddon.collectionAddon() = CollectionAddon(manifest.id, url, manifest.catalogs)
}
