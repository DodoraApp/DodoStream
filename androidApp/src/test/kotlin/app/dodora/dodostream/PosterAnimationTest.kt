package app.dodora.dodostream

import android.app.ActivityManager
import android.app.Application
import android.content.ComponentCallbacks2
import android.content.Context
import android.os.PowerManager
import app.dodora.dodostream.core.designsystem.component.AnimatedPictures
import app.dodora.dodostream.shared.artwork.createImageLoader
import coil3.gif.AnimatedImageDecoder
import io.ktor.client.HttpClient
import okio.Path.Companion.toPath
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
// The app's own start is not needed here.
@Config(application = Application::class)
class PosterAnimationTest {
    private val context: Context = RuntimeEnvironment.getApplication()
    private val pictures = AnimatedPictures()
    private val animation = PosterAnimation(context, pictures)

    @Before
    fun capableDevice() {
        val memory = ActivityManager.MemoryInfo().apply { totalMem = 3_000_000_000 }
        shadowOf(context.getSystemService(ActivityManager::class.java)).setMemoryInfo(memory)
    }

    @Test
    fun `power saving stops the posters until the app is back without it`() {
        val power = shadowOf(context.getSystemService(PowerManager::class.java))
        animation.refresh()
        assertNotNull(pictures.decoder)

        power.setIsPowerSaveMode(true)
        animation.refresh()
        assertNull(pictures.decoder)

        power.setIsPowerSaveMode(false)
        animation.refresh()
        assertNotNull(pictures.decoder)
    }

    @Test
    @Suppress("DEPRECATION") // Older versions of Android send this level.
    fun `low memory stops the posters for good, being hidden does not`() {
        animation.refresh()
        animation.onTrimMemory(ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN)
        animation.onTrimMemory(ComponentCallbacks2.TRIM_MEMORY_BACKGROUND)
        assertNotNull(pictures.decoder)

        animation.onTrimMemory(ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW)
        assertNull(pictures.decoder)
        animation.refresh()
        assertNull(pictures.decoder)
    }

    @Test
    fun `the image loader does not take in the decoder of the library by itself`() {
        val loader = createImageLoader(context, HttpClient(), "${context.cacheDir}/artwork".toPath())

        assertFalse(loader.components.decoderFactories.any { it is AnimatedImageDecoder.Factory })
        loader.shutdown()
    }
}
