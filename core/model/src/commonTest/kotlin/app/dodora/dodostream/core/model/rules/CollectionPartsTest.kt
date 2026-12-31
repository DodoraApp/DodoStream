package app.dodora.dodostream.core.model.rules

import app.dodora.dodostream.core.model.CollectionBlock
import app.dodora.dodostream.core.model.CollectionSource
import app.dodora.dodostream.core.model.ManifestCatalog
import app.dodora.dodostream.core.model.ManifestExtra
import app.dodora.dodostream.core.model.MetaPreview
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CollectionPartsTest {
    private val films = ManifestCatalog(type = "movie", id = "films", name = "Films")
    private val series = ManifestCatalog(type = "series", id = "shows", name = "Shows")
    private val one = CollectionAddon("example.one", "https://one.test/manifest.json", listOf(films, series))
    private val two = CollectionAddon("example.two", "https://two.test/manifest.json", listOf(films, series))

    @Test
    fun `source cases follow the contract table`() {
        data class Case(
            val name: String,
            val block: CollectionBlock,
            val answered: CollectionAddon = one,
            val active: List<CollectionAddon> = listOf(one, two),
            val expected: List<Pair<String, Boolean>>,
        )

        val genreOnly =
            films.copy(extra = listOf(ManifestExtra(name = "genre", isRequired = true)))
        val hiddenFromHome = one.copy(catalogs = listOf(genreOnly))
        val cases =
            listOf(
                Case(
                    "no addonId uses the add-on that answered",
                    CollectionBlock(sources = listOf(source())),
                    answered = two,
                    expected = listOf(two.manifestUrl to true),
                ),
                Case(
                    "a manifest ID selects that add-on",
                    CollectionBlock(sources = listOf(source(addonId = two.manifestId))),
                    expected = listOf(two.manifestUrl to true),
                ),
                Case(
                    "an address selects that add-on",
                    CollectionBlock(sources = listOf(source(addonId = two.manifestUrl))),
                    expected = listOf(two.manifestUrl to true),
                ),
                Case(
                    "a missing add-on leaves the part out",
                    CollectionBlock(sources = listOf(source(addonId = "example.missing"))),
                    expected = emptyList(),
                ),
                Case(
                    "a switched-off add-on leaves the part out",
                    CollectionBlock(sources = listOf(source(addonId = two.manifestId))),
                    active = listOf(one),
                    expected = emptyList(),
                ),
                Case(
                    "a catalog hidden from Home is allowed",
                    CollectionBlock(sources = listOf(source())),
                    answered = hiddenFromHome,
                    active = listOf(hiddenFromHome),
                    expected = listOf(hiddenFromHome.manifestUrl to true),
                ),
                Case(
                    "a catalog absent from the manifest stays askable",
                    CollectionBlock(sources = listOf(source(catalogId = "undeclared"))),
                    expected = listOf(one.manifestUrl to false),
                ),
                Case(
                    "another required extra leaves the part out",
                    CollectionBlock(sources = listOf(source())),
                    answered = one.copy(catalogs = listOf(films.copy(extra = listOf(ManifestExtra("search", isRequired = true))))),
                    active = listOf(one),
                    expected = emptyList(),
                ),
                Case(
                    "the same source twice is kept once",
                    CollectionBlock(sources = listOf(source(), source(addonId = one.manifestId))),
                    expected = listOf(one.manifestUrl to true),
                ),
            )

        for (case in cases) {
            val resolved = collectionParts(case.block, case.answered, case.active, "Invented saga").parts
            assertEquals(
                case.expected,
                resolved.filterIsInstance<CollectionPart.Source>().map { it.source.manifestUrl to (it.source.catalog != null) },
                case.name,
            )
        }
    }

    @Test
    fun `address comparison ignores scheme and a trailing manifest path`() {
        val block =
            CollectionBlock(
                sources =
                    listOf(
                        source(addonId = "http://one.test/manifest.json"),
                        source(addonId = "https://one.test"),
                        source(addonId = "one.test/manifest.json"),
                    ),
            )
        val parts = collectionParts(block, two, listOf(one, two), "Invented saga").parts
        assertEquals(1, parts.size)
        assertEquals(one.manifestUrl, parts.filterIsInstance<CollectionPart.Source>().single().source.manifestUrl)
    }

    @Test
    fun `two copies of one manifest ID pick the first in the user order`() {
        val firstCopy = one.copy(manifestUrl = "https://first.test/manifest.json")
        val secondCopy = one.copy(manifestUrl = "https://second.test/manifest.json")
        val block = CollectionBlock(sources = listOf(source(addonId = one.manifestId)))
        val parts = collectionParts(block, two, listOf(firstCopy, secondCopy), "Invented saga").parts
        assertEquals(firstCopy.manifestUrl, parts.filterIsInstance<CollectionPart.Source>().single().source.manifestUrl)
    }

    @Test
    fun `nested collections form the row above and other items form the first part`() {
        val nested = MetaPreview(id = "nested", type = "collection", name = "Nested")
        val nestedWithBlock = MetaPreview(id = "nested-block", type = "movie", name = "Nested block", collection = CollectionBlock())
        val film = MetaPreview(id = "film", type = "movie", name = "Film")
        val block = CollectionBlock(items = listOf(nested, film, nestedWithBlock), sources = listOf(source()))
        val resolved = collectionParts(block, one, listOf(one), "Invented saga", "collection")
        assertEquals(listOf(nested, nestedWithBlock), resolved.nestedCollections)
        val items = resolved.parts.first()
        assertEquals(CollectionPart.Items("Invented saga", listOf(film)), items)
        assertTrue(resolved.parts[1] is CollectionPart.Source)
    }

    @Test
    fun `an empty block has no item part`() {
        assertEquals(CollectionParts(), collectionParts(CollectionBlock(), one, listOf(one), "Empty saga"))
    }

    @Test
    fun `part names use the given name or catalog and genre and equal names gain a kind`() {
        val named = CollectionBlock(sources = listOf(source(name = "Given name", genre = "Drama")))
        val namedPart = collectionParts(named, one, listOf(one), "Saga").parts.single() as CollectionPart.Source
        assertEquals("Given name", namedPart.name)
        assertNull(namedPart.kind)

        val fallback = CollectionBlock(sources = listOf(source(genre = "Drama")))
        val fallbackPart = collectionParts(fallback, one, listOf(one), "Saga").parts.single() as CollectionPart.Source
        assertEquals("Films · Drama", fallbackPart.name)

        val sharedFilms = films.copy(name = "Shared")
        val sharedShows = series.copy(name = "Shared")
        val addons = one.copy(catalogs = listOf(sharedFilms, sharedShows))
        val equal =
            CollectionBlock(
                sources =
                    listOf(
                        source(),
                        source(type = "series", catalogId = "shows"),
                    ),
            )
        val equalParts = collectionParts(equal, addons, listOf(addons), "Saga").parts
        assertEquals(listOf("movie", "series"), equalParts.map { it.kind })
        assertEquals(listOf("Shared", "Shared"), equalParts.map { it.name })
    }

    @Test
    fun `an unknown catalog still has its source identity`() {
        val block = CollectionBlock(sources = listOf(source(catalogId = "undeclared", genre = "Drama")))
        val part = collectionParts(block, one, listOf(one), "Saga").parts.single() as CollectionPart.Source
        assertNull(part.source.catalog)
        assertEquals("undeclared · Drama", part.name)
    }
}

private fun source(
    type: String = "movie",
    catalogId: String = "films",
    genre: String? = null,
    addonId: String? = null,
    name: String? = null,
) = CollectionSource(type, catalogId, genre, addonId, name)
