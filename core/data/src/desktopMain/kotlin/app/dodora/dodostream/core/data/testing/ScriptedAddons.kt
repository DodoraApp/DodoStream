package app.dodora.dodostream.core.data.testing

import app.dodora.dodostream.core.model.DodoJson
import app.dodora.dodostream.core.model.Manifest
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockEngineConfig
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.respondError
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.utils.io.ByteChannel
import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.writeFully
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.serialization.json.JsonObject
import java.net.ConnectException

/** One request as a scripted add-on sees it. [count] says how often this address was asked, beginning with 1. */
class AddonCall(
    val path: String,
    val count: Int,
) {
    private val parts = path.removePrefix("/").removeSuffix(".json").split("/")

    /** `manifest`, `catalog`, `meta`, `stream` or `subtitles`. */
    val resource: String = parts[0]
    val type: String = parts.getOrElse(1) { "" }
    val id: String = parts.getOrElse(2) { "" }

    /** What follows the ID, such as `skip` or `search`. */
    val extra: Map<String, String> =
        parts
            .getOrElse(3) { "" }
            .split("&")
            .filter { "=" in it }
            .associate { it.substringBefore("=") to it.substringAfter("=") }
}

/** What a scripted add-on does with a request. */
sealed interface AddonReply {
    data class Json(
        val body: String,
    ) : AddonReply

    /** [silentAfter] so many bytes the connection stands, but nothing comes any more. */
    class File(
        val bytes: ByteArray,
        val silentAfter: Int? = null,
    ) : AddonReply

    data class Status(
        val code: Int,
        val retryAfterSeconds: Int? = null,
    ) : AddonReply

    /** The server is not there. */
    data object Refuse : AddonReply

    /** The connection stands, but no answer ever comes. */
    data object Silence : AddonReply
}

/** An add-on in memory at its own host. What it does depends only on the request and its count, never on chance. */
class ScriptedAddon(
    val name: String,
    manifest: JsonObject,
    var delayMillis: Long = FAST_MILLIS,
    val host: String = "$name.test",
    internal val reply: (AddonCall) -> AddonReply,
) {
    val manifestUrl = "https://$host/manifest.json"

    /** For tests that begin with an installed add-on, also one that no longer answers. */
    val manifest: Manifest = DodoJson.decodeFromJsonElement(Manifest.serializer(), manifest)

    internal suspend fun answer(call: AddonCall): AddonReply {
        delay(delayMillis)
        return reply(call)
    }

    companion object {
        const val FAST_MILLIS = 50L
    }
}

/**
 * The network of a test: only [addons], [services] and [files] exist, and nothing leaves the computer. Delays run on the clock of the
 * dispatcher given to [engine]; with a test dispatcher eight seconds cost nothing.
 */
class ScriptedAddons(
    val addons: List<ScriptedAddon>,
    private val services: List<FakeService> = emptyList(),
    private val files: FakeFiles? = null,
) {
    private val counts = mutableMapOf<String, Int>()
    private val open = mutableMapOf<String, Int>()
    private val sent = mutableListOf<String>()
    private val most = mutableMapOf<String, Int>()
    private val sentHeaders = mutableListOf<Headers>()

    /** Every address that was asked, in order. A test states here what an action may cost. */
    val requests: List<String> get() = synchronized(this) { sent.toList() }

    /** What came with each of [requests]. */
    val headers: List<Headers> get() = synchronized(this) { sentHeaders.toList() }

    /** The most requests that were open at the same time, for all add-ons together. */
    val mostAtOnce: Int get() = synchronized(this) { most[ALL] ?: 0 }

    fun mostAtOnce(addon: ScriptedAddon): Int = synchronized(this) { most[addon.host] ?: 0 }

    fun engine(dispatcher: CoroutineDispatcher): HttpClientEngine =
        MockEngine(
            MockEngineConfig().apply {
                this.dispatcher = dispatcher
                addHandler { request ->
                    val server = files?.takeIf { it.host == request.url.host }
                    if (server == null) answer(request) else with(server) { respondTo(request, CoroutineScope(dispatcher)) }
                }
            },
        )

    private suspend fun MockRequestHandleScope.answer(request: HttpRequestData): HttpResponseData {
        services.find { it.knows(request.url.host) }?.let { service -> return with(service) { respondTo(request) } }
        val url = request.url.toString()
        val addon = addons.find { it.host == request.url.host }
        val count =
            synchronized(this@ScriptedAddons) {
                sent += url
                sentHeaders += request.headers
                (counts[url] ?: 0).plus(1).also { counts[url] = it }
            }
        // An unknown address fails like a missing page.
        if (addon == null) return respondError(HttpStatusCode.NotFound)
        val reply = whileOpen(addon.host) { addon.answer(AddonCall(request.url.encodedPath, count)) }
        return when (reply) {
            is AddonReply.Json -> {
                respond(reply.body, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
            }

            is AddonReply.Status -> {
                val headers = reply.retryAfterSeconds?.let { headersOf(HttpHeaders.RetryAfter, it.toString()) } ?: headersOf()
                respondError(HttpStatusCode.fromValue(reply.code), headers = headers)
            }

            is AddonReply.File -> {
                val body =
                    when (val end = reply.silentAfter) {
                        null -> ByteReadChannel(reply.bytes)
                        else -> ByteChannel(autoFlush = true).also { it.writeFully(reply.bytes, 0, end) }
                    }
                respond(body, HttpStatusCode.OK)
            }

            AddonReply.Refuse, AddonReply.Silence -> {
                error("Never gets here")
            }
        }
    }

    private suspend fun whileOpen(
        host: String,
        block: suspend () -> AddonReply,
    ): AddonReply {
        val keys = listOf(ALL, host)
        synchronized(this) {
            keys.forEach { key ->
                val now = (open[key] ?: 0) + 1
                open[key] = now
                most[key] = maxOf(now, most[key] ?: 0)
            }
        }
        try {
            val reply = block()
            if (reply == AddonReply.Refuse) throw ConnectException("Connection refused")
            if (reply == AddonReply.Silence) awaitCancellation()
            return reply
        } finally {
            synchronized(this) { keys.forEach { key -> open[key] = open.getValue(key) - 1 } }
        }
    }

    private companion object {
        const val ALL = "*"
    }
}
