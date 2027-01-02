package app.dodora.dodostream.shared.feature.about

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.dodora.dodostream.core.data.download.Downloads
import app.dodora.dodostream.core.data.platform.PlatformEnvironment
import app.dodora.dodostream.core.data.platform.PlatformUi
import app.dodora.dodostream.core.data.sync.Connections
import app.dodora.dodostream.core.data.update.AppVersion
import app.dodora.dodostream.core.data.update.SeenNews
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.collection_nested
import app.dodora.dodostream.core.designsystem.resources.connections_title
import app.dodora.dodostream.core.designsystem.resources.downloads_title
import app.dodora.dodostream.core.designsystem.resources.extras_setting
import app.dodora.dodostream.core.designsystem.resources.home_edit
import app.dodora.dodostream.core.designsystem.resources.navigation_library
import app.dodora.dodostream.core.designsystem.resources.news_anime
import app.dodora.dodostream.core.designsystem.resources.news_anime_title
import app.dodora.dodostream.core.designsystem.resources.news_collections
import app.dodora.dodostream.core.designsystem.resources.news_connections
import app.dodora.dodostream.core.designsystem.resources.news_downloads
import app.dodora.dodostream.core.designsystem.resources.news_external
import app.dodora.dodostream.core.designsystem.resources.news_extras
import app.dodora.dodostream.core.designsystem.resources.news_home
import app.dodora.dodostream.core.designsystem.resources.news_launcher
import app.dodora.dodostream.core.designsystem.resources.news_launcher_title
import app.dodora.dodostream.core.designsystem.resources.news_levels
import app.dodora.dodostream.core.designsystem.resources.news_levels_title
import app.dodora.dodostream.core.designsystem.resources.news_library
import app.dodora.dodostream.core.designsystem.resources.news_next
import app.dodora.dodostream.core.designsystem.resources.news_next_title
import app.dodora.dodostream.core.designsystem.resources.news_picture_in_picture
import app.dodora.dodostream.core.designsystem.resources.news_profiles
import app.dodora.dodostream.core.designsystem.resources.news_remote
import app.dodora.dodostream.core.designsystem.resources.news_stream
import app.dodora.dodostream.core.designsystem.resources.news_stream_title
import app.dodora.dodostream.core.designsystem.resources.news_styled
import app.dodora.dodostream.core.designsystem.resources.news_styled_title
import app.dodora.dodostream.core.designsystem.resources.news_subtitles
import app.dodora.dodostream.core.designsystem.resources.player_open_external
import app.dodora.dodostream.core.designsystem.resources.player_picture_in_picture
import app.dodora.dodostream.core.designsystem.resources.profiles_title
import app.dodora.dodostream.core.designsystem.resources.remote_title
import app.dodora.dodostream.core.designsystem.resources.settings_subtitles_title
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import app.dodora.dodostream.shared.feature.downloads.offersDownloads
import app.dodora.dodostream.shared.launcher.LauncherRows
import com.composables.icons.lucide.Captions
import com.composables.icons.lucide.CircleUserRound
import com.composables.icons.lucide.Download
import com.composables.icons.lucide.ExternalLink
import com.composables.icons.lucide.FastForward
import com.composables.icons.lucide.House
import com.composables.icons.lucide.Layers
import com.composables.icons.lucide.Library
import com.composables.icons.lucide.Link
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Palette
import com.composables.icons.lucide.PictureInPicture2
import com.composables.icons.lucide.RefreshCw
import com.composables.icons.lucide.SkipForward
import com.composables.icons.lucide.Smartphone
import com.composables.icons.lucide.Star
import com.composables.icons.lucide.Sun
import com.composables.icons.lucide.Tv
import org.jetbrains.compose.resources.StringResource
import org.koin.compose.koinInject

/** One thing a version brought. */
internal enum class Novelty(
    val title: StringResource,
    val text: StringResource,
    val icon: ImageVector,
) {
    Launcher(Res.string.news_launcher_title, Res.string.news_launcher, Lucide.Tv),
    PictureInPicture(Res.string.player_picture_in_picture, Res.string.news_picture_in_picture, Lucide.PictureInPicture2),
    Levels(Res.string.news_levels_title, Res.string.news_levels, Lucide.Sun),
    Collections(Res.string.collection_nested, Res.string.news_collections, Lucide.Layers),
    ExternalPlayer(Res.string.player_open_external, Res.string.news_external, Lucide.ExternalLink),
    Extras(Res.string.extras_setting, Res.string.news_extras, Lucide.Star),
    StyledSubtitles(Res.string.news_styled_title, Res.string.news_styled, Lucide.Palette),
    Anime(Res.string.news_anime_title, Res.string.news_anime, Lucide.FastForward),
    Home(Res.string.home_edit, Res.string.news_home, Lucide.House),
    NextEpisode(Res.string.news_next_title, Res.string.news_next, Lucide.SkipForward),
    NextStream(Res.string.news_stream_title, Res.string.news_stream, Lucide.RefreshCw),
    Subtitles(Res.string.settings_subtitles_title, Res.string.news_subtitles, Lucide.Captions),
    Library(Res.string.navigation_library, Res.string.news_library, Lucide.Library),
    Services(Res.string.connections_title, Res.string.news_connections, Lucide.Link),
    Downloads(Res.string.downloads_title, Res.string.news_downloads, Lucide.Download),
    Remote(Res.string.remote_title, Res.string.news_remote, Lucide.Smartphone),
    Profiles(Res.string.profiles_title, Res.string.news_profiles, Lucide.CircleUserRound),
}

/** What a minor or major version brought, the most important first. A patch has no news. */
internal data class VersionNews(
    val version: AppVersion,
    val novelties: List<Novelty>,
) {
    /** Without the patch, which says nothing here. */
    val name: String get() = "${version.major}.${version.minor}"
}

/** The newest version first. */
internal val AllNews =
    listOf(
        VersionNews(
            AppVersion(1, 3, 0),
            listOf(
                Novelty.Launcher,
                Novelty.PictureInPicture,
                Novelty.Levels,
                Novelty.Collections,
                Novelty.ExternalPlayer,
            ),
        ),
        VersionNews(AppVersion(1, 2, 0), listOf(Novelty.Extras)),
        VersionNews(AppVersion(1, 1, 0), listOf(Novelty.StyledSubtitles, Novelty.Anime)),
        VersionNews(
            AppVersion(1, 0, 0),
            listOf(
                Novelty.Home,
                Novelty.NextEpisode,
                Novelty.NextStream,
                Novelty.Subtitles,
                Novelty.Library,
                Novelty.Services,
                Novelty.Downloads,
                Novelty.Remote,
                Novelty.Profiles,
            ),
        ),
    )

/** The news up to the version that runs, without what this device or build does not offer. */
@Composable
internal fun rememberNews(): List<VersionNews> {
    val current = koinInject<SeenNews>().current
    val missing = missingHere()
    return AllNews
        .filter { it.version <= current }
        .map { it.copy(novelties = it.novelties - missing) }
        .filter { it.novelties.isNotEmpty() }
}

/** Whether a version brought something here that nobody has looked at. Until that is read, there is nothing. */
@Composable
internal fun hasUnseenNews(): Boolean {
    val seenNews = koinInject<SeenNews>()
    val upTo by seenNews.upTo.collectAsStateWithLifecycle(seenNews.current)
    return rememberNews().any { it.version > upTo }
}

@Composable
private fun missingHere(): Set<Novelty> {
    val hasLauncher = koinInject<LauncherRows>().isSupported
    val hasSmallWindow = koinInject<PlatformUi>().smallWindow.isAvailable()
    val hasTrakt = koinInject<PlatformEnvironment>().traktClientId != null
    val hasServices = koinInject<Connections>().services.isNotEmpty()
    // Downloads are for a device with a touchscreen that is no TV, and so are swipes.
    val hasSwipes = koinInject<Downloads>().isSupported
    val hasDownloads = offersDownloads()
    val hasRemote = DodoTheme.windowSizeClass.usesNavRail
    return buildSet {
        if (!hasLauncher) add(Novelty.Launcher)
        if (!hasSmallWindow) add(Novelty.PictureInPicture)
        if (!hasSwipes) add(Novelty.Levels)
        if (!hasTrakt) add(Novelty.Extras)
        if (!hasServices) add(Novelty.Services)
        if (!hasDownloads) add(Novelty.Downloads)
        if (!hasRemote) add(Novelty.Remote)
    }
}
