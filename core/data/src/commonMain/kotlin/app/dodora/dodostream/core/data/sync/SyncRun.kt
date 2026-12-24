package app.dodora.dodostream.core.data.sync

import app.dodora.dodostream.core.data.sync.ServiceFailure.Reason
import co.touchlab.kermit.Logger

private val log = Logger.withTag("Sync")

/**
 * One run for one profile and one service: fetch what changed, apply it, send the outbox, and look whether it arrived.
 * It may end at any point; the next run arrives at the same result.
 */
internal class SyncRun(
    private val client: ServiceClient,
    private val session: ServiceSession,
    private val store: SyncStore,
    /** Something plays now, and the network belongs to it. */
    private val isPlaying: () -> Boolean,
) {
    suspend fun run(
        removals: Removals,
        thorough: Boolean,
    ) {
        val account = store.connection()?.account ?: return
        store.begin()
        try {
            repeat(if (client.looksBetweenKinds) ROUNDS + ChangeKind.entries.size - 1 else ROUNDS) { round ->
                val looks = store.hasUnconfirmed()
                val pull = client.pull(session, store.connection()?.saved?.pull, looks || (thorough && round == 0), store.inDoubt())
                if (pull != null) {
                    val applied =
                        store.apply(
                            pull,
                            account,
                            client.keepsOneViewing(pull.saved),
                            looks,
                            if (round == 0) removals else Removals.Ask,
                        )
                    when (applied) {
                        Applied.Done -> Unit
                        is Applied.TooMuch -> return store.finish(NEEDS_DECISION, applied.count.toString())
                        Applied.Disconnected -> return
                    }
                }
                val due = store.due(client.keepsOneViewing(store.connection()?.saved?.pull))
                if (due.isEmpty()) return store.finish(DONE)
                val kinds =
                    due.groupBy({ it.first }, { it.second }).entries.let { kinds ->
                        client.order?.let { order -> kinds.sortedBy { order.indexOf(it.key) } } ?: kinds
                    }
                kinds.take(if (client.looksBetweenKinds) 1 else kinds.size).forEach { (kind, changes) ->
                    changes.chunked(client.batchSize).forEach { batch ->
                        // What waits goes out after the playback.
                        if (isPlaying()) return store.finish(DONE)
                        send(kind, batch)
                    }
                }
            }
            store.finish(DONE)
        } catch (failure: ServiceFailure) {
            log.w { "${client.service} stopped: ${failure.message}" }
            store.finish(if (failure.reason == Reason.SignedOut) SIGNED_OUT else FAILED, failure.reason.key)
            throw failure
        }
    }

    private suspend fun send(
        kind: ChangeKind,
        batch: List<Outgoing>,
    ) {
        store.markUnclear(batch)
        try {
            store.markAnswered(kind, batch, client.send(session, store.connection()?.saved?.pull, kind, batch))
        } catch (failure: ServiceFailure) {
            when (failure.reason) {
                Reason.Unclear -> {
                    throw failure
                }

                // One bad entry must not hold up the others.
                Reason.Invalid -> {
                    store.markWaiting(batch)
                    if (batch.size > 1) batch.chunked((batch.size + 1) / 2).forEach { send(kind, it) } else reject(kind, batch.single())
                }

                else -> {
                    store.markWaiting(batch)
                    throw failure
                }
            }
        }
    }

    private suspend fun reject(
        kind: ChangeKind,
        change: Outgoing,
    ) {
        store.markUnclear(listOf(change))
        store.markAnswered(kind, listOf(change), mapOf(change.id to Rejection.Unknown))
    }

    companion object {
        /** Send, look, and once more for what the look brought up. */
        private const val ROUNDS = 3
        const val DONE = "done"
        const val FAILED = "failed"
        const val NEEDS_DECISION = "needs_decision"
        const val SIGNED_OUT = "signed_out"
    }
}
