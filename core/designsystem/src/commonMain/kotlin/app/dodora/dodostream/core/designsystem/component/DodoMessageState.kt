package app.dodora.dodostream.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoTheme

/**
 * What a screen or section shows instead of content: nothing there yet, no results, or an error. It says what happened
 * and offers the way out in [action] (one or two buttons, stacked). [isError] tints the icon.
 */
@Composable
fun DodoMessageState(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
    message: String? = null,
    isError: Boolean = false,
    action: (@Composable () -> Unit)? = null,
) = DodoMessageState(title, modifier, message, action) {
    val colors = DodoTheme.colors
    Box(
        Modifier
            .size(DodoDimens.components.messageIconDisc)
            .background(colors.surfaceContainerHigh, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        DodoIcon(
            imageVector = icon,
            contentDescription = null,
            tint = if (isError) colors.error else colors.onSurfaceVariant,
            size = DodoDimens.iconSizes.large,
        )
    }
}

/** The same with a [picture] that says more than an icon. */
@Composable
fun DodoMessageState(
    title: String,
    modifier: Modifier = Modifier,
    message: String? = null,
    action: (@Composable () -> Unit)? = null,
    picture: @Composable () -> Unit,
) {
    Column(
        modifier = modifier.widthIn(max = DodoDimens.components.messageMaxWidth),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.s),
    ) {
        picture()
        Spacer(Modifier.height(DodoDimens.spacing.xs))
        DodoText(text = title, style = DodoTheme.typography.title.copy(textAlign = TextAlign.Center))
        if (message != null) {
            DodoText(
                text = message,
                style = DodoTheme.typography.body.copy(textAlign = TextAlign.Center),
                color = DodoTheme.colors.onSurfaceVariant,
            )
        }
        if (action != null) {
            Spacer(Modifier.height(DodoDimens.spacing.s))
            action()
        }
    }
}
