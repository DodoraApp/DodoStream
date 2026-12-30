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
}
