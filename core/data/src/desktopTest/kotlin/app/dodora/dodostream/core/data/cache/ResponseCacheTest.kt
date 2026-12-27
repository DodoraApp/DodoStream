package app.dodora.dodostream.core.data.cache

import app.dodora.dodostream.core.data.db.DatabaseTest
import app.dodora.dodostream.core.data.db.queryText
import app.dodora.dodostream.core.data.network.createDodoHttpClient
import app.dodora.dodostream.core.data.request.AddonRequest
import app.dodora.dodostream.core.data.request.Importance
import app.dodora.dodostream.core.data.request.RequestError.Reason
import app.dodora.dodostream.core.data.request.RequestKind
import app.dodora.dodostream.core.data.request.RequestLayer
import app.dodora.dodostream.core.data.stremio.StremioQueries
import app.dodora.dodostream.core.data.testing.AddonCall
import app.dodora.dodostream.core.data.testing.AddonReply
import app.dodora.dodostream.core.data.testing.LineUps
import app.dodora.dodostream.core.data.testing.ScriptedAddon
import app.dodora.dodostream.core.data.testing.ScriptedAddons
import app.dodora.dodostream.core.model.MetaPreview
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** On real SQLite files, with the clock of the test. */
@OptIn(ExperimentalCoroutinesApi::class)
class ResponseCacheTest : DatabaseTest() {
    private val online = MutableStateFlow(true)

    /** What the add-on of these tests does; its catalog has one title, whose name is the number of the answer. */
    private var answers = 0
    private var hints = ""
    private var reply: (AddonCall) -> AddonReply = { AddonReply.Json("""{"metas":[{"id":"a","name":"${++answers}"}]$hints}""") }
    private val addons = ScriptedAddons(listOf(ScriptedAddon("one", JsonObject(emptyMap())) { reply(it) }))
    private val url = "https://one.test/manifest.json"
    private val catalog = StremioQueries.catalog(url, "movie", "top")
    private val down: (AddonCall) -> AddonReply = { AddonReply.Status(403) }

    private fun TestScope.cache(
        addons: ScriptedAddons = this@ResponseCacheTest.addons,
        limitBytes: Long = ResponseCache.LIMIT_BYTES,
    ): ResponseCache {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val now = { NOW_MILLIS + currentTime }
        val requests = RequestLayer(createDodoHttpClient(addons.engine(dispatcher)), online, now, dispatcher)
        return ResponseCache(drivers, requests, online, now, dispatcher, limitBytes)
    }

    /** Everything a screen shows for [query] from now on. */
    private fun <T : Any> TestScope.watch(
        cache: ResponseCache,
        query: AddonQuery<T>,
    ): List<Cached<T>> =
        mutableListOf<Cached<T>>().also { shown ->
            backgroundScope.launch { cache.observe(query, Importance.Visible).collect { shown += it } }
        }

    private suspend fun <T : Any> ResponseCache.settled(query: AddonQuery<T>) = observe(query, Importance.Visible).first { it.settled }

    private suspend fun ResponseCache.name() = nameOf(settled(catalog))

    private fun nameOf(cached: Cached<List<MetaPreview>>) = assertIs<Cached.Found<List<MetaPreview>>>(cached).value.single().name

    private fun TestScope.wait(duration: Duration) = advanceTimeBy(duration)

    // The states of an entry

    @Test
    fun `missing - a skeleton, then the answer`() =
        runTest {
            val shown = watch(cache(), catalog)
            wait(1.minutes)
            assertEquals(Cached.Loading, shown.first())
            assertEquals(listOf("1"), shown.drop(1).map(::nameOf))
        }

    @Test
    fun `fresh - at once and without a request, also after a restart`() =
        runTest {
            cache().run {
                name()
                close()
            }
            wait(59.minutes)
            val shown = watch(cache(), catalog)
            runCurrent()
            assertEquals(listOf("1"), shown.map(::nameOf))
            assertEquals(1, addons.requests.size)
        }

    @Test
    fun `stale - at once, and renewed behind it`() =
        runTest {
            val cache = cache()
            cache.name()
            wait(2.hours)
            val shown = watch(cache, catalog)
            wait(1.minutes)
            assertEquals(listOf("1" to true, "2" to false), shown.map { nameOf(it) to (it as Cached.Found).refreshing })
            assertEquals(2, addons.requests.size)
        }

    @Test
    fun `failed - the last usable answer stays with a hint`() =
        runTest {
            val cache = cache()
            cache.name()
            wait(2.hours)
            reply = down
            val shown = cache.settled(catalog)
            assertEquals("1", nameOf(shown))
            assertEquals(Reason.Refused, (shown as Cached.Found).error?.reason)
        }

    @Test
    fun `too old - not shown any more`() =
        runTest {
            val cache = cache()
            cache.name()
            wait(7.days)
            reply = down
            val shown = watch(cache, catalog)
            wait(10.minutes)
            assertEquals(Cached.Loading, shown.first())
            assertEquals(listOf(Reason.Refused), shown.drop(1).map { assertIs<Cached.Failed>(it).error.reason }.distinct())
        }

    @Test
    fun `nothing found - remembered for a shorter time`() =
        runTest {
            val cache = cache()
            reply = { AddonReply.Status(404) }
            val query = StremioQueries.meta(url, "movie", "tt1")
            assertEquals(Cached.NothingFound, cache.settled(query))
            wait(59.minutes)
            assertEquals(Cached.NothingFound, cache.settled(query))
            assertEquals(1, addons.requests.size)
            wait(1.minutes)
            cache.settled(query)
            assertEquals(2, addons.requests.size)
        }

    @Test
    fun `nothing found does not erase an answer that is still usable`() =
        runTest {
            val cache = cache()
            cache.name()
            wait(2.hours)
            reply = { AddonReply.Status(404) }
            repeat(2) { assertEquals("1", cache.name()) }
        }

    @Test
    fun `an add-on that was set up anew is asked although its answers are fresh`() =
        runTest {
            val cache = cache()
            assertEquals("1", cache.name())
            assertEquals("1", cache.name())
            cache.refresh(url)
            assertEquals("2", cache.name())
            cache.refresh("https://other.test/manifest.json")
            assertEquals("2", cache.name())
        }

    @Test
    fun `what is on the screen follows an add-on that was set up anew`() =
        runTest {
            val cache = cache()
            val shown = watch(cache, catalog)
            wait(1.minutes)
            cache.refresh(url)
            wait(1.minutes)
            assertEquals(listOf("1", "2"), shown.drop(1).map(::nameOf).distinct())
        }

    @Test
    fun `an unreadable answer is not stored`() =
        runTest {
            val cache = cache()
            cache.name()
            wait(2.hours)
            for (body in listOf("<html>", "[]", "{}")) {
                reply = { AddonReply.Json(body) }
                cache.retry(url)
                val shown = cache.settled(catalog)
                assertEquals("1" to Reason.Unreadable, nameOf(shown) to (shown as Cached.Found).error?.reason)
            }
        }

    // Times

    @Test
    fun `the add-on's times count within our bounds`() =
        runTest {
            suspend fun requestsAfter(
                hint: String,
                duration: Duration,
            ): Int {
                hints = hint
                val cache = cache()
                cache.retry(url)
                val query = StremioQueries.catalog(url, "movie", "id${answers + duration.inWholeSeconds}$hint")
                cache.settled(query)
                val before = addons.requests.size
                wait(duration)
                cache.settled(query)
                cache.close()
                return addons.requests.size - before
            }
            assertEquals(
                listOf(0, 1),
                listOf(requestsAfter(""","cacheMaxAge":7200""", 119.minutes), requestsAfter(""","cacheMaxAge":7200""", 121.minutes)),
            )
            assertEquals(
                listOf(0, 1),
                listOf(requestsAfter(""","cacheMaxAge":0""", 4.minutes), requestsAfter(""","cacheMaxAge":0""", 6.minutes)),
            )
            assertEquals(1, requestsAfter(""","cacheMaxAge":99999999""", 25.hours))
            assertEquals(0, requestsAfter(""","cacheMaxAge":"soon"""", 59.minutes))
        }

    @Test
    fun `an add-on can shorten how long an answer stays usable, but not lengthen it`() {
        fun usable(vararg hint: Pair<String, Long>) =
            CachePolicy.Catalog.usableFor(
                CacheHints.of(JsonObject(hint.associate { (name, value) -> name to JsonPrimitive(value) })),
            )
        assertEquals(7.days, usable())
        assertEquals(3.hours, usable("staleRevalidate" to 60, "staleError" to 7_200))
        assertEquals(7.days, usable("staleError" to 99_999_999))
        assertEquals(1.hours, CachePolicy.Search.usableFor(CacheHints(5.hours, 5.hours)))
    }

    @Test
    fun `an answer from the future is renewed`() =
        runTest {
            val store = AnswerStore(drivers, ResponseCache.LIMIT_BYTES, { NOW_MILLIS }, StandardTestDispatcher(testScheduler))
            val later = NOW_MILLIS + 400.days.inWholeMilliseconds
            store.save(catalog.request, StoredAnswer("""{"metas":[{"id":"a","name":"old"}]}""", later, later + 9, later + 9))
            assertEquals("1", cache().name())
        }

    // Failures

    @Test
    fun `while it is observed a failure is repeated with growing distance`() =
        runTest {
            val times = mutableListOf<Long>()
            reply = {
                times += currentTime
                AddonReply.Status(403)
            }
            watch(cache(), catalog)
            wait(200.minutes)
            assertEquals(listOf(1L, 2, 4, 8, 16, 32, 60, 60), times.zipWithNext { a, b -> (b - a) / 60_000 }.take(8))
        }

    @Test
    fun `a failure that two observers share counts once`() =
        runTest {
            val cache = cache()
            reply = down
            repeat(2) { watch(cache, catalog) }
            // Asked at 0, 1 and 3 minutes; counted twice it would be 0, 1 and 2.
            wait(150.seconds)
            assertEquals(2, addons.requests.size)
            wait(1.minutes)
            assertEquals(3, addons.requests.size)
        }

    @Test
    fun `coming back soon after a failure shows the answer and sends nothing`() =
        runTest {
            val cache = cache()
            cache.name()
            wait(2.hours)
            reply = down
            cache.name()
            assertEquals("1", cache.name())
            assertEquals(2, addons.requests.size)
        }

    @Test
    fun `try again asks at once`() =
        runTest {
            val healthy = reply
            reply = down
            val cache = cache()
            val shown = watch(cache, catalog)
            wait(10.minutes)
            reply = healthy
            val sent = addons.requests.size
            cache.retry(url)
            wait(1.minutes)
            assertEquals("1", nameOf(shown.last()))
            assertIs<Cached.Loading>(shown[shown.size - 2])
            assertEquals(sent + 1, addons.requests.size)
        }

    @Test
    fun `without a network the answer stays, and it is renewed when the network is back`() =
        runTest {
            val cache = cache()
            cache.name()
            wait(2.hours)
            online.value = false
            val shown = watch(cache, catalog)
            wait(5.hours)
            assertEquals(Reason.Offline, assertIs<Cached.Found<*>>(shown.last()).error?.reason)
            assertEquals(1, addons.requests.size)
            online.value = true
            wait(1.minutes)
            assertEquals("2", nameOf(shown.last()))
            assertEquals(2, addons.requests.size)
        }

    // Several observers

    @Test
    fun `two observers cost one request, and one may leave`() =
        runTest {
            val cache = cache()
            val first = launch { cache.observe(catalog, Importance.Visible).collect {} }
            val second = watch(cache, catalog)
            advanceTimeBy(10)
            first.cancelAndJoin()
            wait(1.minutes)
            assertEquals(listOf("1"), second.drop(1).map(::nameOf))
            assertEquals(1, addons.requests.size)
        }

    @Test
    fun `an open screen follows an answer that somebody else asked for`() =
        runTest {
            val cache = cache()
            val shown = watch(cache, catalog)
            wait(2.hours)
            assertEquals("1", nameOf(shown.last()))
            cache.name()
            runCurrent()
            assertEquals("2", nameOf(shown.last()))
        }

    // Disk and memory

    @Test
    fun `streams stay in memory`() =
        runTest {
            reply = { AddonReply.Json("""{"streams":[{"url":"https://one.test/key/a.mp4"}]}""") }
            val streams = StremioQueries.streams(url, "movie", "tt1")
            val cache = cache()
            repeat(2) { cache.settled(streams) }
            assertEquals(1, addons.requests.size)
            cache.close()
            assertEquals(0, stored())
            cache().settled(streams)
            assertEquals(2, addons.requests.size)
        }

    @Test
    fun `neither the address nor an oversized answer is stored`() =
        runTest {
            val cache = cache()
            cache.name()
            // Random digits hardly shrink.
            val noise = Random(1).let { random -> CharArray(2_500_000) { (33 + random.nextInt(90)).toChar() } }.concatToString()
            reply = { AddonReply.Json("""{"metas":[{"id":"a","name":"big"}],"x":"${noise.filter { it !in "\"\\" }}"}""") }
            assertEquals("big", nameOf(cache.settled(StremioQueries.catalog(url, "movie", "big"))))
            cache.close()
            assertEquals(1, stored())
            val driver = drivers.openCache()
            assertTrue("one.test" !in driver.run { queryText("SELECT source || kind || request FROM response").orEmpty() })
            driver.close()
        }

    @Test
    fun `at the limit the longest unused answers go first`() =
        runTest {
            // Every answer takes a little more than 200 bytes.
            val cache = cache(limitBytes = 2_500)

            suspend fun open(number: Int) = cache.settled(StremioQueries.catalog(url, "movie", "c$number"))
            for (number in 1..5) {
                open(number)
                wait(1.minutes)
            }
            wait(1.hours)
            // Used again, although stored first.
            reply = down
            open(1)
            reply = { AddonReply.Json("""{"metas":[]}""") }
            for (number in 6..12) open(number)
            cache.close()
            val left = drivers.openCache().run { queryText("SELECT group_concat(request, ' ') FROM response").orEmpty().also { close() } }
            assertTrue("c1.json" in left && "c12.json" in left && "c2.json" !in left, left)
            assertTrue(stored() in 5..11)
        }

    @Test
    fun `the last use is written once an hour at most`() =
        runTest {
            val cache = cache()

            suspend fun usedAt(): Long {
                cache.settled(catalog)
                runCurrent()
                return drivers.openCache().run { queryText("SELECT used_at FROM response").orEmpty().toLong().also { close() } }
            }
            val first = usedAt()
            wait(30.minutes)
            assertEquals(first, usedAt())
            // The answer is stale by then, but the request for a new one fails.
            reply = down
            wait(31.minutes)
            assertTrue(usedAt() >= first + 1.hours.inWholeMilliseconds)
        }

    @Test
    fun `without a usable file the app works from the network`() =
        runTest {
            val cache = cache()
            cache.name()
            cache.close()
            drivers.openCache().run {
                execute(null, "DROP TABLE response", 0)
                close()
            }
            assertEquals("2", cache().name())
        }

    // Several add-ons

    @Test
    fun `in the rough line-up every add-on ends as expected, and no one waits for another`() =
        runTest {
            val rough = LineUps.rough()
            val cache = cache(rough)
            val done = mutableMapOf<String, Pair<Cached<*>, Long>>()
            for (addon in rough.addons.filter { it.manifest.catalogs.isNotEmpty() }) {
                backgroundScope.launch {
                    done[addon.name] = cache.settled(StremioQueries.catalog(addon.manifestUrl, "movie", "top")) to currentTime
                }
            }
            wait(30.minutes)

            fun size(name: String) = assertIs<Cached.Found<List<*>>>(done.getValue(name).first).value.size
            assertEquals(listOf(100, 100, 100, 100), listOf("main", "overlap", "slow", "flaky").map(::size))
            assertEquals(3, size("broken"))
            assertIs<Cached.Failed>(done.getValue("down").first)
            assertEquals(ScriptedAddon.FAST_MILLIS, done.getValue("main").second)
            assertEquals(8_000, done.getValue("slow").second)
        }

    private fun stored(): Int = drivers.openCache().run { count("response").also { close() } }

    @Test
    fun `the keys of stored kinds never change`() {
        assertEquals(
            listOf("manifest", "catalog", "search", "meta", "streams", "subtitles", "intro", "anime-ids", "skip-times") +
                listOf("title-facts", "title-ratings", "similar-titles", "title-lists", "film-series"),
            RequestKind.entries.map { it.key },
        )
        assertEquals("AddonRequest(manifest)", AddonRequest.manifest(url).toString())
    }
}
