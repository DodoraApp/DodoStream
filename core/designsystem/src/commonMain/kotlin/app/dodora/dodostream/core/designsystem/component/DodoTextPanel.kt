package app.dodora.dodostream.core.designsystem.component

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import app.dodora.dodostream.core.designsystem.focus.DodoScreenFocus
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import kotlinx.coroutines.launch

/** A [text] of any length to read, below its [title]. Up and Down move it; Back closes it. */
@Composable
fun DodoTextPanel(
    title: String,
    text: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val panel = remember { DodoPanelState() }
    val scope = rememberCoroutineScope()
    val spacing = DodoDimens.spacing
    // Only the paragraphs on the screen are laid out, which matters for a licence on a slow TV.
    val paragraphs = remember(text) { text.split(BlankLines).filter { it.isNotBlank() } }
    DodoPanel(
        onDismissRequest = {
            scope.launch {
                panel.hide()
                onClose()
            }
        },
        state = panel,
        modifier = modifier.testTag("whole-text-panel"),
    ) {
        DodoScreenFocus {
            DodoReadingList(
                Modifier.testTag("whole-text"),
                contentPadding = PaddingValues(start = spacing.l, end = spacing.l, bottom = spacing.l),
            ) {
                item { DodoText(title, style = DodoTheme.typography.title) }
                items(paragraphs) { DodoText(it) }
            }
        }
    }
}

private val BlankLines = Regex("\\n\\s*\\n")
