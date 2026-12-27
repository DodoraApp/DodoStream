package app.dodora.dodostream.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoTheme

/**
 * The layout of a short message or question in a [DodoPanel] or [DodoBottomSheet]: [title], [text] and below them the
 * buttons in [actions], most important first. The buttons share one width, so they read as one group and D-pad moves
 * straight down.
 */
@Composable
fun DodoPanelContent(
    title: String,
    modifier: Modifier = Modifier,
    text: String? = null,
    actions: @Composable () -> Unit,
) {
    Column(modifier.fillMaxWidth().padding(start = DodoDimens.spacing.l, end = DodoDimens.spacing.l, bottom = DodoDimens.spacing.l)) {
        // In a low window the text scrolls, and the buttons stay in sight.
        Column(
            modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.s),
        ) {
            DodoText(text = title, style = DodoTheme.typography.title)
            if (text != null) {
                DodoText(text = text, style = DodoTheme.typography.body, color = DodoTheme.colors.onSurfaceVariant)
            }
        }
        EqualWidthStack(Modifier.padding(top = DodoDimens.spacing.l), actions)
    }
}

/** Stacks its children and gives each the full width, whatever their own size is. */
@Composable
private fun EqualWidthStack(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Layout(content, modifier) { measurables, constraints ->
        val gap = DodoDimens.spacing.m.roundToPx()
        val placeables = measurables.map { it.measure(constraints.copy(minWidth = constraints.maxWidth, minHeight = 0)) }
        val height = placeables.sumOf { it.height } + gap * (placeables.size - 1).coerceAtLeast(0)
        layout(constraints.maxWidth, height) {
            var y = 0
            placeables.forEach {
                it.placeRelative(0, y)
                y += it.height + gap
            }
        }
    }
}
