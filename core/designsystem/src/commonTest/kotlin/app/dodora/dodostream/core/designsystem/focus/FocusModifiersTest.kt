package app.dodora.dodostream.core.designsystem.focus

import kotlin.test.Test
import kotlin.test.assertEquals

class FocusModifiersTest {
    @Test
    fun `focused items keep a margin to the edge of their list and scroll no further than needed`() {
        val spec = EdgeMarginBringIntoViewSpec(marginPx = 40f)
        assertEquals(0f, spec.calculateScrollDistance(offset = 100f, size = 100f, containerSize = 500f))
        assertEquals(40f, spec.calculateScrollDistance(offset = 400f, size = 100f, containerSize = 500f))
        assertEquals(-40f, spec.calculateScrollDistance(offset = 0f, size = 100f, containerSize = 500f))
        // An item that nearly fills the list gets whatever margin fits, and a larger one is shown from its start.
        assertEquals(-10f, spec.calculateScrollDistance(offset = 0f, size = 480f, containerSize = 500f))
        assertEquals(-90f, spec.calculateScrollDistance(offset = -50f, size = 600f, containerSize = 500f))
        assertEquals(0f, spec.calculateScrollDistance(offset = 40f, size = 600f, containerSize = 500f))
    }

    @Test
    fun `the focused card of a rail moves to the second place, or as far as it fits`() {
        val spec = SecondPlaceBringIntoViewSpec(secondStartPx = 120f, cardWidthPx = 100f, marginPx = 40f)
        assertEquals(0f, spec.calculateScrollDistance(offset = 120f, size = 100f, containerSize = 500f))
        assertEquals(110f, spec.calculateScrollDistance(offset = 230f, size = 100f, containerSize = 500f))
        assertEquals(-110f, spec.calculateScrollDistance(offset = 10f, size = 100f, containerSize = 500f))
        // Too narrow for two whole cards: the focused one keeps its margin at the end.
        assertEquals(60f, spec.calculateScrollDistance(offset = 120f, size = 100f, containerSize = 200f))
    }
}
