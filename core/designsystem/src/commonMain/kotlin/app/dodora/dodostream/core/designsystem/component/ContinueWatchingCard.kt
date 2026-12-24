package app.dodora.dodostream.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoTheme

/**
 * A landscape card for resumable items: 16:9 art with a progress bar near its bottom edge, then a title and an optional [subtitle] (for example the episode). The caption area has
 * a reserved height, so focus and image loading never move the rail. Focus and scale behave like [MediaCard].
 *
 * @param progress watched fraction, clamped to 0..1.
 */
@Composable
fun ContinueWatchingCard(
    imageUrl: String?,
    title: String,
    subtitle: String?,
    progress: Float?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badge: String? = null,
    onLongClick: (() -> Unit)? = null,
    onFocusChanged: (Boolean) -> Unit = {},
) {
    val colors = DodoTheme.colors
    val art = MediaCardSize.Landscape.dpSize()
    Column(
        modifier = modifier.width(art.width).semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.s),
    ) {
        MediaArtSurface(
            size = art,
            imageUrl = imageUrl,
            title = title,
            accessibleName = null,
            onClick = onClick,
            onLongClick = onLongClick,
            onFocusChanged = onFocusChanged,
            overlay = { ArtworkMarks(badge = badge, progress = progress, watched = false) },
        )
        Column(Modifier.heightIn(min = DodoDimens.cardSizes.captionHeight).padding(horizontal = DodoDimens.spacing.xs)) {
            DodoText(text = title, style = DodoTheme.typography.bodySmall, color = colors.onSurface, maxLines = 1)
            if (subtitle != null) {
                DodoText(text = subtitle, style = DodoTheme.typography.bodySmall, color = colors.onSurfaceVariant, maxLines = 1)
            }
        }
    }
}
