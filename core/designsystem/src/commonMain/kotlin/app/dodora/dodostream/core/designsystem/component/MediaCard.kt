package app.dodora.dodostream.core.designsystem.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.zIndex
import app.dodora.dodostream.core.designsystem.focus.DodoFocusIndication
import app.dodora.dodostream.core.designsystem.focus.dodoClickable
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.common_watched
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoMotion
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.Lucide
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

/** The three card shapes: 2:3 poster, 1:1 square and 16:9 landscape artwork. */
enum class MediaCardSize {
    Poster,
    Square,
    Landscape,
}

/** The artwork size of this shape: smaller on phones and below the pinned stage, so there is always more to see. */
@Composable
@ReadOnlyComposable
fun MediaCardSize.dpSize(): DpSize {
    val dense = LocalRailStyle.current.dense
    val compact = DodoTheme.windowSizeClass.usesCompactCards
    val sizes = DodoDimens.cardSizes
    return when (this) {
        MediaCardSize.Poster -> {
            when {
                compact -> sizes.posterCompact
                dense -> sizes.posterDense
                else -> sizes.poster
            }
        }

        MediaCardSize.Square -> {
            when {
                compact -> sizes.squareCompact
                dense -> sizes.squareDense
                else -> sizes.square
            }
        }

        MediaCardSize.Landscape -> {
            when {
                compact -> sizes.landscapeCompact
                dense -> sizes.landscapeDense
                else -> sizes.landscape
            }
        }
    }
}

/**
 * Fixed-size art card with the Dodo focus ring and focus scale, and its name in one line below. Ring, scale and
 * [modifier] are those of the artwork alone.
 * Missing or failing art falls back to a flat tonal tile with the title initial; the card never fetches data itself.
 * Rails that hold these cards must leave room for the ring and the scale (horizontal content padding of at least
 * `spacing.s`), because lazy lists clip their content.
 *
 * @param title the name below the artwork and the accessible name; also the source of the fallback initial.
 * @param animatedUrl a moving version of the picture, which plays over it while the card rests under key focus.
 * @param badge a short label in the top start corner ("New", an episode count).
 * @param progress watched fraction, drawn as a bar near the bottom edge.
 * @param watched shows a check in the top end corner.
 * @param onLongClick opens the card's actions; a long press of OK does the same on a remote.
 * @param onFocusChanged callback for the owning rail to display focused-card metadata.
 */
@Composable
// The card is its artwork: focus, ring and the callers' tags and requesters belong there, not to the name below.
@Suppress("ktlint:compose:modifier-not-used-at-root")
fun MediaCard(
    imageUrl: String?,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: MediaCardSize = MediaCardSize.Poster,
    animatedUrl: String? = null,
    badge: String? = null,
    progress: Float? = null,
    watched: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    onFocusChanged: (Boolean) -> Unit = {},
) {
    val art = size.dpSize()
    Column(Modifier.width(art.width), verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.s)) {
        MediaArtSurface(
            size = art,
            imageUrl = imageUrl,
            title = title,
            accessibleName = title,
            onClick = onClick,
            modifier = modifier,
            onLongClick = onLongClick,
            onFocusChanged = onFocusChanged,
            animatedUrl = animatedUrl,
            overlay = { ArtworkMarks(badge = badge, progress = progress, watched = watched) },
        )
        // The card says the name already.
        CardCaption(title, Modifier.clearAndSetSemantics {})
    }
}

/** The lines below the artwork of a card: its name and, where there is one, a second line. */
@Composable
internal fun CardCaption(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
) {
    val colors = DodoTheme.colors
    Column(modifier.padding(horizontal = DodoDimens.spacing.xs)) {
        DodoText(text = title, style = DodoTheme.typography.bodySmall, color = colors.onSurface, maxLines = 1)
        if (subtitle != null) {
            DodoText(text = subtitle, style = DodoTheme.typography.bodySmall, color = colors.onSurfaceVariant, maxLines = 1)
        }
    }
}

/** The marks a card or thumbnail can carry on its artwork; each has its own corner, so they never collide. */
@Composable
internal fun BoxScope.ArtworkMarks(
    badge: String?,
    progress: Float?,
    watched: Boolean,
) {
    val inset = Modifier.padding(DodoDimens.spacing.s)
    if (badge != null) DodoBadge(text = badge, tone = DodoBadgeTone.OnArtwork, modifier = Modifier.align(Alignment.TopStart).then(inset))
    if (watched) {
        val colors = DodoTheme.colors
        Box(
            modifier =
                Modifier
                    .align(Alignment.TopEnd)
                    .then(inset)
                    .size(DodoDimens.iconSizes.medium)
                    .background(colors.primary, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            DodoIcon(
                imageVector = Lucide.Check,
                contentDescription = stringResource(Res.string.common_watched),
                tint = colors.onPrimary,
                size = DodoDimens.iconSizes.small,
            )
        }
    }
    if (progress != null) WatchedProgress(progress = progress)
}

/**
 * A rounded bar floating just above the bottom edge of the art: a dark track with the watched part in the accent. It
 * keeps clear of the rounded corners, which would cut off the first few percent.
 */
@Composable
private fun BoxScope.WatchedProgress(progress: Float) {
    val colors = DodoTheme.colors
    val fraction = progress.coerceIn(0f, 1f)
    val bar = Modifier.height(DodoDimens.components.progressThickness)
    Box(
        Modifier
            .align(Alignment.BottomCenter)
            .padding(DodoDimens.spacing.s)
            .fillMaxWidth()
            .then(bar)
            .background(colors.scrim.copy(alpha = TRACK_ALPHA), CircleShape)
            .semantics { progressBarRangeInfo = ProgressBarRangeInfo(fraction, 0f..1f) },
    ) {
        Box(Modifier.fillMaxWidth(fraction).then(bar).background(colors.primary, CircleShape))
    }
}

private const val TRACK_ALPHA = 0.6f

/** The focusable art area shared by media cards. [overlay] is drawn inside the art and clipped to its rounded shape. */
@Composable
internal fun MediaArtSurface(
    size: DpSize,
    imageUrl: String?,
    title: String,
    accessibleName: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    onFocusChanged: (Boolean) -> Unit = {},
    animatedUrl: String? = null,
    overlay: @Composable BoxScope.() -> Unit = {},
) {
    FocusableCard(
        size = size,
        accessibleName = accessibleName,
        onClick = onClick,
        modifier = modifier,
        onLongClick = onLongClick,
        onFocusChanged = onFocusChanged,
    ) { raised ->
        CardArt(
            imageUrl = imageUrl,
            title = title,
            shape = CardShape,
            modifier = Modifier.fillMaxSize(),
            animatedUrl = animatedUrl.takeIf { raised },
            overlay = overlay,
        )
    }
}

internal val CardShape = RoundedCornerShape(DodoDimens.borderRadii.l)

/**
 * A fixed-size focusable tile: scales and rises above its neighbours while focused (`graphicsLayer` and z-order only,
 * so the grid never relayouts) and draws the focus ring outside its bounds. [content] learns whether it is raised.
 */
@Composable
internal fun FocusableCard(
    size: DpSize,
    accessibleName: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    onFocusChanged: (Boolean) -> Unit = {},
    content: @Composable BoxScope.(raised: Boolean) -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    // Like the ring, it shows only to somebody who moves with keys: a page may give its first card focus after a touch too.
    val raised = focused && LocalInputModeManager.current.inputMode == InputMode.Keyboard
    val focus =
        animateFloatAsState(
            targetValue = if (raised) 1f else 0f,
            animationSpec = if (raised) DodoMotion.focusIn() else DodoMotion.short(),
            label = "mediaCardFocus",
        )
    Box(
        modifier =
            modifier
                .size(size)
                .zIndex(if (raised) 1f else 0f)
                .graphicsLayer {
                    val scale = 1f + 2 * DodoDimens.focus.cardGrowth.toPx() * focus.value / this.size.width
                    scaleX = scale
                    scaleY = scale
                }.then(if (accessibleName != null) Modifier.semantics { contentDescription = accessibleName } else Modifier)
                .onFocusChanged { state ->
                    if (focused != state.isFocused) {
                        focused = state.isFocused
                        onFocusChanged(state.isFocused)
                    }
                }.dodoClickable(
                    onClick = onClick,
                    onLongClick = onLongClick,
                    indication = DodoFocusIndication.outline(CardShape, grows = false),
                ),
        content = { content(raised) },
    )
}

/**
 * Artwork over the flat fallback tile, with [overlay] on top, all clipped to [shape] so nothing (a progress bar, a
 * badge) pokes out of the rounded corners or past the focus ring.
 */
@Composable
internal fun CardArt(
    imageUrl: String?,
    title: String,
    shape: Shape,
    modifier: Modifier = Modifier,
    animatedUrl: String? = null,
    overlay: @Composable BoxScope.() -> Unit = {},
) {
    Box(modifier.clip(shape)) {
        MissingArtTile(title = title, modifier = Modifier.fillMaxSize())
        if (!imageUrl.isNullOrBlank()) ArrivingPicture(imageUrl)
        if (!animatedUrl.isNullOrBlank()) RestingPicture(animatedUrl)
        overlay()
    }
}

/** The animated picture at [url], requested once its card has rested. Leaving the composition stops it. */
@Composable
private fun RestingPicture(url: String) {
    val decoder = LocalAnimatedPictures.current.decoder ?: return
    var isRested by remember(url) { mutableStateOf(false) }
    LaunchedEffect(url) {
        delay(REST_MILLIS)
        isRested = true
    }
    if (!isRested) return
    val context = LocalPlatformContext.current
    val request = remember(url, decoder) { ImageRequest.Builder(context).data(url).decoderFactory(decoder).build() }
    ArrivingPicture(request, modifier = Modifier.testTag("card-animation"))
}

// Start value: holding a direction loads nothing.
private const val REST_MILLIS = 600L

/** The fallback for missing artwork: a flat tonal tile with the title initial. */
@Composable
internal fun MissingArtTile(
    title: String,
    modifier: Modifier = Modifier,
) {
    val colors = DodoTheme.colors
    Box(modifier.background(colors.surfaceContainerHigh), contentAlignment = Alignment.Center) {
        DodoText(
            text = title.trim().take(1).uppercase(),
            style = DodoTheme.typography.display,
            color = colors.onSurfaceVariant,
        )
    }
}
