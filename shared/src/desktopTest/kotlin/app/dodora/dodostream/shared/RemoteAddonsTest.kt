package app.dodora.dodostream.shared

import app.dodora.dodostream.core.data.addons.AddonStore
import app.dodora.dodostream.core.data.db.JdbcDatabaseDrivers
import app.dodora.dodostream.core.data.db.UserStore
import app.dodora.dodostream.core.data.network.createDodoHttpClient
import app.dodora.dodostream.core.data.profile.ProfileStore
import app.dodora.dodostream.core.data.request.RequestLayer
import app.dodora.dodostream.core.data.start.StartSettingsRepository
import app.dodora.dodostream.core.data.stremio.StremioClient
import app.dodora.dodostream.core.data.testing.AddonReply
import app.dodora.dodostream.core.data.testing.LineUps
import app.dodora.dodostream.core.data.testing.ScriptedAddon
import app.dodora.dodostream.core.data.testing.ScriptedAddons
import app.dodora.dodostream.core.model.DodoJson
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.profile.Avatar
import app.dodora.dodostream.core.model.profile.AvatarColor
import app.dodora.dodostream.core.model.profile.AvatarSymbol
import app.dodora.dodostream.core.model.profile.Profile
import app.dodora.dodostream.core.model.profile.Profiles
import app.dodora.dodostream.shared.feature.remote.RemoteAddons
import app.dodora.dodostream.shared.feature.remote.RemoteReply
import app.dodora.dodostream.shared.feature.remote.RemoteRow
import app.dodora.dodostream.shared.feature.remote.RemoteScreen
import co.touchlab.kermit.LogWriter
import co.touchlab.kermit.Logger
import co.touchlab.kermit.Severity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import okio.FileSystem
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The add-ons as the page on the phone shows them, and what a press there does. */
class RemoteAddonsTest {
    private val directory = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "dodo-remote-${Random.nextLong()}"
    private val avatar = Avatar(AvatarSymbol.Cat, AvatarColor.Green)
    private val people = listOf("Ada", "Ben").mapIndexed { index, name -> Profile(ProfileId(index + 1L), name, avatar, false, 0) }
    private val profiles = MutableStateFlow<Profiles?>(Profiles(people, ProfileId(1)))
    private val logged = ConcurrentLinkedQueue<String>()
    private val previousWriters = Logger.config.logWriterList

    @AfterTest
    fun cleanUp() {
        Logger.setLogWriters(previousWriters)
        FileSystem.SYSTEM.deleteRecursively(directory)
    }

    private class Phone(
        private val addons: RemoteAddons,
    ) {
        /** Everything the phone ever got. */
        val answers = mutableListOf<String>()

        suspend fun act(
            action: String,
            value: String = "",
        ): RemoteReply? = addons.act(action.split('/'), value).also { answers += it.toString() }

        suspend fun screen() = addons.screen().also { answers += it.toString() }

        suspend fun rows(): List<RemoteRow> = screen().rows

        suspend fun install(address: String) = act("install", address)?.opened

        suspend fun names() = rows().map { it.title }
    }

    private fun test(block: suspend Phone.() -> Unit) =
        runBlocking {
            Logger.setLogWriters(
                object : LogWriter() {
                    override fun log(
                        severity: Severity,
                        message: String,
                        tag: String,
                        throwable: Throwable?,
                    ) {
                        logged += "$message ${throwable?.stackTraceToString()}"
                    }
                },
            )
            val db = UserStore(JdbcDatabaseDrivers(directory))
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            try {
                val stored = ProfileStore(db, StartSettingsRepository(directory / "start.json", scope)) { NOW }
                stored.load()
                people.forEach { stored.create(it.name, avatar) }
                val scripted =
                    ScriptedAddons(
                        listOf(
                            LineUps.main(),
                            LineUps.overlap(),
                            LineUps.down(),
                            configurable("setup", true),
                            configurable("tuned", false),
                            configurable("branded", false, "https://branded.test/$SECRET/logo.png"),
                            configurable("plain", false, "https://plain.test/logo.png"),
                        ),
                    )
                val requests = RequestLayer(createDodoHttpClient(scripted.engine(Dispatchers.IO)), flowOf(true), { NOW }, Dispatchers.IO)
                val store = AddonStore(db, StremioClient(requests), requests) { NOW }
                Phone(RemoteAddons("Living room", store, profiles)).block()
            } finally {
                scope.cancel()
                db.close()
            }
        }

    private fun configurable(
        name: String,
        isRequired: Boolean,
        logo: String = "",
    ): ScriptedAddon {
        val hints = """{"configurable":true,"configurationRequired":$isRequired}"""
        val offer = """"resources":["stream"],"types":["movie"]"""
        val manifest = """{"id":"$name","name":"$name","version":"1.0.0","logo":"$logo",$offer,"behaviorHints":$hints}"""
        return ScriptedAddon(name, Json.parseToJsonElement(manifest).jsonObject) { AddonReply.Json(manifest) }
    }

    @Test
    fun `an address from the phone installs the add-on for nobody`() =
        test {
            val id = install("main.test")
            val screen = screen()
            assertEquals("Connected to Living room", screen.device.connection)
            assertNull(screen.move)
            val row = screen.rows.single()
            assertEquals(listOf(id, "main", false), listOf(row.id, row.title, row.isProblem))
            assertTrue("Movies" in row.marks.map { it.text })
            assertTrue(row.isOff)
            assertEquals("Off", row.about)
            assertEquals("Who uses it?", row.question)
            assertEquals(listOf("Ada" to false, "Ben" to false), row.choices.map { it.text to it.isOn })
            assertEquals(listOf("Uninstall" to "remove/$id"), row.buttons.map { it.text to it.action })
        }

    @Test
    fun `whoever is alone switches it on and off`() =
        test {
            profiles.value = Profiles(people.take(1), ProfileId(1))
            val _ = install("main.test")
            val row = rows().single()
            assertNull(row.question)
            assertEquals(listOf("Active" to false), row.choices.map { it.text to it.isOn })
            val _ = act(row.choices.single().action)
            assertEquals(false to true, rows().single().let { it.isOff to it.choices.single().isOn })
        }

    @Test
    fun `the phone hears why nothing was installed`() =
        test {
            val unknown = assertNotNull(act("install", "no address")?.problem)
            assertEquals(unknown, act("install", "missing.test")?.problem)
            val setup = assertNotNull(act("install", "setup.test"))
            assertNotNull(setup.problem)
            assertEquals("https://setup.test/configure", setup.button?.link)
            profiles.value = Profiles(people)
            val id = assertNotNull(act("install", "main.test")?.opened)
            assertEquals(id, rows().single().id)
            assertEquals(listOf("Ada" to false, "Ben" to false), rows().single().choices.map { it.text to it.isOn })
        }

    @Test
    fun `each profile uses its own`() =
        test {
            val id = install("main.test")
            assertEquals(listOf("Ada" to false, "Ben" to false), rows().single().choices.map { it.text to it.isOn })
            rows().single().choices.forEach { val _ = act(it.action) }
            assertEquals(listOf("Ada" to true, "Ben" to true), rows().single().choices.map { it.text to it.isOn })
            assertNull(act("use/$id/9"))
            assertNull(act("use/99/1"))
            assertNull(act("other/$id"))
            assertNull(act(""))
        }

    @Test
    fun `people have their faces, and an add-on that nobody uses is off`() =
        test {
            val _ = install("main.test")
            val row = rows().single()
            assertTrue(row.isOff)
            assertEquals("Off", row.about)
            val face = assertNotNull(row.choices.first().face)
            assertEquals(listOf("#11502d", "#b4f5c8"), listOf(face.container, face.content))
            assertTrue(face.icon.startsWith("M"))
            val _ = act(row.choices.first().action)
            assertEquals(false to true, rows().single().let { it.isOff to it.choices.first().isOn })
        }

    @Test
    fun `the page shows the short guide`() =
        test {
            val screen = screen()
            assertTrue(screen.checkIcon.isNotBlank())
            val help = assertNotNull(screen.help)
            assertEquals("What are add-ons?", help.title)
            assertEquals("You need one add-on for titles and one for streams. Subtitles are optional.", help.need)
            assertEquals(listOf("Find", "Copy", "Paste"), help.steps.map { it.title })
            assertTrue(help.steps.all { it.text.isNotBlank() && it.icon.isNotBlank() })
            assertTrue("DodoStream has no content of its own" in help.note)
        }

    @Test
    fun `an empty list is sent, too, because the page goes through it`() =
        test {
            val _ = install("main.test")
            val row = rows().single().copy(marks = emptyList(), choices = emptyList(), buttons = emptyList())
            val sent = DodoJson.encodeToString(RemoteRow.serializer(), row)
            listOf("marks", "choices", "buttons").forEach { assertTrue("\"$it\":[]" in sent) }
            val screen = DodoJson.encodeToString(RemoteScreen.serializer(), screen())
            assertTrue("\"tabs\":[]" in screen)
            assertTrue("\"steps\":[" in screen)
            assertTrue("\"checkIcon\":" in screen)
        }

    @Test
    fun `the phone loads the logo, unless its address holds the key of the add-on`() =
        test {
            val _ = install("branded.test")
            val _ = install("branded.test/$SECRET/manifest.json")
            assertEquals(listOf("https://branded.test/$SECRET/logo.png", null), rows().map { it.logo })
        }

    @Test
    fun `the order is the one of the phone`() =
        test {
            val main = install("main.test")
            val overlap = install("overlap.test")
            val move = assertNotNull(screen().move?.action)
            assertNotNull(act(move, "$overlap,$main"))
            assertEquals(listOf("overlap", "main"), names())
            assertNull(act(move, "$overlap,x"))
        }

    @Test
    fun `a removed add-on comes back to its place`() =
        test {
            val main = install("main.test")
            val _ = install("overlap.test")
            val reply = assertNotNull(act("remove/$main"))
            assertTrue("main" in assertNotNull(reply.notice))
            assertEquals(listOf("overlap"), names())
            assertNull(act("remove/$main"))
            assertNotNull(act(assertNotNull(reply.button?.action)))
            assertEquals(listOf("main", "overlap"), names())
        }

    @Test
    fun `nothing the phone gets and no log gives a key away`() =
        test {
            val addresses =
                listOf(
                    "https://tuned.test/$SECRET/manifest.json",
                    "https://tuned.test/manifest.json?key=$SECRET",
                    "https://tuned.test/%7B%22key%22%3A%22$SECRET%22%7D/manifest.json",
                    "https://down.test/$SECRET/manifest.json",
                    "https://missing.test/$SECRET/manifest.json",
                )
            val ids = addresses.mapNotNull { install(it) }
            assertEquals(3, ids.size)
            val links = rows().map { row -> row.buttons.firstNotNullOfOrNull { it.link } }
            assertEquals(listOf(null, "https://tuned.test/configure", "https://tuned.test/configure"), links)
            ids.forEach { val _ = act("retry/$it") }
            val _ = act("remove/${ids.first()}")
            val _ = act("restore")
            val _ = screen()
            assertNull(answers.firstOrNull { SECRET in it })
            assertFalse(logged.isEmpty())
            assertNull(logged.firstOrNull { SECRET in it })
        }

    private companion object {
        const val SECRET = "secret-key"
        const val NOW = 1_800_000_000_000L
    }
}
