package app.dodora.dodostream.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.dodora.dodostream.core.designsystem.focus.ProvideFocusScrollMargin
import app.dodora.dodostream.core.designsystem.focus.rememberRowFocus
import app.dodora.dodostream.core.designsystem.focus.requestFocusAfterFrame
import app.dodora.dodostream.core.designsystem.focus.screenFocus
import app.dodora.dodostream.core.designsystem.focus.screenFocusStart
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoMotion
import app.dodora.dodostream.core.designsystem.theme.DodoStageScrim
import app.dodora.dodostream.core.designsystem.theme.DodoTheme

/**
 * The stage for the D-pad. One value runs from the hero (0) to the pinned stage (1); picture, text and rows read it
 * only in their layers, so the whole move happens without layout. Hero text and rows travel the same distance, as if
 * the page scrolled, which also keeps the hero above the first row for the D-pad at every moment.
 */
@Composable
internal fun PinnedStagePage(
    heroes: List<DodoHeroItem>,
    index: Int,
    state: DodoStageState,
    restingTitle: DodoStageTitle?,
    rows: List<StageRow>,
    height: Dp,
    contentPadding: PaddingValues,
    onStep: (Int) -> Boolean,
    takesFocus: Boolean,
) {
    val stage = DodoDimens.stage
    val hero = heroes.getOrNull(index)
    PreloadNeighbours(heroes, index, PinnedPicture, stage.heroLogo)
    // Without a hero the rows are all there is.
    val inRows = state.inRows || hero == null
    val progress = remember { Animatable(if (inRows) 1f else 0f) }
    LaunchedEffect(inRows) { progress.animateTo(if (inRows) 1f else 0f, DodoMotion.stage()) }
    val start = contentPadding.calculateStartPadding(LocalLayoutDirection.current)
    val rise = height - stage.heroRowPeek - stage.height - stage.rowMargin
    val dwelled = state.dwelled?.let { card -> restingTitle?.takeIf { it.id == card.id } ?: card }
    val title = (if (inRows) dwelled else null) ?: hero?.title
    Box(Modifier.fillMaxSize().testTag(if (inRows) "stage-pinned" else "stage-hero")) {
        if (title != null) {
            PinnedPictures(title, height, progress = { progress.value })
            PinnedText(title, inRows, Modifier.padding(start = start, top = stage.textTop)) { progress.value }
        }
        if (hero != null) {
            PinnedHero(
                heroes = heroes,
                hero = hero,
                index = index,
                height = height,
                start = start,
                onStep = onStep,
                onFocus = { state.inRows = false },
                takesFocus = takesFocus,
                modifier =
                    Modifier
                        .graphicsLayer {
                            translationY = -rise.toPx() * progress.value
                            fadeTo((1f - progress.value / LEAVE_SHARE).coerceIn(0f, 1f))
                        }.then(if (inRows) Modifier.semantics { hideFromAccessibility() } else Modifier),
            )
        }
        PinnedRows(
            rows = rows,
            state = state,
            inRows = inRows,
            height = height,
            modifier =
                Modifier
                    .screenFocusStart(enabled = hero == null)
                    .padding(top = stage.height)
                    .graphicsLayer { translationY = rise.toPx() * (1f - progress.value) }
                    .onFocusChanged { if (it.hasFocus && !state.inRows) state.enterRows() },
            start = start,
        ) { progress.value }
    }
}

@Composable
private fun BoxScope.PinnedPictures(
    title: DodoStageTitle,
    height: Dp,
    progress: () -> Float,
) {
    val stage = DodoDimens.stage
    val colors = DodoTheme.colors
    val pinnedScale = stage.pictureHeight / height
    val corner = TransformOrigin(1f, 0f)
    StagePictures(
        target = title,
        maxPixels = PinnedPicture,
        posterSize = stage.poster,
        posterModifier = Modifier.align(Alignment.TopEnd).padding(top = stage.posterTop, end = stage.posterTop),
        scrims = { flat -> listOf(DodoStageScrim.across(colors, progress(), flat), DodoStageScrim.down(colors, progress())) },
        move = {
            val scale = 1f + (pinnedScale - 1f) * progress()
            scaleX = scale
            scaleY = scale
            transformOrigin = corner
        },
        movePoster = {
            val scale = 1f + (PINNED_POSTER_SCALE - 1f) * progress()
            scaleX = scale
            scaleY = scale
            transformOrigin = corner
            translationY = (stage.textTop - stage.posterTop).toPx() * progress()
        },
        modifier = Modifier.matchParentSize().reachUnderRail(LocalContentEdges.current.start),
    )
}

@Composable
private fun PinnedText(
    title: DodoStageTitle,
    visible: Boolean,
    modifier: Modifier = Modifier,
    progress: () -> Float,
) {
    val fade = rememberStageFade(title, id = DodoStageTitle::id, awaitReady = true)
    Box(modifier.then(if (visible) Modifier else Modifier.semantics { hideFromAccessibility() })) {
        StageFadeItems(fade, id = DodoStageTitle::id) { item ->
            PinnedStageText(
                title = item,
                onReady = { fade.markReady(item) },
                modifier = Modifier.graphicsLayer { fadeTo(fade.alpha(item) * arrival(progress())) },
            )
        }
    }
}

/** The text of the stage comes in once the hero has made room. */
private fun arrival(progress: Float) = ((progress - LEAVE_SHARE) / (1f - LEAVE_SHARE)).coerceIn(0f, 1f)

@Composable
private fun PinnedHero(
    heroes: List<DodoHeroItem>,
    hero: DodoHeroItem,
    index: Int,
    height: Dp,
    start: Dp,
    onStep: (Int) -> Boolean,
    onFocus: () -> Unit,
    takesFocus: Boolean,
    modifier: Modifier = Modifier,
) {
    val stage = DodoDimens.stage
    val lower = (height - stage.heroReference).coerceAtLeast(0.dp)
    val fade = rememberStageFade(hero, id = { it.title.id }, awaitReady = true)
    val requester = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (takesFocus) requester.requestFocusAfterFrame() }
    // Heights of the texts, to close the gap above the button of a title without a description.
    val textHeights = remember { mutableStateMapOf<String, Int>() }
    val shift =
        with(LocalDensity.current) {
            val textHeight = textHeights[hero.title.id]
            when {
                hero.title.description != null -> 0f
                textHeight == null -> null
                else -> (textHeight + (stage.heroTextTop + ACTION_GAP - stage.heroActionTop).toPx()).coerceAtMost(0f)
            }
        }
    val actionShift = rememberActionShift(shift)
    Box(
        modifier
            .fillMaxSize()
            .onFocusChanged { if (it.hasFocus) onFocus() }
            .focusProperties {
                // A key from the rows or the navigation always ends on the main action, whichever control is nearer.
                onEnter = { if (requestedFocusDirection in ARROWS) requester.requestFocus() }
                // Nothing lies to the right of the hero.
                onExit = { if (requestedFocusDirection == FocusDirection.Right) cancelFocusChange() }
            }.focusGroup()
            .padding(start = start, top = lower),
    ) {
        StageFadeItems(fade, id = { it.title.id }) { item ->
            HeroText(
                hero = item,
                metrics = PinnedHeroText,
                onReady = { fade.markReady(item) },
                modifier =
                    Modifier
                        .padding(top = stage.heroTextTop)
                        .graphicsLayer { fadeTo(fade.alpha(item)) }
                        .onSizeChanged { textHeights[item.title.id] = it.height },
            )
        }
        Row(
            modifier = Modifier.padding(top = stage.heroActionTop).graphicsLayer { translationY = actionShift() },
            horizontalArrangement = Arrangement.spacedBy(DodoDimens.components.controlGap),
        ) {
            HeroAction(
                hero = hero,
                position = index,
                count = heroes.size,
                modifier = Modifier.screenFocus(HERO_FOCUS, initial = true).focusRequester(requester),
            )
            hero.details?.let { HeroDetails(details = it, modifier = Modifier.screenFocus("$HERO_FOCUS-details")) }
        }
        HeroTurner(
            position = index,
            count = heroes.size,
            isFading = { fade.incoming != null },
            onStep = onStep,
            onChoose = { requester.requestFocus() },
            modifier =
                Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = stage.turnerEnd, bottom = stage.heroRowPeek)
                    .screenFocus("$HERO_FOCUS-dots"),
        )
    }
}

@Composable
private fun PinnedRows(
    rows: List<StageRow>,
    state: DodoStageState,
    inRows: Boolean,
    height: Dp,
    start: Dp,
    modifier: Modifier = Modifier,
    progress: () -> Float,
) {
    val stage = DodoDimens.stage
    val list = rememberLazyListState()
    val firstKey = rows.firstOrNull()?.key
    // Below the hero is always the first row, also when it only just arrived or focus came back from far below.
    LaunchedEffect(inRows, firstKey) { if (!inRows) list.animateScrollToItem(0) }
    val keys = remember(rows) { rows.map { it.key } }
    val focus = rememberRowFocus(keys) { list.scrollToItem(it) }
    LaunchedEffect(keys) {
        val moved = keys.indexOf(state.takeMoved() ?: return@LaunchedEffect)
        if (moved >= 0) list.animateScrollToItem(moved)
    }
    val room = DodoDimens.components.controlGap
    val dense = remember { RailStyle(dense = true) }
    val currentProgress = remember { progress }
    // The first row belongs to the hero as well, where its cards are larger.
    val first =
        remember(start) {
            RailStyle(dense = true) {
                val scale = HERO_CARD_SCALE + (1f - HERO_CARD_SCALE) * currentProgress()
                scaleX = scale
                scaleY = scale
                translationY = HERO_CARD_DROP.toPx() * (1f - currentProgress())
                transformOrigin = TransformOrigin(start.toPx() / size.width, room.toPx() / size.height)
            }
        }
    ProvideFocusScrollMargin(margin = stage.rowMargin) {
        LazyColumn(
            state = list,
            modifier =
                modifier
                    .fillMaxSize()
                    .testTag("stage-rows")
                    // Down ends at the last row instead of jumping to a lower button of the navigation.
                    .focusProperties { onExit = { if (requestedFocusDirection == FocusDirection.Down) cancelFocusChange() } },
            contentPadding =
                PaddingValues(
                    top = stage.rowMargin,
                    // Room for the last row to rest where every other one does.
                    bottom = (height - stage.height - stage.rowMargin - stage.rowMinHeight).coerceAtLeast(0.dp),
                ),
            verticalArrangement = Arrangement.spacedBy(stage.rowGap),
        ) {
            itemsIndexed(rows, key = { _, row -> row.key }) { index, row ->
                CompositionLocalProvider(LocalRailStyle provides if (index == 0) first else dense) {
                    Box(focus.row(row.key, index).graphicsLayer { fadeTo(list.visibilityOf(row.key)) }) { row.content() }
                }
            }
        }
    }
}

/** A row that leaves towards the stage fades, so nothing is cut off at the edge below the description. */
private fun LazyListState.visibilityOf(key: String): Float {
    val row = layoutInfo.visibleItemsInfo.firstOrNull { it.key == key } ?: return 1f
    if (row.offset >= 0 || row.size == 0) return 1f
    return (1f + row.offset / (row.size * ROW_FADE_SHARE)).coerceIn(0f, 1f)
}

internal const val HERO_FOCUS = "stage-hero"

private val ARROWS = setOf(FocusDirection.Up, FocusDirection.Down, FocusDirection.Left, FocusDirection.Right)

/** By this share of the way down the hero's text is gone; then the text of the stage arrives. */
private const val LEAVE_SHARE = 0.45f
private const val ROW_FADE_SHARE = 0.12f
internal const val PINNED_POSTER_SCALE = 0.4f
private const val HERO_CARD_SCALE = 256f / 224f
private val HERO_CARD_DROP = 4.dp
private val ACTION_GAP = 22.dp
