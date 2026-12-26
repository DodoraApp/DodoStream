package app.dodora.dodostream.core.data.subtitles

import app.dodora.dodostream.core.data.request.RequestError
import app.dodora.dodostream.core.data.request.RequestError.Reason
import app.dodora.dodostream.core.model.subtitles.SubtitleTimeline
import app.dodora.dodostream.core.model.subtitles.parseSubtitles
import app.dodora.dodostream.core.model.tracks.SubtitleAddress
import app.dodora.dodostream.core.model.tracks.TrackLanguage
import co.touchlab.kermit.Logger
import io.ktor.client.HttpClient
import io.ktor.client.plugins.timeout
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.charset
import io.ktor.http.contentLength
import io.ktor.http.contentType
import io.ktor.utils.io.readBuffer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.io.readByteArray
import kotlin.time.Duration.Companion.seconds

private val log = Logger.withTag("Subtitles")

/** Loads the subtitle files of the add-ons and gets them ready to show, all off the main thread. */
class SubtitleFiles(
    private val httpClient: HttpClient,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    /**
     * The file at [address], which is said to be in [language]; that helps with old files that do not name their
     * characters. Throws a [RequestError] that says why there is none; it never contains the address.
     */
    suspend fun load(
        address: SubtitleAddress,
        language: TrackLanguage? = null,
    ): SubtitleTimeline =
        withContext(io) {
            try {
                read(address, language)
            } catch (error: RequestError) {
                log.w { "A subtitle file failed: ${error.message}" }
                throw error
            }
        }

    private suspend fun read(
        address: SubtitleAddress,
        language: TrackLanguage?,
    ): SubtitleTimeline {
        val isWeb = listOf("http://", "https://").any { address.url.startsWith(it, ignoreCase = true) }
        if (!isWeb) throw RequestError(Reason.BadAddress)
        val file =
            try {
                fetch(address)
            } catch (error: RequestError) {
                if (error.reason != Reason.NoConnection) throw error
                delay(SECOND_TRY)
                fetch(address)
            }
        return SubtitleTimeline(parseSubtitles(decodeSubtitles(file.bytes, file.charset, language)))
            .also { if (it.isEmpty) throw RequestError(Reason.Unreadable) }
    }

    private class LoadedFile(
        val bytes: ByteArray,
        /** What the server says about the characters. */
        val charset: String?,
    )

    private suspend fun fetch(address: SubtitleAddress): LoadedFile =
        try {
            withTimeoutOrNull(LIMIT) {
                httpClient
                    .prepareGet(address.url) { timeout { socketTimeoutMillis = LIMIT.inWholeMilliseconds } }
                    .execute(::receive)
            } ?: throw RequestError(Reason.TooSlow)
        } catch (error: CancellationException) {
            throw error
        } catch (error: RequestError) {
            throw error
        } catch (error: Exception) {
            // Only the kind of error: its text often holds the address.
            throw RequestError(Reason.NoConnection, detail = error::class.simpleName)
        }

    private suspend fun receive(response: HttpResponse): LoadedFile {
        val status = response.status.value
        if (status >= 500) throw RequestError(Reason.NoConnection, detail = status.toString())
        if (status !in 200..299) throw RequestError(Reason.Refused, detail = status.toString())
        val tooLarge = RequestError(Reason.Unreadable, detail = "too large")
        if ((response.contentLength() ?: 0) > LIMIT_BYTES) throw tooLarge
        // Not every server names the size, and none has to be right.
        val bytes = response.bodyAsChannel().readBuffer(LIMIT_BYTES + 1).readByteArray()
        if (bytes.size > LIMIT_BYTES) throw tooLarge
        val charset = runCatching { response.contentType()?.charset()?.toString() }.getOrNull()
        return LoadedFile(bytes, charset)
    }

    // All start values.
    companion object {
        /** The longest films stay below 300 kB. */
        const val LIMIT_BYTES = 4_000_000L
        val LIMIT = 20.seconds
        val SECOND_TRY = 1.seconds
    }
}
