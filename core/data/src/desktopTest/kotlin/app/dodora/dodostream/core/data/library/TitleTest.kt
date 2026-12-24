package app.dodora.dodostream.core.data.library

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.dodora.dodostream.core.data.db.DatabaseDrivers
import app.dodora.dodostream.core.data.db.DatabaseTest
import app.dodora.dodostream.core.data.db.OpenedUserDatabase
import app.dodora.dodostream.core.data.db.UserStore
import app.dodora.dodostream.core.model.AddonId
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.TitleId
import app.dodora.dodostream.core.model.library.EpisodeRef
import app.dodora.dodostream.core.model.library.ExternalId
import app.dodora.dodostream.core.model.library.IdSource
import app.dodora.dodostream.core.model.library.ListedVideo
import app.dodora.dodostream.core.model.library.TitleAnswer
import app.dodora.dodostream.core.model.library.TitleFields
import app.dodora.dodostream.core.model.library.TitleKind
import app.dodora.dodostream.core.model.library.TitleSource
import app.dodora.dodostream.core.model.library.episodeList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.runBlocking

/** A [TitleStore] on a real file with two profiles (1 and 2) and two add-ons (1 and 2) that both profiles use. */
abstract class TitleTest : DatabaseTest() {
    protected var now = NOW_MILLIS
    protected lateinit var db: SqlDriver
    protected lateinit var user: UserStore
    protected lateinit var titles: TitleStore
    protected val ada = ProfileId(1)
    protected val ben = ProfileId(2)

    protected fun test(block: suspend CoroutineScope.() -> Unit) =
        runBlocking {
            val capturing =
                object : DatabaseDrivers by drivers {
                    override fun openUser(): OpenedUserDatabase = drivers.openUser().also { db = it.driver }
                }
            user = UserStore(capturing)
            titles = TitleStore(user) { now }
            try {
                user.write {
                    profilesQueries.insertProfile("Ada", "fox", 0, 1, 1)
                    profilesQueries.insertProfile("Ben", "owl", 1, 1, 1)
                }
                db.run("INSERT INTO addon(id,url,manifest,manifest_at,installed_at) VALUES(1,'a','{}',1,1),(2,'b','{}',1,1)")
                db.run("INSERT INTO profile_addon VALUES(1,1,0,1),(1,2,1,1),(2,1,0,1),(2,2,1,1)")
                block()
            } finally {
                user.close()
            }
        }

    protected fun series(
        contentId: String,
        vararg ids: Pair<IdSource, String>,
        videos: List<ListedVideo> = emptyList(),
        fields: TitleFields = TitleFields(name = contentId),
        addon: Long = 1,
        kind: TitleKind = TitleKind.Series,
    ) = TitleAnswer(
        kind = kind,
        type = kind.key,
        contentId = contentId,
        ids = ids.map { (source, value) -> ExternalId(source, value) },
        fields = fields,
        episodes = episodeList(contentId, videos),
        addon = AddonId(addon),
    )

    protected fun movie(
        contentId: String,
        vararg ids: Pair<IdSource, String>,
        fields: TitleFields = TitleFields(name = contentId),
    ) = series(contentId, *ids, fields = fields, kind = TitleKind.Movie)

    protected fun video(
        season: Int,
        number: Int,
        name: String? = null,
        day: Int? = null,
        refs: List<EpisodeRef> = emptyList(),
    ) = ListedVideo("x:$season:$number", season, number, name, day?.let { it * DAY }, refs = refs)

    protected fun tvdb(id: String) = listOf(EpisodeRef(IdSource.Tvdb, externalId = id))

    protected suspend fun hint(
        answer: TitleAnswer,
        profile: ProfileId = ada,
    ): TitleId = titles.ensure(profile, TitleSource.Hint(answer))

    protected suspend fun loaded(
        vararg answers: TitleAnswer,
        complete: Boolean = true,
    ): TitleId = titles.ensure(ada, TitleSource.Loaded(answers.toList(), complete))

    /** A viewing with exact time that was played here, or an unsure one that was marked by hand. */
    protected fun play(
        title: TitleId,
        key: String,
        at: Long,
        kind: String = "exact",
        removedAt: Long? = null,
    ): Long {
        val (season, number) = Regex("s(\\d+)e(\\d+)").matchEntire(key)?.destructured ?: Regex("()()").matchEntire("")!!.destructured
        val session = if (kind == "exact") "'session-$title-$key-$at'" else "NULL"
        val origin = if (kind == "exact") "played" else "manual"
        db.run(
            "INSERT INTO play(profile_id,title_id,episode_key,season,number,played_at,time_kind,origin,session_id,created_at,removed_at) " +
                "SELECT profile_id,id,'$key',${season.ifEmpty {
                    "NULL"
                }},${number.ifEmpty { "NULL" }},$at,'$kind','$origin',$session,$at," +
                "$removedAt FROM title WHERE id=${title.value}",
        )
        return rows("SELECT max(id) FROM play").single().toLong()
    }

    protected fun position(
        title: TitleId,
        key: String,
        at: Long,
        millis: Long = 5,
    ) = db.run("INSERT INTO position VALUES(${title.value},'$key',$millis,10,$at)")

    protected fun connect(service: String) =
        db.run("INSERT INTO sync_state(profile_id,service,account_id,state) VALUES(1,'$service','x','done')")

    /** Each row as its columns with `|` between them. */
    protected fun rows(sql: String): List<String> =
        db
            .executeQuery(
                identifier = null,
                sql = sql,
                mapper = { cursor ->
                    val result = mutableListOf<String>()
                    while (cursor.next().value) result += cursor.getString(0).toString()
                    QueryResult.Value(result.toList())
                },
                parameters = 0,
            ).value

    protected fun plays(title: TitleId) =
        rows("SELECT episode_key||' '||played_at||' '||time_kind FROM play WHERE title_id=${title.value} ORDER BY played_at,id")

    protected fun episodeKeys(title: TitleId) =
        rows("SELECT episode_key FROM episode WHERE title_id=${title.value} AND ordinal IS NOT NULL ORDER BY ordinal")

    protected companion object {
        const val HOUR = 60 * 60 * 1000L
        const val DAY = 24 * HOUR
    }
}
