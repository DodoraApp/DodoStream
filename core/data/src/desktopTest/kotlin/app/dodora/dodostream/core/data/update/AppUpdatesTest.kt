package app.dodora.dodostream.core.data.update

import app.dodora.dodostream.core.data.network.createDodoHttpClient
import app.dodora.dodostream.core.data.platform.AppChannel
import app.dodora.dodostream.core.data.platform.PlatformEnvironment
import app.dodora.dodostream.core.data.testing.AddonReply
import app.dodora.dodostream.core.data.testing.ScriptedAddon
import app.dodora.dodostream.core.data.testing.ScriptedAddons
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okio.ByteString.Companion.toByteString
import okio.Path
import okio.Path.Companion.toPath
import okio.fakefilesystem.FakeFileSystem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours

@OptIn(ExperimentalCoroutinesApi::class)
class AppUpdatesTest {
    private val app = ByteArray(200_000) { it.toByte() }
    private val directory = "/cache/updates".toPath()
    private val files = FakeFileSystem()
    private var list: AddonReply = AddonReply.Json(releases(release("0.2.0")))
    private var download: AddonReply = AddonReply.File(app)
    private val github =
        ScriptedAddon(
            "github",
            buildJsonObject { put("id", "github") },
            reply = { if (it.path == "/releases") list else download },
        )
    private val network = ScriptedAddons(listOf(github))
    private val installed = mutableListOf<Path>()

    private val installer =
        object : AppInstaller {
            override val directory = this@AppUpdatesTest.directory

            override fun install(file: Path) = installed.add(file)
        }

    private fun TestScope.start(
        version: String = "0.1.0",
        url: String? = "https://github.test/releases",
    ): AppUpdates {
        val io = StandardTestDispatcher(testScheduler)
        return AppUpdates(
            createDodoHttpClient(network.engine(io)),
            PlatformEnvironment(version, "0dd0c0de", AppChannel.Release, url),
            installer,
            { currentTime },
            io,
            files,
        )
    }

    private fun releases(vararg releases: String) = releases.joinToString(prefix = "[", postfix = "]")

    private fun release(
        version: String,
        tag: String = "v$version",
        kinds: List<String> = listOf("production-arm64-v8a", "universal"),
        sha256: String? = app.toByteString().sha256().hex(),
        draft: Boolean = false,
        prerelease: Boolean = false,
    ): String {
        val assets =
            kinds.joinToString { kind ->
                val name = "DodoStream-$version-$kind.apk"
                val digest = sha256?.let { "\"sha256:$it\"" }
                """{"name":"$name","size":${app.size},"digest":$digest,"browser_download_url":"https://github.test/files/$name"}"""
            }
        return """{"tag_name":"$tag","html_url":"https://github.test/$tag","draft":$draft,"prerelease":$prerelease,"assets":[$assets]}"""
    }

    private suspend fun AppUpdates.found(): AppUpdate? {
        check()
        return (state.value as? UpdateState.Available)?.update
    }

    @Test
    fun `the newest release counts, not the first in the list`() =
        runTest {
            list = AddonReply.Json(releases(release("0.2.0"), release("0.10.0"), release("0.9.1")))
            val update = start().found()
            assertEquals("0.10.0", update?.version.toString())
            assertEquals("DodoStream-0.10.0-universal.apk", update?.file)
        }

    @Test
    fun `a prerelease is offered to a beta only`() =
        runTest {
            list = AddonReply.Json(releases(release("1.1.0", prerelease = true), release("1.0.1")))
            assertEquals("1.1.0", start("0.9.0").found()?.version.toString())
            assertEquals("1.0.1", start("1.0.0").found()?.version.toString())
        }

    @Test
    fun `what is no newer release of this app is no update`() =
        runTest {
            val others =
                listOf(
                    release("0.1.0"),
                    release("0.0.9"),
                    // The RN app in the same repository.
                    release("0.12.3", kinds = listOf("production-arm64-v8a", "production_tv-arm64-v8a")),
                    release("0.2.0", draft = true),
                    release("0.2.0", sha256 = null),
                    release("0.2.0", tag = "nightly"),
                )
            for (other in others) {
                list = AddonReply.Json(releases(other))
                val updates = start()
                updates.check()
                assertEquals(UpdateState.None(), updates.state.value, other)
            }
        }

    @Test
    fun `without an answer nothing is announced, and what was found stays`() =
        runTest {
            val updates = start()
            for (reply in listOf(AddonReply.Status(403), AddonReply.Refuse, AddonReply.Silence, AddonReply.Json("<html>"))) {
                list = reply
                updates.check()
                assertEquals(UpdateState.None(failed = true), updates.state.value)
            }
            list = AddonReply.Json(releases(release("0.2.0")))
            updates.check()
            list = AddonReply.Refuse
            updates.check()
            assertIs<UpdateState.Available>(updates.state.value)
        }

    @Test
    fun `it looks twice a day at most, and again soon after a failure`() =
        runTest {
            val updates = start()
            list = AddonReply.Refuse
            updates.checkSometimes()
            list = AddonReply.Json(releases())
            updates.checkSometimes()
            updates.checkSometimes()
            assertEquals(2, network.requests.size)
            advanceTimeBy(12.hours)
            updates.checkSometimes()
            assertEquals(3, network.requests.size)
        }

    @Test
    fun `a build that nobody publishes asks nobody`() =
        runTest {
            start(url = null).checkSometimes()
            assertEquals(emptyList(), network.requests)
        }

    @Test
    fun `a download is checked and handed to the system`() =
        runTest {
            val updates = start()
            updates.check()
            updates.download()
            updates.download()
            advanceUntilIdle()
            assertIs<UpdateState.Ready>(updates.state.value)
            assertEquals(2, network.requests.size)
            assertTrue(updates.install())
            assertEquals(listOf(directory / "DodoStream-0.2.0-universal.apk"), installed)
            assertEquals(app.toByteString(), files.read(installed.single()) { readByteString() })
        }

    @Test
    fun `a broken download leaves nothing behind and can be repeated`() =
        runTest {
            val updates = start()
            updates.check()
            val broken =
                listOf(
                    AddonReply.File(app.copyOf(app.size - 1)),
                    AddonReply.File(app + 1),
                    AddonReply.File(app.copyOf().also { it[5] = 0 }),
                    AddonReply.File(app, silentAfter = 70_000),
                    AddonReply.Status(404),
                    AddonReply.Refuse,
                )
            for (reply in broken) {
                download = reply
                updates.download()
                advanceUntilIdle()
                assertEquals(true, (updates.state.value as? UpdateState.Available)?.failed)
                assertEquals(emptyList(), files.list(directory))
            }
            download = AddonReply.File(app)
            updates.download()
            advanceUntilIdle()
            assertIs<UpdateState.Ready>(updates.state.value)
        }

    @Test
    fun `after a cancelled installation the file is still there, after the update it is gone`() =
        runTest {
            val updates = start()
            updates.check()
            updates.download()
            advanceUntilIdle()
            start().let {
                it.check()
                assertIs<UpdateState.Ready>(it.state.value)
            }
            assertEquals(2, network.requests.count { "releases" in it })
            start(version = "0.2.0").check()
            assertEquals(emptyList(), files.list(directory))
        }

    @Test
    fun `a file the system has cleaned up is downloaded again`() =
        runTest {
            val updates = start()
            updates.check()
            updates.download()
            advanceUntilIdle()
            files.deleteRecursively(directory)
            assertTrue(updates.install())
            assertEquals(emptyList(), installed)
            assertIs<UpdateState.Available>(updates.state.value)
        }
}
