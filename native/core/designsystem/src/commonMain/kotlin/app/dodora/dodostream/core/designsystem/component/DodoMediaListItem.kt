package app.dodora.dodostream.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.semantics
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import app.dodora.dodostream.core.designsystem.theme.DodoWidthSizeClass
import com.composables.icons.lucide.ChevronDown
import com.composables.icons.lucide.ChevronUp
import com.composables.icons.lucide.Lucide

/**
 * A list row with a 16:9 thumbnail: the shared row of vertical media lists (history, episodes, search results). Focus and
 * the second control in [action] work as in [DodoListItem]; [onLongClick] opens the same actions with a long press.
 *
 * @param meta one quiet line of facts under the title (episode, runtime, when it was watched).
 * @param time when it happened: at the end of the row, or below [meta] on a narrow window.
 * @param isOpen for a row that stands for several and shows them below itself when pressed; null for any other row.
 * @param selected the one in use, such as the episode that plays. Name it in [badge] or [meta] too, color alone says nothing.
 * @param description shown on windows that are wide enough for it.
 */
@Composable
fun DodoMediaListItem(
    imageUrl: String?,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    meta: String? = null,
    time: String? = null,
    isOpen: Boolean? = null,
    description: String? = null,
    badge: String? = null,
    progress: Float? = null,
    watched: Boolean = false,
    selected: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    action: (@Composable () -> Unit)? = null,
) {
    val colors = DodoTheme.colors
    val windowSizeClass = DodoTheme.windowSizeClass
    val sizes = DodoDimens.cardSizes
    val narrow = windowSizeClass.width == DodoWidthSizeClass.Compact
    RowWithAction(
        onClick = onClick,
        enabled = true,
        selected = selected,
        modifier = if (isOpen == null) modifier else modifier.opens(isOpen, onClick),
        contentPadding = PaddingValues(DodoDimens.spacing.s),
        action = action,
        onLongClick = onLongClick,
    ) {
        CardArt(
            imageUrl = imageUrl,
            title = title,
            // Concentric with the row's corners inside its padding.
            shape = RoundedCornerShape(DodoDimens.borderRadii.s),
            modifier = Modifier.size(if (windowSizeClass.usesCompactCards) sizes.thumbnailCompact else sizes.thumbnail),
            overlay = { ArtworkMarks(badge = badge, progress = progress, watched = watched) },
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.xs)) {
            DodoText(
                text = title,
                style = DodoTheme.typography.subtitle,
                color = if (selected) colors.primary else colors.onSurface,
                maxLines = if (narrow) 2 else 1,
            )
            if (meta != null) {
                DodoText(text = meta, style = DodoTheme.typography.bodySmall, color = colors.onSurfaceVariant, maxLines = 1)
            }
            if (time != null && narrow) {
                DodoText(text = time, style = DodoTheme.typography.bodySmall, color = colors.onSurfaceVariant, maxLines = 1)
            }
            if (description != null && !narrow) {
                DodoText(text = description, style = DodoTheme.typography.bodySmall, color = colors.onSurfaceVariant, maxLines = 2)
            }
        }
        if (time != null && !narrow) {
            DodoText(
                text = time,
                style = DodoTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                // Clear of the focus ring.
                modifier = Modifier.padding(end = DodoDimens.spacing.s),
            )
        }
        if (isOpen != null) {
            DodoIcon(
                imageVector = if (isOpen) Lucide.ChevronUp else Lucide.ChevronDown,
                contentDescription = null,
                tint = colors.onSurfaceVariant,
                size = DodoDimens.iconSizes.medium,
            )
        }
    }
}

/** Tells a screen reader that the row opens and closes. */
private fun Modifier.opens(
    isOpen: Boolean,
    toggle: () -> Unit,
) = semantics {
    val action = {
        toggle()
        true
    }
    if (isOpen) collapse(action = action) else expand(action = action)
}
