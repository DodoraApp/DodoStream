package app.dodora.dodostream.core.model.library

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TitleIdsTest {
    private val imdb = ExternalId(IdSource.Imdb, "tt9")
    private val tmdb = ExternalId(IdSource.Tmdb, "9")
    private val kitsu = ExternalId(IdSource.Kitsu, "7")

    private fun ownIds(
        contentId: String,
        vararg ids: ExternalId,
    ) = TitleAnswer(TitleKind.Series, "series", contentId, ids.toList()).ownIds()

    private fun addon(value: String) = ExternalId(IdSource.Addon, value)

    @Test
    fun `an ID of a known database is recognised`() {
        assertEquals(ExternalId(IdSource.Imdb, "tt2560140"), externalIdOf("tt2560140"))
        assertEquals(ExternalId(IdSource.Tmdb, "1429"), externalIdOf("tmdb:1429"))
        assertEquals(ExternalId(IdSource.Kitsu, "41982"), externalIdOf("kitsu:41982"))
        listOf("ttabc", "tt1:1:1", "addon:7", "imdb:7", "shop:7", "").forEach { assertNull(externalIdOf(it), it) }
    }

    @Test
    fun `an answer keeps only IDs that mean the same as its own`() {
        assertEquals(listOf(addon("tt9"), imdb, tmdb), ownIds("tt9", tmdb, kitsu))
        assertEquals(listOf(addon("kitsu:7"), kitsu), ownIds("kitsu:7", imdb, tmdb))
        // Without an ID of its own the narrower meaning counts.
        assertEquals(listOf(addon("x"), kitsu), ownIds("x", imdb, kitsu))
        assertEquals(listOf(addon("x"), imdb, tmdb), ownIds("x", imdb, tmdb))
    }

    @Test
    fun `an answer that contradicts itself keeps its own ID`() =
        assertEquals(listOf(addon("tt9"), imdb), ownIds("tt9", ExternalId(IdSource.Imdb, "tt10")))

    @Test
    fun `block and show or different numbers cannot be one title`() {
        assertTrue(canBeOneTitle(TitleKind.Series, listOf(imdb), listOf(tmdb)))
        assertTrue(canBeOneTitle(TitleKind.Series, listOf(addon("a")), listOf(addon("b"), kitsu)))
        assertFalse(canBeOneTitle(TitleKind.Series, listOf(imdb), listOf(kitsu)))
        assertFalse(canBeOneTitle(TitleKind.Series, listOf(imdb, tmdb), listOf(tmdb, ExternalId(IdSource.Imdb, "tt10"))))
    }

    @Test
    fun `all IDs of a movie mean the same`() {
        val answer = TitleAnswer(TitleKind.Movie, "movie", "kitsu:7", listOf(imdb))
        assertEquals(listOf(addon("kitsu:7"), kitsu, imdb), answer.ownIds())
        assertTrue(canBeOneTitle(TitleKind.Movie, listOf(imdb), listOf(kitsu)))
        assertFalse(canBeOneTitle(TitleKind.Movie, listOf(imdb), listOf(ExternalId(IdSource.Imdb, "tt10"))))
    }

    @Test
    fun `names are searched without accents`() {
        assertEquals("amelie strasse aeon", searchName(" Amélie Straße Æon"))
        assertEquals("cafe", searchName("Cafe\u0301"))
    }
}
