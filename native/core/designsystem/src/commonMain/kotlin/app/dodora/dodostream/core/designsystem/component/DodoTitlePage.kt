package app.dodora.dodostream.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.dodora.dodostream.core.designsystem.focus.ProvideFocusScrollMargin
import app.dodora.dodostream.core.designsystem.focus.scrollsAsWhole
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.common_back
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoHeightSizeClass
import app.dodora.dodostream.core.designsystem.theme.DodoStageScrim
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import app.dodora.dodostream.core.designsystem.theme.DodoWidthSizeClass
import com.composables.icons.lucide.ArrowLeft
import com.composables.icons.lucide.Lucide
import org.jetbrains.compose.resources.stringResource

/**
 * The page of one title: its picture, name, facts and description with the actions, and [rows] below. The picture leaves
 * with the header when the page scrolls. On a wide window the text stands beside the subject of the picture and the first
 * row shows below it; on a narrow one everything is centred under the picture.
 *
 * [mainAction] gets the modifier that gives it its width. [moreActions] follow beside it, or below it on a narrow window.
 * With touch there is a button for [onBack]; a remote has a key for it.
 */
@Composable
fun DodoTitlePage(
    title: DodoStageTitle,
    onBack: () -> Unit,
    mainAction: @Composable (Modifier) -> Unit,
    moreActions: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    badge: String? = null,
    rows: DodoStageRowScope.() -> Unit,
) {
    val rowList = remember(rows) { StageRows().apply(rows).list }
    val window = DodoTheme.windowSizeClass
    val wide = window.width == DodoWidthSizeClass.Expanded
    val insets = WindowInsets.systemBars.union(WindowInsets.displayCutout).asPaddingValues()
    val top = insets.calculateTopPadding()
    val gutter = titlePageGutter()
    val list = rememberLazyListState()
    BoxWithConstraints(modifier.fillMaxSize()) {
        val pictureHeight = if (wide) maxHeight else maxHeight * NARROW_PICTURE_SHARE
        val headerHeight = if (wide) maxHeight - DodoDimens.title.peek else pictureHeight
        TitlePicture(title, wide, pictureHeight, list)
        ProvideFocusScrollMargin(margin = DodoDimens.spacing.l) {
            LazyColumn(
                state = list,
                modifier = Modifier.fillMaxSize().testTag("title-scroll"),
                contentPadding = PaddingValues(bottom = insets.calculateBottomPadding() + DodoDimens.spacing.xl),
                verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.m),
            ) {
                item(key = "header", contentType = "header") {
                    Box(Modifier.fillMaxWidth().scrollsAsWhole(atStart = true)) {
                        if (wide) {
                            WideHeader(
                                title,
                                badge,
                                mainAction,
                                moreActions,
                                Modifier.heightIn(min = headerHeight).padding(top = top, start = gutter, end = gutter),
                            )
                        } else {
                            NarrowHeader(
                                title,
                                badge,
                                mainAction,
                                moreActions,
                                Modifier.padding(
                                    top =
                                        headerHeight - DodoDimens.title.narrowTextRise,
                                    start = gutter,
                                    end = gutter,
                                ),
                            )
                        }
                    }
                }
                items(rowList, key = { it.key }) { row -> row.content() }
            }
        }
        if (LocalInputModeManager.current.inputMode == InputMode.Touch) {
            val pixels = with(LocalDensity.current) { pictureHeight.toPx() }
            TouchBar(title.name, onBack, Modifier.padding(start = gutter, end = gutter, top = top)) {
                ((list.scrolledPast(pixels) / pixels - BAR_START) / (1f - BAR_START)).coerceIn(0f, 1f)
            }
        }
    }
}

/** The way back for fingers. Once the picture has left, it becomes a bar with the [name], so nothing runs into it. */
@Composable
private fun TouchBar(
    name: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    presence: () -> Float,
) {
    val background = DodoTheme.colors.background
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .drawBehind { drawRect(background, alpha = presence()) }
                .then(modifier)
                .heightIn(min = DodoDimens.components.topBarHeight),
        horizontalArrangement = Arrangement.spacedBy(DodoDimens.components.controlGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DodoIconButton(
            icon = Lucide.ArrowLeft,
            contentDescription = stringResource(Res.string.common_back),
            onClick = onBack,
            variant = DodoIconButtonVariant.Tonal,
            modifier = Modifier.testTag("title-back"),
        )
        DodoText(
            text = name,
            style = DodoTheme.typography.title,
            maxLines = 1,
            // The header says the name already.
            modifier = Modifier.graphicsLayer { alpha = presence() }.clearAndSetSemantics {},
        )
    }
}

/** The margin of a [DodoTitlePage], for its rows. */
@Composable
@ReadOnlyComposable
fun titlePageGutter(): Dp =
    DodoTheme.windowSizeClass.let { if (it.width == DodoWidthSizeClass.Expanded) DodoDimens.title.gutterWide else it.pageGutter }

@Composable
private fun TitlePicture(
    title: DodoStageTitle,
    wide: Boolean,
    height: Dp,
    list: LazyListState,
) {
    val stage = DodoDimens.stage
    val colors = DodoTheme.colors
    val pixels = with(LocalDensity.current) { height.toPx() }
    StagePictures(
        target = title,
        maxPixels = if (LocalInputModeManager.current.inputMode == InputMode.Touch) TouchPicture else PinnedPicture,
        posterSize = if (wide) stage.poster else stage.posterNarrow,
        posterModifier =
            Modifier
                .fillMaxWidth()
                .padding(top = stage.posterTop, end = if (wide) stage.posterTop else 0.dp),
        posterAlignment = if (wide) Alignment.TopEnd else Alignment.TopCenter,
        scrims = { flat ->
            if (wide) {
                listOf(DodoStageScrim.across(colors, progress = 0f, flat = flat), DodoStageScrim.down(colors, progress = 0f))
            } else {
                listOf(DodoStageScrim.narrowDown(colors))
            }
        },
        move = {},
        movePoster = {},
        modifier =
            Modifier.fillMaxWidth().height(height).graphicsLayer {
                val offset = list.scrolledPast(pixels)
                alpha = if (offset < size.height) 1f else 0f
                translationY = -offset.coerceAtMost(size.height)
            },
    )
}

@Composable
private fun WideHeader(
    title: DodoStageTitle,
    badge: String?,
    mainAction: @Composable (Modifier) -> Unit,
    moreActions: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val low = DodoTheme.windowSizeClass.height == DodoHeightSizeClass.Compact
    Column(
        modifier = modifier.padding(bottom = DodoDimens.title.textBottom),
        verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.l, Alignment.Bottom),
    ) {
        val metrics = if (low) LowHeroText else PinnedHeroText
        Column(verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.s)) {
            HeroText(remember(title) { title.copy(description = null) }, badge, metrics)
            title.description?.let {
                DodoCutText(title.name, it, lines = if (low) 2 else 3, Modifier.widthIn(max = metrics.textWidth))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(DodoDimens.components.controlGap)) {
            mainAction(Modifier)
            moreActions()
        }
    }
}

@Composable
private fun NarrowHeader(
    title: DodoStageTitle,
    badge: String?,
    mainAction: @Composable (Modifier) -> Unit,
    moreActions: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.m),
    ) {
        if (badge != null) DodoBadge(text = badge)
        NarrowHeroText(title)
        mainAction(Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(DodoDimens.components.controlGap)) { moreActions() }
        title.description?.let { DodoText(text = it, modifier = Modifier.fillMaxWidth()) }
    }
}

/** By this share of the picture the bar begins to show. */
private const val BAR_START = 0.5f
private const val NARROW_PICTURE_SHARE = 0.5f
