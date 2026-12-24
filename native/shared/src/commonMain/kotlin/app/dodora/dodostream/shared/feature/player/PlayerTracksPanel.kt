package app.dodora.dodostream.shared.feature.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.dodora.dodostream.shared.feature.tracks.TracksKind
import app.dodora.dodostream.shared.feature.tracks.TracksPanel
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

/** Sound or subtitles of the video that plays. The add-ons are asked for theirs when those of the subtitles open. */
@Composable
internal fun PlayerTracksPanel(
    kind: TracksKind,
    modifier: Modifier = Modifier,
) {
    val session = koinInject<Playback>().current.collectAsStateWithLifecycle().value ?: return
    val tracks by session.tracks.collectAsStateWithLifecycle()
    val state by tracks.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    if (kind == TracksKind.Subtitles) LaunchedEffect(tracks) { tracks.watchAddons() }
    TracksPanel(
        kind = kind,
        state = state,
        onAudioChange = tracks::chooseAudio,
        onSubtitlesChange = tracks::chooseSubtitles,
        onDelayChange = tracks::changeDelay,
        onRetry = { addon -> scope.launch { tracks.retry(addon) } },
        modifier = modifier,
    )
}
