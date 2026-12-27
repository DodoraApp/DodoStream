package app.dodora.dodostream.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SheetState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.dodora.dodostream.core.designsystem.focus.LayerFocus
import app.dodora.dodostream.core.designsystem.focus.LocalLayerFocus
import app.dodora.dodostream.core.designsystem.focus.requestFocusUnless
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoMotion
import app.dodora.dodostream.core.designsystem.theme.DodoTheme

/** Lets the owner of a [DodoPanel] play its closing animation before removing it. */
@OptIn(ExperimentalMaterial3Api::class)
@Stable
class DodoPanelState {
    internal var sheetState: SheetState? = null

    /** 0 is off screen, 1 is open. Only the side panel uses it; a sheet animates itself. */
    internal val sideProgress = Animatable(0f)

    suspend fun hide() {
        val sheet = sheetState
        if (sheet != null) sheet.hide() else sideProgress.animateTo(0f, DodoMotion.short())
    }
}

/**
 * A layer over the page it was opened from, for a choice that belongs to that page: a floating side panel on wide
 * windows, a bottom sheet on the others; it stays what it opened as. The first control in [content] takes initial focus unless the content focuses
 * one itself; Back and a tap outside call [onDismissRequest].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DodoPanel(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    state: DodoPanelState = remember { DodoPanelState() },
    content: @Composable ColumnScope.() -> Unit,
) {
    // Chosen when the panel opens and kept: the other form is another window, which composes [content] a second time
    // beside the first one and crashes. The player turns a phone while the panel it was started from still closes.
    val isWide = DodoTheme.windowSizeClass.usesSidePanel
    val isSidePanel = remember { isWide }
    if (isSidePanel) {
        SidePanel(onDismissRequest, state, modifier, content)
    } else {
        val sheetState = rememberDodoSheetState()
        DisposableEffect(state, sheetState) {
            state.sheetState = sheetState
            onDispose { state.sheetState = null }
        }
        DodoBottomSheet(
            onDismissRequest = onDismissRequest,
            sheetState = sheetState,
            modifier = modifier.testTag("dodo-panel-sheet"),
            content = content,
        )
    }
}

@Composable
private fun SidePanel(
    onDismissRequest: () -> Unit,
    state: DodoPanelState,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val currentOnDismiss by rememberUpdatedState(onDismissRequest)
    val contentFocus = remember { FocusRequester() }
    var contentHasFocus by remember { mutableStateOf(false) }
    val layer = remember { LayerFocus() }
    Dialog(onDismissRequest = onDismissRequest, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        LaunchedEffect(state) { state.sideProgress.animateTo(1f, DodoMotion.medium()) }
        LaunchedEffect(Unit) {
            contentFocus.requestFocusUnless { contentHasFocus || layer.isLookedAfter }
        }
        Box(
            // The content fills the dialog window, so the window itself never sees a tap outside the panel.
            modifier = modifier.windowTestTags().fillMaxSize().pointerInput(Unit) { detectTapGestures { currentOnDismiss() } },
            contentAlignment = Alignment.CenterEnd,
        ) {
            Surface(
                modifier =
                    Modifier
                        .testTag("dodo-panel-side")
                        .safeDrawingPadding()
                        .padding(DodoDimens.spacing.m)
                        .fillMaxHeight()
                        .width(DodoDimens.components.sidePanelWidth)
                        .graphicsLayer {
                            alpha = state.sideProgress.value
                            translationX = (1f - state.sideProgress.value) * DodoDimens.spacing.xxl.toPx()
                        }.pointerInput(Unit) { detectTapGestures {} },
                shape = RoundedCornerShape(DodoDimens.borderRadii.xl),
                color = DodoTheme.colors.surfaceContainerHigh,
            ) {
                Column(
                    modifier =
                        Modifier
                            .onFocusChanged { contentHasFocus = it.hasFocus }
                            .focusRequester(contentFocus)
                            .focusGroup()
                            // A sheet has its handle here.
                            .padding(top = DodoDimens.spacing.l),
                ) {
                    CompositionLocalProvider(LocalLayerFocus provides layer) { content() }
                }
            }
        }
    }
}
