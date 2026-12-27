package app.dodora.dodostream.core.data.cache

import app.dodora.dodostream.core.data.db.DatabaseDrivers
import app.dodora.dodostream.core.data.request.AddonRequest
import app.dodora.dodostream.core.data.request.Importance
import app.dodora.dodostream.core.data.request.RawAnswer
import app.dodora.dodostream.core.data.request.RequestError
import app.dodora.dodostream.core.data.request.RequestError.Reason
import app.dodora.dodostream.core.data.request.RequestLayer
import app.dodora.dodostream.core.model.DodoJson
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.job
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject

/** What a screen shows of an answer. */
sealed interface Cached<out T> {
    /** Nothing is stored, and the add-on has been asked. */
    data object Loading : Cached<Nothing>

    /** [error] is set when renewing it failed: the value may be out of date. */
    data class Found<T>(
        val value: T,
        val refreshing: Boolean = false,
        val error: RequestError? = null,
    ) : Cached<T>

    /** The add-on answered that it knows nothing. */
    data object NothingFound : Cached<Nothing>

    /** Nothing usable is stored, and asking failed. */
    data class Failed(
        val error: RequestError,
    ) : Cached<Nothing>

    /** Whether nothing more is on its way for now. */
    val settled: Boolean get() = this !is Loading && (this !is Found || !refreshing)
}

/** Answers of the add-ons: from the disk at once, from the network when they are no longer fresh. */
class ResponseCache(
    drivers: DatabaseDrivers,
    private val requests: RequestLayer,
    private val online: Flow<Boolean>,
    private val nowMillis: () -> Long,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    limitBytes: Long = LIMIT_BYTES,
) {
    /** An answer that was read. A [value] of null means "nothing found". */
    private class Answer(
        val value: Any?,
        val receivedAt: Long,
        val freshUntil: Long,
        val usableUntil: Long,
    ) {
        /** An answer from the future comes from a device whose clock was wrong, and is renewed. */
        fun isFresh(now: Long) = now in receivedAt..<freshUntil

        fun isUsable(now: Long) = now < usableUntil
    }

    private data class State(
        val answer: Answer? = null,
        val loaders: Int = 0,
        val error: RequestError? = null,
    )

    /** One request that somebody observes. Everybody who does sees the same state. */
    private class Entry(
        val query: AddonQuery<*>,
    ) {
        var observers = 0
        val state = MutableStateFlow(State())
        val again = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
        val lock = Mutex()
        var isRead = false

        /** The answer or error that was dealt with last. Several observers get the same one. */
        var handled: Any? = null
    }

    private class Failure(
        val error: RequestError,
        val count: Int,
        val retryAt: Long,
    )

    private val store = AnswerStore(drivers, limitBytes, nowMillis, io)

    // Everything below is touched only on this dispatcher, one step at a time.
    private val confined = io.limitedParallelism(1)
    private val scope = CoroutineScope(SupervisorJob() + confined)
    private val entries = mutableMapOf<AddonRequest, Entry>()
    private val failures = mutableMapOf<AddonRequest, Failure>()
    private val inMemory = LinkedHashMap<AddonRequest, Answer>()
    private val sameAnswers = SameAnswers()

    private val mutableDisproved = MutableSharedFlow<Look>(extraBufferCapacity = 16)

    /** What an add-on said about several titles, so that it is true for none. Whoever stored it should ask again. */
    val disproved: SharedFlow<Look> = mutableDisproved.asSharedFlow()

    /**
     * The answer to [query] now and whenever it changes. It is asked for once, unless it is fresh; after a failure again
     * and again with growing distance, as long as somebody observes it. The flow does not end by itself.
     */
    fun <T : Any> observe(
        query: AddonQuery<T>,
        importance: Importance,
    ): Flow<Cached<T>> =
        channelFlow {
            val entry = entries.getOrPut(query.request) { Entry(query) }
            entry.observers++
            try {
                readOnce(entry, query)
                coroutineScope {
                    launch {
                        entry.state
                            .map { shown<T>(it) }
                            .distinctUntilChanged()
                            .collect { send(it) }
                    }
                    keepCurrent(entry, query, importance)
                }
            } finally {
                release(query.request, entry)
            }
        }.flowOn(confined)

    private fun release(
        request: AddonRequest,
        entry: Entry,
    ) {
        if (--entry.observers == 0) entries.remove(request)
    }

    /** "Try again" for an add-on: everything of it that is on the screen and failed is asked for at once. */
    suspend fun retry(manifestUrl: String) {
        requests.wake(manifestUrl)
        withContext(confined) {
            failures.keys.removeAll { it.manifestUrl == manifestUrl }
            for ((request, entry) in entries) {
                if (request.manifestUrl != manifestUrl) continue
                entry.state.update { it.copy(error = null) }
                entry.again.tryEmit(Unit)
            }
        }
    }

    /** The add-on was set up anew: nothing it said counts as fresh, and what somebody observes is asked for at once. */
    suspend fun refresh(manifestUrl: String) {
        requests.wake(manifestUrl)
        withContext(confined) {
            failures.keys.removeAll { it.manifestUrl == manifestUrl }
            inMemory.keys.removeAll { it.manifestUrl == manifestUrl }
            store.expire(manifestUrl)
            for (entry in entries.values.filter { it.query.request.manifestUrl == manifestUrl }) {
                entry.observers++
                scope.launch {
                    try {
                        load(entry, entry.query, Importance.Opened)
                    } finally {
                        release(entry.query.request, entry)
                    }
                }
            }
        }
    }

    /** Asks for [query] although its answer is still fresh. Everybody who observes it sees the new one. */
    suspend fun <T : Any> renew(
        query: AddonQuery<T>,
        importance: Importance,
    ): Cached<T> =
        withContext(confined) {
            val entry = entries.getOrPut(query.request) { Entry(query) }
            entry.observers++
            try {
                readOnce(entry, query)
                load(entry, query, importance)
                shown(entry.state.value)
            } finally {
                release(query.request, entry)
            }
        }

    /** The usable answer to [query] that is on the disk, also when it is no longer fresh. Nobody is asked. */
    suspend fun <T : Any> stored(query: AddonQuery<T>): T? =
        withContext(confined) {
            // A request always belongs to the same kind of query, which made the value.
            @Suppress("UNCHECKED_CAST")
            fromDisk(query)?.takeIf { it.isUsable(nowMillis()) }?.value as T?
        }

    /** The last answer to a [query] that is not written to the disk, however old. Nobody is asked. */
    suspend fun <T : Any> last(query: AddonQuery<T>): T? =
        withContext(confined) {
            // A request always belongs to the same kind of query, which made the value.
            @Suppress("UNCHECKED_CAST")
            (inMemory[query.request]?.value as T?)
        }

    /** Until when the answer to a [query] that is not written to the disk counts, or null if there is none. */
    suspend fun freshUntil(query: AddonQuery<*>): Long? = withContext(confined) { inMemory[query.request]?.freshUntil }

    /** Finishes writing and closes the file. */
    suspend fun close() {
        scope.coroutineContext.job.children
            .toList()
            .joinAll()
        store.close()
    }

    private fun <T : Any> shown(state: State): Cached<T> {
        val answer = state.answer
        return when {
            answer == null -> {
                if (state.error == null) Cached.Loading else Cached.Failed(state.error)
            }

            answer.value == null -> {
                Cached.NothingFound
            }

            else -> {
                // A request always belongs to the same kind of query, which made the value.
                @Suppress("UNCHECKED_CAST")
                Cached.Found(answer.value as T, refreshing = state.loaders > 0, error = state.error)
            }
        }
    }

    private suspend fun readOnce(
        entry: Entry,
        query: AddonQuery<*>,
    ) = entry.lock.withLock {
        if (entry.isRead) return@withLock
        val answer = if (query.onDisk) fromDisk(query) else inMemory[query.request]
        entry.state.update { it.copy(answer = answer?.takeIf { stored -> stored.isUsable(nowMillis()) }) }
        entry.isRead = true
    }

    private suspend fun fromDisk(query: AddonQuery<*>): Answer? {
        val stored = store.read(query.request) ?: return null
        val value =
            stored.body?.let { body ->
                // Written by another version of the app, perhaps. Then it is as good as missing.
                withContext(io) { runCatching { query.read(parse(query, body)) }.getOrNull() } ?: return null
            }
        return Answer(value, stored.receivedAt, stored.freshUntil, stored.usableUntil)
    }

    private suspend fun keepCurrent(
        entry: Entry,
        query: AddonQuery<*>,
        importance: Importance,
    ) {
        while (true) {
            val answer = entry.state.value.answer
            val now = nowMillis()
            if (answer?.isFresh(now) == true) return
            val recent = failures[query.request]?.takeIf { now < it.retryAt }
            if (answer != null && recent != null) {
                // It failed a moment ago, and there is something to show.
                entry.state.update { it.copy(error = recent.error) }
            } else {
                load(entry, query, importance)
                if (entry.state.value.error == null) return
            }
            failures[query.request]?.let { waitAfter(it, entry) }
        }
    }

    private suspend fun waitAfter(
        failure: Failure,
        entry: Entry,
    ) {
        if (failure.error.reason == Reason.Offline) {
            merge(entry.again, online.filter { it }).first()
        } else {
            withTimeoutOrNull(failure.retryAt - nowMillis()) { entry.again.first() }
        }
    }

    private suspend fun load(
        entry: Entry,
        query: AddonQuery<*>,
        importance: Importance,
    ) {
        entry.state.update { it.copy(loaders = it.loaders + 1) }
        try {
            val result: Any =
                try {
                    requests.fetch(query.request, importance)
                } catch (error: RequestError) {
                    error
                }
            entry.lock.withLock {
                if (entry.handled === result) return
                val error = if (result is RawAnswer) accept(entry, query, result) else result as RequestError
                if (error != null) fail(entry, query.request, error)
                entry.handled = result
            }
        } finally {
            entry.state.update { it.copy(loaders = it.loaders - 1) }
        }
    }

    /** Shows and stores [raw], or says why it is no use. What is stored stays until something better comes. */
    private suspend fun <T : Any> accept(
        entry: Entry,
        query: AddonQuery<T>,
        raw: RawAnswer,
    ): RequestError? {
        var hints = CacheHints(null, null)
        val value =
            try {
                raw.body?.let { body ->
                    withContext(io) {
                        val answer = parse(query, body)
                        hints = CacheHints.of(answer)
                        query.read(answer)
                    }
                }
            } catch (_: IllegalArgumentException) {
                return RequestError(Reason.Unreadable)
            }
        if (value == null && entry.state.value.answer?.takeIf { it.isUsable(nowMillis()) }?.value != null) {
            return RequestError(Reason.Refused, detail = "nothing found any more")
        }
        value?.let(query.look)?.let { look ->
            val same = sameAnswers.add(query.request, look)
            if (same.isNotEmpty()) {
                scope.launch { (same - query.request).forEach { store.forget(it) } }
                mutableDisproved.tryEmit(look)
                return RequestError(Reason.Unreadable, detail = "the same answer for different titles")
            }
        }
        val policy = value?.let(query.policy)
        val at = raw.receivedAt
        val freshUntil = at + (policy?.freshFor(hints) ?: query.nothingFound).inWholeMilliseconds
        val usableUntil = at + (policy?.usableFor(hints) ?: query.nothingFound).inWholeMilliseconds
        val answer = Answer(value, at, freshUntil, usableUntil)
        failures.remove(query.request)
        entry.state.update { it.copy(answer = answer, error = null) }
        if (query.onDisk) {
            // The screen does not wait for the disk.
            val body = raw.body.takeIf { value != null }
            // The entry stays until then, so that whoever comes back at once does not read the old answer.
            entry.observers++
            scope.launch {
                store.save(query.request, StoredAnswer(body, at, freshUntil, usableUntil))
                release(query.request, entry)
            }
        } else {
            remember(query.request, answer)
        }
        return null
    }

    private fun remember(
        request: AddonRequest,
        answer: Answer,
    ) {
        inMemory.remove(request)
        inMemory[request] = answer
        if (inMemory.size > IN_MEMORY) inMemory.remove(inMemory.keys.first())
    }

    private fun fail(
        entry: Entry,
        request: AddonRequest,
        error: RequestError,
    ) {
        val now = nowMillis()
        val before = failures[request]?.count ?: 0
        failures[request] =
            if (error.reason == Reason.Offline) {
                Failure(error, before, retryAt = now)
            } else {
                val distance = (FIRST_DISTANCE_MILLIS shl before.coerceAtMost(10)).coerceAtMost(LONGEST_DISTANCE_MILLIS)
                Failure(error, before + 1, retryAt = maxOf(now + distance, error.retryAt ?: 0))
            }
        entry.state.update { state -> state.copy(answer = state.answer?.takeIf { it.isUsable(now) }, error = error) }
    }

    private fun parse(
        query: AddonQuery<*>,
        body: String,
    ): JsonObject {
        val answer = DodoJson.parseToJsonElement(body)
        return when {
            answer is JsonObject -> answer
            answer is JsonArray && query.isList -> JsonObject(mapOf(AddonQuery.LIST to answer))
            else -> throw IllegalArgumentException("The answer is no object")
        }
    }

    // All start values.
    companion object {
        const val LIMIT_BYTES = 100_000_000L

        /** Answers that are never written to the disk, such as stream lists. */
        const val IN_MEMORY = 50
        const val FIRST_DISTANCE_MILLIS = 60_000L
        const val LONGEST_DISTANCE_MILLIS = 60 * 60_000L
    }
}
