package app.dodora.dodostream.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoMotion
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import app.dodora.dodostream.core.designsystem.theme.isTooDarkOnCanvas
import kotlinx.coroutines.delay

/** The name of a title as it can be shown: its [logo], or no logo and the name set in our own type. */
internal class StageName(
    val logo: Painter?,
    val settled: Boolean,
    /** Nothing is loading: a known logo is there or has failed. One that nobody has named yet does not count. */
    val isLoaded: Boolean = true,
)

/**
 * Loads the logo of [title]. A logo that would vanish on the dark canvas counts as missing. As long as the title is not
 * complete, a logo may still come; the name waits for it as for a slow one, but not for long, and then stays.
 */
@Composable
internal fun rememberStageName(
    title: DodoStageTitle,
    maxSize: DpSize,
): StageName {
    val pixels = maxSize.toPixels()
    val mayStillCome = title.logoUrl == null && !title.isComplete
    var isTooLate by remember(title.id) { mutableStateOf(false) }
    val logo = rememberArtwork(title.logoUrl, pixels, readable = true)
    val isWaiting = mayStillCome || !logo.settled
    LaunchedEffect(title.id, isWaiting) {
        if (!isWaiting) return@LaunchedEffect
        delay(DodoMotion.LOGO_PATIENCE_MILLIS)
        isTooLate = true
    }
    return remember(logo, mayStillCome, isTooLate) {
        if (isTooLate) {
            StageName(logo = null, settled = true, isLoaded = true)
        } else {
            StageName(
                logo = logo.painter?.takeUnless { isTooDarkOnCanvas(it.sampleColors()) },
                settled = logo.settled && !mayStillCome,
                isLoaded = logo.settled,
            )
        }
    }
}

/** Reports once the logo of [name] is there, so that a title can wait with its entrance. */
@Composable
internal fun ReadyEffect(
    name: StageName,
    onReady: () -> Unit,
) {
    val report by rememberUpdatedState(onReady)
    LaunchedEffect(name.isLoaded) { if (name.isLoaded) report() }
}

/** A size for a name in our own type, and how many lines it may take at that size. */
internal class NameSize(
    val size: Int,
    val lines: Int,
)

/**
 * The logo as large as [maxSize] allows, or the name in the first of [sizes] that fits [textWidth] without breaking a
 * word. While a logo is still loading the place stays empty, so the name never flashes before it. What comes late fades in.
 */
@Composable
internal fun StageNameContent(
    title: DodoStageTitle,
    name: StageName,
    maxSize: DpSize,
    textWidth: Dp,
    sizes: List<NameSize>,
    modifier: Modifier = Modifier,
    centered: Boolean = false,
) {
    val logo = name.logo
    val kind =
        when {
            logo != null -> NameKind.Logo
            name.settled -> NameKind.Text
            else -> NameKind.Nothing
        }
    val arrival = rememberArrival(kind)
    if (logo != null) {
        Image(
            painter = logo,
            contentDescription = title.name,
            modifier = modifier.graphicsLayer { fadeTo(arrival()) }.size(logo.sizeWithin(maxSize)).semantics { heading() },
            contentScale = ContentScale.Fit,
        )
    } else if (name.settled) {
        BoxWithConstraints(modifier.graphicsLayer { fadeTo(arrival()) }.widthIn(max = textWidth)) {
            val measurer = rememberTextMeasurer()
            val base = DodoTheme.typography.display
            val width = constraints.maxWidth
            val (style, lines) =
                remember(measurer, base, width, title.name, sizes, centered) {
                    measurer.fit(title.name, base.copy(textAlign = if (centered) TextAlign.Center else TextAlign.Start), sizes, width)
                }
            DodoText(text = title.name, style = style, maxLines = lines, modifier = Modifier.semantics { heading() })
        }
    }
}

/**
 * The opacity of the text around [name]: it comes as a whole, because a logo that arrives later would push the lines
 * around it. Read it while drawing.
 */
@Composable
internal fun rememberEntrance(name: StageName): () -> Float {
    val fade = remember { Animatable(if (name.isLoaded) 1f else 0f) }
    LaunchedEffect(name.isLoaded) { if (name.isLoaded) fade.animateTo(1f, DodoMotion.medium()) }
    return { fade.value }
}

private enum class NameKind { Nothing, Text, Logo }

/** The opacity of [content]: whole if it was there from the start, otherwise it fades in. Read it while drawing. */
@Composable
private fun rememberArrival(content: Any): () -> Float {
    val first = remember { content }
    val fade = remember(content) { Animatable(if (content == first) 1f else 0f) }
    LaunchedEffect(fade) { fade.animateTo(1f, DodoMotion.medium()) }
    return { fade.value }
}

/** [StageNameContent] for a page that keeps still: a placeholder holds the room of the logo until it is there. */
@Composable
internal fun StageNameRoom(
    title: DodoStageTitle,
    name: StageName,
    maxSize: DpSize,
    modifier: Modifier = Modifier,
    centered: Boolean = false,
    content: @Composable () -> Unit,
) {
    DodoLoadingFade(
        isLoading = !name.settled,
        placeholder = {
            Box(
                Modifier.semantics {
                    heading()
                    contentDescription = title.name
                },
            ) { DodoSkeleton(Modifier.size(maxSize.width * PLACEHOLDER_LOGO_WIDTH, maxSize.height * PLACEHOLDER_LOGO_HEIGHT)) }
        },
        // Centered text hangs from the picture above it and would move with the height of the logo.
        modifier = modifier.heightIn(min = if (centered || !name.settled) maxSize.height else 0.dp),
        contentAlignment = if (centered) Alignment.BottomCenter else Alignment.BottomStart,
        content = content,
    )
}

/** Takes the room of [lines] lines of text in [style]. The last one is shorter when there are several. */
@Composable
private fun StageTextPlaceholder(
    lines: Int,
    style: TextStyle,
    modifier: Modifier = Modifier,
) {
    val lineHeight = with(LocalDensity.current) { style.lineHeight.toDp() }
    Column(modifier) {
        repeat(lines) { line ->
            Box(Modifier.fillMaxWidth().height(lineHeight), contentAlignment = Alignment.CenterStart) {
                val share = if (line > 0 && line == lines - 1) PLACEHOLDER_LAST_LINE else 1f
                DodoSkeleton(Modifier.fillMaxWidth(share).height(lineHeight * PLACEHOLDER_LINE_HEIGHT))
            }
        }
    }
}

/** The description of [title] as [content] shows it, or the room of [lines] lines while it is on its way. */
@Composable
internal fun StageDescriptionRoom(
    title: DodoStageTitle,
    lines: Int,
    modifier: Modifier = Modifier,
    content: @Composable (String) -> Unit,
) {
    val text = title.description
    if (text == null && title.isComplete) return
    DodoLoadingFade(
        isLoading = text == null,
        placeholder = { StageTextPlaceholder(lines, DodoTheme.typography.body) },
        modifier = modifier,
    ) { if (text != null) content(text) }
}

private const val PLACEHOLDER_LOGO_WIDTH = 0.7f
private const val PLACEHOLDER_LOGO_HEIGHT = 0.6f
private const val PLACEHOLDER_LINE_HEIGHT = 0.6f
private const val PLACEHOLDER_LAST_LINE = 0.6f

/** The facts of [title], or their room while they are on their way. */
@Composable
internal fun StageFactsRoom(
    title: DodoStageTitle,
    modifier: Modifier = Modifier,
    centered: Boolean = false,
) {
    if (!title.hasFacts && title.isComplete) return
    DodoLoadingFade(
        isLoading = !title.hasFacts,
        placeholder = {
            StageTextPlaceholder(lines = 1, DodoTheme.typography.bodySmall, Modifier.width(DodoDimens.stage.factsPlaceholder))
        },
        modifier = modifier,
        contentAlignment = if (centered) Alignment.TopCenter else Alignment.TopStart,
    ) { StageFacts(title, centered = centered) }
}

private fun Painter.sizeWithin(max: DpSize): DpSize {
    val ratio = intrinsicSize.width / intrinsicSize.height
    if (ratio.isNaN()) return max
    val height = min(max.height, max.width / ratio)
    return DpSize(height * ratio, height)
}

private fun min(
    first: Dp,
    second: Dp,
): Dp = if (first < second) first else second

private fun TextMeasurer.fit(
    text: String,
    base: TextStyle,
    sizes: List<NameSize>,
    width: Int,
): Pair<TextStyle, Int> {
    fun style(size: Int) =
        base.copy(fontSize = size.sp, lineHeight = LINE_HEIGHT.em, letterSpacing = NAME_TRACKING.em, lineBreak = LineBreak.Heading)
    val fitting =
        sizes.firstOrNull { candidate ->
            val style = style(candidate.size)
            val longestWord = text.split(' ').maxOf { measure(it, style).size.width }
            longestWord <= width && measure(text, style, constraints = Constraints(maxWidth = width)).lineCount <= candidate.lines
        } ?: sizes.last()
    return style(fitting.size) to fitting.lines
}

private const val LINE_HEIGHT = 1.12f
private const val NAME_TRACKING = -0.01f

/** Rating, year, length and genres in one line. What is missing leaves no gap; without any fact there is no line. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StageFacts(
    title: DodoStageTitle,
    modifier: Modifier = Modifier,
    centered: Boolean = false,
) {
    if (!title.hasFacts) return
    val colors = DodoTheme.colors
    val style = DodoTheme.typography.bodySmall
    val gap = DodoDimens.spacing.s
    // In more than one line a dot ends a line, as in running text. In one line it goes with the fact after it, which may be left out.
    val wraps = title.ratings == null
    val dot = @Composable { Box(Modifier.size(DodoDimens.stage.factDot).alpha(FACT_DOT_ALPHA).background(colors.onSurface, CircleShape)) }
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(gap, if (centered) Alignment.CenterHorizontally else Alignment.Start),
        verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.xs),
        itemVerticalAlignment = Alignment.CenterVertically,
        // With ratings below, what does not fit is left out from the end.
        maxLines = if (wraps) Int.MAX_VALUE else 1,
    ) {
        if (title.rating != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(DodoDimens.spacing.xs), verticalAlignment = Alignment.CenterVertically) {
                DodoIcon(imageVector = FilledStar, contentDescription = null, size = DodoDimens.stage.factStar)
                DodoText(text = title.rating, style = style.copy(fontWeight = FontWeight.SemiBold), color = colors.onSurface, maxLines = 1)
                if (wraps && title.facts.isNotEmpty()) Box(Modifier.padding(start = gap - DodoDimens.spacing.xs)) { dot() }
            }
        }
        title.facts.forEachIndexed { index, fact ->
            Row(horizontalArrangement = Arrangement.spacedBy(gap), verticalAlignment = Alignment.CenterVertically) {
                if (!wraps && (index > 0 || title.rating != null)) dot()
                DodoText(text = fact, style = style, color = colors.onSurface, maxLines = 1)
                if (wraps && index < title.facts.lastIndex) dot()
            }
        }
    }
}

/**
 * The ratings of [title] in one line, which has its room from the start. What does not fit scrolls sideways,
 * up to the edge of the window when that is [gutter] away.
 */
@Composable
internal fun StageRatings(
    title: DodoStageTitle,
    modifier: Modifier = Modifier,
    gutter: Dp = 0.dp,
    centered: Boolean = false,
) {
    val ratings = title.ratings ?: return
    val lineHeight = with(LocalDensity.current) { DodoTheme.typography.bodySmall.lineHeight.toDp() }
    Row(
        modifier =
            modifier
                .bleed(gutter)
                .testTag("title-ratings")
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = gutter)
                .heightIn(min = lineHeight),
        horizontalArrangement =
            Arrangement.spacedBy(RatingGap, if (centered) Alignment.CenterHorizontally else Alignment.Start),
        verticalAlignment = Alignment.CenterVertically,
    ) { ratings.forEach { RatingItem(it) } }
}

/** Only a dot has the color of the source, so that the line stays as calm as the facts above it. */
@Composable
private fun RatingItem(rating: DodoRating) {
    val colors = DodoTheme.colors
    // The line may reach over a bright part of the picture.
    val style = DodoTheme.typography.bodySmall.copy(shadow = Shadow(colors.scrim, blurRadius = RATING_SHADOW))
    Row(
        modifier = Modifier.clearAndSetSemantics { contentDescription = "${rating.source} ${rating.value}" },
        horizontalArrangement = Arrangement.spacedBy(DodoDimens.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(RatingDot).background(rating.tone.color, CircleShape))
        DodoText(rating.value, style = style.copy(fontWeight = FontWeight.SemiBold), color = colors.onSurface, maxLines = 1)
        DodoText(rating.label, style = style, color = colors.onSurfaceVariant, maxLines = 1)
    }
}

private val RatingDot = 8.dp
private val RatingGap = 10.dp
private const val RATING_SHADOW = 12f
private const val FACT_DOT_ALPHA = 0.6f

/** What the pinned stage says about a title: logo or name, facts and two lines of description. */
@Composable
internal fun PinnedStageText(
    title: DodoStageTitle,
    modifier: Modifier = Modifier,
    onReady: () -> Unit = {},
) {
    val stage = DodoDimens.stage
    val name = rememberStageName(title, stage.logo)
    ReadyEffect(name, onReady)
    Column(modifier.testTag("stage-title-${title.id}")) {
        Box(Modifier.size(width = stage.textWidth, height = stage.logo.height), contentAlignment = Alignment.CenterStart) {
            StageNameContent(title = title, name = name, maxSize = stage.logo, textWidth = stage.textWidth, sizes = PinnedNameSizes)
        }
        Column(
            modifier = Modifier.widthIn(max = stage.textWidth).padding(top = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            StageFacts(title)
            title.description?.let { DodoText(text = it, maxLines = 2) }
        }
    }
}

internal val PinnedNameSizes = listOf(NameSize(36, 1), NameSize(30, 1), NameSize(21, 2))

/** Lucide has only outlined icons; the rating uses its star filled. */
private val FilledStar: ImageVector by lazy {
    ImageVector
        .Builder(name = "FilledStar", defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
        .addPath(
            pathData = addPathNodes(STAR_PATH),
            pathFillType = PathFillType.NonZero,
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 2f,
        ).build()
}

private const val STAR_PATH =
    "M11.5 2.6a.55.55 0 0 1 1 0l2.6 5.3 5.8.85a.55.55 0 0 1 .3.94l-4.2 4.1 1 5.8a.55.55 0 0 1-.8.58L12 17.4" +
        "l-5.2 2.77a.55.55 0 0 1-.8-.58l1-5.8-4.2-4.1a.55.55 0 0 1 .3-.94l5.8-.85z"
