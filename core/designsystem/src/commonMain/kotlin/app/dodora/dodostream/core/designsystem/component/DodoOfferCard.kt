package app.dodora.dodostream.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import app.dodora.dodostream.core.designsystem.focus.rowFocus
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import app.dodora.dodostream.core.designsystem.theme.DodoWidthSizeClass

/**
 * Offers something within a page, which goes on without an answer. [text] says what it does and what it costs. The card is
 * the row [focusRow] of the page; when it leaves after the answer, focus goes on to the row that takes its place.
 */
@Composable
fun DodoOfferCard(
    title: String,
    text: String,
    acceptLabel: String,
    onAccept: () -> Unit,
    declineLabel: String,
    onDecline: () -> Unit,
    focusRow: String,
    modifier: Modifier = Modifier,
    /** The answer was yes, and what was offered is on its way. */
    loading: Boolean = false,
) {
    val wide = DodoTheme.windowSizeClass.width == DodoWidthSizeClass.Expanded
    val words = @Composable { size: Modifier ->
        Column(size, verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.s)) {
            DodoText(text = title, style = DodoTheme.typography.title)
            DodoText(
                text = text,
                style = DodoTheme.typography.bodySmall,
                color = DodoTheme.colors.onSurfaceVariant,
                modifier = Modifier.widthIn(max = DodoDimens.stage.heroTextWidth),
            )
        }
    }
    val buttons = @Composable {
        Row(horizontalArrangement = Arrangement.spacedBy(DodoDimens.components.controlGap)) {
            DodoButton(acceptLabel, onAccept, Modifier.testTag("offer-accept").rowFocus(focusRow, "accept"), loading = loading)
            DodoButton(
                declineLabel,
                onDecline,
                Modifier.testTag("offer-decline").rowFocus(focusRow, "decline"),
                variant = DodoButtonVariant.Tertiary,
            )
        }
    }
    DodoCard(modifier.fillMaxWidth()) {
        if (wide) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(DodoDimens.spacing.l),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                words(Modifier.weight(1f))
                buttons()
            }
        } else {
            words(Modifier)
            buttons()
        }
    }
}
