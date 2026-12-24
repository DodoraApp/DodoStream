package app.dodora.dodostream

import android.app.Application
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowNetworkCapabilities

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class AndroidConnectivityTest {
    private val manager = RuntimeEnvironment.getApplication().getSystemService(ConnectivityManager::class.java)

    @Test
    fun `losing and getting a network is reported, and the callback is released`() =
        runTest(UnconfinedTestDispatcher()) {
            val network = checkNotNull(manager.activeNetwork)
            val values = mutableListOf<Boolean>()
            val job = launch { AndroidConnectivity(RuntimeEnvironment.getApplication()).online.toList(values) }
            shadowOf(manager).networkCallbacks.forEach { it.onLost(network) }
            shadowOf(manager).networkCallbacks.forEach { it.onAvailable(network) }

            assertEquals(listOf(true, false, true), values)
            job.cancel()
            assertTrue(shadowOf(manager).networkCallbacks.isEmpty())
        }

    @Test
    fun `a start without any network is offline`() =
        runTest(UnconfinedTestDispatcher()) {
            shadowOf(manager).setDefaultNetworkActive(false)
            shadowOf(manager).setActiveNetworkInfo(null)
            val values = mutableListOf<Boolean>()
            val job = launch { AndroidConnectivity(RuntimeEnvironment.getApplication()).online.toList(values) }

            assertEquals(listOf(false), values)
            job.cancel()
        }

    @Test
    fun `a network that costs is told from one that does not`() =
        runTest(UnconfinedTestDispatcher()) {
            val network = checkNotNull(manager.activeNetwork)
            val free = ShadowNetworkCapabilities.newInstance()
            shadowOf(free).addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
            val costly = ShadowNetworkCapabilities.newInstance()
            shadowOf(costly).removeCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
            shadowOf(manager).setNetworkCapabilities(network, free)
            val values = mutableListOf<Boolean>()
            val job = launch { AndroidConnectivity(RuntimeEnvironment.getApplication()).unmetered.toList(values) }
            shadowOf(manager).networkCallbacks.forEach { it.onCapabilitiesChanged(network, costly) }
            shadowOf(manager).networkCallbacks.forEach { it.onCapabilitiesChanged(network, free) }

            assertEquals(listOf(true, false, true), values)
            job.cancel()
            assertTrue(shadowOf(manager).networkCallbacks.isEmpty())
        }
}
