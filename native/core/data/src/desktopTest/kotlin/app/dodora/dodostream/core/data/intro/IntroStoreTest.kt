package app.dodora.dodostream.core.data.intro

import app.dodora.dodostream.core.data.cache.ResponseCache
import app.dodora.dodostream.core.data.db.UserStore
import app.dodora.dodostream.core.data.library.LibraryTest
import app.dodora.dodostream.core.data.network.createDodoHttpClient
import app.dodora.dodostream.core.data.request.RequestLayer
import app.dodora.dodostream.core.data.testing.AddonReply
import app.dodora.dodostream.core.data.testing.ScriptedAddon
import app.dodora.dodostream.core.data.testing.ScriptedAddons
import app.dodora.dodostream.core.model.EpisodeKey
import app.dodora.dodostream.core.model.TitleId
import app.dodora.dodostream.core.model.chapters.IntroTimes
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.days

@OptIn(ExperimentalCoroutinesApi::class)
class IntroStoreTest : LibraryTest() {
    private var reply: AddonReply = AddonReply.Json("""{"start_ms":314500,"end_ms":331000,"confidence":1}""")
    private val introDb = ScriptedAddon("introdb", buildJsonObject { put("id", "introdb") }, reply = { reply }, host = "api.introdb.app")
    private val network = ScriptedAddons(listOf(introDb))

    private fun test(block: suspend TestScope.(IntroStore) -> Unit) = runTest { block(start()) }

    /** The app with whatever is on the disk. */
    private fun TestScope.start(): IntroStore {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val requests = RequestLayer(createDodoHttpClient(network.engine(dispatcher)), flowOf(true), { now }, dispatcher)
        return IntroStore(
            UserStore(watchedDrivers, dispatcher),
            ResponseCache(watchedDrivers, requests, flowOf(true), { now }, dispatcher),
        )
    }

    private suspend fun IntroStore.ask(
        show: String = "tt0903747",
        number: Int = 2,
    ) = intro(TitleId(1), EpisodeKey.of(1, number), show, "$show:1:$number")

    @Test
    fun `an episode is asked for once, and the answer stays for a month`() =
        test { intros ->
            assertEquals(IntroTimes(314_500, 331_000), intros.ask())
            assertEquals(listOf("https://api.introdb.app/intro?imdb_id=tt0903747&season=1&episode=2"), network.requests)
            now += 29.days.inWholeMilliseconds
            assertEquals(IntroTimes(314_500, 331_000), start().ask())
            assertEquals(1, network.requests.size)
            now += 2.days.inWholeMilliseconds
            start().ask()
            assertEquals(2, network.requests.size)
        }

    @Test
    fun `that nothing is known is kept for three days`() {
        reply = AddonReply.Status(404)
        test { intros ->
            assertNull(intros.ask())
            now += 2.days.inWholeMilliseconds
            assertNull(start().ask())
            assertEquals(1, network.requests.size)
            now += 2.days.inWholeMilliseconds
            assertNull(start().ask())
            assertEquals(2, network.requests.size)
        }
    }

    @Test
    fun `an answer without times is none`() {
        reply = AddonReply.Json("""{"start_ms":null}""")
        test { intros -> assertNull(intros.ask()) }
    }

    @Test
    fun `a title that IMDb does not know costs no request`() =
        test { intros ->
            assertNull(intros.ask("kitsu:41982"))
            assertNull(intros.ask("salt"))
            assertEquals(emptyList(), network.requests)
        }
}
