package app.dodora.dodostream.shared

import app.dodora.dodostream.core.data.cache.Cached
import app.dodora.dodostream.core.data.catalog.Catalog
import app.dodora.dodostream.core.data.request.RequestError
import app.dodora.dodostream.core.model.AddonId
import app.dodora.dodostream.core.model.CollectionBlock
import app.dodora.dodostream.core.model.MetaPreview
import app.dodora.dodostream.core.model.library.TitleKind
import app.dodora.dodostream.shared.feature.search.SearchResults
import kotlin.test.Test
import kotlin.test.assertEquals

/** How the answers of several add-ons become one list for each kind of title. */
class SearchResultsTest {
    private val movies = catalog(1, "movie")
    private val moreMovies = catalog(2, "movie")
    private val series = catalog(1, "series")
    private val asked = SearchResults("dune", waiting = listOf(movies, moreMovies, series))

    private fun catalog(
        addon: Int,
        type: String,
    ) = Catalog(AddonId(addon.toLong()), "Add-on $addon", "https://$addon.test/manifest.json", type, "find", "Find")

    private fun found(vararg titles: MetaPreview) = Cached.Found(titles.toList())

    private fun movie(
        id: String,
        poster: String? = null,
        type: String = "movie",
    ) = MetaPreview(id = id, type = type, name = id, poster = poster)

    @Test
    fun `an ID is there once at its first place, and a later answer fills its gaps`() {
        val results = asked.with(moreMovies, found(movie("a"), movie("b"))).with(movies, found(movie("c"), movie("a", poster = "a.jpg")))
        val group = results.groups.first()
        assertEquals(listOf("a", "b", "c"), group.titles.map { it.id })
        assertEquals("a.jpg", group.titles.first().posterUrl)
    }

    @Test
    fun `a group keeps its place while something may come, and goes when nothing did`() {
        assertEquals(listOf(TitleKind.Movie, TitleKind.Series), asked.groups.map { it.kind })
        val half = asked.with(series, found(movie("s", type = "series"))).with(movies, Cached.NothingFound)
        assertEquals(listOf(TitleKind.Movie, TitleKind.Series), half.groups.map { it.kind })
        assertEquals(listOf(TitleKind.Series), half.with(moreMovies, found()).groups.map { it.kind })
    }

    @Test
    fun `collections have their own group and never appear among films`() {
        val collections = catalog(3, "collection")
        val block = movie("block").copy(collection = CollectionBlock())
        val results =
            SearchResults("invented", waiting = listOf(movies, collections))
                .with(movies, found(movie("film"), block))
                .with(collections, found(movie("typed", type = "collection")))

        assertEquals(listOf("film"), results.groups.single { it.kind == TitleKind.Movie }.titles.map { it.id })
        assertEquals(listOf("block", "typed"), results.groups.single { it.kind == null }.titles.map { it.id })
        assertEquals(listOf(null), SearchResults("invented", waiting = listOf(collections)).groups.map { it.kind })
    }

    @Test
    fun `catalog provenance travels with a result but no catalog identity does`() {
        val older = movies.copy(id = "COLLECTION-favorites", name = "Invented")
        val plain = SearchResults("invented").with(movies, found(movie("plain")))
        val hinted = SearchResults("invented").with(movies, found(movie("older"))).with(older, found(movie("older")))

        assertEquals(false, plain.groups.single().titles.single().fromCollectionCatalog)
        assertEquals(true, hinted.groups.single().titles.single().fromCollectionCatalog)
    }

    @Test
    fun `an add-on that fails is named once, also while it is asked again`() {
        val offline = Cached.Failed(RequestError(RequestError.Reason.Offline))
        val results = asked.with(movies, offline).with(series, offline).with(moreMovies, found(movie("a")))
        assertEquals(listOf("Add-on 1"), results.silentAddons)
        val again = results.copy(waiting = results.failed)
        assertEquals(listOf("Add-on 1"), again.silentAddons)
        assertEquals(emptyList(), again.with(movies, found()).with(series, found()).silentAddons)
    }

    @Test
    fun `an answer from the device that is renewed counts as waiting`() {
        val stored = asked.copy(waiting = listOf(movies)).with(movies, Cached.Found(listOf(movie("a")), refreshing = true))
        assertEquals(false, stored.isDone)
        assertEquals(true, stored.with(movies, found(movie("a"))).isDone)
    }
}
