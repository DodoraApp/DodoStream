package app.dodora.dodostream.core.designsystem.component

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.offset

/** Reaches over the [margin] of the parent on both sides, so a scrolling row inside it runs to the edges of the window. */
fun Modifier.bleed(margin: Dp): Modifier =
    layout { measurable, constraints ->
        val extra = margin.roundToPx()
        val placeable = measurable.measure(constraints.offset(horizontal = 2 * extra))
        layout(constraints.constrainWidth(placeable.width - 2 * extra), placeable.height) { placeable.place(-extra, 0) }
    }
