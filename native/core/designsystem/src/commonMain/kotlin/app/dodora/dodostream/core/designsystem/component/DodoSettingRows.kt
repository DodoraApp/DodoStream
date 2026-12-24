package app.dodora.dodostream.core.designsystem.component

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import app.dodora.dodostream.core.designsystem.focus.DodoFocusIndication
import app.dodora.dodostream.core.designsystem.focus.directionalFocusEntry
import app.dodora.dodostream.core.designsystem.focus.dodoClickable
import app.dodora.dodostream.core.designsystem.focus.dodoFocusRing
import app.dodora.dodostream.core.designsystem.focus.screenFocus
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import com.composables.icons.lucide.ChevronRight
import com.composables.icons.lucide.Lucide

/**
 * A titled on/off setting. The whole row is the control and the Material 3 [Switch] only shows its state. A focus target
 * as small as the switch would sit at the far end of the row, and D-pad moves from controls on the left would skip it.
 */
@Composable
fun DodoSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    description: String? = null,
    enabled: Boolean = true,
    leading: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = DodoDimens.components.rowHeight)
                .toggleable(
                    value = checked,
                    interactionSource = null,
                    indication = DodoFocusIndication.inset(RoundedCornerShape(DodoDimens.borderRadii.m)),
                    enabled = enabled,
                    role = Role.Switch,
                    onValueChange = onCheckedChange,
                ).padding(horizontal = DodoDimens.spacing.m, vertical = DodoDimens.spacing.s),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(DodoDimens.spacing.m),
    ) {
        leading?.invoke()
        RowLabels(title = title, description = description, enabled = enabled, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = null, enabled = enabled)
    }
}

/**
 * A titled value picked on a slider. The stock Material 3 [Slider] is the only focus target and handles D-pad
 * Left/Right; while it is focused the whole row shows the Dodo focus ring. [valueLabel] shows the current value.
 */
@Composable
fun DodoSliderRow(
    title: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier,
    valueLabel: String? = null,
    steps: Int = 0,
    enabled: Boolean = true,
    onValueChangeFinished: (() -> Unit)? = null,
) {
    // The row is controlled: the slider state mirrors [value] and reports every change through [onValueChange].
    val sliderState = remember(steps, valueRange) { SliderState(value = value, steps = steps, trackRange = valueRange) }
    sliderState.value = value
    val interactionSource = remember { MutableInteractionSource() }
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .dodoFocusRing(interactionSource, RoundedCornerShape(DodoDimens.borderRadii.m), inside = true)
                .padding(horizontal = DodoDimens.spacing.m, vertical = DodoDimens.spacing.s),
        verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.xs),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            RowLabels(title = title, description = null, enabled = enabled, modifier = Modifier.weight(1f))
            if (valueLabel != null) {
                DodoText(
                    text = valueLabel,
                    style = DodoTheme.typography.label,
                    color = if (enabled) DodoTheme.colors.onSurfaceVariant else DodoTheme.colors.disabled,
                    maxLines = 1,
                )
            }
        }
        Slider(
            state = sliderState,
            onValueChange = onValueChange,
            modifier = Modifier.semantics { contentDescription = title },
            enabled = enabled,
            onValueChangeFinished = onValueChangeFinished,
            interactionSource = interactionSource,
        )
    }
}

/**
 * A titled setting that opens something: a picker, a dialog or a sub-page. [value] shows the current choice and a chevron
 * says that there is more behind the row.
 */
@Composable
fun DodoValueRow(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    value: String? = null,
    description: String? = null,
    enabled: Boolean = true,
) {
    val colors = DodoTheme.colors
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = DodoDimens.components.rowHeight)
                .dodoClickable(
                    onClick = onClick,
                    indication = DodoFocusIndication.inset(RoundedCornerShape(DodoDimens.borderRadii.m)),
                    enabled = enabled,
                ).padding(horizontal = DodoDimens.spacing.m, vertical = DodoDimens.spacing.s),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(DodoDimens.spacing.s),
    ) {
        RowLabels(title = title, description = description, enabled = enabled, modifier = Modifier.weight(1f))
        if (value != null) {
            DodoText(
                text = value,
                style = DodoTheme.typography.label,
                color = if (enabled) colors.primary else colors.disabled,
                maxLines = 1,
            )
        }
        DodoIcon(
            imageVector = Lucide.ChevronRight,
            contentDescription = null,
            tint = if (enabled) colors.onSurfaceVariant else colors.disabled,
        )
    }
}

/**
 * A titled choice between a few values that are all visible, on more lines if needed, so one press is enough. Focus enters on the chosen one. With
 * nothing chosen, [selectedIndex] is -1. [focusId] lets the screen return to the row; [initialFocus] marks its first target.
 */
@Composable
fun DodoChoiceRow(
    title: String,
    options: List<String>,
    selectedIndex: Int,
    onSelectedIndexChange: (Int) -> Unit,
    focusId: String,
    modifier: Modifier = Modifier,
    initialFocus: Boolean = false,
) {
    val entry = selectedIndex.coerceAtLeast(0)
    // The first focus of the screen stays where it began while the choice changes.
    val start = remember { entry }
    val group = remember { FocusRequester() }
    val chosen = remember { FocusRequester() }
    Column(
        modifier.fillMaxWidth().padding(horizontal = DodoDimens.spacing.m, vertical = DodoDimens.spacing.s),
        verticalArrangement = Arrangement.spacedBy(DodoDimens.components.controlGap),
    ) {
        DodoText(text = title, style = DodoTheme.typography.subtitle)
        FlowRow(
            modifier = Modifier.fillMaxWidth().directionalFocusEntry(group) { chosen.requestFocus() }.focusGroup(),
            horizontalArrangement = Arrangement.spacedBy(DodoDimens.components.controlGap),
            verticalArrangement = Arrangement.spacedBy(DodoDimens.components.controlGap),
        ) {
            options.forEachIndexed { index, option ->
                DodoChip(
                    text = option,
                    selected = index == selectedIndex,
                    onClick = { onSelectedIndexChange(index) },
                    modifier =
                        Modifier
                            .then(if (index == entry) Modifier.focusRequester(chosen) else Modifier)
                            .screenFocus("$focusId-$index", initial = initialFocus && index == start)
                            .testTag("$focusId-$index"),
                )
            }
        }
    }
}

@Composable
private fun RowLabels(
    title: String,
    description: String?,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = DodoTheme.colors
    Column(modifier) {
        DodoText(
            text = title,
            style = DodoTheme.typography.subtitle,
            color = if (enabled) colors.onSurface else colors.disabled,
        )
        if (description != null) {
            DodoText(
                text = description,
                style = DodoTheme.typography.bodySmall,
                color = if (enabled) colors.onSurfaceVariant else colors.disabled,
            )
        }
    }
}
