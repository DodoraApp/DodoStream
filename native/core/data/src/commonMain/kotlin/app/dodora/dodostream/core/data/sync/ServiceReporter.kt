package app.dodora.dodostream.core.data.sync

import app.dodora.dodostream.core.data.db.UserStore
import app.dodora.dodostream.core.data.playback.PlaybackProgress
import app.dodora.dodostream.core.data.playback.PlaybackReporter
import app.dodora.dodostream.core.model.ProfileId
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch

/** Tells the connected services what is on the screen. Only the latest event counts; an older one that still waits is dropped. */
class ServiceReporter(
    private val connections: Connections,
    private val store: UserStore,
    io: CoroutineDispatcher,
) : PlaybackReporter {
    private class Event(
        val progress: PlaybackProgress,
        val isPlaying: Boolean,
    )

    private val events = Channel<Event>(Channel.CONFLATED)

    init {
        if (connections.services.isNotEmpty()) {
            CoroutineScope(SupervisorJob() + io).launch { for (event in events) report(event) }
        }
    }

    private suspend fun report(event: Event) {
        val (item, position, duration) = event.progress
        val percent = position * 100.0 / duration
        // A late pause could count as watched there, and that is for the journal to say.
        if (!event.isPlaying && percent > LAST_PAUSE_PERCENT) return
        val profile = store.read { titleQueriesQueries.title(item.title.value).executeAsOneOrNull() }?.profile_id ?: return
        connections.report(ProfileId(profile), item.title, item.episode, event.isPlaying, percent)
    }

    override fun started(progress: PlaybackProgress) {
        events.trySend(Event(progress, isPlaying = true))
    }

    override fun paused(progress: PlaybackProgress) {
        events.trySend(Event(progress, isPlaying = false))
    }

    /** The viewing is in the journal and reaches the services from there. */
    override fun stopped(progress: PlaybackProgress) = Unit

    private companion object {
        const val LAST_PAUSE_PERCENT = 79.0
    }
}
