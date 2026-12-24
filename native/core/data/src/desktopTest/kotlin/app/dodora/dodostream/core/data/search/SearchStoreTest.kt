package app.dodora.dodostream.core.data.search

import app.dodora.dodostream.core.data.addons.AddonStore
import app.dodora.dodostream.core.data.cache.ResponseCache
import app.dodora.dodostream.core.data.catalog.CatalogStore
import app.dodora.dodostream.core.data.db.UserStore
import app.dodora.dodostream.core.data.library.LibraryTest
import app.dodora.dodostream.core.data.network.createDodoHttpClient
import app.dodora.dodostream.core.data.request.Importance
import app.dodora.dodostream.core.data.request.RequestLayer
import app.dodora.dodostream.core.data.stremio.StremioClient
import app.dodora.dodostream.core.data.testing.LineUps
import app.dodora.dodostream.core.model.ProfileId
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What was searched for, what the device suggests, and what a search asks of the add-ons. */
@OptIn(ExperimentalCoroutinesApi::class)
class SearchStoreTest : LibraryTest() {
    private val ada = ProfileId(1)
    private val scripted = LineUps.rough()

    private class Stores(
        val db: UserStore,
        val catalogs: CatalogStore,
        val search: SearchStore,
        val scope: TestScope,
    )

    private fun test(
        vararg addresses: String,
        block: suspend Stores.() -> Unit,
    ) = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val db = UserStore(watchedDrivers, dispatcher)
        db.addProfile()
        val requests = RequestLayer(createDodoHttpClient(scripted.engine(dispatcher)), flowOf(true), { now }, dispatcher)
        val cache = ResponseCache(watchedDrivers, requests, flowOf(true), { now }, dispatcher)
        val addons = AddonStore(db, StremioClient(requests), requests) { now }
        addresses.forEach { val _ = addons.install(ada, addons.find(it)) }
        val catalogs = CatalogStore(addons, cache)
        Stores(db, catalogs, SearchStore(catalogs, db, { now }, dispatcher), this).block()
        cache.close()
        db.close()
    }

    private suspend fun Stores.search(text: String) {
        now++
        search.remember(ada, text)
    }

    private suspend fun Stores.recent() = search.recent(ada).first()

    @Test
    fun `the same search written differently is there once, as it was written last`() =
        test {
            listOf("Moth", "salt", " MOTH ").forEach { search(it) }
            assertEquals(listOf("MOTH", "salt"), recent())
        }

    @Test
    fun `only the latest searches are kept`() =
        test {
            repeat(12) { search("Search $it") }
            assertEquals((11 downTo 2).map { "Search $it" }, recent())
        }

    @Test
    fun `one search or all of them can be removed and come back at their place`() =
        test {
            listOf("one", "two", "three").forEach { search(it) }
            val one = search.forget(ada, "two")
            assertEquals(listOf("three", "one"), recent())
            one.undo()
            assertEquals(listOf("three", "two", "one"), recent())

            val all = search.forgetAll(ada)
            assertEquals(emptyList(), recent())
            search("two")
            all.undo()
            assertEquals(listOf("two", "three", "one"), recent(), "the newer search stays")
        }

    @Test
    fun `the library suggests what is in the list or was watched, latest first, but not what was only looked at`() =
        test {
            listOf("movie", "series", "movie", "channel").forEachIndexed { index, kind -> db.addTitle(index + 1L, kind) }
            db.sql(
                "INSERT INTO user_list(id,profile_id,kind) VALUES(1,1,'my_list')",
                "INSERT INTO user_list_item(profile_id,list_id,title_id,added_at) VALUES(1,1,1,5)",
                "INSERT INTO channel_visit(title_id,visited_at) VALUES(4,7)",
            )
            db.addPlay(2, "", at = 9)
            assertEquals(listOf("tt2", "tt4", "tt1"), suggested("title"))
        }

    @Test
    fun `stored catalogs suggest their titles without a request`() =
        test("main.test") {
            assertEquals(emptyList(), suggested("movie 11"))
            val movies = catalogs.catalogs(ada).first().first()
            val _ = catalogs.titles(movies, Importance.Visible).first { it.settled }
            scope.testScheduler.runCurrent()
            val before = scripted.requests.size
            assertEquals(listOf(LineUps.movieId(11)), suggested("movie 11"))
            assertEquals(before, scripted.requests.size)
        }

    /** The library comes first, the catalogs right behind it. */
    private suspend fun Stores.suggested(text: String) =
        search
            .known(ada)
            .take(2)
            .toList()
            .last()
            .find(text, 20)
            .map { it.title.id }

    @Test
    fun `a search asks each catalog once, three at a time, and a slow one keeps nobody waiting`() =
        test("https://slow.test/manifest.json", "https://main.test/manifest.json") {
            val catalogs = catalogs.searchable(ada).first()
            val before = scripted.requests.size
            val order =
                search.ask(catalogs, "movie 12").toList().filter { (_, answer) -> answer.settled }.map { (catalog, _) -> catalog.addonName }
            assertEquals(4, order.size)
            assertEquals("main", order.first())
            assertEquals(4, scripted.requests.drop(before).distinct().size)
            assertTrue(scripted.requests.drop(before).all { "search=movie%2012" in it })
            assertTrue(scripted.mostAtOnce <= 3)
        }
}
