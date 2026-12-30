package app.dodora.dodostream.core.designsystem.component

import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.min
import app.dodora.dodostream.core.designsystem.focus.scrollsAsWhole
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoStageScrim
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import app.dodora.dodostream.core.designsystem.theme.DodoWidthSizeClass

/**
 * A page of cards that belongs to one [title]. [content] puts the head at the start of its own scrolling list, whose
 * state is [scroll] (of a lazy list or grid) and which keeps `spacing.s` above it; the modifier of the head is for its
 * way back.
 *
 * Without a background the head is a top bar with the name and the description. With one, the picture lies behind the
 * start of the page and leaves with it, and the head is the name or logo and the description over it. [tag] begins the
 * test tags.
 */
@Composable
fun DodoPicturePage(
    title: DodoStageTitle,
    scroll: ScrollableState,
    onBack: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
    content: @Composable (head: @Composable (Modifier) -> Unit) -> Unit,
) {
    val window = DodoTheme.windowSizeClass
    val wide = window.width == DodoWidthSizeClass.Expanded
    val pictured = title.backdropUrl != null
    val touch = LocalInputModeManager.current.inputMode == InputMode.Touch
    val topInset = WindowInsets.safeDrawing.asPaddingValues().calculateTopPadding()
    val stage = DodoDimens.stage
    BoxWithConstraints(modifier.fillMaxSize()) {
        val pictureHeight = if (wide) stage.pictureHeight else min(maxWidth * 9 / 16, maxHeight * NARROW_PICTURE_SHARE)
        val pixels = with(LocalDensity.current) { pictureHeight.toPx() }
        val headSize = remember(scroll) { IntArray(1) }
        val scrolled = { scroll.scrolledPastHead(headSize) }
        if (pictured) {
            Picture(
                title = title,
                wide = wide,
                tag = tag,
                modifier =
                    Modifier
                        .align(Alignment.TopEnd)
                        .then(if (wide) Modifier.size(pictureHeight * 16 / 9, pictureHeight) else Modifier.fillMaxWidth())
                        .height(pictureHeight)
                        .graphicsLayer {
                            val offset = scrolled()
                            alpha = if (offset < size.height) 1f else 0f
                            translationY = -offset.coerceAtMost(size.height)
                        },
            )
        }
        Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            content { backModifier ->
                if (pictured) {
                    // The list keeps some room above.
                    val below = if (touch) DodoDimens.components.topBarHeight else DodoDimens.spacing.s
                    val start = if (wide) stage.textTop else pictureHeight - DodoDimens.title.narrowTextRise - topInset
                    PicturedHead(title, wide, tag, (maxOf(start, below) - DodoDimens.spacing.s))
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.xs)) {
                        DodoTopBar(title = title.name, onBack = onBack, modifier = backModifier)
                        Description(title, lines = 2, tag = tag)
                    }
                }
            }
        }
        if (pictured && touch) {
            val gutter = window.pageGutter
            TouchBar(title.name, onBack, Modifier.padding(start = gutter, end = gutter, top = topInset)) {
                ((scrolled() / pixels - BAR_START) / (1f - BAR_START)).coerceIn(0f, 1f)
            }
        }
    }
}

/** How far the page has scrolled, in pixels. [head] keeps the size of the first item for when it is gone. */
private fun ScrollableState.scrolledPastHead(head: IntArray): Float =
    when (this) {
        is LazyListState -> {
            val info = layoutInfo
            info.visibleItemsInfo.firstOrNull { it.index == 0 }?.let { head[0] = it.size + info.mainAxisItemSpacing }
            scrolledPast(head[0].toFloat())
        }

        is LazyGridState -> {
            val info = layoutInfo
            info.visibleItemsInfo.firstOrNull { it.index == 0 }?.let { head[0] = it.size.height + info.mainAxisItemSpacing }
            scrolledPast(head[0].toFloat())
        }

        else -> {
            0f
        }
    }

/** The picture as the pinned stage shows it on a wide window, and as a touch page shows it on a narrow one. */
@Composable
private fun Picture(
    title: DodoStageTitle,
    wide: Boolean,
    tag: String,
    modifier: Modifier = Modifier,
) {
    val stage = DodoDimens.stage
    val colors = DodoTheme.colors
    StagePictures(
        target = title,
        maxPixels = if (LocalInputModeManager.current.inputMode == InputMode.Touch) TouchPicture else PinnedPicture,
        posterSize = stage.poster * PINNED_POSTER_SCALE,
        posterModifier = Modifier.fillMaxWidth().padding(top = stage.textTop, end = if (wide) stage.posterTop else stage.textTop),
        posterAlignment = if (wide) Alignment.TopEnd else Alignment.TopCenter,
        scrims = { flat ->
            if (wide) {
                listOf(DodoStageScrim.across(colors, progress = 1f, flat = flat), DodoStageScrim.down(colors, progress = 1f))
            } else {
                listOf(DodoStageScrim.narrowDown(colors))
            }
        },
        move = {},
        movePoster = {},
        modifier = modifier.testTag("$tag-background"),
    )
}

@Composable
private fun PicturedHead(
    title: DodoStageTitle,
    wide: Boolean,
    tag: String,
    top: Dp,
) {
    val stage = DodoDimens.stage
    val logo = if (wide) stage.logo else stage.touchLogoNarrow
    val name = rememberStageName(title, logo)
    Column(
        modifier = Modifier.fillMaxWidth().scrollsAsWhole(atStart = true).padding(top = top),
        horizontalAlignment = if (wide) Alignment.Start else Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.s),
    ) {
        val nameTag =
            when {
                name.logo != null -> Modifier.testTag("$tag-logo")
                name.settled -> Modifier.testTag("$tag-title")
                else -> Modifier
            }
        Box(
            nameTag.then(if (wide) Modifier.size(stage.textWidth, logo.height) else Modifier.heightIn(min = logo.height)),
            contentAlignment = if (wide) Alignment.CenterStart else Alignment.BottomCenter,
        ) {
            StageNameContent(
                title = title,
                name = name,
                maxSize = logo,
                textWidth = if (wide) stage.textWidth else stage.heroTitleWidth,
                sizes = if (wide) PinnedNameSizes else NarrowNameSizes,
                centered = !wide,
            )
        }
        Description(title, lines = if (wide) 2 else 3, tag = tag, centered = !wide)
    }
}

@Composable
private fun Description(
    title: DodoStageTitle,
    lines: Int,
    tag: String,
    centered: Boolean = false,
) {
    val text = title.description ?: return
    Box(Modifier.testTag("$tag-description")) {
        DodoCutText(title.name, text, lines, Modifier.widthIn(max = DodoDimens.stage.textWidth), centered)
    }
}

/** A picture over the full width takes at most this share of the height of the window. */
private const val NARROW_PICTURE_SHARE = 0.4f
