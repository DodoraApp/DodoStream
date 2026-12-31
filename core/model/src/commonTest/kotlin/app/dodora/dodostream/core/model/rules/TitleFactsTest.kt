package app.dodora.dodostream.core.model.rules

import app.dodora.dodostream.core.model.AppExtras
import app.dodora.dodostream.core.model.MetaDetail
import app.dodora.dodostream.core.model.MetaRating
import app.dodora.dodostream.core.model.library.TitleKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TitleFactsTest {
    private fun MetaDetail.facts(
        kind: TitleKind = TitleKind.Series,
        name: String = "Title",
        imdbRating: String? = imdbRating(),
    ) = titleFacts(kind, name, imdbRating)

    private fun MetaDetail.imdbRating() = imdbRating

    @Test
    fun `a title of an add-on without these fields has no facts`() =
        assertEquals(TitleFacts(), MetaDetail(releaseInfo = "2024", imdbRating = "8.1").facts(TitleKind.Movie))

    @Test
    fun `the local age rating comes first and the old one last`() {
        val old = AppExtras(certification = "R")
        assertEquals("12", MetaDetail(certificationLocal = "12", certification = "PG", appExtras = old).facts().certification)
        assertEquals("PG", MetaDetail(certificationLocal = " ", certification = "PG", appExtras = old).facts().certification)
        assertEquals("R", MetaDetail(appExtras = old).facts().certification)
    }

    @Test
    fun `a series names its network and a film its studio, and each the other if that is all`() {
        val both = MetaDetail(studios = listOf("Studio", "Second"), networks = listOf("Network"))
        assertEquals("Network", both.facts(TitleKind.Series).company)
        assertEquals("Studio", both.facts(TitleKind.Movie).company)
        assertEquals("Studio", MetaDetail(studios = listOf("Studio")).facts(TitleKind.Series).company)
        assertEquals("Network", MetaDetail(networks = listOf("Network")).facts(TitleKind.Movie).company)
    }

    @Test
    fun `a start year gets its end, unless the series still runs`() {
        assertEquals("2019–2023", yearRange("2019", 2023))
        assertEquals("2019–2023", yearRange("2019–", 2023))
        assertEquals("2019", yearRange("2019", 2019))
        assertNull(yearRange("2019–2021", 2023))
        assertNull(yearRange("2019", null))
        assertNull(yearRange("2019", 2018))
        assertEquals(2023, MetaDetail(endDate = "2023-05-01").facts().endYear)
        assertEquals(2023, MetaDetail(endDate = "2023-05-01T00:00:00Z", releaseInfo = "2019-").facts().endYear)
        assertNull(MetaDetail(endDate = "2023-05-01", status = "Continuing").facts().endYear)
        assertNull(MetaDetail(endDate = "soon").facts().endYear)
    }

    @Test
    fun `airing names up to three known days of a series and a real time`() {
        val meta = MetaDetail(airDays = listOf("Monday", "wednesday", "Someday", "Monday"), airTime = "21:00")
        assertEquals(listOf(0, 2), meta.facts().airDays)
        assertEquals("21:00", meta.facts().airTime)
        assertEquals(emptyList(), meta.facts(TitleKind.Movie).airDays)
        assertNull(meta.copy(airTime = "25:00").facts().airTime)
        assertNull(meta.copy(airTime = "9 pm").facts().airTime)
        val daily = MetaDetail(airDays = listOf("Monday", "Tuesday", "Wednesday", "Thursday"), airTime = "21:00")
        assertEquals(emptyList(), daily.facts().airDays)
    }

    @Test
    fun `whether a series runs is what the add-on says`() {
        assertEquals(true, MetaDetail(releaseInfo = "2019-").facts().isRunning)
        assertEquals(false, MetaDetail(releaseInfo = "2019-2023").facts().isRunning)
        assertEquals(false, MetaDetail(status = "Ended", releaseInfo = "2019-").facts().isRunning)
        assertNull(MetaDetail(releaseInfo = "2019").facts().isRunning)
    }

    @Test
    fun `the original title is named only if it is another one`() {
        assertEquals("Titel", MetaDetail(originalTitle = "Titel").facts().originalTitle)
        assertNull(MetaDetail(originalTitle = "TheTitle").facts(name = "the title").originalTitle)
        assertNull(MetaDetail(originalTitle = " ").facts().originalTitle)
    }

    private fun ratings(
        vararg ratings: MetaRating,
        imdbRating: String? = null,
        criticRating: Double? = null,
    ) = MetaDetail(ratings = ratings.toList(), criticRating = criticRating).facts(imdbRating = imdbRating).ratings

    @Test
    fun `ratings keep their order, only known sources and each once`() =
        assertEquals(
            listOf(SourceRating(RatingSource.Letterboxd, 4.1), SourceRating(RatingSource.Imdb, 8.3)),
            ratings(
                MetaRating("letterboxd", 4.1),
                MetaRating("somebody", 5.0),
                MetaRating("IMDB", 83.0, 100.0),
                MetaRating("imdb", 2.0),
            ),
        )

    @Test
    fun `a value outside its scale is left out, and a scale of nothing is the usual one`() =
        assertEquals(
            listOf(SourceRating(RatingSource.Tmdb, 7.0), SourceRating(RatingSource.RogerEbert, 3.5)),
            ratings(
                MetaRating("imdb", 11.0),
                MetaRating("mal", -1.0),
                MetaRating("trakt", Double.NaN),
                MetaRating("tmdb", 7.0, 0.0),
                MetaRating("rogerebert", 3.5, -4.0),
            ),
        )

    @Test
    fun `the single fields win over the same source, in its place`() =
        assertEquals(
            listOf(SourceRating(RatingSource.Tomatoes, 91.0), SourceRating(RatingSource.Imdb, 8.3)),
            ratings(MetaRating("tomatoes", 12.0), MetaRating("imdb", 2.0), imdbRating = "8.3", criticRating = 91.0),
        )

    @Test
    fun `unlisted single fields come first, the critics after IMDb`() {
        val audience = MetaRating("tomatoesAudience", 80.0)
        assertEquals(
            listOf(RatingSource.Imdb, RatingSource.Tomatoes, RatingSource.TomatoesAudience),
            ratings(audience, imdbRating = "8.3", criticRating = 91.0).map { it.source },
        )
        assertEquals(
            listOf(RatingSource.Tomatoes, RatingSource.TomatoesAudience),
            ratings(audience, criticRating = 91.0).map { it.source },
        )
        assertEquals(
            listOf(RatingSource.TomatoesAudience, RatingSource.Imdb, RatingSource.Tomatoes),
            ratings(audience, MetaRating("imdb", 7.0), criticRating = 91.0).map { it.source },
        )
    }

    @Test
    fun `nothing but the IMDb rating or wrong values is as before`() {
        assertEquals(emptyList(), ratings(imdbRating = "8.3"))
        assertEquals(emptyList(), ratings(MetaRating("somebody", 1.0), imdbRating = "8.3", criticRating = 101.0))
    }
}
