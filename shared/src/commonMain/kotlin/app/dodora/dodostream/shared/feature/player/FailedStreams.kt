package app.dodora.dodostream.shared.feature.player

import app.dodora.dodostream.core.model.attempts.StreamFailure
import app.dodora.dodostream.core.model.attempts.StreamKey
import app.dodora.dodostream.shared.title.PlayTarget

/** What did not play since the app started, by title and episode. */
internal class FailedStreams {
    private val streams = mutableMapOf<Pair<Long, String>, Map<StreamKey, StreamFailure>>()

    operator fun get(target: PlayTarget): Map<StreamKey, StreamFailure> = streams[target.key].orEmpty()

    /** Leaves out what the user skipped: it may well play. */
    operator fun set(
        target: PlayTarget,
        failed: Map<StreamKey, StreamFailure>,
    ) {
        val broken = failed.filterValues { it != StreamFailure.Skipped }
        if (broken.isNotEmpty()) streams[target.key] = broken
    }

    private val PlayTarget.key get() = titleId to episodeKey
}
