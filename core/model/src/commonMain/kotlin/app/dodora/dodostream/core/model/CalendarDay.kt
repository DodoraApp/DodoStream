package app.dodora.dodostream.core.model

/** A day of the calendar. Add-ons name release days in UTC, so the day is the same everywhere. */
data class CalendarDay(
    val year: Int,
    /** From 1 to 12. */
    val month: Int,
    val day: Int,
) {
    /** Midnight of this day in UTC, the opposite of [of]. */
    val startMillis: Long
        get() {
            val marchMonth = if (month > 2) month - 3 else month + 9
            val marchYear = if (month > 2) year else year - 1
            val era = marchYear.floorDiv(400)
            val yearOfEra = marchYear.mod(400)
            val dayOfYear = (153 * marchMonth + 2) / 5 + day - 1
            val dayOfEra = yearOfEra * 365 + yearOfEra / 4 - yearOfEra / 100 + dayOfYear
            return (era * DAYS_PER_ERA + dayOfEra - DAYS_BEFORE_1970) * MILLIS_PER_DAY
        }

    companion object {
        /** The day of [millis] since 1970 in UTC. Counts in years that begin in March, which puts a leap day last. */
        fun of(millis: Long): CalendarDay {
            val days = millis.floorDiv(MILLIS_PER_DAY) + DAYS_BEFORE_1970
            val era = days.floorDiv(DAYS_PER_ERA)
            val dayOfEra = days.mod(DAYS_PER_ERA)
            val yearOfEra = (dayOfEra - dayOfEra / 1_460 + dayOfEra / 36_524 - dayOfEra / 146_096) / 365
            val dayOfYear = dayOfEra - (365 * yearOfEra + yearOfEra / 4 - yearOfEra / 100)
            val marchMonth = (5 * dayOfYear + 2) / 153
            val day = dayOfYear - (153 * marchMonth + 2) / 5 + 1
            val month = if (marchMonth < 10) marchMonth + 3 else marchMonth - 9
            val year = yearOfEra + era * 400 + if (month <= 2) 1 else 0
            return CalendarDay(year.toInt(), month.toInt(), day.toInt())
        }

        private const val MILLIS_PER_DAY = 86_400_000L

        /** From 1 March of the year 0. */
        private const val DAYS_BEFORE_1970 = 719_468L

        /** After 400 years the calendar repeats. */
        private const val DAYS_PER_ERA = 146_097L
    }
}
