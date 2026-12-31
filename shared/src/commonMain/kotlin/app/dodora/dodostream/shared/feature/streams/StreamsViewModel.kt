package app.dodora.dodostream.shared.feature.streams

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.dodora.dodostream.core.data.addons.AddonStore
import app.dodora.dodostream.core.data.streams.StreamStore
import app.dodora.dodostream.core.data.streams.VideoRequest
import app.dodora.dodostream.core.model.AddonId
import app.dodora.dodostream.core.model.AddonNeed
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.meets
import app.dodora.dodostream.core.model.streams.StreamFilter
import app.dodora.dodostream.shared.feature.player.Playback
import app.dodora.dodostream.shared.title.PlayTarget
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** The streams of [target] for [profile]. */
internal class StreamsViewModel(
    profile: ProfileId,
    val target: PlayTarget,
    private val streams: StreamStore,
    playback: Playback,
    addons: AddonStore,
    private val nowMillis: () -> Long,
) : ViewModel() {
    private val video = VideoRequest(profile, target.title.type, target.videoId)

    private val failed = playback.failed(target).keys

    val state: StateFlow<StreamsState> =
        combine(
            streams.streams(video),
            streams.filter(target.library),
            flow { emit(streams.remembered(target.library, target.episode).forVideo?.stream?.key) },
            addons.addons(profile).map { used -> used.any { it.manifest.meets(AddonNeed.Streams) } },
        ) { sections, filter, lastUsed, hasStreamAddon ->
            streamsState(sections, filter, lastUsed, nowMillis(), failed).copy(hasStreamAddon = hasStreamAddon)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(KEEP_MILLIS), StreamsState())

    /** Stays for the whole series. */
    fun setFilter(filter: StreamFilter) {
        viewModelScope.launch { streams.setFilter(target.library, filter) }
    }

    fun retry(addon: AddonId) {
        viewModelScope.launch { streams.retry(video, addon) }
    }

    private companion object {
        const val KEEP_MILLIS = 5_000L
    }
}
