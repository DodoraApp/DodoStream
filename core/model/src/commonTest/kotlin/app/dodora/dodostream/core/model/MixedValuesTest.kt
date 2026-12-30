package app.dodora.dodostream.core.model

import kotlinx.serialization.Serializable
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@Serializable
private data class ScalarValue(
    @Serializable(with = TextOrNumberSerializer::class) val value: String? = null,
)

class MixedValuesTest {
    @Test
    fun `text or number scalars accept only strings and numbers`() {
        data class Case(
            val body: String,
            val expected: String?,
        )

        val cases =
            listOf(
                Case("""{"value":"tt900001"}""", "tt900001"),
                Case("""{"value":64123}""", "64123"),
                Case("""{"value":8.40}""", "8.40"),
                Case("""{"value":true}""", null),
                Case("""{"value":[]}""", null),
                Case("""{"value":{}}""", null),
                Case("""{"value":null}""", null),
                Case("{}", null),
            )
        for (case in cases) {
            assertEquals(case.expected, DodoJson.decodeFromString(ScalarValue.serializer(), case.body).value, case.body)
        }
    }

    @Test
    fun `provider IDs accept strings numbers and unknown providers`() {
        data class Case(
            val body: String,
            val expected: Map<String, String>?,
        )

        val cases =
            listOf(
                Case("""{"ids":{"imdb":"tt900001","tmdb":"64123"}}""", mapOf("imdb" to "tt900001", "tmdb" to "64123")),
                Case("""{"ids":{"tmdb":64123,"tvdb":90001}}""", mapOf("tmdb" to "64123", "tvdb" to "90001")),
                Case(
                    """{"ids":{"imdb":"tt900001","tmdb":64123,"futureProvider":"abc-1"}}""",
                    mapOf("imdb" to "tt900001", "tmdb" to "64123", "futureProvider" to "abc-1"),
                ),
                Case("""{"ids":{}}""", emptyMap()),
                Case(
                    """{"ids":{"imdb":"tt900001","badBoolean":true,"badArray":[],"badObject":{},"badNull":null,"tmdb":64123}}""",
                    mapOf("imdb" to "tt900001", "tmdb" to "64123"),
                ),
                Case("""{"ids":["tt900001"]}""", null),
                Case("""{"ids":"tt900001"}""", null),
                Case("""{"ids":true}""", null),
                Case("""{"ids":null}""", null),
                Case("{}", null),
            )
        for (case in cases) {
            val preview = DodoJson.decodeFromString(MetaPreview.serializer(), case.body)
            assertEquals(case.expected, preview.ids, case.body)
        }
    }

    @Test
    fun `every title and episode reads provider IDs`() {
        val detail = DodoJson.decodeFromString(MetaDetail.serializer(), """{"ids":{"tmdb":64123}}""")
        val video =
            DodoJson.decodeFromString(
                MetaVideo.serializer(),
                """{"ids":{"imdb":"tt900001","tvdb":90001}}""",
            )
        assertEquals(mapOf("tmdb" to "64123"), detail.ids)
        assertEquals(detail.ids, detail.toPreview().ids)
        assertEquals(mapOf("imdb" to "tt900001", "tvdb" to "90001"), video.ids)
    }

    @Test
    fun `episode ratings accept numbers and numeric text only`() {
        data class Case(
            val body: String,
            val expected: Double?,
        )

        val cases =
            listOf(
                Case("""{"rating":8.4}""", 8.4),
                Case("""{"rating":8}""", 8.0),
                Case("""{"rating":"8.4"}""", 8.4),
                Case("""{"rating":"good"}""", null),
                Case("""{"rating":true}""", null),
                Case("""{"rating":[]}""", null),
                Case("""{"rating":{}}""", null),
                Case("""{"rating":null}""", null),
                Case("{}", null),
            )
        for (case in cases) {
            assertEquals(case.expected, DodoJson.decodeFromString(MetaVideo.serializer(), case.body).rating, case.body)
        }
    }

    @Test
    fun `empty parent objects keep all mixed values absent`() {
        val preview = DodoJson.decodeFromString(CatalogResponse.serializer(), """{"metas":[{}]}""").metas.single()
        val detail = DodoJson.decodeFromString(MetaResponse.serializer(), """{"meta":{"videos":[{}]}}""").meta
        val video = detail.videos.orEmpty().single()
        assertNull(preview.ids)
        assertNull(detail.ids)
        assertNull(video.ids)
        assertNull(video.rating)
    }
}
