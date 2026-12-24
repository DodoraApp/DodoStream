package app.dodora.dodostream.shared.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.dodora.dodostream.core.data.settings.SettingsStore
import app.dodora.dodostream.core.designsystem.component.DodoSwitchRow
import app.dodora.dodostream.core.designsystem.component.DodoValueRow
import app.dodora.dodostream.core.designsystem.focus.screenFocus
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.settings_playback_audio
import app.dodora.dodostream.core.designsystem.resources.settings_playback_device_language
import app.dodora.dodostream.core.designsystem.resources.settings_playback_first_stream
import app.dodora.dodostream.core.designsystem.resources.settings_playback_frame_rate
import app.dodora.dodostream.core.designsystem.resources.settings_playback_frame_rate_about
import app.dodora.dodostream.core.designsystem.resources.settings_playback_introdb
import app.dodora.dodostream.core.designsystem.resources.settings_playback_introdb_about
import app.dodora.dodostream.core.designsystem.resources.settings_playback_off
import app.dodora.dodostream.core.designsystem.resources.settings_playback_subtitles
import app.dodora.dodostream.core.designsystem.resources.settings_playback_title
import app.dodora.dodostream.core.designsystem.resources.settings_playback_tunnel
import app.dodora.dodostream.core.designsystem.resources.settings_playback_tunnel_about
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.shared.language.languageName
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

private enum class LanguageChoice { Audio, Subtitles }

/** How films start and in which languages. Every press applies at once. */
@Composable
internal fun PlaybackPage(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val store = koinInject<SettingsStore>()
    val scope = rememberCoroutineScope()
    val stored by store.playback.collectAsStateWithLifecycle(null)
    val matchesFrameRate by store.matchesFrameRate.collectAsStateWithLifecycle(null)
    val tunnelsVideo by store.tunnelsVideo.collectAsStateWithLifecycle(null)
    val settings = stored ?: return
    val matches = matchesFrameRate ?: return
    val tunnels = tunnelsVideo ?: return
    var choosing by rememberSaveable { mutableStateOf<LanguageChoice?>(null) }
    SettingsPage(stringResource(Res.string.settings_playback_title), onBack, modifier.testTag("settings-playback-page")) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = DodoDimens.spacing.m),
            verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.s),
        ) {
            DodoSwitchRow(
                title = stringResource(Res.string.settings_playback_first_stream),
                checked = settings.startsFirstStream,
                onCheckedChange = { starts -> scope.launch { store.changePlayback { it.copy(startsFirstStream = starts) } } },
                modifier = Modifier.screenFocus("first-stream", initial = true).testTag("playback-first-stream"),
            )
            DodoValueRow(
                title = stringResource(Res.string.settings_playback_audio),
                description = settings.audioLanguages.summary(),
                onClick = { choosing = LanguageChoice.Audio },
                modifier = Modifier.screenFocus("audio").testTag("playback-audio"),
            )
            DodoValueRow(
                title = stringResource(Res.string.settings_playback_subtitles),
                description = settings.subtitleLanguages.summary(),
                onClick = { choosing = LanguageChoice.Subtitles },
                modifier = Modifier.screenFocus("subtitles").testTag("playback-subtitles"),
            )
            DodoSwitchRow(
                title = stringResource(Res.string.settings_playback_frame_rate),
                description = stringResource(Res.string.settings_playback_frame_rate_about),
                checked = matches,
                onCheckedChange = { scope.launch { store.setMatchesFrameRate(it) } },
                modifier = Modifier.screenFocus("frame-rate").testTag("playback-frame-rate"),
            )
            DodoSwitchRow(
                title = stringResource(Res.string.settings_playback_tunnel),
                description = stringResource(Res.string.settings_playback_tunnel_about),
                checked = tunnels,
                onCheckedChange = { scope.launch { store.setTunnelsVideo(it) } },
                modifier = Modifier.screenFocus("tunnel").testTag("playback-tunnel"),
            )
            DodoSwitchRow(
                title = stringResource(Res.string.settings_playback_introdb),
                description = stringResource(Res.string.settings_playback_introdb_about),
                checked = settings.asksIntroDb,
                onCheckedChange = { asks -> scope.launch { store.changePlayback { it.copy(asksIntroDb = asks) } } },
                modifier = Modifier.screenFocus("introdb").testTag("playback-introdb"),
            )
        }
    }
    when (choosing) {
        LanguageChoice.Audio -> {
            LanguagesPanel(
                title = stringResource(Res.string.settings_playback_audio),
                chosen = settings.audioLanguages,
                canBeOff = false,
                onChange = { change ->
                    scope.launch { store.changePlayback { it.copy(audioLanguages = change(it.audioLanguages).orEmpty()) } }
                },
                onClose = { choosing = null },
            )
        }

        LanguageChoice.Subtitles -> {
            LanguagesPanel(
                title = stringResource(Res.string.settings_playback_subtitles),
                chosen = settings.subtitleLanguages,
                canBeOff = true,
                onChange = { change ->
                    scope.launch { store.changePlayback { it.copy(subtitleLanguages = change(it.subtitleLanguages)) } }
                },
                onClose = { choosing = null },
            )
        }

        null -> {}
    }
}

@Composable
private fun List<String>?.summary(): String =
    when {
        this == null -> stringResource(Res.string.settings_playback_off)
        isEmpty() -> stringResource(Res.string.settings_playback_device_language)
        else -> joinToString { languageName(it) }
    }
