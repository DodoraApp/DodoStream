package app.dodora.dodostream.core.data.addons

import app.dodora.dodostream.core.data.db.UserStore
import app.dodora.dodostream.core.data.library.LibraryTest
import app.dodora.dodostream.core.data.network.createDodoHttpClient
import app.dodora.dodostream.core.data.request.RequestError
import app.dodora.dodostream.core.data.request.RequestError.Reason
import app.dodora.dodostream.core.data.request.RequestLayer
import app.dodora.dodostream.core.data.stremio.StremioClient
import app.dodora.dodostream.core.data.testing.LineUps
import app.dodora.dodostream.core.model.ProfileId
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

@OptIn(ExperimentalCoroutinesApi::class)
class AddonStoreTest : LibraryTest() {
    private val ada = ProfileId(1)
    private val ben = ProfileId(2)
    private val scripted = LineUps.rough()
    private lateinit var db: UserStore

    /** How often the user was asked for the home network. They allow it the second time. */
    private var asked = 0

    private fun test(block: suspend AddonStore.(TestScope) -> Unit) =
        runTest {
            val dispatcher = StandardTestDispatcher(testScheduler)
            db = UserStore(watchedDrivers, dispatcher)
            repeat(2) { db.addProfile() }
            val requests = RequestLayer(createDodoHttpClient(scripted.engine(dispatcher)), flowOf(true), { now }, dispatcher)
            AddonStore(db, StremioClient(requests), requests, { asked++ > 0 }) { now }.block(this)
            db.close()
        }

    private suspend fun AddonStore.add(
        address: String,
        profile: ProfileId = ada,
    ) = install(profile, find(address))

    private suspend fun AddonStore.urls(profile: ProfileId = ada) = addons(profile).first().map { it.url }

    @Test
    fun `an add-on is there with one request, for this profile only`() =
        test {
            add("main.test")
            assertEquals(listOf("https://main.test/manifest.json"), scripted.requests)
            assertEquals(listOf("main"), addons(ada).first().map { it.manifest.name })
            assertEquals(emptyList(), urls(ben))
        }

    @Test
    fun `only an address in the home network asks for it, and nothing is sent without`() =
        test {
            val _ = find("main.test")
            assertEquals(0, asked)
            val refused = assertFailsWith<RequestError> { find("192.168.1.5:7000") }
            assertEquals(RequestError.Reason.HomeNetworkForbidden, refused.reason)
            assertEquals(listOf("https://main.test/manifest.json"), scripted.requests)
            // Allowed now; the scripted network has no such server.
            val missing = assertFailsWith<RequestError> { find("192.168.1.5:7000") }
            assertNotEquals(RequestError.Reason.HomeNetworkForbidden, missing.reason)
        }

    @Test
    fun `two settings of one add-on stand side by side, in the order they came`() =
        test {
            add("https://main.test/manifest.json?key=b")
            add("https://main.test/manifest.json?key=a")
            assertEquals(listOf("https://main.test/manifest.json?key=b", "https://main.test/manifest.json?key=a"), urls())
        }

    @Test
    fun `an installed add-on is there for everybody, and each profile switches it on`() =
        test {
            val main = add("main.test")
            assertEquals(listOf(setOf(ada)), installed.first().map { it.users })
            setUsed(ben, main, true)
            setUsed(ada, main, false)
            assertEquals(emptyList(), names(ada))
            assertEquals(listOf("main"), names(ben))
            setUsed(ben, main, false)
            assertEquals(listOf(emptySet()), installed.first().map { it.users })
        }

    @Test
    fun `adding it again keeps place and users`() =
        test {
            val main = add("main.test")
            add("overlap.test")
            assertEquals(main, add("main.test/configure", ben))
            assertEquals(listOf("main" to setOf(ada, ben), "overlap" to setOf(ada)), all())
        }

    @Test
    fun `a new profile uses nothing until it is switched on, in the order of the others`() =
        test {
            val main = add("main.test")
            val overlap = add("overlap.test")
            reorder(listOf(overlap, main))
            db.addProfile()
            val cleo = ProfileId(3)
            assertEquals(emptyList(), names(cleo))
            setUsed(cleo, main, true)
            setUsed(cleo, overlap, true)
            assertEquals(listOf("overlap", "main"), names(cleo))
        }

    @Test
    fun `an error says why, and nothing is stored`() =
        test {
            suspend fun reason(address: String) = assertFailsWith<RequestError> { add(address) }.reason
            assertEquals(Reason.BadAddress, reason("two words"))
            assertEquals(Reason.Refused, reason("nobody.test"))
            assertEquals(listOf("0"), db.rows("SELECT count(*) FROM addon"))
        }

    private suspend fun AddonStore.names(profile: ProfileId = ada) = addons(profile).first().map { it.manifest.name }

    private suspend fun AddonStore.all() = installed.first().map { it.manifest.name to it.users }

    @Test
    fun `the order is the same for everybody, and a new add-on follows at the end`() =
        test {
            val main = add("main.test")
            val overlap = add("overlap.test", ben)
            val streams = add("streams.test")
            reorder(listOf(streams, main))
            assertEquals(listOf("streams", "main", "overlap"), all().map { it.first })
            reorder(listOf(overlap, streams, main))
            assertEquals(listOf("streams", "main"), names(ada))
            add("slow.test", ben)
            assertEquals(listOf("overlap", "slow"), names(ben))
        }

    @Test
    fun `removing is for everybody and is undone with place and users`() =
        test {
            add("main.test")
            val overlap = add("overlap.test")
            add("streams.test")
            setUsed(ben, overlap, true)
            val before = all()

            val removed = assertNotNull(remove(overlap))
            assertNull(remove(overlap))
            setUsed(ben, overlap, true)
            assertEquals(listOf("main", "streams"), all().map { it.first })

            restore(removed)
            assertEquals(before, all())
        }

    @Test
    fun `an add-on that stops answering is named with the time, until it answers again`() =
        test { scope ->
            add("main.test")
            val url = "https://down.test/manifest.json"
            db.sql("UPDATE addon SET url='$url'")
            val watching = scope.launch { watchHealth() }

            suspend fun addon() = addons(ada).first().single()
            now += 25 * 60 * 60_000L
            val since = now
            repeat(3) {
                assertNull(addon().failingSince)
                renewManifests()
                scope.runCurrent()
                now += 60_000
            }
            assertEquals(since, addon().failingSince)

            val _ = assertFailsWith<RequestError> { retry(addon()) }
            scope.runCurrent()
            assertEquals(since, addon().failingSince)

            db.sql("UPDATE addon SET url='https://main.test/manifest.json'")
            retry(addon())
            assertNull(addon().failingSince)
            watching.cancel()
        }

    @Test
    fun `a manifest is renewed after a day, and a failure keeps the old one`() =
        test {
            add("main.test")
            renewManifests()
            assertEquals(1, scripted.requests.size)

            db.sql("UPDATE addon SET manifest=replace(manifest,'main','old')")
            now += 25 * 60 * 60_000L
            renewManifests()
            assertEquals(2, scripted.requests.size)
            assertEquals(listOf("main"), names())

            db.sql("UPDATE addon SET url='https://down.test/manifest.json'")
            now += 25 * 60 * 60_000L
            renewManifests()
            assertEquals(listOf("main"), names())
        }
}
