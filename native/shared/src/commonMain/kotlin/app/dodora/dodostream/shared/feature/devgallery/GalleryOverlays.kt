package app.dodora.dodostream.shared.feature.devgallery

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import app.dodora.dodostream.core.designsystem.component.DodoBottomSheet
import app.dodora.dodostream.core.designsystem.component.DodoButton
import app.dodora.dodostream.core.designsystem.component.DodoButtonVariant
import app.dodora.dodostream.core.designsystem.component.DodoDialog
import app.dodora.dodostream.core.designsystem.component.DodoDialogAction
import app.dodora.dodostream.core.designsystem.component.DodoPanelContent
import app.dodora.dodostream.core.designsystem.component.DodoPickerOption
import app.dodora.dodostream.core.designsystem.component.DodoText
import app.dodora.dodostream.core.designsystem.component.PickerModal
import app.dodora.dodostream.core.designsystem.focus.screenFocus
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.common_cancel
import app.dodora.dodostream.core.designsystem.resources.gallery_destructive_confirm
import app.dodora.dodostream.core.designsystem.resources.gallery_destructive_text
import app.dodora.dodostream.core.designsystem.resources.gallery_destructive_title
import app.dodora.dodostream.core.designsystem.resources.gallery_dialog_confirm
import app.dodora.dodostream.core.designsystem.resources.gallery_dialog_text
import app.dodora.dodostream.core.designsystem.resources.gallery_dialog_title
import app.dodora.dodostream.core.designsystem.resources.gallery_open_destructive
import app.dodora.dodostream.core.designsystem.resources.gallery_open_dialog
import app.dodora.dodostream.core.designsystem.resources.gallery_open_panel
import app.dodora.dodostream.core.designsystem.resources.gallery_open_picker
import app.dodora.dodostream.core.designsystem.resources.gallery_open_sheet
import app.dodora.dodostream.core.designsystem.resources.gallery_option_a
import app.dodora.dodostream.core.designsystem.resources.gallery_option_b
import app.dodora.dodostream.core.designsystem.resources.gallery_option_c
import app.dodora.dodostream.core.designsystem.resources.gallery_picker_title
import app.dodora.dodostream.core.designsystem.resources.gallery_sheet_text
import app.dodora.dodostream.core.designsystem.resources.gallery_sheet_title
import app.dodora.dodostream.core.designsystem.resources.gallery_show_error_toast
import app.dodora.dodostream.core.designsystem.resources.gallery_show_toast
import app.dodora.dodostream.core.designsystem.resources.gallery_toast_error
import app.dodora.dodostream.core.designsystem.resources.gallery_toast_message
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import app.dodora.dodostream.shared.message.AppMessage
import org.jetbrains.compose.resources.stringResource

private enum class GalleryOverlay {
    None,
    Dialog,
    Destructive,
    Picker,
    Sheet,
}

/**
 * Buttons that open each overlay: a dialog, a destructive dialog (Cancel takes initial focus), the adaptive picker (a
 * bottom sheet on compact windows, a dialog otherwise), a bottom sheet, the panel route, and the two toast kinds.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun OverlaySamples(
    onMessage: (AppMessage) -> Unit,
    onOpenPanel: () -> Unit,
) {
    var overlay by rememberSaveable { mutableStateOf(GalleryOverlay.None) }
    var option by rememberSaveable { mutableStateOf("a") }
    val close = { overlay = GalleryOverlay.None }
    val cancel = stringResource(Res.string.common_cancel)

    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(DodoDimens.components.controlGap),
        verticalArrangement = Arrangement.spacedBy(DodoDimens.components.controlGap),
    ) {
        DodoButton(
            text = stringResource(Res.string.gallery_open_dialog),
            onClick = { overlay = GalleryOverlay.Dialog },
            variant = DodoButtonVariant.Secondary,
            modifier = Modifier.testTag("gallery-open-dialog"),
        )
        DodoButton(
            text = stringResource(Res.string.gallery_open_destructive),
            onClick = { overlay = GalleryOverlay.Destructive },
            variant = DodoButtonVariant.Secondary,
            modifier = Modifier.testTag("gallery-open-destructive"),
        )
        DodoButton(
            text = stringResource(Res.string.gallery_open_picker),
            onClick = { overlay = GalleryOverlay.Picker },
            variant = DodoButtonVariant.Secondary,
            modifier = Modifier.testTag("gallery-open-picker"),
        )
        DodoButton(
            text = stringResource(Res.string.gallery_open_sheet),
            onClick = { overlay = GalleryOverlay.Sheet },
            variant = DodoButtonVariant.Secondary,
            modifier = Modifier.testTag("gallery-open-sheet"),
        )
        DodoButton(
            text = stringResource(Res.string.gallery_open_panel),
            onClick = onOpenPanel,
            variant = DodoButtonVariant.Secondary,
            modifier = Modifier.screenFocus("panel").testTag("gallery-open-panel"),
        )
        DodoButton(
            text = stringResource(Res.string.gallery_show_toast),
            onClick = { onMessage(AppMessage(Res.string.gallery_toast_message)) },
            variant = DodoButtonVariant.Tertiary,
            modifier = Modifier.testTag("gallery-show-toast"),
        )
        DodoButton(
            text = stringResource(Res.string.gallery_show_error_toast),
            onClick = { onMessage(AppMessage(Res.string.gallery_toast_error, isError = true)) },
            variant = DodoButtonVariant.Tertiary,
        )
    }

    when (overlay) {
        GalleryOverlay.None -> {}

        GalleryOverlay.Dialog -> {
            DodoDialog(
                title = stringResource(Res.string.gallery_dialog_title),
                onDismissRequest = close,
                confirm = DodoDialogAction(stringResource(Res.string.gallery_dialog_confirm), close),
                dismiss = DodoDialogAction(cancel, close),
                content = { DodoText(text = stringResource(Res.string.gallery_dialog_text), style = DodoTheme.typography.body) },
            )
        }

        GalleryOverlay.Destructive -> {
            DodoDialog(
                title = stringResource(Res.string.gallery_destructive_title),
                onDismissRequest = close,
                confirm = DodoDialogAction(stringResource(Res.string.gallery_destructive_confirm), close),
                dismiss = DodoDialogAction(cancel, close),
                destructive = true,
                content = { DodoText(text = stringResource(Res.string.gallery_destructive_text), style = DodoTheme.typography.body) },
            )
        }

        GalleryOverlay.Picker -> {
            PickerModal(
                title = stringResource(Res.string.gallery_picker_title),
                options =
                    listOf(
                        DodoPickerOption("a", stringResource(Res.string.gallery_option_a)),
                        DodoPickerOption(
                            "b",
                            stringResource(Res.string.gallery_option_b),
                            description = stringResource(Res.string.gallery_dialog_text),
                        ),
                        DodoPickerOption("c", stringResource(Res.string.gallery_option_c)),
                    ),
                selectedKey = option,
                onSelect = {
                    option = it
                    close()
                },
                onDismissRequest = close,
            )
        }

        GalleryOverlay.Sheet -> {
            DodoBottomSheet(onDismissRequest = close) {
                DodoPanelContent(
                    title = stringResource(Res.string.gallery_sheet_title),
                    text = stringResource(Res.string.gallery_sheet_text),
                ) {
                    DodoButton(text = cancel, onClick = close, variant = DodoButtonVariant.Secondary)
                }
            }
        }
    }
}
