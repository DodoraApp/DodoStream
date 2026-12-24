package app.dodora.dodostream.shared.feature.devgallery

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import app.dodora.dodostream.core.designsystem.component.DodoButton
import app.dodora.dodostream.core.designsystem.component.DodoText
import app.dodora.dodostream.core.designsystem.component.DodoTopBar
import app.dodora.dodostream.core.designsystem.focus.screenFocus
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.common_back
import app.dodora.dodostream.core.designsystem.resources.pushed_text
import app.dodora.dodostream.core.designsystem.resources.pushed_title
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import org.jetbrains.compose.resources.stringResource

/**
 * A neutral pushed screen: the top bar and one flat panel with a Back button on the canvas. It validates screen transitions (slide on
 * compact and medium windows, fade on wide ones) and focus restoration; it carries no product content.
 */
@Composable
internal fun GalleryPushedScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = DodoTheme.colors
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .background(colors.background)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = DodoTheme.windowSizeClass.pageGutter, vertical = DodoDimens.spacing.s),
    ) {
        DodoTopBar(title = stringResource(Res.string.pushed_title), onBack = onBack)
        Spacer(Modifier.weight(1f))
        Column(
            modifier =
                Modifier
                    .align(Alignment.CenterHorizontally)
                    .widthIn(max = DodoDimens.components.infoColumnMaxWidth)
                    .background(colors.surfaceContainer, RoundedCornerShape(DodoDimens.borderRadii.xl))
                    .padding(DodoDimens.spacing.l)
                    .testTag("gallery-pushed-panel"),
            verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.m),
        ) {
            DodoText(text = stringResource(Res.string.pushed_text), style = DodoTheme.typography.body, color = colors.onSurfaceVariant)
            DodoButton(
                text = stringResource(Res.string.common_back),
                onClick = onBack,
                modifier = Modifier.screenFocus("back", initial = true).testTag("gallery-pushed-back"),
            )
        }
        Spacer(Modifier.weight(1f))
    }
}
