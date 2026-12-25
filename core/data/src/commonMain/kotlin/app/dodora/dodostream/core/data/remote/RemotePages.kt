package app.dodora.dodostream.core.data.remote

import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.ApplicationCallPipeline
import io.ktor.server.application.call
import io.ktor.server.request.header
import io.ktor.server.request.httpMethod
import io.ktor.server.request.path
import io.ktor.server.request.receiveChannel
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.response.respondBytes
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
import io.ktor.utils.io.core.readText
import io.ktor.utils.io.readBuffer

/**
 * What a phone sees and does. The server only carries it: what is on the screen and what an action means is decided
 * where the app decides it for itself.
 */
interface RemoteContent {
    /** The file of the page with this [name], or null when there is none. Everybody in the network may read it. */
    suspend fun file(name: String): ByteArray?

    /** What is there right now, as JSON for the connected phone. */
    suspend fun screen(): String

    /** Does the [action] with the [value] somebody typed. The answer is JSON, or null when there is no such action. */
    suspend fun act(
        action: List<String>,
        value: String,
    ): String?

    /** Called when the connected phone changes, so another one starts at the first page. */
    fun onPhone(phone: RemotePhone) {}
}

/** The page and the API behind it. Everything below `/api/` but the pairing itself needs the key of the connected phone. */
internal fun Application.remotePages(
    address: String,
    pairing: RemotePairing,
    content: RemoteContent,
) {
    intercept(ApplicationCallPipeline.Plugins) {
        val host = call.request.header(HttpHeaders.Host)
        // A page from the internet can point a name of its own at this address; the browser then still sends that name.
        val isForUs = host?.substringBeforeLast(':') == address
        // Whatever changes something must come from our page. A browser always says where such a request is from.
        val isFromUs = call.request.httpMethod == HttpMethod.Get || call.request.header(HttpHeaders.Origin) == "http://$host"
        val path = call.request.path()
        when {
            !isForUs || !isFromUs -> {
                call.respond(HttpStatusCode.Forbidden)
                return@intercept finish()
            }

            path.startsWith("/api/") && path != PAIR && !pairing.knows(call.request.cookies[KEY]) -> {
                call.respond(HttpStatusCode.Unauthorized)
                return@intercept finish()
            }
        }
        call.response.header(HttpHeaders.CacheControl, "no-store")
        call.response.header("X-Content-Type-Options", "nosniff")
        call.response.header("Content-Security-Policy", "default-src 'self'; img-src https: http:; frame-ancestors 'none'")
        call.response.header("Referrer-Policy", "no-referrer")
    }
    routing {
        get("/{name?}") {
            val name = call.parameters["name"] ?: "index.html"
            val file = content.file(name) ?: return@get call.respond(HttpStatusCode.NotFound)
            call.respondBytes(file, contentType(name))
        }
        post(PAIR) {
            when (val answer = pairing.pair(call.text(SHORT_TEXT_BYTES).orEmpty())) {
                is PairingAnswer.Welcome -> {
                    // Out of reach for scripts, and never sent along by another site.
                    call.response.cookies.append(KEY, answer.key, path = "/", httpOnly = true, extensions = mapOf("SameSite" to "Strict"))
                    call.respond(HttpStatusCode.NoContent)
                }

                PairingAnswer.Wrong -> {
                    call.respond(HttpStatusCode.Forbidden)
                }

                PairingAnswer.Blocked -> {
                    call.respond(HttpStatusCode.TooManyRequests)
                }
            }
        }
        get("/api/screen") { call.respondText(content.screen(), ContentType.Application.Json) }
        post("/api/act/{action...}") {
            val value = call.text(LONG_TEXT_BYTES) ?: return@post call.respond(HttpStatusCode.PayloadTooLarge)
            val answer = content.act(call.parameters.getAll("action").orEmpty(), value)
            if (answer == null) call.respond(HttpStatusCode.NotFound) else call.respondText(answer, ContentType.Application.Json)
        }
        post("/api/leave") {
            pairing.disconnect()
            call.respond(HttpStatusCode.NoContent)
        }
    }
}

private fun contentType(name: String) =
    when (name.substringAfterLast('.')) {
        "html" -> ContentType.Text.Html
        "css" -> ContentType.Text.CSS
        "js" -> ContentType.Text.JavaScript
        "json" -> ContentType.Application.Json
        else -> ContentType.Font.Any
    }

/** What was sent, or null when that is more than [most] bytes. It is not read to the end then. */
private suspend fun ApplicationCall.text(most: Long): String? {
    val sent = receiveChannel().readBuffer(most + 1)
    return if (sent.size > most) null else sent.readText()
}

private const val SHORT_TEXT_BYTES = 64L

/** Some add-ons keep all their settings in the address. */
private const val LONG_TEXT_BYTES = 64 * 1024L
private const val PAIR = "/api/pair"
private const val KEY = "dodo"
