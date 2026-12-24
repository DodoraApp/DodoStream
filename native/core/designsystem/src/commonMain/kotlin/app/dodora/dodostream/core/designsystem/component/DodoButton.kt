package app.dodora.dodostream.core.designsystem.component

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.dodora.dodostream.core.designsystem.focus.dodoFocusRing
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoTheme

/** Button variants of the DodoStream design system. */
enum class DodoButtonVariant {
    Primary,
    Secondary,
    Tertiary,
    Destructive,
}

/**
 * Stock Material 3 button on Dodo tokens: 48 dp high, tonal by variant, with the Dodo focus ring around it. The
 * label takes the content colour of the button, so the stock disabled state (dimmed on a faint container) stays
 * readable. While [loading], a spinner takes the place of the [icon] and clicks do nothing, but the button keeps its
 * focus, so a D-pad user is not thrown elsewhere.
 */
@Composable
fun DodoButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: DodoButtonVariant = DodoButtonVariant.Primary,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    loading: Boolean = false,
    /** The longest [text] while it changes, such as a number that counts down. The button keeps the width for it. */
    longestText: String? = null,
) {
    val colors = DodoTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val buttonModifier = modifier.dodoFocusRing(interactionSource, CircleShape).height(DodoDimens.components.buttonHeight)
    val action = { if (!loading) onClick() }
    val contentPadding = PaddingValues(horizontal = DodoDimens.spacing.l, vertical = DodoDimens.spacing.s)
    val (container, content) =
        when (variant) {
            DodoButtonVariant.Primary -> colors.primary to colors.onPrimary
            DodoButtonVariant.Secondary -> colors.secondaryContainer to colors.onSecondaryContainer
            DodoButtonVariant.Tertiary -> Color.Transparent to colors.onSurface
            DodoButtonVariant.Destructive -> colors.error to colors.onError
        }
    if (variant == DodoButtonVariant.Tertiary) {
        TextButton(
            onClick = action,
            modifier = buttonModifier,
            enabled = enabled,
            contentPadding = contentPadding,
            colors = ButtonDefaults.textButtonColors(contentColor = content),
            interactionSource = interactionSource,
        ) {
            ButtonLabel(text, icon, loading, longestText)
        }
    } else {
        Button(
            onClick = action,
            modifier = buttonModifier,
            enabled = enabled,
            contentPadding = contentPadding,
            colors = ButtonDefaults.buttonColors(containerColor = container, contentColor = content),
            interactionSource = interactionSource,
        ) {
            ButtonLabel(text, icon, loading, longestText)
        }
    }
}

@Composable
private fun RowScope.ButtonLabel(
    text: String,
    icon: ImageVector?,
    loading: Boolean,
    longestText: String?,
) {
    // Colours come from LocalContentColor, which the button sets for its enabled and disabled states.
    if (loading) {
        CircularProgressIndicator(
            modifier = Modifier.size(DodoDimens.iconSizes.small),
            color = LocalContentColor.current,
            trackColor = Color.Transparent,
            strokeWidth = SPINNER_STROKE.dp,
        )
    } else if (icon != null) {
        Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(DodoDimens.iconSizes.small))
    }
    if (loading || icon != null) Spacer(Modifier.width(DodoDimens.spacing.s))
    val style = DodoTheme.typography.button.copy(color = Color.Unspecified)
    Text(
        text = text,
        modifier = if (longestText == null) Modifier else Modifier.widthIn(min = widthOf(longestText, style)),
        style = style,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

private const val SPINNER_STROKE = 2

/** How much an icon button stands out: bare on its surface, or on a tonal disc beside buttons and over artwork. */
enum class DodoIconButtonVariant {
    Plain,
    Tonal,
}

/**
 * Icon button with the stock Material 3 interaction model, a Lucide icon and the Dodo focus ring, as high as a
 * [DodoButton]. [selected] makes it a toggle (My List, watched): on is a `primaryContainer` disc, null is no toggle.
 * [ringInside] draws the focus ring inside the bounds, for a button in a container too tight for a ring around it.
 */
@Composable
fun DodoIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: DodoIconButtonVariant = DodoIconButtonVariant.Plain,
    selected: Boolean? = null,
    enabled: Boolean = true,
    ringInside: Boolean = false,
) {
    val colors = DodoTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val container =
        when {
            selected == true -> colors.primaryContainer
            variant == DodoIconButtonVariant.Tonal -> colors.secondaryContainer
            else -> Color.Transparent
        }
    val content =
        when {
            selected == true -> colors.onPrimaryContainer
            variant == DodoIconButtonVariant.Tonal -> colors.onSecondaryContainer
            else -> colors.onSurface
        }
    IconButton(
        onClick = onClick,
        modifier =
            modifier
                .dodoFocusRing(interactionSource, CircleShape, inside = ringInside)
                .size(DodoDimens.components.buttonHeight)
                .then(
                    if (selected != null) {
                        Modifier.semantics { toggleableState = ToggleableState(selected) }
                    } else {
                        Modifier
                    },
                ),
        enabled = enabled,
        colors =
            IconButtonDefaults.iconButtonColors(
                containerColor = container,
                contentColor = content,
                disabledContainerColor = if (container == Color.Transparent) container else colors.surfaceContainerHigh,
                disabledContentColor = colors.disabled,
            ),
        interactionSource = interactionSource,
        shape = CircleShape,
    ) {
        Icon(imageVector = icon, contentDescription = contentDescription, modifier = Modifier.size(DodoDimens.iconSizes.medium))
    }
}
