package app.dodora.dodostream.shared.navigation

import androidx.navigation3.runtime.NavKey
import androidx.savedstate.serialization.SavedStateConfiguration
import app.dodora.dodostream.core.model.sync.TrackingService
import app.dodora.dodostream.shared.feature.catalog.CatalogSource
import app.dodora.dodostream.shared.feature.player.ChosenStream
import app.dodora.dodostream.shared.feature.tracks.TracksKind
import app.dodora.dodostream.shared.title.PlayTarget
import app.dodora.dodostream.shared.title.ShownTitle
import kotlinx.serialization.Serializable
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import kotlinx.serialization.modules.subclass

/** A route shown as a panel over the page it was opened from. */
interface ShownAsPanel : NavKey

/** Root which hosts the adaptive chrome and switches between the destinations in place. */
@Serializable
data object TabsRoute : NavKey

/**
 * A neutral pushed screen opened from the gallery. It exists only to validate Nav3 transitions and focus restoration
 * (Back returns focus to the control that opened it); it carries no product content.
 */
@Serializable
data object GalleryPushedRoute : NavKey

/** A neutral panel opened from the gallery, shown over its origin. It exists only to validate [PanelSceneStrategy]. */
@Serializable
data object GalleryPanelRoute : ShownAsPanel

/** The first page of the setup, which has its own back stack until there is a profile. */
@Serializable
data object SetupNameRoute : NavKey

/** The second page of the setup. The profile exists only after it, so the answers of the first page travel along. */
@Serializable
data class SetupAddonRoute(
    val name: String,
    val avatar: String,
) : NavKey

/** The switcher behind the avatar, a panel over the tabs. */
@Serializable
data object ProfilesRoute : ShownAsPanel

@Serializable
data object NewProfileRoute : NavKey

/** The second page of a new profile. The profile exists only after it, so the answers of the first page travel along. */
@Serializable
data class NewProfileAddonsRoute(
    val name: String,
    val avatar: String,
) : NavKey

@Serializable
data object AddonsRoute : NavKey

/** The page of whoever is watching, in the settings. */
@Serializable
data object ProfileSettingsRoute : NavKey

@Serializable
data object EditProfileRoute : NavKey

@Serializable
data object PlaybackSettingsRoute : NavKey

/** Playback on this device, whoever watches. */
@Serializable
data object DevicePlaybackRoute : NavKey

/** The services this device asks without an account. */
@Serializable
data object OnlineServicesRoute : NavKey

/** Only on a device that offers downloads. */
@Serializable
data object DownloadSettingsRoute : NavKey

@Serializable
data object ConnectionsRoute : NavKey

/** One connected service, by its [TrackingService.key]. */
@Serializable
internal data class ConnectionRoute(
    val service: String,
) : NavKey

/** The code that lets a phone set up this device. */
@Serializable
data object RemoteRoute : NavKey

@Serializable
data object AboutRoute : NavKey

/** What came with the last versions. */
@Serializable
data object NewsRoute : NavKey

/** What to do about a problem: write it on GitHub, and hand over the log. */
@Serializable
data object ReportProblemRoute : NavKey

@Serializable
data object LicensesRoute : NavKey

@Serializable
data object SubtitleSettingsRoute : NavKey

/** The page of one title. What the card knew travels along, so the page has something to show at once. */
@Serializable
internal data class DetailsRoute(
    val title: ShownTitle,
    /** The episode a link asked for. */
    val videoId: String? = null,
) : NavKey

/** The parts of a collection. */
@Serializable
internal data class CollectionRoute(
    val title: ShownTitle,
) : NavKey

/** The results for [text], over the page that asked for them. */
@Serializable
internal data class SearchRoute(
    val text: String,
) : NavKey

/** Everything of one catalog or collection part. [title] is what its row was called. */
@Serializable
internal data class CatalogRoute(
    val title: String,
    val source: CatalogSource,
) : NavKey

/** All rows of Home, also the hidden ones. */
@Serializable
internal data object EditHomeRoute : NavKey

/** Another name for the row [key] of Home, a panel over the page it was opened from. [name] is what it is called now. */
@Serializable
internal data class RenameRowRoute(
    val key: String,
    val addon: Long?,
    val name: String,
    val originalName: String,
) : ShownAsPanel

/** The titles somebody took out of Continue Watching, a panel over Home or the page that arranges it. */
@Serializable
internal data object RemovedTitlesRoute : ShownAsPanel

/** The streams of one video, a panel over the page that asked for them. */
@Serializable
internal data class StreamsRoute(
    val target: PlayTarget,
) : ShownAsPanel

/** The streams of one video to download, and the episodes that follow the choice. */
@Serializable
internal data class DownloadRoute(
    val target: PlayTarget,
    val others: List<String> = emptyList(),
) : ShownAsPanel

/** Sound or subtitles of what plays, a panel over the player. */
@Serializable
internal data class TracksRoute(
    val kind: TracksKind,
) : ShownAsPanel

/** The episodes of what plays, a panel over the player. */
@Serializable
internal data object EpisodesRoute : ShownAsPanel

/** The player. Without a [chosen] stream it goes on with whatever played last. */
@Serializable
internal data class PlayerRoute(
    val target: PlayTarget,
    val chosen: ChosenStream? = null,
) : NavKey

/** Lets the back stack survive process death. Every route must be registered here. */
internal val RouteStateConfiguration =
    SavedStateConfiguration {
        serializersModule =
            SerializersModule {
                polymorphic(NavKey::class) {
                    subclass(TabsRoute::class)
                    subclass(GalleryPushedRoute::class)
                    subclass(GalleryPanelRoute::class)
                    subclass(SetupNameRoute::class)
                    subclass(SetupAddonRoute::class)
                    subclass(ProfilesRoute::class)
                    subclass(NewProfileRoute::class)
                    subclass(NewProfileAddonsRoute::class)
                    subclass(AddonsRoute::class)
                    subclass(ProfileSettingsRoute::class)
                    subclass(EditProfileRoute::class)
                    subclass(PlaybackSettingsRoute::class)
                    subclass(DevicePlaybackRoute::class)
                    subclass(OnlineServicesRoute::class)
                    subclass(DownloadSettingsRoute::class)
                    subclass(SubtitleSettingsRoute::class)
                    subclass(ConnectionsRoute::class)
                    subclass(ConnectionRoute::class)
                    subclass(RemoteRoute::class)
                    subclass(AboutRoute::class)
                    subclass(NewsRoute::class)
                    subclass(ReportProblemRoute::class)
                    subclass(LicensesRoute::class)
                    subclass(DetailsRoute::class)
                    subclass(CollectionRoute::class)
                    subclass(CatalogRoute::class)
                    subclass(SearchRoute::class)
                    subclass(EditHomeRoute::class)
                    subclass(RenameRowRoute::class)
                    subclass(RemovedTitlesRoute::class)
                    subclass(StreamsRoute::class)
                    subclass(DownloadRoute::class)
                    subclass(PlayerRoute::class)
                    subclass(TracksRoute::class)
                    subclass(EpisodesRoute::class)
                }
            }
    }
