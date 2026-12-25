package app.dodora.dodostream.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.ColorProducer
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.text.style.TextOverflow
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoMotion
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Groups navigation items for focus. Focus entering the group always goes to the selected item, never to an item the
 * user only passed over, so the chrome opens on "where am I".
 */
internal fun Modifier.navigationFocusGroup(
    selectedItem: FocusRequester,
    enabled: Boolean,
): Modifier = focusProperties { onEnter = { if (enabled) selectedItem.requestFocus() } }.focusGroup()

/**
 * For the account of a rail: a step sideways from the content goes to the selected item instead. The account keeps a group
 * of its own. One around the whole rail would be as high as the window and so never below anything, but a page sends Down
 * from its header into its list only if the platform finds something below.
 */
internal fun Modifier.passesSidewaysTo(
    selectedItem: FocusRequester,
    enabled: Boolean,
): Modifier =
    focusProperties {
        onEnter = {
            val isSideways = requestedFocusDirection == FocusDirection.Left || requestedFocusDirection == FocusDirection.Right
            if (enabled && isSideways) selectedItem.requestFocus()
        }
    }.focusGroup()

/** Down at the end of the content beside a rail leads nowhere, and not into the rail. */
internal fun Modifier.endsAtTheBottom(): Modifier =
    focusProperties { onExit = { if (requestedFocusDirection == FocusDirection.Down) cancelFocusChange() } }.focusGroup()

/** One destination in the navigation chrome. */
@Immutable
data class DodoNavItem(
    val key: String,
    val label: String,
    val icon: ImageVector,
    /** What is new there, for a dot at the icon and as a text for screen readers. Null without news. */
    val news: String? = null,
) {
    internal val spokenLabel: String get() = listOfNotNull(label, news).joinToString()
}

/**
 * A fill that travels between navigation items. [position] is an item index (fractional while it moves) and [presence]
 * its opacity. Both are read only while drawing, so a moving highlight costs no recomposition.
 */
@Stable
internal class NavHighlight(
    initialPosition: Float,
    initialPresence: Float,
) {
    private val positionAnimation = Animatable(initialPosition)
    private val presenceAnimation = Animatable(initialPresence)
    val position: Float get() = positionAnimation.value
    val presence: Float get() = presenceAnimation.value

    /** How much of the item at [index] the highlight covers right now, from 0 to 1. */
    fun coverage(index: Int): Float = (1f - abs(position - index)).coerceIn(0f, 1f) * presence

    /** Glides to [index], appears there when it was hidden, or fades out where it is when [index] is null. */
    suspend fun moveTo(index: Int?) {
        if (index == null) {
            presenceAnimation.animateTo(0f, DodoMotion.short())
            return
        }
        if (presence == 0f) positionAnimation.snapTo(index.toFloat())
        coroutineScope {
            launch { presenceAnimation.animateTo(1f, DodoMotion.short()) }
            positionAnimation.animateTo(index.toFloat(), DodoMotion.glide())
        }
    }
}

/** A [NavHighlight] that follows [index]; null hides it. */
@Composable
internal fun rememberNavHighlight(index: Int?): NavHighlight {
    val highlight = remember { NavHighlight(initialPosition = index?.toFloat() ?: 0f, initialPresence = if (index == null) 0f else 1f) }
    LaunchedEffect(index) { highlight.moveTo(index) }
    return highlight
}

/** Selection and focus of one navigation group. */
@Stable
internal class NavHighlights(
    val selection: NavHighlight,
    val focus: NavHighlight,
    val onItemFocusChange: (index: Int, focused: Boolean) -> Unit,
)

@Composable
internal fun rememberNavHighlights(selectedIndex: Int): NavHighlights {
    var focusedIndex by remember { mutableStateOf<Int?>(null) }
    val selection = rememberNavHighlight(selectedIndex.takeIf { it >= 0 })
    val focus = rememberNavHighlight(focusedIndex)
    return remember(selection, focus) {
        NavHighlights(selection, focus) { index, focused ->
            if (focused) {
                focusedIndex = index
            } else if (focusedIndex == index) {
                focusedIndex = null
            }
        }
    }
}

/**
 * The two fills of the chrome: a quiet `primaryContainer` pill marks where you are, and a light `onSurface` pill is
 * where the D-pad is. They differ in brightness, not only in hue, so they read from across the room.
 * [translate] turns a position and the pill size into its offset.
 */
@Composable
internal fun NavHighlightPills(
    highlights: NavHighlights,
    shape: Shape,
    modifier: Modifier = Modifier,
    translate: GraphicsLayerScope.(position: Float) -> Unit,
) {
    val colors = DodoTheme.colors
    listOf(highlights.selection to colors.primaryContainer, highlights.focus to colors.onSurface).forEach { (highlight, color) ->
        Box(
            modifier
                .graphicsLayer {
                    translate(highlight.position)
                    alpha = highlight.presence
                    val scale = HIDDEN_PILL_SCALE + (1f - HIDDEN_PILL_SCALE) * highlight.presence
                    scaleX = scale
                    scaleY = scale
                }.background(color, shape),
        )
    }
}

/** The colour of an item. It follows the pills as they pass underneath and is resolved while drawing. */
@Composable
internal fun rememberNavTint(
    index: Int,
    selected: Boolean,
    highlights: NavHighlights,
): ColorProducer {
    val colors = DodoTheme.colors
    return remember(colors, index, selected, highlights) {
        // On the light pill the selected item keeps an accent tint, so "focused" and "focused and selected" differ.
        val onFocus = if (selected) colors.primaryContainer else colors.background
        ColorProducer {
            val resting = lerp(colors.onSurfaceVariant, colors.onPrimaryContainer, highlights.selection.coverage(index))
            lerp(resting, onFocus, highlights.focus.coverage(index))
        }
    }
}

/**
 * Icon over a label, in the tab bar. An item changes colour exactly when the highlight reaches it.
 */
@Composable
internal fun NavItemContent(
    item: DodoNavItem,
    index: Int,
    selected: Boolean,
    highlights: NavHighlights,
    modifier: Modifier = Modifier,
) {
    val tint = rememberNavTint(index, selected, highlights)
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        NavItemIcon(item, tint, contentDescription = item.news)
        BasicText(
            text = item.label,
            style = DodoTheme.typography.label,
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            autoSize = DodoTheme.typography.label.shrinking(),
        )
    }
}

/** The icon, with a dot at its corner while there is news. */
@Composable
internal fun NavItemIcon(
    item: DodoNavItem,
    tint: ColorProducer,
    contentDescription: String?,
    modifier: Modifier = Modifier,
) {
    Box(modifier) {
        Icon(
            painter = rememberVectorPainter(item.icon),
            tint = tint,
            contentDescription = contentDescription,
            modifier = Modifier.size(DodoDimens.iconSizes.medium),
        )
        if (item.news != null) DodoNewsDot(Modifier.align(Alignment.TopEnd))
    }
}

/** Says that something new waits here. */
@Composable
fun DodoNewsDot(modifier: Modifier = Modifier) {
    val colors = DodoTheme.colors
    Box(
        modifier
            .size(DodoDimens.chrome.newsDot)
            .background(colors.background, CircleShape)
            .padding(DodoDimens.chrome.newsDotEdge)
            .background(colors.primary, CircleShape),
    )
}

private const val HIDDEN_PILL_SCALE = 0.9f
