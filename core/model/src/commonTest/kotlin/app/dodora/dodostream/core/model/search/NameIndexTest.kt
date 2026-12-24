package app.dodora.dodostream.core.model.search

import kotlin.test.Test
import kotlin.test.assertEquals

class NameIndexTest {
    private val names = NameIndex(listOf("The Salt Road", "Salt & Static", "Amélie", "Basalt", "千と千尋の神隠し", "Moth Season")) { it }

    private fun find(text: String) = names.find(text, limit = 5)

    @Test
    fun `names that begin with the text come before those with a word that does and those that only hold it`() =
        assertEquals(listOf("Salt & Static", "The Salt Road", "Basalt"), find("salt"))

    @Test
    fun `every typed word has to begin a word of the name, in any order`() {
        assertEquals(listOf("Salt & Static"), find("static sa"))
        assertEquals(emptyList(), find("static road"))
    }

    @Test
    fun `accents and capitals and spaces around the text do not matter`() {
        assertEquals(listOf("Amélie"), find("  AMELIE "))
        assertEquals("salt and static", searchKey(" Salt  and\tStatic "))
    }

    @Test
    fun `names without spaces are found by any part`() = assertEquals(listOf("千と千尋の神隠し"), find("千尋"))

    @Test
    fun `nothing is found without a letter or beyond the limit`() {
        assertEquals(emptyList(), find(" & "))
        assertEquals(1, names.find("s", limit = 1).size)
    }
}
