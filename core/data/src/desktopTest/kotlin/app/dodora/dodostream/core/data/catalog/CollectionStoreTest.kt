package app.dodora.dodostream.core.data.catalog

import app.dodora.dodostream.core.data.addons.AddonStore
import app.dodora.dodostream.core.data.cache.ResponseCache
import app.dodora.dodostream.core.data.db.UserStore
import app.dodora.dodostream.core.data.library.LibraryTest
import app.dodora.dodostream.core.data.network.createDodoHttpClient
import app.dodora.dodostream.core.data.request.Importance
import app.dodora.dodostream.core.data.request.RequestLayer
import app.dodora.dodostream.core.data.stremio.StremioClient
import app.dodora.dodostream.core.data.testing.AddonCall
import app.dodora.dodostream.core.data.testing.AddonReply
import app.dodora.dodostream.core.data.testing.ScriptedAddon
import app.dodora.dodostream.core.data.testing.ScriptedAddons
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.rules.CollectionPart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class CollectionStoreTest : LibraryTest() {
    private val ada = ProfileId(1)

    private class Stores(
        val addons: AddonStore,
        val collections: CollectionStore,
        val network: ScriptedAddons,
    )

    private fun test(
        vararg addons: ScriptedAddon,
        block: suspend Stores.() -> Unit,
    ) = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val db = UserStore(watchedDrivers, dispatcher)
        db.addProfile()
        val network = ScriptedAddons(addons.toList())
        val requests = RequestLayer(createDodoHttpClient(network.engine(dispatcher)), flowOf(true), { now }, dispatcher)
        val cache = ResponseCache(watchedDrivers, requests, flowOf(true), { now }, dispatcher)
        val addonStore = AddonStore(db, StremioClient(requests), requests) { now }
        try {
            addons.forEach { addon -> val _ = addonStore.install(ada, addonStore.find(addon.manifestUrl)) }
            Stores(addonStore, CollectionStore(addonStore, cache), network).block()
        } finally {
            cache.close()
            db.close()
        }
    }

    @Test
    fun `the first answer with a block wins unmerged and later add-ons are not asked`() =
        test(
            addon("first", meta("First title", "First description", """{"sources":[{"type":"movie","catalogId":"films"}]}""")),
            addon("second", meta("Second title", "Second description", """{"sources":[]}""")),
        ) {
            val before = network.requests.size
            val answer = answer()
            val ready = assertIs<CollectionAnswer.Ready>(answer)
            assertEquals("First title", ready.title.name)
            assertEquals("First description", ready.title.description)
            val source = assertIs<CollectionPart.Source>(ready.parts.parts.single())
            assertEquals("example.first", source.source.addonId)
            assertEquals(1, network.requests.size - before)
        }

    @Test
    fun `an answer without a block falls through to the first collection answer`() =
        test(
            addon("plain", meta("Plain title", "Plain description")),
            addon("collection", meta("Collection title", "Collection description", "{}")),
        ) {
            val before = network.requests.size
            val ready = assertIs<CollectionAnswer.Ready>(answer())
            assertEquals("Collection title", ready.title.name)
            assertEquals("Collection description", ready.title.description)
            assertTrue(ready.parts.parts.isEmpty())
            assertEquals(2, network.requests.size - before)
        }

    @Test
    fun `an empty block is still a collection answer`() =
        test(addon("empty", meta("Empty collection", null, "{}"))) {
            val ready = assertIs<CollectionAnswer.Ready>(answer())
            assertEquals("Empty collection", ready.title.name)
            assertTrue(ready.parts.parts.isEmpty())
        }

    @Test
    fun `no collection block anywhere is an empty answer`() =
        test(addon("plain", meta("Plain title", "Plain description"))) {
            assertEquals(CollectionAnswer.Empty, answer())
        }

    @Test
    fun `the older form becomes movie items only with collection catalog provenance`() =
        test(
            addon(
                "older",
                meta("Older collection", null, videos = """[{"id":"film-one","title":"First film"}]"""),
            ),
        ) {
            assertEquals(CollectionAnswer.Empty, answer())
            val ready =
                assertIs<CollectionAnswer.Ready>(
                    collections.collection(ada, "movie", TITLE_ID, Importance.Opened, true).first { it !is CollectionAnswer.Loading },
                )
            val items = assertIs<CollectionPart.Items>(ready.parts.parts.single())
            assertEquals(listOf("film-one"), items.items.map { it.id })
            assertEquals(listOf("movie"), items.items.map { it.type })
        }

    @Test
    fun `no usable answer is a failed answer`() =
        test(addon("broken", reply = { AddonReply.Status(500) })) {
            assertIs<CollectionAnswer.Failed>(answer())
        }

    @Test
    fun `an add-on that does not know the type is not asked`() =
        test(addon("series", meta("Series title", null), type = "series")) {
            val before = network.requests.size
            assertEquals(CollectionAnswer.Empty, answer())
            assertEquals(before, network.requests.size)
        }

    private suspend fun Stores.answer(): CollectionAnswer =
        collections.collection(ada, "movie", TITLE_ID, Importance.Opened).first { it !is CollectionAnswer.Loading }
}

private const val TITLE_ID = "tt90001"

private fun meta(
    name: String,
    description: String?,
    collection: String? = null,
    videos: String? = null,
): (AddonCall) -> AddonReply =
    { call ->
        val block = collection?.let { ",\"collection\":$it" }.orEmpty()
        val description = description?.let { ",\"description\":\"$it\"" }.orEmpty()
        val videos = videos?.let { ",\"videos\":$it" }.orEmpty()
        AddonReply.Json("""{"meta":{"id":"${call.id}","type":"${call.type}","name":"$name"$description$block$videos}}""")
    }

private fun addon(
    name: String,
    reply: (AddonCall) -> AddonReply,
    type: String = "movie",
): ScriptedAddon {
    val manifest =
        buildJsonObject {
            put("id", "example.$name")
            put("name", name)
            put("version", "1.0.0")
            putJsonArray("types") { add(type) }
            putJsonArray("idPrefixes") { add("tt") }
            putJsonArray("resources") { add("meta") }
            putJsonArray("catalogs") {
                add(
                    buildJsonObject {
                        put("type", type)
                        put("id", "films")
                        put("name", "Films")
                    },
                )
            }
        }
    return ScriptedAddon(name, manifest) { call ->
        if (call.resource == "manifest") AddonReply.Json(manifest.toString()) else reply(call)
    }
}
