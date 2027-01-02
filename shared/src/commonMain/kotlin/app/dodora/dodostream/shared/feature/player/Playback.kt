package app.dodora.dodostream.shared.feature.player

import app.dodora.dodostream.core.data.db.UserStore
import app.dodora.dodostream.core.data.download.Downloads
import app.dodora.dodostream.core.data.intro.AniSkipStore
import app.dodora.dodostream.core.data.intro.IntroStore
import app.dodora.dodostream.core.data.library.JournalRepository
import app.dodora.dodostream.core.data.platform.Connectivity
import app.dodora.dodostream.core.data.platform.ExternalPlayerResult
import app.dodora.dodostream.core.data.platform.PlatformUi
import app.dodora.dodostream.core.data.playback.PlaybackRecorder
import app.dodora.dodostream.core.data.playback.PlaybackReporter
import app.dodora.dodostream.core.data.playback.PlayedItem
import app.dodora.dodostream.core.data.streams.StreamStore
import app.dodora.dodostream.core.data.sync.Connections
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.player_not_saved
import app.dodora.dodostream.core.model.DodoJson
import app.dodora.dodostream.core.model.EpisodeKey
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.TitleId
import app.dodora.dodostream.core.model.attempts.StreamFailure
import app.dodora.dodostream.core.model.attempts.StreamKey
import app.dodora.dodostream.core.model.attempts.chooseStart
import app.dodora.dodostream.shared.message.AppMessage
import app.dodora.dodostream.shared.message.AppMessages
import app.dodora.dodostream.shared.title.PlayTarget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlin.random.Random

/** Opens playback. There is one session at a time: two players at once are too much for a weak TV. */
internal class Playback(
    private val engines: PlayerEngineFactory,
    private val streams: StreamStore,
    private val journal: JournalRepository,
    private val sources: TrackSources,
    private val intros: IntroStore,
    private val aniSkip: AniSkipStore,
    private val downloads: Downloads,
    private val store: UserStore,
    private val connectivity: Connectivity,
    private val messages: AppMessages,
    private val connections: Connections,
    private val reporter: PlaybackReporter,
    private val platformUi: PlatformUi,
    private val times: PlaybackTimes,
) {
    private val _current = MutableStateFlow<PlaybackSession?>(null)

    /** For panels over the player. */
    val current: StateFlow<PlaybackSession?> = _current.asStateFlow()

    private val failed = FailedStreams()
    private val _watchedDownloads = MutableStateFlow(emptyList<PlayTarget>())
    private val externalScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val externalRecorders = mutableMapOf<String, PlaybackRecorder>()
    private var launchingExternal = false
    private var earlyExternalResult: Pair<String, ExternalPlayerResult>? = null

    init {
        platformUi.setExternalPlayerResultListener(::handleExternalResult)
    }

    /** What was watched from the device and for which nobody has decided yet whether it stays. */
    val watchedDownloads: StateFlow<List<PlayTarget>> = _watchedDownloads.asStateFlow()

    fun decided(targets: List<PlayTarget>) = _watchedDownloads.update { it - targets.toSet() }

    /** False if the user has to choose: nothing played yet for this title, and the first stream does not start by itself. */
    suspend fun knowsWhatToPlay(target: PlayTarget): Boolean {
        if (downloads.localStream(target.library, target.episode) != null) return true
        val remembered = streams.remembered(target.library, target.episode)
        return chooseStart(
            remembered.forVideo,
            remembered.forSeries,
            sources.settings.playback.first().startsFirstStream,
            times.nowMillis(),
        ) !=
            null
    }

    fun open(
        profile: ProfileId,
        target: PlayTarget,
        chosen: StreamKey?,
    ): PlaybackSession {
        _current.value?.let(::close)
        val recorder = newRecorder()
        val session =
            PlaybackSession(
                profile = profile,
                first = target,
                chosen = chosen,
                failed = failed,
                engine = engines.create(),
                recorder = recorder,
                streams = streams,
                journal = journal,
                sources = sources,
                intros = intros,
                aniSkip = aniSkip,
                downloads = downloads,
                online = connectivity.online,
                times = times,
                scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
                onDownloadWatched = { watched -> _watchedDownloads.update { (it - watched) + watched } },
            )
        _current.value = session
        connections.setPlaying(true)
        return session
    }

    /**
     * Hands [external] to an external player app, running [onOpened] before any synchronously delivered result is saved
     * so the handoff position is written first.
     */
    fun openExternal(
        session: PlaybackSession,
        external: ExternalPlayback,
        onOpened: () -> Unit,
    ): Boolean {
        val pendingKey =
            external.item
                ?.let {
                    DodoJson.encodeToString(
                        PendingExternal.serializer(),
                        PendingExternal(it.title.value, it.episode.value, external.durationMs, external.creditsAtMs),
                    )
                }.orEmpty()
        if (pendingKey.isNotEmpty()) externalRecorders[pendingKey] = session.recorder
        launchingExternal = true
        earlyExternalResult = null
        val opened = platformUi.openExternalPlayer(external.url, external.title, external.positionMs, pendingKey)
        if (!opened) {
            externalRecorders.remove(pendingKey)
            launchingExternal = false
            earlyExternalResult = null
            return false
        }
        onOpened()
        launchingExternal = false
        earlyExternalResult?.let { (key, result) ->
            earlyExternalResult = null
            saveExternalResult(key, result)
        }
        return true
    }

    private fun handleExternalResult(
        pendingKey: String,
        result: ExternalPlayerResult,
    ) {
        if (launchingExternal) {
            earlyExternalResult = pendingKey to result
            return
        }
        saveExternalResult(pendingKey, result)
    }

    private fun saveExternalResult(
        pendingKey: String,
        result: ExternalPlayerResult,
    ) {
        val recorder = externalRecorders.remove(pendingKey) ?: newRecorder()
        if (result == ExternalPlayerResult.None || pendingKey.isEmpty()) return
        val pending =
            try {
                DodoJson.decodeFromString(PendingExternal.serializer(), pendingKey)
            } catch (_: SerializationException) {
                return
            }
        val item = PlayedItem(TitleId(pending.titleId), EpisodeKey.stored(pending.episodeKey), stream = null)
        externalScope.launch {
            recorder.recordExternalResult(item, pending.durationMs, pending.creditsAtMs, result)
        }
    }

    private fun newRecorder() =
        PlaybackRecorder(
            store = store,
            reporter = reporter,
            sessionId = Random.nextLong().toULong().toString(HEX),
            nowMillis = times.nowMillis,
            onSaveFailed = { messages.show(AppMessage(Res.string.player_not_saved, isError = true)) },
        )

    fun close(session: PlaybackSession) {
        session.close()
        if (_current.value !== session) return
        _current.value = null
        connections.setPlaying(false)
    }

    fun failed(target: PlayTarget): Map<StreamKey, StreamFailure> = failed[target]

    @Serializable
    private data class PendingExternal(
        val titleId: Long,
        val episodeKey: String,
        val durationMs: Long?,
        val creditsAtMs: Long?,
    )

    private companion object {
        const val HEX = 16
    }
}
