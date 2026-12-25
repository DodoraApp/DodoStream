package app.dodora.dodostream.shared.feature.devgallery

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import app.dodora.dodostream.core.designsystem.component.DodoButton
import app.dodora.dodostream.core.designsystem.component.DodoButtonVariant
import app.dodora.dodostream.core.designsystem.component.DodoPanelContent
import app.dodora.dodostream.core.designsystem.focus.screenFocus
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.common_back
import org.jetbrains.compose.resources.stringResource

/** The content of the neutral panel route: it can open a page above itself, and Back returns to it. */
@Composable
internal fun GalleryPanel(
    onOpenPushedScreen: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    DodoPanelContent(
        title = "Panel",
        text = "A side panel on wide windows, a bottom sheet on the others. The page behind it keeps its place.",
        modifier = modifier,
    ) {
        DodoButton(
            text = "Push a screen",
            onClick = onOpenPushedScreen,
            modifier = Modifier.screenFocus("push", initial = true).testTag("gallery-panel-push"),
        )
        DodoButton(
            text = stringResource(Res.string.common_back),
            onClick = onClose,
            variant = DodoButtonVariant.Secondary,
            modifier = Modifier.screenFocus("close").testTag("gallery-panel-close"),
        )
    }
}
