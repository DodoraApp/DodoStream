package app.dodora.dodostream.core.data.subtitles

import app.dodora.dodostream.core.data.addons.AddonStore
import app.dodora.dodostream.core.data.addons.FoundAddon
import app.dodora.dodostream.core.data.cache.Cached
import app.dodora.dodostream.core.data.cache.ResponseCache
import app.dodora.dodostream.core.data.db.UserStore
import app.dodora.dodostream.core.data.library.LibraryTest
import app.dodora.dodostream.core.data.network.createDodoHttpClient
import app.dodora.dodostream.core.data.request.RequestLayer
import app.dodora.dodostream.core.data.streams.VideoRequest
import app.dodora.dodostream.core.data.stremio.StremioClient
import app.dodora.dodostream.core.data.testing.AddonCall
import app.dodora.dodostream.core.data.testing.AddonReply
import app.dodora.dodostream.core.data.testing.LineUps
import app.dodora.dodostream.core.data.testing.ScriptedAddon
import app.dodora.dodostream.core.data.testing.ScriptedAddons
import app.dodora.dodostream.core.model.DodoJson
import app.dodora.dodostream.core.model.Manifest
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.tracks.SubtitleOption
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.takeWhile
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class SubtitleStoreTest : LibraryTest() {
    private val texts = addon("texts", delayMillis = 50) { answer("eng", "ger") }
    private val late = addon("late", delayMillis = 8_000) { answer("fra") }
    private val broken = addon("refusing", delayMillis = 50) { call -> if (call.count == 1) AddonReply.Status(403) else answer("spa") }
    private val scripted = ScriptedAddons(listOf(texts, late, broken, LineUps.streams()))
    private val video = VideoRequest(ProfileId(1), "movie", LineUps.movieId(1))
    private val request = SubtitleRequest(video, videoHash = "8e24", videoSize = 5_000, filename = "A film & more.mkv")

    private fun addon(
        name: String,
        delayMillis: Long,
        reply: (AddonCall) -> AddonReply,
    ) = ScriptedAddon(
        name,
        DodoJson
            .parseToJsonElement(
                """{"id":"test.$name","version":"1.0.0","name":"$name","types":["movie"],"resources":["subtitles"],"idPrefixes":["tt"],"catalogs":[]}""",
            ).jsonObject,
        delayMillis,
        reply = reply,
    )

    private fun answer(vararg languages: String) =
        AddonReply.Json(
            languages.joinToString(",", """{"cacheMaxAge":60,"subtitles":[""", "]}") {
                """{"id":"$it","lang":"$it","url":"https://texts.test/$it.srt"}"""
            },
        )

    private fun test(
        vararg names: String,
        block: suspend (SubtitleStore) -> Unit,
    ) = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val db = UserStore(watchedDrivers, dispatcher)
        db.addProfile()
        val requests = RequestLayer(createDodoHttpClient(scripted.engine(dispatcher)), flowOf(true), { now }, dispatcher)
        val cache = ResponseCache(watchedDrivers, requests, flowOf(true), { now }, dispatcher)
        val addons = AddonStore(db, StremioClient(requests), requests) { now }
        names.forEach { name ->
            val addon = scripted.addons.first { it.name == name }
            val _ =
                addons.install(
                    ProfileId(1),
                    FoundAddon(addon.manifestUrl, addon.manifest, DodoJson.encodeToString(Manifest.serializer(), addon.manifest)),
                )
        }
        block(SubtitleStore(addons, cache))
        cache.close()
        db.close()
    }

    private suspend fun SubtitleStore.settled() = subtitles(request).first { list -> list.all { it.answer.settled } }

    private fun languages(place: AddonSubtitles) = assertIs<Cached.Found<List<SubtitleOption>>>(place.answer).value.map { it.language?.tag }

    @Test
    fun `every add-on with subtitles has its place and a slow one does not hold up the others`() =
        test("late", "streams", "texts") { store ->
            val seen = mutableListOf<List<AddonSubtitles>>()
            store.subtitles(request).onEach { seen += it }.first { list -> list.all { it.answer.settled } }
            assertTrue(seen.all { list -> list.map { it.name } == listOf("late", "texts") })
            assertTrue(seen.any { list -> list.map { it.answer.settled } == listOf(false, true) })
            assertEquals(listOf(listOf("fr"), listOf("en", "de")), seen.last().map(::languages))
        }

    @Test
    fun `the add-ons learn what is known about the file`() =
        test("texts") { store ->
            store.settled()
            val path = "https://texts.test/subtitles/movie/${video.videoId}"
            assertEquals(listOf("$path/videoHash=8e24&videoSize=5000&filename=A%20film%20%26%20more.mkv.json"), scripted.requests)
            store.subtitles(SubtitleRequest(video, videoHash = " ", videoSize = 0)).first { list -> list.all { it.answer.settled } }
            assertEquals("$path.json", scripted.requests.last())
        }

    @Test
    fun `nothing is asked before somebody wants it, and then once for a whole film`() =
        test("texts", "late") { store ->
            val flow = store.subtitles(request)
            assertEquals(0, scripted.requests.size)
            flow.first { list -> list.all { it.answer.settled } }
            assertEquals(2, scripted.requests.size)
            now += 3 * 60 * 60_000
            store.settled()
            assertEquals(2, scripted.requests.size)
        }

    @Test
    fun `a failure is visible by name and can be tried again`() =
        test("refusing", "texts") { store ->
            assertEquals("refusing", store.settled().single { it.answer is Cached.Failed }.name)
            var hasRetried = false
            val states =
                store
                    .subtitles(request)
                    .onEach { list ->
                        if (!hasRetried && list.first().answer is Cached.Failed) {
                            hasRetried = true
                            store.retry(video, list.first().addon)
                        }
                    }.takeWhile { list -> list.first().answer !is Cached.Found }
                    .toList()
            assertTrue(states.isNotEmpty())
            assertEquals(listOf("es"), languages(store.settled().first()))
            assertEquals(1, scripted.requests.count { "texts.test" in it })
        }

    @Test
    fun `without an add-on for it there is nothing to ask`() =
        test("streams") { store ->
            assertEquals(emptyList(), store.subtitles(request).first())
            assertEquals(emptyList(), scripted.requests)
        }
}
