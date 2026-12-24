package app.dodora.dodostream.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoTheme

/**
 * The adaptive navigation shell. The window size class picks the chrome: a floating [DodoNavRail] beside the
 * content on wide windows (TV, tablet landscape) and a floating [DodoTabBar] over the content on compact ones.
 * The content and the account slot are movable, so rotating or resizing between the two layouts keeps their
 * state (scroll position, focus memory).
 *
 * [content] fills the window up to its edges (beside the rail on wide windows) and receives the padding that keeps its
 * resting content clear of the chrome, the system bars and the page margins: lists scroll under the edges instead of
 * being cut off at an invisible line. On tab bar layouts the status bar gets a translucent backing, so scrolled content
 * never collides with the clock. [avatar] is the account slot: the rail's bottom slot, or a floating
 * top-end slot over the content on tab bar layouts. [onNavigationFocusChange] reports whether focus is inside the
 * rail or tab bar, [onNavigationUse] each key the user presses there: Android focuses it by itself when a window opens.
 */
@Composable
fun DodoNavigationScaffold(
    items: List<DodoNavItem>,
    selectedKey: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    selectedItemFocusRequester: FocusRequester? = null,
    onNavigationFocusChange: (Boolean) -> Unit = {},
    onNavigationUse: () -> Unit = {},
    avatar: (@Composable () -> Unit)? = null,
    content: @Composable (contentPadding: PaddingValues) -> Unit,
) {
    val currentContent by rememberUpdatedState(content)
    val currentAvatar by rememberUpdatedState(avatar)
    val movableContent = remember { movableContentOf<PaddingValues> { padding -> currentContent(padding) } }
    val movableAvatar = remember { movableContentOf { currentAvatar?.invoke() } }
    val hasAvatar = avatar != null
    val focusReporter =
        Modifier.onFocusChanged { state -> onNavigationFocusChange(state.hasFocus) }.onPreviewKeyEvent {
            onNavigationUse()
            false
        }
    val gutter = DodoTheme.windowSizeClass.pageGutter
    // Without the IME: only the content gives way to the keyboard, the rail or tab bar keeps its place.
    val insets = WindowInsets.systemBars.union(WindowInsets.displayCutout).asPaddingValues()
    val layoutDirection = LocalLayoutDirection.current
    val usesRail = DodoTheme.windowSizeClass.usesNavRail
    val contentStart =
        if (usesRail) insets.calculateStartPadding(layoutDirection) + DodoDimens.chrome.railWidth + DodoDimens.spacing.m * 2 else 0.dp
    val edges = remember(contentStart) { ContentEdges(contentStart) }
    if (usesRail) {
        val margin = DodoDimens.spacing.m
        val top = insets.calculateTopPadding() + margin
        val bottom = insets.calculateBottomPadding() + margin
        Row(modifier.fillMaxSize().padding(start = insets.calculateStartPadding(layoutDirection) + margin)) {
            DodoNavRail(
                items = items,
                selectedKey = selectedKey,
                onSelect = onSelect,
                // Above the content, whose artwork may reach under the rail.
                modifier = focusReporter.zIndex(1f).fillMaxHeight().padding(top = top, bottom = bottom),
                selectedItemFocusRequester = selectedItemFocusRequester,
                avatar = if (hasAvatar) movableAvatar else null,
            )
            Spacer(Modifier.width(margin))
            Box(Modifier.weight(1f).fillMaxHeight().imePadding().endsAtTheBottom()) {
                CompositionLocalProvider(LocalContentEdges provides edges) {
                    movableContent(
                        PaddingValues(
                            start = gutter,
                            top = top,
                            end = insets.calculateEndPadding(layoutDirection) + margin + gutter,
                            bottom = bottom,
                        ),
                    )
                }
            }
        }
    } else {
        val systemTop = insets.calculateTopPadding()
        val systemBottom = insets.calculateBottomPadding()
        val systemStart = insets.calculateStartPadding(layoutDirection)
        val systemEnd = insets.calculateEndPadding(layoutDirection)
        val margin = DodoDimens.spacing.m
        val bottomReserve = tabBarReserve()
        Box(modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize().imePadding()) {
                CompositionLocalProvider(LocalContentEdges provides edges) {
                    movableContent(
                        PaddingValues(
                            start = systemStart + gutter,
                            top = systemTop,
                            end = systemEnd + gutter,
                            bottom = bottomReserve,
                        ),
                    )
                }
            }
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(systemTop)
                    .graphicsLayer { alpha = edges.statusBarBacking() }
                    .background(DodoTheme.colors.background.copy(alpha = ON_ARTWORK_ALPHA)),
            )
            if (hasAvatar) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .graphicsLayer { translationY = -edges.scrolled() }
                        .padding(top = systemTop + DodoDimens.spacing.s, end = systemEnd + gutter),
                ) {
                    movableAvatar()
                }
            }
            DodoTabBar(
                items = items,
                selectedKey = selectedKey,
                onSelect = onSelect,
                modifier =
                    focusReporter
                        .align(Alignment.BottomCenter)
                        .padding(start = systemStart + margin, end = systemEnd + margin, bottom = systemBottom + margin),
                selectedItemFocusRequester = selectedItemFocusRequester,
            )
        }
    }
}

/** Lets a page with artwork reach the edges of the window: under the rail and behind the status bar. */
@Stable
internal class ContentEdges(
    /** How far the window goes on before the start of the content. */
    val start: Dp = 0.dp,
) {
    /** Strength of the backing behind the status bar, read while drawing. A page over artwork lowers it. */
    var statusBarBacking: () -> Float by mutableStateOf({ 1f })

    /** How many pixels a page has scrolled, read while drawing. The account in its corner scrolls along. */
    var scrolled: () -> Float by mutableStateOf({ 0f })
}

internal val LocalContentEdges = staticCompositionLocalOf { ContentEdges() }

/** The space the floating tab bar and the system bar below it take from the bottom of the window. */
@Composable
fun tabBarReserve(): Dp {
    val systemBottom = WindowInsets.systemBars.union(WindowInsets.displayCutout).asPaddingValues().calculateBottomPadding()
    return DodoDimens.chrome.tabBarHeight + DodoDimens.spacing.m * 2 + systemBottom
}
