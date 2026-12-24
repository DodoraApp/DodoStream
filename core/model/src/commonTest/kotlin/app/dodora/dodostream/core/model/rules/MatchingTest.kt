package app.dodora.dodostream.core.model.rules

import app.dodora.dodostream.core.model.EpisodeKey
import app.dodora.dodostream.core.model.PlayId
import app.dodora.dodostream.core.model.library.TimeKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MatchingTest {
    private var nextId = 1L
    private val episode = EpisodeKey.of(1, 1)

    private fun viewing(
        hour: Int,
        kind: TimeKind = TimeKind.Exact,
        session: String? = null,
        removed: Boolean = false,
        key: EpisodeKey = episode,
    ) = Viewing(PlayId(nextId++), key, hour * HOUR, kind, session, removed)

    private fun pairs(
        first: List<Viewing>,
        second: List<Viewing>,
    ) = findSameViewings(first, second).map { it.kept to it.dropped }.toSet()

    @Test
    fun `exact times count as one viewing below six hours`() {
        assertTrue(isSameViewing(viewing(0), viewing(5)))
        assertFalse(isSameViewing(viewing(0), viewing(6)))
        assertFalse(isSameViewing(viewing(0), viewing(0, key = EpisodeKey.of(1, 2))))
    }

    @Test
    fun `an unsure time matches any other`() {
        assertTrue(isSameViewing(viewing(0, TimeKind.Bulk), viewing(900)))
        assertTrue(isSameViewing(viewing(900), viewing(0, TimeKind.Unknown)))
    }

    @Test
    fun `the surest time stays`() {
        val exact = viewing(10)
        val bulk = viewing(0, TimeKind.Bulk)
        val unknown = viewing(0, TimeKind.Unknown)
        assertEquals(setOf(exact to bulk), pairs(listOf(bulk), listOf(exact)))
        assertEquals(setOf(bulk to unknown), pairs(listOf(bulk), listOf(unknown)))
    }

    @Test
    fun `the entry played here stays`() {
        val imported = viewing(1)
        val played = viewing(2, session = "a")
        assertEquals(setOf(played to imported), pairs(listOf(imported), listOf(played)))
    }

    @Test
    fun `each viewing has one counterpart at most`() {
        val unknown = viewing(0, TimeKind.Unknown)
        val monday = viewing(10)
        val tuesday = viewing(34)
        assertEquals(1, pairs(listOf(unknown), listOf(monday, tuesday)).size)
        // Watched twice in one evening on one side, once on the other: the closer one is meant.
        val evening = viewing(11)
        val late = viewing(14)
        assertEquals(setOf(monday to evening), pairs(listOf(monday), listOf(evening, late)))
    }

    @Test
    fun `an exact pair goes before an unsure one`() {
        val unknown = viewing(0, TimeKind.Unknown)
        val exact = viewing(10)
        val other = viewing(12)
        assertEquals(setOf(exact to other), pairs(listOf(unknown, exact), listOf(other)))
    }

    @Test
    fun `a removed entry never takes a visible one with it`() {
        assertEquals(emptySet(), pairs(listOf(viewing(1, removed = true)), listOf(viewing(1))))
        assertEquals(1, pairs(listOf(viewing(1, removed = true)), listOf(viewing(1, removed = true))).size)
    }

    private companion object {
        const val HOUR = 60 * 60 * 1000L
    }
}
