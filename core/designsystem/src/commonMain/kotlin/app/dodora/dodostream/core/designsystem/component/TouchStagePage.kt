package app.dodora.dodostream.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.dodora.dodostream.core.designsystem.focus.rememberRowFocus
import app.dodora.dodostream.core.designsystem.focus.screenFocus
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoMotion
import app.dodora.dodostream.core.designsystem.theme.DodoStageScrim
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import app.dodora.dodostream.core.designsystem.theme.DodoWidthSizeClass
import com.composables.icons.lucide.Ellipsis
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Play

/** The hero for fingers: it is the first item of a freely scrolling page, and swiping it changes the title. */
@Composable
internal fun TouchStagePage(
    heroes: List<DodoHeroItem>,
    index: Int,
    state: DodoStageState,
    rows: List<StageRow>,
    height: Dp,
    contentPadding: PaddingValues,
    onStep: (Int) -> Boolean,
    clock: HeroClock?,
) {
    val stage = DodoDimens.stage
    val window = DodoTheme.windowSizeClass
    val wide = window.width == DodoWidthSizeClass.Expanded
    val heroHeight =
        (height - if (wide) stage.touchRowsWide else stage.touchRowsNarrow).coerceAtLeast(
            // Beside the rail there may be no status bar that keeps the text off the edge.
            contentPadding.calculateTopPadding() + stage.touchMinHeight + if (window.usesNavRail) DodoDimens.spacing.xl else 0.dp,
        )
    val withDescription = heroHeight - contentPadding.calculateTopPadding() >= stage.touchDescriptionMinHeight
    PreloadNeighbours(heroes, index, TouchPicture, if (wide && withDescription) stage.touchLogoWide else stage.touchLogoNarrow)
    val list = rememberLazyListState()
    val hero = heroes.getOrNull(index)
    val heroPixels = with(LocalDensity.current) { heroHeight.toPx() }
    val scrolled = { list.scrolledPast(heroPixels) }
    clock?.RunEffect(isInSight = { !list.isScrollInProgress && scrolled() < heroPixels / 2 })
    val edges = LocalContentEdges.current
    DisposableEffect(edges, heroPixels, hero == null) {
        if (hero != null) edges.statusBarBacking = { (scrolled() / (heroPixels * BACKING_SHARE)).coerceIn(0f, 1f) }
        edges.scrolled = { scrolled().coerceAtMost(heroPixels) }
        onDispose {
            edges.statusBarBacking = { 1f }
            edges.scrolled = { 0f }
        }
    }
    val keys = remember(rows) { rows.map { it.key } }
    val rowsBefore = if (hero == null) 0 else 1
    val focus = rememberRowFocus(keys) { list.scrollToItem(it + rowsBefore) }
    // Without a hero the list keeps clear of the status bar by itself.
    val statusBar = with(LocalDensity.current) { if (hero == null) 0 else contentPadding.calculateTopPadding().roundToPx() }
    LaunchedEffect(keys) {
        val moved = keys.indexOf(state.takeMoved() ?: return@LaunchedEffect)
        if (moved >= 0) list.reveal(moved + rowsBefore, statusBar)
    }
    val pictureHeight = heroHeight + if (wide) stage.touchOverlapWide else -stage.touchOverlapNarrow
    Box(Modifier.fillMaxSize()) {
        if (hero != null) TouchPictures(hero.title, wide, pictureHeight, contentPadding, scrolled)
        LazyColumn(
            state = list,
            modifier = Modifier.fillMaxSize().testTag("stage-scroll"),
            contentPadding =
                PaddingValues(
                    top = if (hero == null) contentPadding.calculateTopPadding() else 0.dp,
                    bottom = contentPadding.calculateBottomPadding(),
                ),
        ) {
            if (hero != null) {
                item(key = HERO_FOCUS, contentType = HERO_FOCUS) {
                    TouchHero(
                        heroes = heroes,
                        hero = hero,
                        index = index,
                        wide = wide,
                        withDescription = withDescription,
                        contentPadding = contentPadding,
                        onStep = onStep,
                        modifier = Modifier.fillMaxWidth().height(heroHeight),
                    )
                }
            }
            itemsIndexed(rows, key = { _, row -> row.key }) { index, row ->
                Box(focus.row(row.key, index).padding(bottom = DodoDimens.spacing.m)) { row.content() }
            }
        }
    }
}

/** How far the page has scrolled, in pixels; beyond the hero it is only known to be out of sight. */
internal fun LazyListState.scrolledPast(heroSize: Float): Float =
    if (firstVisibleItemIndex == 0) {
        firstVisibleItemScrollOffset.toFloat()
    } else {
        val second = layoutInfo.visibleItemsInfo.firstOrNull { it.index == 1 }
        if (second == null) Float.POSITIVE_INFINITY else heroSize - second.offset
    }

/** The same for a grid. */
internal fun LazyGridState.scrolledPast(heroSize: Float): Float =
    if (firstVisibleItemIndex == 0) {
        firstVisibleItemScrollOffset.toFloat()
    } else {
        val second = layoutInfo.visibleItemsInfo.firstOrNull { it.index == 1 }
        if (second == null) Float.POSITIVE_INFINITY else heroSize - second.offset.y
    }

/** Scrolls to the item at [index] unless it is whole between [top] and the navigation at the bottom. */
private suspend fun LazyListState.reveal(
    index: Int,
    top: Int,
) {
    withFrameNanos {}
    val item = layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }
    val isWhole =
        item != null && item.offset >= top && item.offset + item.size <= layoutInfo.viewportEndOffset - layoutInfo.afterContentPadding
    if (!isWhole) animateScrollToItem(index, -top)
}

@Composable
private fun BoxScope.TouchPictures(
    title: DodoStageTitle,
    wide: Boolean,
    pictureHeight: Dp,
    contentPadding: PaddingValues,
    scrolled: () -> Float,
) {
    val stage = DodoDimens.stage
    val colors = DodoTheme.colors
    val poster = if (wide) stage.poster else stage.posterNarrow
    StagePictures(
        target = title,
        maxPixels = TouchPicture,
        posterSize = poster,
        posterModifier =
            Modifier
                .align(if (wide) Alignment.TopEnd else Alignment.TopCenter)
                .padding(
                    top = contentPadding.calculateTopPadding() + stage.posterTop,
                    end = if (wide) contentPadding.calculateEndPadding(LocalLayoutDirection.current) + DodoDimens.spacing.l else 0.dp,
                ),
        scrims = { flat ->
            if (wide) {
                listOf(DodoStageScrim.across(colors, progress = 0f, flat = flat), DodoStageScrim.touchDown(colors))
            } else {
                listOf(DodoStageScrim.narrowDown(colors))
            }
        },
        move = {},
        movePoster = {},
        modifier =
            Modifier
                .fillMaxWidth()
                .height(pictureHeight)
                .graphicsLayer {
                    val offset = scrolled()
                    alpha = if (offset < size.height) 1f else 0f
                    translationY = -offset.coerceAtMost(size.height)
                }.reachUnderRail(LocalContentEdges.current.start),
    )
}

@Composable
private fun TouchHero(
    heroes: List<DodoHeroItem>,
    hero: DodoHeroItem,
    index: Int,
    wide: Boolean,
    withDescription: Boolean,
    contentPadding: PaddingValues,
    onStep: (Int) -> Boolean,
    modifier: Modifier = Modifier,
) {
    val stage = DodoDimens.stage
    val fade = rememberStageFade(hero, id = { it.title.id }, awaitReady = true)
    val swipe = remember { HeroSwipe() }
    val travel = with(LocalDensity.current) { DodoMotion.slideDistance.toPx() }
    val direction = LocalLayoutDirection.current
    val start = contentPadding.calculateStartPadding(direction)
    val end = contentPadding.calculateEndPadding(direction)
    val moving = { item: DodoHeroItem ->
        Modifier.graphicsLayer {
            fadeTo(fade.alpha(item))
            translationX = swipe.offset(fade.isIncoming(item), fade.progress, travel)
        }
    }
    Box(modifier.testTag("stage-touch-hero").heroSwipe(swipe, onStep)) {
        if (wide) {
            val metrics = remember(withDescription) { touchHeroText(withDescription) }
            Column(
                modifier = Modifier.align(Alignment.BottomStart).padding(start = start, bottom = stage.touchActionBottomWide),
                verticalArrangement = Arrangement.spacedBy(TEXT_TO_ACTION),
            ) {
                // The buttons come first when room is short, as with large letters.
                Box(Modifier.weight(1f, fill = false), contentAlignment = Alignment.BottomStart) {
                    StageFadeItems(fade, id = { it.title.id }) { item -> HeroText(item, metrics, moving(item)) { fade.markReady(item) } }
                }
                TouchActions(hero)
            }
            HeroPager(
                position = index,
                count = heroes.size,
                modifier =
                    Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = start, bottom = stage.touchActionBottomWide - DodoDimens.spacing.l - stage.dot),
            )
        } else {
            Column(
                modifier = Modifier.align(Alignment.BottomCenter).padding(start = start, end = end, bottom = DodoDimens.spacing.xl),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(contentAlignment = Alignment.BottomCenter) {
                    StageFadeItems(fade, id = { it.title.id }) { item ->
                        NarrowHeroText(item.title, moving(item)) { fade.markReady(item) }
                    }
                }
                TouchActions(hero, Modifier.padding(top = DodoDimens.spacing.m, bottom = DodoDimens.spacing.l).fillMaxWidth(), fill = true)
                HeroPager(position = index, count = heroes.size)
            }
        }
    }
}

private fun touchHeroText(withDescription: Boolean) =
    HeroTextMetrics(
        logo = if (withDescription) DodoDimens.stage.touchLogoWide else DodoDimens.stage.touchLogoNarrow,
        textWidth = DodoDimens.stage.touchTextWidth,
        nameSizes =
            if (withDescription) {
                listOf(NameSize(72, 2), NameSize(64, 2), NameSize(56, 2), NameSize(48, 3), NameSize(40, 4), NameSize(34, 4))
            } else {
                listOf(NameSize(48, 1), NameSize(36, 2), NameSize(28, 2))
            },
        logoTop = 12.dp,
        logoBottom = if (withDescription) 24.dp else 12.dp,
        withDescription = withDescription,
    )

@Composable
internal fun NarrowHeroText(
    title: DodoStageTitle,
    modifier: Modifier = Modifier,
    /** Placeholders for what is on its way, so nothing moves when it comes. */
    keepsRoom: Boolean = false,
    onReady: () -> Unit = {},
) {
    val logo = DodoDimens.stage.touchLogoNarrow
    val name = rememberStageName(title, logo)
    ReadyEffect(name, onReady)
    val entrance = rememberEntrance(name)
    val arriving = if (keepsRoom) Modifier else Modifier.graphicsLayer { fadeTo(entrance()) }
    Column(modifier.testTag("hero-title-${title.id}").then(arriving), horizontalAlignment = Alignment.CenterHorizontally) {
        val nameContent = @Composable {
            StageNameContent(
                title = title,
                name = name,
                maxSize = logo,
                textWidth = DodoDimens.stage.heroTitleWidth,
                sizes = NarrowNameSizes,
                centered = true,
            )
        }
        val factsModifier = Modifier.padding(top = 14.dp)
        if (keepsRoom) {
            StageNameRoom(title, name, logo, centered = true, content = nameContent)
            StageFactsRoom(title, factsModifier, centered = true)
            StageRatings(title, Modifier.padding(top = DodoDimens.spacing.s), gutter = titlePageGutter(), centered = true)
        } else {
            nameContent()
            StageFacts(title, factsModifier, centered = true)
        }
    }
}

/** The main action and, as round buttons, what the menu holds with a remote. */
@Composable
private fun TouchActions(
    hero: DodoHeroItem,
    modifier: Modifier = Modifier,
    fill: Boolean = false,
) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(DodoDimens.components.controlGap)) {
        DodoButton(
            text = hero.actionLabel,
            onClick = hero.onAction,
            icon = Lucide.Play,
            modifier =
                Modifier
                    .testTag(
                        "hero-action",
                    ).screenFocus(HERO_FOCUS, initial = true)
                    .then(if (fill) Modifier.weight(1f) else Modifier),
        )
        hero.actions.forEachIndexed { index, action ->
            DodoIconButton(
                icon = action.icon ?: Lucide.Ellipsis,
                contentDescription = action.label,
                onClick = action.onClick,
                enabled = action.enabled,
                variant = DodoIconButtonVariant.Tonal,
                modifier = Modifier.testTag("hero-action-$index").screenFocus("$HERO_FOCUS-$index"),
            )
        }
    }
}

internal val NarrowNameSizes = listOf(NameSize(56, 1), NameSize(48, 2), NameSize(40, 3), NameSize(32, 3), NameSize(26, 4))
private val TEXT_TO_ACTION = 20.dp

/** By this share of the hero the status bar has its backing again. */
private const val BACKING_SHARE = 0.6f
