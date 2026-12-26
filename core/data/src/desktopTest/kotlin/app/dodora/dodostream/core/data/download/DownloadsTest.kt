package app.dodora.dodostream.core.data.download

import app.dodora.dodostream.core.data.addons.AddonStore
import app.dodora.dodostream.core.data.cache.ResponseCache
import app.dodora.dodostream.core.data.db.UserStore
import app.dodora.dodostream.core.data.library.LibraryTest
import app.dodora.dodostream.core.data.network.createDodoHttpClient
import app.dodora.dodostream.core.data.platform.AppChannel
import app.dodora.dodostream.core.data.platform.Connectivity
import app.dodora.dodostream.core.data.platform.PlatformEnvironment
import app.dodora.dodostream.core.data.profile.ProfileStore
import app.dodora.dodostream.core.data.request.RequestLayer
import app.dodora.dodostream.core.data.settings.SettingsStore
import app.dodora.dodostream.core.data.start.StartSettingsRepository
import app.dodora.dodostream.core.data.streams.StreamStore
import app.dodora.dodostream.core.data.stremio.StremioClient
import app.dodora.dodostream.core.data.testing.AddonReply
import app.dodora.dodostream.core.data.testing.FakeFiles
import app.dodora.dodostream.core.data.testing.ScriptedAddon
import app.dodora.dodostream.core.data.testing.ScriptedAddons
import app.dodora.dodostream.core.data.testing.ServedFile
import app.dodora.dodostream.core.model.AddonId
import app.dodora.dodostream.core.model.EpisodeKey
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.TitleId
import app.dodora.dodostream.core.model.attempts.StreamKey
import app.dodora.dodostream.core.model.attempts.StreamLink
import app.dodora.dodostream.core.model.attempts.StreamOption
import app.dodora.dodostream.core.model.download.Download
import app.dodora.dodostream.core.model.download.DownloadFailure
import app.dodora.dodostream.core.model.download.DownloadState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import okio.Path
import okio.Path.Companion.toPath
import okio.fakefilesystem.FakeFileSystem
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class DownloadsTest : LibraryTest() {
    private val folder = "/data/downloads".toPath()
    private val disk = FakeFileSystem()
    private val movie = DownloadTarget(TitleId(1))
    private val film = ServedFile(bytes(1_000_000, seed = 1))
    private val server = FakeFiles("film.mkv" to film)
    private val online = MutableStateFlow(true)
    private val unmetered = MutableStateFlow(true)

    /** What the add-on answers for an episode or film: group and file. */
    private val offers = mutableMapOf<String, List<Pair<String, String>>>()
    private val manifest =
        buildJsonObject {
            put("id", "lantern")
            put("version", "1.0.0")
            put("name", "Lantern")
            putJsonArray("types") { listOf("movie", "series").forEach { add(it) } }
            putJsonArray("resources") { add("stream") }
            putJsonArray("catalogs") {}
        }
    private val addon =
        ScriptedAddon(
            "lantern",
            manifest,
            reply = { call ->
                if (call.resource == "manifest") return@ScriptedAddon AddonReply.Json(manifest.toString())
                val streams = offers[call.id.replace("%3A", ":")].orEmpty()
                AddonReply.Json(
                    streams.joinToString(prefix = """{"streams":[""", postfix = "]}") { (group, file) ->
                        """{"name":"Lantern","url":"${server.url(file)}","behaviorHints":{"bingeGroup":"$group"}}"""
                    },
                )
            },
        )

    private class Host(
        override val directory: Path,
        private val scope: CoroutineScope,
    ) : DownloadHost {
        lateinit var downloads: Downloads
        var run: Job? = null
        val starts = mutableListOf<Boolean>()

        /** False for a test that wants to call [Downloads.run] itself. */
        var runs = true
        var free = 1_000_000_000L
        override val isSupported = true

        override fun freeBytes() = free

        override fun start(
            anyNetwork: Boolean,
            anew: Boolean,
        ) {
            starts += anyNetwork
            if (!runs) return
            if (anew) run?.cancel()
            scope.launch { downloads.run() }.also { if (run?.isActive != true) run = it }
        }
    }

    private class App(
        val test: TestScope,
        val db: UserStore,
        val downloads: Downloads,
        val profiles: ProfileStore,
        val settings: SettingsStore,
        val host: Host,
    ) {
        suspend fun all(): List<Download> = downloads.downloads(ProfileId(1)).first()

        suspend fun only(): Download = all().single()
    }

    private fun app(block: suspend App.() -> Unit) =
        runTest {
            val dispatcher = StandardTestDispatcher(testScheduler)
            val scope = CoroutineScope(dispatcher + Job())
            val db = UserStore(watchedDrivers, dispatcher)
            val profiles = ProfileStore(db, StartSettingsRepository(directory / "start.json", scope)) { currentTime }
            db.addProfile()
            db.addTitle(1, "movie")
            db.addTitle(2, "series")
            db.addEpisodes(2, "s1e1", "s1e2", "s1e3", "s1e4")
            profiles.load()
            val client = createDodoHttpClient(ScriptedAddons(listOf(addon), files = server).engine(dispatcher))
            val requests = RequestLayer(client, online, { now }, dispatcher)
            val cache = ResponseCache(watchedDrivers, requests, online, { now }, dispatcher)
            val addons = AddonStore(db, StremioClient(requests), requests) { now }
            val _ = addons.install(ProfileId(1), addons.find("lantern.test"))
            val settings = SettingsStore(db, profiles, PlatformEnvironment("1", "0dd0c0de", AppChannel.Dev))
            val connectivity =
                object : Connectivity {
                    override val online = this@DownloadsTest.online
                    override val unmetered: Flow<Boolean> = this@DownloadsTest.unmetered
                }
            val host = Host(folder, scope)
            val downloads =
                Downloads(client, db, StreamStore(addons, cache, db), settings, connectivity, host, { currentTime }, {
                    currentTime
                }, dispatcher, disk)
            host.downloads = downloads
            try {
                App(this, db, downloads, profiles, settings, host).block()
            } finally {
                scope.coroutineContext[Job]?.cancel()
                advanceUntilIdle()
                cache.close()
                db.close()
            }
        }

    private fun bytes(
        size: Int,
        seed: Int,
    ) = ByteArray(size) { (it * 31 + it / 251 + seed).toByte() }

    private fun stream(
        file: String = "film.mkv",
        group: String? = null,
        headers: Map<String, String> = emptyMap(),
        key: String = "chosen",
    ) = StreamOption(StreamKey(AddonId(1), key), StreamLink(server.url(file), headers), group)

    private fun onDisk() = disk.listOrNull(folder).orEmpty().map { it.name }

    private fun content(): ByteArray = disk.read(disk.list(folder).single()) { readByteArray() }

    private fun episode(number: Int) = DownloadTarget(TitleId(2), EpisodeKey.of(1, number))

    @Test
    fun `a chosen stream becomes a file that the player finds`() =
        app {
            downloads.add(movie, stream(headers = mapOf("Referer" to "https://lantern.test/")))
            assertNull(downloads.localStream(movie.title, movie.episode))
            test.advanceUntilIdle()
            assertEquals(DownloadState.Done, only().state)
            assertEquals(1_000_000, only().bytesDone)
            assertContentEquals(film.bytes, content())
            assertEquals("https://lantern.test/", server.calls.single().headers["Referer"])
            val link = assertNotNull(downloads.localStream(movie.title, movie.episode))
            assertEquals("file://${disk.list(folder).single()}", link.link?.url)
            assertEquals(listOf("null"), db.rows("SELECT ifnull(url,'null') FROM download"), "The address is no longer needed")
        }

    @Test
    fun `a lost connection goes on at the byte where it broke off`() =
        app {
            film.breaksAfter = 400_000
            film.breaks = 1
            downloads.add(movie, stream())
            test.advanceUntilIdle()
            assertEquals(DownloadState.Done, only().state)
            assertContentEquals(film.bytes, content())
            assertEquals(listOf(null, 400_000 - 64 * 1024), server.calls.map { it.from })
        }

    @Test
    fun `a server that falls silent counts as a lost connection`() =
        app {
            film.silentAfter = 300_000
            downloads.add(movie, stream())
            test.advanceTimeBy(20_000)
            film.silentAfter = null
            test.advanceUntilIdle()
            assertEquals(DownloadState.Done, only().state)
            assertContentEquals(film.bytes, content())
            assertEquals(2, server.calls.size)
        }

    @Test
    fun `without a network it waits and then goes on`() =
        app {
            film.holdAt.value = 500_000
            downloads.add(movie, stream())
            test.advanceTimeBy(5_000)
            online.value = false
            test.advanceTimeBy(60_000)
            assertEquals(DownloadState.Queued, only().state)
            assertTrue(downloads.waitsForNetwork.first())
            film.holdAt.value = null
            online.value = true
            test.advanceUntilIdle()
            assertEquals(DownloadState.Done, only().state)
            assertContentEquals(film.bytes, content())
        }

    @Test
    fun `an app that ends in the middle goes on at the next start`() =
        app {
            film.holdAt.value = 500_000
            downloads.add(movie, stream())
            test.advanceTimeBy(5_000)
            assertEquals(DownloadState.Running, only().state)
            // Nothing is cleaned up when a process is killed: the row still says it runs.
            host.run?.cancel()
            test.advanceTimeBy(100)
            db.sql("UPDATE download SET state='running'")
            film.holdAt.value = null
            host.starts.clear()
            downloads.recover()
            test.advanceUntilIdle()
            assertEquals(1, host.starts.size)
            assertEquals(DownloadState.Done, only().state)
            assertContentEquals(film.bytes, content())
            assertEquals(500_000 - 64 * 1024, server.calls.last().from)
        }

    @Test
    fun `an app that ends right before the row is written finds the finished file`() =
        app {
            downloads.add(movie, stream())
            test.advanceUntilIdle()
            db.sql("UPDATE download SET state='running',finished_at=NULL,url='${server.url("film.mkv")}'")
            downloads.recover()
            test.advanceUntilIdle()
            assertEquals(DownloadState.Done, only().state)
            assertEquals(1, server.calls.size)
        }

    @Test
    fun `a server without parts sends the whole file again`() =
        app {
            film.supportsRanges = false
            film.breaksAfter = 400_000
            film.breaks = 1
            downloads.add(movie, stream())
            test.advanceUntilIdle()
            assertEquals(DownloadState.Done, only().state)
            assertContentEquals(film.bytes, content())
        }

    @Test
    fun `another file behind the address is never mixed with the old one`() =
        app {
            // Of the same length, of another one, and a shorter one for which the server knows no such part.
            for (next in listOf(bytes(1_000_000, seed = 9), bytes(1_200_000, seed = 1), bytes(100_000, seed = 5))) {
                film.bytes = bytes(1_000_000, seed = 1)
                film.holdAt.value = 500_000
                downloads.add(movie, stream())
                test.advanceTimeBy(5_000)
                downloads.pause(listOf(only().id))
                test.advanceTimeBy(100)
                assertEquals(DownloadState.Paused, only().state)
                film.bytes = next
                film.holdAt.value = null
                downloads.resume(listOf(only().id))
                test.advanceTimeBy(20_000)
                assertEquals(DownloadState.Done, only().state)
                assertContentEquals(next, content())
                downloads.remove(listOf(only().id))
                test.advanceUntilIdle()
            }
        }

    @Test
    fun `an expired link is replaced by a fresh one of the add-on`() =
        app {
            offers["tt1"] = listOf("other" to "other.mkv", "lantern-1080" to "new.mkv")
            server.files["new.mkv"] = film
            for (status in listOf(401, 403, 404, 410)) {
                server.files["old.mkv"] = ServedFile(film.bytes).also { it.status = status }
                downloads.add(movie, stream("old.mkv", group = "lantern-1080"))
                test.advanceUntilIdle()
                assertEquals(DownloadState.Done, only().state, "$status")
                assertContentEquals(film.bytes, content())
                downloads.remove(listOf(only().id))
                test.advanceUntilIdle()
            }
        }

    @Test
    fun `a page instead of the file counts as an expired link`() =
        app {
            server.files["old.mkv"] = ServedFile("<!DOCTYPE html><p>Expired".encodeToByteArray(), type = "text/html")
            downloads.add(movie, stream("old.mkv"))
            test.advanceUntilIdle()
            assertEquals(DownloadFailure.Gone, only().failure)
            assertEquals(emptyList(), onDisk())
        }

    @Test
    fun `a server in trouble is asked again some times and then only by the user`() =
        app {
            for (status in listOf(500, 503, 429)) {
                film.status = status
                val before = server.calls.size
                downloads.add(movie, stream())
                test.advanceUntilIdle()
                assertEquals(DownloadFailure.Connection, only().failure)
                assertEquals(7, server.calls.size - before)
                film.status = null
                downloads.resume(listOf(only().id))
                test.advanceUntilIdle()
                assertEquals(DownloadState.Done, only().state)
                downloads.remove(listOf(only().id))
                test.advanceUntilIdle()
            }
        }

    @Test
    fun `what is no single file is refused and leaves nothing behind`() =
        app {
            server.files["a"] = ServedFile("#EXTM3U\n#EXT-X-VERSION:3".encodeToByteArray(), type = "text/plain")
            server.files["b"] = ServedFile("<MPD></MPD>".encodeToByteArray(), type = "application/dash+xml")
            server.files["c"] = ServedFile(film.bytes).also { it.tellsLength = false }
            for (path in listOf("a", "b", "c")) {
                downloads.add(movie, stream(path))
                test.advanceUntilIdle()
                assertEquals(DownloadFailure.NotSavable, only().failure, path)
                assertEquals(emptyList(), onDisk())
            }
        }

    @Test
    fun `a full device stops the queue and says how much is missing`() =
        app {
            server.files["second"] = ServedFile(bytes(10_000, seed = 2))
            host.free = 200L * 1024 * 1024 + 300_000
            downloads.add(movie, stream())
            test.advanceUntilIdle()
            assertEquals(DownloadFailure.Storage, only().failure)
            assertEquals(700_000, downloads.missingBytes(all()))
            downloads.add(episode(1), stream("second"))
            test.advanceUntilIdle()
            assertEquals(setOf(DownloadState.Failed, DownloadState.Queued), all().map { it.state }.toSet())

            host.free = 1_000_000_000
            downloads.recover()
            test.advanceUntilIdle()
            assertEquals(setOf(DownloadState.Done), all().map { it.state }.toSet())
        }

    @Test
    fun `a device that gets full in the middle keeps what is there`() =
        app {
            film.holdAt.value = 500_000
            downloads.add(movie, stream())
            test.advanceTimeBy(5_000)
            host.free = 1_000_000
            film.holdAt.value = null
            test.advanceUntilIdle()
            assertEquals(DownloadFailure.Storage, only().failure)
            assertTrue(only().bytesDone >= 500_000)
            host.free = 1_000_000_000
            downloads.resume(listOf(only().id))
            test.advanceUntilIdle()
            assertEquals(DownloadState.Done, only().state)
            assertContentEquals(film.bytes, content())
        }

    @Test
    fun `at most two come in at a time and a pause lets the next one start`() =
        app {
            val held =
                (1..3).map { number ->
                    ServedFile(bytes(300_000, number)).also {
                        it.holdAt.value = 100_000
                        server.files["$number"] = it
                    }
                }
            (1..3).forEach { downloads.add(episode(it), stream("$it")) }
            test.advanceTimeBy(5_000)
            assertEquals(listOf(DownloadState.Running, DownloadState.Running, DownloadState.Queued), all().map { it.state })
            downloads.pause(listOf(all().first().id))
            test.advanceTimeBy(5_000)
            assertEquals(listOf(DownloadState.Paused, DownloadState.Running, DownloadState.Running), all().map { it.state })
            held.forEach { it.holdAt.value = null }
            test.advanceUntilIdle()
            assertEquals(listOf(DownloadState.Paused, DownloadState.Done, DownloadState.Done), all().map { it.state })
            assertFalse(host.run?.isActive == true, "A paused download keeps nothing running")
        }

    @Test
    fun `a network that costs is used only if the user allows it`() =
        app {
            unmetered.value = false
            downloads.add(movie, stream())
            test.advanceTimeBy(60_000)
            assertEquals(DownloadState.Queued, only().state)
            assertEquals(emptyList(), server.calls)
            downloads.setAnywhere(true)
            test.advanceUntilIdle()
            assertEquals(DownloadState.Done, only().state)
            assertEquals(listOf(false, true), host.starts)
        }

    @Test
    fun `a removed download comes back whole and otherwise its file goes`() =
        app {
            downloads.add(movie, stream())
            test.advanceUntilIdle()
            val undo = downloads.remove(listOf(only().id))
            assertEquals(emptyList(), all())
            undo.undo()
            test.advanceUntilIdle()
            assertEquals(DownloadState.Done, only().state)
            assertNotNull(downloads.localStream(movie.title, movie.episode))

            downloads.remove(listOf(only().id))
            test.advanceUntilIdle()
            assertEquals(emptyList(), onDisk())
        }

    @Test
    fun `removing one that comes in stops it`() =
        app {
            film.holdAt.value = 500_000
            downloads.add(movie, stream())
            test.advanceTimeBy(5_000)
            downloads.remove(listOf(only().id))
            test.advanceUntilIdle()
            assertEquals(emptyList(), all())
            assertEquals(emptyList(), onDisk())
            assertFalse(host.run?.isActive == true)
        }

    @Test
    fun `a deleted profile takes its files along and strange files go`() =
        app {
            downloads.add(movie, stream())
            test.advanceUntilIdle()
            disk.write(folder / "stray.part") { writeUtf8("x") }
            downloads.cleanUp()
            assertEquals(1, onDisk().size)
            profiles.delete(ProfileId(1))
            downloads.cleanUp()
            assertEquals(emptyList(), onDisk())
        }

    @Test
    fun `a file that has vanished can be fetched again`() =
        app {
            offers["tt1"] = listOf("g" to "film.mkv")
            downloads.add(movie, stream(group = "g"))
            test.advanceUntilIdle()
            disk.deleteRecursively(folder)
            assertNull(downloads.localStream(movie.title, movie.episode))
            assertEquals(DownloadFailure.Gone, only().failure)
            downloads.resume(listOf(only().id))
            test.advanceUntilIdle()
            assertEquals(DownloadState.Done, only().state)
        }

    @Test
    fun `a season follows the group of the first choice and asks once for the rest`() =
        app {
            (1..4).forEach { server.files["e$it"] = ServedFile(bytes(50_000, it)) }
            offers["tt2:1:2"] = listOf("harbor" to "none", "lantern-1080" to "e2")
            offers["tt2:1:3"] = listOf("harbor" to "e3")
            offers["tt2:1:4"] = listOf("harbor" to "e4")
            downloads.addSeason(episode(1), stream("e1", group = "lantern-1080"), (1..4).map(::episode))
            test.advanceUntilIdle()
            assertEquals(
                listOf(DownloadState.Done, DownloadState.Done, DownloadState.NeedsStream, DownloadState.NeedsStream),
                all().map { it.state },
            )
            // The answer for one of them is the answer for all.
            downloads.add(episode(3), stream("e3", group = "harbor"))
            test.advanceUntilIdle()
            assertEquals(List(4) { DownloadState.Done }, all().map { it.state })
        }

    @Test
    fun `a channel is never downloaded, whatever its stream looks like`() =
        app {
            db.addTitle(3, "channel")
            downloads.add(DownloadTarget(TitleId(3)), stream())
            downloads.addSeason(DownloadTarget(TitleId(3)), stream(), listOf(DownloadTarget(TitleId(3), EpisodeKey.of(1, 1))))
            test.advanceUntilIdle()
            assertEquals(emptyList(), all())
            assertEquals(emptyList(), server.calls)
            assertEquals(emptyList(), onDisk())
        }

    @Test
    fun `adding what is there or on its way changes nothing`() =
        app {
            downloads.add(movie, stream())
            test.advanceUntilIdle()
            val id = only().id
            downloads.add(movie, stream())
            test.advanceUntilIdle()
            assertEquals(id, only().id)
            assertEquals(1, server.calls.size)
        }
}
