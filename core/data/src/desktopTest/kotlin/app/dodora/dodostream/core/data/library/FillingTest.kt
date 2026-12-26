package app.dodora.dodostream.core.data.library

import app.dodora.dodostream.core.data.addons.AddonStore
import app.dodora.dodostream.core.data.addons.FoundAddon
import app.dodora.dodostream.core.data.cache.ResponseCache
import app.dodora.dodostream.core.data.db.UserStore
import app.dodora.dodostream.core.data.network.createDodoHttpClient
import app.dodora.dodostream.core.data.request.RequestLayer
import app.dodora.dodostream.core.data.stremio.StremioClient
import app.dodora.dodostream.core.data.testing.AddonReply
import app.dodora.dodostream.core.data.testing.LineUps
import app.dodora.dodostream.core.data.testing.ScriptedAddon
import app.dodora.dodostream.core.data.testing.ScriptedAddons
import app.dodora.dodostream.core.model.DodoJson
import app.dodora.dodostream.core.model.Manifest
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.TitleId
import app.dodora.dodostream.core.model.library.ExternalId
import app.dodora.dodostream.core.model.library.IdSource
import app.dodora.dodostream.core.model.library.TitleAnswer
import app.dodora.dodostream.core.model.library.TitleFields
import app.dodora.dodostream.core.model.library.TitleKind
import app.dodora.dodostream.core.model.library.TitleSource
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** Real files, scripted add-ons and the clock of the test. */
@OptIn(ExperimentalCoroutinesApi::class)
class FillingTest : LibraryTest() {
    private val ada = ProfileId(1)
    private val online = MutableStateFlow(true)

    private inner class Fixture(
        val test: TestScope,
        addons: ScriptedAddons,
    ) {
        private val dispatcher = StandardTestDispatcher(test.testScheduler)
        private val clock = { NOW_MILLIS + test.currentTime }
        val db = UserStore(watchedDrivers, dispatcher)
        val titles = TitleStore(db, clock)
        private val lists = ListStore(db, clock)
        private val requests = RequestLayer(createDodoHttpClient(addons.engine(dispatcher)), online, clock, dispatcher)
        private val cache = ResponseCache(drivers, requests, online, clock, dispatcher)
        val addonStore = AddonStore(db, StremioClient(requests), requests, now = clock)
        val filling = Filling(db, titles, addonStore, cache, online, clock)

        suspend fun install(vararg addons: ScriptedAddon) =
            addons.forEach { addon ->
                val json = DodoJson.encodeToString(Manifest.serializer(), addon.manifest)
                val _ = addonStore.install(ada, FoundAddon(addon.manifestUrl, addon.manifest, json))
            }

        /** Adds a title, to My List as well unless [isListed] is false. */
        suspend fun import(
            id: String,
            kind: TitleKind = TitleKind.Movie,
            ids: List<ExternalId> = emptyList(),
            isListed: Boolean = true,
        ): TitleId {
            val title = titles.ensure(ada, TitleSource.Hint(TitleAnswer(kind, kind.key, id, ids, TitleFields(name = "Imported $id"))))
            if (isListed) lists.add(title)
            return title
        }

        suspend fun play(
            title: TitleId,
            at: Long,
        ) = db.sql(
            "INSERT INTO play(profile_id,title_id,episode_key,played_at,time_kind,origin,created_at) " +
                "VALUES(1,${title.value},'',$at,'exact','trakt',1)",
        )

        suspend fun position(title: TitleId) = db.sql("INSERT INTO position VALUES(${title.value},'',5,10,1)")

        suspend fun order() = addonStore.installed.first().map { it.id }

        fun start(): Job = test.backgroundScope.launch { filling.run(ada) }

        suspend fun incomplete() = db.rows("SELECT content_id FROM title WHERE poster IS NULL ORDER BY id")
    }

    private fun fill(
        addons: ScriptedAddons,
        block: suspend Fixture.() -> Unit,
    ) = runTest {
        Fixture(this, addons).run {
            db.addProfile()
            block()
            db.close()
        }
    }

    @Test
    fun `everything is loaded once and slowly, and a card that appears does not wait for it`() {
        val addons = ScriptedAddons(listOf(LineUps.main()))
        fill(addons) {
            install(addons.addons.single())
            val all = (1..100).map { import(LineUps.movieId(it)) }
            start()
            test.advanceTimeBy(1.minutes)
            assertTrue(addons.requests.size in 25..31, "${addons.requests.size} requests in a minute")

            filling.show(all[6])
            filling.show(all[2])
            filling.show(all[6])
            test.advanceTimeBy(2.seconds)
            assertEquals(listOf(7, 3).map { LineUps.movieId(it) }, addons.requests.takeLast(2).map { it.contentId() })

            test.advanceTimeBy(10.minutes)
            assertEquals(emptyList(), incomplete())
            assertEquals(1, addons.mostAtOnce)
            filling.hide(all[6])
            filling.hide(all[6])
            filling.hide(all[2])
            test.advanceTimeBy(30.days)
            assertEquals(100, addons.requests.size)
        }
    }

    @Test
    fun `titles that fail do not keep the others waiting, and are tried again`() {
        val broken = (1..30).map { LineUps.movieId(it) }
        var fails = true
        val main = LineUps.main()
        val addon =
            ScriptedAddon("main", manifest(main)) { if (fails && it.id in broken) AddonReply.Status(403) else main.reply(it) }
        val addons = ScriptedAddons(listOf(addon))
        fill(addons) {
            install(addon)
            // My List begins with the latest.
            (40 downTo 1).forEach { import(LineUps.movieId(it)) }
            start()
            test.advanceTimeBy(1.days)
            assertEquals(broken.toSet(), incomplete().toSet())
            fails = false
            test.advanceTimeBy(2.days)
            assertEquals(emptyList(), incomplete())
        }
    }

    @Test
    fun `the screen comes first, then what is half watched, My List and the latest in History`() {
        val addons = ScriptedAddons(listOf(LineUps.main()))
        fill(addons) {
            install(addons.addons.single())
            val _ = import(LineUps.movieId(1), isListed = false)
            play(import(LineUps.movieId(2), isListed = false), at = 1)
            play(import(LineUps.movieId(3), isListed = false), at = 2)
            val _ = import(LineUps.movieId(4))
            position(import(LineUps.movieId(5), isListed = false))
            val gone = import(LineUps.movieId(6), isListed = false)
            filling.show(gone)
            filling.hide(gone)
            filling.show(import(LineUps.movieId(7), isListed = false))
            start()
            test.advanceTimeBy(1.minutes)
            assertEquals(listOf(7, 5, 4, 3, 2).map { LineUps.movieId(it) }, addons.requests.map { it.contentId() })
        }
    }

    @Test
    fun `a running series stays current for Continue Watching, one from long ago does not`() {
        val addons = ScriptedAddons(listOf(LineUps.main()))
        fill(addons) {
            install(addons.addons.single())
            play(import(LineUps.seriesId(1), TitleKind.Series, isListed = false), at = NOW_MILLIS - 300.days.inWholeMilliseconds)
            play(import(LineUps.seriesId(2), TitleKind.Series, isListed = false), at = NOW_MILLIS - 400.days.inWholeMilliseconds)
            start()
            test.advanceTimeBy(1.minutes)
            assertEquals(listOf(1, 2).map { LineUps.seriesId(it) }, addons.requests.map { it.contentId() })
            test.advanceTimeBy(1.days)
            assertEquals(LineUps.seriesId(1), addons.requests.drop(2).single().contentId())
        }
    }

    @Test
    fun `it slows down while requests fail`() {
        var fails = true
        val main = LineUps.main()
        val addon = ScriptedAddon("main", manifest(main)) { if (fails) AddonReply.Status(403) else main.reply(it) }
        val addons = ScriptedAddons(listOf(addon))
        fill(addons) {
            install(addon)
            (1..20).forEach { filling.show(import(LineUps.movieId(it))) }
            start()
            test.advanceTimeBy(20.seconds)
            val slow = addons.requests.size
            assertTrue(slow in 4..8, "$slow requests in 20 seconds")
            fails = false
            test.advanceTimeBy(12.seconds)
            assertTrue(addons.requests.size > slow + 6, "${addons.requests.size - slow} requests in 12 seconds")
        }
    }

    @Test
    fun `the same answer for several titles is taken back, and they are asked for again`() {
        var isLimited = true
        val main = LineUps.main()
        val notice = { id: String ->
            """{"meta":{"id":"error.$id","type":"movie","name":"Rate limit exceeded","poster":"https://main.test/error.jpg"}}"""
        }
        val addon =
            ScriptedAddon("main", manifest(main)) { if (isLimited) AddonReply.Json(notice(it.id)) else main.reply(it) }
        val addons = ScriptedAddons(listOf(addon))
        fill(addons) {
            install(addon)
            (1..10).forEach { import(LineUps.movieId(it)) }
            start()
            test.advanceTimeBy(5.minutes)
            assertEquals(10, incomplete().size)
            // Two were stored before anybody could know.
            assertEquals(listOf("2"), db.rows("SELECT count(*) FROM title WHERE name LIKE 'Rate%'"))
            assertTrue(addons.requests.size <= 13, "${addons.requests.size} requests in five minutes")

            isLimited = false
            test.advanceTimeBy(1.days)
            assertEquals(emptyList(), incomplete())
            assertEquals(listOf("0"), db.rows("SELECT count(*) FROM title WHERE name LIKE 'Rate%'"))
        }
    }

    @Test
    fun `the first add-on names the title, the next one fills the gaps`() {
        val addons = ScriptedAddons(listOf(LineUps.overlap(), LineUps.main()))
        fill(addons) {
            install(*addons.addons.toTypedArray())
            // The first add-on has no poster for even numbers.
            import(LineUps.movieId(2))
            start()
            test.advanceTimeBy(1.minutes)

            assertEquals(
                listOf("Movie 2, retold https://main.test/poster/${LineUps.movieId(2)}.jpg"),
                db.rows("SELECT name||' '||poster FROM title"),
            )
        }
    }

    @Test
    fun `a failing add-on erases nothing and is asked again after an hour, then after a day`() {
        var fails = false
        val main = LineUps.main()
        val addon = ScriptedAddon("main", manifest(main)) { if (fails) AddonReply.Status(403) else main.reply(it) }
        val addons = ScriptedAddons(listOf(addon))
        fill(addons) {
            install(addon)
            filling.show(import(LineUps.seriesId(1), TitleKind.Series))
            start()
            test.advanceTimeBy(1.minutes)
            val before = db.rows("SELECT name||poster||(SELECT count(*) FROM episode) FROM title")

            fails = true
            test.advanceTimeBy(1.days)
            assertEquals(2, addons.requests.size)
            assertEquals(before, db.rows("SELECT name||poster||(SELECT count(*) FROM episode) FROM title"))
            test.advanceTimeBy(1.hours)
            assertEquals(3, addons.requests.size)
            test.advanceTimeBy(23.hours)
            assertEquals(3, addons.requests.size)
            test.advanceTimeBy(1.hours)
            assertEquals(4, addons.requests.size)
        }
    }

    @Test
    fun `offline does not count as a try`() {
        val addons = ScriptedAddons(listOf(LineUps.main()))
        fill(addons) {
            install(addons.addons.single())
            import(LineUps.movieId(1))
            online.value = false
            start()
            test.advanceTimeBy(1.days)
            assertEquals(emptyList(), addons.requests)
            assertEquals(listOf("0"), db.rows("SELECT failures FROM title"))

            online.value = true
            test.advanceTimeBy(2.minutes)
            assertEquals(emptyList(), incomplete())
        }
    }

    @Test
    fun `an add-on that is down does not keep the others from filling`() {
        val addons = LineUps.rough()
        fill(addons) {
            install(*addons.addons.toTypedArray())
            (1..20).forEach { import(LineUps.movieId(it)) }
            start()
            test.advanceTimeBy(1.hours)
            assertEquals(emptyList(), incomplete())
        }
    }

    @Test
    fun `a new add-on is asked for what is still missing`() {
        val blind = ScriptedAddon("blind", manifest(LineUps.main())) { AddonReply.Status(404) }
        val addons = ScriptedAddons(listOf(blind, LineUps.main()))
        fill(addons) {
            import(LineUps.movieId(1))
            start()
            test.advanceTimeBy(1.hours)
            assertEquals(emptyList(), addons.requests)

            install(blind)
            test.advanceTimeBy(1.hours)
            assertEquals(listOf(LineUps.movieId(1)), incomplete())

            install(addons.addons.last())
            test.advanceTimeBy(1.minutes)
            assertEquals(emptyList(), incomplete())
        }
    }

    @Test
    fun `a new order names the known titles at once and asks nobody`() {
        val addons = ScriptedAddons(listOf(LineUps.main(), LineUps.overlap()))
        fill(addons) {
            install(*addons.addons.toTypedArray())
            import(LineUps.movieId(1))
            import(LineUps.seriesId(1), TitleKind.Series)
            start()
            test.advanceTimeBy(1.minutes)
            val names = db.rows("SELECT name FROM title ORDER BY id")
            assertTrue(names.none { it.endsWith("retold") }, "$names")
            val asked = addons.requests.size

            addonStore.reorder(order().reversed())
            test.advanceTimeBy(1.minutes)
            assertEquals(names.map { "$it, retold" }, db.rows("SELECT name FROM title ORDER BY id"))
            assertEquals(asked, addons.requests.size)
        }
    }

    @Test
    fun `an add-on that is switched off or removed no longer names the titles`() {
        val addons = ScriptedAddons(listOf(LineUps.overlap(), LineUps.main()))
        fill(addons) {
            install(*addons.addons.toTypedArray())
            import(LineUps.movieId(1))
            start()
            test.advanceTimeBy(1.minutes)
            val retold = db.rows("SELECT name FROM title")
            val first = order().first()

            addonStore.setUsed(ada, first, false)
            test.advanceTimeBy(1.minutes)
            assertEquals(listOf(retold.single().removeSuffix(", retold")), db.rows("SELECT name FROM title"))

            addonStore.setUsed(ada, first, true)
            test.advanceTimeBy(1.minutes)
            assertEquals(retold, db.rows("SELECT name FROM title"))

            val _ = addonStore.remove(first)
            test.advanceTimeBy(1.minutes)
            assertEquals(listOf(retold.single().removeSuffix(", retold")), db.rows("SELECT name FROM title"))
        }
    }

    @Test
    fun `a new order counts for the profiles that are not active, and only for loaded titles`() {
        val addons = ScriptedAddons(listOf(LineUps.main(), LineUps.overlap()))
        fill(addons) {
            db.addProfile()
            install(*addons.addons.toTypedArray())
            order().forEach { addonStore.setUsed(ProfileId(2), it, true) }
            import(LineUps.movieId(1))
            val other = TitleAnswer(TitleKind.Movie, "movie", LineUps.movieId(1), emptyList(), TitleFields(name = "Imported"))
            val _ = titles.ensure(ProfileId(2), TitleSource.Hint(other))
            db.write { titleQueriesQueries.updateRefresh(refreshAt = NOW_MILLIS * 2, triedAt = null, failures = 0, title = 2) }

            addonStore.reorder(order().reversed())
            assertEquals(listOf("0", "1"), db.rows("SELECT refresh_at FROM title ORDER BY id"))
        }
    }

    @Test
    fun `an add-on is asked with the ID it knows`() {
        val addons = ScriptedAddons(listOf(LineUps.main()))
        fill(addons) {
            install(addons.addons.single())
            import("tmdb:7", ids = listOf(ExternalId(IdSource.Imdb, LineUps.movieId(1))))
            start()
            test.advanceTimeBy(1.minutes)
            assertTrue(addons.requests.single().endsWith("/meta/movie/${LineUps.movieId(1)}.json"))
            assertEquals(emptyList(), incomplete())
        }
    }

    @Test
    fun `it goes on where it was stopped`() {
        val addons = ScriptedAddons(listOf(LineUps.main()))
        fill(addons) {
            install(addons.addons.single())
            (1..10).forEach { import(LineUps.movieId(it)) }
            val first = start()
            test.advanceTimeBy(120)
            first.cancelAndJoin()
            val left = incomplete().size
            assertTrue(left in 1..9, "$left left")
            test.advanceTimeBy(1.hours)
            assertEquals(left, incomplete().size)

            start()
            test.advanceTimeBy(1.minutes)
            assertEquals(emptyList(), incomplete())
        }
    }

    /** The ID a request asked about. */
    private fun String.contentId() = substringAfterLast('/').removeSuffix(".json")

    /** The manifest of [addon] as JSON again. */
    private fun manifest(addon: ScriptedAddon): JsonObject =
        buildJsonObject {
            put("id", addon.manifest.id)
            put("name", addon.manifest.name)
            put("version", "1.0.0")
            putJsonArray("types") { addon.manifest.types.forEach { add(it) } }
            putJsonArray("idPrefixes") { add("tt") }
            putJsonArray("resources") { add("meta") }
        }
}
