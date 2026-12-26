package app.dodora.dodostream.core.designsystem.component

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.common_back
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import com.composables.icons.lucide.ArrowLeft
import com.composables.icons.lucide.Lucide
import org.jetbrains.compose.resources.stringResource

/** The visible way back. */
@Composable
fun DodoBackButton(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) = DodoIconButton(
    icon = Lucide.ArrowLeft,
    contentDescription = stringResource(Res.string.common_back),
    onClick = onBack,
    variant = DodoIconButtonVariant.Tonal,
    modifier = modifier,
)

/**
 * The header of a pushed screen: a back button, the title and optional [actions] (icon buttons). It sits flat on the
 * canvas; the caller places it below the status bar.
 */
@Composable
fun DodoTopBar(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        // As one wide group the bar does not draw focus past a chip row between it and the page.
        modifier = modifier.fillMaxWidth().heightIn(min = DodoDimens.components.topBarHeight).focusGroup(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(DodoDimens.components.controlGap),
    ) {
        DodoBackButton(onBack)
        DodoText(
            text = title,
            style = DodoTheme.typography.title,
            maxLines = 1,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        actions()
    }
}
