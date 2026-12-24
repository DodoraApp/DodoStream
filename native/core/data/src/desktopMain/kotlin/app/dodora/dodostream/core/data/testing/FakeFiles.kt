package app.dodora.dodostream.core.data.testing

import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.respondError
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headers
import io.ktor.utils.io.ByteChannel
import io.ktor.utils.io.writeFully
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.IOException

/** A request for a file as its server sees it. */
class FileCall(
    val path: String,
    val headers: Map<String, String>,
) {
    /** The first byte that was asked for, or null for the whole file. */
    val from: Int? get() = headers["Range"]?.removePrefix("bytes=")?.substringBefore('-')?.toInt()
}

/** One file and how its server behaves. All of it can change between two requests. */
class ServedFile(
    var bytes: ByteArray,
    var type: String = "video/mp4",
) {
    var status: Int? = null
    var supportsRanges = true
    var tellsLength = true

    /** So many answers break off after this number of bytes. */
    var breaksAfter: Int? = null
    var breaks: Int = Int.MAX_VALUE

    /** After this number of bytes nothing comes any more, but the connection stands. */
    var silentAfter: Int? = null

    /** While it holds a number, an answer sends only so many bytes and then waits. */
    val holdAt = MutableStateFlow<Int?>(null)
}

/** The server behind the links of the add-ons, with files of a few bytes that arrive on the clock of the test. */
class FakeFiles(
    vararg files: Pair<String, ServedFile>,
    val host: String = "files.test",
) {
    val files = files.toMap().toMutableMap()
    private val asked = mutableListOf<FileCall>()

    val calls: List<FileCall> get() = synchronized(this) { asked.toList() }

    fun url(path: String) = "https://$host/$path"

    internal suspend fun MockRequestHandleScope.respondTo(
        request: HttpRequestData,
        scope: CoroutineScope,
    ): HttpResponseData {
        val path = request.url.encodedPath.removePrefix("/")
        val call = FileCall(path, request.headers.entries().associate { (name, values) -> name to values.first() })
        synchronized(this@FakeFiles) { asked += call }
        delay(ANSWER_MILLIS)
        val file = files[path] ?: return respondError(HttpStatusCode.NotFound)
        file.status?.let { return respondError(HttpStatusCode.fromValue(it)) }
        val bytes = file.bytes
        val from = call.from?.takeIf { file.supportsRanges } ?: 0
        if (from > 0 && from >= bytes.size) return respondError(HttpStatusCode.RequestedRangeNotSatisfiable)
        val body = ByteChannel(autoFlush = true)
        scope.launch { send(file, bytes, from, body) }
        return respond(
            body,
            if (from > 0) HttpStatusCode.PartialContent else HttpStatusCode.OK,
            headers {
                append(HttpHeaders.ContentType, file.type)
                if (from > 0) append(HttpHeaders.ContentRange, "bytes $from-${bytes.size - 1}/${bytes.size}")
                if (file.tellsLength) append(HttpHeaders.ContentLength, "${bytes.size - from}")
            },
        )
    }

    private suspend fun send(
        file: ServedFile,
        bytes: ByteArray,
        from: Int,
        body: ByteChannel,
    ) {
        val breakAt = file.breaksAfter?.takeIf { file.breaks > 0 }?.also { file.breaks-- }
        var position = from
        try {
            while (position < bytes.size) {
                val hold = file.holdAt.value
                if (hold != null && position >= hold) {
                    file.holdAt.first { it == null || it > position }
                    continue
                }
                if (breakAt != null && position >= breakAt) {
                    body.cancel(IOException("Connection reset"))
                    return
                }
                val stop = listOfNotNull(bytes.size, hold, breakAt, file.silentAfter, position + PART_BYTES).filter { it > position }.min()
                if (file.silentAfter?.let { position >= it } == true) return
                body.writeFully(bytes, position, stop)
                position = stop
                delay(PART_MILLIS)
            }
            body.flushAndClose()
        } catch (_: IOException) {
            // The app has hung up.
        }
    }

    private companion object {
        const val ANSWER_MILLIS = 20L
        const val PART_BYTES = 16 * 1024
        const val PART_MILLIS = 20L
    }
}
