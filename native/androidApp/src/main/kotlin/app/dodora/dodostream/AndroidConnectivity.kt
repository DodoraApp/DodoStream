package app.dodora.dodostream

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import app.dodora.dodostream.core.data.platform.Connectivity
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

/** Follows the default network of the device. */
class AndroidConnectivity(
    context: Context,
) : Connectivity {
    private val manager = context.getSystemService(ConnectivityManager::class.java)

    override val online: Flow<Boolean> =
        callbackFlow {
            val callback =
                object : ConnectivityManager.NetworkCallback() {
                    override fun onAvailable(network: Network) {
                        trySend(true)
                    }

                    override fun onLost(network: Network) {
                        trySend(false)
                    }
                }
            // Without any network the callback stays silent, so the first value is asked for.
            trySend(manager.activeNetwork != null)
            manager.registerDefaultNetworkCallback(callback)
            awaitClose { manager.unregisterNetworkCallback(callback) }
        }

    /** Counts as one that costs until the system says otherwise. */
    override val unmetered: Flow<Boolean> =
        callbackFlow {
            val callback =
                object : ConnectivityManager.NetworkCallback() {
                    override fun onCapabilitiesChanged(
                        network: Network,
                        networkCapabilities: NetworkCapabilities,
                    ) {
                        trySend(networkCapabilities.isUnmetered)
                    }

                    override fun onLost(network: Network) {
                        trySend(false)
                    }
                }
            trySend(manager.getNetworkCapabilities(manager.activeNetwork)?.isUnmetered == true)
            manager.registerDefaultNetworkCallback(callback)
            awaitClose { manager.unregisterNetworkCallback(callback) }
        }.distinctUntilChanged()

    private val NetworkCapabilities.isUnmetered get() = hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
}
