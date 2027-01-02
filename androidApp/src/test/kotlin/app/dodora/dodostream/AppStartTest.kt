package app.dodora.dodostream

import android.content.Intent
import android.net.Uri
import android.os.LocaleList
import android.view.View
import app.dodora.dodostream.core.data.addons.AddonLinks
import app.dodora.dodostream.core.data.profile.ProfileStore
import app.dodora.dodostream.core.model.AppLink
import app.dodora.dodostream.core.model.profile.Avatar
import app.dodora.dodostream.core.model.settings.AppLanguage
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext
import org.koin.core.context.stopKoin
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import java.io.File
import java.util.Locale
import java.util.concurrent.CopyOnWriteArrayList

/** The real application and activity: wiring, settings file and first frame. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AppStartTest {
    private val crashes = CopyOnWriteArrayList<Throwable>()
    private val previousHandler = Thread.getDefaultUncaughtExceptionHandler()

    /** An error while composing ends the real app, but here it would only end up in the log. */
    @Before
    fun setUp() = Thread.setDefaultUncaughtExceptionHandler { _, error -> crashes += error }

    @After
    fun tearDown() {
        // Compose keeps its dispatcher for the whole process. Work left in it would block the app of the next test.
        ShadowLooper.idleMainLooper()
        Thread.setDefaultUncaughtExceptionHandler(previousHandler)
        stopKoin()
    }

    @Test
    fun `the app starts, reads its settings and survives a recreation`() {
        val app = RuntimeEnvironment.getApplication() as DodoApplication
        Robolectric.buildActivity(MainActivity::class.java).use { controller ->
            controller.setup()
            val profiles = GlobalContext.get().get<ProfileStore>().profiles
            waitFor { app.startSettings.settings.value != null && profiles.value != null }
            assertEquals(emptyList<Any>(), profiles.value?.all)
            assertNotNull(app.startSettings.settings.value)

            controller.recreate()
            ShadowLooper.idleMainLooper()
            val content = controller.get().findViewById<View>(android.R.id.content)
            assertEquals(View.VISIBLE, content.visibility)
        }
        assertEquals(emptyList<Throwable>(), crashes)
        assertEquals(false, File(app.filesDir, "start.json").exists())
    }

    @Test
    fun `the language of the profile is the one of the app, also after the device turns`() {
        val device = LocaleList.getDefault()
        val app = RuntimeEnvironment.getApplication() as DodoApplication
        // Two people, so the app stays on the question who is watching, where nothing moves.
        runBlocking {
            val before = ProfileStore(GlobalContext.get().get(), app.startSettings) { 1 }
            val _ = before.create("Mia", Avatar.stored("cat:green"))
            before.setLanguage(before.create("Jonas", Avatar.stored("dog:blue")), AppLanguage.German)
        }
        try {
            Robolectric.buildActivity(MainActivity::class.java).use { controller ->
                controller.setup()
                val profiles = GlobalContext.get().get<ProfileStore>()
                waitFor { profiles.profiles.value != null }
                waitFor { Locale.getDefault().language == "de" }
                assertEquals("de", Locale.getDefault().language)

                RuntimeEnvironment.setQualifiers("+land")
                LocaleList.setDefault(device)
                controller.configurationChange()
                waitFor { Locale.getDefault().language == "de" }
                assertEquals("de", Locale.getDefault().language)

                runBlocking { profiles.setLanguage(checkNotNull(profiles.profiles.value?.face).id, null) }
                waitFor { Locale.getDefault() == device[0] }
                assertEquals(device, LocaleList.getDefault())
            }
        } finally {
            LocaleList.setDefault(device)
        }
        assertEquals(emptyList<Throwable>(), crashes)
    }

    @Test
    fun `a profile on Portugal does not take the Brazilian locale of the device`() {
        RuntimeEnvironment.setQualifiers("+pt-rBR")
        val app = RuntimeEnvironment.getApplication() as DodoApplication
        runBlocking {
            val before = ProfileStore(GlobalContext.get().get(), app.startSettings) { 1 }
            before.setLanguage(before.create("Mia", Avatar.stored("cat:green")), AppLanguage.Portuguese)
        }
        Robolectric.buildActivity(MainActivity::class.java).use { controller ->
            controller.setup()
            waitFor { Locale.getDefault().toLanguageTag() == "pt-PT" }
            assertEquals("pt-PT", Locale.getDefault().toLanguageTag())
        }
        assertEquals(emptyList<Throwable>(), crashes)
    }

    @Test
    fun `a manifest link waits on a start and a new intent, and is not asked again after a recreation`() {
        val app = RuntimeEnvironment.getApplication() as DodoApplication
        val link = "stremio://addon.test/manifest.json"
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(link)).setClass(app, MainActivity::class.java)
        Robolectric.buildActivity(MainActivity::class.java, intent).use { controller ->
            controller.setup()
            val links = GlobalContext.get().get<AddonLinks>()
            waitFor { app.startSettings.settings.value != null }
            assertEquals(AppLink.Install(link), links.waiting.value)

            links.close()
            controller.recreate()
            ShadowLooper.idleMainLooper()
            assertEquals(null, links.waiting.value)

            val other = "stremio://other.test/manifest.json?key=1"
            controller.newIntent(Intent(Intent.ACTION_VIEW, Uri.parse(other)).setClass(app, MainActivity::class.java))
            ShadowLooper.idleMainLooper()
            assertEquals(AppLink.Install(other), links.waiting.value)

            controller.newIntent(
                Intent(Intent.ACTION_VIEW, Uri.parse("stremio://other.test/tt123")).setClass(app, MainActivity::class.java),
            )
            ShadowLooper.idleMainLooper()
            assertEquals(AppLink.Install(other), links.waiting.value)
        }
        assertEquals(emptyList<Throwable>(), crashes)
    }

    @Test
    fun `a link to a title or a search waits once, at the start and as a new intent`() {
        val app = RuntimeEnvironment.getApplication() as DodoApplication
        val view = { link: String -> Intent(Intent.ACTION_VIEW, Uri.parse(link)).setClass(app, MainActivity::class.java) }
        Robolectric.buildActivity(MainActivity::class.java, view("stremio:///detail/series/salt/salt%3A2%3A4")).use { controller ->
            controller.setup()
            val links = GlobalContext.get().get<AddonLinks>()
            waitFor { app.startSettings.settings.value != null }
            assertEquals(AppLink.Detail("series", "salt", "salt:2:4"), links.waiting.value)

            // Nobody is set up yet, so it waits, also while the window is made anew.
            controller.recreate()
            ShadowLooper.idleMainLooper()
            assertEquals(AppLink.Detail("series", "salt", "salt:2:4"), links.waiting.value)

            links.close()
            controller.recreate()
            ShadowLooper.idleMainLooper()
            assertEquals(null, links.waiting.value)

            controller.newIntent(view("stremio:///search?search=salt%20water"))
            ShadowLooper.idleMainLooper()
            assertEquals(AppLink.Search("salt water"), links.waiting.value)
        }
        assertEquals(emptyList<Throwable>(), crashes)
    }

    @Test
    fun `a link that comes along from the list of recent apps is ignored`() {
        val app = RuntimeEnvironment.getApplication() as DodoApplication
        val link = "stremio://addon.test/manifest.json"
        val fromHistory = { Intent(Intent.ACTION_VIEW, Uri.parse(link)).setClass(app, MainActivity::class.java) }
        val history = fromHistory().addFlags(Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY)
        Robolectric.buildActivity(MainActivity::class.java, history).use { controller ->
            controller.setup()
            val links = GlobalContext.get().get<AddonLinks>()
            waitFor { app.startSettings.settings.value != null }
            assertEquals(null, links.waiting.value)

            controller.newIntent(fromHistory().addFlags(Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY))
            ShadowLooper.idleMainLooper()
            assertEquals(null, links.waiting.value)
        }
        assertEquals(emptyList<Throwable>(), crashes)
    }

    /** The file is read on a real background thread. */
    private fun waitFor(condition: () -> Boolean) {
        val end = System.currentTimeMillis() + 5_000
        while (!condition() && System.currentTimeMillis() < end) {
            Thread.sleep(10)
            ShadowLooper.idleMainLooper()
        }
    }
}
