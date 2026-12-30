package app.dodora.dodostream.core.data.catalog

import app.dodora.dodostream.core.data.addons.AddonStore
import app.dodora.dodostream.core.data.cache.Cached
import app.dodora.dodostream.core.data.cache.ResponseCache
import app.dodora.dodostream.core.data.db.UserStore
import app.dodora.dodostream.core.data.library.LibraryTest
import app.dodora.dodostream.core.data.network.createDodoHttpClient
import app.dodora.dodostream.core.data.request.Importance
import app.dodora.dodostream.core.data.request.RequestLayer
import app.dodora.dodostream.core.data.stremio.StremioClient
import app.dodora.dodostream.core.data.testing.AddonReply
import app.dodora.dodostream.core.data.testing.LineUps
import app.dodora.dodostream.core.data.testing.ScriptedAddon
import app.dodora.dodostream.core.data.testing.ScriptedAddons
import app.dodora.dodostream.core.model.MetaPreview
import app.dodora.dodostream.core.model.ProfileId
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The catalogs and the details of a title, from several add-ons at once. */
@OptIn(ExperimentalCoroutinesApi::class)
class CatalogTest : LibraryTest() {
    private val ada = ProfileId(1)
    private val scripted = LineUps.rough()
    private val movie = LineUps.movieId(1)

    private class Stores(
        val addons: AddonStore,
        val catalogs: CatalogStore,
        val details: DetailsStore,
    )

    private fun test(
        vararg addresses: String,
        scripted: ScriptedAddons = this.scripted,
        block: suspend Stores.() -> Unit,
    ) = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val db = UserStore(watchedDrivers, dispatcher)
        db.addProfile()
        val requests = RequestLayer(createDodoHttpClient(scripted.engine(dispatcher)), flowOf(true), { now }, dispatcher)
        val cache = ResponseCache(watchedDrivers, requests, flowOf(true), { now }, dispatcher)
        val addons = AddonStore(db, StremioClient(requests), requests) { now }
        addresses.forEach { val _ = addons.install(ada, addons.find(it)) }
        Stores(addons, CatalogStore(addons, cache), DetailsStore(addons, cache)).block()
        cache.close()
        db.close()
    }

    @Test
    fun `catalogs follow the order of the add-ons, and one that needs an entry is left out`() =
        test("overlap.test", "main.test", "streams.test") {
            val found = catalogs.catalogs(ada).first()
            assertEquals(listOf("overlap", "main"), found.map { it.addonName }.distinct())
            assertEquals(found.size, found.map { it.key }.distinct().size)
            assertTrue(found.none { "test" in it.key }, "a key never holds the address")
        }

    @Test
    fun `a catalog is asked once and then stored`() =
        test("main.test") {
            val catalog = catalogs.catalogs(ada).first().first()
            val before = scripted.requests.size
            repeat(2) {
                val answer = catalogs.titles(catalog, Importance.Visible).first { it.settled }
                assertTrue(assertIs<Cached.Found<List<MetaPreview>>>(answer).value.isNotEmpty())
            }
            assertEquals(1, scripted.requests.size - before)
        }

    @Test
    fun `details ask each add-on that may know the title once, and the first in the order wins`() =
        test("overlap.test", "main.test", "streams.test") {
            val before = scripted.requests.size
            val found = details.details(ada, "movie", movie, Importance.Opened).first { it.settled }
            assertEquals(2, scripted.requests.size - before)
            assertEquals(2, found.answers.size)
            val (first, second) = found.answers.map { it.second }
            val merged = assertNotNull(found.merged)
            assertEquals(first.name, merged.name)
            assertNull(first.description)
            assertEquals(second.description, merged.description)
            assertTrue(found.everyAddonAnswered)
        }

    @Test
    fun `an add-on that fails takes nothing from the others`() =
        test("main.test", "broken.test") {
            val found = details.details(ada, "movie", movie, Importance.Opened).first { it.settled }
            assertNotNull(found.merged)
            assertFalse(found.everyAddonAnswered)
        }

    @Test
    fun `the source of a part offers no genres and sends only its own`() {
        val asks = ScriptedAddons(listOf(genreAddon()))
        test("genres.test", scripted = asks) {
            val asked =
                listOf("Drama", null).map { genre ->
                    val source = assertNotNull(catalogs.catalog(ada, "test.genres", "collection", "sets", genre))
                    assertEquals(emptyList(), source.genres)
                    val _ = catalogs.page(source, null, 0).first { it.settled }
                    source
                }
            assertEquals(listOf("Drama", null), asked.map { it.defaultGenre })
            assertEquals(
                listOf("genre=Drama.json", "sets.json"),
                asks.requests.filter { "/catalog/" in it }.map { it.substringAfterLast('/') },
            )
        }
    }

    /** A catalog of collections that lists "None", which is what its row on Home sends. */
    private fun genreAddon(): ScriptedAddon {
        val manifest =
            """{"id":"test.genres","name":"Genres","version":"1.0.0","types":["collection"],"resources":["catalog"],
            "catalogs":[{"type":"collection","id":"sets","name":"Sets","extra":[{"name":"genre","options":["None","Drama"]}]}]}"""
        return ScriptedAddon("genres", Json.parseToJsonElement(manifest).jsonObject) { call ->
            AddonReply.Json(if (call.resource == "manifest") manifest else """{"metas":[]}""")
        }
    }

    @Test
    fun `without an add-on for the title nothing is loading`() =
        test("streams.test") {
            assertEquals(
                Details(settled = true, everyAddonAnswered = true),
                details.details(ada, "movie", movie, Importance.Opened).first(),
            )
        }
}
