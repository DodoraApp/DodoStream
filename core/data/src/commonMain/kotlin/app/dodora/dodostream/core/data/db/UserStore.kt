package app.dodora.dodostream.core.data.db

import app.cash.sqldelight.Query
import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import app.dodora.dodostream.core.data.db.user.UserDatabase
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.withContext

/**
 * The one way to `user.db`. Writes run one after the other, each block in a single transaction: it is on the disk as a
 * whole when [write] returns, or it never happened. Reads run beside them. The file is opened on first use, away from
 * the main thread.
 */
class UserStore(
    drivers: DatabaseDrivers,
    io: CoroutineDispatcher = Dispatchers.IO,
) {
    private class Opened(
        val file: OpenedUserDatabase,
    ) {
        val database = UserDatabase(file.driver)
    }

    private val writer = io.limitedParallelism(1)
    private val readers = io.limitedParallelism(READERS)
    private val lazyOpened = lazy { Opened(drivers.openUser()) }
    private val opened by lazyOpened

    /** Whether the saved data was damaged and the app begins with an empty database. */
    suspend fun startedAnew(): Boolean = withContext(writer) { opened.file.startedAnew }

    /** Runs [block] as one transaction. It cannot suspend, because SQLite ties a transaction to its thread. */
    suspend fun <T> write(block: UserDatabase.() -> T): T =
        withContext(writer) {
            opened.database.run {
                transactionWithResult {
                    // Changes nothing, but takes the lock for writing. SQLite waits for that lock only at the start: a
                    // transaction that has read before it writes fails at once if the file is locked for a moment.
                    opened.file.driver.execute(null, "DELETE FROM profile WHERE 0", 0)
                    block()
                }
            }
        }

    suspend fun <T> read(block: UserDatabase.() -> T): T = withContext(readers) { opened.database.block() }

    /** The rows of [query] now and after every write to its tables. */
    fun <T : Any> observe(query: UserDatabase.() -> Query<T>): Flow<List<T>> =
        flow { emitAll(opened.database.query().asFlow()) }.flowOn(readers).mapToList(readers)

    /** The result of [read] now and after every write to the tables of [queries]. It sees one state of all of them. */
    fun <T> observeTogether(
        queries: UserDatabase.() -> List<Query<*>>,
        read: UserDatabase.() -> T,
    ): Flow<T> =
        flow { emitAll(opened.database.queries().map { it.asFlow() }.merge()) }
            .conflate()
            .map { opened.database.run { transactionWithResult { read() } } }
            .flowOn(readers)

    suspend fun close() {
        withContext(writer) { if (lazyOpened.isInitialized()) opened.file.driver.close() }
    }

    private companion object {
        const val READERS = 3
    }
}
