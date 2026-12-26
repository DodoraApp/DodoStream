package app.dodora.dodostream.core.designsystem.focus

import androidx.compose.ui.input.key.KeyEvent

internal actual val KeyEvent.isRepeat: Boolean get() = nativeKeyEvent.repeatCount > 0
