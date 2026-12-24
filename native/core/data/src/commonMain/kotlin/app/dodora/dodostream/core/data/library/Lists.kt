package app.dodora.dodostream.core.data.library

import app.dodora.dodostream.core.data.db.UserStore
import app.dodora.dodostream.core.data.db.user.UserDatabase
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.TitleId
import app.dodora.dodostream.core.model.library.ListEntry
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

interface ListRepository {
    /** The whole list, latest addition first. Sorting, filters and search work on it without asking again. */
    fun myList(profile: ProfileId): Flow<List<ListEntry>>

    /**
     * The titles of My List with nothing left to watch now. True means for good: a movie, or a series that ended. An
     * episode released while the flow is collected counts with the next collection.
     */
    fun caughtUp(profile: ProfileId): Flow<Map<TitleId, Boolean>>

    fun isInMyList(title: TitleId): Flow<Boolean>

    suspend fun add(title: TitleId)

    suspend fun remove(title: TitleId): Undo

    /** Removes [titles] in one go. */
    suspend fun remove(titles: List<TitleId>): Undo
}

/** My List in `user.db`. Every change is one transaction together with what the services have to hear of it. */
class ListStore(
    private val store: UserStore,
    private val nowMillis: () -> Long,
) : ListRepository {
    override fun myList(profile: ProfileId): Flow<List<ListEntry>> =
        store
            .observe { journalQueriesQueries.myList(profile.value) }
            .map { rows -> rows.map { it.toEntry() } }
            .distinctUntilChanged()

    override fun caughtUp(profile: ProfileId): Flow<Map<TitleId, Boolean>> =
        flow {
            val now = nowMillis()
            emitAll(store.observe { journalQueriesQueries.caughtUp(profile.value, now) })
        }.map { rows -> rows.associate { TitleId(it.id) to it.finished } }.distinctUntilChanged()

    override fun isInMyList(title: TitleId): Flow<Boolean> =
        store.observe { journalQueriesQueries.addedAt(title.value) }.map { it.isNotEmpty() }.distinctUntilChanged()

    override suspend fun add(title: TitleId) = store.write { addIfMissing(title, addedAt = nowMillis()) }

    override suspend fun remove(title: TitleId): Undo = remove(listOf(title))

    override suspend fun remove(titles: List<TitleId>): Undo {
        val removed =
            store.write {
                titles.mapNotNull { title ->
                    val addedAt = journalQueriesQueries.addedAt(title.value).executeAsOneOrNull() ?: return@mapNotNull null
                    journalQueriesQueries.removeFromMyList(title = title.value, now = nowMillis())
                    title to addedAt
                }
            }
        return Undo { store.write { removed.forEach { (title, addedAt) -> addIfMissing(title, addedAt) } } }
    }

    private fun UserDatabase.addIfMissing(
        title: TitleId,
        addedAt: Long,
    ) {
        if (journalQueriesQueries.addedAt(title.value).executeAsOneOrNull() == null) {
            journalQueriesQueries.addToMyList(title = title.value, addedAt = addedAt, now = nowMillis())
        }
    }
}
