package app.dodora.dodostream.core.data.platform

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/** Whether the device has a network. An add-on in the home network counts, so this does not ask for the internet. */
interface Connectivity {
    val online: Flow<Boolean>

    /** Whether data costs nothing extra in this network, as in most Wi-Fi networks. */
    val unmetered: Flow<Boolean> get() = online

    /** Where other devices at home reach this one, as an IPv4 address. Null without Wi-Fi and cable. */
    val homeAddress: Flow<String?> get() = flowOf(null)
}
