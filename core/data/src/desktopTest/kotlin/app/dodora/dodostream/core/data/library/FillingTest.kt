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
        private val requests = RequestLayer(createDodoHttpClient(addons.engine(dispatcher)), online, clock, dispatcher)
        private val cache = ResponseCache(drivers, requests, online, clock, dispatcher)
        val addonStore = AddonStore(db, StremioClient(requests), requests, now = clock)
        private val filling = Filling(db, titles, addonStore, cache, online, clock)

        suspend fun install(vararg addons: ScriptedAddon) =
            addons.forEach { addon ->
                val json = DodoJson.encodeToString(Manifest.serializer(), addon.manifest)
                val _ = addonStore.install(ada, FoundAddon(addon.manifestUrl, addon.manifest, json))
            }

        suspend fun import(
            id: String,
            kind: TitleKind = TitleKind.Movie,
            ids: List<ExternalId> = emptyList(),
        ): TitleId = titles.ensure(ada, TitleSource.Hint(TitleAnswer(kind, kind.key, id, ids, TitleFields(name = "Imported $id"))))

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
    fun `100 imported titles become complete, two at a time`() {
        val addons = ScriptedAddons(listOf(LineUps.main()))
        fill(addons) {
            install(addons.addons.single())
            (1..98).forEach { import(LineUps.movieId(it)) }
            (1..2).forEach { import(LineUps.seriesId(it), TitleKind.Series) }
            start()
            test.advanceTimeBy(1.minutes)

            assertEquals(emptyList(), incomplete())
            assertEquals(listOf("14"), db.rows("SELECT count(*) FROM episode"))
            assertEquals(100, addons.requests.size)
            assertEquals(Filling.AT_ONCE, addons.mostAtOnce)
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
            import(LineUps.seriesId(1), TitleKind.Series)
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
    fun `at most 200 titles in 24 hours`() {
        val addon =
            ScriptedAddon("any", manifest(LineUps.main())) { AddonReply.Json("""{"meta":{"id":"${it.id}","poster":"https://p"}}""") }
        val addons = ScriptedAddons(listOf(addon))
        fill(addons) {
            install(addon)
            (1..250).forEach { import("tt$it") }
            start()
            test.advanceTimeBy(23.hours)
            assertEquals(50, incomplete().size)
            test.advanceTimeBy(2.hours)
            assertEquals(emptyList(), incomplete())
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
            val tried = db.rows("SELECT tried_at FROM title ORDER BY id")

            addonStore.reorder(order().reversed())
            test.advanceTimeBy(1.minutes)
            assertEquals(names.map { "$it, retold" }, db.rows("SELECT name FROM title ORDER BY id"))
            assertEquals(asked, addons.requests.size)
            // So the limit of the day is left for titles that need a request.
            assertEquals(tried, db.rows("SELECT tried_at FROM title ORDER BY id"))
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
