package app.dodora.dodostream.shared.message

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.jetbrains.compose.resources.StringResource

/**
 * One line about something that happened. With [undo] it offers to take that back. A decision the user has to make
 * does not belong here, it stays on its screen.
 */
class AppMessage(
    val text: StringResource,
    vararg val args: Any,
    val isError: Boolean = false,
    val undo: (suspend () -> Unit)? = null,
)

/** The one place every feature reports to. The newest message replaces the one on screen, so none is ever outdated. */
class AppMessages {
    private val mutableCurrent = MutableStateFlow<AppMessage?>(null)
    val current: StateFlow<AppMessage?> = mutableCurrent.asStateFlow()

    fun show(message: AppMessage) {
        mutableCurrent.value = message
    }

    /** Does nothing if [message] was already replaced by a newer one. */
    fun dismiss(message: AppMessage) {
        mutableCurrent.update { if (it === message) null else it }
    }
}
