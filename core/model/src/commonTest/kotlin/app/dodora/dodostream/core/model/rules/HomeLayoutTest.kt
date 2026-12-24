package app.dodora.dodostream.core.model.rules

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Where rows are after somebody moved some, and what happens to them when the add-ons change. */
class HomeLayoutTest {
    private val automatic = listOf("a", "b", "c", "d", "e")

    private fun placed(vararg places: Pair<String, Int>) = HomeLayout(places.associate { (key, place) -> key to HomeRowChange(place) })

    /** Moves [key] to [place] as a page would, and gives back what is stored then. */
    private fun HomeLayout.move(
        rows: List<String>,
        key: String,
        place: Int,
    ): HomeLayout {
        val order = (sorted(rows) - key).toMutableList().apply { add(place, key) }
        val places = placesAfterMove(rows, order, key)
        val next = HomeLayout(changes + places.mapValues { (row, at) -> (changes[row] ?: HomeRowChange()).copy(place = at) })
        assertEquals(order, next.sorted(rows), "what is stored gives the order somebody made")
        return next
    }

    @Test
    fun `without a change the order is automatic`() = assertEquals(automatic, HomeLayout().sorted(automatic))

    @Test
    fun `every move gives the order somebody made and touches only rows that were moved`() {
        var layout = HomeLayout()
        val moves = listOf("d" to 0, "a" to 4, "d" to 2, "b" to 0, "e" to 1, "d" to 4)
        val moved = mutableSetOf<String>()
        moves.forEach { (key, place) ->
            layout = layout.move(automatic, key, place)
            moved += key
            assertEquals(moved, layout.changes.filterValues { it.place != null }.keys)
        }
    }

    @Test
    fun `back where it began everything is automatic again`() {
        val there = HomeLayout().move(automatic, "c", 0)
        assertEquals(emptyMap(), there.move(automatic, "c", 2).changes.filterValues { it.place != null })
    }

    @Test
    fun `a moved row keeps its place, the others follow the add-ons`() {
        val layout = placed("d" to 1)
        assertEquals(listOf("a", "d", "b", "c", "e"), layout.sorted(automatic))
        assertEquals(listOf("a", "d", "b", "c", "e", "new"), layout.sorted(automatic + "new"), "an add-on more")
        assertEquals(listOf("a", "d", "e"), layout.sorted(listOf("a", "d", "e")), "an add-on less")
        assertEquals(listOf("e", "d", "c", "b", "a"), layout.sorted(listOf("e", "c", "b", "a", "d")), "another order")
    }

    @Test
    fun `a row whose add-on is gone returns to its place, and a place beyond the end is the end`() {
        val layout = placed("a" to 4, "d" to 0)
        assertEquals(listOf("b", "c", "a"), layout.sorted(listOf("a", "b", "c")))
        assertEquals(listOf("d", "b", "c", "e", "a"), layout.sorted(automatic))
    }

    @Test
    fun `moving while a row is away does not forget its place`() {
        val layout = placed("d" to 0).move(listOf("a", "b", "c"), "c", 0)
        assertEquals(HomeRowChange(0), layout.changes["d"])
    }

    @Test
    fun `a step passes the rows that cannot be seen`() {
        val shown = listOf("a", "c", "e")
        assertEquals(listOf("a", "b", "d", "e", "c"), automatic.withMoved("c", 1, shown))
        assertEquals(listOf("c", "a", "b", "d", "e"), automatic.withMoved("c", -1, shown))
        assertNull(automatic.withMoved("a", -1, shown))
        assertNull(automatic.withMoved("e", 1, shown))
        assertNull(automatic.withMoved("b", 1, shown))
    }

    @Test
    fun `a repeated row is left out until it is shown, and a hidden one repeats nothing`() {
        val contents = listOf("a" to 1, "b" to 2, "c" to 1, "d" to null, "e" to null)
        assertEquals(setOf("c"), HomeLayout().repeated(contents))
        assertEquals(emptySet(), HomeLayout(mapOf("c" to HomeRowChange(isShown = true))).repeated(contents))
        assertEquals(emptySet(), HomeLayout(mapOf("a" to HomeRowChange(isShown = false))).repeated(contents))
    }

    @Test
    fun `moving a row never makes another one come or go`() {
        val contents = listOf("a" to 1, "b" to 2, "c" to 1)
        assertEquals(setOf("c"), placed("c" to 0).repeated(contents))
    }
}
