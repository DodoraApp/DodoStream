package app.dodora.dodostream.core.data.sync

import app.dodora.dodostream.core.data.db.JdbcDatabaseDrivers
import app.dodora.dodostream.core.data.db.UserStore
import app.dodora.dodostream.core.data.library.JournalStore
import app.dodora.dodostream.core.data.library.ListStore
import app.dodora.dodostream.core.data.library.TitleStore
import app.dodora.dodostream.core.data.library.WatchedDrivers
import app.dodora.dodostream.core.data.library.rows
import app.dodora.dodostream.core.data.network.createDodoHttpClient
import app.dodora.dodostream.core.data.platform.AppChannel
import app.dodora.dodostream.core.data.platform.PlatformEnvironment
import app.dodora.dodostream.core.data.testing.FakeService
import app.dodora.dodostream.core.data.testing.LineUps
import app.dodora.dodostream.core.data.testing.engine
import app.dodora.dodostream.core.model.EpisodeKey
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.TitleId
import app.dodora.dodostream.core.model.library.JournalEpisode
import app.dodora.dodostream.core.model.library.TitleAnswer
import app.dodora.dodostream.core.model.library.TitleFields
import app.dodora.dodostream.core.model.library.TitleKind
import app.dodora.dodostream.core.model.library.TitleSource
import app.dodora.dodostream.core.model.sync.TrackingService
import io.ktor.client.HttpClient
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toPath
import okio.fakefilesystem.FakeFileSystem
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.assertIs
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

/** Not encrypted, but it notices content that is not its own. */
class PlainBox : SecretBox {
    override fun seal(content: ByteArray) = "sealed:".encodeToByteArray() + content

    override fun open(sealed: ByteArray) =
        sealed.decodeToString().takeIf { it.startsWith("sealed:") }?.removePrefix("sealed:")?.encodeToByteArray()
}

/** Tests of the whole way from the library to a service and back, with real databases and the clock of the test. */
@OptIn(ExperimentalCoroutinesApi::class)
abstract class SyncTest {
    private val directory = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "dodo-sync-${Random.nextLong()}"
    private val devices = mutableListOf<SyncDevice>()

    @AfterTest
    fun deleteFiles() = FileSystem.SYSTEM.deleteRecursively(directory, mustExist = false)

    protected val TestScope.now: Long get() = START + currentTime

    protected fun test(block: suspend TestScope.() -> Unit) =
        runTest(timeout = 2.minutes) {
            try {
                block()
            } finally {
                devices.forEach { it.store.close() }
            }
        }

    protected suspend fun TestScope.device(
        vararg services: FakeService,
        clientId: String? = "app",
    ): SyncDevice =
        StandardTestDispatcher(testScheduler)
            .let { io ->
                SyncDevice(
                    client = createDodoHttpClient(services.toList().engine(io)),
                    clientIds = services.associate { it.service to clientId },
                    directory = directory / devices.size.toString(),
                    io = io,
                    now = { now },
                    elapsed = { currentTime },
                )
            }.also {
                devices += it
                it.store.write { profilesQueries.insertProfile("Ada", "fox", 0, 1, 1) }
            }

    /** Moves the clock without starting anything, because nothing runs by a timer. */
    protected fun TestScope.wait(duration: Duration) = advanceTimeBy(duration)

    companion object {
        const val START = 1_800_000_000_000L
        const val HOUR = 60 * 60_000L
        const val DAY = 24 * HOUR
    }
}

/** An installation of the app with one profile. */
class SyncDevice(
    private val client: HttpClient,
    private val clientIds: Map<TrackingService, String?>,
    directory: Path,
    private val io: CoroutineDispatcher,
    private val now: () -> Long,
    private val elapsed: () -> Long,
) {
    val drivers = WatchedDrivers(JdbcDatabaseDrivers(directory, now))
    val store = UserStore(drivers, io)
    val online = MutableStateFlow(true)
    val profile = ProfileId(1)
    val journal = JournalStore(store, now)
    val lists = ListStore(store, now)
    val files = FakeFileSystem()
    val vault = TokenVault("/accounts".toPath(), PlainBox(), io, files)
    private val main = clientIds.keys.first()
    var connections = open()
        private set

    private fun open() =
        connections(
            PlatformEnvironment(
                "1.0.0",
                "0dd0c0de",
                AppChannel.Release,
                traktClientId = clientIds[TrackingService.Trakt],
                simklClientId = clientIds[TrackingService.Simkl],
            ),
            client,
            store,
            vault,
            online,
            now,
            elapsed,
            io,
        )

    /** The app starts again; the database and the files stay. */
    fun restart() {
        connections = open()
    }

    fun reporter() = ServiceReporter(connections, store, io)

    fun signIns(): Int = files.allPaths.count { files.metadata(it).isRegularFile }

    suspend fun title(
        id: String,
        kind: TitleKind,
        contentId: String = id,
    ): TitleId {
        val type = if (kind == TitleKind.Movie) "movie" else "series"
        val answer = TitleAnswer(kind, type, contentId, fields = TitleFields(name = id))
        return TitleStore(store, now).ensure(profile, TitleSource.Hint(answer))
    }

    suspend fun movie(number: Int) = title(LineUps.movieId(number), TitleKind.Movie)

    suspend fun series(number: Int) = title(LineUps.seriesId(number), TitleKind.Series)

    private var session = 0

    /** Watches to the end here and now. */
    suspend fun watch(
        title: TitleId,
        episode: EpisodeKey = EpisodeKey.Title,
        at: Long = now(),
    ) {
        val numbers = JournalEpisode.of(episode)
        store.write {
            playbackQueriesQueries.recordViewing(
                episodeKey = episode.value,
                season = numbers.season?.toLong(),
                number = numbers.number?.toLong(),
                playedAt = at,
                session = "session-${session++}",
                title = title.value,
            )
        }
    }

    suspend fun rows(sql: String): List<String> = store.read { drivers.user.rows(sql) }

    /** What counts as watched, as `tt…/s1e1`, once per viewing. */
    suspend fun watched(): List<String> =
        rows(
            "SELECT t.content_id||'/'||p.episode_key FROM play p JOIN title t ON t.id=p.title_id " +
                "WHERE p.removed_at IS NULL ORDER BY 1",
        )

    suspend fun listed(): List<String> = rows("SELECT t.content_id FROM user_list_item i JOIN title t ON t.id=i.title_id ORDER BY 1")

    suspend fun outbox(): List<String> = rows("SELECT area||' '||wanted||' '||state FROM outbox ORDER BY id")

    suspend fun connection(service: TrackingService = main): Connection = connections.of(profile).first().first { it.service == service }

    suspend fun signIn(service: TrackingService = main) {
        connections.signIn(profile, service).collect { step ->
            if (step !is SignInStep.Preparing && step !is SignInStep.EnterCode) assertIs<SignInStep.Connected>(step)
        }
        // The first run began by itself.
        sync(service)
    }

    /** Takes over a sign-in that was given before. */
    internal suspend fun adopt(
        tokens: Tokens,
        account: ServiceAccount,
        service: TrackingService = main,
    ) {
        vault.save(profile, service, tokens)
        SyncStore(store, profile, service, now).connect(account)
    }

    suspend fun sync(service: TrackingService = main) = connections.syncNow(profile, service)
}
