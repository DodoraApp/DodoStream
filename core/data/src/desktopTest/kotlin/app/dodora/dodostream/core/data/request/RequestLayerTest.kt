package app.dodora.dodostream.core.data.request

import app.dodora.dodostream.core.data.network.createDodoHttpClient
import app.dodora.dodostream.core.data.request.RequestError.Reason
import app.dodora.dodostream.core.data.testing.AddonCall
import app.dodora.dodostream.core.data.testing.AddonReply
import app.dodora.dodostream.core.data.testing.LineUps
import app.dodora.dodostream.core.data.testing.ScriptedAddon
import app.dodora.dodostream.core.data.testing.ScriptedAddons
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class RequestLayerTest {
    private val online = MutableStateFlow(true)

    private fun TestScope.layer(addons: ScriptedAddons): RequestLayer {
        val dispatcher = StandardTestDispatcher(testScheduler)
        return RequestLayer(createDodoHttpClient(addons.engine(dispatcher)), online, { START + currentTime }, dispatcher, Random(1))
    }

    private fun request(
        addon: String,
        path: String = "/meta/movie/${LineUps.movieId(1)}.json",
        kind: RequestKind = RequestKind.Meta,
    ) = AddonRequest("https://$addon.test/manifest.json", kind, path)

    /** An add-on of this test alone. */
    private fun addon(
        name: String = "one",
        delayMillis: Long = 1_000,
        reply: (AddonCall) -> AddonReply = { AddonReply.Json("{}") },
    ) = ScriptedAddon(name, JsonObject(emptyMap()), delayMillis, reply = reply)

    private suspend fun RequestLayer.errorOf(
        request: AddonRequest,
        importance: Importance = Importance.Visible,
    ): RequestError = assertFailsWith<RequestError> { fetch(request, importance) }

    // Order and limits

    @Test
    fun `the more important request overtakes in the queue`() =
        runTest {
            val addons = ScriptedAddons(listOf(addon()))
            val layer = layer(addons)
            repeat(RequestLayer.PER_HOST) { launch { layer.fetch(request("one", "/running$it"), Importance.Visible) } }
            runCurrent()
            for (importance in Importance.entries.reversed()) launch { layer.fetch(request("one", "/$importance"), importance) }
            testScheduler.advanceUntilIdle()
            assertEquals(Importance.entries.map { "https://one.test/$it" }, addons.requests.drop(RequestLayer.PER_HOST))
        }

    @Test
    fun `a waiting request moves up when somebody needs it more`() =
        runTest {
            val addons = ScriptedAddons(listOf(addon()))
            val layer = layer(addons)
            repeat(RequestLayer.PER_HOST) { launch { layer.fetch(request("one", "/running$it"), Importance.Visible) } }
            runCurrent()
            launch { layer.fetch(request("one", "/visible"), Importance.Visible) }
            launch { layer.fetch(request("one", "/wanted"), Importance.Background) }
            launch { layer.fetch(request("one", "/wanted"), Importance.Opened) }
            testScheduler.advanceUntilIdle()
            assertEquals(listOf("https://one.test/wanted", "https://one.test/visible"), addons.requests.drop(RequestLayer.PER_HOST))
        }

    @Test
    fun `four at a time go to one host and eight in total`() =
        runTest {
            val cast = listOf("a", "b", "c", "d").map { addon(it) }
            val addons = ScriptedAddons(cast)
            val layer = layer(addons)
            for (addon in cast) repeat(10) { launch { layer.fetch(request(addon.name, "/$it"), Importance.Opened) } }
            testScheduler.advanceUntilIdle()
            assertEquals(40, addons.requests.size)
            assertEquals(8, addons.mostAtOnce)
            assertEquals(4, cast.maxOf { addons.mostAtOnce(it) })
        }

    @Test
    fun `silent add-ons do not take every place from the others`() =
        runTest {
            val addons = LineUps.rough()
            val layer = layer(addons)
            for (name in listOf("down", "slow")) {
                repeat(
                    10,
                ) {
                    backgroundScope.launch {
                        layer.fetch(
                            request(name, "/stream/movie/$it.json", RequestKind.Streams),
                            Importance.Visible,
                        )
                    }
                }
            }
            runCurrent()
            layer.fetch(request("main"), Importance.Visible)
            assertEquals(ScriptedAddon.FAST_MILLIS, currentTime)
        }

    // Shared and cancelled requests

    @Test
    fun `the same request runs once, and leaving early takes it from nobody else`() =
        runTest {
            val addons = LineUps.rough()
            val layer = layer(addons)
            val first = launch { layer.fetch(request("slow"), Importance.Visible) }
            val second = async { layer.fetch(request("slow"), Importance.Background) }
            advanceTimeBy(1_000)
            first.cancelAndJoin()
            assertTrue("Movie 1" in second.await().body.orEmpty())
            assertEquals(1, addons.requests.size)
            // It is over now, so the next one asks again.
            layer.fetch(request("slow"), Importance.Visible)
            assertEquals(2, addons.requests.size)
        }

    @Test
    fun `a request nobody waits for ends and frees its place`() =
        runTest {
            val addons = ScriptedAddons(listOf(addon { if ("silent" in it.path) AddonReply.Silence else AddonReply.Json("{}") }))
            val layer = layer(addons)
            val silent = List(RequestLayer.PER_HOST + 2) { launch { layer.fetch(request("one", "/silent$it"), Importance.Opened) } }
            advanceTimeBy(2_000)
            // The last ones first: a freed place would go to the next in the queue.
            silent.reversed().forEach { it.cancelAndJoin() }
            layer.fetch(request("one", "/next"), Importance.Background)
            assertEquals(3_000, currentTime)
            // The two that were still in the queue were never sent.
            assertEquals(RequestLayer.PER_HOST + 1, addons.requests.size)
        }

    // Trying again

    @Test
    fun `flaky succeeds at the third try with the distance the server asks for`() =
        runTest {
            val addons = LineUps.rough()
            val answer = layer(addons).fetch(request("flaky"), Importance.Visible)
            assertTrue("Movie 1" in answer.body.orEmpty())
            assertEquals(3, addons.requests.size)
            // One second and up to a quarter after the 500, exactly three after the 429, and three answers.
            assertTrue(currentTime in 4_150..4_400, "$currentTime")
        }

    @Test
    fun `a successful answer with a wait is asked for again after that time`() =
        runTest {
            val body = """{"meta":{"name":"Movie 1"}}"""
            val addons =
                ScriptedAddons(
                    listOf(
                        addon(delayMillis = 0) {
                            if (it.count < 3) AddonReply.Status(200, retryAfterSeconds = 3) else AddonReply.Json(body)
                        },
                    ),
                )
            val answer = layer(addons).fetch(request("one"), Importance.Visible)
            assertEquals(body, answer.body)
            assertEquals(3, addons.requests.size)
            assertEquals(6_000, currentTime)
        }

    @Test
    fun `a successful answer without a wait is answered normally`() =
        runTest {
            val body = """{"meta":{"name":"Movie 1"}}"""
            val addons = ScriptedAddons(listOf(addon(delayMillis = 0) { AddonReply.Json(body) }))
            val answer = layer(addons).fetch(request("one"), Importance.Visible)
            assertEquals(body, answer.body)
            assertEquals(1, addons.requests.size)
            assertEquals(0, currentTime)
        }

    @Test
    fun `without a hint the distance grows, and three tries are the end`() =
        runTest {
            val times = mutableListOf<Long>()
            val addons =
                ScriptedAddons(
                    listOf(
                        addon(delayMillis = 0) {
                            times += currentTime
                            AddonReply.Status(503)
                        },
                    ),
                )
            assertEquals("Refused: 503", layer(addons).errorOf(request("one")).message)
            val distances = times.zipWithNext { a, b -> b - a }
            assertEquals(2, distances.size)
            assertTrue(distances[0] in 1_000..1_250 && distances[1] in 2_000..2_500, "$distances")
        }

    @Test
    fun `a long wait is not sat out but respected`() =
        runTest {
            val addons = ScriptedAddons(listOf(addon { if (it.count == 1) AddonReply.Status(429, 600) else AddonReply.Json("{}") }))
            val layer = layer(addons)
            val error = layer.errorOf(request("one"))
            assertEquals(Reason.Refused to START + currentTime + 600_000, error.reason to error.retryAt)
            assertEquals(Reason.Resting, layer.errorOf(request("one", "/other")).reason)
            advanceTimeBy(600_000)
            layer.fetch(request("one"), Importance.Visible)
            assertEquals(2, addons.requests.size)
        }

    @Test
    fun `other refusals are not repeated, and a missing page means nothing found`() =
        runTest {
            val addons = ScriptedAddons(listOf(addon { AddonReply.Status(if ("missing" in it.path) 404 else 403) }))
            val layer = layer(addons)
            assertEquals("Refused: 403", layer.errorOf(request("one")).message)
            assertNull(layer.fetch(request("one", "/missing"), Importance.Visible).body)
            assertEquals(2, addons.requests.size)
        }

    @Test
    fun `waiting for the next try frees the place`() =
        runTest {
            val addons =
                ScriptedAddons(
                    listOf(
                        addon(delayMillis = 100) {
                            if ("bad" in
                                it.path
                            ) {
                                AddonReply.Status(500)
                            } else {
                                AddonReply.Json("{}")
                            }
                        },
                    ),
                )
            val layer = layer(addons)
            repeat(RequestLayer.PER_HOST) { launch { layer.errorOf(request("one", "/bad$it")) } }
            advanceTimeBy(101)
            layer.fetch(request("one", "/good"), Importance.Background)
            assertTrue(currentTime < 1_000, "$currentTime")
        }

    // Limits and rest

    @Test
    fun `an answer has a limit and a silent server is asked once`() =
        runTest {
            val addons = LineUps.rough()
            assertEquals(Reason.TooSlow, layer(addons).errorOf(request("down", "/stream/movie/tt1.json", RequestKind.Streams)).reason)
            assertEquals(RequestKind.Streams.limit.inWholeMilliseconds, currentTime)
            assertEquals(1, addons.requests.size)
        }

    @Test
    fun `after three failures in a row an add-on rests for five minutes`() =
        runTest {
            val addons = LineUps.rough()
            val layer = layer(addons)
            repeat(2) { layer.errorOf(request("down", "/meta/movie/$it.json")) }
            assertEquals(emptyMap(), layer.failing)
            layer.errorOf(request("down", "/meta/movie/2.json"))
            val since = layer.failing.getValue("https://down.test/manifest.json")
            assertTrue(since in START..START + 5_000, "$since")

            val sent = addons.requests.size
            val error = layer.errorOf(request("down", "/meta/movie/3.json"), Importance.Playback)
            assertEquals(Reason.Resting to sent, error.reason to addons.requests.size)
            // Others are not affected.
            layer.fetch(request("main"), Importance.Visible)

            // After the rest one more failure is enough for the next one.
            advanceTimeBy(RequestLayer.REST_MILLIS)
            assertEquals(Reason.NoConnection, layer.errorOf(request("down", "/meta/movie/4.json")).reason)
            assertEquals(Reason.Resting, layer.errorOf(request("down", "/meta/movie/5.json")).reason)
        }

    @Test
    fun `requests in the queue of a resting add-on are not sent any more`() =
        runTest {
            val addons = LineUps.rough()
            val layer = layer(addons)
            val errors =
                List(
                    20,
                ) { async { layer.errorOf(request("down", "/stream/movie/$it.json", RequestKind.Streams)).reason } }.awaitAll()
            assertEquals(4, addons.requests.size)
            assertEquals(mapOf(Reason.TooSlow to 4, Reason.Resting to 16), errors.groupingBy { it }.eachCount())
        }

    @Test
    fun `an answer in between ends the row of failures`() =
        runTest {
            val healthy = CompletableDeferred<Unit>()
            val addons =
                ScriptedAddons(
                    listOf(
                        addon {
                            if (healthy.isCompleted ||
                                "good" in it.path
                            ) {
                                AddonReply.Json("{}")
                            } else {
                                AddonReply.Refuse
                            }
                        },
                    ),
                )
            val layer = layer(addons)
            repeat(2) { layer.errorOf(request("one", "/bad$it")) }
            layer.fetch(request("one", "/good"), Importance.Visible)
            repeat(2) { layer.errorOf(request("one", "/bad$it")) }
            assertEquals(emptyMap(), layer.failing)
            layer.errorOf(request("one", "/bad"))
            assertEquals(1, layer.failing.size)

            // "Try again" ends the rest, and an answer clears the mark.
            healthy.complete(Unit)
            assertEquals(Reason.Resting, layer.errorOf(request("one", "/bad")).reason)
            layer.wake("https://one.test/manifest.json")
            layer.fetch(request("one", "/bad"), Importance.Opened)
            assertEquals(emptyMap(), layer.failing)
        }

    @Test
    fun `without a network nothing is sent and no add-on is blamed`() =
        runTest {
            val addons = LineUps.normal()
            val layer = layer(addons)
            online.value = false
            repeat(5) { assertEquals(Reason.Offline, layer.errorOf(request("main", "/meta/movie/$it.json")).reason) }
            assertEquals(0, addons.requests.size)
            online.value = true
            layer.fetch(request("main"), Importance.Visible)
            assertEquals(1, addons.requests.size)
        }

    // Addresses

    @Test
    fun `a configuration in the query stays on every request`() {
        val request = AddonRequest("https://one.test/key/manifest.json?token=secret", RequestKind.Meta, "/meta/movie/tt1.json")
        assertEquals("https://one.test/key/meta/movie/tt1.json?token=secret", request.url)
        assertEquals("https://one.test/key/manifest.json?token=secret", AddonRequest.manifest(request.manifestUrl).url)
    }

    @Test
    fun `no error and no log text holds the address`() =
        runTest {
            val layer = layer(LineUps.rough())
            val request = AddonRequest("https://down.test/secret/manifest.json", RequestKind.Meta, "/meta/movie/tt1.json")
            assertTrue("secret" !in layer.errorOf(request).stackTraceToString() + request)
            assertEquals(Reason.BadAddress, layer.errorOf(request.copy(manifestUrl = "https://a b:secret/manifest.json")).reason)
        }

    private companion object {
        const val START = 1_800_000_000_000L
    }

    private val RequestLayer.failing get() = health.value.filterValues { it != null }
}
