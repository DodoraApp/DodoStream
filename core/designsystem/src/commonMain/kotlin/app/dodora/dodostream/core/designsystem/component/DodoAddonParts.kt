package app.dodora.dodostream.core.designsystem.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import app.dodora.dodostream.core.designsystem.focus.DodoFocusIndication
import app.dodora.dodostream.core.designsystem.theme.DodoAvatarTone
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoMotion
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Puzzle

/** The logo of an add-on. A symbol stands in for one that is missing or does not load. */
@Composable
fun DodoAddonLogo(
    url: String?,
    modifier: Modifier = Modifier,
    size: Dp = DodoDimens.addons.logo,
) {
    var loaded by remember(url) { mutableStateOf(false) }
    Box(
        modifier
            .size(size)
            .clip(RoundedCornerShape(DodoDimens.borderRadii.s))
            .background(DodoTheme.colors.surfaceContainerHighest),
        contentAlignment = Alignment.Center,
    ) {
        if (!loaded) DodoIcon(Lucide.Puzzle, contentDescription = null, tint = DodoTheme.colors.onSurfaceVariant)
        if (url != null) {
            AsyncImage(
                model = url,
                contentDescription = null,
                onState = { loaded = it is AsyncImagePainter.State.Success },
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/** The place for an add-on of one kind, such as streams. [logo] counts only when [isFilled]. */
@Immutable
data class DodoAddonPlace(
    val label: String,
    /** The name of the add-on, or whether one is needed. */
    val note: String,
    val icon: ImageVector,
    val isFilled: Boolean,
    val logo: String? = null,
)

/** Shows at a glance which kinds of add-ons are there and which are missing. It never takes focus. */
@Composable
fun DodoAddonPlaces(
    places: List<DodoAddonPlace>,
    modifier: Modifier = Modifier,
) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(DodoDimens.spacing.s)) {
        places.forEach { place ->
            Column(
                Modifier.weight(1f).semantics(mergeDescendants = true) {},
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                PlaceDisc(place)
                Spacer(Modifier.height(DodoDimens.spacing.s))
                DodoText(text = place.label, style = DodoTheme.typography.label, maxLines = 1)
                DodoText(
                    text = place.note,
                    style = DodoTheme.typography.bodySmall.copy(textAlign = TextAlign.Center),
                    color = DodoTheme.colors.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun PlaceDisc(place: DodoAddonPlace) {
    val colors = DodoTheme.colors
    val dimens = DodoDimens.addons
    if (place.isFilled) {
        Box {
            DodoAddonLogo(place.logo, size = dimens.place)
            Check(Modifier.align(Alignment.BottomEnd))
        }
    } else {
        Box(
            Modifier.size(dimens.place).drawBehind {
                val edge = dimens.placeEdge.toPx()
                val dash = dimens.placeDash.toPx()
                drawRoundRect(
                    color = colors.outline,
                    topLeft = Offset(edge / 2, edge / 2),
                    size = Size(size.width - edge, size.height - edge),
                    cornerRadius = CornerRadius(DodoDimens.borderRadii.m.toPx()),
                    style = Stroke(edge, pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash))),
                )
            },
            contentAlignment = Alignment.Center,
        ) {
            DodoIcon(place.icon, contentDescription = null, tint = colors.onSurfaceVariant)
        }
    }
}

/** Lies over the lower corner of what is there. */
@Composable
private fun Check(modifier: Modifier = Modifier) {
    val dimens = DodoDimens.addons
    Box(
        modifier
            .offset(x = DodoDimens.spacing.xs, y = DodoDimens.spacing.xs)
            .size(dimens.userCheck)
            .background(DodoTheme.colors.primary, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        DodoIcon(Lucide.Check, contentDescription = null, tint = DodoTheme.colors.onPrimary, size = dimens.userCheckIcon)
    }
}

/** One person in a [DodoUserStack]; [active] is false for somebody who does not use the thing. */
@Immutable
data class DodoUser(
    val icon: ImageVector,
    val tone: DodoAvatarTone,
    val active: Boolean,
)

/** Small overlapping avatars that show at a glance who uses something. It never takes focus. */
@Composable
fun DodoUserStack(
    users: List<DodoUser>,
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    val dimens = DodoDimens.addons
    Row(
        modifier.clearAndSetSemantics { this.contentDescription = contentDescription },
        horizontalArrangement = Arrangement.spacedBy(-dimens.userOverlap),
    ) {
        users.forEach { user ->
            Box(Modifier.background(DodoTheme.colors.surfaceContainer, CircleShape).padding(dimens.userEdge)) {
                UserDisc(user.icon, user.tone, user.active, Modifier.size(dimens.userAvatar - dimens.userEdge * 2))
            }
        }
    }
}

/**
 * A person to switch on or off: in color with a check when [checked], a quiet disc otherwise. [modifier] goes to the disc,
 * which is the control, so focus requesters and tags address it; hence the suppressed rule.
 */
@Suppress("ktlint:compose:modifier-not-used-at-root")
@Composable
fun DodoUserToggle(
    name: String,
    icon: ImageVector,
    tone: DodoAvatarTone,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = DodoTheme.colors
    val dimens = DodoDimens.addons
    Column(
        Modifier.width(dimens.userOptionWidth),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.s),
    ) {
        Box {
            UserDisc(
                icon = icon,
                tone = tone,
                active = checked,
                modifier =
                    modifier
                        .size(dimens.userOption)
                        .semantics { contentDescription = name }
                        .toggleable(
                            value = checked,
                            interactionSource = null,
                            indication = DodoFocusIndication.outline(CircleShape),
                            role = Role.Checkbox,
                            onValueChange = onCheckedChange,
                        ),
            )
            // Beside the disc and not in it, so that the focus ring runs under the check.
            if (checked) Check(Modifier.align(Alignment.BottomEnd))
        }
        DodoText(
            text = name,
            style = DodoTheme.typography.bodySmall.copy(textAlign = TextAlign.Center),
            color = if (checked) colors.onSurface else colors.onSurfaceVariant,
            maxLines = 1,
            modifier = Modifier.clearAndSetSemantics {},
        )
    }
}

@Composable
private fun UserDisc(
    icon: ImageVector,
    tone: DodoAvatarTone,
    active: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = DodoTheme.colors
    val container by animateColorAsState(if (active) tone.container else colors.surfaceContainerHighest, DodoMotion.short(), label = "disc")
    val content by animateColorAsState(if (active) tone.content else colors.disabled, DodoMotion.short(), label = "symbol")
    Box(modifier.background(container, CircleShape), contentAlignment = Alignment.Center) {
        DodoIcon(icon, contentDescription = null, tint = content, modifier = Modifier.fillMaxSize(SYMBOL_SHARE))
    }
}

private const val SYMBOL_SHARE = 0.5f
