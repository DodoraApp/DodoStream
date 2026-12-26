package app.dodora.dodostream.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import app.dodora.dodostream.core.designsystem.focus.DodoFocusIndication
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoTheme

/**
 * The floating pill tab bar for compact windows (phone, tablet portrait): the same destinations and
 * travelling pills as [DodoNavRail], laid out in a row on a flat tonal container that is as wide as its items. Like the
 * rail at rest it shows only icons: a label under each would be cut off in many languages and with a large font.
 *
 * Focus entering the bar always lands on the selected item.
 * [selectedItemFocusRequester] lets the owner send focus to the selected item.
 */
@Composable
fun DodoTabBar(
    items: List<DodoNavItem>,
    selectedKey: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    selectedItemFocusRequester: FocusRequester? = null,
) {
    val colors = DodoTheme.colors
    val chrome = DodoDimens.chrome
    val pill = RoundedCornerShape(percent = PILL_PERCENT)
    val selectedRequester = selectedItemFocusRequester ?: remember { FocusRequester() }
    val selectedIndex = items.indexOfFirst { it.key == selectedKey }
    val highlights = rememberNavHighlights(selectedIndex)
    Box(
        modifier =
            modifier
                .widthIn(max = chrome.tabItemWidth * items.size + chrome.tabBarPadding * 2)
                .fillMaxWidth()
                .height(chrome.tabBarHeight)
                .background(colors.surfaceContainerHigh, pill)
                .padding(chrome.tabBarPadding),
    ) {
        NavHighlightPills(
            highlights = highlights,
            shape = pill,
            modifier = Modifier.fillMaxWidth(1f / items.size).height(chrome.tabItemHeight),
        ) { position -> translationX = size.width * position }
        Row(Modifier.fillMaxWidth().selectableGroup().navigationFocusGroup(selectedRequester, enabled = selectedIndex >= 0)) {
            items.forEachIndexed { index, item ->
                val selected = item.key == selectedKey
                NavItemContent(
                    item = item,
                    index = index,
                    selected = selected,
                    highlights = highlights,
                    modifier =
                        Modifier
                            .weight(1f)
                            .height(chrome.tabItemHeight)
                            .testTag("tab-${item.key}")
                            .onFocusChanged { state -> highlights.onItemFocusChange(index, state.isFocused) }
                            .then(if (selected) Modifier.focusRequester(selectedRequester) else Modifier)
                            .selectable(
                                selected = selected,
                                interactionSource = null,
                                indication = DodoFocusIndication.pressOnly(pill),
                                role = Role.Tab,
                                onClick = { onSelect(item.key) },
                            ),
                )
            }
        }
    }
}

private const val PILL_PERCENT = 50
