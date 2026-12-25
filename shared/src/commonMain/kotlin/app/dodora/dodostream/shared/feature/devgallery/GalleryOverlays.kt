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
            text = "Dialog",
            onClick = { overlay = GalleryOverlay.Dialog },
            variant = DodoButtonVariant.Secondary,
            modifier = Modifier.testTag("gallery-open-dialog"),
        )
        DodoButton(
            text = "Destructive dialog",
            onClick = { overlay = GalleryOverlay.Destructive },
            variant = DodoButtonVariant.Secondary,
            modifier = Modifier.testTag("gallery-open-destructive"),
        )
        DodoButton(
            text = "Picker",
            onClick = { overlay = GalleryOverlay.Picker },
            variant = DodoButtonVariant.Secondary,
            modifier = Modifier.testTag("gallery-open-picker"),
        )
        DodoButton(
            text = "Bottom sheet",
            onClick = { overlay = GalleryOverlay.Sheet },
            variant = DodoButtonVariant.Secondary,
            modifier = Modifier.testTag("gallery-open-sheet"),
        )
        DodoButton(
            text = "Panel",
            onClick = onOpenPanel,
            variant = DodoButtonVariant.Secondary,
            modifier = Modifier.screenFocus("panel").testTag("gallery-open-panel"),
        )
        DodoButton(
            text = "Toast",
            onClick = { onMessage(AppMessage("Toast message")) },
            variant = DodoButtonVariant.Tertiary,
            modifier = Modifier.testTag("gallery-show-toast"),
        )
        DodoButton(
            text = "Error toast",
            onClick = { onMessage(AppMessage("Error toast message", isError = true)) },
            variant = DodoButtonVariant.Tertiary,
        )
    }

    when (overlay) {
        GalleryOverlay.None -> {}

        GalleryOverlay.Dialog -> {
            DodoDialog(
                title = "Dialog",
                onDismissRequest = close,
                confirm = DodoDialogAction("Confirm", close),
                dismiss = DodoDialogAction(cancel, close),
                content = { DodoText(text = "A stock Material 3 dialog with Dodo actions.", style = DodoTheme.typography.body) },
            )
        }

        GalleryOverlay.Destructive -> {
            DodoDialog(
                title = "Destructive dialog",
                onDismissRequest = close,
                confirm = DodoDialogAction("Delete", close),
                dismiss = DodoDialogAction(cancel, close),
                destructive = true,
                content = {
                    DodoText(
                        text = "Cancel takes initial focus, so a stray select changes nothing.",
                        style = DodoTheme.typography.body,
                    )
                },
            )
        }

        GalleryOverlay.Picker -> {
            PickerModal(
                title = "Picker",
                options =
                    listOf(
                        DodoPickerOption("a", "Option A"),
                        DodoPickerOption(
                            "b",
                            "Option B",
                            description = "A stock Material 3 dialog with Dodo actions.",
                        ),
                        DodoPickerOption("c", "Option C"),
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
                    title = "Bottom sheet",
                    text = "A modal sheet, always fully expanded so every row is reachable with the D-pad.",
                ) {
                    DodoButton(text = cancel, onClick = close, variant = DodoButtonVariant.Secondary)
                }
            }
        }
    }
}
