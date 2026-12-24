package app.dodora.dodostream.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import app.dodora.dodostream.core.designsystem.focus.DodoFocusIndication
import app.dodora.dodostream.core.designsystem.focus.dodoClickable
import app.dodora.dodostream.core.designsystem.focus.screenFocus
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.pin_delete_digit
import app.dodora.dodostream.core.designsystem.resources.pin_entered
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import com.composables.icons.lucide.Delete
import com.composables.icons.lucide.Lucide
import org.jetbrains.compose.resources.stringResource

/**
 * The keys for a PIN and a dot for each of its [length] digits, of which [entered] are filled. The remote starts in the
 * middle, where every key is close; number keys work as well. The keys always keep their focus: whoever does not want a
 * digit now ignores it.
 */
@Composable
fun DodoPinPad(
    entered: Int,
    length: Int,
    onDigit: (Int) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val gap = Arrangement.spacedBy(DodoDimens.components.controlGap)
    Column(
        modifier.fillMaxWidth().onPreviewKeyEvent { event ->
            val digit = NumberKeys[event.key]
            val isDelete = event.key == Key.Backspace
            if (event.type == KeyEventType.KeyDown) {
                if (digit != null) onDigit(digit)
                if (isDelete) onDelete()
            }
            digit != null || isDelete
        },
        verticalArrangement = gap,
    ) {
        Dots(entered, length)
        KeyRows.forEach { row ->
            Row(horizontalArrangement = gap) { row.forEach { DigitKey(it, onDigit) } }
        }
        Row(horizontalArrangement = gap) {
            Spacer(Modifier.weight(1f))
            DigitKey(0, onDigit)
            val description = stringResource(Res.string.pin_delete_digit)
            PadKey(onDelete, Modifier.semantics { contentDescription = description }.screenFocus("pin-delete").testTag("pin-delete")) {
                DodoIcon(Lucide.Delete, contentDescription = null)
            }
        }
    }
}

@Composable
private fun Dots(
    entered: Int,
    length: Int,
) {
    val colors = DodoTheme.colors
    val description = stringResource(Res.string.pin_entered, entered, length)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = DodoDimens.spacing.s)
            .semantics {
                contentDescription = description
                liveRegion = LiveRegionMode.Polite
            },
        horizontalArrangement = Arrangement.spacedBy(DodoDimens.spacing.m, Alignment.CenterHorizontally),
    ) {
        repeat(length) { index ->
            val dot = Modifier.size(DodoDimens.profiles.pinDot)
            Box(
                if (index < entered) {
                    dot.background(colors.primary, CircleShape)
                } else {
                    dot.border(DodoDimens.profiles.pinDotBorder, colors.outline, CircleShape)
                },
            )
        }
    }
}

@Composable
private fun RowScope.DigitKey(
    digit: Int,
    onDigit: (Int) -> Unit,
) {
    PadKey({ onDigit(digit) }, Modifier.screenFocus("pin-$digit", initial = digit == FIRST_FOCUS).testTag("pin-$digit")) {
        DodoText(text = digit.toString(), style = DodoTheme.typography.title)
    }
}

@Composable
private fun RowScope.PadKey(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(DodoDimens.borderRadii.m)
    Box(
        modifier
            .weight(1f)
            .height(DodoDimens.components.buttonHeight)
            .semantics { role = Role.Button }
            .dodoClickable(onClick = onClick, indication = DodoFocusIndication.inset(shape))
            .background(DodoTheme.colors.surfaceContainer, shape),
        contentAlignment = Alignment.Center,
    ) { content() }
}

private const val FIRST_FOCUS = 5
private val KeyRows = listOf(1..3, 4..6, 7..9)
private val NumberKeys =
    listOf(Key.Zero, Key.One, Key.Two, Key.Three, Key.Four, Key.Five, Key.Six, Key.Seven, Key.Eight, Key.Nine)
        .plus(
            listOf(
                Key.NumPad0,
                Key.NumPad1,
                Key.NumPad2,
                Key.NumPad3,
                Key.NumPad4,
                Key.NumPad5,
                Key.NumPad6,
                Key.NumPad7,
                Key.NumPad8,
                Key.NumPad9,
            ),
        ).withIndex()
        .associate { (index, key) -> key to index % 10 }
