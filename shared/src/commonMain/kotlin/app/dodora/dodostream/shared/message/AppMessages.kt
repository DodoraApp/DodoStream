package app.dodora.dodostream.shared.message

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.jetbrains.compose.resources.PluralStringResource
import org.jetbrains.compose.resources.StringResource

/**
 * One line about something that happened. With [undo] it offers to take that back. A decision the user has to make
 * does not belong here, it stays on its screen.
 */
class AppMessage
    private constructor(
        val text: StringResource?,
        val plural: PluralStringResource?,
        val count: Int,
        val args: Array<out Any>,
        val isError: Boolean,
        val undo: (suspend () -> Unit)?,
        val literal: String?,
    ) {
        constructor(
            text: StringResource,
            vararg args: Any,
            isError: Boolean = false,
            undo: (suspend () -> Unit)? = null,
        ) : this(text, null, 0, args, isError, undo, null)

        /** A line whose word forms follow [count], such as "1 title removed" and "5 titles removed". */
        constructor(
            plural: PluralStringResource,
            count: Int,
            vararg args: Any,
            isError: Boolean = false,
            undo: (suspend () -> Unit)? = null,
        ) : this(null, plural, count, args, isError, undo, null)

        constructor(
            literal: String,
            isError: Boolean = false,
            undo: (suspend () -> Unit)? = null,
        ) : this(null, null, 0, emptyArray(), isError, undo, literal)
    }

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
