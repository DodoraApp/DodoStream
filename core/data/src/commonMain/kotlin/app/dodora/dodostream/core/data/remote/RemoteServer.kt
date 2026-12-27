package app.dodora.dodostream.core.data.remote

import co.touchlab.kermit.Logger
import io.ktor.server.cio.CIO
import io.ktor.server.engine.EmbeddedServer
import io.ktor.server.engine.embeddedServer
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okio.IOException

private val log = Logger.withTag("RemoteServer")

private const val STOP_MILLIS = 1_000L

sealed interface RemoteState {
    /** The user, or somebody before, did not let the app into the home network. */
    data object Forbidden : RemoteState

    /** The device is in no network that a phone could be in, too. */
    data object NoNetwork : RemoteState

    /** A phone in the same network can open [url]. */
    data class Ready(
        val url: String,
    ) : RemoteState
}

/** The page that sets up this device from the browser of a phone. */
interface RemoteAccess {
    /** Null while nothing [run]s. */
    val state: StateFlow<RemoteState?>
    val phone: Flow<RemotePhone>

    /** The page can be opened exactly as long as this runs. */
    suspend fun run(): Nothing

    /** A phone may connect as long as this runs. */
    suspend fun invite(): Nothing

    fun disconnect()
}

/** Delivers the page itself, and only at [homeAddress], so no other network reaches it. */
class RemoteServer(
    private val homeAddress: Flow<String?>,
    private val allowHomeNetwork: suspend () -> Boolean,
    elapsedMillis: () -> Long,
    private val io: CoroutineDispatcher,
    private val content: RemoteContent,
) : RemoteAccess {
    private val pairing = RemotePairing(elapsedMillis)
    private val mutableState = MutableStateFlow<RemoteState?>(null)
    override val state = mutableState.asStateFlow()
    override val phone = pairing.phone

    /** The last one is gone before the next one starts, or its port would still be taken. */
    private val oneAtATime = Mutex()

    /** Kept after a break, so the page on the phone goes on working. Zero lets the system choose. */
    private var port = 0

    override suspend fun run(): Nothing =
        withContext(io) {
            oneAtATime.withLock {
                val watch = launch { pairing.watch() }
                val phone = launch { pairing.phone.collectLatest { content.onPhone(it) } }
                try {
                    if (allowHomeNetwork()) {
                        homeAddress.distinctUntilChanged().collectLatest { address ->
                            if (address == null) mutableState.value = RemoteState.NoNetwork else serve(address)
                        }
                    } else {
                        mutableState.value = RemoteState.Forbidden
                    }
                    awaitCancellation()
                } finally {
                    watch.cancel()
                    phone.cancel()
                    mutableState.value = null
                }
            }
        }

    override suspend fun invite(): Nothing = withContext(io) { pairing.invite() }

    override fun disconnect() = pairing.disconnect()

    private suspend fun serve(address: String) {
        val server = start(address, port) ?: start(address, 0)
        if (server == null) {
            mutableState.value = RemoteState.NoNetwork
            return
        }
        try {
            port =
                server.engine
                    .resolvedConnectors()
                    .first()
                    .port
            mutableState.value = RemoteState.Ready("http://$address:$port")
            awaitCancellation()
        } finally {
            // Waits until the port is free, which takes a moment on a slow device. Without a limit above 0 it would not wait at all.
            withContext(NonCancellable) { server.stopSuspend(gracePeriodMillis = 0, timeoutMillis = STOP_MILLIS) }
        }
    }

    /** Null if [port] is taken or the address has just gone. */
    private suspend fun start(
        address: String,
        port: Int,
    ): EmbeddedServer<*, *>? {
        val server = embeddedServer(CIO, port = port, host = address) { remotePages(address, pairing, content) }
        return try {
            server.startSuspend(wait = false)
        } catch (error: IOException) {
            log.w(error) { "The server could not start" }
            null
        }
    }
}
