package app.dodora.dodostream.core.designsystem.component

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntSize
import app.dodora.dodostream.core.designsystem.theme.DodoMotion
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import coil3.SingletonImageLoader
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * A page that opens with a large hero and continues with rows.
 *
 * With a remote (or a keyboard) on a wide window, moving down shrinks the picture into the upper corner. This stage
 * stays pinned, rows rise and move below it, and after a moment on one card it shows that title; cards report their
 * focus to [state]. With touch the page scrolls freely and nothing is pinned. The window and the way of input decide,
 * not the kind of device.
 *
 * [restingTitle] replaces what the card of [DodoStageState.restingOn] said, once more is known about it.
 *
 * While [turnsByItself], the hero goes on to its next title after a while without any use, as long as it is in sight.
 *
 * It fills the content area of a [DodoNavigationScaffold]; the picture also reaches under the rail and the status bar.
 */
@Composable
fun DodoStagePage(
    heroes: List<DodoHeroItem>,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    state: DodoStageState = rememberDodoStageState(),
    restingTitle: DodoStageTitle? = null,
    turnsByItself: Boolean = true,
    rows: DodoStageRowScope.() -> Unit,
) {
    val rowList = remember(rows) { StageRows().apply(rows).list }
    val index = state.heroIndex.coerceIn(0, (heroes.size - 1).coerceAtLeast(0))
    val step = { by: Int ->
        // Endless: the first title follows the last one.
        (heroes.size > 1).also { if (it) state.heroIndex = (index + by).mod(heroes.size) }
    }
    val pinned = LocalInputModeManager.current.inputMode == InputMode.Keyboard && DodoTheme.windowSizeClass.usesNavRail
    // Changing from touch to a remote replaces the page, and with it the control that had focus.
    var touched by remember { mutableStateOf(false) }
    LaunchedEffect(pinned) { if (!pinned) touched = true }
    val turner =
        HeroClock(state, index) {
            val _ = step(1)
        }.takeIf { turnsByItself && heroes.size > 1 }
    BoxWithConstraints(modifier.fillMaxSize().reportsUseTo(state)) {
        if (pinned) {
            PinnedStagePage(
                heroes = heroes,
                index = index,
                state = state,
                restingTitle = restingTitle,
                rows = rowList,
                height = maxHeight,
                contentPadding = contentPadding,
                onStep = step,
                takesFocus = touched,
            )
            turner?.RunEffect(isInSight = { !state.inRows })
        } else {
            TouchStagePage(
                heroes = heroes,
                index = index,
                state = state,
                rows = rowList,
                height = maxHeight,
                contentPadding = contentPadding,
                onStep = step,
                clock = turner,
            )
        }
    }
}

/** Turns the hero after [DodoMotion.HERO_MILLIS] without any use. */
internal class HeroClock(
    private val state: DodoStageState,
    private val index: Int,
    private val onTurn: () -> Unit,
) {
    @Composable
    fun RunEffect(isInSight: () -> Boolean) {
        val turn by rememberUpdatedState(onTurn)
        val inSight by rememberUpdatedState(isInSight)
        // An open menu has the focus of the window, and it belongs to the title that shows.
        val window = LocalWindowInfo.current
        LaunchedEffect(state, window, index) {
            snapshotFlow { state.uses.takeIf { window.isWindowFocused && inSight() } }.collectLatest { uses ->
                if (uses == null) return@collectLatest
                delay(DodoMotion.HERO_MILLIS)
                turn()
            }
        }
    }
}

private fun Modifier.reportsUseTo(state: DodoStageState): Modifier =
    onPreviewKeyEvent {
        state.uses++
        false
    }.pointerInput(state) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (event.type != PointerEventType.Move || event.changes.any { it.pressed }) state.uses++
            }
        }
    }

internal class StageRow(
    val key: String,
    val content: @Composable () -> Unit,
)

internal class StageRows : DodoStageRowScope {
    val list = mutableListOf<StageRow>()

    override fun row(
        key: String,
        content: @Composable () -> Unit,
    ) {
        list += StageRow(key, content)
    }
}

/** Fetches the pictures and logos beside the current title, so turning finds them ready. Only the decoded size is kept. */
@Composable
internal fun PreloadNeighbours(
    heroes: List<DodoHeroItem>,
    index: Int,
    maxPixels: IntSize,
    logo: DpSize,
) {
    val context = LocalPlatformContext.current
    val logoPixels = logo.toPixels()
    val titles = listOf(index + 1, index - 1).mapNotNull { heroes.getOrNull(it.mod(heroes.size.coerceAtLeast(1)))?.title }
    val urls = titles.map { it.logoUrl to it.backdropUrl }
    LaunchedEffect(context, urls, maxPixels, logoPixels) {
        val loader = SingletonImageLoader.get(context)
        // The next title comes first. Its logo is small and does not wait for the picture.
        urls.forEach { (logoUrl, backdropUrl) ->
            coroutineScope {
                logoUrl?.let { launch { loader.execute(logoRequest(context, it, logoPixels)) } }
                backdropUrl?.let { launch { loader.execute(artworkRequest(ImageRequest.Builder(context), it, maxPixels).build()) } }
            }
        }
    }
}

/** Enough for a TV: a weak one draws and fades two of these without stutter. */
internal val PinnedPicture = IntSize(1280, 720)
internal val TouchPicture = IntSize(1920, 1080)
