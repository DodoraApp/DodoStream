package app.dodora.dodostream.core.designsystem.component

import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId

internal actual fun Modifier.windowTestTags(): Modifier = semantics { testTagsAsResourceId = true }
