package app.dodora.dodostream.core.data.library

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlCursor
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.SqlPreparedStatement
import app.dodora.dodostream.core.data.db.DatabaseDrivers
import app.dodora.dodostream.core.data.db.DatabaseTest
import app.dodora.dodostream.core.data.db.OpenedUserDatabase
import app.dodora.dodostream.core.data.db.UserStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.runBlocking

/** A store with rows that other parts of the app would have written. Time moves only when a test says so. */
abstract class LibraryTest : DatabaseTest() {
    protected val watchedDrivers = WatchedDrivers(drivers)
    protected var now = NOW_MILLIS

    protected fun withStore(block: suspend CoroutineScope.(UserStore) -> Unit) =
        runBlocking {
            val store = UserStore(watchedDrivers)
            try {
                block(store)
            } finally {
                store.close()
            }
        }

    /** Runs plain SQL in one transaction. */
    protected suspend fun UserStore.sql(vararg statements: String) = write { statements.forEach { watchedDrivers.user.run(it) } }

    /** The first column of every row as text. */
    protected suspend fun UserStore.rows(sql: String): List<String> = read { watchedDrivers.user.rows(sql) }

    /** The steps in which SQLite would run [sql]. */
    protected suspend fun UserStore.plan(sql: String): List<String> =
        read {
            watchedDrivers.user
                .executeQuery(
                    identifier = null,
                    sql = "EXPLAIN QUERY PLAN $sql",
                    mapper = { cursor ->
                        val lines = mutableListOf<String>()
                        while (cursor.next().value) lines += cursor.getString(3).orEmpty()
                        QueryResult.Value(lines)
                    },
                    parameters = 0,
                ).value
        }

    protected suspend fun UserStore.addProfile() = write { profilesQueries.insertProfile("Ada", "fox", 0, 1, 1) }

    /** A title of profile 1 without episodes. */
    protected suspend fun UserStore.addTitle(
        id: Long,
        kind: String,
        profile: Long = 1,
    ) = sql(
        "INSERT INTO title(id,profile_id,kind,type,content_id,name,search_name,refresh_at,created_at) " +
            "VALUES($id,$profile,'$kind','$kind','tt$id','Title $id','title $id',0,1)",
    )

    /** Episodes in the order of [keys] such as `s1e1`, released at 1 unless [releasedAt] says otherwise. */
    protected suspend fun UserStore.addEpisodes(
        title: Long,
        vararg keys: String,
        releasedAt: Map<String, Long> = emptyMap(),
    ) = sql(
        *keys
            .mapIndexed { ordinal, key ->
                val (season, number) = key.removePrefix("s").split("e")
                "INSERT INTO episode(title_id,episode_key,video_id,season,number,ordinal,name,released_at) " +
                    "VALUES($title,'$key','tt$title:$season:$number',$season,$number,$ordinal,'Episode $key',${releasedAt[key] ?: 1})"
            }.toTypedArray(),
    )

    protected suspend fun UserStore.addPlay(
        title: Long,
        key: String,
        at: Long,
        timeKind: String = "exact",
        origin: String = "trakt",
    ) {
        val numbers = key.takeIf { it.startsWith("s") }?.removePrefix("s")?.split("e")
        sql(
            "INSERT INTO play(profile_id,title_id,episode_key,season,number,played_at,time_kind,origin,created_at) " +
                "SELECT profile_id,id,'$key',${numbers?.get(
                    0,
                )},${numbers?.get(1)},$at,'$timeKind','$origin',$at FROM title WHERE id=$title",
        )
    }

    protected suspend fun UserStore.connect(vararg services: String) =
        sql(*services.map { "INSERT INTO sync_state(profile_id,service,account_id,state) VALUES(1,'$it','x','done')" }.toTypedArray())

    /** What `title:key` pairs count as watched. */
    protected suspend fun UserStore.watched(): List<String> =
        rows("SELECT title_id||':'||episode_key FROM play WHERE removed_at IS NULL ORDER BY title_id,season,number,id")
}

/** Gives a test the open connection, tells it about every statement and lets it stop the app at one of them. */
class WatchedDrivers(
    private val drivers: DatabaseDrivers,
) : DatabaseDrivers by drivers {
    lateinit var user: SqlDriver
        private set

    /** Called for one statement at a time, although the store reads on several threads. */
    @Volatile
    var onStatement: (String) -> Unit = {}

    private fun report(sql: String) = synchronized(this) { onStatement(sql) }

    override fun openUser(): OpenedUserDatabase {
        val opened = drivers.openUser()
        user = Watched(opened.driver)
        return OpenedUserDatabase(user, opened.startedAnew)
    }

    private inner class Watched(
        private val driver: SqlDriver,
    ) : SqlDriver by driver {
        override fun execute(
            identifier: Int?,
            sql: String,
            parameters: Int,
            binders: (SqlPreparedStatement.() -> Unit)?,
        ): QueryResult<Long> {
            report(sql)
            return driver.execute(identifier, sql, parameters, binders)
        }

        override fun <R> executeQuery(
            identifier: Int?,
            sql: String,
            mapper: (SqlCursor) -> QueryResult<R>,
            parameters: Int,
            binders: (SqlPreparedStatement.() -> Unit)?,
        ): QueryResult<R> {
            report(sql)
            return driver.executeQuery(identifier, sql, mapper, parameters, binders)
        }
    }
}

/** The first column of every row as text. */
fun SqlDriver.rows(sql: String): List<String> =
    executeQuery(
        identifier = null,
        sql = sql,
        mapper = { cursor ->
            val rows = mutableListOf<String>()
            while (cursor.next().value) rows += cursor.getString(0).orEmpty()
            QueryResult.Value(rows)
        },
        parameters = 0,
    ).value
