package app.dodora.dodostream

import android.content.Context
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.Tracks
import androidx.media3.common.text.Cue
import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.Log
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.TransferListener
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DecoderReuseEvaluation
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.exoplayer.upstream.DefaultAllocator
import androidx.media3.ui.compose.PlayerSurface
import androidx.media3.ui.compose.SURFACE_TYPE_SURFACE_VIEW
import androidx.media3.ui.compose.modifiers.resizeWithContentScale
import androidx.media3.ui.compose.state.rememberPresentationState
import app.dodora.dodostream.core.model.attempts.StreamFailure
import app.dodora.dodostream.core.model.tracks.PictureFit
import app.dodora.dodostream.core.model.tracks.PictureFormat
import app.dodora.dodostream.shared.feature.player.PlaybackRequest
import app.dodora.dodostream.shared.feature.player.PlaybackStatistics
import app.dodora.dodostream.shared.feature.player.PlayerClock
import app.dodora.dodostream.shared.feature.player.PlayerEngine
import app.dodora.dodostream.shared.feature.player.PlayerEngineFactory
import app.dodora.dodostream.shared.feature.player.PlayerState
import app.dodora.dodostream.shared.feature.player.PlayerTracks
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

/** The connection of one player: the headers its stream asks for, and what has arrived. */
@OptIn(UnstableApi::class)
class PlayerConnection(
    client: OkHttpClient,
) {
    private val received = AtomicLong()
    private val http =
        OkHttpDataSource.Factory(client).setTransferListener(
            object : TransferListener {
                override fun onTransferInitializing(
                    source: DataSource,
                    dataSpec: DataSpec,
                    isNetwork: Boolean,
                ) = Unit

                override fun onTransferStart(
                    source: DataSource,
                    dataSpec: DataSpec,
                    isNetwork: Boolean,
                ) = Unit

                // On the thread that loads.
                override fun onBytesTransferred(
                    source: DataSource,
                    dataSpec: DataSpec,
                    isNetwork: Boolean,
                    bytesTransferred: Int,
                ) {
                    received.addAndGet(bytesTransferred.toLong())
                }

                override fun onTransferEnd(
                    source: DataSource,
                    dataSpec: DataSpec,
                    isNetwork: Boolean,
                ) = Unit
            },
        )

    val receivedBytes: Long get() = received.get()

    /** Replaces the headers of the stream before. */
    fun send(headers: Map<String, String>) {
        val _ = http.setDefaultRequestProperties(headers)
    }

    fun dataSources(context: Context): DataSource.Factory = DefaultDataSource.Factory(context, http)
}

/** Media3 implementation of the player boundary. */
@OptIn(UnstableApi::class)
class Media3PlayerEngine(
    private val player: Player,
    private val connection: PlayerConnection,
    private val subtitleDelay: SubtitleDelay = SubtitleDelay(),
    private val ffmpeg: FfmpegChoice = FfmpegChoice(),
    private val area: PictureArea = PictureArea(),
    private val styledPictures: StyledPictures = StyledPictures(),
    private val display: VideoDisplay = VideoDisplay { null },
    private val meter: PlaybackMeter? = null,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
) : PlayerEngine {
    private val _state = MutableStateFlow(PlayerState())
    override val state = _state.asStateFlow()
    private val _clock = MutableStateFlow(PlayerClock())
    override val clock = _clock.asStateFlow()
    private val _picture = MutableStateFlow<PictureFormat?>(null)
    override val picture = _picture.asStateFlow()
    override val receivedBytes: Long get() = connection.receivedBytes
    private val _tracks = MutableStateFlow<PlayerTracks?>(null)
    override val tracks = _tracks.asStateFlow()
    private val _subtitleLines = MutableStateFlow(emptyList<String>())
    override val subtitleLines = _subtitleLines.asStateFlow()
    private val subtitlePictures = MutableStateFlow(emptyList<Cue>())
    override val positionMs: Long get() = player.currentPosition.coerceAtLeast(0)

    private var request: PlaybackRequest? = null
    private var hasRendered = false
    private var ticker: Job? = null

    /** When the player last heard how far the live stream is, and whether it is worth seeking in it. */
    private var timelineAt = 0L
    private var hasLiveWindow = false

    /** A stream that took long to start is behind from the beginning. That is as live as it gets. */
    private var isJoining = false
    private var joinedLateMs = 0L
    private val window = Timeline.Window()

    /** The picture of this stream cannot be shown. Its sound alone is not the film. */
    private var lacksDecoder = false

    /** The file is read a second time, and what was chosen still belongs to the tracks of the first. */
    private var choosesAgain = false

    /** Media3 also calls every file of unknown length live. Only the window of a live playlist moves on. */
    private val isLive get() = player.isCurrentMediaItemLive && player.isCurrentMediaItemDynamic

    /** While the screen switches: whether to play once it is ready. Null if nothing waits for it. */
    private var playsAfterSwitch: Boolean? = null
    private var switching: Job? = null

    private val listener =
        object : Player.Listener {
            override fun onRenderedFirstFrame() {
                hasRendered = true
            }

            override fun onTimelineChanged(
                timeline: Timeline,
                reason: Int,
            ) {
                timelineAt = SystemClock.elapsedRealtime()
            }

            override fun onTracksChanged(tracks: Tracks) {
                val request = request ?: return
                if (tracks.isEmpty) return
                if (tracks.hasOnlyUnplayableVideo) {
                    lacksDecoder = true
                    player.stop()
                    return
                }
                if (choosesAgain) {
                    choosesAgain = false
                    player.trackSelectionParameters = tracks.withSameChoices(player.trackSelectionParameters)
                }
                _tracks.value = tracks.toPlayerTracks(request.id)
                switchScreen(tracks.frameRate)
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                // Nothing said how fast the pictures come.
                if (playbackState == Player.STATE_READY) switchScreen(null)
            }

            override fun onCues(cueGroup: CueGroup) {
                _subtitleLines.value = cueGroup.cues.flatMap { it.text?.lines().orEmpty() }.filter { it.isNotBlank() }
                subtitlePictures.value = cueGroup.cues.filter { it.bitmap != null }
            }

            override fun onPlayerError(error: PlaybackException) {
                if (!ffmpeg.readsFile && error.isUnreadableFile && player.currentMediaItem?.isFile == true) readWithFfmpeg()
                if (error.errorCode != PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW) return
                // Paused for longer than the server keeps the channel: go on with what is on now.
                joinLive()
                player.seekToDefaultPosition()
                player.prepare()
            }

            // After all the changes of one moment, so nobody sees half of them.
            override fun onEvents(
                player: Player,
                events: Player.Events,
            ) = publish()
        }

    private val formatListener =
        object : AnalyticsListener {
            override fun onVideoInputFormatChanged(
                eventTime: AnalyticsListener.EventTime,
                format: Format,
                decoderReuseEvaluation: DecoderReuseEvaluation?,
            ) = publish()
        }

    init {
        player.addListener(listener)
        (player as? ExoPlayer)?.addAnalyticsListener(formatListener)
    }

    override fun open(request: PlaybackRequest) {
        this.request = null
        switching?.cancel()
        switching = null
        player.stop()
        hasRendered = false
        lacksDecoder = false
        hasLiveWindow = false
        joinLive()
        forgetTracks()
        ffmpeg.decodesPicture = request.decodesItself
        ffmpeg.readsFile = false
        choosesAgain = false
        meter?.restart()
        // What was chosen in the last file means nothing in this one.
        player.trackSelectionParameters =
            player.trackSelectionParameters
                .buildUpon()
                .clearOverrides()
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                .setPreferredAudioLanguages(*request.audioLanguages.toTypedArray())
                .also { (it as? DefaultTrackSelector.Parameters.Builder)?.setTunnelingEnabled(request.isTunneled) }
                .build()
        connection.send(request.headers)
        val item =
            MediaItem
                .Builder()
                .setUri(request.url)
                .setMediaMetadata(MediaMetadata.Builder().setTitle(request.title).build())
                .build()
        this.request = request
        _clock.value = PlayerClock(positionMs = request.positionMs ?: 0)
        player.setMediaItem(item, request.positionMs ?: C.TIME_UNSET)
        player.prepare()
        playsAfterSwitch = if (request.matchesFrameRate) true else null
        player.playWhenReady = !request.matchesFrameRate
        publish()
    }

    /** Once for each stream, and from where it stopped. The error disappears before anybody hears of it. */
    private fun readWithFfmpeg() {
        val item = player.currentMediaItem ?: return
        ffmpeg.readsFile = true
        choosesAgain = true
        val positionMs = player.currentPosition.takeIf { it > 0 && !isLive } ?: C.TIME_UNSET
        player.setMediaItem(item, positionMs)
        player.prepare()
    }

    /** Before the first picture, because the screen is black for a moment. */
    private fun switchScreen(frameRate: Float?) {
        if (playsAfterSwitch == null || switching != null) return
        switching =
            scope.launch {
                if (frameRate != null) display.match(frameRate, owner = this@Media3PlayerEngine)
                val plays = playsAfterSwitch ?: return@launch
                playsAfterSwitch = null
                player.playWhenReady = plays
                publish()
            }
    }

    override fun close() {
        request = null
        switching?.cancel()
        switching = null
        playsAfterSwitch = null
        display.restore(owner = this)
        meter?.stop()
        player.stop()
        player.clearMediaItems()
        ticker?.cancel()
        forgetTracks()
        _state.value = PlayerState()
        _clock.value = PlayerClock()
    }

    // Told at once instead of with the next event, because the controls answer with it.
    override fun play() {
        if (playsAfterSwitch == null) player.play() else playsAfterSwitch = true
        publish()
    }

    override fun pause() {
        if (playsAfterSwitch == null) player.pause() else playsAfterSwitch = false
        publish()
    }

    override fun seekTo(positionMs: Long) {
        isJoining = false
        player.seekTo(positionMs.coerceAtLeast(0))
        publishClock()
    }

    private fun joinLive() {
        isJoining = true
        joinedLateMs = 0
    }

    override fun seekToLive() {
        joinLive()
        player.seekToDefaultPosition()
        publishClock()
    }

    override fun selectAudio(key: String) {
        player.currentTracks.withAudio(player.trackSelectionParameters, key)?.let { player.trackSelectionParameters = it }
    }

    override fun selectSubtitles(key: String?) {
        player.trackSelectionParameters = player.currentTracks.withSubtitles(player.trackSelectionParameters, key)
        if (key == null) {
            _subtitleLines.value = emptyList()
            subtitlePictures.value = emptyList()
        }
    }

    override fun delaySubtitles(delayMs: Long) {
        subtitleDelay.micros = delayMs * 1_000
    }

    override fun statistics() = meter?.read(player, receivedBytes) ?: PlaybackStatistics()

    private fun forgetTracks() {
        _tracks.value = null
        _picture.value = null
        _subtitleLines.value = emptyList()
        subtitlePictures.value = emptyList()
    }

    override fun release() {
        player.removeListener(listener)
        (player as? ExoPlayer)?.removeAnalyticsListener(formatListener)
        request = null
        display.restore(owner = this)
        meter?.stop()
        player.release()
        _state.value = PlayerState()
        scope.cancel()
    }

    @Composable
    override fun PlayerSurface(
        modifier: Modifier,
        fit: PictureFit,
        overPicture: @Composable () -> Unit,
    ) {
        val presentation = rememberPresentationState(player)
        val pictures by subtitlePictures.collectAsState()
        val isFilling = fit == PictureFit.Fill
        Box(modifier.clipToBounds(), contentAlignment = Alignment.Center) {
            val scale = if (isFilling) ContentScale.Crop else ContentScale.Fit
            Box(Modifier.resizeWithContentScale(scale, presentation.videoSizeDp).onSizeChanged { area.size = Size(it.width, it.height) }) {
                PlayerSurface(player = player, modifier = Modifier.fillMaxSize(), surfaceType = SURFACE_TYPE_SURFACE_VIEW)
                Canvas(Modifier.fillMaxSize()) { pictures.forEach(::drawCue) }
                Spacer(Modifier.fillMaxSize().styledPictures(styledPictures))
            }
            // A picture that fills the screen reaches beyond its edge, and what is over it must not.
            val visible = if (isFilling) Modifier.matchParentSize() else Modifier.resizeWithContentScale(scale, presentation.videoSizeDp)
            Box(visible) { overPicture() }
        }
    }

    private fun publish() {
        val request = request ?: return
        // Radio.
        val playsSoundOnly = player.playbackState == Player.STATE_READY && !player.currentTracks.isTypeSelected(C.TRACK_TYPE_VIDEO)
        val hadPicture = _state.value.id == request.id && _state.value.hasPicture
        publishClock()
        // Before the first picture, the size may still be that of the stream before.
        if (hasRendered) pictureFormat()?.let { _picture.value = it }
        _state.value =
            PlayerState(
                id = request.id,
                hasPicture = playsAfterSwitch == null && (hadPicture || hasRendered || playsSoundOnly),
                wantsToPlay = playsAfterSwitch ?: player.playWhenReady,
                isBuffering = player.playbackState == Player.STATE_BUFFERING,
                isLive = isLive,
                hasEnded = player.playbackState == Player.STATE_ENDED,
                failure = if (lacksDecoder) StreamFailure.Decoder else player.playerError?.toStreamFailure(),
            )
        // A live stream goes on while it is paused.
        if (_state.value.isMoving || (_state.value.isLive && _state.value.hasPicture)) startTicker() else ticker?.cancel()
    }

    /** What goes into the decoder, because not every decoder tells when the quality of an adaptive stream changes. */
    private fun pictureFormat(): PictureFormat? {
        val format = (player as? ExoPlayer)?.videoFormat
        val decoded = player.videoSize
        val width = format?.width?.takeIf { it > 0 } ?: decoded.width
        val height = format?.height?.takeIf { it > 0 } ?: decoded.height
        return if (width > 0 && height > 0) PictureFormat(width, height, format?.dynamicRange()) else null
    }

    private fun publishClock() {
        _clock.value =
            PlayerClock(
                positionMs = player.currentPosition.coerceAtLeast(0),
                durationMs = player.duration.takeIf { it > 0 && !isLive },
                bufferedMs = player.bufferedPosition.coerceAtLeast(0),
                liveEdgeMs = liveEdge(),
            )
    }

    /** The server tells every few seconds how far the stream is. In between it goes on like the clock. */
    private fun liveEdge(): Long? {
        if (!isLive || !player.isCurrentMediaItemSeekable) return null
        val edge = player.currentTimeline.getWindow(player.currentMediaItemIndex, window).defaultPositionMs
        // Decided once, so that a window of nearly this length does not come and go.
        if (edge >= SHORTEST_WINDOW_MILLIS) hasLiveWindow = true
        val now = edge + SystemClock.elapsedRealtime() - timelineAt
        if (isJoining && player.playbackState == Player.STATE_READY) {
            isJoining = false
            joinedLateMs = (now - player.currentPosition).coerceAtLeast(0)
        }
        return if (hasLiveWindow) now - joinedLateMs else null
    }

    private fun startTicker() {
        if (ticker?.isActive == true) return
        ticker =
            scope.launch {
                while (true) {
                    delay(TICK_MILLIS)
                    publishClock()
                }
            }
    }

    private companion object {
        const val TICK_MILLIS = 250L

        /** One step back. Less is not worth a bar. */
        const val SHORTEST_WINDOW_MILLIS = 10_000L
    }
}

/**
 * How much of a film may wait in memory. Media3 takes up to 144 MB, which small TVs do not have: they would only be busy
 * with tidying up.
 */
internal fun bufferBytes(memoryLimit: Long): Int = (memoryLimit / 4).coerceIn(32L shl 20, 144L shl 20).toInt()

/** Creates one Media3 engine for each playback. */
@OptIn(UnstableApi::class)
class Media3PlayerEngineFactory(
    private val context: Context,
    private val display: VideoDisplay,
) : PlayerEngineFactory {
    private val client by lazy {
        // Longer than the attempts wait, which decide themselves when a stream takes too long.
        OkHttpClient
            .Builder()
            .connectTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .build()
    }

    override fun create(): PlayerEngine {
        // Causes can name the address of a stream, which must not reach a log.
        Log.setLogStackTraces(false)
        val connection = PlayerConnection(client)
        val delay = SubtitleDelay()
        val ffmpeg = FfmpegChoice()
        val area = PictureArea()
        val pictures = StyledPictures()
        val allocator = DefaultAllocator(true, C.DEFAULT_BUFFER_SEGMENT_SIZE)
        val bufferBytes = bufferBytes(Runtime.getRuntime().maxMemory())
        val meter = PlaybackMeter(allocator, bufferBytes, display)
        val dataSources = connection.dataSources(context)
        val media = DefaultMediaSourceFactory(dataSources, VideoExtractorsFactory(), SubtitlesReadEarly())
        val player =
            ExoPlayer
                .Builder(context, DodoRenderersFactory(context, delay, ffmpeg, area, pictures))
                .setMediaSourceFactory(ReadingMediaSources(media.setLoadErrorHandlingPolicy(StreamRetries()), dataSources, ffmpeg))
                .setLoadControl(
                    DefaultLoadControl
                        .Builder()
                        .setAllocator(allocator)
                        .setTargetBufferBytes(bufferBytes)
                        .setBufferDurationsMs(BUFFER_MILLIS, BUFFER_MILLIS, START_MILLIS, AFTER_STALL_MILLIS)
                        .build(),
                ).setAudioAttributes(
                    AudioAttributes
                        .Builder()
                        .setUsage(C.USAGE_MEDIA)
                        .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                        .build(),
                    // Another app that plays sound pauses the film.
                    true,
                ).setHandleAudioBecomingNoisy(true)
                .build()
        player.addAnalyticsListener(meter)
        player.setVideoFrameMetadataListener(pictures)
        return Media3PlayerEngine(player, connection, delay, ffmpeg, area, pictures, display, meter)
    }

    private companion object {
        const val TIMEOUT_SECONDS = 20L
        const val BUFFER_MILLIS = 50_000
        const val START_MILLIS = 1_500

        // One longer wait is better than many short ones.
        const val AFTER_STALL_MILLIS = 5_000
    }
}
