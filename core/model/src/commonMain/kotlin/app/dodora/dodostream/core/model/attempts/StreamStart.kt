package app.dodora.dodostream.core.model.attempts

/** Why playback starts. It decides which steps of the order apply. */
sealed interface StreamStart {
    /** This video was played before with [stream]. Its link is null if it is too old to use. */
    data class Continue(
        val stream: StreamOption,
    ) : StreamStart

    /** Another video of the series was played before, with a stream of [bingeGroup]. Also the next episode. */
    data class NextEpisode(
        val bingeGroup: String?,
    ) : StreamStart

    /** Picked by hand. Filters and earlier failures do not matter for the choice itself. */
    data class Chosen(
        val stream: StreamOption,
    ) : StreamStart

    /** "Start first stream automatically", without any earlier choice. */
    data object First : StreamStart
}

/** The stream that played last, as it is stored. */
data class RememberedStream(
    val stream: StreamOption,
    /** Until then the link can be used without asking the add-on. */
    val validUntil: Long,
)

/**
 * How the main action starts a video. [forVideo] played this video, [forSeries] played another one of the series most
 * recently. Null means that the list opens.
 */
fun chooseStart(
    forVideo: RememberedStream?,
    forSeries: RememberedStream?,
    startsFirstStream: Boolean,
    nowMillis: Long,
): StreamStart? =
    when {
        forVideo != null -> {
            val isUsable = nowMillis < forVideo.validUntil
            StreamStart.Continue(if (isUsable) forVideo.stream else forVideo.stream.copy(link = null))
        }

        forSeries != null -> {
            StreamStart.NextEpisode(forSeries.stream.bingeGroup)
        }

        startsFirstStream -> {
            StreamStart.First
        }

        else -> {
            null
        }
    }
