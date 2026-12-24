package app.dodora.dodostream.core.data.download

import app.dodora.dodostream.core.model.attempts.StreamLink
import app.dodora.dodostream.core.model.download.NoFile
import app.dodora.dodostream.core.model.download.noFile
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeoutConfig
import io.ktor.client.plugins.timeout
import io.ktor.client.request.header
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.URLParserException
import io.ktor.http.contentLength
import io.ktor.http.isSuccess
import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.readAvailable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeoutOrNull
import okio.BufferedSink
import okio.FileSystem
import okio.IOException
import okio.buffer
import okio.use
import kotlin.time.Duration.Companion.seconds

/** How one connection to the server of a file ended. */
internal sealed interface Fetched {
    data class Complete(
        val size: Long,
    ) : Fetched

    /** The server does not hand out the file at this address, or sends a page instead. */
    data object Refused : Fetched

    data object NotSavable : Fetched

    /** The device is full. */
    data object Full : Fetched

    /** The server or the connection gave up. What came so far stays, and the next connection goes on there. */
    data class Broken(
        val gotFurther: Boolean,
    ) : Fetched

    /** There is another file now, so the next connection begins anew. */
    data object Changed : Fetched
}

/**
 * Fetches one file over as many connections as it takes. The size of the unfinished file on the disk alone says where to go
 * on. It asks for the last bytes once more: if they or the length differ, there is another file behind the address.
 */
internal class FileFetcher(
    private val client: HttpClient,
    private val host: DownloadHost,
    private val fileSystem: FileSystem,
    private val elapsedMillis: () -> Long,
) {
    /** What the files that come in right now still need. */
    private val expected = mutableMapOf<String, Long>()

    fun size(file: String): Long = sizeOf(host.directory / file) ?: sizeOf(unfinished(file)) ?: 0

    fun isThere(file: String): Boolean = fileSystem.exists(host.directory / file)

    /** How much is missing on the device for [bytes] more. Zero or less if they fit. */
    fun missing(bytes: Long): Long = bytes + RESERVE - host.freeBytes()

    /** One connection. [knownTotal] is what an earlier one was told, [onProgress] gets the bytes on the disk and all of them. */
    suspend fun fetch(
        link: StreamLink,
        file: String,
        knownTotal: Long?,
        onProgress: suspend (Long, Long) -> Unit,
    ): Fetched {
        sizeOf(host.directory / file)?.let { return Fetched.Complete(it) }
        val part = unfinished(file)
        val before = sizeOf(part) ?: 0
        return try {
            fileSystem.createDirectories(host.directory)
            if (before > 0 && before == knownTotal) return complete(file, before)
            val from = (before - OVERLAP).coerceAtLeast(0)
            client
                .prepareGet(link.url) {
                    link.headers.forEach { (name, value) -> if (!name.equals(HttpHeaders.Range, ignoreCase = true)) header(name, value) }
                    // Compressed on the way, its length and its parts would mean something else.
                    headers[HttpHeaders.AcceptEncoding] = "identity"
                    if (from > 0) header(HttpHeaders.Range, "bytes=$from-")
                    timeout {
                        requestTimeoutMillis = HttpTimeoutConfig.INFINITE_TIMEOUT_MS
                        socketTimeoutMillis = SILENCE_TIMEOUT.inWholeMilliseconds
                    }
                }.execute { response -> receive(response, file, before, from, knownTotal, onProgress) }
        } catch (_: DiskException) {
            Fetched.Full
        } catch (_: URLParserException) {
            Fetched.Refused
        } catch (_: IllegalArgumentException) {
            // A header that cannot be sent.
            Fetched.Refused
        } catch (_: IOException) {
            Fetched.Broken(gotFurther = (sizeOf(part) ?: 0) > before)
        } finally {
            expected -= file
        }
    }

    private suspend fun receive(
        response: HttpResponse,
        file: String,
        before: Long,
        from: Long,
        knownTotal: Long?,
        onProgress: suspend (Long, Long) -> Unit,
    ): Fetched {
        val status = response.status
        if (status == HttpStatusCode.RequestedRangeNotSatisfiable) return startOver(file)
        if (status.value in TRY_LATER || status.value >= 500) return Fetched.Broken(gotFurther = false)
        if (!status.isSuccess()) return Fetched.Refused

        val range = response.headers[HttpHeaders.ContentRange]?.let(::parseRange)
        val goesOn = status == HttpStatusCode.PartialContent
        // Without support for ranges it comes from the beginning, which is slower but right.
        val start = if (goesOn) range?.start ?: return Fetched.NotSavable else 0
        val total = if (goesOn) range?.total else response.contentLength()
        if (goesOn && start != from) return startOver(file)

        val body = response.bodyAsChannel()
        val part = ByteArray(PART_BYTES)
        var count = body.next(part)
        if (start == 0L) {
            when (noFile(response.headers[HttpHeaders.ContentType], part.copyOf(count.coerceAtLeast(0)))) {
                NoFile.Playlist -> return Fetched.NotSavable
                NoFile.Page -> return Fetched.Refused
                null -> Unit
            }
        }
        if (total == null || total <= 0) return Fetched.NotSavable
        if (start > 0 && knownTotal != null && total != knownTotal) return startOver(file)

        val kept = if (start > 0) before else 0
        expected[file] = total - kept
        if (missing(expected.values.sum()) > 0) return Fetched.Full.also { onProgress(kept, total) }

        val overlap = if (start > 0) lastBytes(file, start, before) else ByteArray(0)
        var position = start
        open(file, append = start > 0).use { sink ->
            var told = elapsedMillis()
            onProgress(kept, total)
            while (count >= 0) {
                currentCoroutineContext().ensureActive()
                if (position + count > total) return Fetched.Broken(gotFurther = false)
                val known = (before - position).coerceIn(0, count.toLong()).toInt().takeIf { start > 0 } ?: 0
                if (!part.agreesWith(overlap, (position - start).toInt(), known)) {
                    sink.close()
                    return startOver(file)
                }
                onDisk { sink.write(part, known, count - known) }
                position += count
                expected[file] = total - position
                val now = elapsedMillis()
                if (now - told >= TELL_EVERY_MILLIS) {
                    told = now
                    onDisk { sink.emit() }
                    onProgress(maxOf(position, before.takeIf { start > 0 } ?: 0), total)
                    if (host.freeBytes() < RESERVE / 2) return Fetched.Full
                }
                count = body.next(part)
            }
            onDisk { sink.flush() }
        }
        onProgress(maxOf(position, kept), total)
        return if (position == total) complete(file, total) else Fetched.Broken(gotFurther = position > before)
    }

    /** Removes the unfinished file and lets the next connection begin at the start. */
    private fun startOver(file: String): Fetched {
        fileSystem.delete(unfinished(file))
        return Fetched.Changed
    }

    /** The file gets its name only when it is whole. */
    private fun complete(
        file: String,
        size: Long,
    ): Fetched {
        onDisk { fileSystem.atomicMove(unfinished(file), host.directory / file) }
        return Fetched.Complete(size)
    }

    private fun open(
        file: String,
        append: Boolean,
    ): BufferedSink =
        onDisk {
            val part = unfinished(file)
            (if (append) fileSystem.appendingSink(part) else fileSystem.sink(part)).buffer()
        }

    private fun lastBytes(
        file: String,
        from: Long,
        to: Long,
    ): ByteArray =
        fileSystem.openReadOnly(unfinished(file)).use { handle ->
            ByteArray((to - from).toInt()).also { bytes ->
                var read = 0
                while (read < bytes.size) {
                    val count = handle.read(from + read, bytes, read, bytes.size - read)
                    if (count < 0) break
                    read += count
                }
            }
        }

    /** Minus one at the end. Without a single byte for a while the connection counts as broken. */
    private suspend fun ByteReadChannel.next(part: ByteArray): Int =
        withTimeoutOrNull(SILENCE_TIMEOUT) { readAvailable(part) } ?: throw IOException("The download stands still")

    private fun unfinished(file: String) = host.directory / "$file$UNFINISHED"

    private fun sizeOf(path: okio.Path): Long? = fileSystem.metadataOrNull(path)?.size

    companion object {
        const val UNFINISHED = ".part"

        /** Stays free, because a device without any space stops working. */
        const val RESERVE = 200L * 1024 * 1024

        /** How much is asked for once more when a download goes on. */
        const val OVERLAP = 64L * 1024
        private const val PART_BYTES = 64 * 1024
        private const val TELL_EVERY_MILLIS = 1_000L

        /** Without a single byte. The whole download may take as long as it needs. */
        private val SILENCE_TIMEOUT = 30.seconds

        /** The server is only busy: timeout, too early, too many requests. */
        private val TRY_LATER = setOf(408, 425, 429)
    }
}

/** Writing failed, which says nothing about the server. */
private class DiskException(
    cause: IOException,
) : Exception(cause)

private inline fun <T> onDisk(block: () -> T): T =
    try {
        block()
    } catch (error: IOException) {
        throw DiskException(error)
    }

/** Whether the first [count] bytes are those of [known] from [offset] on. */
private fun ByteArray.agreesWith(
    known: ByteArray,
    offset: Int,
    count: Int,
): Boolean = (0 until count).all { this[it] == known[offset + it] }

private class ContentRange(
    val start: Long,
    val total: Long?,
)

private fun parseRange(header: String): ContentRange? {
    val match = Regex("""bytes\s+(\d+)-\d+/(\d+|\*)""").find(header) ?: return null
    return ContentRange(match.groupValues[1].toLong(), match.groupValues[2].toLongOrNull())
}
