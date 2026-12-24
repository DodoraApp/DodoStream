package app.dodora.dodostream.core.designsystem.component

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import app.dodora.dodostream.core.designsystem.focus.dodoFocusRing
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.common_clear
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import com.composables.icons.lucide.CircleAlert
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Search
import com.composables.icons.lucide.X
import org.jetbrains.compose.resources.stringResource

/**
 * Single-line text field on the stock Material 3 [OutlinedTextField] with the Dodo focus ring. The field is state based
 * because Compose ignores `showKeyboardOnFocus` on value based fields, which would open the keyboard whenever the
 * D-pad passes by. [supportingText] explains the field or, with [isError], what is wrong; an error also shows an icon,
 * so it stays visible while the focus ring covers the border. [trailing] is a slot for one icon button at the end.
 *
 * D-pad: Up and Down always leave the field, Left and Right leave it once the cursor is at that end of the text (Right
 * goes to [trailing] first), and center opens the keyboard. [onSubmit] runs on the keyboard's action key; without it the focus moves on.
 */
@Composable
fun DodoTextField(
    state: TextFieldState,
    placeholder: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
    trailing: (@Composable () -> Unit)? = null,
    supportingText: String? = null,
    isError: Boolean = false,
    shape: Shape = RoundedCornerShape(DodoDimens.borderRadii.m),
    keyboardOptions: KeyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
    onSubmit: (() -> Unit)? = null,
) {
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val colors = DodoTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    // Compose starts no input session while showKeyboardOnFocus is off, so center turns it on until focus leaves.
    var keyboardRequested by remember { mutableStateOf(false) }
    val field = remember { FocusRequester() }
    val trailingControl = remember { FocusRequester() }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.xs)) {
        // The trailing control lies over the field, not in its icon slot: focus search never enters a focused control.
        Box(contentAlignment = Alignment.CenterEnd) {
            OutlinedTextField(
                state = state,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .dodoFocusRing(interactionSource, shape, inside = true)
                        .focusRequester(field)
                        .focusProperties { if (trailing != null) right = trailingControl }
                        .onFocusChanged { if (!it.isFocused) keyboardRequested = false }
                        .fieldKeys(
                            state = state,
                            onMove = { focusManager.moveFocus(it) },
                            onCenter = {
                                // Starting the session shows the keyboard; an open session only needs it shown again.
                                if (keyboardRequested) keyboardController?.show() else keyboardRequested = true
                            },
                        ),
                enabled = enabled,
                lineLimits = TextFieldLineLimits.SingleLine,
                placeholder = { DodoText(text = placeholder, style = DodoTheme.typography.body, color = colors.disabled, maxLines = 1) },
                leadingIcon = leadingIcon?.let { icon -> { FieldIcon(icon) } },
                trailingIcon =
                    when {
                        trailing != null -> ({ Spacer(Modifier.size(DodoDimens.components.buttonHeight)) })
                        isError -> ({ FieldIcon(Lucide.CircleAlert) })
                        else -> null
                    },
                isError = isError,
                textStyle = DodoTheme.typography.body,
                keyboardOptions = keyboardOptions.copy(showKeyboardOnFocus = keyboardRequested),
                onKeyboardAction = {
                    if (onSubmit != null) {
                        keyboardController?.hide()
                        onSubmit()
                    } else {
                        focusManager.moveFocus(FocusDirection.Down)
                    }
                },
                shape = shape,
                colors = fieldColors(),
                interactionSource = interactionSource,
            )
            if (trailing != null) {
                Box(
                    Modifier
                        .padding(end = DodoDimens.spacing.xs)
                        .focusRequester(trailingControl)
                        .focusProperties { left = field },
                ) { trailing() }
            }
        }
        if (supportingText != null) {
            DodoText(
                text = supportingText,
                style = DodoTheme.typography.bodySmall,
                color = if (isError) colors.error else colors.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = DodoDimens.spacing.m),
            )
        }
    }
}

/**
 * The search field: a pill with a search icon and a clear button once there is text. [onSearch] runs on the keyboard's
 * search key; observe [state] to search while typing.
 */
@Composable
fun DodoSearchField(
    state: TextFieldState,
    placeholder: String,
    onSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val field = remember { FocusRequester() }
    val hasText by remember(state) { derivedStateOf { state.text.isNotEmpty() } }
    DodoTextField(
        state = state,
        placeholder = placeholder,
        modifier = modifier.focusRequester(field),
        leadingIcon = Lucide.Search,
        trailing =
            if (hasText) {
                {
                    DodoIconButton(
                        icon = Lucide.X,
                        contentDescription = stringResource(Res.string.common_clear),
                        onClick = {
                            // The button disappears with the text, so the field takes its focus first.
                            field.requestFocus()
                            state.clearText()
                        },
                        ringInside = true,
                    )
                }
            } else {
                null
            },
        shape = CircleShape,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        onSubmit = onSearch,
    )
}

private fun Modifier.fieldKeys(
    state: TextFieldState,
    onMove: (FocusDirection) -> Boolean,
    onCenter: () -> Unit,
): Modifier =
    onPreviewKeyEvent { event ->
        if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
        val cursor = state.selection
        when (event.key) {
            Key.DirectionUp -> {
                val _ = onMove(FocusDirection.Up)
                true
            }

            Key.DirectionDown -> {
                val _ = onMove(FocusDirection.Down)
                true
            }

            Key.DirectionLeft -> {
                cursor.collapsed && cursor.start == 0 && onMove(FocusDirection.Left)
            }

            Key.DirectionRight -> {
                cursor.collapsed && cursor.end == state.text.length && onMove(FocusDirection.Right)
            }

            Key.DirectionCenter -> {
                onCenter()
                true
            }

            else -> {
                false
            }
        }
    }

@Composable
private fun FieldIcon(icon: ImageVector) {
    Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(DodoDimens.iconSizes.medium))
}

/**
 * Compose shows focus indications only after key input, never after a touch. The stock border marks a tapped field, in the
 * colour of the focus ring, which covers it when the D-pad brings focus.
 */
@Composable
private fun fieldColors(): TextFieldColors {
    val colors = DodoTheme.colors
    return OutlinedTextFieldDefaults.colors(
        focusedTextColor = colors.onSurface,
        unfocusedTextColor = colors.onSurface,
        disabledTextColor = colors.disabled,
        errorTextColor = colors.onSurface,
        focusedContainerColor = colors.surfaceContainer,
        unfocusedContainerColor = colors.surfaceContainer,
        disabledContainerColor = colors.surfaceContainer,
        errorContainerColor = colors.surfaceContainer,
        cursorColor = colors.primary,
        errorCursorColor = colors.error,
        focusedBorderColor = colors.onSurface,
        unfocusedBorderColor = colors.outlineVariant,
        disabledBorderColor = colors.outlineVariant,
        errorBorderColor = colors.error,
        focusedLeadingIconColor = colors.onSurface,
        unfocusedLeadingIconColor = colors.onSurfaceVariant,
        errorLeadingIconColor = colors.onSurfaceVariant,
        errorTrailingIconColor = colors.error,
    )
}
