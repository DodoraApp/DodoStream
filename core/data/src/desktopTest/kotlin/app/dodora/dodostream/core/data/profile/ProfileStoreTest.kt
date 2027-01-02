package app.dodora.dodostream.core.data.profile

import app.dodora.dodostream.core.data.db.DatabaseDrivers
import app.dodora.dodostream.core.data.db.DatabaseTest
import app.dodora.dodostream.core.data.db.OpenedUserDatabase
import app.dodora.dodostream.core.data.db.UserStore
import app.dodora.dodostream.core.data.db.queryText
import app.dodora.dodostream.core.data.db.user.UserDatabase
import app.dodora.dodostream.core.data.library.WatchedDrivers
import app.dodora.dodostream.core.data.library.rows
import app.dodora.dodostream.core.data.start.StartSettingsRepository
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.profile.Avatar
import app.dodora.dodostream.core.model.profile.AvatarColor
import app.dodora.dodostream.core.model.profile.AvatarSymbol
import app.dodora.dodostream.core.model.profile.PinCheck
import app.dodora.dodostream.core.model.settings.AppLanguage
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okio.FileSystem
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

class ProfileStoreTest : DatabaseTest() {
    private val slow = SlowDrivers(drivers)
    private val watched = WatchedDrivers(slow)
    private val startDirectory = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "dodo-profile-${Random.nextLong()}"
    private val startFile = startDirectory / "start.json"
    private var now = 1_000L
    private val cat = Avatar(AvatarSymbol.Cat, AvatarColor.Green)
    private val rocket = Avatar(AvatarSymbol.Rocket, AvatarColor.Blue)

    @AfterTest
    fun deleteStartFile() = FileSystem.SYSTEM.deleteRecursively(startDirectory, mustExist = false)

    /** Opens the database only when [busy] is over. */
    private class SlowDrivers(
        private val drivers: DatabaseDrivers,
    ) : DatabaseDrivers by drivers {
        var busy: Job? = null

        override fun openUser(): OpenedUserDatabase {
            runBlocking { busy?.join() }
            return drivers.openUser()
        }
    }

    private class Session(
        val profiles: ProfileStore,
        val store: UserStore,
        val start: StartSettingsRepository,
    ) {
        val names get() = profiles.profiles.value?.all?.map { it.name }
        val active get() = profiles.profiles.value?.active?.name
    }

    /** One run of the app, from its start to its end. */
    private fun session(
        brazilian: Boolean = false,
        block: suspend CoroutineScope.(Session) -> Unit,
    ) = runBlocking {
        val job = SupervisorJob()
        val store = UserStore(watched)
        val start = StartSettingsRepository(startFile, CoroutineScope(job + Dispatchers.IO))
        try {
            block(Session(ProfileStore(store, start, { brazilian }) { now }, store, start))
        } finally {
            store.close()
            job.cancelAndJoin()
        }
    }

    @Test
    fun `a first start knows that there is nobody yet and writes nothing`() {
        session {
            it.profiles.load()
            assertEquals(emptyList(), it.names)
            assertNull(it.profiles.active.first())
        }
        assertFalse(FileSystem.SYSTEM.exists(startFile))
    }

    @Test
    fun `a new profile is active and is there after a restart`() {
        session {
            it.profiles.load()
            val id = it.profiles.create("  Mia ", rocket)
            assertEquals("Mia", it.active)
            assertEquals(id, it.profiles.active.first())
        }
        session {
            it.profiles.load()
            assertEquals("Mia", it.active)
            assertEquals(rocket, it.profiles.profiles.value?.active?.avatar)
        }
    }

    @Test
    fun `a profile can be added without changing who is watching`() {
        session {
            it.profiles.load()
            val mia = it.profiles.create("Mia", cat)
            val jonas = it.profiles.create("Jonas", rocket, makeActive = false)
            assertEquals("Mia", it.active)
            assertNotEquals(mia, jonas)
            assertTrue(it.profiles.choose(jonas))
            it.profiles.create("Lena", cat, makeActive = false)
            assertEquals("Jonas", it.active)
            assertEquals(listOf("Mia", "Jonas", "Lena"), it.names)
        }
    }

    @Test
    fun `with several profiles somebody has to choose, and the last one is known`() {
        session {
            it.profiles.load()
            it.profiles.create("Mia", cat)
            val jonas = it.profiles.create("Jonas", rocket)
            it.profiles.create("Lena", cat)
            assertTrue(it.profiles.choose(jonas))
            assertEquals("Jonas", it.active)
        }
        session {
            it.profiles.load()
            assertNull(it.active)
            assertEquals(listOf("Mia", "Jonas", "Lena"), it.names)
            assertEquals(
                listOf("Jonas", "Lena", "Mia"),
                it.profiles.profiles.value
                    ?.byLastUse
                    ?.map { profile -> profile.name },
            )
        }
    }

    @Test
    fun `the last one is known even when the clock was set back`() {
        session {
            it.profiles.load()
            val mia = it.profiles.create("Mia", cat)
            it.profiles.create("Jonas", rocket)
            now = 5
            it.profiles.choose(mia)
        }
        session {
            it.profiles.load()
            assertEquals(
                "Mia",
                it.profiles.profiles.value
                    ?.byLastUse
                    ?.first()
                    ?.name,
            )
        }
    }

    @Test
    fun `the first frame does not wait for the database`() {
        session {
            it.profiles.load()
            it.profiles.create("Mia", cat)
        }
        session {
            val busy = CompletableDeferred<Unit>()
            // Nothing can be read while the database is still opening.
            slow.busy = busy
            val loading = async(Dispatchers.Default) { it.profiles.load() }
            it.profiles.profiles
                .filterNotNull()
                .first()
            assertEquals("Mia", it.active)
            assertTrue(loading.isActive)
            busy.complete(Unit)
            loading.await()
            assertEquals("Mia", it.active)
        }
    }

    @Test
    fun `a lost or outdated copy is corrected from the database`() {
        session {
            it.profiles.load()
            it.profiles.create("Mia", cat)
        }
        FileSystem.SYSTEM.write(startFile) { writeUtf8("damaged") }
        session {
            it.profiles.load()
            assertEquals("Mia", it.active)
            it.store.write { watched.user.run("UPDATE profile SET name='Mia Maria'") }
        }
        session {
            it.profiles.load()
            assertEquals("Mia Maria", it.active)
            assertEquals(
                listOf("Mia Maria"),
                it.start.settings
                    .filterNotNull()
                    .first { settings -> settings.profiles?.single()?.name != "Mia" }
                    .profiles
                    ?.map { profile -> profile.name },
            )
        }
    }

    @Test
    fun `a profile with a PIN is never active without it`() {
        var id = ProfileId(0)
        session {
            it.profiles.load()
            id = it.profiles.create("Mia", cat)
            it.store.write { watched.user.run("UPDATE profile SET pin_hash=x'01', pin_salt=x'02'") }
        }
        session {
            it.profiles.load(resume = id)
            assertNull(it.active)
            assertFalse(it.profiles.choose(id))
            assertNull(it.active)
        }
    }

    /** Mia with the PIN 1234, who was watching last, and Jonas. */
    private fun withPin(block: suspend CoroutineScope.(Session, ProfileId, ProfileId) -> Unit) {
        var mia = ProfileId(0)
        var jonas = ProfileId(0)
        session {
            it.profiles.load()
            jonas = it.profiles.create("Jonas", rocket)
            mia = it.profiles.create("Mia", cat)
            it.profiles.setPin(mia, "1234")
            // Setting it does not lock out whoever is watching.
            assertEquals("Mia", it.active)
        }
        session {
            it.profiles.load(resume = mia)
            assertNull(it.active)
            block(it, mia, jonas)
        }
    }

    @Test
    fun `the PIN opens a profile until someone else is watching`() =
        withPin { it, mia, jonas ->
            assertEquals(PinCheck.Wrong(Duration.ZERO), it.profiles.enter(mia, "1235"))
            assertNull(it.active)
            assertEquals(PinCheck.Right, it.profiles.enter(mia, "1234"))
            assertEquals("Mia", it.active)
            // The window is made anew, for example when the device turns.
            it.profiles.load()
            it.profiles.setTheme(mia, "ember")
            assertEquals("Mia", it.active)

            assertTrue(it.profiles.choose(jonas))
            assertFalse(it.profiles.choose(mia))
            assertEquals("Jonas", it.active)
            it.profiles.enter(mia, "1234")
            it.profiles.create("Lena", cat)
            assertFalse(it.profiles.choose(mia))
        }

    @Test
    fun `the only profile stays open when it gets a PIN, and asks for it at the next start`() {
        session {
            it.profiles.load()
            it.profiles.create("Mia", cat)
        }
        session {
            it.profiles.load()
            // Active although nobody chose it.
            it.profiles.setPin(checkNotNull(it.profiles.active.first()), "1234")
            assertEquals("Mia", it.active)
        }
        session {
            it.profiles.load()
            assertNull(it.active)
        }
    }

    @Test
    fun `wrong attempts have to wait, also after a restart and with a changed clock`() {
        var mia = ProfileId(0)
        withPin { it, id, _ ->
            mia = id
            repeat(2) { _ -> assertEquals(PinCheck.Wrong(Duration.ZERO), it.profiles.checkPin(id, "0000")) }
            assertEquals(PinCheck.Wrong(30.seconds), it.profiles.checkPin(id, "0000"))
        }
        session {
            it.profiles.load()
            now += 10_000
            assertEquals(20.seconds, it.profiles.pinPause(mia))
            // Not even the right one counts now, and trying does not make it longer.
            assertEquals(PinCheck.Wrong(20.seconds), it.profiles.enter(mia, "1234"))
            assertNull(it.active)
            now = 0
            assertEquals(30.seconds, it.profiles.pinPause(mia))
            now = 31_000
            assertEquals(PinCheck.Wrong(1.minutes), it.profiles.checkPin(mia, "0000"))
            now += 60_000
            assertEquals(PinCheck.Right, it.profiles.checkPin(mia, "1234"))
            // The right one starts the count anew.
            assertEquals(PinCheck.Wrong(Duration.ZERO), it.profiles.checkPin(mia, "0000"))
        }
    }

    @Test
    fun `a PIN is stored only as a salted hash, and is changed and removed`() =
        withPin { it, mia, jonas ->
            fun stored(id: ProfileId) =
                watched.user.queryText(
                    "SELECT hex(pin_hash)||' '||hex(pin_salt) FROM profile WHERE id=${id.value} AND coalesce(pin_hash,pin_salt) IS NOT NULL",
                )
            it.profiles.setPin(jonas, "1234")
            val first = checkNotNull(stored(mia))
            assertNotEquals(first, stored(jonas))
            assertFalse("1234".encodeToByteArray().toHexString() in first)

            it.profiles.setPin(mia, "9876")
            assertEquals(PinCheck.Wrong(Duration.ZERO), it.profiles.enter(mia, "1234"))
            assertEquals(PinCheck.Right, it.profiles.enter(mia, "9876"))
            it.profiles.setPin(mia, null)
            assertNull(stored(mia))
            assertEquals("Mia", it.active)
            it.profiles.setPin(jonas, null)
            assertTrue(it.profiles.choose(jonas))
            assertTrue(it.profiles.choose(mia))
        }

    /** Every table that can hold something of a profile, and the profile in every row of it. */
    private fun rowsOf(profile: ProfileId): Map<String, Int> =
        UserDatabase.allTableNames().filterNot { it in SHARED_TABLES }.associateWith { table ->
            val columns = watched.user.rows("SELECT name FROM pragma_table_info('$table')")
            val owner =
                when {
                    table == "profile" -> "id=${profile.value}"
                    "profile_id" in columns -> "profile_id=${profile.value}"
                    else -> "title_id IN(SELECT id FROM title WHERE profile_id=${profile.value})"
                }
            checkNotNull(watched.user.queryText("SELECT count(*) FROM $table WHERE $owner")).toInt()
        }

    @Test
    fun `nothing of a deleted profile remains, and nothing of the others is lost`() {
        val ada = ProfileId(1)
        val ben = ProfileId(2)
        session {
            it.store.write { watched.user.fill(version = 1) }
            it.profiles.load()
            assertTrue(it.profiles.choose(ada))
            // Every table takes part, or this test would prove less than it says.
            assertEquals(emptySet(), rowsOf(ada).filterValues { count -> count == 0 }.keys)
            it.profiles.setTheme(ben, "ember")
            val before = watched.user.counts()
            val benHas = rowsOf(ben)

            it.profiles.delete(ada)
            assertEquals(emptySet(), rowsOf(ada).filterValues { count -> count > 0 }.keys)
            assertEquals(benHas, rowsOf(ben))
            // Titles, plays and the rest belong to one profile each, so no row is left without an owner either.
            assertEquals(
                benHas.filterValues { count -> count > 0 },
                watched.user.counts().filter { (table, count) ->
                    count > 0 &&
                        table !in SHARED_TABLES
                },
            )
            SHARED_TABLES.forEach { table -> assertEquals(before[table], watched.user.count(table)) }
            assertEquals("Ben", it.active)
        }
        // The copy for the first frame has nothing of Ada either.
        assertFalse("Ada" in FileSystem.SYSTEM.read(startFile) { readUtf8() })
        session {
            it.profiles.load()
            assertEquals(listOf("Ben"), it.names)
        }
    }

    @Test
    fun `with the last profile the add-ons go too, and its number is never used again`() {
        var ada = ProfileId(0)
        session {
            it.profiles.load()
            ada = it.profiles.create("Ada", cat)
            it.store.write {
                watched.user.run(
                    "INSERT INTO addon(id,url,manifest,manifest_at,installed_at) VALUES(1,'https://a.test/manifest.json','{}',1,1)",
                )
                watched.user.run("INSERT INTO profile_addon VALUES(${ada.value},1,0,1)")
            }
            it.profiles.delete(ada)
            assertEquals(emptyList(), it.names)
            assertNull(it.active)
            assertEquals(0, watched.user.count("addon"))
        }
        session {
            it.profiles.load()
            assertEquals(emptyList(), it.names)
            assertNotEquals(ada, it.profiles.create("Ben", cat))
        }
    }

    @Test
    fun `after a deletion somebody has to choose when several or a locked one are left`() =
        withPin { it, mia, jonas ->
            val lena = it.profiles.create("Lena", cat)
            it.profiles.delete(lena)
            assertNull(it.active)
            it.profiles.choose(jonas)
            it.profiles.delete(jonas)
            assertNull(it.active)
            assertEquals(PinCheck.Right, it.profiles.enter(mia, "1234"))
            it.profiles.delete(mia)
            assertEquals(emptyList(), it.names)
        }

    @Test
    fun `coming back after Android ended the app does not ask again`() {
        var mia = ProfileId(0)
        session {
            it.profiles.load()
            mia = it.profiles.create("Mia", cat)
            it.profiles.create("Jonas", rocket)
        }
        session {
            it.profiles.load(resume = mia)
            assertEquals("Mia", it.active)
        }
        session {
            it.profiles.load(resume = ProfileId(99))
            assertNull(it.active)
        }
    }

    @Test
    fun `name, avatar, theme and language are changed for one profile and known to the first frame`() {
        session {
            it.profiles.load()
            val mia = it.profiles.create("Mia", cat)
            val jonas = it.profiles.create("Jonas", rocket)
            it.profiles.edit(mia, " Mia Maria ", rocket)
            it.profiles.setTheme(mia, "ember")
            it.profiles.setLanguage(mia, AppLanguage.German)
            it.profiles.setTheme(jonas, "sapphire")
            it.profiles.setTheme(jonas, null)
            it.profiles.choose(mia)
        }
        session {
            val busy = CompletableDeferred<Unit>()
            slow.busy = busy
            val loading = async(Dispatchers.Default) { it.profiles.load() }
            val copy = it.profiles.profiles.filterNotNull().first()
            busy.complete(Unit)
            loading.await()
            val stored = checkNotNull(it.profiles.profiles.value)
            assertEquals(copy, stored)
            // While nobody is chosen, the app looks as it did for the last one.
            assertNull(stored.active)
            val mia = checkNotNull(stored.face)
            assertEquals("Mia Maria", mia.name)
            assertEquals(rocket, mia.avatar)
            assertEquals("ember" to AppLanguage.German, mia.theme to mia.language)
            assertEquals(listOf("ember", null), stored.all.map { profile -> profile.theme })
        }
    }

    @Test
    fun `the one Portuguese of older versions is Brazilian on a Brazilian device and European elsewhere`() {
        session {
            it.profiles.load()
            val mia = it.profiles.create("Mia", cat)
            // As an older version stored it: in the database and in the copy for the first frame.
            it.store.write { settingQueriesQueries.setProfileSetting(mia.value, "language", "pt") }
            val copy = checkNotNull(it.start.settings.filterNotNull().first().profiles)
            it.start.setProfiles(copy.map { profile -> profile.copy(language = "pt") })
        }
        for ((brazilian, expected) in listOf(true to AppLanguage.BrazilianPortuguese, false to AppLanguage.Portuguese)) {
            // The copy is read before the database opens, so it has to stay old for the second run as well.
            session(brazilian) {
                val copy = checkNotNull(it.start.settings.filterNotNull().first().profiles)
                it.start.setProfiles(copy.map { profile -> profile.copy(language = "pt") })
                val busy = CompletableDeferred<Unit>()
                slow.busy = busy
                val loading = async(Dispatchers.Default) { it.profiles.load() }
                val first = it.profiles.profiles.filterNotNull().first()
                busy.complete(Unit)
                loading.await()
                assertEquals(expected, first.face?.language, "first frame, Brazilian device: $brazilian")
                assertEquals(expected, it.profiles.profiles.value?.face?.language, "database, Brazilian device: $brazilian")
            }
        }
    }

    @Test
    fun `Portugal chosen on a Brazilian device stays Portugal`() {
        session(brazilian = true) {
            it.profiles.load()
            it.profiles.setLanguage(it.profiles.create("Mia", cat), AppLanguage.Portuguese)
        }
        session(brazilian = true) {
            it.profiles.load()
            assertEquals(AppLanguage.Portuguese, it.profiles.profiles.value?.face?.language)
        }
    }

    @Test
    fun `switching quickly ends with the last choice`() =
        session {
            it.profiles.load()
            val mia = it.profiles.create("Mia", cat)
            val jonas = it.profiles.create("Jonas", rocket)
            val first = async { it.profiles.choose(mia) }
            val second = async { it.profiles.choose(jonas) }
            first.await()
            second.await()
            assertEquals("Jonas", it.active)
        }

    @Test
    fun `a switch while the database is still opening counts more than who was there before`() {
        var mia = ProfileId(0)
        var jonas = ProfileId(0)
        session {
            it.profiles.load()
            mia = it.profiles.create("Mia", cat)
            jonas = it.profiles.create("Jonas", rocket)
        }
        session {
            val busy = CompletableDeferred<Unit>()
            slow.busy = busy
            val loading = async(Dispatchers.Default) { it.profiles.load(resume = mia) }
            it.profiles.profiles
                .filterNotNull()
                .first()
            assertEquals("Mia", it.active)
            val choosing = async(Dispatchers.Default) { it.profiles.choose(jonas) }
            it.profiles.active.first { active -> active == jonas }
            busy.complete(Unit)
            loading.await()
            choosing.await()
            assertEquals("Jonas", it.active)
        }
    }

    private companion object {
        /** What belongs to the device and not to one profile. */
        val SHARED_TABLES = setOf("addon", "device_setting")
    }
}
