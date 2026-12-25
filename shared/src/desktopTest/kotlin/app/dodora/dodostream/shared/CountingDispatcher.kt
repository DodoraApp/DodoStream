package app.dodora.dodostream.shared

import androidx.compose.ui.test.IdlingResource
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.CoroutineContext
import kotlin.time.Duration.Companion.seconds

/**
 * Runs work on [threads] and knows when none is left, cancelled work included.
 *
 * As a resource of a Compose test it makes the test wait for the work and then for a frame that shows what came of it.
 * Without it a test would only pass where a frame takes longer than the work.
 */
internal class CountingDispatcher(
    private val threads: CoroutineDispatcher,
) : CoroutineDispatcher(),
    IdlingResource {
    private val running = MutableStateFlow(0)
    private val hasWorked = AtomicBoolean()

    override val isIdleNow: Boolean
        get() {
            if (running.value > 0) runBlocking { awaitIdle() }
            return !hasWorked.getAndSet(false)
        }

    override fun dispatch(
        context: CoroutineContext,
        block: Runnable,
    ) {
        hasWorked.set(true)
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
