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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.dodora.dodostream.core.designsystem.focus.ProvideFocusScrollMargin
import app.dodora.dodostream.core.designsystem.focus.rememberRowFocus
import app.dodora.dodostream.core.designsystem.focus.scrollsAsWhole
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoHeightSizeClass
import app.dodora.dodostream.core.designsystem.theme.DodoStageScrim
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import app.dodora.dodostream.core.designsystem.theme.DodoWidthSizeClass

/**
 * The page of one title: its picture, name, facts and description with the actions, and [rows] below. The picture leaves
 * with the header when the page scrolls. On a wide window the text stands beside the subject of the picture and the first
 * row shows below it; on a narrow one everything is centred under the picture.
 *
 * [mainAction] gets the modifier that gives it its width. [moreActions] follow beside it, or below it on a narrow window.
 * With touch there is a button for [onBack]; a remote has a key for it.
 *
 * As long as [title] is not complete, placeholders hold the room of what is missing.
 *
 * While the row with the key [backdropRow] is in use, a wide window has [backdropUrl] as its background: while focus is
 * in the row or, with touch, once the row has scrolled into the upper half.
 */
@Composable
fun DodoTitlePage(
    title: DodoStageTitle,
    onBack: () -> Unit,
    mainAction: @Composable (Modifier) -> Unit,
    moreActions: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    badge: String? = null,
    backdropUrl: String? = null,
    backdropRow: String? = null,
    rows: DodoStageRowScope.() -> Unit,
) {
    val rowList = remember(rows) { StageRows().apply(rows).list }
    val window = DodoTheme.windowSizeClass
    val wide = window.width == DodoWidthSizeClass.Expanded
    val insets = WindowInsets.systemBars.union(WindowInsets.displayCutout).asPaddingValues()
    val top = insets.calculateTopPadding()
    val gutter = titlePageGutter()
    val list = rememberLazyListState()
    val focus = rememberRowFocus(remember(rowList) { rowList.map { it.key } }) { list.scrollToItem(it + ROWS_BEFORE) }
    // Only what takes focus changes it, so that it stays while a menu of the row is open.
    var focusedKey by remember { mutableStateOf<String?>(null) }
    val touch = LocalInputModeManager.current.inputMode == InputMode.Touch
    val showsBackdrop by remember(backdropRow, touch) {
        derivedStateOf { if (touch) list.isRaised(backdropRow) else focusedKey == backdropRow }
    }
    BoxWithConstraints(modifier.fillMaxSize()) {
        val pictureHeight = if (wide) maxHeight else maxHeight * NARROW_PICTURE_SHARE
        val headerHeight = if (wide) maxHeight - DodoDimens.title.peek else pictureHeight
        TitlePicture(title, wide, pictureHeight, list)
        if (wide && !window.usesCompactCards) RowBackdrop(backdropUrl.takeIf { showsBackdrop })
        ProvideFocusScrollMargin(margin = DodoDimens.spacing.l) {
            LazyColumn(
                state = list,
                modifier = Modifier.fillMaxSize().testTag("title-scroll"),
                contentPadding = PaddingValues(bottom = insets.calculateBottomPadding() + DodoDimens.spacing.xl),
                verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.m),
            ) {
                item(key = "header", contentType = "header") {
                    Box(Modifier.fillMaxWidth().onFocusChanged { if (it.hasFocus) focusedKey = null }.scrollsAsWhole(atStart = true)) {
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
                                    // A very low window has less picture than the text rises.
                                    top = (headerHeight - DodoDimens.title.narrowTextRise).coerceAtLeast(0.dp),
                                    start = gutter,
                                    end = gutter,
                                ),
                            )
                        }
                    }
                }
                itemsIndexed(rowList, key = { _, row -> row.key }) { index, row ->
                    Box(focus.row(row.key, index).onFocusChanged { if (it.hasFocus) focusedKey = row.key }) { row.content() }
                }
            }
        }
        if (touch) {
            val pixels = with(LocalDensity.current) { pictureHeight.toPx() }
            TouchBar(title.name, onBack, Modifier.padding(start = gutter, end = gutter, top = top)) {
                ((list.scrolledPast(pixels) / pixels - BAR_START) / (1f - BAR_START)).coerceIn(0f, 1f)
            }
        }
    }
}

/** Whether the row with [key] begins in the upper half of the list and has not yet left it. */
private fun LazyListState.isRaised(key: String?): Boolean {
    val row = layoutInfo.visibleItemsInfo.firstOrNull { it.key == key } ?: return false
    val half = layoutInfo.viewportSize.height / 2
    return row.offset < half && row.offset + row.size > half / 2
}

/** The way back for fingers. Once the picture has left, it becomes a bar with the [name], so nothing runs into it. */
@Composable
internal fun TouchBar(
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
        DodoBackButton(onBack, Modifier.testTag("title-back"))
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
            HeroText(remember(title) { title.copy(description = null) }, badge, metrics, keepsRoom = true)
            // The line of the ratings takes the room of one.
            val lines = if (low || title.ratings != null) 2 else 3
            StageDescriptionRoom(title, lines, Modifier.widthIn(max = metrics.textWidth)) { DodoCutText(title.name, it, lines) }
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
        NarrowHeroText(title, keepsRoom = true)
        mainAction(Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(DodoDimens.components.controlGap)) { moreActions() }
        StageDescriptionRoom(title, NARROW_DESCRIPTION_LINES, Modifier.fillMaxWidth()) {
            DodoText(text = it, modifier = Modifier.fillMaxWidth())
        }
    }
}

/** The header. */
private const val ROWS_BEFORE = 1

/** By this share of the picture the bar begins to show. */
internal const val BAR_START = 0.5f
private const val NARROW_PICTURE_SHARE = 0.5f

/** The room of a description that is on its way. */
private const val NARROW_DESCRIPTION_LINES = 4
