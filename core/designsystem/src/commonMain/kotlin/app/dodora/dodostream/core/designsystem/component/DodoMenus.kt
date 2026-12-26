package app.dodora.dodostream.core.designsystem.component

import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.vector.ImageVector
import app.dodora.dodostream.core.designsystem.focus.RequestInitialFocusEffect
import app.dodora.dodostream.core.designsystem.focus.dodoFocusRing
import app.dodora.dodostream.core.designsystem.focus.ignoresHeldKey
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import com.composables.icons.lucide.ChevronRight
import com.composables.icons.lucide.Ellipsis
import com.composables.icons.lucide.Lucide

/**
 * One action of a [DodoDropdownMenu]; a [destructive] action is tinted with the error colour. With a [submenu] it shows
 * those actions in place of the menu instead of running [onClick].
 */
@Immutable
data class DodoMenuItem(
    val label: String,
    val onClick: () -> Unit,
    val icon: ImageVector? = null,
    val destructive: Boolean = false,
    val enabled: Boolean = true,
    val submenu: List<DodoMenuItem> = emptyList(),
)

/**
 * Stock Material 3 dropdown menu. The first enabled item takes initial focus so a D-pad user can act at once; the
 * focused item shows the Dodo focus ring inside its bounds, which keep clear of the menu's edge and are concentric with
 * its corners. Choosing an item runs its action and closes the menu.
 */
@Composable
fun DodoDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    items: List<DodoMenuItem>,
    modifier: Modifier = Modifier,
) {
    val colors = DodoTheme.colors
    var opened by remember(expanded) { mutableStateOf<Int?>(null) }
    val shown = opened?.let { items.getOrNull(it)?.submenu } ?: items
    val firstEnabled = shown.indexOfFirst { it.enabled }
    val itemShape = RoundedCornerShape(DodoDimens.borderRadii.s)
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = modifier.windowTestTags().ignoresHeldKey(),
        shape = RoundedCornerShape(DodoDimens.borderRadii.l),
        // One step above the cards and rows it opens over, so its edge stays visible.
        containerColor = colors.surfaceContainerHighest,
    ) {
        // A submenu brings new items, the first of which takes focus again.
        key(opened) {
            val initialFocus = remember { FocusRequester() }
            if (firstEnabled >= 0) initialFocus.RequestInitialFocusEffect()
            shown.forEachIndexed { index, item ->
                val tint = if (item.destructive) colors.error else colors.onSurface
                val interactionSource = remember { MutableInteractionSource() }
                DropdownMenuItem(
                    text = { Text(text = item.label, maxLines = 1) },
                    onClick = {
                        if (item.submenu.isEmpty()) {
                            item.onClick()
                            onDismissRequest()
                        } else {
                            opened = index
                        }
                    },
                    modifier =
                        Modifier
                            .padding(horizontal = DodoDimens.spacing.s)
                            .dodoFocusRing(interactionSource, itemShape, inside = true)
                            // The item fills its whole rectangle on focus and press; the ring has round corners.
                            .clip(itemShape)
                            .then(if (index == firstEnabled) Modifier.focusRequester(initialFocus) else Modifier),
                    leadingIcon =
                        item.icon?.let { icon ->
                            { Icon(icon, contentDescription = null, Modifier.size(DodoDimens.iconSizes.medium)) }
                        },
                    trailingIcon =
                        if (item.submenu.isEmpty()) {
                            null
                        } else {
                            { Icon(Lucide.ChevronRight, contentDescription = null, Modifier.size(DodoDimens.iconSizes.medium)) }
                        },
                    enabled = item.enabled,
                    colors = MenuDefaults.itemColors(textColor = tint, leadingIconColor = tint, trailingIconColor = tint),
                    interactionSource = interactionSource,
                )
            }
        }
    }
}

/**
 * The standard "…" overflow button with its menu, used for secondary actions on cards, rows and screens.
 * [contentDescription] names the button for accessibility (for example "More options").
 */
@Composable
fun DodoOverflowMenu(
    items: List<DodoMenuItem>,
    contentDescription: String,
    modifier: Modifier = Modifier,
    /** For something that must stay as long as its menu is open. */
    onOpenChange: (Boolean) -> Unit = {},
) {
    var expanded by remember { mutableStateOf(false) }

    fun open(isOpen: Boolean) {
        expanded = isOpen
        onOpenChange(isOpen)
    }
    Box(modifier) {
        DodoIconButton(
            icon = Lucide.Ellipsis,
            contentDescription = contentDescription,
            onClick = { open(true) },
        )
        DodoDropdownMenu(expanded = expanded, onDismissRequest = { open(false) }, items = items)
    }
}

/**
 * Gives a card its "…" actions: [content] gets a function that opens the menu and passes it as `onLongClick`, so holding
 * OK or a long touch opens it on the card. Rows and pages show a [DodoOverflowMenu] with the same items instead.
 */
@Composable
fun DodoMenuAnchor(
    items: List<DodoMenuItem>,
    modifier: Modifier = Modifier,
    content: @Composable (openMenu: () -> Unit) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val control = remember { FocusRequester() }
    val detour = remember { FocusDetour() }
    Box(modifier.onFocusChanged { detour.isInside = it.hasFocus }) {
        Box(Modifier.focusRequester(control)) { content { expanded = true } }
        Spacer(Modifier.focusRequester(detour.requester).focusProperties { canFocus = detour.isOpen }.focusable())
        DodoDropdownMenu(
            expanded = expanded,
            onDismissRequest = {
                expanded = false
                detour.take(control)
            },
            items = items,
        )
    }
}

/**
 * The menu got the release of the held key, so the control behind it still believes that OK is down and would miss the
 * next hold. Losing focus for a moment makes it forget the key.
 */
private class FocusDetour {
    val requester = FocusRequester()
    var isInside = false
    var isOpen = false
        private set

    fun take(back: FocusRequester) {
        if (!isInside) return
        isOpen = true
        requester.requestFocus()
        back.requestFocus()
        isOpen = false
    }
}
