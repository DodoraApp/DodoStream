package app.dodora.dodostream.core.data.stremio

import app.dodora.dodostream.core.data.cache.AddonQuery
import app.dodora.dodostream.core.data.cache.CachePolicy
import app.dodora.dodostream.core.data.request.RequestKind
import app.dodora.dodostream.core.model.DodoJson
import app.dodora.dodostream.core.model.MetaDetail
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class StremioQueriesTest {
    private val url = "https://one.test/manifest.json"
    private val catalog = StremioQueries.catalog(url, "movie", "top")
    private val meta = StremioQueries.meta(url, "series", "tt1")
    private val streams = StremioQueries.streams(url, "series", "tt1:1:2")

    private fun <T : Any> AddonQuery<T>.parse(body: String): T? = read(DodoJson.parseToJsonElement(body).jsonObject)

    private fun fixture(name: String) = checkNotNull(javaClass.classLoader.getResource("stremio/$name")).readText()

    @Test
    fun `addresses follow the protocol`() {
        assertEquals("https://one.test/catalog/movie/top.json", catalog.request.url)
        assertEquals("https://one.test/stream/series/tt1:1:2.json", streams.request.url)
        val search = StremioQueries.catalog(url, "movie", "a/b", mapOf("search" to "A B&C ü", "skip" to "100")).request
        assertEquals("https://one.test/catalog/movie/a%2Fb/search=A%20B%26C%20%C3%BC&skip=100.json", search.url)
        assertEquals(RequestKind.Search, search.kind)
    }

    @Test
    fun `recorded answers are read completely`() {
        assertEquals(100, catalog.parse(fixture("catalog-movies-page0.json"))?.size)
        assertEquals(12, catalog.parse(fixture("catalog-movies-page1.json"))?.size)
        val detail = checkNotNull(meta.parse(fixture("meta-meridian.json")))
        assertEquals(
            listOf("The Meridian Archive", "8.4", "PG-13"),
            listOf(detail.name, detail.imdbRating, detail.appExtras?.certification),
        )
        val stream = checkNotNull(streams.parse(fixture("streams-meridian.json"))).also { assertEquals(4, it.size) }.first()
        assertEquals("sample.mp4", stream.behaviorHints?.filename)
    }

    @Test
    fun `an unusable entry or field does not take the others with it`() {
        val previews =
            catalog.parse(
                """{"metas":[{"id":"a","name":"A","genres":"Drama"},{"name":"no id"},7,null,{"id":["x"]},{"id":"b","type":"series"}]}""",
            )
        assertEquals(listOf("a" to "movie", "b" to "series"), previews?.map { it.id to it.type })
        assertEquals("A", previews?.first()?.name)

        val detail =
            meta.parse(
                """{"meta":{"name":"S","cast":{"a":1},"videos":[{"id":"tt1:1:1","season":"one","episode":1},{"title":"no id"},{"id":"tt1:1:2"}]}}""",
            )
        assertEquals(listOf("tt1", "series", "S"), listOf(detail?.id, detail?.type, detail?.name))
        assertEquals(listOf("tt1:1:1" to 1, "tt1:1:2" to null), detail?.videos?.map { it.id to it.episode })

        assertEquals(
            listOf("b", "a"),
            streams
                .parse(
                    """{"streams":[{"name":"b","url":"u"},{"name":"nothing to play"},{"name":"a","infoHash":"h"}]}""",
                )?.map { it.name },
        )
    }

    @Test
    fun `an answer without its content is unreadable, but unknown metadata is nothing found`() {
        assertFailsWith<SerializationException> { catalog.parse("""{"error":"x"}""") }
        assertFailsWith<SerializationException> { streams.parse("""{"streams":"none"}""") }
        assertFailsWith<SerializationException> { meta.parse("""{"meta":[]}""") }
        for (body in listOf("{}", """{"meta":null}""", """{"meta":{}}""")) assertNull(meta.parse(body))
        assertEquals(emptyList(), catalog.parse("""{"metas":[]}"""))
    }

    @Test
    fun `metadata with another ID of the same database is about another title`() {
        val _ = assertFailsWith<SerializationException> { meta.parse("""{"meta":{"id":"tt2","name":"Other"}}""") }
        for (id in listOf("tt1", "tmdb:5", "own.1")) assertEquals("Same", meta.parse("""{"meta":{"id":"$id","name":"Same"}}""")?.name)
    }

    @Test
    fun `metadata is kept as long as it is likely to stay the same`() {
        fun policy(
            type: String,
            status: String? = null,
            years: String? = null,
        ) = meta.policy(MetaDetail(id = "x", type = type, status = status, releaseInfo = years))
        assertEquals(CachePolicy.Finished, policy("movie"))
        assertEquals(CachePolicy.Finished, policy("series", status = "Ended"))
        assertEquals(CachePolicy.Finished, policy("series", years = "2008–2013"))
        assertEquals(CachePolicy.RunningSeries, policy("series", status = "Continuing"))
        assertEquals(CachePolicy.RunningSeries, policy("series", years = "2008-"))
        assertEquals(CachePolicy.RunningSeries, policy("series"))
        assertEquals(CachePolicy.Programme, policy("tv"))
        assertEquals(CachePolicy.Programme, policy("shop.tv"))
        assertEquals(CachePolicy.Finished, policy("shop.movie"))
        assertEquals(CachePolicy.Finished, policy("shop.film"))
    }
}
