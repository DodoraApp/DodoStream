package app.dodora.dodostream.core.data.testing

import app.dodora.dodostream.core.data.network.createDodoHttpClient
import app.dodora.dodostream.core.model.CatalogResponse
import app.dodora.dodostream.core.model.DodoJson
import app.dodora.dodostream.core.model.Manifest
import app.dodora.dodostream.core.model.MetaResponse
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.SerializationException
import java.net.ConnectException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Every add-on of the cast behaves as `docs/test-setup.md` says. */
@OptIn(ExperimentalCoroutinesApi::class)
class ScriptedAddonsTest {
    private val movie = LineUps.movieId(1)

    private fun TestScope.clientOf(addons: ScriptedAddons): HttpClient =
        createDodoHttpClient(addons.engine(StandardTestDispatcher(testScheduler)))

    private suspend fun HttpClient.text(url: String) = get(url).bodyAsText()

    private suspend fun HttpClient.catalog(url: String) = DodoJson.decodeFromString(CatalogResponse.serializer(), text(url)).metas

    private suspend fun HttpClient.meta(url: String) = DodoJson.decodeFromString(MetaResponse.serializer(), text(url)).meta

    @Test
    fun `the line-ups have the cast of the test setup in a fixed order`() {
        assertEquals(listOf("main", "overlap", "streams"), LineUps.normal().addons.map { it.name })
        assertEquals(
            listOf("main", "overlap", "streams", "slow", "flaky", "down", "broken"),
            LineUps.rough().addons.map { it.name },
        )
    }

    @Test
    fun `every add-on that answers sends the manifest the test installs`() =
        runTest {
            val addons = LineUps.normal()
            val client = clientOf(addons)
            for (addon in addons.addons) {
                assertEquals(addon.manifest, DodoJson.decodeFromString(Manifest.serializer(), client.text(addon.manifestUrl)))
            }
        }

    @Test
    fun `main has two pages of movies, search, episodes, streams and subtitles`() =
        runTest {
            val client = clientOf(LineUps.normal())
            assertEquals(LineUps.PAGE, client.catalog("https://main.test/catalog/movie/top.json").size)
            assertEquals(LineUps.MOVIES - LineUps.PAGE, client.catalog("https://main.test/catalog/movie/top/skip=100.json").size)
            assertEquals(listOf("Series 2"), client.catalog("https://main.test/catalog/series/top/search=series%202.json").map { it.name })
            assertEquals(7, client.meta("https://main.test/meta/series/${LineUps.seriesId(1)}.json").videos?.size)
            assertTrue("1080p" in client.text("https://main.test/stream/movie/$movie.json"))
            assertTrue("ger" in client.text("https://main.test/subtitles/movie/$movie.json"))
            assertEquals(404, client.get("https://main.test/meta/movie/tt1.json").status.value)
        }

    @Test
    fun `overlap has the same titles with other names, other artwork and gaps`() =
        runTest {
            val client = clientOf(LineUps.normal())
            val main = client.catalog("https://main.test/catalog/movie/top.json")
            val overlap = client.catalog("https://overlap.test/catalog/movie/top.json")
            assertEquals(main.map { it.id }, overlap.map { it.id })
            assertTrue(main.zip(overlap).none { (a, b) -> a.name == b.name || a.poster == b.poster })
            assertTrue(overlap.all { it.description == null } && overlap.any { it.poster == null } && overlap.any { it.poster != null })
        }

    @Test
    fun `line-ups send provider IDs and episode ratings as strings and numbers`() =
        runTest {
            val client = clientOf(LineUps.normal())
            val mainMovie = client.meta("https://main.test/meta/movie/$movie.json")
            val overlapMovie = client.meta("https://overlap.test/meta/movie/$movie.json")
            assertTrue("\"tmdb\":64001" in client.text("https://main.test/meta/movie/$movie.json"))
            assertTrue("\"tmdb\":\"64001\"" in client.text("https://overlap.test/meta/movie/$movie.json"))
            assertEquals(mapOf("imdb" to movie, "tmdb" to "64001"), mainMovie.ids)
            assertEquals(mapOf("imdb" to movie, "tmdb" to "64001"), overlapMovie.ids)

            val series = LineUps.seriesId(1)
            val mainEpisode = client.meta("https://main.test/meta/series/$series.json").videos.orEmpty().first()
            val overlapEpisode = client.meta("https://overlap.test/meta/series/$series.json").videos.orEmpty().first()
            assertTrue("\"rating\":8.4" in client.text("https://main.test/meta/series/$series.json"))
            assertTrue("\"rating\":\"7.9\"" in client.text("https://overlap.test/meta/series/$series.json"))
            assertEquals(8.4, mainEpisode.rating)
            assertEquals(7.9, overlapEpisode.rating)
            assertEquals("91001", mainEpisode.ids?.get("tvdb"))
            assertEquals("91001", overlapEpisode.ids?.get("tvdb"))
        }

    @Test
    fun `streams carries the hints for the next episode and the player`() =
        runTest {
            val body = clientOf(LineUps.normal()).text("https://streams.test/stream/movie/$movie.json")
            assertTrue("bingeGroup" in body && "proxyHeaders" in body)
        }

    @Test
    fun `slow answers correctly after eight seconds of the test clock`() =
        runTest {
            assertEquals("Movie 1", clientOf(LineUps.rough()).meta("https://slow.test/meta/movie/$movie.json").name)
            assertEquals(8_000, currentTime)
        }

    @Test
    fun `flaky goes through its sequence for every address on its own`() =
        runTest {
            val client = clientOf(LineUps.rough())
            repeat(2) { page ->
                val answers = List(3) { client.get("https://flaky.test/catalog/movie/top/skip=$page.json") }
                assertEquals(listOf(500, 429, 200), answers.map { it.status.value })
                assertEquals("3", answers[1].headers[HttpHeaders.RetryAfter])
            }
        }

    @Test
    fun `down refuses the connection or never answers`() =
        runTest {
            val client = clientOf(LineUps.rough())
            assertFailsWith<ConnectException> { client.get("https://down.test/catalog/movie/top.json") }
            assertNull(withTimeoutOrNull(3_600_000) { client.get("https://down.test/stream/movie/$movie.json") })
        }

    @Test
    fun `broken sends invalid JSON and entries of the wrong type`() =
        runTest {
            val client = clientOf(LineUps.rough())
            assertFailsWith<SerializationException> { client.catalog("https://broken.test/catalog/movie/top.json") }
            assertFailsWith<SerializationException> {
                DodoJson.parseToJsonElement(
                    client.text("https://broken.test/meta/movie/$movie.json"),
                )
            }
        }

    @Test
    fun `requests are recorded, and how many were open at once`() =
        runTest {
            val addons = LineUps.normal()
            val client = clientOf(addons)
            val urls =
                listOf("https://main.test/a.json", "https://main.test/b.json", "https://overlap.test/a.json", "https://unknown.test/")
            urls.map { async { client.get(it) } }.awaitAll()
            client.get(urls[0])
            assertEquals(urls.sorted() + urls[0], addons.requests.take(4).sorted() + addons.requests.drop(4))
            assertEquals(3, addons.mostAtOnce)
            assertEquals(2, addons.mostAtOnce(addons.addons.first()))
        }
}
