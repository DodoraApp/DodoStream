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
import app.dodora.dodostream.core.designsystem.resources.gallery_open_pushed
import app.dodora.dodostream.core.designsystem.resources.gallery_panel_text
import app.dodora.dodostream.core.designsystem.resources.gallery_panel_title
import org.jetbrains.compose.resources.stringResource

/** The content of the neutral panel route: it can open a page above itself, and Back returns to it. */
@Composable
internal fun GalleryPanel(
    onOpenPushedScreen: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    DodoPanelContent(
        title = stringResource(Res.string.gallery_panel_title),
        text = stringResource(Res.string.gallery_panel_text),
        modifier = modifier,
    ) {
        DodoButton(
            text = stringResource(Res.string.gallery_open_pushed),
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
