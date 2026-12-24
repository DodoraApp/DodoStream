package app.dodora.dodostream.core.designsystem.component

import androidx.compose.ui.Modifier

/**
 * Makes test tags visible to agent-device inside a dialog, sheet or menu. Each of them is a window of its
 * own on Android and does not inherit this from the activity's content.
 */
internal expect fun Modifier.windowTestTags(): Modifier
