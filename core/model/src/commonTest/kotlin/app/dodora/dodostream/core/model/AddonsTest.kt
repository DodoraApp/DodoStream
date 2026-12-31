package app.dodora.dodostream.core.model

import kotlin.test.Test
import kotlin.test.assertEquals

class AddonsTest {
    private data class Case(
        val description: String,
        val catalog: ManifestCatalog,
        val eligible: Boolean,
    )

    @Test
    fun `home catalogs allow only a required genre for collections`() {
        val cases =
            listOf(
                Case("no extras", ManifestCatalog(type = "movie", id = "top"), true),
                Case(
                    "optional extras",
                    ManifestCatalog(type = "movie", id = "top", extra = listOf(ManifestExtra("genre"))),
                    true,
                ),
                Case(
                    "collection with a required genre",
                    ManifestCatalog(
                        type = "collection",
                        id = "rows",
                        extra = listOf(ManifestExtra("genre", isRequired = true)),
                    ),
                    true,
                ),
                Case(
                    "collection type ignores case",
                    ManifestCatalog(
                        type = "Collection",
                        id = "rows",
                        extra = listOf(ManifestExtra("genre", isRequired = true)),
                    ),
                    true,
                ),
                Case(
                    "optional extras beside a required genre",
                    ManifestCatalog(
                        type = "collection",
                        id = "rows",
                        extra =
                            listOf(
                                ManifestExtra("genre", isRequired = true),
                                ManifestExtra("search"),
                                ManifestExtra("skip"),
                            ),
                    ),
                    true,
                ),
                Case(
                    "collection with another required extra",
                    ManifestCatalog(
                        type = "collection",
                        id = "rows",
                        extra =
                            listOf(
                                ManifestExtra("genre", isRequired = true),
                                ManifestExtra("search", isRequired = true),
                            ),
                    ),
                    false,
                ),
                Case(
                    "another type with a required genre",
                    ManifestCatalog(
                        type = "movie",
                        id = "top",
                        extra = listOf(ManifestExtra("genre", isRequired = true)),
                    ),
                    false,
                ),
                Case(
                    "blank type",
                    ManifestCatalog(
                        type = " ",
                        id = "rows",
                        extra = listOf(ManifestExtra("genre", isRequired = true)),
                    ),
                    false,
                ),
                Case(
                    "blank ID",
                    ManifestCatalog(
                        type = "collection",
                        id = " ",
                        extra = listOf(ManifestExtra("genre", isRequired = true)),
                    ),
                    false,
                ),
            )

        cases.forEach { case ->
            val found = Manifest(catalogs = listOf(case.catalog)).eligibleCatalogs()
            assertEquals(case.eligible, found.isNotEmpty(), case.description)
        }
    }

    @Test
    fun `a catalog of similar titles is neither browsed nor searched`() {
        val similar = ManifestExtra("similar", isRequired = true)
        val manifest =
            Manifest(
                catalogs =
                    listOf(
                        ManifestCatalog(type = "movie", id = "like", extra = listOf(similar)),
                        ManifestCatalog(type = "movie", id = "found", extra = listOf(similar, ManifestExtra("search"))),
                        ManifestCatalog(type = "collection", id = "sets", extra = listOf(similar)),
                    ),
            )

        assertEquals(emptyList(), manifest.eligibleCatalogs())
        assertEquals(emptyList(), manifest.searchableCatalogs())
    }

    @Test
    fun `people are not searched among the titles`() {
        fun catalog(type: String) = ManifestCatalog(type, "find", extra = listOf(ManifestExtra("search")))
        val manifest = Manifest(catalogs = listOf(catalog("movie"), catalog("person"), catalog("Person")))
        assertEquals(listOf("movie"), manifest.searchableCatalogs().map { it.type })
    }

    @Test
    fun `a dotted type offers what its last part says`() {
        fun offers(type: String) = Manifest(catalogs = listOf(ManifestCatalog(type, "all"))).offers()
        assertEquals(listOf(AddonOffer.Series), offers("shop.series"))
        assertEquals(listOf(AddonOffer.Movies), offers("shop.Movie"))
        assertEquals(listOf(AddonOffer.LiveTv), offers("shop.tv"))
    }
}
