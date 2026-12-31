package app.dodora.dodostream.shared

import app.dodora.dodostream.core.data.cache.Cached
import app.dodora.dodostream.core.data.catalog.Catalog
import app.dodora.dodostream.core.model.AddonId
import app.dodora.dodostream.core.model.MetaPreview
import app.dodora.dodostream.core.model.library.TitleKind
import app.dodora.dodostream.core.model.rules.HomeLayout
import app.dodora.dodostream.shared.feature.home.CatalogAnswer
import app.dodora.dodostream.shared.feature.home.HomeRow
import app.dodora.dodostream.shared.feature.home.HomeRowName
import app.dodora.dodostream.shared.feature.home.chooseHeroes
import app.dodora.dodostream.shared.feature.home.homeRows
import app.dodora.dodostream.shared.feature.home.repeatedCatalogs
import app.dodora.dodostream.shared.feature.home.rowId
import app.dodora.dodostream.shared.feature.home.rowNames
import app.dodora.dodostream.shared.feature.home.rowsToHide
import app.dodora.dodostream.shared.feature.home.visibleCatalogs
import app.dodora.dodostream.shared.title.ShownTitle
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Which rows Home has, what they are called, and which titles make it into the hero. */
class HomeRowsTest {
    private fun catalog(
        addon: Int,
        id: String,
        name: String = id,
        type: String = "movie",
    ) = Catalog(AddonId(addon.toLong()), "Add-on $addon", "https://$addon.test/manifest.json", type, id, name)

    private fun found(vararg ids: String): CatalogAnswer = Cached.Found(ids.map { MetaPreview(id = it, type = "movie", name = it) })

    private fun title(
        id: String,
        hasBackdrop: Boolean = true,
    ) = ShownTitle(type = "movie", id = id, name = id, backdropUrl = "x".takeIf { hasBackdrop })

    private fun row(vararg titles: ShownTitle) = HomeRow(titles.first().id, HomeRowName("row"), titles.toList())

    private fun List<ShownTitle>.ids() = map { it.id }

    @Test
    fun `rows without titles vanish, and rows still loading stay`() {
        val all = listOf(catalog(1, "a"), catalog(1, "b"), catalog(1, "c"), catalog(1, "d"))
        val answers = mapOf(all[0].key to found("1"), all[1].key to found(), all[2].key to Cached.NothingFound)
        assertEquals(listOf("a", "d"), visibleCatalogs(all, answers).map { it.id })
    }

    @Test
    fun `a catalog with the titles of an earlier one is left out, in any order, but not for another type`() {
        val all = listOf(catalog(1, "a"), catalog(2, "b"), catalog(2, "c", type = "series"))
        val answers = mapOf(all[0].key to found("1", "2"), all[1].key to found("2", "1"), all[2].key to found("1", "2"))
        assertEquals(listOf("a", "c"), visibleCatalogs(all, answers).map { it.id })
    }

    @Test
    fun `hiding a row hides its repetitions as well, so none comes up in its place`() {
        val all = listOf(catalog(1, "a"), catalog(2, "b"), catalog(3, "c"), catalog(3, "d"))
        val answers =
            listOf(found("1"), found("1"), found("1"), found("2"))
                .mapIndexed {
                    index,
                    answer,
                    ->
                    all[index].key to answer
                }.toMap()

        fun repeated(layout: HomeLayout) = repeatedCatalogs(all, layout) { (answers[it.key] as? Cached.Found)?.value }
        val hidden = rowsToHide(all[0].rowId, all, HomeLayout(), ::repeated)
        assertEquals(listOf("a", "b", "c"), hidden.map { row -> all.first { it.key == row.key }.id })
        val layout = hidden.fold(HomeLayout()) { layout, row -> layout.showing(row.key, false) }
        assertEquals(listOf("d"), visibleCatalogs(all, answers, layout).map { it.id })
        assertEquals(listOf(all[3].rowId), rowsToHide(all[3].rowId, all, HomeLayout(), ::repeated))
        // Somebody wanted to see both.
        assertEquals(listOf(all[0].rowId), rowsToHide(all[0].rowId, all, HomeLayout().showing(all[1].key, true), ::repeated))
    }

    @Test
    fun `hiding a row does not change what another one is called`() {
        val all = listOf(catalog(1, "top", "Popular"), catalog(1, "top", "Popular", type = "series"))
        val rows = homeRows(all, emptyMap(), HomeLayout().showing(all[0].key, false))
        assertEquals(listOf(HomeRowName("Popular", TitleKind.Series)), rows.map { it.name })
    }

    @Test
    fun `a title listed twice shows up once`() {
        val one = catalog(1, "a")
        assertEquals(
            listOf("1", "2"),
            homeRows(listOf(one), mapOf(one.key to found("1", "2", "1")))
                .single()
                .titles
                ?.ids(),
        )
    }

    @Test
    fun `a row offers all titles when there are more pages or genres, and then stops early`() {
        val long = catalog(1, "long").copy(hasPages = true)
        val short = catalog(1, "short").copy(hasPages = true)
        val sorted = catalog(1, "sorted").copy(genres = listOf("Drama"))
        val plain = catalog(1, "plain")
        val many = found(*Array(100) { "$it" })
        val rows =
            homeRows(
                listOf(long, short, sorted, plain),
                mapOf(
                    long.key to many,
                    short.key to found("1", "2"),
                    sorted.key to found("1"),
                    plain.key to found(*Array(100) { "other $it" }),
                ),
            )
        assertEquals(listOf(true, false, true, false), rows.map { it.hasMore })
        assertEquals(listOf(20, 2, 1, 100), rows.map { it.titles?.size })
    }

    @Test
    fun `rows of one name say what tells them apart, and no more`() {
        val top = catalog(1, "top", "Popular")
        val series = catalog(1, "top", "Popular", type = "series")
        val other = catalog(2, "top", "popular")
        val alone = catalog(2, "new", "New")
        val names = rowNames(listOf(top, series, other, alone))
        assertEquals(HomeRowName("Popular", TitleKind.Movie, "Add-on 1"), names[top.key])
        assertEquals(HomeRowName("Popular", TitleKind.Series), names[series.key])
        assertEquals(HomeRowName("popular", TitleKind.Movie, "Add-on 2"), names[other.key])
        assertEquals(HomeRowName("New"), names[alone.key])
    }

    @Test
    fun `landscape still needs a row majority and square titles do not count towards it`() {
        val wide = title("wide").copy(posterShape = "LANDSCAPE")
        val square = title("square").copy(posterShape = "square")
        assertTrue(row(wide, wide, square).isLandscape)
        assertFalse(row(wide, square, title("poster")).isLandscape)
    }

    @Test
    fun `the hero mixes the first five rows evenly, wide pictures first, no title twice`() {
        val rows = List(6) { index -> row(title("same"), title("plain $index", hasBackdrop = false), title("wide $index")) }
        repeat(20) { seed ->
            val ids = chooseHeroes(emptyList(), rows, Random(seed)).ids()
            assertEquals(8, ids.distinct().size)
            assertTrue((0..4).all { "wide $it" in ids }, "$ids")
            assertTrue("same" in ids && ids.none { it.endsWith("5") }, "$ids")
        }
    }

    @Test
    fun `the hero is another one each time, from the front of a row`() {
        val rows = listOf(row(*Array(100) { title("$it") }))
        val chosen = List(20) { chooseHeroes(emptyList(), rows, Random(it)).ids() }
        assertTrue(chosen.distinct().size > 10)
        assertTrue(chosen.flatten().all { it.toInt() < 20 })
    }

    @Test
    fun `what the hero shows keeps its place, and leaves only with its row`() {
        val shown = listOf(title("c"), title("gone"), title("a"))
        assertEquals(listOf("c", "a", "b"), chooseHeroes(shown, listOf(row(title("a"), title("b"), title("c"))), Random(1)).ids())
    }

    @Test
    fun `collection catalog provenance reaches home cards in type ID or name any case`() {
        val catalogs =
            listOf(
                catalog(1, "plain", type = "COLLECTION"),
                catalog(2, "collection-favorites"),
                catalog(3, "plain", name = "Invented Collection"),
                catalog(4, "plain"),
            )
        val answers = catalogs.mapIndexed { index, catalog -> catalog.key to found("film-$index") }.toMap()

        val hints = homeRows(catalogs, answers).flatMap { it.titles.orEmpty() }.map { it.fromCollectionCatalog }
        assertEquals(listOf(true, true, true, false), hints)
    }

    @Test
    fun `a collection never takes a hero place`() {
        val collection = title("collection").copy(isCollection = true)
        val film = title("film")
        val rows = listOf(row(collection), row(film))
        assertEquals(listOf("film"), chooseHeroes(listOf(collection), rows, Random(1)).ids())
        assertEquals(emptyList(), chooseHeroes(listOf(collection), listOf(row(collection)), Random(1)).ids())
    }
}
