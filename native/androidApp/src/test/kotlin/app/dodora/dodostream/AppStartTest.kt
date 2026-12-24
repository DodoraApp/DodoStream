package app.dodora.dodostream

import android.os.LocaleList
import android.view.View
import app.dodora.dodostream.core.data.profile.ProfileStore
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

    /** The file is read on a real background thread. */
    private fun waitFor(condition: () -> Boolean) {
        val end = System.currentTimeMillis() + 5_000
        while (!condition() && System.currentTimeMillis() < end) {
            Thread.sleep(10)
            ShadowLooper.idleMainLooper()
        }
    }
}
