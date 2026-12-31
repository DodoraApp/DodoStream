package app.dodora.dodostream.core.model.rules

import app.dodora.dodostream.core.model.MetaDetail
import app.dodora.dodostream.core.model.MetaSeason
import kotlin.test.Test
import kotlin.test.assertEquals

class SeasonNamesTest {
    private fun name(
        season: Int,
        name: String,
    ) = MetaDetail(seasons = listOf(MetaSeason(season, name))).seasonNames()[season]

    @Test
    fun `a name that says more than the number is shown`() {
        listOf("The Storm Season", "Season 2: Reckoning", "Book Two", "1944", "Part 1").forEach { assertEquals(it, name(2, " $it ")) }
        assertEquals("Behind the Scenes", name(0, "Behind the Scenes"))
    }

    @Test
    fun `a name that only repeats the number is not`() {
        listOf("", "2", "02", "S2", "Season 2", "Staffel 02", "2. Staffel", "第2季").forEach { assertEquals(null, name(2, it), it) }
        assertEquals(null, name(0, "Specials"))
    }

    @Test
    fun `the first entry of a season counts`() {
        val meta = MetaDetail(seasons = listOf(MetaSeason(1, "First"), MetaSeason(1, "Second")))
        assertEquals("First", meta.seasonNames()[1])
    }
}
