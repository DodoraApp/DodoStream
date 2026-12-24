package app.dodora.dodostream.shared.feature.downloads

import app.dodora.dodostream.core.data.download.Downloads
import app.dodora.dodostream.core.data.library.Undo
import app.dodora.dodostream.core.data.settings.SettingsStore
import app.dodora.dodostream.core.model.EpisodeKey
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.TitleId
import app.dodora.dodostream.core.model.download.AfterWatching
import app.dodora.dodostream.core.model.download.Download
import app.dodora.dodostream.core.model.download.DownloadId
import app.dodora.dodostream.core.model.download.DownloadState
import app.dodora.dodostream.shared.feature.player.Playback
import app.dodora.dodostream.shared.title.PlayTarget
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.update

/** What the app wants to know about downloads. It asks about each only once, and later the Library still shows it. */
internal class DownloadQuestions(
    private val downloads: Downloads,
    private val settings: SettingsStore,
    private val playback: Playback,
) {
    private val asked = MutableStateFlow(emptySet<Pair<TitleId, EpisodeKey>>())
    private val seen = mutableSetOf<ProfileId>()

    /** The episodes of one title that found no stream like the first choice. Waits until all of them have looked. */
    fun withoutStream(profile: ProfileId): Flow<List<Download>> =
        combine(downloads.downloads(profile), downloads.isSearching, asked) { all, isSearching, asked ->
            val open = all.filter { it.state == DownloadState.NeedsStream && it.title.id to it.episodeKey !in asked }
            if (isSearching) emptyList() else open.filter { it.title.id == open.first().title.id }
        }.onStart {
            // Those of an earlier day were asked about then.
            if (seen.add(profile)) answered(downloads.downloads(profile).first().filter { it.state == DownloadState.NeedsStream })
        }

    fun answered(about: List<Download>) = asked.update { it + about.map { one -> one.title.id to one.episodeKey } }

    /** Downloads that stop from now on and do not go on by themselves. */
    fun stopped(profile: ProfileId): Flow<List<Download>> =
        flow {
            var before: Set<DownloadId>? = null
            downloads.downloads(profile).collect { all ->
                val failed = all.filter { it.state == DownloadState.Failed }
                before?.let { known -> failed.filter { it.id !in known }.takeIf { it.isNotEmpty() }?.let { emit(it) } }
                before = failed.map { it.id }.toSet()
            }
        }

    /** Files of [profile] that were watched, and what to do with them. */
    fun watched(profile: ProfileId): Flow<Watched> =
        combine(playback.watchedDownloads, downloads.downloads(profile), settings.afterWatching) { targets, all, then ->
            val files = all.filter { file -> file.state == DownloadState.Done && targets.any { it.isOf(file) } }
            Watched(files, then)
        }

    suspend fun delete(files: List<Download>): Undo {
        keep(files)
        return downloads.remove(files.map { it.id })
    }

    fun keep(files: List<Download>) = playback.decided(playback.watchedDownloads.value.filter { target -> files.any { target.isOf(it) } })

    private fun PlayTarget.isOf(file: Download) = library == file.title.id && episode == file.episodeKey

    class Watched(
        val files: List<Download>,
        val then: AfterWatching,
    )
}
