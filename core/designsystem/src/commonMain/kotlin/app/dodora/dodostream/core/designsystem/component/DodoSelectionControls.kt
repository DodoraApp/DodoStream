package app.dodora.dodostream.core.designsystem.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.dodora.dodostream.core.designsystem.focus.directionalFocusEntry
import app.dodora.dodostream.core.designsystem.focus.dodoFocusRing
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import kotlinx.coroutines.flow.first

/**
 * Stock Material 3 filter chip on Dodo tokens. [selected] is a `primaryContainer` fill, focus the Dodo focus ring. The
 * chip is as large as it looks, so the ring frames it and neighbours keep [DodoDimens.Components.controlGap]; touch
 * still gets its 48 dp target. For a static label use [DodoBadge].
 */
@Composable
fun DodoChip(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
) {
    val colors = DodoTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(DodoDimens.borderRadii.m)
    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
        FilterChip(
            selected = selected,
            onClick = onClick,
            label = { Text(text = text, maxLines = 1) },
            modifier = modifier.dodoFocusRing(interactionSource, shape).height(DodoDimens.components.chipHeight),
            enabled = enabled,
            leadingIcon = leadingIcon?.let { icon -> { Icon(icon, contentDescription = null, Modifier.size(DodoDimens.iconSizes.small)) } },
            shape = shape,
            colors =
                FilterChipDefaults.filterChipColors(
                    selectedContainerColor = colors.primaryContainer,
                    selectedLabelColor = colors.onPrimaryContainer,
                    selectedLeadingIconColor = colors.onPrimaryContainer,
                ),
            interactionSource = interactionSource,
        )
    }
}

/**
 * One-of-N chips in a row that scrolls when they do not fit (seasons, genres, filters). The row opens on the selected
 * chip, and focus entering it lands there. It runs to the edges of its parent; [contentPadding] insets the chips.
 */
@Composable
fun DodoChipRow(
    options: List<String>,
    selectedIndex: Int,
    onSelectedIndexChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(horizontal = DodoTheme.windowSizeClass.pageGutter),
) {
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = selectedIndex.coerceAtLeast(0))
    // The selection may change without a press here, for example once more is known.
    LaunchedEffect(listState, selectedIndex) {
        val layout = snapshotFlow { listState.layoutInfo }.first { it.totalItemsCount > 0 }
        val chip = layout.visibleItemsInfo.find { it.index == selectedIndex }
        val isWhole = chip != null && chip.offset >= 0 && chip.offset + chip.size <= layout.viewportEndOffset
        if (!isWhole && selectedIndex in 0..<layout.totalItemsCount) listState.animateScrollToItem(selectedIndex)
    }
    DodoFocusRow(state = listState, entryIndex = selectedIndex, modifier = modifier, contentPadding = contentPadding) { entryModifier ->
        itemsIndexed(options, contentType = { _, _ -> "chip" }) { index, option ->
            DodoChip(
                text = option,
                selected = index == selectedIndex,
                onClick = { onSelectedIndexChange(index) },
                modifier = entryModifier(index),
            )
        }
    }
}

/**
 * One-of-N selector (tabs) on the stock Material 3 single-choice segmented buttons. Selection is a `primaryContainer`
 * pill, focus the Dodo focus ring. Every segment is a pill on one tonal track instead of the stock connected outline,
 * whose middle segments are square and would get a square ring. Focus enters on the selected segment.
 */
@Composable
fun DodoSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelectedIndexChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = DodoTheme.colors
    val group = remember { FocusRequester() }
    val entry = remember { FocusRequester() }
    // The stock row reports the width of the longest word, which cuts off a label of two.
    val widest = options.maxOfOrNull { widthOf(it, MaterialTheme.typography.labelLarge) } ?: 0.dp
    val width = (widest + DodoDimens.spacing.m * 2) * options.size + DodoDimens.spacing.xs * 2
    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
        SingleChoiceSegmentedButtonRow(
            modifier =
                modifier
                    .directionalFocusEntry(group) { entry.requestFocus() }
                    .focusGroup()
                    .width(width)
                    .background(colors.surfaceContainerHigh, CircleShape)
                    .padding(DodoDimens.spacing.xs),
            space = 0.dp,
        ) {
            options.forEachIndexed { index, label ->
                val interactionSource = remember { MutableInteractionSource() }
                SegmentedButton(
                    selected = index == selectedIndex,
                    onClick = { onSelectedIndexChange(index) },
                    shape = CircleShape,
                    modifier =
                        Modifier
                            .then(if (index == selectedIndex) Modifier.focusRequester(entry) else Modifier)
                            .dodoFocusRing(interactionSource, CircleShape, inside = true),
                    colors =
                        SegmentedButtonDefaults.colors(
                            activeContainerColor = colors.primaryContainer,
                            activeContentColor = colors.onPrimaryContainer,
                            inactiveContainerColor = Color.Transparent,
                            inactiveContentColor = colors.onSurface,
                        ),
                    border = BorderStroke(0.dp, Color.Transparent),
                    icon = {},
                    label = {
                        Text(
                            text = label,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            autoSize = MaterialTheme.typography.labelLarge.shrinking(),
                        )
                    },
                    interactionSource = interactionSource,
                )
            }
        }
    }
}
