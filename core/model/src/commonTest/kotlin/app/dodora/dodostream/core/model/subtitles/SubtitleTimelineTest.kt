package app.dodora.dodostream.core.model.subtitles

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

class SubtitleTimelineTest {
    private val timeline =
        SubtitleTimeline(
            listOf(
                SubtitleCue(5_000, 7_000, listOf("C")),
                SubtitleCue(1_000, 3_000, listOf("A")),
                SubtitleCue(2_000, 4_000, listOf("B", "b")),
                SubtitleCue(7_000, 8_000, listOf("C")),
            ),
        )

    @Test
    fun `lines at a position`() {
        mapOf(
            0L to emptyList(),
            999L to emptyList(),
            1_000L to listOf("A"),
            2_000L to listOf("A", "B", "b"),
            3_000L to listOf("B", "b"),
            4_000L to emptyList(),
            5_000L to listOf("C"),
            7_500L to listOf("C"),
            8_000L to emptyList(),
            1_000_000L to emptyList(),
        ).forEach { (position, lines) -> assertEquals(lines, timeline.linesAt(position), "$position") }
    }

    @Test
    fun `a positive delay shows everything later`() {
        assertEquals(emptyList(), timeline.linesAt(1_000, delayMs = 500))
        assertEquals(listOf("A"), timeline.linesAt(1_500, delayMs = 500))
        assertEquals(listOf("A"), timeline.linesAt(500, delayMs = -500))
    }

    @Test
    fun `the same text is the same list`() {
        assertSame(timeline.linesAt(5_000), timeline.linesAt(7_900))
    }

    @Test
    fun `nothing in it`() {
        assertTrue(SubtitleTimeline(emptyList()).isEmpty)
        assertEquals(emptyList(), SubtitleTimeline(emptyList()).linesAt(1))
    }

    @Test
    fun `a broken file that never takes a text away stays readable`() {
        val cues = List(50_000) { SubtitleCue(it * 10L, 10_000_000, listOf("Line $it")) }
        assertEquals(listOf("Line 7", "Line 8", "Line 9", "Line 10"), SubtitleTimeline(cues).linesAt(105))
    }
}
