package app.dodora.dodostream.shared

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withTimeout
import kotlin.coroutines.CoroutineContext
import kotlin.time.Duration.Companion.seconds

/** Runs work on [threads] and knows when none is left, cancelled work included. */
internal class CountingDispatcher(
    private val threads: CoroutineDispatcher,
) : CoroutineDispatcher() {
    private val running = MutableStateFlow(0)

    override fun dispatch(
        context: CoroutineContext,
        block: Runnable,
    ) {
        running.update { it + 1 }
        threads.dispatch(context) {
            try {
                block.run()
            } finally {
                running.update { it - 1 }
            }
        }
    }

    suspend fun awaitIdle() {
        val _ = withTimeout(10.seconds) { running.first { it == 0 } }
    }
}
