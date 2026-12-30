package app.dodora.dodostream.core.data.request

import app.dodora.dodostream.core.data.request.RequestError.Reason
import co.touchlab.kermit.Logger
import io.ktor.client.HttpClient
import io.ktor.client.network.sockets.ConnectTimeoutException
import io.ktor.client.network.sockets.SocketTimeoutException
import io.ktor.client.plugins.timeout
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.Url
import io.ktor.http.fromHttpToGmtDate
import io.ktor.http.hostWithPort
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds

private val log = Logger.withTag("Requests")

/**
 * The one way to the add-ons. The more important request goes first, the same request runs once for everybody who waits
 * for it, and an add-on that keeps failing is left alone for a while.
 */
class RequestLayer(
    private val httpClient: HttpClient,
    private val online: Flow<Boolean>,
    private val nowMillis: () -> Long,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val random: Random = Random.Default,
) {
    /** One request on its way, with everybody who waits for it. */
    private class Flight {
        val answer = CompletableDeferred<Result<RawAnswer>>()
        val waiting = mutableListOf<Importance>()
        val importance get() = waiting.minOrNull() ?: Importance.Background
        var job: Job? = null
    }

    /** One try in the queue. */
    private class Ticket(
        val flight: Flight,
        val host: String,
    ) {
        val admitted = CompletableDeferred<Unit>()
    }

    private class Failures(
        val since: Long,
        val count: Int,
        val restUntil: Long,
    )

    /** What one try led to. */
    private sealed interface Outcome {
        class Answered(
            val answer: RawAnswer,
        ) : Outcome

        /** The server is there and says no; asking again changes nothing. */
        class Rejected(
            val error: RequestError,
        ) : Outcome

        class Failed(
            val error: RequestError,
            val waitMillis: Long? = null,
        ) : Outcome
    }

    // Everything below is touched only on this dispatcher, one step at a time.
    private val confined = io.limitedParallelism(1)
    private val scope = CoroutineScope(SupervisorJob() + confined)
    private val flights = mutableMapOf<AddonRequest, Flight>()
    private val queue = mutableListOf<Ticket>()
    private val running = mutableMapOf<String, Int>()
    private val failures = mutableMapOf<String, Failures>()

    private val mutableHealth = MutableStateFlow(emptyMap<String, Long?>())

    /**
     * The add-ons asked since the start, by manifest URL: the time of the first failure for one that rested and has not
     * answered since, null for one that answers.
     */
    val health: StateFlow<Map<String, Long?>> = mutableHealth.asStateFlow()

    /**
     * Answers [request] or throws a [RequestError]. Cancelling the caller takes back only its own interest; the request
     * ends when nobody waits any more.
     */
    suspend fun fetch(
        request: AddonRequest,
        importance: Importance,
    ): RawAnswer =
        withContext(confined) {
            val flight = flights.getOrPut(request) { Flight() }
            flight.waiting += importance
            if (flight.job == null) flight.job = scope.launch { fly(request, flight) }
            // Another caller may have made a waiting request more important.
            admit()
            try {
                flight.answer.await().getOrThrow()
            } finally {
                flight.waiting -= importance
                if (flight.waiting.isEmpty()) {
                    land(request, flight)
                    flight.job?.cancel()
                }
            }
        }

    /** Ends the rest of an add-on, because the user wants to try again. */
    suspend fun wake(manifestUrl: String) = withContext<Unit>(confined) { failures.remove(manifestUrl) }

    private suspend fun fly(
        request: AddonRequest,
        flight: Flight,
    ) {
        val result =
            try {
                Result.success(ask(request, flight))
            } catch (error: RequestError) {
                log.w { "$request failed: ${error.message}" }
                Result.failure(error)
            }
        // First, so that whoever asks from now on gets a new answer.
        land(request, flight)
        flight.answer.complete(result)
    }

    private fun land(
        request: AddonRequest,
        flight: Flight,
    ) {
        if (flights[request] === flight) flights.remove(request)
    }

    private suspend fun ask(
        request: AddonRequest,
        flight: Flight,
    ): RawAnswer {
        val host =
            try {
                Url(request.url).hostWithPort
            } catch (_: Exception) {
                throw RequestError(Reason.BadAddress)
            }
        var tries = 0
        while (true) {
            val outcome =
                inTurn(Ticket(flight, host)) {
                    refuseIfPointless(request)
                    send(request)
                }
            if (outcome !is Outcome.Failed) reached(request)
            when (outcome) {
                is Outcome.Answered -> {
                    return outcome.answer
                }

                is Outcome.Rejected -> {
                    throw outcome.error
                }

                is Outcome.Failed -> {
                    // Without a network the add-on is not to blame.
                    if (!online.first()) throw RequestError(Reason.Offline)
                    val wait = outcome.waitMillis ?: backOff(tries)
                    tries++
                    // Whoever waited for a silent server once does not want to do it again.
                    val pointless = outcome.error.reason == Reason.TooSlow || wait > LONGEST_WAIT_MILLIS
                    if (pointless || tries == TRIES) fail(request, outcome)
                    // The place is free meanwhile.
                    delay(wait.milliseconds)
                }
            }
        }
    }

    private fun reached(request: AddonRequest) {
        failures.remove(request.manifestUrl)
        mutableHealth.update { it + (request.manifestUrl to null) }
    }

    private suspend fun refuseIfPointless(request: AddonRequest) {
        if (!online.first()) throw RequestError(Reason.Offline)
        val restUntil = failures[request.manifestUrl]?.restUntil ?: return
        if (nowMillis() < restUntil) throw RequestError(Reason.Resting, retryAt = restUntil)
    }

    /** 1, 2 seconds and so on, and up to a quarter more, so that several requests do not come back together. */
    private fun backOff(tries: Int): Long = (FIRST_WAIT_MILLIS shl tries).let { it + random.nextLong(it / 4) }

    private fun fail(
        request: AddonRequest,
        outcome: Outcome.Failed,
    ): Nothing {
        val now = nowMillis()
        val before = failures[request.manifestUrl]
        val count = (before?.count ?: 0) + 1
        // A server that names a long wait gets it, even after its first refusal.
        val asked = outcome.waitMillis?.takeIf { it > LONGEST_WAIT_MILLIS }?.coerceAtMost(LONGEST_REST_MILLIS) ?: 0
        val rest = maxOf(asked, if (count >= FAILURES_UNTIL_REST) REST_MILLIS else 0)
        val since = before?.since ?: now
        failures[request.manifestUrl] = Failures(since, count, restUntil = maxOf(before?.restUntil ?: 0, now + rest))
        if (rest > 0) mutableHealth.update { it + (request.manifestUrl to since) }
        throw if (asked > 0) RequestError(outcome.error.reason, now + asked, outcome.error.detail) else outcome.error
    }

    private suspend fun send(request: AddonRequest): Outcome =
        withContext(io) {
            try {
                withTimeoutOrNull(request.kind.limit) { receive(request) } ?: Outcome.Failed(RequestError(Reason.TooSlow))
            } catch (error: CancellationException) {
                throw error
            } catch (_: ConnectTimeoutException) {
                Outcome.Failed(RequestError(Reason.TooSlow))
            } catch (_: SocketTimeoutException) {
                Outcome.Failed(RequestError(Reason.TooSlow))
            } catch (error: Exception) {
                // Only the kind of error: its text often holds the address.
                Outcome.Failed(RequestError(Reason.NoConnection, detail = error::class.simpleName))
            }
        }

    private suspend fun receive(request: AddonRequest): Outcome {
        val response =
            httpClient.get(request.url) {
                header(HttpHeaders.Accept, "application/json")
                request.headers.forEach { (name, value) -> header(name, value) }
                // The engine's own limit between two bytes is shorter than ours for the whole answer.
                timeout { socketTimeoutMillis = request.kind.limit.inWholeMilliseconds }
            }
        val status = response.status.value
        val refused = RequestError(Reason.Refused, detail = status.toString())
        return when {
            // Trakt says "no content" about a title it does not know.
            status == 404 -> {
                Outcome.Answered(RawAnswer(body = null, nowMillis()))
            }

            status in 200..299 -> {
                val wait = response.headers[HttpHeaders.RetryAfter]?.let(::waitFrom)
                when {
                    wait != null -> Outcome.Failed(refused, wait)
                    status == 204 -> Outcome.Answered(RawAnswer(body = null, nowMillis()))
                    else -> Outcome.Answered(RawAnswer(response.bodyAsText(), nowMillis()))
                }
            }

            status == 429 || status == 503 -> {
                Outcome.Failed(refused, response.headers[HttpHeaders.RetryAfter]?.let(::waitFrom))
            }

            status >= 500 -> {
                Outcome.Failed(refused)
            }

            else -> {
                Outcome.Rejected(refused)
            }
        }
    }

    /** `Retry-After` holds seconds or a date. */
    private fun waitFrom(retryAfter: String): Long? {
        val wait =
            retryAfter.trim().toLongOrNull()?.times(1_000)
                ?: runCatching { retryAfter.fromHttpToGmtDate().timestamp - nowMillis() }.getOrNull()
        return wait?.coerceAtLeast(0)
    }

    /** Runs [block] when it is the turn of [ticket], and frees the place afterwards. */
    private suspend fun <T> inTurn(
        ticket: Ticket,
        block: suspend () -> T,
    ): T {
        queue += ticket
        admit()
        try {
            ticket.admitted.await()
            return block()
        } finally {
            if (!queue.remove(ticket)) running[ticket.host] = running.getValue(ticket.host) - 1
            admit()
        }
    }

    private fun admit() {
        while (true) {
            // The first of the most important ones.
            val next = queue.filter(::mayStart).minByOrNull { it.flight.importance } ?: return
            queue -= next
            running[next.host] = (running[next.host] ?: 0) + 1
            next.admitted.complete(Unit)
        }
    }

    private fun mayStart(ticket: Ticket): Boolean {
        val importance = ticket.flight.importance
        val total = running.values.sum()
        val sameHost = running[ticket.host] ?: 0
        if (sameHost >= PER_HOST || total >= IN_TOTAL) return false
        // Two hosts that do not answer must not take every place from the others.
        return total < IN_TOTAL - KEPT_FREE || sameHost == 0 || importance <= Importance.Opened
    }

    // All start values.
    companion object {
        const val PER_HOST = 4
        const val IN_TOTAL = 8

        /** The last places are for hosts without a running request and for what the user just opened. */
        const val KEPT_FREE = 2
        const val TRIES = 3
        const val FAILURES_UNTIL_REST = 3
        const val REST_MILLIS = 5 * 60_000L
        const val FIRST_WAIT_MILLIS = 1_000L

        /** Nobody looks at a skeleton for longer; the add-on rests instead. */
        const val LONGEST_WAIT_MILLIS = 10_000L
        const val LONGEST_REST_MILLIS = 60 * 60_000L
    }
}
