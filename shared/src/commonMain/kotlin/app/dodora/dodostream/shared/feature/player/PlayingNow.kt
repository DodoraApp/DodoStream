package app.dodora.dodostream.shared.feature.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.dodora.dodostream.core.data.subtitles.allSubtitles
import app.dodora.dodostream.core.designsystem.component.DodoPlayerBadge
import app.dodora.dodostream.core.designsystem.component.DodoPlayerControlsState
import app.dodora.dodostream.core.designsystem.component.DodoPlayerStartInfo
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.player_subtitles_in
import app.dodora.dodostream.core.model.attempts.AttemptPhase
import app.dodora.dodostream.core.model.tracks.AudioTrack
import app.dodora.dodostream.core.model.tracks.PictureFormat
import app.dodora.dodostream.core.model.tracks.TrackLanguage
import app.dodora.dodostream.shared.feature.tracks.TracksState
import app.dodora.dodostream.shared.feature.tracks.channelsText
import app.dodora.dodostream.shared.language.languageName
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.jetbrains.compose.resources.stringResource

/** The picture, sound and subtitles in use, as far as they are known. */
@Immutable
internal data class PlayingNow(
    val picture: PictureFormat? = null,
    /** The sound that plays. */
    val audio: AudioTrack? = null,
    /** How many sounds there are to choose from. */
    val sounds: Int = 0,
    /** Null without subtitles. */
    val subtitles: TrackLanguage? = null,
)

private fun TracksState.playing() =
    PlayingNow(
        audio = audio.find { it.key == audioKey },
        sounds = audio.size,
        subtitles =
            subtitleKey
                ?.takeIf { it !in failedSubtitles }
                ?.let { key -> allSubtitles(subtitles, addons).find { it.key == key }?.language },
    )

/** Changes only with what it says, not with the time. */
@Composable
internal fun rememberPlaying(session: PlaybackSession): PlayingNow {
    val tracks by session.tracks.collectAsStateWithLifecycle()
    val chosen by
        remember(tracks) { tracks.state.map { it.playing() }.distinctUntilChanged() }
            .collectAsStateWithLifecycle(tracks.state.value.playing())
    val picture by session.engine.picture.collectAsStateWithLifecycle()
    return chosen.copy(picture = picture)
}

/** Picture and sound in one line. Without a button for the sound, its language stands here. */
@Composable
internal fun PlayingNow.qualityLine(): String? =
    listOfNotNull(picture?.resolution, picture?.range?.label, if (sounds == 1) soundText() else channelsText(audio?.channels))
        .joinToString(" · ")
        .ifEmpty { null }

@Composable
private fun PlayingNow.soundText(): String? =
    listOfNotNull(audio?.language?.let { languageName(it.tag) }, channelsText(audio?.channels))
        .joinToString(" ")
        .ifEmpty { null }

internal fun TrackLanguage.badge() = DodoPlayerBadge(code.uppercase(), languageName(tag))

/**
 * Says once for each stream what somebody got, after its first picture. Using the controls ends it for good, also before
 * it was there.
 */
@Composable
internal fun StartInfo(
    session: PlaybackSession,
    state: SessionState,
    controls: DodoPlayerControlsState,
    playing: PlayingNow,
    modifier: Modifier = Modifier,
) {
    val stream = (state.phase as? AttemptPhase.Playing)?.stream ?: return
    val video = state.target.videoId
    var isShown by remember(session, video, stream) { mutableStateOf(false) }
    val inputModes = rememberUpdatedState(LocalInputModeManager.current)
    LaunchedEffect(session, video, stream) {
        val before = controls.uses
        val used = snapshotFlow { controls.isVisible || controls.uses != before }
        val ready = combine(session.engine.state, session.engine.tracks) { player, tracks -> player.hasPicture && tracks?.id == player.id }
        val isUsed = combine(used, ready, ::Pair).first { (isUsed, isReady) -> isUsed || isReady }.first
        if (!session.takeStartInfo() || isUsed || inputModes.value.inputMode != InputMode.Touch) return@LaunchedEffect
        isShown = true
        val _ = used.first { it }
        isShown = false
    }
    if (!isShown) return
    DodoPlayerStartInfo(
        headline = listOfNotNull(playing.picture?.resolution, playing.picture?.range?.label),
        details =
            listOfNotNull(
                playing.soundText(),
                playing.subtitles?.let { stringResource(Res.string.player_subtitles_in, languageName(it.tag)) },
            ),
        onFinish = { isShown = false },
        modifier = modifier,
    )
}
