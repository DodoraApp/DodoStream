package app.dodora.dodostream.core.data.sync

import app.dodora.dodostream.core.data.db.UserStore
import app.dodora.dodostream.core.data.sync.ServiceFailure.Reason
import app.dodora.dodostream.core.model.EpisodeKey
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.TitleId
import app.dodora.dodostream.core.model.sync.TrackingService
import co.touchlab.kermit.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okio.IOException
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

private val log = Logger.withTag("Sync")

/** An account of a profile at a service, as the settings show it. */
data class Connection(
    val service: TrackingService,
    val accountName: String,
    val state: State,
    /** When the last run ended, null before the first one. */
    val lastRunAt: Long?,
    /** How many changes the service has not heard of yet. */
    val waiting: Int,
    val rejected: List<RejectedChange>,
) {
    /** Nothing goes on until the user has done something. */
    val needsUser: Boolean get() = state is State.NeedsDecision || state is State.SignedOut

    sealed interface State {
        data object Idle : State

        data object Running : State

        data class Failed(
            val reason: ServiceFailure.Reason,
        ) : State

        /** The service lacks [count] entries the library has. The user says which side is right. */
        data class NeedsDecision(
            val count: Int,
        ) : State

        data object SignedOut : State
    }
}

/** A change the service will never take. */
data class RejectedChange(
    val title: String,
    val season: Int?,
    val number: Int?,
    val reason: Rejection,
)

sealed interface SignInStep {
    data object Preparing : SignInStep

    data class EnterCode(
        val code: String,
        val address: String,
        val quickAddress: String,
    ) : SignInStep

    data class Connected(
        val accountName: String,
    ) : SignInStep

    data object Declined : SignInStep

    data object Expired : SignInStep

    data class Failed(
        val reason: ServiceFailure.Reason,
    ) : SignInStep
}

/** A run that ended badly. */
data class SyncProblem(
    val service: TrackingService,
    val reason: ServiceFailure.Reason,
)

/**
 * The accounts at Trakt and Simkl, one of each per profile, and when they are brought in step: at start, on return and
 * after own changes, never by a timer and never while something plays.
 */
class Connections internal constructor(
    private val store: UserStore,
    private val vault: TokenVault,
    clients: List<ServiceClient>,
    private val online: Flow<Boolean>,
    private val nowMillis: () -> Long,
    private val elapsedMillis: () -> Long,
    io: CoroutineDispatcher,
) {
    private data class Key(
        val profile: ProfileId,
        val service: TrackingService,
    )

    private val clients = clients.associateBy { it.service }
    private val scope = CoroutineScope(SupervisorJob() + io)
    private val playing = MutableStateFlow(false)

    /** Guards the three maps. */
    private val lock = Mutex()
    private val sessions = mutableMapOf<Key, VaultSession>()
    private val jobs = mutableMapOf<Key, Job>()

    /** Until when a service wants to be left alone, in the time of [elapsedMillis]. */
    private val rests = mutableMapOf<Key, Long>()
    private val running = MutableStateFlow(emptySet<Key>())

    /** One run at a time: a second service has to hear what the first one brought. */
    private val turn = Mutex()

    /** The services this build knows an app ID for. */
    val services: List<TrackingService> = TrackingService.entries.filter { it in this.clients }

    private val mutableProblems = MutableSharedFlow<SyncProblem>(extraBufferCapacity = 4, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    /** Problems the user has not been told yet. Being offline is none. */
    val problems: SharedFlow<SyncProblem> = mutableProblems.asSharedFlow()

    fun of(profile: ProfileId): Flow<List<Connection>> =
        combine(stored(profile), running) { connections, running ->
            connections.map { if (Key(profile, it.service) in running) it.copy(state = Connection.State.Running) else it }
        }.distinctUntilChanged()

    /** With the state in which the last run ended, also during the next one. */
    private fun stored(profile: ProfileId): Flow<List<Connection>> =
        store.observeTogether(
            queries = {
                listOf(
                    syncQueriesQueries.connections(profile.value),
                    syncQueriesQueries.countWaiting(profile.value, ""),
                )
            },
            read = {
                syncQueriesQueries
                    .connections(profile.value)
                    .executeAsList()
                    .map { row ->
                        Connection(
                            service = TrackingService.stored(row.service),
                            accountName = savedConnection(row.activity).name,
                            state = stateOf(row.state, row.reason),
                            lastRunAt = row.finished_at,
                            waiting = syncQueriesQueries.countWaiting(profile.value, row.service).executeAsOne().toInt(),
                            rejected =
                                syncQueriesQueries.rejected(profile.value, row.service).executeAsList().map {
                                    RejectedChange(it.name.orEmpty(), it.season?.toInt(), it.number?.toInt(), Rejection.stored(it.reason))
                                },
                        )
                    }.filter { it.service in clients }
            },
        )

    private fun stateOf(
        state: String,
        reason: String?,
    ): Connection.State =
        when (state) {
            SyncRun.FAILED -> Connection.State.Failed(Reason.stored(reason))

            SyncRun.NEEDS_DECISION -> Connection.State.NeedsDecision(reason?.toIntOrNull() ?: 0)

            SyncRun.SIGNED_OUT -> Connection.State.SignedOut

            // Also a run that ended with the app.
            else -> Connection.State.Idle
        }

    /** Tells the user what to enter and waits for it. Ending the collection gives up. */
    fun signIn(
        profile: ProfileId,
        service: TrackingService,
    ): Flow<SignInStep> =
        flow {
            val client = clients.getValue(service)
            emit(SignInStep.Preparing)
            try {
                val code = client.startSignIn()
                emit(SignInStep.EnterCode(code.userCode, code.address, code.quickAddress))
                val end = elapsedMillis() + code.expiresInSeconds.seconds.inWholeMilliseconds
                var interval = code.intervalSeconds.coerceAtLeast(1).seconds
                while (true) {
                    delay(interval)
                    if (elapsedMillis() >= end) return@flow emit(SignInStep.Expired)
                    when (val answer = ask(client, code)) {
                        is SignInAnswer.Accepted -> return@flow emit(SignInStep.Connected(connect(profile, client, answer.tokens)))
                        SignInAnswer.Declined -> return@flow emit(SignInStep.Declined)
                        SignInAnswer.Expired -> return@flow emit(SignInStep.Expired)
                        SignInAnswer.TooFast -> interval += SLOWER
                        SignInAnswer.Waiting -> Unit
                    }
                }
            } catch (failure: ServiceFailure) {
                log.w { "$service could not be connected: ${failure.message}" }
                emit(SignInStep.Failed(failure.reason))
            } catch (error: IOException) {
                log.e(error) { "The sign-in to $service could not be stored" }
                emit(SignInStep.Failed(Reason.Invalid))
            }
        }

    /** The user is still typing the code, so a short failure of the network does not matter. */
    private suspend fun ask(
        client: ServiceClient,
        code: SignInCode,
    ): SignInAnswer =
        try {
            client.checkSignIn(code)
        } catch (failure: ServiceFailure) {
            if (failure.reason == Reason.Refused || failure.reason == Reason.Invalid) throw failure
            SignInAnswer.Waiting
        }

    private suspend fun connect(
        profile: ProfileId,
        client: ServiceClient,
        tokens: Tokens,
    ): String {
        val account =
            client.account(
                object : ServiceSession {
                    override suspend fun <T> request(block: suspend (String) -> T): T = block(tokens.access)
                },
            )
        val key = Key(profile, client.service)
        // Halfway through, the account would be connected without a way to use it.
        withContext(NonCancellable) {
            stop(key)
            vault.save(profile, client.service, tokens)
            storeOf(key).connect(account)
            lock.withLock {
                sessions -= key
                rests -= key
            }
        }
        scope.launch { run(key, Removals.Ask, isWanted = true) }
        return account.name
    }

    /** The library keeps everything. */
    suspend fun disconnect(
        profile: ProfileId,
        service: TrackingService,
    ) = withContext(NonCancellable) {
        val key = Key(profile, service)
        stop(key)
        val tokens = vault.load(profile, service)
        storeOf(key).disconnect()
        vault.delete(profile, service)
        lock.withLock {
            sessions -= key
            rests -= key
        }
        if (tokens != null) {
            scope.launch {
                try {
                    clients[service]?.revoke(tokens)
                } catch (failure: ServiceFailure) {
                    // The sign-in is gone from the device and runs out at the service by itself.
                    log.i { "$service was not told about the end of a connection: ${failure.message}" }
                }
            }
        }
    }

    private suspend fun stop(key: Key) {
        lock.withLock { jobs.remove(key) }?.cancelAndJoin()
    }

    /** While something plays, the network belongs to it. */
    fun setPlaying(playing: Boolean) {
        this.playing.value = playing
    }

    /** Runs while the app is visible and [profile] is watching. */
    @OptIn(FlowPreview::class)
    suspend fun keepInStep(profile: ProfileId) {
        if (clients.isEmpty()) return
        coroutineScope {
            launch {
                combine(online, playing) { online, playing -> online && !playing }
                    .distinctUntilChanged()
                    .filter { it }
                    .collect { check(profile) }
            }
            launch {
                store
                    .observe { syncQueriesQueries.latestIntention(profile.value) }
                    .mapNotNull { it.firstOrNull()?.latest }
                    .distinctUntilChanged()
                    // Long enough to take something back.
                    .debounce(OWN_CHANGE_WAIT)
                    .collect { check(profile) }
            }
        }
    }

    /** Removes the sign-ins of deleted profiles. */
    suspend fun cleanUp() {
        val connected = store.read { syncQueriesQueries.allConnections().executeAsList() }
        vault.keepOnly(connected.mapTo(mutableSetOf()) { ProfileId(it.profile_id) to TrackingService.stored(it.service) })
    }

    /** Runs what is due. */
    private suspend fun check(profile: ProfileId) {
        stored(profile).first().forEach { connection ->
            val key = Key(profile, connection.service)
            val age = connection.lastRunAt?.let { nowMillis() - it }
            val interval = if (connection.state is Connection.State.Failed) AFTER_FAILURE else INTERVAL
            // An age below zero means that the clock was wrong.
            val isDue = age == null || age < 0 || age >= interval.inWholeMilliseconds
            val hasNews =
                connection.waiting > 0 &&
                    store.read { syncQueriesQueries.outboxDue(profile.value, connection.service.key).executeAsList() }.isNotEmpty()
            if (isDue || hasNews) scope.launch { run(key, Removals.Ask, isWanted = false) }.join()
        }
    }

    /** The user pulled to refresh or pressed the button. */
    suspend fun syncNow(
        profile: ProfileId,
        service: TrackingService,
    ) = scope.launch { run(Key(profile, service), Removals.Ask, isWanted = true) }.join()

    /** The answer to [Connection.State.NeedsDecision]: removes the entries here too, or brings them back at the service. */
    suspend fun decide(
        profile: ProfileId,
        service: TrackingService,
        removeHere: Boolean,
    ) = scope.launch { run(Key(profile, service), if (removeHere) Removals.Follow else Removals.Restore, isWanted = true) }.join()

    private suspend fun run(
        key: Key,
        removals: Removals,
        isWanted: Boolean,
    ) = coroutineScope {
        val job =
            launch {
                turn.withLock {
                    if (playing.value) return@withLock
                    if (!isWanted && isResting(key)) return@withLock
                    running.update { it + key }
                    try {
                        runNow(key, removals)
                    } finally {
                        running.update { it - key }
                    }
                }
            }
        lock.withLock { jobs[key] = job }
        job.join()
        lock.withLock { if (jobs[key] === job) jobs -= key }
    }

    private suspend fun runNow(
        key: Key,
        removals: Removals,
    ) {
        var known: Connection.State? = null
        try {
            known = stored(key.profile).first().find { it.service == key.service }?.state
            if (known == null || known is Connection.State.SignedOut) return
            SyncRun(clients.getValue(key.service), session(key), storeOf(key), isPlaying = { playing.value })
                .run(removals, thorough = removals != Removals.Ask)
            lock.withLock { rests -= key }
        } catch (failure: ServiceFailure) {
            rest(key, failure)
            // The same problem again is no news.
            val isKnown = (known as? Connection.State.Failed)?.reason == failure.reason
            if (failure.reason != Reason.Offline && !isKnown) mutableProblems.emit(SyncProblem(key.service, failure.reason))
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            // For instance a full disk. The next run begins again; the library must not suffer.
            log.e(error) { "A run of ${key.service} broke" }
        }
    }

    private suspend fun isResting(key: Key): Boolean = lock.withLock { rests[key]?.let { elapsedMillis() < it } ?: false }

    private suspend fun rest(
        key: Key,
        failure: ServiceFailure,
    ) = lock.withLock { failure.waitSeconds?.let { rests[key] = elapsedMillis() + it * 1_000 } }

    private suspend fun session(key: Key): VaultSession =
        lock.withLock { sessions.getOrPut(key) { VaultSession(key.profile, clients.getValue(key.service), vault, nowMillis) } }

    private fun storeOf(key: Key) = SyncStore(store, key.profile, key.service, nowMillis)

    /** Tells every connected service of [profile] what is on the screen. */
    internal suspend fun report(
        profile: ProfileId,
        title: TitleId,
        episode: EpisodeKey,
        isPlaying: Boolean,
        percent: Double,
    ) {
        stored(profile).first().filter { it.state !is Connection.State.SignedOut }.forEach { connection ->
            val key = Key(profile, connection.service)
            if (isResting(key)) return@forEach
            val item = storeOf(key).outgoing(title, episode) ?: return
            try {
                clients.getValue(connection.service).report(session(key), item, isPlaying, percent)
            } catch (failure: ServiceFailure) {
                // Only a sign of life. The viewing itself goes through the journal.
                if (failure.reason == Reason.DailyLimit) rest(key, failure)
                log.i { "${connection.service} was not told what plays: ${failure.message}" }
            } catch (error: IOException) {
                log.w { "A new sign-in to ${connection.service} could not be stored: ${error::class.simpleName}" }
            }
        }
    }

    // Start values.
    private companion object {
        val INTERVAL = 20.minutes
        val AFTER_FAILURE = 2.minutes
        val OWN_CHANGE_WAIT = 5.seconds
        val SLOWER = 5.seconds
    }
}

/** Uses the stored sign-in and renews it, once for all requests that wait. */
private class VaultSession(
    private val profile: ProfileId,
    private val client: ServiceClient,
    private val vault: TokenVault,
    private val nowMillis: () -> Long,
) : ServiceSession {
    private val lock = Mutex()
    private var tokens: Tokens? = null

    override suspend fun <T> request(block: suspend (accessToken: String) -> T): T {
        val current = current(refused = null)
        return try {
            block(current.access)
        } catch (failure: ServiceFailure) {
            if (failure.reason != Reason.SignedOut) throw failure
            block(current(refused = current).access)
        }
    }

    private suspend fun current(refused: Tokens?): Tokens =
        lock.withLock {
            val known = tokens ?: vault.load(profile, client.service)?.also { tokens = it } ?: throw ServiceFailure(Reason.SignedOut)
            // Not by a clock that is far off: then the service says so itself.
            val runsOut = known.expiresAt - nowMillis() in -RENEWABLE..RENEW_BEFORE
            if (known != refused && !runsOut) return@withLock known
            // The old one may be void from the moment of the request, so the new one is stored in any case.
            withContext(NonCancellable) {
                client.refresh(known).also {
                    tokens = it
                    vault.save(profile, client.service, it)
                }
            }
        }

    private companion object {
        val RENEW_BEFORE = 1.hours.inWholeMilliseconds
        val RENEWABLE = (24 * 365).hours.inWholeMilliseconds
    }
}
