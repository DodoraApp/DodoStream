package app.dodora.dodostream.core.data.testing

import app.dodora.dodostream.core.model.DodoJson
import app.dodora.dodostream.core.model.sync.TrackingService
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockEngineConfig
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.Url
import io.ktor.http.headersOf
import io.ktor.http.parseQueryString
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.serialization.json.JsonObject
import java.io.IOException

/** A request as a tracking service sees it. */
class ServiceCall(
    val method: String,
    val url: Url,
    val headers: Map<String, String>,
    val body: String,
) {
    val path: String get() = url.encodedPath
    val token: String? get() = headers["Authorization"]?.removePrefix("Bearer ")
    val json: JsonObject by lazy {
        if (body.isEmpty()) {
            JsonObject(
                emptyMap(),
            )
        } else {
            DodoJson.decodeFromString(JsonObject.serializer(), body)
        }
    }
    val form: Map<String, String> by lazy { parseQueryString(body).entries().associate { (key, values) -> key to values.first() } }

    fun query(name: String): String? = url.parameters[name]

    override fun toString() = "$method $path"
}

class ServiceReply(
    val status: Int,
    val body: String = "",
    val headers: Map<String, String> = emptyMap(),
)

/**
 * A tracking service in memory. It has a state: what is sent can be fetched again. [elapsedMillis] is the clock of the
 * test, so limits that take seconds cost nothing.
 */
abstract class FakeService(
    val service: TrackingService,
    protected val hosts: Set<String>,
    protected val nowMillis: () -> Long,
    protected val elapsedMillis: () -> Long,
) {
    private val sent = mutableListOf<ServiceCall>()

    /** Every request, in order. */
    val calls: List<ServiceCall> get() = synchronized(this) { sent.toList() }
    val reads: Int get() = calls.count { it.method == "GET" }

    /** Decides about a request before the service does; null lets it through. */
    var before: (ServiceCall) -> ServiceReply? = { null }

    /** The service does what it is told, but its answer gets lost if this says so. */
    var losesAnswer: (ServiceCall) -> Boolean = { false }

    /** Every refused request because of a limit. A well-behaved app has none. */
    var refusals = 0
        protected set

    fun forgetCalls() = synchronized(this) { sent.clear() }

    fun knows(host: String): Boolean = host in hosts

    internal suspend fun MockRequestHandleScope.respondTo(request: HttpRequestData): HttpResponseData {
        check(request.url.host in hosts) { "Nobody is at ${request.url.host}" }
        val call =
            ServiceCall(
                request.method.value,
                request.url,
                request.headers.entries().associate { (name, values) -> name to values.first() },
                request.body.toByteArray().decodeToString(),
            )
        delay(ANSWER_MILLIS)
        val reply =
            synchronized(this@FakeService) {
                sent += call
                before(call) ?: reply(call)
            }
        if (losesAnswer(call)) throw IOException("Connection reset")
        val headers = reply.headers + (HttpHeaders.ContentType to "application/json")
        return respond(
            reply.body,
            HttpStatusCode.fromValue(reply.status),
            headersOf(
                *headers
                    .map { (key, value) ->
                        key to listOf(value)
                    }.toTypedArray(),
            ),
        )
    }

    /** Runs alone. */
    protected abstract fun reply(call: ServiceCall): ServiceReply

    private companion object {
        const val ANSWER_MILLIS = 50L
    }
}

/** A network with nothing but these services. */
fun List<FakeService>.engine(dispatcher: CoroutineDispatcher): HttpClientEngine =
    MockEngine(
        MockEngineConfig().apply {
            this.dispatcher = dispatcher
            addHandler { request ->
                val service = checkNotNull(find { it.knows(request.url.host) }) { "Nobody is at ${request.url.host}" }
                with(service) { respondTo(request) }
            }
        },
    )
