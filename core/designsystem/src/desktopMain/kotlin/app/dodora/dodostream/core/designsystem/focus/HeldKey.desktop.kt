package app.dodora.dodostream.core.designsystem.focus

import androidx.compose.ui.input.key.KeyEvent

/** The desktop, which only runs tests, does not tell. */
internal actual val KeyEvent.isRepeat: Boolean get() = false
