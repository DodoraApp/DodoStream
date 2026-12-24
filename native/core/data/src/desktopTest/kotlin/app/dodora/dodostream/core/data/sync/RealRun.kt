package app.dodora.dodostream.core.data.sync

import app.dodora.dodostream.core.data.network.createDodoHttpClient
import app.dodora.dodostream.core.model.EpisodeKey
import app.dodora.dodostream.core.model.PlayId
import app.dodora.dodostream.core.model.library.ExternalId
import app.dodora.dodostream.core.model.library.IdSource
import app.dodora.dodostream.core.model.library.MarkScope
import app.dodora.dodostream.core.model.library.TitleKind
import io.ktor.client.call.save
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpSend
import io.ktor.client.plugins.plugin
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpMethod
import io.ktor.http.content.TextContent
import io.ktor.http.encodedPath
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import okio.FileSystem
import okio.IOException
import okio.Path.Companion.toPath
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.TimeSource

/**
 * The real sync engine against real services, started by hand, see `docs/test-setup.md`. It writes only if the local file
 * names the signed-in user and allows to empty the account.
 */
abstract class RealRun {
    private val directory = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "dodo-real-${Random.nextLong()}"
    private val start = TimeSource.Monotonic.markNow()
    private val elapsed = { start.elapsedNow().inWholeMilliseconds }
    protected val now = System::currentTimeMillis
    private val answers = System.getProperty("dodo.answers").toPath()

    private var mayWrite = false
    private val requests = mutableMapOf<String, Int>()
    private val calls = mutableListOf<String>()
    private var losesNextWrite = false

    private val http =
        createDodoHttpClient(OkHttp).apply {
            plugin(HttpSend).intercept { request ->
                val isSignIn = "/oauth" in request.url.encodedPath
                val isWrite = request.method != HttpMethod.Get && !isSignIn
                check(!isWrite || mayWrite) { "Nothing may be written to this account" }
                val service = if ("simkl" in request.url.host) "simkl" else "trakt"
                val count = (requests[service] ?: 0) + 1
                requests[service] = count
                check(count <= MOST_REQUESTS) { "Too many requests to $service" }
                val call = execute(request).save()
                val line = "${request.method.value} ${request.url.encodedPath} ${call.response.status.value}"
                calls += line
                println("  $service $line")
                // For a look at what the service really says. Not in the repository, and the settings name the account.
                if (!isSignIn && "/settings" !in request.url.encodedPath) {
                    val since = request.url.parameters["date_from"].orEmpty()
                    val sent = (request.body as? TextContent)?.text.orEmpty()
                    val folder = (answers / service).also { FileSystem.SYSTEM.createDirectories(it) }
                    FileSystem.SYSTEM.write(folder / "${count.toString().padStart(3, '0')}.txt") {
                        writeUtf8("$line since=$since\n$sent\n${call.response.bodyAsText()}\n")
                    }
                }
                if (isWrite && losesNextWrite) {
                    losesNextWrite = false
                    throw IOException("Connection reset")
                }
                call
            }
        }
    internal val serviceHttp = ServiceHttp(http, MutableStateFlow(true), elapsed, Dispatchers.IO)
    internal abstract val accounts: List<RealAccount>

    /** What only this service does. */
    protected open suspend fun more(
        tv: SyncDevice,
        phone: SyncDevice,
    ) = Unit

    private val devices = mutableListOf<SyncDevice>()

    private suspend fun device(users: List<ServiceAccount>): SyncDevice {
        val directory = directory / devices.size.toString()
        val device = SyncDevice(http, accounts.associate { it.service to it.clientId }, directory, Dispatchers.IO, now, elapsed)
        devices += device
        device.store.write { profilesQueries.insertProfile("Ada", "fox", 0, 1, 1) }
        accounts.zip(users).forEach { (account, user) -> device.adopt(account.tokens, user, account.service) }
        return device
    }

    protected suspend fun SyncDevice.step() =
        accounts.forEach {
            sync(it.service)
            assertEquals(Connection.State.Idle, connection(it.service).state)
        }

    /** What one device did reaches the other. With two services a change may take the way over both. */
    private suspend fun meet(
        one: SyncDevice,
        other: SyncDevice,
    ) {
        repeat(accounts.size) {
            one.step()
            other.step()
        }
        assertEquals(emptyList(), one.outbox())
    }

    private fun assertAgree(
        one: SyncDevice,
        other: SyncDevice,
    ) = runBlocking { assertEquals(one.watched().distinct(), other.watched().distinct()) }

    protected fun case(name: String) = println("== $name ($requests requests, ${elapsed() / 1_000} s)")

    @Test
    fun `the sync engine and the service agree`() =
        runBlocking {
            // The first protection: only the account the maintainer named.
            val users = accounts.map { it.open() }
            val sizes = accounts.map { it.size() }
            check(sizes.all { it <= MOST_ENTRIES }) { "$sizes entries: this is no test account" }
            mayWrite = accounts.all { it.mayBeEmptied }
            try {
                if (mayWrite) {
                    accounts.zip(sizes).forEach { (account, size) -> if (size > 0) account.empty() }
                    val (tv, phone) = List(2) { device(users) }
                    basics(tv, phone)
                    more(tv, phone)
                } else {
                    case("reading only")
                    val device = device(users)
                    device.step()
                    println("  ${device.watched().size} viewings, ${device.listed().size} on the list")
                }
            } finally {
                if (mayWrite) accounts.forEach { it.empty() }
                case("the end")
                devices.forEach { it.store.close() }
                FileSystem.SYSTEM.deleteRecursively(directory, mustExist = false)
            }
        }

    private suspend fun basics(
        tv: SyncDevice,
        phone: SyncDevice,
    ) {
        val series = tv.title(SERIES, TitleKind.Series)
        val film = tv.title(FILM, TitleKind.Movie)

        case("first connection, both sides filled")
        (1..3).forEach { tv.watch(series, EpisodeKey.of(1, it), at = now() - it * SyncTest.DAY) }
        tv.watch(film, at = now() - SyncTest.DAY)
        tv.lists.add(tv.title(LISTED, TitleKind.Movie))
        phone.watch(phone.title(OTHER_FILM, TitleKind.Movie), at = now() - 2 * SyncTest.DAY)
        tv.step()
        phone.step()
        tv.step()
        val all = listOf("$FILM/", "$OTHER_FILM/", "$SERIES/s1e1", "$SERIES/s1e2", "$SERIES/s1e3").sorted()
        assertEquals(all, tv.watched())
        assertEquals(all, phone.watched())
        assertEquals(listOf(LISTED), phone.listed())

        case("nothing changed")
        phone.step()
        calls.clear()
        tv.step()
        assertEquals(accounts.size, calls.size, calls.toString())

        case("deleted on one side")
        tv.journal.markUnwatched(series, MarkScope.Episode(EpisodeKey.of(1, 2)))
        tv.journal.markUnwatched(film, MarkScope.WholeTitle)
        meet(tv, phone)
        val rest = listOf("$OTHER_FILM/", "$SERIES/s1e1", "$SERIES/s1e3").sorted()
        assertEquals(rest, tv.watched())
        assertEquals(rest, phone.watched())

        case("answer lost after sending")
        tv.watch(series, EpisodeKey.of(1, 4))
        losesNextWrite = true
        accounts.forEach { tv.sync(it.service) }
        assertTrue(!losesNextWrite, "nothing was sent")
        meet(tv, phone)
        assertEquals(1, phone.watched().count { it == "$SERIES/s1e4" })

        case("anime and an anime film")
        tv.watch(tv.title(ANIME, TitleKind.Series), EpisodeKey.of(2, 1))
        tv.watch(tv.title(ANIME_FILM, TitleKind.Movie))
        meet(tv, phone)
        assertAgree(tv, phone)
    }

    /** What has nothing to do with a second service. Too much for one run together with it. */
    protected suspend fun details(
        tv: SyncDevice,
        phone: SyncDevice,
    ) {
        val series = tv.title(SERIES, TitleKind.Series)
        val film = tv.title(FILM, TitleKind.Movie)
        val kept = tv.watched()

        case("watched again, a free account keeps the first viewing")
        val first = PlayId(tv.rows("SELECT id FROM play WHERE episode_key='s1e1'").single().toLong())
        tv.watch(series, EpisodeKey.of(1, 1))
        calls.clear()
        tv.step()
        assertTrue(calls.none { it.startsWith("POST") })
        assertEquals(emptyList(), tv.outbox())

        case("one of the two viewings removed")
        tv.journal.removePlays(listOf(first))
        meet(tv, phone)
        assertEquals(kept, tv.watched())
        assertEquals(kept, phone.watched())

        case("unwatched and watched again at once")
        tv.journal.markUnwatched(series, MarkScope.Episode(EpisodeKey.of(1, 3)))
        tv.watch(series, EpisodeKey.of(1, 3))
        meet(tv, phone)
        assertEquals(kept, tv.watched())
        assertEquals(kept, phone.watched())

        case("My List, also with something watched")
        tv.lists.add(series)
        tv.lists.add(film)
        tv.watch(tv.title(LISTED, TitleKind.Movie))
        meet(tv, phone)
        println("  tv ${tv.listed()}, phone ${phone.listed()}")
        assertTrue(LISTED in tv.listed() && SERIES in tv.listed(), "watching takes nothing off My List")
        assertTrue(FILM in phone.listed())
        tv.lists.remove(film)
        meet(tv, phone)
        assertTrue(FILM !in phone.listed())

        case("a long time ago, a special and a season that does not exist")
        tv.watch(series, EpisodeKey.of(1, 7), at = now() - 900 * SyncTest.DAY)
        tv.watch(series, EpisodeKey.of(0, 1))
        tv.watch(series, EpisodeKey.of(77, 1))
        repeat(accounts.size) {
            tv.step()
            phone.step()
        }
        println("  outbox ${tv.outbox()}, phone ${phone.watched()}")
        assertTrue("$SERIES/s1e7" in phone.watched())
        assertTrue(tv.outbox().all { "rejected" in it })
        tv.journal.markUnwatched(series, MarkScope.Episode(EpisodeKey.of(77, 1)))
        meet(tv, phone)
        assertAgree(tv, phone)

        case("a viewing without a known time")
        accounts.first().let { account ->
            val saved = account.client.pull(account.session, null, thorough = false, inDoubt = emptySet())?.saved
            val ids = listOf(ExternalId(IdSource.Imdb, SERIES))
            val unknown = Outgoing(1, TitleKind.Series, ids, "Series", null, season = 1, number = 5)
            assertEquals(emptyMap(), account.client.send(account.session, saved, ChangeKind.AddPlays, listOf(unknown)))
        }
        meet(phone, tv)
        listOf(phone, tv).forEach {
            assertEquals(listOf("unknown 0"), it.rows("SELECT time_kind||' '||played_at FROM play WHERE episode_key='s1e5'"))
        }
    }

    /** Whether one change hides another of the same moment. */
    protected suspend fun moments(
        tv: SyncDevice,
        phone: SyncDevice,
    ) {
        case("two devices in the same moment")
        repeat(SAME_MOMENTS) { round ->
            val (one, other) = MOMENTS[round * 2] to MOMENTS[round * 2 + 1]
            tv.watch(tv.title(one, TitleKind.Movie))
            phone.watch(phone.title(other, TitleKind.Movie))
            coroutineScope {
                launch { tv.step() }
                launch { phone.step() }
            }
            meet(tv, phone)
            println("  " + if (tv.watched().toSet() == phone.watched().toSet()) "both agree" else "one lacks something for now")
        }
        // Whatever fell into one second is there at the latest with the next change.
        tv.watch(tv.title(LAST, TitleKind.Movie))
        meet(tv, phone)
        tv.step()
        assertAgree(tv, phone)
        assertEquals(emptyList(), tv.outbox() + phone.outbox())
    }

    /** Known to every service. */
    protected companion object {
        const val MOST_REQUESTS = 200
        const val MOST_ENTRIES = 50
        const val SERIES = "tt0903747"
        const val FILM = "tt0111161"
        const val OTHER_FILM = "tt0068646"
        const val LISTED = "tt0133093"
        const val LAST = "tt0088763"
        const val ANIME = "tt2560140"
        const val ANIME_FILM = "tt5311514"
        const val SAME_MOMENTS = 2
        val MOMENTS = listOf("tt0468569", "tt0110912", "tt0109830", "tt1375666")
    }
}

class TraktRealRun : RealRun() {
    private val trakt = TraktAccount(serviceHttp)
    override val accounts = listOf(trakt)

    override suspend fun more(
        tv: SyncDevice,
        phone: SyncDevice,
    ) {
        details(tv, phone)
        case("sign-in renewed, the old access stays valid")
        trakt.renew()
        phone.sync()
        assertEquals(Connection.State.Idle, phone.connection().state)
    }
}

class SimklRealRun : RealRun() {
    private val simkl = SimklAccount(serviceHttp)
    override val accounts = listOf(simkl)

    override suspend fun more(
        tv: SyncDevice,
        phone: SyncDevice,
    ) {
        details(tv, phone)
        moments(tv, phone)
        case("access withdrawn, sign-in renewed")
        simkl.renew()
        // Its access is void now.
        tv.watch(tv.title(SERIES, TitleKind.Series), EpisodeKey.of(1, 6))
        tv.step()
        assertEquals(emptyList(), tv.outbox())
        simkl.renew()
    }
}

/** The app connected to both, on two devices. Nothing may multiply or return. */
class BothRealRun : RealRun() {
    override val accounts = listOf(TraktAccount(serviceHttp), SimklAccount(serviceHttp))
}
