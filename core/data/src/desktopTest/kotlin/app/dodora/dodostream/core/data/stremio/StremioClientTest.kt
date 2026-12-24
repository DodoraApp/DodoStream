package app.dodora.dodostream.core.data.stremio

import app.dodora.dodostream.core.data.network.createDodoHttpClient
import app.dodora.dodostream.core.data.request.RequestError
import app.dodora.dodostream.core.data.request.RequestError.Reason
import app.dodora.dodostream.core.data.request.RequestLayer
import app.dodora.dodostream.core.data.testing.AddonReply
import app.dodora.dodostream.core.data.testing.LineUps
import app.dodora.dodostream.core.data.testing.ScriptedAddon
import app.dodora.dodostream.core.data.testing.ScriptedAddons
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class StremioClientTest {
    private fun TestScope.client(addons: ScriptedAddons): StremioClient {
        val dispatcher = StandardTestDispatcher(testScheduler)
        return StremioClient(RequestLayer(createDodoHttpClient(addons.engine(dispatcher)), flowOf(true), { 1 }, dispatcher))
    }

    private suspend fun StremioClient.reasonFor(url: String) = assertFailsWith<RequestError> { fetchManifest(url) }.reason

    @Test
    fun `a manifest is loaded, also from an address with a query`() =
        runTest {
            val addons = LineUps.normal()
            val main = addons.addons.first()
            assertEquals(main.manifest, client(addons).fetchManifest(main.manifestUrl).manifest)
            assertEquals(main.manifest, client(addons).fetchManifest(main.manifestUrl + "?token=1").manifest)
        }

    @Test
    fun `another address is refused without a request`() =
        runTest {
            val addons = LineUps.normal()
            assertEquals(Reason.BadAddress, client(addons).reasonFor("https://main.test/addon"))
            assertEquals(emptyList(), addons.requests)
        }

    @Test
    fun `an incomplete manifest is unreadable and a missing one refused`() =
        runTest {
            fun addon(
                name: String,
                reply: AddonReply,
            ) = ScriptedAddon(name, JsonObject(emptyMap())) { reply }
            val client =
                client(
                    ScriptedAddons(
                        listOf(
                            addon("incomplete", AddonReply.Json("""{"id":"x","name":"X","version":"1.0.0","types":[]}""")),
                            addon("page", AddonReply.Json("<html>")),
                            addon("missing", AddonReply.Status(404)),
                        ),
                    ),
                )
            assertEquals(Reason.Unreadable, client.reasonFor("https://incomplete.test/manifest.json"))
            assertEquals(Reason.Unreadable, client.reasonFor("https://page.test/manifest.json"))
            assertEquals(Reason.Refused, client.reasonFor("https://missing.test/manifest.json"))
        }

    @Test
    fun `the user may try an add-on that rests`() =
        runTest {
            val client = client(LineUps.rough())
            repeat(5) { assertEquals(Reason.NoConnection, client.reasonFor("https://down.test/manifest.json")) }
        }
}
