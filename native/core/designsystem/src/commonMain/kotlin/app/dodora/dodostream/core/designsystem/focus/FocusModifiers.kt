package app.dodora.dodostream.core.designsystem.focus

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Indication
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.requireLayoutCoordinates
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.relocation.BringIntoViewModifierNode
import androidx.compose.ui.relocation.bringIntoView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.toSize
import app.dodora.dodostream.core.designsystem.theme.DodoDimens

/** A custom clickable that uses an explicit [indication]; Dodo controls use this instead of replacing LocalIndication. */
fun Modifier.dodoClickable(
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    indication: Indication? = DodoFocusIndication.inset(),
    enabled: Boolean = true,
): Modifier =
    combinedClickable(
        interactionSource = null,
        indication = indication,
        enabled = enabled,
        onClick = onClick,
        onLongClick = onLongClick,
    )

/**
 * Requests focus after the next frame, once the node and its siblings are laid out. Returns normally when the
 * target left composition before the request, which happens when a screen is dismissed right after it opens.
 */
suspend fun FocusRequester.requestFocusAfterFrame() {
    withFrameNanos {}
    try {
        requestFocus()
    } catch (_: IllegalStateException) {
        // The target left composition before focus could be requested.
    }
}

/** Focuses the first control of a layer, unless its content focuses one itself, which happens in its first frame. */
internal suspend fun FocusRequester.requestFocusUnless(contentHasFocus: () -> Boolean) {
    withFrameNanos {}
    withFrameNanos {}
    if (contentHasFocus()) return
    try {
        requestFocus()
    } catch (_: IllegalStateException) {
        // The layer closed again before it had anything to focus.
    }
}

/**
 * Focuses the item this requester is attached to as soon as it is composed, for dialogs, menus, pickers and
 * panels whose first control must take initial focus.
 */
@Composable
fun FocusRequester.RequestInitialFocusEffect(enabled: Boolean = true) {
    LaunchedEffect(this, enabled) {
        if (enabled) requestFocusAfterFrame()
    }
}

/**
 * Makes D-pad focus enter a group at the child it left. On the first visit [enter] picks the child; if it
 * focuses nothing, Compose chooses by position. Unlike `focusRestorer`
 * it only redirects directional moves: code that requests focus on a specific child (a screen restoring its card) gets
 * exactly that child.
 *
 * Apply it to a lazy list, which is a focus group itself. Another group around it would remember the list instead of
 * the item inside it.
 */
internal fun Modifier.directionalFocusEntry(
    group: FocusRequester,
    enter: () -> Unit,
): Modifier =
    focusRequester(group)
        .focusProperties {
            onExit = { group.saveFocusedChild() }
            onEnter = {
                if (requestedFocusDirection != FocusDirection.Enter && !group.restoreFocusedChild()) enter()
            }
        }

/**
 * When something inside takes focus, scrolls to this whole element instead of only the focused part. Used around a card,
 * whose growth with focus would otherwise shift the position, and around a rail with its title and captions.
 *
 * With [atStart] the surrounding list always places the element at its start, so every rail comes to rest at the same
 * height; see [EdgeMarginBringIntoViewSpec].
 */
internal fun Modifier.scrollsAsWhole(atStart: Boolean = false): Modifier = this then ScrollsAsWholeElement(atStart)

private data class ScrollsAsWholeElement(
    private val atStart: Boolean,
) : ModifierNodeElement<ScrollsAsWholeNode>() {
    override fun create() = ScrollsAsWholeNode(atStart)

    override fun update(node: ScrollsAsWholeNode) {
        node.atStart = atStart
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "scrollsAsWhole"
        properties["atStart"] = atStart
    }
}

private class ScrollsAsWholeNode(
    var atStart: Boolean,
) : Modifier.Node(),
    BringIntoViewModifierNode {
    override suspend fun bringIntoView(
        childCoordinates: LayoutCoordinates,
        boundsProvider: () -> Rect?,
    ) {
        bringIntoView {
            if (!isAttached) return@bringIntoView null
            val coordinates = requireLayoutCoordinates()
            val size = coordinates.size.toSize()
            // Taller than any list on the screen, which is what makes the list align the start.
            val height = if (atStart) size.height + coordinates.findRootCoordinates().size.height else size.height
            Rect(0f, 0f, size.width, height)
        }
    }
}

/**
 * Scrolls just far enough to show the focused item plus [marginPx] of what comes next, in either direction. Without
 * the margin a list stops as soon as the item touches its edge, which cuts off the focus ring and hides that there is
 * more to see. An item taller than the list is shown from its start.
 */
internal class EdgeMarginBringIntoViewSpec(
    private val marginPx: Float,
) : BringIntoViewSpec {
    override fun calculateScrollDistance(
        offset: Float,
        size: Float,
        containerSize: Float,
    ): Float {
        if (size > containerSize) return offset - marginPx
        val margin = marginPx.coerceAtMost((containerSize - size) / 2).coerceAtLeast(0f)
        val leading = offset - margin
        val trailing = offset + size + margin - containerSize
        return when {
            leading < 0f -> maxOf(leading, trailing)
            trailing > 0f -> minOf(leading, trailing)
            else -> 0f
        }
    }
}

/**
 * Keeps the focused card in the second place of a rail: one card stays visible to go back to, and the rest of the row
 * shows what comes next. The list itself stops at its ends, so focus moves freely on the first and the last cards.
 *
 * [secondStartPx] is where the second card starts. When it does not fit there, it moves back until [marginPx] is left
 * after it.
 */
internal class SecondPlaceBringIntoViewSpec(
    private val secondStartPx: Float,
    private val cardWidthPx: Float,
    private val marginPx: Float,
) : BringIntoViewSpec {
    override fun calculateScrollDistance(
        offset: Float,
        size: Float,
        containerSize: Float,
    ): Float {
        val start = secondStartPx.coerceAtMost(containerSize - cardWidthPx - marginPx).coerceAtLeast(0f)
        return offset - start
    }
}

/** Keeps focused items [margin] away from the edges of the scrolling lists in [content]. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ProvideFocusScrollMargin(
    margin: Dp = DodoDimens.focus.scrollMargin,
    content: @Composable () -> Unit,
) {
    val marginPx = with(LocalDensity.current) { margin.toPx() }
    val spec = remember(marginPx) { EdgeMarginBringIntoViewSpec(marginPx) }
    CompositionLocalProvider(LocalBringIntoViewSpec provides spec, content = content)
}
