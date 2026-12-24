package app.dodora.dodostream.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoTheme

/** Names and values over a picture, to be read and not to be used. */
@Composable
fun DodoStatistics(
    rows: List<Pair<String, String>>,
    modifier: Modifier = Modifier,
) {
    val colors = DodoTheme.colors
    Column(
        modifier
            .widthIn(max = DodoDimens.player.statisticsWidth)
            .background(colors.scrim.copy(alpha = STATISTICS_ALPHA), RoundedCornerShape(DodoDimens.borderRadii.m))
            .padding(horizontal = DodoDimens.spacing.m, vertical = DodoDimens.spacing.s),
    ) {
        rows.forEach { (name, value) ->
            Row(horizontalArrangement = Arrangement.spacedBy(DodoDimens.spacing.s)) {
                DodoText(
                    name,
                    Modifier.width(DodoDimens.player.statisticsLabel),
                    style = DodoTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                )
                DodoText(value, style = DodoTheme.typography.bodySmall, maxLines = 3)
            }
        }
    }
}

private const val STATISTICS_ALPHA = 0.72f
