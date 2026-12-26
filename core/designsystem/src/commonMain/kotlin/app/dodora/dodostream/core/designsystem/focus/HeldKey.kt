package app.dodora.dodostream.core.designsystem.focus

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type

/** Whether the system repeats a key that is being held. */
internal expect val KeyEvent.isRepeat: Boolean

/**
 * For a window that opens while OK is still held: the rest of that press belongs to what opened it. Without this, the
 * repeats and the release would click the first item. A press counts only if it begins here.
 */
@Composable
internal fun Modifier.ignoresHeldKey(): Modifier {
    val pressed = remember { mutableSetOf<Key>() }
    return onPreviewKeyEvent { event ->
        when {
            event.key !in ConfirmKeys -> false
            event.type == KeyEventType.KeyDown -> event.key !in pressed && (event.isRepeat || !pressed.add(event.key))
            event.type == KeyEventType.KeyUp -> !pressed.remove(event.key)
            else -> false
        }
    }
}

private val ConfirmKeys = setOf(Key.DirectionCenter, Key.Enter, Key.NumPadEnter, Key.Spacebar)
