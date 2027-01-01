package app.dodora.dodostream.shared.feature.player

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import app.dodora.dodostream.core.model.attempts.StreamFailure
import app.dodora.dodostream.core.model.chapters.ChapterMark
import app.dodora.dodostream.core.model.tracks.AudioTrack
import app.dodora.dodostream.core.model.tracks.PictureFit
import app.dodora.dodostream.core.model.tracks.PictureFormat
import app.dodora.dodostream.core.model.tracks.SubtitleOption
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** What the simulated player does with an address. */
sealed interface SimulatedStream {
    data class Plays(
        /** Long, because the clock of a test runs fast. */
        val durationMs: Long? = 7_200_000,
        val isLive: Boolean = false,
        /** How far a live stream can be sought back. */
        val windowMs: Long? = null,
        val pictureAfterMs: Long = 100,
        val audio: List<AudioTrack> = emptyList(),
        val subtitles: List<SubtitleOption> = emptyList(),
        val chapters: List<ChapterMark> = emptyList(),
        /** What the film shows, instead of the hills. */
        val picture: ImageBitmap? = null,
        /** Size and range of the picture, null as long as they are unknown. */
        val format: PictureFormat? = null,
    ) : SimulatedStream

    data class Fails(
        val failure: StreamFailure,
        val afterMs: Long = 100,
    ) : SimulatedStream

    /** The server accepts the connection and sends nothing. */
    data object Silent : SimulatedStream
}

/** Clock-driven player for desktop tests: no decoding, but every state a real one goes through. */
class SimulatedPlayerEngine(
    private val scope: CoroutineScope,
    private val streams: (PlaybackRequest) -> SimulatedStream = { SimulatedStream.Plays() },
) : PlayerEngine {
    private val _state = MutableStateFlow(PlayerState())
    override val state = _state.asStateFlow()
    private val _clock = MutableStateFlow(PlayerClock())
    override val clock = _clock.asStateFlow()
    private val _picture = MutableStateFlow<PictureFormat?>(null)
    override val picture = _picture.asStateFlow()
    override var receivedBytes = 0L
        private set
    private val _tracks = MutableStateFlow<PlayerTracks?>(null)
    override val tracks = _tracks.asStateFlow()

    /** A line for each subtitle track, which stays as long as the track is chosen. */
    override val subtitleLines = MutableStateFlow(emptyList<String>())
    override val positionMs get() = _clock.value.positionMs
    var subtitleDelayMs = 0L
        private set
    val opened = mutableListOf<PlaybackRequest>()
    var isReleased = false
        private set
    private var job: Job? = null

    override fun open(request: PlaybackRequest) {
        close()
        opened += request
        _state.value = PlayerState(id = request.id, isBuffering = true)
        _clock.value = PlayerClock(positionMs = request.positionMs ?: 0)
        job =
            scope.launch {
                when (val stream = streams(request)) {
                    is SimulatedStream.Plays -> {
                        play(stream)
                    }

                    is SimulatedStream.Fails -> {
                        delay(stream.afterMs)
                        _state.update { it.copy(failure = stream.failure) }
                    }

                    SimulatedStream.Silent -> {}
                }
            }
    }

    private suspend fun play(stream: SimulatedStream.Plays) {
        _tracks.value =
            PlayerTracks(
                id = opened.last().id,
                audio = stream.audio,
                audioKey = (stream.audio.find { it.isDefault } ?: stream.audio.firstOrNull())?.key,
                subtitles = stream.subtitles,
                chapters = stream.chapters,
            )
        delay(stream.pictureAfterMs)
        receivedBytes += CHUNK
        _clock.update { it.copy(durationMs = stream.durationMs.takeUnless { stream.isLive }, liveEdgeMs = stream.windowMs) }
        if (stream.windowMs != null) seekToLive()
        _picture.value = stream.format
        _state.update { it.copy(hasPicture = true, isBuffering = false, isLive = stream.isLive) }
        while (true) {
            delay(TICK_MILLIS)
            // The window moves on, whether or not somebody watches.
            if (stream.windowMs != null) _clock.update { it.copy(positionMs = (it.positionMs - TICK_MILLIS).coerceAtLeast(0)) }
            if (!_state.value.isMoving) continue
            receivedBytes += CHUNK
            val end = _clock.value.durationMs ?: Long.MAX_VALUE
            _clock.update {
                it.copy(
                    positionMs = (it.positionMs + TICK_MILLIS).coerceAtMost(end),
                    bufferedMs = it.positionMs + BUFFER_MILLIS,
                )
            }
            if (_clock.value.positionMs >= end) _state.update { it.copy(hasEnded = true) }
        }
    }

    /** The stream that plays stops working. */
    fun fail(failure: StreamFailure) {
        job?.cancel()
        _state.update { it.copy(failure = failure) }
    }

    /** Shows [clock] and nothing moves any more, so a screenshot is always the same. */
    fun stopClock(clock: PlayerClock) {
        job?.cancel()
        _clock.value = clock
    }

    override fun close() {
        job?.cancel()
        _state.value = PlayerState()
        _clock.value = PlayerClock()
        _tracks.value = null
        _picture.value = null
        subtitleLines.value = emptyList()
    }

    override fun selectAudio(key: String) = _tracks.update { it?.copy(audioKey = key) }

    override fun selectSubtitles(key: String?) {
        val track = _tracks.value?.subtitles?.find { it.key == key }
        subtitleLines.value = listOfNotNull(track?.let { "Line in ${it.language?.tag}" })
    }

    override fun delaySubtitles(delayMs: Long) {
        subtitleDelayMs = delayMs
    }

    /** Always the same, so a screenshot can show it. */
    override fun statistics() =
        PlaybackStatistics(
            video = "HEVC Main 10 · 3840×2160 · 23.976 fps · HDR10",
            videoDecoder = "c2.simulated.hevc",
            audio = "E-AC-3 · 5.1 · 48 kHz",
            audioDecoder = "c2.simulated.eac3",
            bufferedMs = 12_300,
            bufferedBytes = 58_000_000,
            bufferLimitBytes = 64_000_000,
            bitsPerSecond = 86_400_000,
            droppedFrames = 3,
            stalls = 1,
            screen = "3840×2160 · 24 Hz",
            slowFrames = 2,
            slowestFrameMs = 84,
            usedMemoryBytes = 121_000_000,
            memoryLimitBytes = 268_000_000,
        )

    override fun play() = _state.update { it.copy(wantsToPlay = true) }

    override fun pause() = _state.update { it.copy(wantsToPlay = false) }

    override fun seekTo(positionMs: Long) {
        _clock.update { it.copy(positionMs = positionMs.coerceIn(0, it.durationMs ?: Long.MAX_VALUE)) }
        _state.update { it.copy(hasEnded = false) }
    }

    override fun seekToLive() = _clock.update { it.copy(positionMs = it.liveEdgeMs ?: it.positionMs) }

    override fun release() {
        close()
        isReleased = true
        scope.cancel()
    }

    @Composable
    override fun PlayerSurface(
        modifier: Modifier,
        fit: PictureFit,
        overPicture: @Composable () -> Unit,
    ) {
        Box(modifier.background(DodoTheme.colors.videoBackground).clipToBounds(), contentAlignment = Alignment.Center) {
            Box(if (fit == PictureFit.Fill) Modifier.fillMaxSize() else Modifier.aspectRatio(ASPECT_RATIO)) {
                val hasPicture = state.collectAsState().value.hasPicture
                val picture = opened.lastOrNull()?.let { streams(it) as? SimulatedStream.Plays }?.picture
                if (hasPicture) {
                    Canvas(Modifier.covering().testTag("simulated-picture")) {
                        if (picture == null) drawHills() else drawFilm(picture)
                    }
                }
                overPicture()
            }
        }
    }

    internal companion object {
        const val ASPECT_RATIO = 16f / 9f
        const val TICK_MILLIS = 250L
        const val BUFFER_MILLIS = 20_000L
        const val CHUNK = 1_000L
    }
}

/** As large as it takes to leave no gap; the rest lies beyond the edge. */
private fun Modifier.covering(): Modifier =
    layout { measurable, constraints ->
        val area = IntSize(constraints.maxWidth, constraints.maxHeight)
        val width = maxOf(area.width, (area.height * SimulatedPlayerEngine.ASPECT_RATIO).roundToInt())
        val height = maxOf(area.height, (area.width / SimulatedPlayerEngine.ASPECT_RATIO).roundToInt())
        val picture = measurable.measure(Constraints.fixed(width, height))
        layout(area.width, area.height) { picture.place((area.width - width) / 2, (area.height - height) / 2) }
    }

private fun DrawScope.drawFilm(picture: ImageBitmap) =
    drawImage(picture, dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()), filterQuality = FilterQuality.High)

/** Stands for a film, so a screenshot shows where the picture is. */
private fun DrawScope.drawHills() {
    drawRect(Brush.verticalGradient(listOf(Color.hsv(205f, 0.6f, 0.4f), Color.hsv(28f, 0.55f, 0.75f))))
    drawCircle(Color.hsv(40f, 0.3f, 0.95f), radius = size.height * 0.08f, center = Offset(size.width * 0.32f, size.height * 0.5f))
    listOf(0.62f to 0.32f, 0.76f to 0.2f).forEachIndexed { index, (top, brightness) ->
        val hill =
            Path().apply {
                moveTo(0f, size.height)
                lineTo(0f, size.height * (top + 0.1f * index))
                cubicTo(
                    size.width * 0.3f,
                    size.height * (top - 0.18f),
                    size.width * 0.6f,
                    size.height * (top + 0.2f),
                    size.width,
                    size.height * (top - 0.06f),
                )
                lineTo(size.width, size.height)
                close()
            }
        drawPath(hill, Color.hsv(220f, 0.4f, brightness))
    }
}
