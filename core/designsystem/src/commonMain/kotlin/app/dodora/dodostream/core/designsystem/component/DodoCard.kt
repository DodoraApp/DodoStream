package app.dodora.dodostream.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoTheme

/** Tonal card surface on Dodo tokens with the standard content gap between stacked children. */
@Composable
fun DodoCard(
    modifier: Modifier = Modifier,
    verticalArrangement: Arrangement.Vertical = Arrangement.spacedBy(DodoDimens.spacing.m),
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(DodoDimens.borderRadii.m),
        color = DodoTheme.colors.surfaceContainer,
    ) {
        Column(
            modifier = Modifier.padding(DodoDimens.spacing.m),
            verticalArrangement = verticalArrangement,
            content = content,
        )
    }
}
