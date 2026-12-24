package app.dodora.dodostream.core.designsystem.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.dodora.dodostream.core.designsystem.focus.FocusReturn
import app.dodora.dodostream.core.designsystem.focus.LocalFocusReturn
import app.dodora.dodostream.core.designsystem.focus.requestFocusAfterFrame
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoMotion
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.CircleAlert
import com.composables.icons.lucide.Lucide
import kotlinx.coroutines.delay

/** One toast. A new [id] restarts the display time, also for the same text. */
@Immutable
data class DodoToast(
    val id: Any,
    val text: String,
    val isError: Boolean = false,
    val actionLabel: String? = null,
)

/**
 * A flat pill toast, the same shape for every kind: a status icon (a primary check, or an error-coloured alert mark),
 * the message in `onSurface` and an optional action such as "Undo". It sits top-centre beside the rail layout and
 * bottom-centre, above the tab bar, on tab bar layouts; [bottomInset] is the space the tab bar and system bars occupy.
 *
 * With a remote the action takes focus, because the user has just acted and could not reach it otherwise. Any direction
 * leads back to the item in [content] that had focus, and so does the end of the display time.
 */
@Composable
fun DodoToastHost(
    toast: DodoToast?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    onAction: () -> Unit = {},
    bottomInset: Dp = 0.dp,
    content: @Composable () -> Unit = {},
) {
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    val focusReturn = remember { FocusReturn() }
    val actionFocus = remember { FocusRequester() }
    var actionFocused by remember { mutableStateOf(false) }
    val atBottom = DodoTheme.windowSizeClass.usesTabBar
    val close by rememberUpdatedState {
        if (actionFocused) focusReturn.screen?.requestFocus(FocusDirection.Down)
        currentOnDismiss()
    }
    LaunchedEffect(toast?.id) {
        if (toast == null) return@LaunchedEffect
        if (toast.actionLabel == null) {
            delay(TOAST_DURATION_MILLIS)
        } else {
            // After the page has settled: removing an item first moves focus to its neighbour, where the user returns to.
            delay(DodoMotion.SHORT_MILLIS.toLong())
            actionFocus.requestFocusAfterFrame()
            delay(ACTION_TOAST_DURATION_MILLIS)
        }
        close()
    }
    // Keeps the text while the toast fades out.
    var shown by remember { mutableStateOf(toast) }
    if (toast != null) shown = toast
    val topInset = WindowInsets.systemBars.asPaddingValues().calculateTopPadding()
    // Slide in from the edge the toast sits on.
    val direction = if (atBottom) 1 else -1
    Box(modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalFocusReturn provides focusReturn, content = content)
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(
                        start = DodoDimens.spacing.m,
                        end = DodoDimens.spacing.m,
                        top = if (atBottom) 0.dp else topInset + DodoDimens.spacing.l,
                        bottom = if (atBottom) bottomInset + DodoDimens.spacing.m else 0.dp,
                    ),
            contentAlignment = if (atBottom) Alignment.BottomCenter else Alignment.TopCenter,
        ) {
            AnimatedVisibility(
                visible = toast != null,
                enter = fadeIn(DodoMotion.short()) + slideInVertically(DodoMotion.medium()) { direction * it / 2 },
                exit = fadeOut(DodoMotion.short()) + slideOutVertically(DodoMotion.medium()) { direction * it / 2 },
            ) {
                shown?.let { current ->
                    ToastPill(current) { label ->
                        DodoButton(
                            text = label,
                            onClick = {
                                onAction()
                                close()
                            },
                            variant = DodoButtonVariant.Tertiary,
                            modifier =
                                Modifier
                                    // Room for the focus ring beside the text.
                                    .padding(start = DodoDimens.spacing.s)
                                    .onFocusChanged { actionFocused = it.isFocused }
                                    .focusRequester(actionFocus)
                                    .focusProperties {
                                        focusReturn.screen?.let { screen ->
                                            up = screen
                                            down = screen
                                            left = screen
                                            right = screen
                                        }
                                    }.testTag("dodo-toast-action"),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ToastPill(
    toast: DodoToast,
    action: @Composable (label: String) -> Unit,
) {
    val colors = DodoTheme.colors
    Row(
        modifier =
            Modifier
                .testTag("dodo-toast")
                .widthIn(max = DodoDimens.components.dialogMaxWidth)
                .heightIn(min = DodoDimens.components.rowHeight)
                .semantics { liveRegion = LiveRegionMode.Polite }
                .background(colors.surfaceContainerHighest, RoundedCornerShape(DodoDimens.borderRadii.xxl))
                .padding(
                    start = DodoDimens.spacing.l,
                    end = if (toast.actionLabel == null) DodoDimens.spacing.l else DodoDimens.spacing.s,
                    top = DodoDimens.spacing.s,
                    bottom = DodoDimens.spacing.s,
                ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(DodoDimens.spacing.s),
    ) {
        DodoIcon(
            imageVector = if (toast.isError) Lucide.CircleAlert else Lucide.Check,
            contentDescription = null,
            tint = if (toast.isError) colors.error else colors.primary,
        )
        DodoText(
            text = toast.text,
            style = DodoTheme.typography.body,
            color = colors.onSurface,
            maxLines = 3,
            modifier = Modifier.weight(1f, fill = false),
        )
        if (toast.actionLabel != null) action(toast.actionLabel)
    }
}

private const val TOAST_DURATION_MILLIS = 3_000L

/** Long enough to read, decide and press. */
private const val ACTION_TOAST_DURATION_MILLIS = 7_000L
