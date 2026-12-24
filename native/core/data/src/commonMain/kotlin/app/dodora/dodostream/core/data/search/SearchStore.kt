package app.dodora.dodostream.core.data.search

import app.dodora.dodostream.core.data.cache.Cached
import app.dodora.dodostream.core.data.catalog.Catalog
import app.dodora.dodostream.core.data.catalog.CatalogStore
import app.dodora.dodostream.core.data.db.UserStore
import app.dodora.dodostream.core.data.db.user.Recent_search
import app.dodora.dodostream.core.data.db.user.SuggestedTitles
import app.dodora.dodostream.core.data.db.user.UserDatabase
import app.dodora.dodostream.core.data.library.Undo
import app.dodora.dodostream.core.model.MetaPreview
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.library.titleKindOf
import app.dodora.dodostream.core.model.search.NameIndex
import app.dodora.dodostream.core.model.search.searchKey
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.transformWhile
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/** A title that is already on the device. [inLibrary] says that the library knows it, which also keeps its pictures. */
data class KnownTitle(
    val title: MetaPreview,
    val inLibrary: Boolean,
)

/** Searching: what was looked for before and what the device knows by itself. */
class SearchStore(
    private val catalogs: CatalogStore,
    private val store: UserStore,
    private val nowMillis: () -> Long,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    /** What [profile] searched for, latest first. */
    fun recent(profile: ProfileId): Flow<List<String>> =
        store
            .observe { searchQueriesQueries.recentSearches(profile.value) }
            .map { rows -> rows.map { it.query } }
            .distinctUntilChanged()

    suspend fun remember(
        profile: ProfileId,
        text: String,
    ) = store.write<Unit> {
        searchQueriesQueries.rememberSearch(key = searchKey(text), query = text.trim(), at = nowMillis(), profile = profile.value)
        searchQueriesQueries.forgetOldSearches(profile.value, KEPT)
    }

    suspend fun forget(
        profile: ProfileId,
        text: String,
    ): Undo =
        forget(profile) {
            val key = searchKey(text)
            searchQueriesQueries.recentSearch(profile.value, key).executeAsList().also {
                searchQueriesQueries.forgetSearch(profile.value, key)
            }
        }

    suspend fun forgetAll(profile: ProfileId): Undo =
        forget(profile) {
            searchQueriesQueries.recentSearches(profile.value).executeAsList().also { searchQueriesQueries.forgetSearches(profile.value) }
        }

    private suspend fun forget(
        profile: ProfileId,
        remove: UserDatabase.() -> List<Recent_search>,
    ): Undo {
        val removed = store.write(remove)
        return Undo {
            store.write {
                removed.forEach { searchQueriesQueries.rememberSearch(it.search_key, it.query, it.searched_at, profile.value) }
                searchQueriesQueries.forgetOldSearches(profile.value, KEPT)
            }
        }
    }

    /**
     * Asks each of [catalogs] once for [text], a few at a time, and gives every answer on as it comes. It ends when all
     * have answered; whoever stops listening calls the rest off.
     */
    fun ask(
        catalogs: List<Catalog>,
        text: String,
    ): Flow<Pair<Catalog, Cached<List<MetaPreview>>>> =
        channelFlow {
            val turns = Semaphore(AT_ONCE)
            catalogs.forEach { catalog ->
                launch {
                    turns.withPermit {
                        this@SearchStore
                            .catalogs
                            .matches(catalog, text)
                            .transformWhile { answer ->
                                emit(answer)
                                !answer.settled
                            }.collect { send(catalog to it) }
                    }
                }
            }
        }

    /** Asks [catalogs] again that failed, at once and not only when their add-ons may be asked by themselves. */
    fun askAgain(
        catalogs: List<Catalog>,
        text: String,
    ): Flow<Pair<Catalog, Cached<List<MetaPreview>>>> =
        flow {
            catalogs.distinctBy { it.manifestUrl }.forEach { this@SearchStore.catalogs.retry(it) }
            emitAll(ask(catalogs, text))
        }

    /** Every title to suggest without asking an add-on: the library first, then what the catalogs answered last. */
    fun known(profile: ProfileId): Flow<NameIndex<KnownTitle>> =
        combine(
            store.observe { searchQueriesQueries.suggestedTitles(profile.value) },
            flow {
                // The library is there at once; the catalogs take a moment to read.
                emit(emptyList())
                emit(catalogs.storedTitles(profile))
            },
        ) { library, stored ->
            val all = library.map { KnownTitle(it.toPreview(), inLibrary = true) } + stored.map { KnownTitle(it, inLibrary = false) }
            NameIndex(all.distinctBy { titleKindOf(it.title.type) to it.title.id }) { it.title.name }
        }.flowOn(io)

    private fun SuggestedTitles.toPreview() =
        MetaPreview(
            id = content_id,
            type = type,
            name = name,
            poster = poster,
            posterShape = poster_shape,
            background = background,
            logo = logo,
            releaseInfo = year?.toString(),
        )

    private companion object {
        /** More than fit on a screen would only have to be cleared up. Start value. */
        const val KEPT = 10L

        const val AT_ONCE = 3
    }
}
