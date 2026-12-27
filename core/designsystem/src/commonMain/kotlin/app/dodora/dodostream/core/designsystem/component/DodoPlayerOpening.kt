package app.dodora.dodostream.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoTheme

/**
 * Over the artwork until a film begins. It has the shape of the controls that follow: a line across the window, which moves
 * while something is loading, and below it the [actions] at the right edge.
 */
@Composable
fun BoxScope.DodoPlayerOpening(
    title: String,
    subtitle: String?,
    note: String?,
    isLoading: Boolean,
    actions: List<DodoPlayerAction>,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = DodoTheme.colors
    // Where the controls that follow have it.
    PlayerBackButton(
        onBack,
        Modifier
            .align(Alignment.TopStart)
            .windowInsetsPadding(WindowInsets.displayCutout)
            .padding(horizontal = gutter(), vertical = DodoDimens.player.edge),
    )
    Column(
        modifier
            .align(Alignment.BottomStart)
            .windowInsetsPadding(WindowInsets.displayCutout)
            .padding(horizontal = gutter(), vertical = DodoDimens.player.edge),
        verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.l),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.xs)) {
            DodoText(title, style = DodoTheme.typography.headline, maxLines = 2)
            if (subtitle != null) DodoText(subtitle, style = DodoTheme.typography.body, color = colors.onSurfaceVariant, maxLines = 1)
        }
        // Keeps its place without a connection, so that nothing moves with the next attempt.
        Box(Modifier.fillMaxWidth().height(DodoDimens.components.progressThickness)) {
            if (isLoading) DodoLinearProgressIndeterminate(Modifier.fillMaxWidth())
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(DodoDimens.spacing.l)) {
            Box(Modifier.weight(1f).height(DodoDimens.components.buttonHeight), contentAlignment = Alignment.CenterStart) {
                if (note != null) DodoText(note, style = DodoTheme.typography.body, color = colors.onSurfaceVariant, maxLines = 2)
            }
            actions.forEach { ActionButton(it, alignment = Alignment.End) }
        }
    }
}
