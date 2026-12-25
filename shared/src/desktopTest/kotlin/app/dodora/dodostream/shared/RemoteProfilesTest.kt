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
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.profile.Avatar
import app.dodora.dodostream.core.model.profile.AvatarColor
import app.dodora.dodostream.core.model.profile.AvatarSymbol
import app.dodora.dodostream.core.model.profile.Profile
import app.dodora.dodostream.core.model.profile.Profiles
import app.dodora.dodostream.shared.feature.remote.RemoteProfileEdit
import app.dodora.dodostream.shared.feature.remote.RemoteProfileList
import app.dodora.dodostream.shared.feature.remote.RemoteProfiles
import app.dodora.dodostream.shared.feature.remote.RemoteReply
import co.touchlab.kermit.Logger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import okio.FileSystem
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The profiles as the page on the phone shows them, and what a press there does. */
class RemoteProfilesTest {
    private val directory = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "dodo-remote-profiles-${Random.nextLong()}"
    private val previousWriters = Logger.config.logWriterList

    @AfterTest
    fun cleanUp() {
        Logger.setLogWriters(previousWriters)
        FileSystem.SYSTEM.deleteRecursively(directory)
    }

    private inner class Phone(
        val store: ProfileStore,
        val addons: AddonStore,
        val remote: RemoteProfiles,
    ) {
        val ada = ProfileId(1)
        val ben = ProfileId(2)

        suspend fun screen() = remote.screen()

        suspend fun act(
            action: String,
            value: String = "",
        ): RemoteReply? = remote.act(action.split('/'), value)

        suspend fun profiles(): Profiles = store.profiles.value ?: Profiles(emptyList())

        suspend fun profile(id: ProfileId): Profile = profiles().all.first { it.id == id }

        suspend fun list(): RemoteProfileList = assertNotNull(screen().profiles?.list)

        suspend fun edit(): RemoteProfileEdit = assertNotNull(screen().profiles?.edit)
    }

    private fun test(block: suspend Phone.() -> Unit) =
        runBlocking {
            val db = UserStore(JdbcDatabaseDrivers(directory))
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            try {
                val store = ProfileStore(db, StartSettingsRepository(directory / "start.json", scope)) { NOW }
                store.load()
                val ada = store.create("Ada", Avatar(AvatarSymbol.Cat, AvatarColor.Green))
                val _ = store.create("Ben", Avatar(AvatarSymbol.Dog, AvatarColor.Teal))
                val _ = store.choose(ada)
                val scripted =
                    ScriptedAddons(
                        listOf(
                            LineUps.main(),
                            LineUps.streams(),
                            logoAddon("plain", "https://plain.test/logo.png"),
                            logoAddon("branded", "https://branded.test/$SECRET/logo.png"),
                        ),
                    )
                val requests = RequestLayer(createDodoHttpClient(scripted.engine(Dispatchers.IO)), flowOf(true), { NOW }, Dispatchers.IO)
                val addons = AddonStore(db, StremioClient(requests), requests) { NOW }
                Phone(store, addons, RemoteProfiles("Living room", store, addons)).block()
            } finally {
                scope.cancel()
                db.close()
            }
        }

    private fun logoAddon(
        name: String,
        logo: String,
    ): ScriptedAddon {
        val manifest =
            """{"id":"$name","name":"$name","version":"1.0.0","logo":"$logo","types":["movie"],"resources":["stream"],"catalogs":[]}"""
        return ScriptedAddon(name, Json.parseToJsonElement(manifest).jsonObject) { AddonReply.Json(manifest) }
    }

    @Test
    fun `the list shows who is watching and a profile with a PIN`() =
        test {
            store.setPin(ben, "5528")
            val list = list()
            assertEquals(listOf("Ada", "Ben"), list.people.map { it.name })
            assertTrue(list.people[0].isActive)
            assertFalse(list.people[0].isLocked)
            assertFalse(list.people[1].isActive)
            assertTrue(list.people[1].isLocked)
            assertEquals("Ben, protected by a PIN", list.people[1].lockLabel)
            assertEquals("Add profile", list.add.text)
            assertTrue(list.editIcon.isNotBlank())
            assertTrue(list.lockIcon.isNotBlank())
            (0..1).forEach { index ->
                assertEquals(listOf("Titles", "Streams", "Subtitles"), list.people[index].places.map { it.label })
                assertEquals(listOf("Needed", "Needed", "Optional"), list.people[index].places.map { it.note })
                assertTrue(list.people[index].places.none { it.isFilled })
            }
        }

    @Test
    fun `a name, a color and a symbol are changed and cancel keeps them`() =
        test {
            val _ = act("edit/${ada.value}")
            assertEquals("Edit profile", screen().title)
            val before = edit()
            assertEquals("Green", before.groups[0].options.first { it.isSelected }.label)
            assertEquals("Cat", before.groups[1].options.first { it.isSelected }.label)
            assertEquals(listOf("Color", "Symbol"), before.groups.map { it.title })
            assertEquals("Ada", screen().field?.value)
            assertEquals("Save", screen().field?.button?.text)

            val _ = act("color/violet")
            val _ = act("symbol/rocket")
            assertTrue(edit().groups.first().options.first { it.key == "violet" }.isSelected)
            assertTrue(edit().groups[1].options.first { it.key == "rocket" }.isSelected)

            // Typing is sent with the form, and an empty name changes nothing.
            val empty = assertNotNull(act("save", "   "))
            assertEquals("Enter a name.", empty.problem)
            assertEquals("Ada", profile(ada).name)

            val _ = act("cancel")
            assertEquals("cat:green", profile(ada).avatar.key)
            assertEquals("Ada", profile(ada).name)

            val _ = act("edit/${ada.value}")
            val _ = act("color/pink")
            val _ = act("symbol/star")
            val _ = act("save", " Ada Maria ")
            assertEquals("Ada Maria", profile(ada).name)
            assertEquals("star:pink", profile(ada).avatar.key)
            assertEquals(listOf("Ada Maria", "Ben"), list().people.map { it.name })
        }

    @Test
    fun `a profile with a PIN asks for it before its name and avatar change`() =
        test {
            store.setPin(ben, "5528")
            val _ = act("edit/${ben.value}")
            val pin = assertNotNull(screen().profiles?.pin)
            assertEquals("PIN of Ben", screen().title)
            assertEquals(listOf("Cancel"), pin.actions.map { it.text })
            assertEquals(true, screen().field?.isPin)
            assertEquals(4, screen().field?.maxLength)

            assertEquals("Enter four digits.", act("pin", "12")?.problem)
            assertEquals("Wrong PIN", act("pin", "1234")?.problem)
            assertEquals("PIN of Ben", screen().title)

            val _ = act("pin", "5528")
            assertEquals("Ben", screen().field?.value)
            val _ = act("symbol/fish")
            val _ = act("save", "Benny")
            assertEquals("Benny", profile(ben).name)
            assertEquals("fish:teal", profile(ben).avatar.key)
            assertTrue(profile(ben).locked)
            assertNull(screen().profiles?.pin)
        }

    @Test
    fun `three wrong PINs make the next attempt wait`() =
        test {
            store.setPin(ben, "5528")
            val _ = act("edit/${ben.value}")
            repeat(2) { assertEquals("Wrong PIN", act("pin", "1111")?.problem) }
            val pause = assertNotNull(act("pin", "1111")?.problem)
            assertTrue("Too many attempts" in pause, pause)
        }

    @Test
    fun `a new profile keeps who is watching and starts without add-ons`() =
        test {
            val found = addons.find("main.test")
            val _ = addons.install(ada, found)
            assertEquals(setOf(ada), addons.installed.first().single { it.manifest.name == "main" }.users)

            val _ = act("add")
            assertEquals("New profile", screen().title)
            assertEquals("Create profile", screen().field?.button?.text)
            assertEquals(listOf("Color", "Symbol"), edit().groups.map { it.title })
            assertEquals(listOf("Cancel"), edit().actions.map { it.text })
            val _ = act("color/orange")
            val _ = act("symbol/pizza")
            assertEquals("Enter a name.", act("save", " ")?.problem)

            val _ = act("save", "Cleo")
            val cleo = profiles().all.first { it.name == "Cleo" }
            assertEquals("pizza:orange", cleo.avatar.key)
            assertEquals("Ada", profiles().active?.name)
            assertEquals(setOf(ada), addons.installed.first().single { it.manifest.name == "main" }.users)
            val cleoPlaces = list().people.single { it.name == "Cleo" }.places
            assertEquals(listOf("Titles", "Streams", "Subtitles"), cleoPlaces.map { it.label })
            assertTrue(cleoPlaces.none { it.isFilled })
        }

    @Test
    fun `every profile shows the places of its own add-ons`() =
        test {
            val streams = addons.find("streams.test")
            val _ = addons.install(ada, streams)
            val afterStreams = list()
            val adaPlaces = afterStreams.people.single { it.name == "Ada" }.places
            assertEquals(listOf("Titles", "Streams", "Subtitles"), adaPlaces.map { it.label })
            assertEquals(listOf("Needed", "streams", "Optional"), adaPlaces.map { it.note })
            assertEquals(listOf(false, true, false), adaPlaces.map { it.isFilled })
            val benPlaces = afterStreams.people.single { it.name == "Ben" }.places
            assertTrue(benPlaces.none { it.isFilled })

            val main = addons.find("main.test")
            val mainId = addons.install(ada, main)
            assertTrue(list().people.single { it.name == "Ada" }.places.isEmpty())
            assertTrue(list().people.single { it.name == "Ben" }.places.isNotEmpty())
            addons.setUsed(ben, mainId, true)
            assertTrue(list().people.single { it.name == "Ben" }.places.isEmpty())
        }

    @Test
    fun `a filled place shows its logo only when the address holds no key`() =
        test {
            val _ = addons.install(ada, addons.find("plain.test"))
            val place = list().people.single { it.name == "Ada" }.places.single { it.label == "Streams" }
            assertTrue(place.isFilled)
            assertEquals("https://plain.test/logo.png", place.logo)

            val _ = addons.install(ben, addons.find("branded.test/$SECRET/manifest.json"))
            val hidden = list().people.single { it.name == "Ben" }.places.single { it.label == "Streams" }
            assertNull(hidden.logo)
        }

    @Test
    fun `reset leaves an open form for the next phone`() =
        test {
            val _ = act("add")
            assertEquals("New profile", screen().title)
            remote.reset()
            assertEquals("Profiles", screen().title)
            assertEquals(listOf("Ada", "Ben"), list().people.map { it.name })
        }

    private companion object {
        const val NOW = 1_800_000_000_000L
        const val SECRET = "secret-key"
    }
}
