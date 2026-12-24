package app.dodora.dodostream.core.data.sync

import app.dodora.dodostream.core.data.db.UserStore
import app.dodora.dodostream.core.data.platform.PlatformEnvironment
import io.ktor.client.HttpClient
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow

/** The connections to the services this build has an app ID for. Without one a service does not appear in the app. */
fun connections(
    environment: PlatformEnvironment,
    httpClient: HttpClient,
    store: UserStore,
    vault: TokenVault,
    online: Flow<Boolean>,
    nowMillis: () -> Long,
    elapsedMillis: () -> Long,
    io: CoroutineDispatcher,
): Connections {
    // One each, because the limits are per service.
    fun http() = ServiceHttp(httpClient, online, elapsedMillis, io)
    val userAgent = "DodoStream/${environment.appVersion}"
    val clients =
        listOfNotNull(
            environment.traktClientId?.takeIf { it.isNotBlank() }?.let { TraktClient(http(), it, userAgent, nowMillis) },
            environment.simklClientId?.takeIf { it.isNotBlank() }?.let {
                SimklClient(http(), it, environment.appVersion, userAgent, nowMillis)
            },
        )
    return Connections(store, vault, clients, online, nowMillis, elapsedMillis, io)
}
