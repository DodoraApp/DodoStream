package app.dodora.dodostream.core.designsystem.component

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.window.DialogProperties
import app.dodora.dodostream.core.designsystem.focus.DodoFocusIndication
import app.dodora.dodostream.core.designsystem.focus.LayerFocus
import app.dodora.dodostream.core.designsystem.focus.LocalLayerFocus
import app.dodora.dodostream.core.designsystem.focus.RequestInitialFocusEffect
import app.dodora.dodostream.core.designsystem.focus.requestFocusUnless
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import app.dodora.dodostream.core.designsystem.theme.DodoWidthSizeClass

/** A labelled dialog action. */
@Immutable
data class DodoDialogAction(
    val label: String,
    val onClick: () -> Unit,
)

/**
 * Stock Material 3 alert dialog. Initial focus is chosen for TV: a [destructive] confirmation focuses the dismiss
 * action so a stray select never deletes anything; every other dialog focuses its confirm action.
 *
 * [wide] is for a long text: a remote cannot scroll it, so a wide window has to show all of it.
 */
@Composable
fun DodoDialog(
    title: String,
    onDismissRequest: () -> Unit,
    confirm: DodoDialogAction,
    modifier: Modifier = Modifier,
    dismiss: DodoDialogAction? = null,
    destructive: Boolean = false,
    wide: Boolean = false,
    content: (@Composable () -> Unit)? = null,
) {
    val initialFocus = remember { FocusRequester() }
    val focusDismiss = destructive && dismiss != null
    val isWide = wide && DodoTheme.windowSizeClass.width == DodoWidthSizeClass.Expanded
    AlertDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = {
            if (!focusDismiss) initialFocus.RequestInitialFocusEffect()
            DodoButton(
                text = confirm.label,
                onClick = confirm.onClick,
                modifier = if (focusDismiss) Modifier else Modifier.focusRequester(initialFocus),
                variant = if (destructive) DodoButtonVariant.Destructive else DodoButtonVariant.Primary,
            )
        },
        // A fixed width counts more than the greatest one of the stock dialog.
        modifier = (if (isWide) Modifier.width(DodoDimens.components.dialogWideWidth) else Modifier).then(modifier).windowTestTags(),
        dismissButton =
            dismiss?.let { action ->
                {
                    if (focusDismiss) initialFocus.RequestInitialFocusEffect()
                    DodoButton(
                        text = action.label,
                        onClick = action.onClick,
                        // Widens the stock gap, which the focus ring would fill up to the confirm button.
                        modifier =
                            Modifier
                                .padding(end = DodoDimens.spacing.xs)
                                .then(if (focusDismiss) Modifier.focusRequester(initialFocus) else Modifier),
                        variant = DodoButtonVariant.Tertiary,
                    )
                }
            },
        title = { Text(text = title) },
        text = content,
        properties = DialogProperties(usePlatformDefaultWidth = !isWide),
    )
}

/**
 * Stock Material 3 modal bottom sheet, always fully expanded so D-pad focus reaches every row. The first control in
 * [content] takes initial focus, unless the content focuses one itself; otherwise the drag handle would get it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DodoBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    DodoBottomSheet(onDismissRequest = onDismissRequest, sheetState = rememberDodoSheetState(), modifier = modifier, content = content)
}

/** A sheet is hidden or fully expanded, never in between. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun rememberDodoSheetState(): SheetState =
    rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )

/** The sheet with its state, for an owner that closes it with the stock animation. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DodoBottomSheet(
    onDismissRequest: () -> Unit,
    sheetState: SheetState,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val contentFocus = remember { FocusRequester() }
    var contentHasFocus by remember { mutableStateOf(false) }
    val layer = remember { LayerFocus() }
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier.windowTestTags(),
        sheetState = sheetState,
    ) {
        LaunchedEffect(Unit) {
            contentFocus.requestFocusUnless { contentHasFocus || layer.isLookedAfter }
        }
        Column(
            modifier = Modifier.onFocusChanged { contentHasFocus = it.hasFocus }.focusRequester(contentFocus).focusGroup(),
        ) {
            CompositionLocalProvider(LocalLayerFocus provides layer) { content() }
        }
    }
}

/** A choice in a [PickerModal]. */
@Immutable
data class DodoPickerOption(
    val key: String,
    val label: String,
    val description: String? = null,
)

/**
 * Radio list in a modal: a bottom sheet on compact windows and a dialog on wider ones (the window size class
 * decides, never a device flag). The selected option takes initial focus; choosing an option calls [onSelect]
 * and leaves dismissing to the caller, so a picker can also stay open.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PickerModal(
    title: String,
    options: List<DodoPickerOption>,
    selectedKey: String?,
    onSelect: (String) -> Unit,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val selectedIndex = options.indexOfFirst { it.key == selectedKey }.coerceAtLeast(0)
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = selectedIndex)
    val initialFocus = remember { FocusRequester() }
    val body: @Composable ColumnScope.() -> Unit = {
        DodoText(
            text = title,
            style = DodoTheme.typography.title,
            modifier = Modifier.padding(horizontal = DodoDimens.spacing.m, vertical = DodoDimens.spacing.s),
        )
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f, fill = false),
            verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.xs),
        ) {
            itemsIndexed(items = options, key = { _, option -> option.key }, contentType = { _, _ -> "picker-option" }) { index, option ->
                val isInitial = index == selectedIndex
                if (isInitial) initialFocus.RequestInitialFocusEffect()
                PickerRow(
                    option = option,
                    selected = option.key == selectedKey,
                    onClick = { onSelect(option.key) },
                    modifier = if (isInitial) Modifier.focusRequester(initialFocus) else Modifier,
                )
            }
        }
    }
    if (DodoTheme.windowSizeClass.usesDialogs) {
        BasicAlertDialog(onDismissRequest = onDismissRequest, modifier = modifier.windowTestTags()) {
            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                color = DodoTheme.colors.surfaceContainerHigh,
                tonalElevation = DodoDimens.spacing.xl,
            ) {
                Column(
                    modifier = Modifier.widthIn(max = DodoDimens.components.dialogMaxWidth).padding(DodoDimens.spacing.m),
                    content = body,
                )
            }
        }
    } else {
        DodoBottomSheet(onDismissRequest = onDismissRequest, modifier = modifier, content = body)
    }
}

@Composable
private fun PickerRow(
    option: DodoPickerOption,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = DodoTheme.colors
    val shape = RoundedCornerShape(DodoDimens.borderRadii.m)
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = DodoDimens.components.buttonHeight)
                .selectable(
                    selected = selected,
                    interactionSource = null,
                    indication = DodoFocusIndication.inset(shape),
                    role = Role.RadioButton,
                    onClick = onClick,
                ).padding(horizontal = DodoDimens.spacing.m, vertical = DodoDimens.spacing.s),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(DodoDimens.spacing.m),
    ) {
        RadioButton(selected = selected, onClick = null)
        Column(Modifier.weight(1f)) {
            DodoText(text = option.label, style = DodoTheme.typography.subtitle, color = colors.onSurface)
            if (option.description != null) {
                DodoText(text = option.description, style = DodoTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
        }
    }
}
