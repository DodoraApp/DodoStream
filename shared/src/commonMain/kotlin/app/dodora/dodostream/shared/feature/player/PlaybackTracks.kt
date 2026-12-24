package app.dodora.dodostream.shared.feature.player

import app.dodora.dodostream.core.data.request.RequestError
import app.dodora.dodostream.core.data.subtitles.SubtitleRequest
import app.dodora.dodostream.core.data.subtitles.allSubtitles
import app.dodora.dodostream.core.model.AddonId
import app.dodora.dodostream.core.model.TitleId
import app.dodora.dodostream.core.model.settings.PlaybackSettings
import app.dodora.dodostream.core.model.tracks.AudioTrack
import app.dodora.dodostream.core.model.tracks.PictureFit
import app.dodora.dodostream.core.model.tracks.RememberedTracks
import app.dodora.dodostream.core.model.tracks.StartSubtitles
import app.dodora.dodostream.core.model.tracks.SubtitleChoice
import app.dodora.dodostream.core.model.tracks.SubtitleOption
import app.dodora.dodostream.core.model.tracks.startAudio
import app.dodora.dodostream.core.model.tracks.startSubtitles
import app.dodora.dodostream.shared.feature.tracks.TracksState
import app.dodora.dodostream.shared.language.deviceLanguages
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Sound and subtitles of one video, and how its picture fits the screen: picks what to start with, carries out what
 * somebody chooses, and says which lines to show. Its [scope] ends with the video. Used on the main thread only.
 */
internal class PlaybackTracks(
    private val title: TitleId,
    private val engine: PlayerEngine,
    private val sources: TrackSources,
    private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow(TracksState())
    val state: StateFlow<TracksState> = _state.asStateFlow()

    private val _lines = MutableStateFlow(emptyList<String>())

    /** What to read at this moment. */
    val lines: StateFlow<List<String>> = _lines.asStateFlow()

    private val _picture = MutableStateFlow(PictureFit.Whole)
    val picture: StateFlow<PictureFit> = _picture.asStateFlow()

    private var remembered = RememberedTracks()
    private var settings = PlaybackSettings()

    /** Of the stream that is open. */
    private val request = MutableStateFlow<SubtitleRequest?>(null)
    private var streamJob: Job? = null

    /** Looks for the subtitles to start with, until some are found or somebody chooses. */
    private var startJob: Job? = null
    private var shownJob: Job? = null

    private val audioLanguages get() = settings.audioLanguages.ifEmpty(::deviceLanguages)

    /** Null if the profile wants none. */
    private val subtitleLanguages get() = settings.subtitleLanguages?.ifEmpty(::deviceLanguages)

    /** For the engine, which picks a first sound itself. */
    val wantedAudio: List<String> get() = (listOfNotNull(remembered.audio?.tag) + audioLanguages).distinct()

    /** Before the first stream opens. */
    suspend fun prepare() {
        remembered = sources.choices.remembered(title)
        _picture.value = remembered.picture
        settings = sources.settings.playback.first()
    }

    /** A stream opens as [id] of the engine. [withStream] are the subtitles its add-on sent along. */
    fun open(
        id: Int,
        request: SubtitleRequest,
        withStream: List<SubtitleOption>,
    ) {
        close()
        this.request.value = request
        _state.value =
            TracksState(
                subtitles = withStream,
                subtitleDelayMs = remembered.subtitleDelayMs,
                languages = (audioLanguages + subtitleLanguages.orEmpty()).distinct(),
            )
        engine.delaySubtitles(remembered.subtitleDelayMs)
        streamJob =
            scope.launch {
                var isStarted = false
                engine.tracks.collect { tracks ->
                    if (tracks?.id != id) return@collect
                    _state.update {
                        it.copy(audio = tracks.audio, audioKey = tracks.audioKey, subtitles = tracks.subtitles + withStream)
                    }
                    if (isStarted) return@collect
                    isStarted = true
                    startAudio(tracks.audio, remembered.audio, audioLanguages)?.let(::play)
                    startSubtitles()
                }
            }
    }

    fun close() {
        streamJob?.cancel()
        startJob?.cancel()
        shownJob?.cancel()
        _lines.value = emptyList()
    }

    /** Fills the list with what the add-ons have, as long as somebody looks at it. */
    suspend fun watchAddons() {
        request.collectLatest { request ->
            if (request != null) sources.subtitles.subtitles(request).collect { addons -> _state.update { it.copy(addons = addons) } }
        }
    }

    suspend fun retry(addon: AddonId) = request.value?.let { sources.subtitles.retry(it.video, addon) } ?: Unit

    fun chooseAudio(track: AudioTrack) {
        play(track)
        track.language?.let { language ->
            remembered = remembered.copy(audio = language)
            scope.launch { sources.choices.rememberAudio(title, language) }
        }
        // Whoever changes to a foreign sound needs the text, as long as nobody decided about it.
        if (remembered.subtitles == null) startSubtitles()
    }

    fun chooseSubtitles(option: SubtitleOption?) {
        startJob?.cancel()
        SubtitleChoice.of(option)?.let { choice ->
            remembered = remembered.copy(subtitles = choice)
            scope.launch { sources.choices.rememberSubtitles(title, choice) }
        }
        startJob = scope.launch { val _ = show(option) }
    }

    fun changeDelay(delayMs: Long) {
        remembered = remembered.copy(subtitleDelayMs = delayMs)
        _state.update { it.copy(subtitleDelayMs = delayMs) }
        engine.delaySubtitles(delayMs)
        scope.launch { sources.choices.rememberDelay(title, delayMs) }
    }

    fun changePicture(fit: PictureFit) {
        _picture.value = fit
        scope.launch { sources.choices.rememberPicture(title, fit) }
    }

    private fun play(track: AudioTrack) {
        if (track.key == _state.value.audioKey) return
        engine.selectAudio(track.key)
        _state.update { it.copy(audioKey = track.key) }
    }

    private fun startSubtitles() {
        startJob?.cancel()
        startJob =
            scope.launch {
                // A file that cannot be loaded is no answer, so the next best one follows.
                while (true) {
                    val option = findSubtitles()
                    if (show(option)) break
                }
            }
    }

    private suspend fun findSubtitles(): SubtitleOption? {
        if (subtitleLanguages == null && remembered.subtitles == null) return null
        decide(isComplete = false).let { if (it != StartSubtitles.AskAddons) return it.option }
        var decision: StartSubtitles = StartSubtitles.Off
        val _ =
            sources.subtitles.subtitles(request.value ?: return null).first { addons ->
                _state.update { it.copy(addons = addons) }
                decision = decide(isComplete = addons.all { it.answer.settled })
                decision != StartSubtitles.AskAddons
            }
        return decision.option
    }

    private fun decide(isComplete: Boolean): StartSubtitles {
        val state = _state.value
        return startSubtitles(
            options = allSubtitles(state.subtitles, state.addons).filter { it.key !in state.failedSubtitles },
            audio = state.audio.find { it.key == state.audioKey },
            remembered = remembered.subtitles,
            languages = subtitleLanguages.orEmpty(),
            isComplete = isComplete,
        )
    }

    private val StartSubtitles.option get() = (this as? StartSubtitles.Show)?.option

    /** False if the file of [option] could not be loaded. */
    private suspend fun show(option: SubtitleOption?): Boolean {
        shownJob?.cancel()
        _lines.value = emptyList()
        _state.update { it.copy(subtitleKey = option?.key, failedSubtitles = it.failedSubtitles - setOfNotNull(option?.key)) }
        val source = option?.source
        engine.selectSubtitles(option?.key.takeIf { source == SubtitleOption.Source.File })
        when (source) {
            null -> {}

            SubtitleOption.Source.File -> {
                shownJob = scope.launch { engine.subtitleLines.collect { _lines.value = it } }
            }

            is SubtitleOption.Source.Addon -> {
                val timeline =
                    try {
                        sources.files.load(source.address, option.language)
                    } catch (_: RequestError) {
                        _state.update { it.copy(failedSubtitles = it.failedSubtitles + option.key) }
                        return false
                    }
                shownJob =
                    scope.launch {
                        while (true) {
                            _lines.value = timeline.linesAt(engine.positionMs, _state.value.subtitleDelayMs)
                            delay(LINE_MILLIS)
                        }
                    }
            }
        }
        return true
    }

    private companion object {
        /** Nobody sees a line come this much too late. */
        const val LINE_MILLIS = 50L
    }
}
