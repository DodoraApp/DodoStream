package app.dodora.dodostream.shared.feature.player

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.dodora.dodostream.core.model.attempts.StreamFailure
import app.dodora.dodostream.core.model.chapters.ChapterMark
import app.dodora.dodostream.core.model.tracks.AudioTrack
import app.dodora.dodostream.core.model.tracks.PictureFit
import app.dodora.dodostream.core.model.tracks.PictureFormat
import app.dodora.dodostream.core.model.tracks.SubtitleOption
import kotlinx.coroutines.flow.StateFlow

/** One stream to open. [id] comes back in [PlayerState.id]. */
data class PlaybackRequest(
    val id: Int,
    val url: String,
    val title: String,
    val headers: Map<String, String> = emptyMap(),
    /** Null: the live edge, or wherever the stream begins. */
    val positionMs: Long? = null,
    /** ISO 639, the most wanted one first. Saves a change of the sound right after the start. */
    val audioLanguages: List<String> = emptyList(),
    /** Without the decoder of the device, which failed with this picture. */
    val decodesItself: Boolean = false,
    /** The screen takes on the frame rate of the video before it begins. */
    val matchesFrameRate: Boolean = false,
    /** Decoder and sound output keep picture and sound together by themselves, where the device can do that. */
    val isTunneled: Boolean = false,
) {
    /** Addresses and headers can contain personal keys, which must not reach a log. */
    override fun toString() = "PlaybackRequest($id)"
}

/** What changes only now and then. The position is in [PlayerClock], so that nothing around the bar follows it. */
data class PlayerState(
    /** The request this belongs to, or null while nothing is open. */
    val id: Int? = null,
    /** Stays true from the first picture on, or from the first sound of a stream without a picture. */
    val hasPicture: Boolean = false,
    /** False when paused, by the user or by the system. */
    val wantsToPlay: Boolean = true,
    val isBuffering: Boolean = false,
    val isLive: Boolean = false,
    val hasEnded: Boolean = false,
    val failure: StreamFailure? = null,
) {
    val isMoving: Boolean get() = hasPicture && wantsToPlay && !isBuffering && !hasEnded && failure == null
}

/** What is in the file that plays, without what this device cannot play. */
data class PlayerTracks(
    /** The request this belongs to. */
    val id: Int,
    val audio: List<AudioTrack> = emptyList(),
    /** The sound that plays. */
    val audioKey: String? = null,
    val subtitles: List<SubtitleOption> = emptyList(),
    val chapters: List<ChapterMark> = emptyList(),
)

data class PlayerClock(
    val positionMs: Long = 0,
    /** Null for live and while it is unknown. */
    val durationMs: Long? = null,
    val bufferedMs: Long = 0,
    /** Where the picture of a live stream would be now without a pause. Null if the stream cannot be sought. */
    val liveEdgeMs: Long? = null,
) {
    /** How far the picture is behind the live edge. */
    val behindMs: Long get() = liveEdgeMs?.let { (it - positionMs).coerceAtLeast(0) } ?: 0
}

/** Platform playback boundary: Media3 on Android, a simulated engine in desktop tests. Used on the main thread only. */
interface PlayerEngine {
    val state: StateFlow<PlayerState>
    val clock: StateFlow<PlayerClock>

    /** Null until it is known, and for sound only. */
    val picture: StateFlow<PictureFormat?>

    /** Grows with everything that arrives, whether or not it is enough for a picture. */
    val receivedBytes: Long

    /** Null until the file says what is in it. */
    val tracks: StateFlow<PlayerTracks?>

    /** The text of the chosen subtitles of the file. Subtitles that are pictures are drawn by [PlayerSurface]. */
    val subtitleLines: StateFlow<List<String>>

    /** The position at this moment, finer than [clock]. */
    val positionMs: Long

    /** For somebody who looks at it right now. Counts the received bits since the call before. */
    fun statistics(): PlaybackStatistics

    /** Draws [overPicture] in exactly the area of the picture that can be seen. */
    @Composable
    fun PlayerSurface(
        modifier: Modifier,
        fit: PictureFit,
        overPicture: @Composable () -> Unit,
    )

    /** Opens a stream and plays it as soon as possible, instead of whatever was open. */
    fun open(request: PlaybackRequest)

    /** Closes the stream; the engine can open another one. */
    fun close()

    fun play()

    fun pause()

    fun seekTo(positionMs: Long)

    /** To the live edge, without starting to play. */
    fun seekToLive()

    /** Every stream starts with sound the engine picks itself and without subtitles. */
    fun selectAudio(key: String)

    /** The key of an option from [PlayerTracks.subtitles], or null for none. */
    fun selectSubtitles(key: String?)

    /** For the subtitles of the file. Positive: they come later. */
    fun delaySubtitles(delayMs: Long)

    fun release()
}

fun interface PlayerEngineFactory {
    fun create(): PlayerEngine
}
