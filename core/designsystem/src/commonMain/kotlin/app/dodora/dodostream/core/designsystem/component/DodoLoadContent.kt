package app.dodora.dodostream.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import app.dodora.dodostream.core.designsystem.focus.screenFocus
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.common_try_again
import app.dodora.dodostream.core.designsystem.resources.state_failed_message
import app.dodora.dodostream.core.designsystem.resources.state_failed_title
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoMotion
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import com.composables.icons.lucide.CircleAlert
import com.composables.icons.lucide.CloudOff
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.RotateCcw
import kotlinx.coroutines.delay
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
    when (state) {
        DodoLoadState.Loading -> DelayedLoading(modifier) { ProvideSkeletonPulse(loading) }
        DodoLoadState.Empty -> Centered(modifier, empty)
        DodoLoadState.Failed -> Centered(modifier) { FailedState(onRetry) }
        is DodoLoadState.Ready -> Box(modifier) { content(state.value) }
    }
}

/** Holds the space at once but stays invisible for a moment, so a fast answer does not flash a skeleton. */
@Composable
private fun DelayedLoading(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val alpha = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(LOADING_DELAY_MILLIS)
        alpha.animateTo(1f, DodoMotion.medium())
    }
    Box(modifier.testTag("dodo-loading").graphicsLayer { this.alpha = alpha.value }) { content() }
}

@Composable
private fun Centered(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) { content() }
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
 * [actionLabel] it offers something else than "Try again".
 */
@Composable
fun DodoNotice(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector = Lucide.CircleAlert,
    actionLabel: String = stringResource(Res.string.common_try_again),
    onRetry: (() -> Unit)? = null,
) {
    val colors = DodoTheme.colors
    Row(
        modifier = modifier.fillMaxWidth().heightIn(min = DodoDimens.components.buttonHeight),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(DodoDimens.spacing.s),
    ) {
        DodoIcon(icon, contentDescription = null, tint = colors.onSurfaceVariant, size = DodoDimens.iconSizes.small)
        DodoText(
            text = text,
            style = DodoTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
            // Room for the ring of the button beside it.
            modifier = Modifier.weight(1f, fill = false).padding(vertical = DodoDimens.spacing.s).padding(end = DodoDimens.spacing.s),
        )
        if (onRetry != null) {
            DodoButton(
                text = actionLabel,
                onClick = onRetry,
                variant = DodoButtonVariant.Tertiary,
                modifier = Modifier.screenFocus("notice-$text"),
            )
        }
    }
}

private const val LOADING_DELAY_MILLIS = 200L
