package app.dodora.dodostream.core.data.cache

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/**
 * How long an answer counts. While [fresh] it is not asked for again; until [usable] it is shown at once and renewed
 * behind it, or stays when that fails. The add-on may name other times, but [fresh] stays within [bounds] and [usable]
 * never gets longer. Start values.
 */
class CachePolicy(
    val fresh: Duration,
    val bounds: ClosedRange<Duration>,
    val usable: Duration,
) {
    internal fun freshFor(hints: CacheHints): Duration = (hints.fresh ?: fresh).coerceIn(bounds)

    internal fun usableFor(hints: CacheHints): Duration {
        val fresh = freshFor(hints)
        val wanted = hints.usableAfterwards?.let { fresh + it } ?: usable
        return wanted.coerceAtMost(usable).coerceAtLeast(fresh)
    }

    companion object {
        val Catalog = CachePolicy(1.hours, 5.minutes..1.days, usable = 7.days)
        val RunningSeries = CachePolicy(12.hours, 1.hours..7.days, usable = 30.days)

        /** Movies and series without new episodes. */
        val Finished = CachePolicy(7.days, 1.hours..30.days, usable = 90.days)
        val Search = CachePolicy(15.minutes, 1.minutes..1.hours, usable = Duration.ZERO)
        val Streams = CachePolicy(5.minutes, Duration.ZERO..1.hours, usable = Duration.ZERO)

        /** Longer than a film: opening the panel again must not ask again. */
        val Subtitles = CachePolicy(4.hours, 4.hours..1.days, usable = Duration.ZERO)

        /** When an intro plays does not change any more. */
        val Intro = CachePolicy(30.days, 30.days..30.days, usable = 30.days)

        /** A new season gets a number of its own. */
        val AnimeIds = CachePolicy(7.days, 7.days..7.days, usable = 90.days)

        /** Ratings of a new title change every day, the rest hardly ever. */
        val Ratings = CachePolicy(1.days, 1.days..1.days, usable = 30.days)
        val TitleExtras = CachePolicy(7.days, 7.days..7.days, usable = 90.days)
        val Programme = CachePolicy(5.minutes, 1.minutes..1.hours, usable = 1.days)
    }
}

/** The times an add-on names in its answer, in seconds. Values of another type are ignored. */
internal class CacheHints(
    val fresh: Duration?,
    /** Counted from the end of [fresh]. */
    val usableAfterwards: Duration?,
) {
    companion object {
        fun of(answer: JsonObject): CacheHints {
            fun seconds(name: String) = (answer[name] as? JsonPrimitive)?.longOrNull?.takeIf { it >= 0 }?.seconds
            return CacheHints(
                fresh = seconds("cacheMaxAge"),
                usableAfterwards = listOfNotNull(seconds("staleRevalidate"), seconds("staleError")).maxOrNull(),
            )
        }
    }
}
