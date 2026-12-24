package app.dodora.dodostream.core.data.sync

import app.dodora.dodostream.core.data.sync.ServiceFailure.Reason
import app.dodora.dodostream.core.model.DodoJson
import io.ktor.client.HttpClient
import io.ktor.client.network.sockets.ConnectTimeoutException
import io.ktor.client.plugins.timeout
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.request
import io.ktor.client.statement.bodyAsText
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.SerializationException
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

internal class ServiceAnswer(
    val status: Int,
    val body: String,
    val headers: Headers,
) {
    val isSuccess get() = status in 200..299

    fun <T> read(type: DeserializationStrategy<T>): T {
        if (!isSuccess) throw ServiceFailure(if (status in INVALID) Reason.Invalid else Reason.Refused, detail = status.toString())
        return try {
            DodoJson.decodeFromString(type, body)
        } catch (_: SerializationException) {
            // The text of the error may quote the answer.
            throw ServiceFailure(Reason.Unreachable, detail = "unreadable answer")
        }
    }
}

private val INVALID = setOf(400, 404, 409, 413, 422)

/**
 * Requests to a tracking service. Reads are repeated when the service stumbles. A write is repeated only if it certainly
 * did not arrive, because a service may take the same viewing twice. Addresses, tokens and answers never reach the log.
 */
internal class ServiceHttp(
    private val client: HttpClient,
    private val online: Flow<Boolean>,
    private val elapsedMillis: () -> Long,
    private val io: CoroutineDispatcher,
    private val random: Random = Random,
) {
    private val writes = Mutex()
    private var lastWrite: Long? = null

    // Not called build: inside the builder that is Ktor's own function.
    suspend fun get(describe: HttpRequestBuilder.() -> Unit): ServiceAnswer = send(isWrite = false) { describe() }

    /** One after the other, a second apart: both services allow no more. */
    suspend fun post(describe: HttpRequestBuilder.() -> Unit): ServiceAnswer =
        writes.withLock {
            val rest = lastWrite?.let { it + WRITE_GAP_MILLIS - elapsedMillis() } ?: 0
            if (rest > 0) delay(rest.milliseconds)
            try {
                send(isWrite = true) {
                    method = HttpMethod.Post
                    describe()
                }
            } finally {
                lastWrite = elapsedMillis()
            }
        }

    private suspend fun send(
        isWrite: Boolean,
        describe: HttpRequestBuilder.() -> Unit,
    ): ServiceAnswer {
        var tries = 0
        while (true) {
            if (!online.first()) throw ServiceFailure(Reason.Offline)
            tries++
            val failure =
                try {
                    val answer = withContext(io) { ask(describe) }
                    failureOf(answer, isWrite) ?: return answer
                } catch (failure: ServiceFailure) {
                    // A lost answer to a question does no harm.
                    if (isWrite) failure else ServiceFailure(Reason.Unreachable, detail = failure.message)
                }
            val canRepeat = !isWrite || failure.reason == Reason.Busy
            val wait = failure.waitSeconds?.times(1_000) ?: backOff(tries)
            if (!canRepeat || tries == TRIES || wait > LONGEST_WAIT_MILLIS) throw failure
            delay(wait.milliseconds)
        }
    }

    private suspend fun ask(describe: HttpRequestBuilder.() -> Unit): ServiceAnswer {
        // Until the connection stands, nothing can have arrived.
        val response =
            try {
                client.request {
                    timeout {
                        requestTimeoutMillis = TIMEOUT.inWholeMilliseconds
                        socketTimeoutMillis = TIMEOUT.inWholeMilliseconds
                    }
                    describe()
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: ConnectTimeoutException) {
                throw ServiceFailure(Reason.Unreachable)
            } catch (error: Exception) {
                throw ServiceFailure(Reason.Unclear, detail = error::class.simpleName)
            }
        return try {
            ServiceAnswer(response.status.value, response.bodyAsText(), response.headers)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            throw ServiceFailure(Reason.Unclear, detail = error::class.simpleName)
        }
    }

    private fun failureOf(
        answer: ServiceAnswer,
        isWrite: Boolean,
    ): ServiceFailure? {
        val detail = answer.status.toString()
        return when {
            isWrite && answer.isLocked() -> ServiceFailure(Reason.Busy, LOCK_SECONDS, detail)
            answer.status == 429 -> tooMany(answer.headers[HttpHeaders.RetryAfter]?.trim()?.toLongOrNull(), detail)
            answer.status >= 500 -> ServiceFailure(if (isWrite) Reason.Unclear else Reason.Unreachable, detail = detail)
            else -> null
        }
    }

    /** Simkl answers the same for a short rush and for a used up day; only the wait tells them apart. */
    private fun tooMany(
        waitSeconds: Long?,
        detail: String,
    ) = ServiceFailure(if ((waitSeconds ?: 0) > LONGEST_RUSH_SECONDS) Reason.DailyLimit else Reason.Busy, waitSeconds, detail)

    private fun backOff(tries: Int): Long = (FIRST_WAIT_MILLIS shl (tries - 1)).let { it + random.nextLong(it / 4) }

    // Start values.
    private companion object {
        const val WRITE_GAP_MILLIS = 1_000L
        const val LOCK_SECONDS = 5L
        const val TRIES = 3
        const val FIRST_WAIT_MILLIS = 1_000L
        const val LONGEST_RUSH_SECONDS = 3_600L
        const val LONGEST_WAIT_MILLIS = 30_000L
        val TIMEOUT = 30.seconds
    }
}
