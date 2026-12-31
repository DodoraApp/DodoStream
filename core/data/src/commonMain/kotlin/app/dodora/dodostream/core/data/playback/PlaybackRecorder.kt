package app.dodora.dodostream.core.data.playback

import app.dodora.dodostream.core.data.db.UserStore
import app.dodora.dodostream.core.data.db.user.UserDatabase
import app.dodora.dodostream.core.data.platform.ExternalPlayerResult
import app.dodora.dodostream.core.model.EpisodeKey
import app.dodora.dodostream.core.model.TitleId
import app.dodora.dodostream.core.model.library.JournalEpisode
import app.dodora.dodostream.core.model.library.PlaybackKind
import app.dodora.dodostream.core.model.library.TitleKind
import app.dodora.dodostream.core.model.rules.isWorthResuming
import app.dodora.dodostream.core.model.rules.watchedMarkMs
import co.touchlab.kermit.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.math.abs

private val log = Logger.withTag("PlaybackRecorder")

/**
 * The only one that writes positions and viewings during playback. One recorder is one session: it lives as long as the
 * player is open, also over several episodes, and an episode counts at most once in it.
 *
 * Every event is one transaction, so the app may die at any moment: nothing has to be repaired at the next start.
 * [onSaveFailed] is called once when saving stops working, for example because the storage is full. Playback goes on.
 */
class PlaybackRecorder(
    private val store: UserStore,
    private val reporter: PlaybackReporter,
    private val sessionId: String,
    private val nowMillis: () -> Long,
    private val onSaveFailed: () -> Unit,
) {
    /** What is playing. [durationMs] is null when nothing but the stream may be saved. */
    private class Playing(
        val item: PlayedItem,
        val durationMs: Long?,
        var positionMs: Long,
        /** The last attempt to save. */
        var savedAt: Long,
    ) {
        var creditsAtMs: Long? = null
        var isPaused = false
        var hasReachedMark = false
    }

    private val events = Mutex()
    private var playing: Playing? = null
    private val watched = mutableSetOf<Pair<Long, String>>()
    private var isFailing = false

    /** Events are handled one after the other, in the order of the calls. Never throws because of the database. */
    suspend fun onEvent(event: PlaybackEvent) =
        // Closing the player cancels its scope; the last position must still arrive.
        withContext(NonCancellable) {
            events.withLock {
                when (event) {
                    is PlaybackEvent.FirstPicture -> start(event)
                    is PlaybackEvent.CreditsFound -> playing?.creditsAtMs = event.startMs
                    is PlaybackEvent.Progress -> advance(event.positionMs)
                    is PlaybackEvent.Seeked -> playing?.moveTo(event.positionMs, isUrgent = true)
                    is PlaybackEvent.Paused -> pause(event.positionMs)
                    is PlaybackEvent.Left -> leave(event.positionMs)
                }
            }
        }

    /** Saves a position or completion reported by an external player after playback was handed over. */
    suspend fun recordExternalResult(
        item: PlayedItem,
        durationMs: Long?,
        creditsAtMs: Long?,
        result: ExternalPlayerResult,
    ) = withContext(NonCancellable) {
        if (result == ExternalPlayerResult.None) return@withContext
        if (result is ExternalPlayerResult.Position && durationMs == null) return@withContext
        events.withLock {
            if (item.key in watched) return@withContext
            val now = nowMillis()
            var isChannel = true
            val ok =
                save {
                    isChannel = playbackQueriesQueries.playedTitleKind(item.title.value).executeAsOneOrNull() == TitleKind.Channel.key
                }
            if (!ok || isChannel) return@withContext
            if (durationMs == null) {
                if (save { recordViewing(item, now) }) watched += item.key
                return@withContext
            }
            val positionMs = if (result is ExternalPlayerResult.Position) result.positionMs else durationMs
            val target =
                Playing(item = item, durationMs = durationMs, positionMs = positionMs, savedAt = now).also {
                    it.creditsAtMs = creditsAtMs
                }
            target.moveTo(positionMs, isUrgent = true)
            target.report(if (target.isWatched) PlaybackReporter::stopped else PlaybackReporter::paused)
        }
    }

    /** Whether this session has recorded a viewing of it. */
    fun hasWatched(
        title: TitleId,
        episode: EpisodeKey,
    ): Boolean = title.value to episode.value in watched

    private suspend fun start(event: PlaybackEvent.FirstPicture) {
        playing?.let { leave(it.positionMs) }
        val item = event.item
        val now = nowMillis()
        var isChannel = true
        save {
            isChannel = playbackQueriesQueries.playedTitleKind(item.title.value).executeAsOneOrNull() == TitleKind.Channel.key
            item.stream?.let { remember(item, it, now) }
            if (event.kind == PlaybackKind.Live) playbackQueriesQueries.visitChannel(visitedAt = now, title = item.title.value)
        }
        val started =
            Playing(
                item = item,
                // Some add-ons list films as channels. They have a length, but a channel is never watched.
                durationMs = (event.kind as? PlaybackKind.OnDemand)?.durationMs?.takeUnless { isChannel },
                positionMs = event.positionMs,
                savedAt = now,
            )
        playing = started
        started.report(PlaybackReporter::started)
    }

    private suspend fun advance(positionMs: Long) {
        val playing = playing ?: return
        playing.moveTo(positionMs, isUrgent = false)
        if (playing.isPaused) {
            playing.isPaused = false
            playing.report(PlaybackReporter::started)
        }
    }

    private suspend fun pause(positionMs: Long) {
        val playing = playing ?: return
        playing.moveTo(positionMs, isUrgent = true)
        playing.isPaused = true
        playing.report(PlaybackReporter::paused)
    }

    private suspend fun leave(positionMs: Long) {
        val playing = playing ?: return
        playing.moveTo(positionMs, isUrgent = true)
        this.playing = null
        playing.report(if (playing.isWatched) PlaybackReporter::stopped else PlaybackReporter::paused)
    }

    /** Remembers where playback is and saves it if [isUrgent] or the last time is long enough ago. */
    private suspend fun Playing.moveTo(
        newPositionMs: Long,
        isUrgent: Boolean,
    ) {
        if (durationMs == null) return
        // Engines overshoot the end by a few milliseconds.
        positionMs = newPositionMs.coerceIn(0, durationMs)
        if (isWatched) return
        val now = nowMillis()
        // The distance, because the clock of a TV may jump back while a video plays.
        val isDue = isUrgent || abs(now - savedAt) >= SAVE_EVERY_MS
        if (positionMs >= watchedMarkMs(durationMs, creditsAtMs)) {
            if (hasReachedMark && !isDue) return
            hasReachedMark = true
            savedAt = now
            if (save { recordViewing(item, now) }) watched += item.key
        } else if (isDue && isWorthResuming(positionMs, durationMs)) {
            savedAt = now
            save {
                playbackQueriesQueries.savePosition(
                    episodeKey = item.episode.value,
                    positionMs = positionMs,
                    durationMs = durationMs,
                    updatedAt = now,
                    title = item.title.value,
                )
            }
        }
    }

    private val Playing.isWatched get() = item.key in watched

    private val PlayedItem.key get() = title.value to episode.value

    private fun Playing.report(event: PlaybackReporter.(PlaybackProgress) -> Unit) {
        if (durationMs != null) reporter.event(PlaybackProgress(item, positionMs, durationMs))
    }

    private fun UserDatabase.remember(
        item: PlayedItem,
        stream: PlayedStream,
        now: Long,
    ) {
        playbackQueriesQueries.rememberStream(
            episodeKey = item.episode.value,
            streamKey = stream.key,
            bingeGroup = stream.bingeGroup,
            label = stream.label,
            url = stream.url,
            headers = stream.headers,
            filename = stream.filename,
            videoHash = stream.videoHash,
            videoSize = stream.videoSize,
            validUntil = stream.validUntil,
            chosenAt = now,
            addon = stream.addon.value,
            title = item.title.value,
        )
    }

    private fun UserDatabase.recordViewing(
        item: PlayedItem,
        now: Long,
    ) {
        val numbers = JournalEpisode.of(item.episode)
        playbackQueriesQueries.recordViewing(
            episodeKey = item.episode.value,
            season = numbers.season?.toLong(),
            number = numbers.number?.toLong(),
            playedAt = now,
            session = sessionId,
            title = item.title.value,
        )
    }

    /** Whether [block] is on the disk. */
    private suspend fun save(block: UserDatabase.() -> Unit): Boolean =
        try {
            store.write(block)
            isFailing = false
            true
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            if (!isFailing) {
                log.e(error) { "Playback can no longer be saved" }
                isFailing = true
                onSaveFailed()
            }
            false
        }

    private companion object {
        const val SAVE_EVERY_MS = 10_000L
    }
}
