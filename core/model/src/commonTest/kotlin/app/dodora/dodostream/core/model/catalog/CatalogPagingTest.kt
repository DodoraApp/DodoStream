package app.dodora.dodostream.core.model.catalog

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CatalogPagingTest {
    private fun next(vararg sizes: Int) = nextSkip(sizes.map { ReadPage(it, it) })

    @Test
    fun `the first page says how long the others are`() {
        assertEquals(0, next())
        assertEquals(100, next(100))
        assertEquals(40, next(20, 20))
        assertEquals(48, next(24, 24))
    }

    @Test
    fun `a full page may lack a few titles`() {
        assertEquals(100, next(98))
        assertEquals(200, next(98, 97))
        assertEquals(46, next(46))
    }

    @Test
    fun `it ends with a short page, and when nothing new comes`() {
        assertNull(next(7))
        assertNull(next(100, 20))
        assertNull(next(100, 0))
        assertNull(nextSkip(listOf(ReadPage(100, 100), ReadPage(100, 0))))
    }
}
