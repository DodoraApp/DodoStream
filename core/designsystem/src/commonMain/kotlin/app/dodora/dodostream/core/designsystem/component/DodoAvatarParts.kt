package app.dodora.dodostream.core.designsystem.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import app.dodora.dodostream.core.designsystem.focus.DodoFocusIndication
import app.dodora.dodostream.core.designsystem.focus.dodoClickable
import app.dodora.dodostream.core.designsystem.theme.DodoAvatarTone
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoMotion
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Pencil

/** The large avatar of a profile that is being made. A press opens the choice of [tone] and [icon]; the pencil says so. */
@Composable
fun DodoAvatarEditButton(
    icon: ImageVector,
    tone: DodoAvatarTone,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = DodoTheme.colors
    val dimens = DodoDimens.profiles
    Box(modifier) {
        DodoAvatar(
            icon = icon,
            contentDescription = contentDescription,
            tone = tone,
            size = dimens.editAvatar,
            onClick = onClick,
        )
        Box(
            Modifier
                .align(Alignment.BottomEnd)
                .offset(x = DodoDimens.spacing.xs, y = DodoDimens.spacing.xs)
                .size(dimens.editBadge)
                .background(colors.secondaryContainer, CircleShape)
                .border(DodoDimens.focus.borderWidth, colors.background, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            DodoIcon(Lucide.Pencil, contentDescription = null, tint = colors.onSecondaryContainer, size = dimens.editBadgeIcon)
        }
    }
}

/** One color to choose; the chosen one has a check. */
@Composable
fun DodoToneOption(
    tone: DodoAvatarTone,
    selected: Boolean,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .size(DodoDimens.profiles.toneOption)
            .option(selected, contentDescription)
            .dodoClickable(onClick = onClick, indication = DodoFocusIndication.outline(CircleShape))
            .background(tone.container, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) DodoIcon(Lucide.Check, contentDescription = null, tint = tone.content, size = DodoDimens.iconSizes.small)
    }
}

/** One symbol to choose; the chosen one is filled with the [tone] of the profile. */
@Composable
fun DodoSymbolOption(
    icon: ImageVector,
    tone: DodoAvatarTone,
    selected: Boolean,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = DodoTheme.colors
    val shape = RoundedCornerShape(DodoDimens.borderRadii.m)
    Box(
        modifier
            .height(DodoDimens.profiles.symbolOption)
            .option(selected, contentDescription)
            .dodoClickable(onClick = onClick, indication = DodoFocusIndication.inset(shape))
            .background(if (selected) tone.container else colors.surfaceContainer, shape),
        contentAlignment = Alignment.Center,
    ) {
        DodoIcon(icon, contentDescription = null, tint = if (selected) tone.content else colors.onSurface)
    }
}

private fun Modifier.option(
    selected: Boolean,
    description: String,
): Modifier =
    semantics {
        this.selected = selected
        role = Role.RadioButton
        contentDescription = description
    }

/** A page in the light of one profile. When [tone] changes, the light glides over, only while drawing. */
@Composable
fun DodoGlowPage(
    tone: DodoAvatarTone,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val glow = animateColorAsState(tone.container, DodoMotion.medium(), label = "glow")
    val background = DodoTheme.colors.background
    Box(
        modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(background)
                val color = glow.value
                drawRect(
                    Brush.radialGradient(
                        0f to color.copy(alpha = GLOW_CENTER),
                        GLOW_MIDDLE_AT to color.copy(alpha = GLOW_MIDDLE),
                        1f to color.copy(alpha = 0f),
                        center = Offset(size.width / 2, size.height * GLOW_HEIGHT),
                        radius = size.maxDimension * GLOW_RADIUS,
                    ),
                )
            },
        content = content,
    )
}

private const val GLOW_CENTER = 0.8f
private const val GLOW_MIDDLE = 0.35f
private const val GLOW_MIDDLE_AT = 0.45f
private const val GLOW_HEIGHT = 0.55f
private const val GLOW_RADIUS = 0.7f
