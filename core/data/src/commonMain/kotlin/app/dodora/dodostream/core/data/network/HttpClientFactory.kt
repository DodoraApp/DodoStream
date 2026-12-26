package app.dodora.dodostream.core.data.network

import app.dodora.dodostream.core.model.DodoJson
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.HttpClientEngineFactory
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json

/** Creates the app's shared Ktor client with JSON negotiation and request timeouts (retries live in the clients). */
fun createDodoHttpClient(engine: HttpClientEngine): HttpClient = HttpClient(engine) { configureDodoClient() }

fun createDodoHttpClient(engineFactory: HttpClientEngineFactory<*>): HttpClient = HttpClient(engineFactory) { configureDodoClient() }

private fun io.ktor.client.HttpClientConfig<*>.configureDodoClient() {
    expectSuccess = false
    install(ContentNegotiation) { json(DodoJson) }
    install(HttpTimeout)
}
