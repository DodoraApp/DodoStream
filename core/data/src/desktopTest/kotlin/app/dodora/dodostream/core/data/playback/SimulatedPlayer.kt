package app.dodora.dodostream.core.data.playback

import app.dodora.dodostream.core.model.library.PlaybackKind

/** Plays without a picture: time passes only through [play], and the recorder hears what a real player would say. */
class SimulatedPlayer(
    private val recorder: PlaybackRecorder,
    private val passTime: (Long) -> Unit,
) {
    var positionMs = 0L
        private set
    private var lengthMs = Long.MAX_VALUE

    /** Lets a test look at the database before and after each event. */
    var aroundEvent: suspend (suspend () -> Unit) -> Unit = { it() }

    suspend fun open(
        item: PlayedItem,
        kind: PlaybackKind,
        atMs: Long = 0,
    ) {
        positionMs = atMs
        lengthMs = (kind as? PlaybackKind.OnDemand)?.durationMs ?: Long.MAX_VALUE
        send(PlaybackEvent.FirstPicture(item, kind, atMs))
    }

    suspend fun play(millis: Long) {
        repeat((millis / TICK_MS).toInt()) {
            passTime(TICK_MS)
            positionMs = (positionMs + TICK_MS).coerceAtMost(lengthMs)
            send(PlaybackEvent.Progress(positionMs))
        }
    }

    suspend fun pause() = send(PlaybackEvent.Paused(positionMs))

    suspend fun seekTo(targetMs: Long) {
        positionMs = targetMs
        send(PlaybackEvent.Seeked(targetMs))
    }

    suspend fun findCredits(startMs: Long) = send(PlaybackEvent.CreditsFound(startMs))

    suspend fun close() = send(PlaybackEvent.Left(positionMs))

    private suspend fun send(event: PlaybackEvent) = aroundEvent { recorder.onEvent(event) }

    private companion object {
        const val TICK_MS = 500L
    }
}
