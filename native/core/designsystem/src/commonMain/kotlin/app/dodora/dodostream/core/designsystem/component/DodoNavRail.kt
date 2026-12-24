package app.dodora.dodostream.core.designsystem.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.util.lerp
import app.dodora.dodostream.core.designsystem.focus.DodoFocusIndication
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoMotion
import app.dodora.dodostream.core.designsystem.theme.DodoTheme

/**
 * The navigation rail for wide windows (TV, tablet landscape): the dodo mark on top, the destinations in the
 * middle and an optional [avatar] slot at the bottom. It sits directly on the canvas without a container of its own,
 * so the content stays the brightest thing on screen, and at rest it shows only icons. While it has focus the labels open
 * beside them, over the content, which never moves.
 *
 * Two pills travel between the items: a quiet one marks the selected destination and a light one follows the D-pad.
 * See [NavHighlightPills].
 *
 * Focus entering the rail always lands on the selected item, also from a row beside the [avatar].
 * [selectedItemFocusRequester] lets the owner send focus there (Back from content).
 */
@Composable
fun DodoNavRail(
    items: List<DodoNavItem>,
    selectedKey: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    selectedItemFocusRequester: FocusRequester? = null,
    avatar: (@Composable () -> Unit)? = null,
) {
    val itemShape = RoundedCornerShape(DodoDimens.borderRadii.l)
    val chrome = DodoDimens.chrome
    val selectedRequester = selectedItemFocusRequester ?: remember { FocusRequester() }
    val selectedIndex = items.indexOfFirst { it.key == selectedKey }
    val highlights = rememberNavHighlights(selectedIndex)
    var focused by remember { mutableStateOf(false) }
    val expansion = animateFloatAsState(if (focused) 1f else 0f, DodoMotion.glide(), label = "navRail")
    val backing = DodoTheme.colors.background
    Column(
        modifier =
            modifier
                .drawBehind { drawRailBacking(backing, expansion.value) }
                .width(chrome.railWidth)
                .padding(vertical = DodoDimens.spacing.m, horizontal = chrome.railPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        DodoLogo(modifier = Modifier.size(chrome.logoSize))
        Spacer(Modifier.height(DodoDimens.spacing.m))
        Spacer(Modifier.weight(1f))
        Box(
            Modifier.fillMaxWidth().onFocusChanged { focused = it.hasFocus }.selectableGroup().navigationFocusGroup(
                selectedRequester,
                enabled =
                    selectedIndex >= 0,
            ),
        ) {
            NavHighlightPills(
                highlights = highlights,
                shape = itemShape,
                modifier = Modifier.railExpansion { expansion.value }.height(chrome.railItemHeight),
            ) { position -> translationY = (size.height + chrome.itemGap.toPx()) * position }
            Column(verticalArrangement = Arrangement.spacedBy(chrome.itemGap)) {
                items.forEachIndexed { index, item ->
                    val selected = item.key == selectedKey
                    RailItemContent(
                        item = item,
                        index = index,
                        selected = selected,
                        highlights = highlights,
                        expansion = { expansion.value },
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .height(chrome.railItemHeight)
                                .testTag("nav-${item.key}")
                                .onFocusChanged { state -> highlights.onItemFocusChange(index, state.isFocused) }
                                .then(if (selected) Modifier.focusRequester(selectedRequester) else Modifier)
                                .selectable(
                                    selected = selected,
                                    interactionSource = null,
                                    indication = DodoFocusIndication.pressOnly(itemShape),
                                    role = Role.Tab,
                                    onClick = { onSelect(item.key) },
                                ),
                    )
                }
            }
        }
        Spacer(Modifier.height(DodoDimens.spacing.m))
        Spacer(Modifier.weight(1f))
        if (avatar != null) Box(Modifier.passesSidewaysTo(selectedRequester, enabled = selectedIndex >= 0)) { avatar() }
    }
}

/** The icon in its fixed place and the label beside it, outside the bounds of the item: focus moves by the icons. */
@Composable
private fun RailItemContent(
    item: DodoNavItem,
    index: Int,
    selected: Boolean,
    highlights: NavHighlights,
    expansion: () -> Float,
    modifier: Modifier = Modifier,
) {
    val tint = rememberNavTint(index, selected, highlights)
    Box(modifier.semantics { contentDescription = item.spokenLabel }, contentAlignment = Alignment.Center) {
        NavItemIcon(item, tint, contentDescription = null)
        BasicText(
            text = item.label,
            style = DodoTheme.typography.label,
            color = tint,
            maxLines = 1,
            modifier =
                Modifier
                    .clearAndSetSemantics {}
                    .layout { measurable, constraints ->
                        val label = measurable.measure(Constraints())
                        layout(constraints.maxWidth, label.height) { label.place(constraints.maxWidth, 0) }
                    }.graphicsLayer { alpha = expansion() },
        )
    }
}

/** As wide as the item at rest, and up to the open rail as it expands. It takes no more room, so nothing moves. */
private fun Modifier.railExpansion(expansion: () -> Float): Modifier =
    layout { measurable, constraints ->
        val open = (DodoDimens.chrome.railExpandedWidth - DodoDimens.chrome.railPadding * 2).roundToPx()
        val width = lerp(constraints.maxWidth, open, expansion().coerceAtLeast(0f))
        val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
        layout(constraints.maxWidth, placeable.height) { placeable.place(0, 0) }
    }

/** Keeps the labels readable over text and artwork, up to every edge of the window around the rail. */
private fun DrawScope.drawRailBacking(
    color: Color,
    strength: Float,
) {
    if (strength <= 0f) return
    val chrome = DodoDimens.chrome
    val solid = chrome.railExpandedWidth.toPx()
    val end = solid + chrome.railBackingFade.toPx()
    // The page margin and any system bar; the window cuts off the rest.
    val around = chrome.railBackingFade.toPx()
    drawRect(
        brush = Brush.horizontalGradient(0f to color, 1f to color.copy(alpha = 0f), startX = solid, endX = end),
        topLeft = Offset(-around, -around),
        size = Size(end + around, size.height + around * 2),
        alpha = strength.coerceIn(0f, 1f),
    )
}
