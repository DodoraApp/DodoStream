package app.dodora.dodostream.core.data.settings

import app.cash.sqldelight.Query
import app.dodora.dodostream.core.data.db.UserStore
import app.dodora.dodostream.core.data.db.user.UserDatabase
import app.dodora.dodostream.core.data.platform.PlatformEnvironment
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
    private val environment: PlatformEnvironment,
) {
    private val stored: Flow<StoredSettings> =
        profiles.active.filterNotNull().flatMapLatest { profile ->
            store.observe { settingsOf(profile) }.map { it.toMap() }
        }

    val playback: Flow<PlaybackSettings> = stored.map { it.toPlaybackSettings() }.distinctUntilChanged()

    val subtitleStyle: Flow<SubtitleStyle> = stored.map { it.toSubtitleStyle() }.distinctUntilChanged()

    /** Whether the screen takes on the frame rate of the video. A fact about the TV, so it is the same for every profile. */
    val matchesFrameRate: Flow<Boolean> = deviceSwitch(MATCHES_FRAME_RATE, default = environment.isTelevision)

    /** Whether decoder and sound output of the TV pass the picture on between themselves. Some TVs need it, others fail with it. */
    val tunnelsVideo: Flow<Boolean> = deviceSwitch(TUNNELS_VIDEO)

    /** Whether introdb.app is asked when the intro of an episode plays, if the file does not say it. Off until somebody wants it. */
    val asksIntroDb: Flow<Boolean> = deviceSwitch(ASKS_INTRODB)

    /**
     * Whether AniSkip is asked when opening and ending of an anime play, and ARM which anime it is. Null until somebody
     * decides: then the player asks once.
     */
    val asksAniSkip: Flow<Boolean?> = deviceSetting(ASKS_ANISKIP).map { it?.toBooleanStrictOrNull() }.distinctUntilChanged()

    /**
     * Whether Trakt is asked about every title somebody opens, for ratings, film series and similar titles. It needs no
     * account. Null until somebody decides.
     */
    val asksTrakt: Flow<Boolean?> = deviceSetting(ASKS_TRAKT).map { it?.toBooleanStrictOrNull() }.distinctUntilChanged()

    /** What happens to a download once it was watched. It is about the space on the device. */
    val afterWatching: Flow<AfterWatching> = deviceSetting(AFTER_WATCHING).map { it.toAfterWatching() }.distinctUntilChanged()

    /** Whether downloads may also use a network that costs. A fact about the contract of the device. */
    val downloadsAnywhere: Flow<Boolean> = deviceSwitch(DOWNLOADS_ANYWHERE)

    suspend fun changePlayback(change: (PlaybackSettings) -> PlaybackSettings) = change { change(it.toPlaybackSettings()).toStored() }

    suspend fun changeSubtitleStyle(change: (SubtitleStyle) -> SubtitleStyle) = change { change(it.toSubtitleStyle()).toStored() }

    suspend fun setAfterWatching(choice: AfterWatching) = setDeviceSetting(AFTER_WATCHING, choice.stored())

    suspend fun setAsksIntroDb(asks: Boolean) = setDeviceSwitch(ASKS_INTRODB, asks)

    /** A no is stored as well, so that nobody is asked again. */
    suspend fun setAsksAniSkip(asks: Boolean) = setDeviceSetting(ASKS_ANISKIP, asks.toString())

    suspend fun setAsksTrakt(asks: Boolean) = setDeviceSetting(ASKS_TRAKT, asks.toString())

    suspend fun setDownloadsAnywhere(anywhere: Boolean) = setDeviceSwitch(DOWNLOADS_ANYWHERE, anywhere)

    suspend fun setMatchesFrameRate(matches: Boolean) = setDeviceSwitch(MATCHES_FRAME_RATE, matches, default = environment.isTelevision)

    suspend fun setTunnelsVideo(tunnels: Boolean) = setDeviceSwitch(TUNNELS_VIDEO, tunnels)

    private fun deviceSetting(name: String): Flow<String?> =
        store.observe { settingQueriesQueries.deviceSetting(name) }.map { it.firstOrNull() }

    private fun deviceSwitch(
        name: String,
        default: Boolean = false,
    ): Flow<Boolean> = deviceSetting(name).map { it.toSwitch(default) }.distinctUntilChanged()

    private suspend fun setDeviceSwitch(
        name: String,
        isOn: Boolean,
        default: Boolean = false,
    ) = setDeviceSetting(name, isOn.stored(default))

    private suspend fun setDeviceSetting(
        name: String,
        value: String?,
    ) = write {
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
        const val ASKS_INTRODB = "asks_introdb"
        const val ASKS_ANISKIP = "asks_aniskip"
        const val ASKS_TRAKT = "asks_trakt"
        const val AFTER_WATCHING = "after_watching"
        const val TUNNELS_VIDEO = "tunnels_video"
    }
}
