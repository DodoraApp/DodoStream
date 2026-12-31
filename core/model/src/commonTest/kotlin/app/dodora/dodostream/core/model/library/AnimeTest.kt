package app.dodora.dodostream.core.model.library

import app.dodora.dodostream.core.model.MetaDetail
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AnimeTest {
    @Test
    fun `an anime has an ID of its own, the genre, or is animation from Japan`() {
        assertTrue(MetaDetail(kitsuId = "1").isAnime)
        assertTrue(MetaDetail(genres = listOf("Action", "Anime")).isAnime)
        assertTrue(MetaDetail(genres = listOf("Animation"), country = "Japan, South Korea").isAnime)
        assertTrue(MetaDetail(genres = listOf("Animación"), country = "JP").isAnime)
    }

    @Test
    fun `the list of countries comes before the single one`() {
        assertTrue(MetaDetail(genres = listOf("Animation"), countries = listOf("France", "Japan")).isAnime)
        assertFalse(MetaDetail(genres = listOf("Animation"), countries = listOf("France"), country = "Japan").isAnime)
    }

    @Test
    fun `other cartoons and Japanese films with actors are none`() {
        assertFalse(MetaDetail(genres = listOf("Animation"), country = "United States").isAnime)
        assertFalse(MetaDetail(genres = listOf("Animation")).isAnime)
        assertFalse(MetaDetail(genres = listOf("Drama"), country = "Japan").isAnime)
        assertFalse(MetaDetail(malId = "").isAnime)
    }

    /** The answers for real shows, read on 2026-12-26. Only their numbers are here. */
    private val twoCours =
        listOf(
            AnimeBlock(16498, 1, "TV"),
            AnimeBlock(18397, 0, "OVA"),
            AnimeBlock(35760, 3, "TV"),
            AnimeBlock(38524, 3, "TV"),
            AnimeBlock(51535, 4, "SPECIAL"),
        )

    @Test
    fun `a season that is one block has its numbers`() {
        assertEquals(16498, twoCours.blockOf(1))
        assertEquals(42310, listOf(AnimeBlock(42310, 1, "ONA"), AnimeBlock(61990, 2, "ONA")).blockOf(1))
    }

    @Test
    fun `nothing is guessed about a season of several blocks, extras or an unknown season`() {
        assertNull(twoCours.blockOf(3))
        assertNull(twoCours.blockOf(0))
        assertNull(twoCours.blockOf(4))
        assertNull(listOf(AnimeBlock(null, 1, "TV")).blockOf(1))
    }

    @Test
    fun `one long row of episodes agrees only in the first season`() {
        val row = listOf(AnimeBlock(21, null, "TV"))
        assertEquals(21, row.blockOf(1))
        assertNull(row.blockOf(2))
        assertNull((row + AnimeBlock(41467, 17, "TV")).blockOf(1))
    }
}
