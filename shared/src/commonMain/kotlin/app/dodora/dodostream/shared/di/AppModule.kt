package app.dodora.dodostream.shared.di

import app.dodora.dodostream.core.data.addons.AddonLinks
import app.dodora.dodostream.core.data.addons.AddonStore
import app.dodora.dodostream.core.data.cache.ResponseCache
import app.dodora.dodostream.core.data.catalog.CatalogStore
import app.dodora.dodostream.core.data.catalog.CollectionStore
import app.dodora.dodostream.core.data.catalog.DetailsStore
import app.dodora.dodostream.core.data.db.DatabaseDrivers
import app.dodora.dodostream.core.data.db.UserStore
import app.dodora.dodostream.core.data.download.DownloadHost
import app.dodora.dodostream.core.data.download.Downloads
import app.dodora.dodostream.core.data.home.HomeLayoutStore
import app.dodora.dodostream.core.data.intro.AniSkipStore
import app.dodora.dodostream.core.data.intro.IntroStore
import app.dodora.dodostream.core.data.legacy.LegacyStorage
import app.dodora.dodostream.core.data.legacy.LegacyTakeover
import app.dodora.dodostream.core.data.library.Filling
import app.dodora.dodostream.core.data.library.JournalRepository
import app.dodora.dodostream.core.data.library.JournalStore
import app.dodora.dodostream.core.data.library.ListRepository
import app.dodora.dodostream.core.data.library.ListStore
import app.dodora.dodostream.core.data.library.TitleRepository
import app.dodora.dodostream.core.data.library.TitleStore
import app.dodora.dodostream.core.data.log.BugLog
import app.dodora.dodostream.core.data.platform.Connectivity
import app.dodora.dodostream.core.data.platform.PlatformEnvironment
import app.dodora.dodostream.core.data.platform.PlatformUi
import app.dodora.dodostream.core.data.playback.PlaybackReporter
import app.dodora.dodostream.core.data.profile.ProfileStore
import app.dodora.dodostream.core.data.remote.RemoteAccess
import app.dodora.dodostream.core.data.remote.RemoteServer
import app.dodora.dodostream.core.data.request.RequestLayer
import app.dodora.dodostream.core.data.search.SearchStore
import app.dodora.dodostream.core.data.settings.SettingsStore
import app.dodora.dodostream.core.data.start.StartSettingsRepository
import app.dodora.dodostream.core.data.streams.StreamStore
import app.dodora.dodostream.core.data.stremio.StremioClient
import app.dodora.dodostream.core.data.subtitles.SubtitleFiles
import app.dodora.dodostream.core.data.subtitles.SubtitleStore
import app.dodora.dodostream.core.data.sync.SecretBox
import app.dodora.dodostream.core.data.sync.ServiceReporter
import app.dodora.dodostream.core.data.sync.TokenVault
import app.dodora.dodostream.core.data.sync.connections
import app.dodora.dodostream.core.data.tracks.TrackChoiceStore
import app.dodora.dodostream.core.data.trakt.TraktTitleStore
import app.dodora.dodostream.core.data.update.AppInstaller
import app.dodora.dodostream.core.data.update.AppUpdates
import app.dodora.dodostream.core.data.update.SeenNews
import app.dodora.dodostream.core.data.update.UpdateReminder
import app.dodora.dodostream.core.designsystem.component.AnimatedPictures
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.shared.feature.about.Licenses
import app.dodora.dodostream.shared.feature.about.NO_LIBRARIES
import app.dodora.dodostream.shared.feature.catalog.CatalogSource
import app.dodora.dodostream.shared.feature.catalog.CatalogViewModel
import app.dodora.dodostream.shared.feature.collection.CollectionViewModel
import app.dodora.dodostream.shared.feature.connections.ConnectionsViewModel
import app.dodora.dodostream.shared.feature.details.DetailsViewModel
import app.dodora.dodostream.shared.feature.downloads.DownloadQuestions
import app.dodora.dodostream.shared.feature.home.EditHomeViewModel
import app.dodora.dodostream.shared.feature.home.HomeViewModel
import app.dodora.dodostream.shared.feature.home.RemovedTitlesViewModel
import app.dodora.dodostream.shared.feature.library.DownloadsViewModel
import app.dodora.dodostream.shared.feature.library.HistoryViewModel
import app.dodora.dodostream.shared.feature.library.MyListViewModel
import app.dodora.dodostream.shared.feature.player.ChosenStream
import app.dodora.dodostream.shared.feature.player.EpisodesViewModel
import app.dodora.dodostream.shared.feature.player.Playback
import app.dodora.dodostream.shared.feature.player.PlaybackTimes
import app.dodora.dodostream.shared.feature.player.PlayerEngineFactory
import app.dodora.dodostream.shared.feature.player.PlayerViewModel
import app.dodora.dodostream.shared.feature.player.TrackSources
import app.dodora.dodostream.shared.feature.player.VideoWindow
import app.dodora.dodostream.shared.feature.remote.RemoteAddons
import app.dodora.dodostream.shared.feature.remote.RemoteName
import app.dodora.dodostream.shared.feature.remote.RemotePageContent
import app.dodora.dodostream.shared.feature.remote.RemoteProfiles
import app.dodora.dodostream.shared.feature.search.SearchViewModel
import app.dodora.dodostream.shared.feature.streams.StreamsViewModel
import app.dodora.dodostream.shared.language.isBrazilianDevice
import app.dodora.dodostream.shared.launcher.LauncherHost
import app.dodora.dodostream.shared.launcher.LauncherLinks
import app.dodora.dodostream.shared.launcher.LauncherRows
import app.dodora.dodostream.shared.message.AppMessages
import app.dodora.dodostream.shared.title.MyListTitles
import app.dodora.dodostream.shared.title.PlayTarget
import app.dodora.dodostream.shared.title.ShownTitle
import io.ktor.client.HttpClient
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import okio.Path
import org.koin.dsl.module
import org.koin.dsl.onClose
import kotlin.random.Random
import kotlin.time.TimeSource

/** Koin graph shared by Android and headless tests. */
fun appModule(
    environment: PlatformEnvironment,
    bugLog: BugLog,
    platformUi: PlatformUi,
    connectivity: Connectivity,
    httpClient: HttpClient,
    startSettings: StartSettingsRepository,
    databaseDrivers: DatabaseDrivers,
    userStore: UserStore,
    legacyStorage: LegacyStorage,
    playerEngineFactory: PlayerEngineFactory,
    installer: AppInstaller,
    downloadHost: DownloadHost,
    launcherHost: LauncherHost,
    /** Keeps the sign-ins to Trakt and Simkl, in files in [accounts]. */
    secrets: SecretBox,
    accounts: Path,
    nowMillis: () -> Long,
    /** The time the device shows, right or wrong. [nowMillis] may correct it for what is stored. */
    shownMillis: () -> Long = nowMillis,
    elapsedMillis: () -> Long = TimeSource.Monotonic.markNow().let { start -> { start.elapsedNow().inWholeMilliseconds } },
    /** What the build found out about the libraries in the app, as JSON. */
    libraries: () -> String = { NO_LIBRARIES },
    io: CoroutineDispatcher = Dispatchers.IO,
    /** Picks the titles of the hero. */
    random: Random = Random.Default,
    /** The platform gives it what plays an animated poster. */
    animatedPictures: AnimatedPictures = AnimatedPictures(),
) = module {
    single { environment }
    single { animatedPictures }
    single { bugLog }
    single { Licenses(libraries, io) }
    single { platformUi }
    single { VideoWindow(platformUi) }
    single { connectivity }
    single { startSettings }
    single { userStore }
    single { LegacyTakeover(legacyStorage, get(), get(), nowMillis, io) }
    single { ProfileStore(get(), get(), ::isBrazilianDevice, nowMillis) }
    single { SettingsStore(get(), get(), get()) }
    single { AppUpdates(get(), environment, installer, elapsedMillis, io) }
    single { UpdateReminder(get(), get(), nowMillis) }
    single { SeenNews(get(), environment) }
    single { AppMessages() }
    single {
        val vault = TokenVault(accounts, secrets, io)
        connections(environment, get(), get(), vault, connectivity.online, nowMillis, elapsedMillis, io)
    }
    single<PlaybackReporter> { ServiceReporter(get(), get(), io) }
    factory { (profile: ProfileId) -> ConnectionsViewModel(profile, get(), get(), nowMillis) }
    single<RemoteAccess> {
        val store = get<ProfileStore>()
        val addons = RemoteAddons(environment.deviceName, get(), store.profiles)
        val profilePages = RemoteProfiles(environment.deviceName, store, get())
        val content = RemotePageContent(store.profiles, RemoteName(environment.deviceName, store), addons, profilePages)
        RemoteServer(connectivity.homeAddress, platformUi::allowHomeNetwork, elapsedMillis, io, content)
    }
    single { httpClient }
    single { playerEngineFactory }
    single { RequestLayer(get(), connectivity.online, nowMillis, io) }
    single { StremioClient(get()) }
    single { ResponseCache(databaseDrivers, get(), connectivity.online, nowMillis, io) }
    single { TitleStore(get(), nowMillis) }
    single { AddonStore(get(), get(), get(), platformUi::allowHomeNetwork, nowMillis) }
    single { AddonLinks() }
    single<TitleRepository> { get<TitleStore>() }
    single<ListRepository> { ListStore(get(), nowMillis) }
    single<JournalRepository> { JournalStore(get(), nowMillis) }
    single { CatalogStore(get(), get()) }
    single { CollectionStore(get(), get()) }
    single { DetailsStore(get(), get()) }
    single { SearchStore(get(), get(), nowMillis, io) }
    factory { (profile: ProfileId, start: String?) ->
        SearchViewModel(profile, get(), get(), MyListTitles(profile, get(), get()), start)
    }
    factory { (profile: ProfileId, source: CatalogSource) ->
        CatalogViewModel(profile, source, get(), MyListTitles(profile, get(), get()))
    }
    single { StreamStore(get(), get(), get()) }
    factory { (profile: ProfileId) -> HomeViewModel(profile, get(), get(), get(), get(), get(), get(), random) }
    single { HomeLayoutStore(get()) }
    single { LauncherRows(launcherHost, get(), get(), get(), get(), get()) }
    single { LauncherLinks() }
    factory { (profile: ProfileId) -> EditHomeViewModel(profile, get(), get(), get(), get(), get()) }
    factory { (profile: ProfileId) -> RemovedTitlesViewModel(profile, get()) }
    factory { (profile: ProfileId) -> MyListViewModel(profile, get(), get()) }
    factory { (profile: ProfileId) -> HistoryViewModel(profile, get(), nowMillis, io) }
    single { DownloadQuestions(get(), get(), get()) }
    factory { (profile: ProfileId) -> DownloadsViewModel(profile, get(), get(), io) }
    factory { (profile: ProfileId, title: ShownTitle, videoId: String?) ->
        DetailsViewModel(profile, title, videoId, get(), get(), get(), get(), get(), get(), get(), get(), nowMillis)
    }
    factory { (profile: ProfileId, title: ShownTitle) ->
        CollectionViewModel(profile, title, get(), MyListTitles(profile, get(), get()))
    }
    factory { (profile: ProfileId, target: PlayTarget) -> StreamsViewModel(profile, target, get(), get(), get(), nowMillis) }
    single { TrackSources(SubtitleStore(get(), get()), SubtitleFiles(get(), io), TrackChoiceStore(get()), get()) }
    single { IntroStore(get(), get()) }
    single { AniSkipStore(get(), get(), get()) }
    single { TraktTitleStore(get(), get(), environment) }
    single { Downloads(get(), get(), get(), get(), connectivity, downloadHost, nowMillis, elapsedMillis, io) } onClose { it?.close() }
    single(createdAtStart = true) {
        Playback(
            get(),
            get(),
            get(),
            get(),
            get(),
            get(),
            get(),
            get(),
            get(),
            get(),
            get(),
            get(),
            get(),
            PlaybackTimes(elapsedMillis, nowMillis, shownMillis),
        )
    }
    factory { (profile: ProfileId, target: PlayTarget, chosen: ChosenStream?) -> PlayerViewModel(profile, target, chosen, get()) }
    factory { (profile: ProfileId) -> EpisodesViewModel(profile, get(), get(), nowMillis) }
    single { Filling(get(), get(), get(), get(), connectivity.online, nowMillis) }
}
