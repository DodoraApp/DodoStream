package app.dodora.dodostream.core.designsystem.component

import androidx.compose.animation.core.animate
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import app.dodora.dodostream.core.designsystem.theme.DodoMotion
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * A crossfade that never holds more than two items: [shown] and, while it fades in, [incoming]. If the target changes
 * during a fade, the running one hurries to its end and the latest target follows; targets in between are skipped.
 * Quick presses therefore stay smooth on a weak TV.
 */
@Stable
internal class StageFade<T : Any>(
    initial: T,
    private val id: (T) -> String,
) {
    var shown by mutableStateOf(initial)
        private set
    var incoming by mutableStateOf<T?>(null)
        private set

    /** Progress of [incoming] from 0 to 1. Read it only while drawing. */
    var progress by mutableFloatStateOf(0f)
        private set
    private val ready = mutableStateMapOf<String, Unit>()

    /** The item has its artwork and may fade in. */
    fun markReady(item: T) {
        ready[id(item)] = Unit
    }

    fun isIncoming(item: T): Boolean = incoming?.let(id) == id(item)

    /**
     * How much of [item] is there, when both items share the place: one leaves as the other arrives. An item that has
     * left may still be drawn once before composition removes it, and is invisible then.
     */
    fun alpha(item: T): Float =
        when (id(item)) {
            incoming?.let(id) -> progress
            id(shown) -> 1f - progress
            else -> 0f
        }

    /** Follows [target] until cancelled. With [awaitReady] a fade starts once the new item is ready, but at most a moment late. */
    suspend fun follow(
        awaitReady: Boolean,
        target: () -> T,
    ) {
        while (true) {
            val next = snapshotFlow(target).first { it != shown }
            if (id(next) == id(shown)) {
                // The same title with newer details: nothing to fade.
                shown = next
                continue
            }
            incoming = next
            if (awaitReady) {
                waitAtMost(MAX_WAIT_MILLIS) { id(next) in ready || id(target()) != id(next) }
            }
            if (id(target()) != id(next)) {
                incoming = null
                ready.remove(id(next))
                continue
            }
            fadeIn { id(target()) != id(next) }
            ready.remove(id(shown))
            shown = next
            incoming = null
            progress = 0f
        }
    }

    private suspend fun waitAtMost(
        millis: Long,
        condition: () -> Boolean,
    ) = coroutineScope {
        val wait = launch { snapshotFlow(condition).first { it } }
        val limit =
            launch {
                delay(millis)
                wait.cancel()
            }
        wait.join()
        limit.cancel()
    }

    private suspend fun fadeIn(outdated: () -> Boolean) =
        coroutineScope {
            val fade = launch { animate(0f, 1f, animationSpec = DodoMotion.long()) { value, _ -> progress = value } }
            val hurry =
                launch {
                    snapshotFlow(outdated).first { it }
                    fade.cancel()
                    animate(progress, 1f, animationSpec = DodoMotion.short()) { value, _ -> progress = value }
                }
            fade.join()
            if (progress < 1f) hurry.join() else hurry.cancel()
        }

    private companion object {
        const val MAX_WAIT_MILLIS = 1_000L
    }
}

@Composable
internal fun <T : Any> rememberStageFade(
    target: T,
    id: (T) -> String,
    awaitReady: Boolean = false,
): StageFade<T> {
    val current by rememberUpdatedState(target)
    val fade = remember { StageFade(target, id) }
    LaunchedEffect(fade) { fade.follow(awaitReady) { current } }
    return fade
}

/** Composes the one or two items of [fade]; an item keeps its state when it turns from arriving to shown. */
@Composable
internal fun <T : Any> StageFadeItems(
    fade: StageFade<T>,
    id: (T) -> String,
    content: @Composable (item: T) -> Unit,
) {
    listOfNotNull(fade.shown, fade.incoming).forEach { item -> key(id(item)) { content(item) } }
}
