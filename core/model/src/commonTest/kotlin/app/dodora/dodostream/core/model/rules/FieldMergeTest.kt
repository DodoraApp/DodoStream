package app.dodora.dodostream.core.model.rules

import app.dodora.dodostream.core.model.library.TitleFields
import kotlin.test.Test
import kotlin.test.assertEquals

class FieldMergeTest {
    private val stored = TitleFields(name = "Harbour Lights", year = 2020, poster = "old", posterShape = "poster", logo = "logo")

    @Test
    fun `the first add-on wins and the next ones fill gaps`() {
        val merged =
            mergeFields(
                listOf(
                    TitleFields(name = "Hafenlichter", poster = " "),
                    TitleFields(name = "Harbour Lights", poster = "wide", posterShape = "landscape", ended = false),
                    TitleFields(year = 2021, ended = true),
                ),
            )
        assertEquals(
            TitleFields(name = "Hafenlichter", poster = "wide", posterShape = "landscape", ended = false, year = 2021),
            merged,
        )
    }

    @Test
    fun `the shape stays with the image it describes`() {
        val merged = mergeFields(listOf(TitleFields(poster = "a"), TitleFields(poster = "b", posterShape = "square")))
        assertEquals(TitleFields(poster = "a"), merged)
    }

    @Test
    fun `if everyone answered, new values replace the stored ones and nothing is erased`() {
        val answer = TitleFields(name = "Hafenlichter", year = 2021, logo = "")
        assertEquals(
            stored.copy(name = "Hafenlichter", year = 2021),
            stored.updatedWith(listOf(answer), everyAddonAnswered = true),
        )
    }

    @Test
    fun `if one failed, only gaps are filled`() {
        val answer = TitleFields(name = "Hafenlichter", year = 2021, poster = "new", background = "sea")
        assertEquals(stored.copy(background = "sea"), stored.updatedWith(listOf(answer), everyAddonAnswered = false))
        assertEquals(stored, stored.updatedWith(emptyList(), everyAddonAnswered = true))
    }
}
