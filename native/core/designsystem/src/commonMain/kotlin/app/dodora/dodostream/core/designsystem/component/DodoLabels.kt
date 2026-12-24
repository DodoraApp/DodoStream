package app.dodora.dodostream.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.dodora.dodostream.core.designsystem.focus.DodoFocusIndication
import app.dodora.dodostream.core.designsystem.focus.dodoClickable
import app.dodora.dodostream.core.designsystem.theme.DodoAvatarTone
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoTheme

/** A small uppercase caption that names a group of content; the text is uppercased here so callers pass natural copy. */
@Composable
fun SectionLabel(
    text: String,
    modifier: Modifier = Modifier,
) {
    val label = DodoTheme.typography.label
    val style = remember(label) { label.copy(letterSpacing = SECTION_LABEL_TRACKING.sp) }
    DodoText(text = text.uppercase(), modifier = modifier, style = style, color = DodoTheme.colors.onSurfaceVariant, maxLines = 1)
}

private const val SECTION_LABEL_TRACKING = 1.2f

/** What a [DodoBadge] says: a neutral fact (4K, HDR), something new, or a label that sits on artwork. */
enum class DodoBadgeTone {
    Neutral,
    Accent,
    OnArtwork,
}

/** A small static label (quality, rating, "New"). It never takes focus; for a selectable label use [DodoChip]. */
@Composable
fun DodoBadge(
    text: String,
    modifier: Modifier = Modifier,
    tone: DodoBadgeTone = DodoBadgeTone.Neutral,
    icon: ImageVector? = null,
) {
    val colors = DodoTheme.colors
    val (container, content) =
        when (tone) {
            DodoBadgeTone.Neutral -> colors.surfaceContainerHighest to colors.onSurface
            DodoBadgeTone.Accent -> colors.primary to colors.onPrimary
            DodoBadgeTone.OnArtwork -> colors.background.copy(alpha = ON_ARTWORK_ALPHA) to colors.onSurface
        }
    Row(
        modifier =
            modifier
                .background(container, RoundedCornerShape(DodoDimens.borderRadii.s))
                .padding(horizontal = DodoDimens.spacing.s, vertical = BADGE_VERTICAL_PADDING.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(DodoDimens.spacing.xs),
    ) {
        if (icon != null) DodoIcon(imageVector = icon, contentDescription = null, tint = content, size = BADGE_ICON.dp)
        DodoText(text = text, style = DodoTheme.typography.label, color = content, maxLines = 1)
    }
}

internal const val ON_ARTWORK_ALPHA = 0.85f
private const val BADGE_VERTICAL_PADDING = 2
private const val BADGE_ICON = 14

/**
 * One line of facts about a title: [facts] (year, runtime, genres) joined by dots, then [badges]. It wraps on narrow
 * windows and never takes focus.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DodoMetaRow(
    facts: List<String>,
    modifier: Modifier = Modifier,
    badges: List<String> = emptyList(),
) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(DodoDimens.spacing.s),
        verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.xs),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        if (facts.isNotEmpty()) {
            DodoText(
                text = facts.joinToString(FACT_SEPARATOR),
                style = DodoTheme.typography.bodySmall,
                color = DodoTheme.colors.onSurfaceVariant,
            )
        }
        badges.forEach { DodoBadge(text = it) }
    }
}

private const val FACT_SEPARATOR = "  ·  "

/**
 * Circular profile avatar: the symbol of a profile on a disc in its [tone], or in a quiet neutral tone without one.
 * [dimmed] steps back behind the one that has the focus. Without an [onClick] it is a plain, non-focusable image; with one it is a button with the Dodo focus ring.
 */
@Composable
fun DodoAvatar(
    icon: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tone: DodoAvatarTone? = null,
    size: Dp = DodoDimens.chrome.avatar,
    dimmed: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val colors = DodoTheme.colors
    Box(
        modifier =
            modifier
                .size(size)
                .then(if (contentDescription != null) Modifier.semantics { this.contentDescription = contentDescription } else Modifier)
                .then(
                    if (onClick != null) {
                        Modifier.dodoClickable(onClick = onClick, indication = DodoFocusIndication.outline(CircleShape))
                    } else {
                        Modifier
                    },
                ).alpha(if (dimmed) DIMMED_ALPHA else 1f)
                .background(tone?.container ?: colors.surfaceContainerHighest, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        DodoIcon(imageVector = icon, contentDescription = null, tint = tone?.content ?: colors.onSurfaceVariant, size = size / 2)
    }
}

private const val DIMMED_ALPHA = 0.75f
