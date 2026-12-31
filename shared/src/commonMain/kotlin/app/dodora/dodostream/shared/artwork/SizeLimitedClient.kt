package app.dodora.dodostream.shared.artwork

import coil3.annotation.ExperimentalCoilApi
import coil3.network.NetworkClient
import coil3.network.NetworkRequest
import coil3.network.NetworkResponse
import coil3.network.NetworkResponseBody
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import okio.Buffer
import okio.BufferedSink
import okio.FileSystem
import okio.ForwardingSink
import okio.IOException
import okio.Path
import okio.Sink
import okio.buffer
import okio.use

// Start value.
private const val MOST_BYTES = 8_000_000L

/**
 * Downloads no file above 8 MB, whether or not the server announces its length. The download breaks off there, so the
 * disk cache keeps nothing of it, and until the next start the file is not asked for again.
 */
@OptIn(ExperimentalCoilApi::class)
internal class SizeLimitedClient(
    private val client: NetworkClient,
) : NetworkClient {
    private val tooLarge = MutableStateFlow(emptySet<String>())

    override suspend fun <T> executeRequest(
        request: NetworkRequest,
        block: suspend (NetworkResponse) -> T,
    ): T {
        val url = request.url
        if (url in tooLarge.value) refuse()
        return client.executeRequest(request) { response ->
            if ((response.headers["Content-Length"]?.toLongOrNull() ?: 0) > MOST_BYTES) remember(url)
            block(response.copy(body = response.body?.let { LimitedBody(it, url) }))
        }
    }

    private fun remember(url: String): Nothing {
        tooLarge.update { it + url }
        refuse()
    }

    private fun refuse(): Nothing = throw IOException("The picture is too large")

    /** Passes the body on as it arrives and counts it. */
    private inner class LimitedBody(
        private val body: NetworkResponseBody,
        private val url: String,
    ) : NetworkResponseBody {
        override suspend fun writeTo(sink: BufferedSink) {
            val limited = limit(sink).buffer()
            body.writeTo(limited)
            limited.flush()
        }

        override suspend fun writeTo(
            fileSystem: FileSystem,
            path: Path,
        ) = fileSystem.sink(path).buffer().use { writeTo(it) }

        private fun limit(sink: Sink) =
            object : ForwardingSink(sink) {
                private var written = 0L

                override fun write(
                    source: Buffer,
                    byteCount: Long,
                ) {
                    written += byteCount
                    if (written > MOST_BYTES) remember(url)
                    super.write(source, byteCount)
                }
            }

        override fun close() = body.close()
    }
}
