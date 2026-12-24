package app.dodora.dodostream.shared.feature.player

import app.dodora.dodostream.core.data.settings.SettingsStore
import app.dodora.dodostream.core.data.subtitles.SubtitleFiles
import app.dodora.dodostream.core.data.subtitles.SubtitleStore
import app.dodora.dodostream.core.data.tracks.TrackChoiceStore

/** Where sound and subtitles beyond the file come from, and what somebody wants of them. */
internal class TrackSources(
    val subtitles: SubtitleStore,
    val files: SubtitleFiles,
    val choices: TrackChoiceStore,
    val settings: SettingsStore,
)
