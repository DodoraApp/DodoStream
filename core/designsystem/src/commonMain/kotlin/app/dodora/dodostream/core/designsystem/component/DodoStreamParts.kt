package app.dodora.dodostream.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.ChevronDown
import com.composables.icons.lucide.Lucide

/**
 * One stream with the [name] and [text] its add-on gave it, line breaks included. Unlike a [DodoListItem] it grows with
 * its text, because what tells two streams apart is often in the last line.
 */
@Composable
fun DodoStreamRow(
    name: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    text: String? = null,
    badge: String? = null,
    badgeTone: DodoBadgeTone = DodoBadgeTone.Accent,
    icon: ImageVector? = null,
    iconDescription: String? = null,
) {
    val colors = DodoTheme.colors
    RowWithAction(
        onClick = onClick,
        enabled = true,
        selected = false,
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = DodoDimens.spacing.m, vertical = DodoDimens.spacing.s),
        action = null,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.xs)) {
            if (badge != null) DodoBadge(text = badge, tone = badgeTone)
            DodoText(text = name, style = DodoTheme.typography.subtitle, maxLines = NAME_LINES)
            if (text != null) {
                DodoText(text = text, style = DodoTheme.typography.bodySmall, color = colors.onSurfaceVariant, maxLines = TEXT_LINES)
            }
        }
        if (icon != null) {
            DodoIcon(icon, contentDescription = iconDescription, tint = colors.onSurfaceVariant, size = DodoDimens.iconSizes.small)
        }
    }
}

/** Stands in for the streams of an add-on that has not answered. */
@Composable
fun DodoStreamRowSkeleton(modifier: Modifier = Modifier) {
    DodoSkeleton(modifier.fillMaxWidth().height(DodoDimens.components.rowHeight))
}

/** A chip that opens a menu to choose one of [options]. The first one is the default, such as "All": then the chip shows its [name] only. */
@Composable
fun DodoFilterChip(
    name: String,
    options: List<String>,
    selectedIndex: Int,
    onSelectedIndexChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    var isOpen by remember { mutableStateOf(false) }
    val isActive = selectedIndex > 0
    Box(modifier) {
        DodoChip(
            text = if (isActive) options[selectedIndex] else name,
            onClick = { isOpen = true },
            selected = isActive,
            leadingIcon = Lucide.ChevronDown,
        )
        DodoDropdownMenu(
            expanded = isOpen,
            onDismissRequest = { isOpen = false },
            items =
                options.mapIndexed { index, option ->
                    DodoMenuItem(option, { onSelectedIndexChange(index) }, icon = if (index == selectedIndex) Lucide.Check else null)
                },
        )
    }
}

private const val NAME_LINES = 3
private const val TEXT_LINES = 8
