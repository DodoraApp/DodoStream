package app.dodora.dodostream.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import app.dodora.dodostream.core.designsystem.focus.DodoFocusIndication
import app.dodora.dodostream.core.designsystem.focus.dodoClickable
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.Lucide

/**
 * Clickable list row with the Dodo inset focus ring. Focus is the ring; [selected] is a primary-coloured title and a
 * check mark, so the two stay distinct on a focused, selected row. [leading] and [trailing] are decorative slots (icon,
 * value, chevron). A second control, such as an overflow menu, goes into [action]: it sits beside the clickable area,
 * so Right reaches it and each of the two shows its own focus.
 */
@Composable
fun DodoListItem(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    description: String? = null,
    supporting: String? = null,
    descriptionIsError: Boolean = false,
    descriptionMaxLines: Int = 2,
    enabled: Boolean = true,
    selected: Boolean = false,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    action: (@Composable () -> Unit)? = null,
) {
    val colors = DodoTheme.colors
    val titleColor =
        when {
            !enabled -> colors.disabled
            selected -> colors.primary
            else -> colors.onSurface
        }
    RowWithAction(
        onClick = onClick,
        enabled = enabled,
        selected = selected,
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = DodoDimens.spacing.m, vertical = DodoDimens.spacing.s),
        action = action,
    ) {
        leading?.invoke()
        Column(Modifier.weight(1f)) {
            DodoText(text = title, style = DodoTheme.typography.subtitle, color = titleColor, maxLines = 1)
            if (description != null) {
                DodoText(
                    text = description,
                    style = DodoTheme.typography.bodySmall,
                    color =
                        when {
                            !enabled -> colors.disabled
                            descriptionIsError -> colors.error
                            else -> colors.onSurfaceVariant
                        },
                    maxLines = descriptionMaxLines,
                )
            }
            if (supporting != null) {
                DodoText(text = supporting, style = DodoTheme.typography.label, color = colors.onSurfaceVariant, maxLines = 1)
            }
        }
        trailing?.invoke()
        if (selected) DodoIcon(imageVector = Lucide.Check, contentDescription = null, tint = colors.primary)
    }
}

/**
 * The tonal row shared by [DodoListItem] and [DodoMediaListItem]: a clickable area with the inset ring and, beside it,
 * an optional second control. [modifier] goes to the clickable area, so focus requesters, focus callbacks and tags address the row itself; hence the
 * suppressed rule, which wants it on the wrapper.
 */
@Suppress("ktlint:compose:modifier-not-used-at-root")
@Composable
internal fun RowWithAction(
    onClick: () -> Unit,
    enabled: Boolean,
    selected: Boolean,
    contentPadding: PaddingValues,
    action: (@Composable () -> Unit)?,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val shape = RoundedCornerShape(DodoDimens.borderRadii.m)
    // Room for the focus ring of the action, which is an icon button, inside the row.
    val actionPadding = DodoDimens.spacing.s
    val minHeight = if (action == null) DodoDimens.components.rowHeight else DodoDimens.components.buttonHeight + actionPadding * 2
    Row(
        modifier = Modifier.fillMaxWidth().background(DodoTheme.colors.surfaceContainer, shape),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier =
                modifier
                    .weight(1f)
                    .heightIn(min = minHeight)
                    .semantics { this.selected = selected }
                    .dodoClickable(
                        onClick = onClick,
                        onLongClick = onLongClick,
                        indication = DodoFocusIndication.inset(shape),
                        enabled = enabled,
                    ).padding(contentPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(DodoDimens.spacing.m),
            content = content,
        )
        if (action != null) Box(Modifier.padding(actionPadding)) { action() }
    }
}
