package app.dodora.dodostream.core.designsystem.component

import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import app.dodora.dodostream.core.designsystem.focus.DodoScreenFocus
import app.dodora.dodostream.core.designsystem.focus.screenFocus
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
    val list = rememberLazyListState()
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
            LazyColumn(
                Modifier
                    .screenFocus("text", initial = true)
                    // Nothing in the text takes focus, so the keys move the text itself.
                    .onKeyEvent { event ->
                        val direction = ReadingKeys[event.key] ?: return@onKeyEvent false
                        if (event.type == KeyEventType.KeyDown) {
                            scope.launch { list.animateScrollBy(direction * list.layoutInfo.viewportSize.height * READING_STEP) }
                        }
                        true
                    }.focusable()
                    .testTag("whole-text"),
                state = list,
                contentPadding = PaddingValues(start = spacing.l, end = spacing.l, bottom = spacing.l),
                verticalArrangement = Arrangement.spacedBy(spacing.m),
            ) {
                item { DodoText(title, style = DodoTheme.typography.title) }
                items(paragraphs) { DodoText(it) }
            }
        }
    }
}

private val BlankLines = Regex("\\n\\s*\\n")

private val ReadingKeys = mapOf(Key.DirectionUp to -1, Key.DirectionDown to 1)

/** Of the height of the panel. */
private const val READING_STEP = 0.4f
