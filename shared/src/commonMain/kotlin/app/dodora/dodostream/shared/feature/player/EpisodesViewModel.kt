package app.dodora.dodostream.shared.feature.player

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.dodora.dodostream.core.data.library.JournalRepository
import app.dodora.dodostream.core.model.EpisodeKey
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.library.EpisodeState
import app.dodora.dodostream.shared.title.playTarget
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** [numbers] in the order of the list; null stands for episodes without a season. */
@Immutable
internal data class EpisodesState(
    val numbers: List<Int?>,
    val selected: Int?,
    val episodes: List<EpisodeState>,
    val playing: EpisodeKey,
    /** For an episode without a picture of its own. */
    val backdropUrl: String?,
)

/** The episodes of the series that plays. They come from the library, so nobody is asked for them. */
internal class EpisodesViewModel(
    private val profile: ProfileId,
    private val playback: Playback,
    private val journal: JournalRepository,
    private val nowMillis: () -> Long,
) : ViewModel() {
    /** A season somebody chose, also the one without a number. */
    private data class Season(
        val number: Int?,
    )

    private val chosen = MutableStateFlow<Season?>(null)

    /** Null until the library has answered. */
    val state: StateFlow<EpisodesState?> = episodes().stateIn(viewModelScope, SharingStarted.WhileSubscribed(KEEP_MILLIS), null)

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun episodes(): Flow<EpisodesState> =
        playback.current
            .filterNotNull()
            .flatMapLatest { it.state }
            .map { it.target }
            .distinctUntilChanged()
            .flatMapLatest { target ->
                combine(journal.journal(profile, target.library), chosen, ::Pair).flatMapLatest { (known, chosen) ->
                    val playing = known.episodes.find { it.key == target.episode } ?: known.episodes.firstOrNull()
                    val season = if (chosen == null) playing?.season else chosen.number
                    journal.season(target.library, season).map { episodes ->
                        EpisodesState(
                            known.episodes.map { it.season }.distinct(),
                            season,
                            episodes,
                            target.episode,
                            target.title.backdropUrl,
                        )
                    }
                }
            }

    /** For release days in words. */
    val now: Long get() = nowMillis()

    fun chooseSeason(number: Int?) {
        chosen.value = Season(number)
    }

    /** Goes on with [episode] in the same player. The one that plays simply goes on. */
    fun play(episode: EpisodeState) {
        val session = playback.current.value ?: return
        val playing = session.state.value.target
        session.playEpisode(playTarget(playing.title, playing.library, defaultVideoId = null, episode.episode))
    }

    private companion object {
        /** A turn of the device reads nothing again. */
        const val KEEP_MILLIS = 5_000L
    }
}
