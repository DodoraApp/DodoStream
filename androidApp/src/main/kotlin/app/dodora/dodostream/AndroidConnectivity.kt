package app.dodora.dodostream

import android.content.Context
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import app.dodora.dodostream.core.data.platform.Connectivity
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import java.net.Inet4Address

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

    /** Not the default network, because that may be a VPN, whose address no phone at home can reach. */
    override val homeAddress: Flow<String?> =
        callbackFlow {
            val addresses = linkedMapOf<Network, String>()
            val callback =
                object : ConnectivityManager.NetworkCallback() {
                    override fun onLinkPropertiesChanged(
                        network: Network,
                        linkProperties: LinkProperties,
                    ) {
                        val address = linkProperties.homeAddress
                        if (address == null) addresses.remove(network) else addresses[network] = address
                        trySend(addresses.values.firstOrNull())
                    }

                    override fun onLost(network: Network) {
                        addresses.remove(network)
                        trySend(addresses.values.firstOrNull())
                    }
                }
            // Without such a network the callback stays silent, so the first value is asked for.
            val active = manager.activeNetwork
            trySend(if (manager.getNetworkCapabilities(active).isAtHome) manager.getLinkProperties(active)?.homeAddress else null)
            val request =
                NetworkRequest
                    .Builder()
                    .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                    .addTransportType(NetworkCapabilities.TRANSPORT_ETHERNET)
                    .build()
            manager.registerNetworkCallback(request, callback)
            awaitClose { manager.unregisterNetworkCallback(callback) }
        }.distinctUntilChanged()

    private val LinkProperties.homeAddress
        get() =
            linkAddresses
                .map { it.address }
                .firstOrNull { it is Inet4Address && it.isSiteLocalAddress }
                ?.hostAddress

    private val NetworkCapabilities?.isAtHome
        get() =
            this != null && !hasTransport(NetworkCapabilities.TRANSPORT_VPN) &&
                (hasTransport(NetworkCapabilities.TRANSPORT_WIFI) || hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET))

    private val NetworkCapabilities.isUnmetered get() = hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
}
