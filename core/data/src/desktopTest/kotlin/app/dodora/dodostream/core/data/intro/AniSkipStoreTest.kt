package app.dodora.dodostream.core.data.intro

import app.dodora.dodostream.core.data.addons.AddonStore
import app.dodora.dodostream.core.data.cache.ResponseCache
import app.dodora.dodostream.core.data.catalog.DetailsStore
import app.dodora.dodostream.core.data.db.UserStore
import app.dodora.dodostream.core.data.library.LibraryTest
import app.dodora.dodostream.core.data.network.createDodoHttpClient
import app.dodora.dodostream.core.data.request.RequestLayer
import app.dodora.dodostream.core.data.stremio.StremioClient
import app.dodora.dodostream.core.data.testing.AddonReply
import app.dodora.dodostream.core.data.testing.ScriptedAddon
import app.dodora.dodostream.core.data.testing.ScriptedAddons
import app.dodora.dodostream.core.model.EpisodeKey
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.TitleId
import app.dodora.dodostream.core.model.chapters.ChapterKind
import app.dodora.dodostream.core.model.chapters.TimedPart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days

@OptIn(ExperimentalCoroutinesApi::class)
class AniSkipStoreTest : LibraryTest() {
    private var mapping: AddonReply = AddonReply.Json("""{"myanimelist":700}""")
    private var times: AddonReply =
        AddonReply.Json(
            """{"found":true,"results":[
            {"interval":{"startTime":57.5,"endTime":147.5},"skipType":"op","skipId":"a","episodeLength":1420.061},
            {"interval":{"startTime":1290,"endTime":1380},"skipType":"ed","skipId":"b","episodeLength":1420},
            {"interval":{"startTime":1,"endTime":50},"skipType":"new-type","skipId":"c","episodeLength":1420}]}""",
        )
    private val arm = ScriptedAddon("arm", manifest("arm"), reply = { mapping }, host = "arm.haglund.dev")
    private val aniSkip = ScriptedAddon("aniskip", manifest("aniskip"), reply = { times }, host = "api.aniskip.com")
    private val network = ScriptedAddons(listOf(arm, aniSkip))
    private val parts =
        listOf(
            TimedPart(ChapterKind.Intro, 57_500, 147_500, 1_420_061),
            TimedPart(ChapterKind.Credits, 1_290_000, 1_380_000, 1_420_000),
        )

    private fun manifest(id: String) = buildJsonObject { put("id", id) }

    private fun test(block: suspend TestScope.(AniSkipStore) -> Unit) = runTest { block(start()) }

    /** The app with whatever is on the disk. */
    private fun TestScope.start(): AniSkipStore {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val requests = RequestLayer(createDodoHttpClient(network.engine(dispatcher)), flowOf(true), { now }, dispatcher)
        val cache = ResponseCache(watchedDrivers, requests, flowOf(true), { now }, dispatcher)
        val store = UserStore(watchedDrivers, dispatcher)
        return AniSkipStore(store, cache, DetailsStore(AddonStore(store, StremioClient(requests), requests) { now }, cache))
    }

    private suspend fun AniSkipStore.ask(
        show: String,
        season: Int = 1,
        number: Int = 5,
        videoId: String = "$show:$season:$number",
    ) = parts(AskedEpisode(TitleId(1), EpisodeKey.of(season, number), show, videoId, season, number), durationMs = 1_420_200)

    private val asked get() = network.requests.map { it.substringAfter("//") }

    @Test
    fun `a block from Kitsu is translated and asked for once`() =
        test { store ->
            assertEquals(parts, store.ask("kitsu:12", videoId = "kitsu:12:5"))
            assertEquals(
                listOf(
                    "arm.haglund.dev/api/v2/ids?source=kitsu&id=12&include=myanimelist",
                    "api.aniskip.com/v2/skip-times/700/5?types=op&types=ed&types=recap&episodeLength=1420",
                ),
                asked,
            )
            now += 6.days.inWholeMilliseconds
            assertEquals(parts, start().ask("kitsu:12", videoId = "kitsu:12:5"))
            assertEquals(2, asked.size)
        }

    @Test
    fun `an ID of MyAnimeList needs no translation`() =
        test { store ->
            assertEquals(parts, store.ask("mal:44"))
            assertEquals(listOf("api.aniskip.com"), asked.map { it.substringBefore("/") })
            assertTrue("/44/5" in asked.single())
        }

    @Test
    fun `a season at IMDb counts if it is one block`() {
        mapping =
            AddonReply.Json(
                """[{"myanimelist":1,"thetvdb-season":1,"media":"TV"},{"myanimelist":null,"thetvdb-season":0,"media":"OVA"},
                {"myanimelist":31,"thetvdb-season":3,"media":"TV"},{"myanimelist":32,"thetvdb-season":3,"media":"TV"}]""",
            )
        test { store ->
            assertEquals(parts, store.ask("tt9000001"))
            assertTrue("/skip-times/1/5" in asked.last())
            assertEquals(emptyList(), store.ask("tt9000001", season = 3))
            // The list of the show was already there, and nothing was guessed.
            assertEquals(2, asked.size)
        }
    }

    @Test
    fun `a show that is no anime is not looked up at AniSkip`() {
        mapping = AddonReply.Json("[]")
        test { store ->
            assertEquals(emptyList(), store.ask("tt9000001"))
            assertEquals(emptyList(), start().ask("tt9000001"))
            assertEquals(1, asked.size)
        }
    }

    @Test
    fun `nothing is known for a day only`() {
        times = AddonReply.Status(404)
        test { store ->
            assertEquals(emptyList(), store.ask("mal:44"))
            assertEquals(emptyList(), start().ask("mal:44"))
            assertEquals(1, asked.size)
            now += 2.days.inWholeMilliseconds
            assertEquals(emptyList(), start().ask("mal:44"))
            assertEquals(2, asked.size)
        }
    }

    @Test
    fun `answers that make no sense and IDs nobody knows lead to nothing`() {
        mapping = AddonReply.Status(400)
        times = AddonReply.Json("""{"results":"none"}""")
        test { store ->
            assertEquals(emptyList(), store.ask("kitsu:99999999", videoId = "kitsu:99999999:5"))
            assertEquals(emptyList(), store.ask("mal:44"))
            assertEquals(emptyList(), store.ask("mal:44", season = 2))
            assertEquals(emptyList(), store.ask("salt"))
            assertEquals(2, asked.size)
        }
    }

    @Test
    fun `whether it is an anime is no question for the services`() =
        test { store ->
            assertTrue(store.isAnime(ProfileId(1), "series", "kitsu:12", TitleId(1)))
            assertFalse(store.isAnime(ProfileId(1), "series", "tt9000001", TitleId(1)))
            assertEquals(emptyList(), asked)
        }
}
