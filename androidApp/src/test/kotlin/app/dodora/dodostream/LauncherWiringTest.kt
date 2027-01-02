package app.dodora.dodostream

import android.content.pm.PackageManager
import android.media.tv.TvContract.Channels
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import app.dodora.dodostream.core.data.profile.ProfileStore
import app.dodora.dodostream.core.model.profile.Avatar
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext
import org.koin.core.context.stopKoin
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The real application: its rows reach the TV provider. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LauncherWiringTest {
    private val app = RuntimeEnvironment.getApplication() as DodoApplication
    private val tv = FakeTvProvider.install(app)

    @Before
    fun prepare() {
        shadowOf(app.packageManager).setSystemFeature(PackageManager.FEATURE_LEANBACK, true)
        WorkManagerTestInitHelper.initializeTestWorkManager(app)
    }

    @After
    fun tearDown() = stopKoin()

    @Test
    fun `the worker writes the row to continue watching of the first profile`() =
        runBlocking {
            val _ = ProfileStore(GlobalContext.get().get(), app.startSettings) { 1 }.create("Mia", Avatar.stored("cat:green"))

            val _ = TestListenableWorkerBuilder<LauncherWorker>(app).build().doWork()

            val channel = tv.channels.values.single()
            assertEquals("1/continue", channel.getAsString(Channels.COLUMN_INTERNAL_PROVIDER_ID))
        }
}
