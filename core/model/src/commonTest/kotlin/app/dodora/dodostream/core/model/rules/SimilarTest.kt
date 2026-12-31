package app.dodora.dodostream.core.model.rules

import app.dodora.dodostream.core.model.DodoJson
import app.dodora.dodostream.core.model.Manifest
import app.dodora.dodostream.core.model.ManifestCatalog
import app.dodora.dodostream.core.model.ManifestExtra
import app.dodora.dodostream.core.model.MetaDetail
import app.dodora.dodostream.core.model.library.TitleKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SimilarTest {
    private val ids = listOf("dodo:lamp", "tt0100", "tmdb:123")

    private fun catalog(
        type: String = "movie",
        idPrefixes: List<String>? = null,
        vararg extra: ManifestExtra = arrayOf(ManifestExtra("similar", isRequired = true)),
    ) = ManifestCatalog(type = type, id = "like", extra = extra.toList(), idPrefixes = idPrefixes)

    private data class Case(
        val description: String,
        val catalog: ManifestCatalog,
        /** Null where the catalog is not asked. */
        val sent: String?,
    )

    @Test
    fun `a catalog is asked with the first ID that fits its prefixes, in their order`() {
        val required = ManifestExtra("similar", isRequired = true)
        val cases =
            listOf(
                Case("without prefixes the own ID", catalog(), "dodo:lamp"),
                Case("empty prefixes are none", catalog(idPrefixes = emptyList()), "dodo:lamp"),
                Case("the order of the prefixes wins", catalog(idPrefixes = listOf("tmdb:", "tt")), "tmdb:123"),
                Case("a prefix nothing fits is passed over", catalog(idPrefixes = listOf("kitsu:", "tt")), "tt0100"),
                Case("none fits", catalog(idPrefixes = listOf("kitsu:")), null),
                Case("another type", catalog(type = "series"), null),
                Case(
                    "a second required extra",
                    catalog(extra = arrayOf(required, ManifestExtra("genre", isRequired = true))),
                    null,
                ),
                Case("optional extras are fine", catalog(extra = arrayOf(required, ManifestExtra("skip"))), "dodo:lamp"),
                Case("an optional similar", catalog(extra = arrayOf(ManifestExtra("similar"))), null),
                Case("no extra", catalog(extra = emptyArray()), null),
                Case("the name in any case", catalog(extra = arrayOf(ManifestExtra("Similar", isRequired = true))), "dodo:lamp"),
                Case("no catalog ID", catalog().copy(id = " "), null),
            )

        cases.forEach { case ->
            val found = similarRequests("movie", ids, listOf("https://a.test/manifest.json" to Manifest(catalogs = listOf(case.catalog))))
            assertEquals(case.sent, found.singleOrNull()?.titleId, case.description)
        }
    }

    @Test
    fun `catalogs keep the order of the add-ons and of each manifest`() {
        val first = Manifest(catalogs = listOf(catalog().copy(id = "a"), catalog().copy(id = "b")))
        val second = Manifest(catalogs = listOf(catalog().copy(id = "c")))
        val found = similarRequests("movie", ids, listOf("one" to first, "two" to second))
        assertEquals(listOf("one" to "a", "one" to "b", "two" to "c"), found.map { it.manifestUrl to it.catalogId })
    }

    @Test
    fun `a title goes by its own ID and by those its details name`() {
        val details =
            listOf(
                MetaDetail(id = "dodo:lamp", type = "movie", imdbId = "tt0100"),
                MetaDetail(id = "dodo:lamp", type = "movie", ids = mapOf("tmdb" to "123", "imdb" to "tt0100", "other" to "9")),
            )
        assertEquals(ids, titleIds(TitleKind.Movie, "dodo:lamp", details))
        assertEquals(listOf("dodo:lamp"), titleIds(TitleKind.Movie, "dodo:lamp", emptyList()))
    }

    @Test
    fun `prefixes of the wrong type never take the catalog with them`() {
        fun prefixes(json: String) =
            DodoJson.decodeFromString(ManifestCatalog.serializer(), """{"type":"movie","id":"like","idPrefixes":$json}""").idPrefixes

        assertEquals(listOf("tt"), prefixes("""["tt",5,null,""]"""))
        assertNull(prefixes("\"tt\""))
        assertNull(prefixes("{}"))
        assertNull(prefixes("[]"))
    }
}
