package app.dodora.dodostream.core.data.settings

import app.cash.sqldelight.Query
import app.dodora.dodostream.core.data.db.UserStore
import app.dodora.dodostream.core.data.db.user.UserDatabase
import app.dodora.dodostream.core.data.profile.ProfileStore
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.download.AfterWatching
import app.dodora.dodostream.core.model.settings.PlaybackSettings
import app.dodora.dodostream.core.model.settings.SubtitleStyle
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/**
 * The settings of whoever is watching, and those of the device. Without a stored value everything has its default. The
 * flows of a profile say nothing while nobody is watching, and changes are then ignored.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SettingsStore(
    private val store: UserStore,
    private val profiles: ProfileStore,
) {
    private val stored: Flow<StoredSettings> =
        profiles.active.filterNotNull().flatMapLatest { profile ->
            store.observe { settingsOf(profile) }.map { it.toMap() }
        }

    val playback: Flow<PlaybackSettings> = stored.map { it.toPlaybackSettings() }.distinctUntilChanged()

    val subtitleStyle: Flow<SubtitleStyle> = stored.map { it.toSubtitleStyle() }.distinctUntilChanged()

    /** Whether the screen takes on the frame rate of the video. A fact about the TV, so it is the same for every profile. */
    val matchesFrameRate: Flow<Boolean> = deviceSwitch(MATCHES_FRAME_RATE)

    /** Whether decoder and sound output of the TV pass the picture on between themselves. Some TVs need it, others fail with it. */
    val tunnelsVideo: Flow<Boolean> = deviceSwitch(TUNNELS_VIDEO)

    /** What happens to a download once it was watched. */
    val afterWatching: Flow<AfterWatching> = stored.map { it.toAfterWatching() }.distinctUntilChanged()

    /** Whether downloads may also use a network that costs. A fact about the contract of the device. */
    val downloadsAnywhere: Flow<Boolean> = deviceSwitch(DOWNLOADS_ANYWHERE)

    suspend fun changePlayback(change: (PlaybackSettings) -> PlaybackSettings) = change { change(it.toPlaybackSettings()).toStored() }

    suspend fun changeSubtitleStyle(change: (SubtitleStyle) -> SubtitleStyle) = change { change(it.toSubtitleStyle()).toStored() }

    suspend fun setAfterWatching(choice: AfterWatching) = change { choice.toStored() }

    suspend fun setDownloadsAnywhere(anywhere: Boolean) = setDeviceSwitch(DOWNLOADS_ANYWHERE, anywhere)

    suspend fun setMatchesFrameRate(matches: Boolean) = setDeviceSwitch(MATCHES_FRAME_RATE, matches)

    suspend fun setTunnelsVideo(tunnels: Boolean) = setDeviceSwitch(TUNNELS_VIDEO, tunnels)

    private fun deviceSwitch(name: String): Flow<Boolean> =
        store
            .observe { settingQueriesQueries.deviceSetting(name) }
            .map { it.firstOrNull().toSwitch() }
            .distinctUntilChanged()

    private suspend fun setDeviceSwitch(
        name: String,
        isOn: Boolean,
    ) = write {
        val value = isOn.stored()
        if (value == null) settingQueriesQueries.deleteDeviceSetting(name) else settingQueriesQueries.setDeviceSetting(name, value)
    }

    /** Reads and writes in one transaction, so of two quick changes none is lost. */
    private suspend fun change(next: (StoredSettings) -> StoredSettings) {
        val profile =
            profiles.profiles.value
                ?.active
                ?.id ?: return
        write {
            next(settingsOf(profile).executeAsList().toMap()).forEach { (name, value) ->
                if (value == null) {
                    settingQueriesQueries.deleteProfileSetting(profile.value, name)
                } else {
                    settingQueriesQueries.setProfileSetting(profile.value, name, value)
                }
            }
        }
    }

    /** Leaving the page right after a press must not undo it. */
    private suspend fun write(block: UserDatabase.() -> Unit) = withContext(NonCancellable) { store.write(block) }

    private fun UserDatabase.settingsOf(profile: ProfileId): Query<Pair<String, String>> =
        settingQueriesQueries.profileSettings(profile.value) { name, value -> name to value }

    private companion object {
        const val MATCHES_FRAME_RATE = "matches_frame_rate"
        const val DOWNLOADS_ANYWHERE = "downloads_anywhere"
        const val TUNNELS_VIDEO = "tunnels_video"
    }
}
