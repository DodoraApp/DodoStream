package app.dodora.dodostream.core.designsystem.component

import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import app.dodora.dodostream.core.designsystem.focus.screenFocus
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import kotlinx.coroutines.launch

/**
 * Something to read that may be longer than the screen. Nothing in [content] takes focus, so Up and Down move the text
 * itself, and leave it where it ends. It takes the first focus of its screen.
 */
@Composable
fun DodoReadingList(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    content: LazyListScope.() -> Unit,
) {
    val scope = rememberCoroutineScope()
    val list = rememberLazyListState()
    LazyColumn(
        modifier
            .screenFocus("text", initial = true)
            .onKeyEvent { event ->
                val direction = ReadingKeys[event.key] ?: return@onKeyEvent false
                val goesOn = if (direction < 0) list.canScrollBackward else list.canScrollForward
                if (goesOn && event.type == KeyEventType.KeyDown) {
                    scope.launch { list.animateScrollBy(direction * list.layoutInfo.viewportSize.height * READING_STEP) }
                }
                goesOn
            }.focusable(),
        state = list,
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.m),
        content = content,
    )
}

private val ReadingKeys = mapOf(Key.DirectionUp to -1, Key.DirectionDown to 1)

/** Of the height of the list. */
private const val READING_STEP = 0.4f
