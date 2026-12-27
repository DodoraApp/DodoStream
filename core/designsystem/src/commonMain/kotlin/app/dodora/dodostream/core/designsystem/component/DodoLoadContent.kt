package app.dodora.dodostream.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import app.dodora.dodostream.core.designsystem.focus.rowFocus
import app.dodora.dodostream.core.designsystem.focus.screenFocus
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.common_try_again
import app.dodora.dodostream.core.designsystem.resources.state_failed_message
import app.dodora.dodostream.core.designsystem.resources.state_failed_title
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import com.composables.icons.lucide.CircleAlert
import com.composables.icons.lucide.CloudOff
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.RotateCcw
import org.jetbrains.compose.resources.stringResource

/**
 * What a page or section has to show. Stored content is [Ready] at once, also while it is being refreshed, offline or
 * after a failed refresh; [Loading] and [Failed] are only for the case that nothing is stored.
 */
@Immutable
sealed interface DodoLoadState<out T> {
    data object Loading : DodoLoadState<Nothing>

    data object Empty : DodoLoadState<Nothing>

    data object Failed : DodoLoadState<Nothing>

    data class Ready<T>(
        val value: T,
    ) : DodoLoadState<T>
}

/** Shows the right part for [state]: a delayed [loading] skeleton, [empty], a failure with "Try again", or [content]. */
@Composable
fun <T> DodoLoadContent(
    state: DodoLoadState<T>,
    onRetry: () -> Unit,
    loading: @Composable () -> Unit,
    empty: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (T) -> Unit,
) {
    DodoLoadingFade(
        isLoading = state == DodoLoadState.Loading,
        placeholder = { Box(Modifier.testTag("dodo-loading")) { loading() } },
        modifier = modifier,
    ) {
        when (state) {
            DodoLoadState.Loading -> {}

            DodoLoadState.Empty -> {
                Centered(empty)
            }

            DodoLoadState.Failed -> {
                Centered { FailedState(onRetry) }
            }

            is DodoLoadState.Ready -> {
                content(state.value)
            }
        }
    }
}

@Composable
private fun Centered(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { content() }
}

@Composable
private fun FailedState(onRetry: () -> Unit) {
    DodoMessageState(
        icon = Lucide.CloudOff,
        title = stringResource(Res.string.state_failed_title),
        message = stringResource(Res.string.state_failed_message),
        isError = true,
        action = {
            DodoButton(
                text = stringResource(Res.string.common_try_again),
                onClick = onRetry,
                variant = DodoButtonVariant.Secondary,
                icon = Lucide.RotateCcw,
                modifier = Modifier.screenFocus("try-again", initial = true).testTag("dodo-try-again"),
            )
        },
    )
}

/**
 * A quiet line in the page for a part that is missing, for example an add-on that does not answer. With another [icon] and
 * [actionLabel] it offers something else than "Try again". [error] turns the icon and the text to the error colour, for a
 * problem worth stopping for. If the line is a row of a page that leaves after the action, [focusRow] is the key of that row,
 * and focus goes on to the row that takes its place.
 */
@Composable
fun DodoNotice(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector = Lucide.CircleAlert,
    actionLabel: String = stringResource(Res.string.common_try_again),
    onRetry: (() -> Unit)? = null,
    error: Boolean = false,
    loading: Boolean = false,
    focusRow: String? = null,
) {
    val colors = DodoTheme.colors
    val tone = if (error) colors.error else colors.onSurfaceVariant
    Row(
        modifier = modifier.fillMaxWidth().heightIn(min = DodoDimens.components.buttonHeight),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(DodoDimens.spacing.s),
    ) {
        DodoIcon(icon, contentDescription = null, tint = tone, size = DodoDimens.iconSizes.small)
        DodoText(
            text = text,
            style = DodoTheme.typography.bodySmall,
            color = tone,
            // Room for the ring of the button beside it.
            modifier = Modifier.weight(1f, fill = false).padding(vertical = DodoDimens.spacing.s).padding(end = DodoDimens.spacing.s),
        )
        if (onRetry != null) {
            DodoButton(
                text = actionLabel,
                onClick = onRetry,
                variant = DodoButtonVariant.Tertiary,
                loading = loading,
                modifier = if (focusRow == null) Modifier.screenFocus("notice-$text") else Modifier.rowFocus(focusRow, "notice"),
            )
        }
    }
}
