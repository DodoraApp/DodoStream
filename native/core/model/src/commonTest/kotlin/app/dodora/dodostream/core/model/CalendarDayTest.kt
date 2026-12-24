package app.dodora.dodostream.core.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

class CalendarDayTest {
    @Test
    fun `a time belongs to the day the calendar says`() {
        val days = listOf("1970-01-01", "1969-12-31", "1900-02-28", "1900-03-01", "2000-02-29", "2024-02-29", "2024-12-31", "2027-01-15")
        days.forEach { text ->
            val (year, month, day) = text.split('-').map(String::toInt)
            listOf("00:00:00", "23:59:59").forEach { time ->
                assertEquals(CalendarDay(year, month, day), CalendarDay.of(Instant.parse("${text}T${time}Z").toEpochMilliseconds()), text)
            }
            assertEquals(Instant.parse("${text}T00:00:00Z").toEpochMilliseconds(), CalendarDay(year, month, day).startMillis, text)
        }
    }
}
