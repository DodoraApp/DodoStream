package app.dodora.dodostream.core.designsystem.component

import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.dodora.dodostream.core.designsystem.focus.DodoFocusIndication
import app.dodora.dodostream.core.designsystem.focus.dodoClickable
import app.dodora.dodostream.core.designsystem.focus.screenFocus
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoTheme

/**
 * The first [lines] of a [text]. If there is more, a press opens a panel with all of it below the [title]; a text that
 * fits is no focus target, because there would be nothing to see.
 */
@Composable
internal fun DodoCutText(
    title: String,
    text: String,
    lines: Int,
    modifier: Modifier = Modifier,
    centered: Boolean = false,
    color: Color = Color.Unspecified,
    /** For its focus and its test tag, one per text of a screen. */
    id: String? = null,
) {
    var isCut by remember(text, lines) { mutableStateOf(false) }
    var isOpen by rememberSaveable { mutableStateOf(false) }
    val spacing = DodoDimens.spacing
    val opens =
        if (isCut) {
            Modifier
                .screenFocus(id ?: "whole-text")
                .testTag(id ?: "title-description")
                .dodoClickable(
                    onClick = { isOpen = true },
                    indication = DodoFocusIndication.outline(RoundedCornerShape(DodoDimens.borderRadii.m)),
                )
        } else {
            Modifier
        }
    BasicText(
        text = text,
        // The ring has air around the text, which still begins where everything else does.
        modifier =
            modifier.offset(x = if (centered) 0.dp else -spacing.s).then(opens).padding(horizontal = spacing.s, vertical = spacing.xs),
        style =
            DodoTheme.typography.body.copy(
                color = color.takeOrElse { DodoTheme.typography.body.color },
                textAlign = if (centered) TextAlign.Center else TextAlign.Start,
            ),
        maxLines = lines,
        overflow = TextOverflow.Ellipsis,
        onTextLayout = { isCut = it.hasVisualOverflow },
    )
    if (isOpen) DodoTextPanel(title, text, onClose = { isOpen = false })
}
