package app.dodora.dodostream.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import app.dodora.dodostream.core.designsystem.focus.DodoFocusIndication
import app.dodora.dodostream.core.designsystem.focus.dodoClickable
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.hero_position
import app.dodora.dodostream.core.designsystem.resources.hero_turn
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoMotion
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import com.composables.icons.lucide.ChevronDown
import com.composables.icons.lucide.ChevronUp
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Play
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import kotlin.math.abs

/** Sizes and gaps of the text of a hero on a wide window. */
internal class HeroTextMetrics(
    val logo: DpSize,
    val textWidth: Dp,
    val nameSizes: List<NameSize>,
    val logoTop: Dp,
    val logoBottom: Dp,
    val withDescription: Boolean = true,
)

internal val PinnedHeroText =
    HeroTextMetrics(
        logo = DodoDimens.stage.heroLogo,
        textWidth = DodoDimens.stage.heroTextWidth,
        nameSizes = listOf(NameSize(64, 2), NameSize(56, 2), NameSize(48, 2), NameSize(40, 4), NameSize(34, 4)),
        logoTop = 14.dp,
        logoBottom = 18.dp,
    )

/** For a phone on its side. */
internal val LowHeroText =
    HeroTextMetrics(
        logo = DodoDimens.stage.touchLogoNarrow,
        textWidth = DodoDimens.stage.heroTextWidth,
        nameSizes = listOf(NameSize(36, 2), NameSize(28, 2)),
        logoTop = 12.dp,
        logoBottom = 12.dp,
        withDescription = false,
    )

/** Origin, logo or name, facts and description, from the start edge. */
@Composable
internal fun HeroText(
    hero: DodoHeroItem,
    metrics: HeroTextMetrics,
    modifier: Modifier = Modifier,
    onReady: () -> Unit = {},
) = HeroText(hero.title, hero.badge, metrics, modifier, source = hero.source, note = hero.note, onReady = onReady)

@Composable
internal fun HeroText(
    title: DodoStageTitle,
    badge: String?,
    metrics: HeroTextMetrics,
    modifier: Modifier = Modifier,
    source: String? = null,
    note: String? = null,
    /** Placeholders for what is on its way, so nothing moves when it comes. */
    keepsRoom: Boolean = false,
    onReady: () -> Unit = {},
) {
    val name = rememberStageName(title, metrics.logo)
    ReadyEffect(name, onReady)
    val own = name.logo == null && name.settled
    val entrance = rememberEntrance(name)
    val arriving = if (keepsRoom) Modifier else Modifier.graphicsLayer { fadeTo(entrance()) }
    Column(modifier.testTag("hero-title-${title.id}").then(arriving)) {
        if (source != null || badge != null || note != null) {
            Row(
                modifier = Modifier.heightIn(min = DodoDimens.spacing.l),
                horizontalArrangement = Arrangement.spacedBy(DodoDimens.spacing.s),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                source?.let {
                    DodoText(text = it, style = DodoTheme.typography.label, color = DodoTheme.colors.onSurface, maxLines = 1)
                }
                badge?.let { DodoBadge(text = it) }
                note?.let {
                    DodoText(text = it, style = DodoTheme.typography.bodySmall, color = DodoTheme.colors.onSurface, maxLines = 1)
                }
            }
        }
        val nameModifier = Modifier.padding(top = if (own) DodoDimens.spacing.s else metrics.logoTop)
        val factsModifier = Modifier.padding(top = if (own) DodoDimens.spacing.s else metrics.logoBottom)
        val nameContent: @Composable (Modifier) -> Unit = {
            StageNameContent(
                title = title,
                name = name,
                maxSize = metrics.logo,
                textWidth = DodoDimens.stage.heroTitleWidth,
                sizes = metrics.nameSizes,
                modifier = it,
            )
        }
        if (keepsRoom) {
            StageNameRoom(title, name, metrics.logo, nameModifier) { nameContent(Modifier) }
            StageFactsRoom(title, factsModifier)
            StageRatings(title, Modifier.padding(top = DodoDimens.spacing.s))
        } else {
            nameContent(nameModifier)
            StageFacts(title, factsModifier)
        }
        if (metrics.withDescription && title.description != null) {
            DodoText(
                text = title.description,
                modifier = Modifier.padding(top = 10.dp).widthIn(max = metrics.textWidth),
                maxLines = 3,
            )
        }
    }
}

/** The main action of the hero. OK plays; holding OK opens a menu, as it does on a card. */
@Composable
internal fun HeroAction(
    hero: DodoHeroItem,
    position: Int,
    count: Int,
    modifier: Modifier = Modifier,
) {
    val colors = DodoTheme.colors
    val positionText = stringResource(Res.string.hero_position, position + 1, count)
    DodoMenuAnchor(items = hero.actions) { openMenu ->
        Row(
            modifier =
                Modifier
                    .testTag("hero-action")
                    .then(modifier)
                    .semantics {
                        role = Role.Button
                        stateDescription = positionText
                    }.dodoClickable(
                        onClick = hero.onAction,
                        onLongClick = openMenu.takeIf { hero.actions.isNotEmpty() },
                        indication = DodoFocusIndication.outline(CircleShape),
                    ).height(DodoDimens.components.buttonHeight)
                    .background(colors.primary, CircleShape)
                    .padding(horizontal = DodoDimens.spacing.l),
            horizontalArrangement = Arrangement.spacedBy(DodoDimens.spacing.s),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DodoIcon(imageVector = Lucide.Play, contentDescription = null, tint = colors.onPrimary, size = DodoDimens.iconSizes.small)
            DodoText(text = hero.actionLabel, style = DodoTheme.typography.button, color = colors.onPrimary, maxLines = 1)
        }
    }
}

/** The second button of the hero, which opens the page of the title. */
@Composable
internal fun HeroDetails(
    details: DodoMenuItem,
    modifier: Modifier = Modifier,
) = DodoButton(
    text = details.label,
    onClick = details.onClick,
    modifier = Modifier.testTag("hero-details").then(modifier),
    variant = DodoButtonVariant.Secondary,
    enabled = details.enabled,
    icon = details.icon,
)

/**
 * The dots at the edge of the hero turn it with a remote: Up and Down show the previous and the next title without an
 * end, OK takes the one that shows. Holding a key turns one title per fade.
 */
@Composable
internal fun HeroTurner(
    position: Int,
    count: Int,
    isFading: () -> Boolean,
    onStep: (Int) -> Boolean,
    onChoose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (count < 2) return
    val colors = DodoTheme.colors
    val stage = DodoDimens.stage
    val label = stringResource(Res.string.hero_turn)
    val positionText = stringResource(Res.string.hero_position, position + 1, count)
    var focused by remember { mutableStateOf(false) }
    var held by remember { mutableStateOf<Key?>(null) }
    val presence = animateFloatAsState(if (focused) 1f else 0f, DodoMotion.short(), label = "heroTurner")
    Column(
        modifier =
            modifier
                .testTag("hero-dots")
                .onFocusChanged {
                    focused = it.isFocused
                    if (!it.isFocused) held = null
                }.onKeyEvent { event ->
                    val step = TurnKeys[event.key] ?: return@onKeyEvent false
                    if (event.type == KeyEventType.KeyDown) {
                        val isRepeated = held == event.key
                        held = event.key
                        val isDue = !isRepeated || !isFading()
                        val _ = isDue && onStep(step)
                    } else {
                        held = null
                    }
                    true
                }.semantics {
                    contentDescription = label
                    stateDescription = positionText
                }.dodoClickable(onClick = onChoose, indication = DodoFocusIndication.outline(CircleShape))
                .drawBehind {
                    drawRoundRect(
                        colors.background,
                        cornerRadius = CornerRadius(size.width / 2),
                        alpha =
                            BAR_ALPHA * presence.value,
                    )
                }.width(stage.turnerWidth)
                .padding(vertical = DodoDimens.spacing.s),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.s),
    ) {
        val arrow = Modifier.graphicsLayer { alpha = presence.value }
        DodoIcon(Lucide.ChevronUp, contentDescription = null, modifier = arrow, size = stage.turnerArrow)
        HeroPager(position = position, count = count, vertical = true)
        DodoIcon(Lucide.ChevronDown, contentDescription = null, modifier = arrow, size = stage.turnerArrow)
    }
}

private val TurnKeys = mapOf(Key.DirectionUp to -1, Key.DirectionDown to 1)
private const val BAR_ALPHA = 0.6f

/** Position dots; the long one is the current title. It hands over in place, also from the last title to the first. */
@Composable
internal fun HeroPager(
    position: Int,
    count: Int,
    modifier: Modifier = Modifier,
    vertical: Boolean = false,
) {
    if (count < 2) return
    val color = DodoTheme.colors.onSurface
    val stage = DodoDimens.stage
    val shares = List(count) { animateFloatAsState(if (it == position) 1f else 0f, DodoMotion.long(), label = "heroDot") }
    val length = stage.dotCurrent + stage.dot * 2 * (count - 1)
    Spacer(
        modifier
            .size(if (vertical) DpSize(stage.dot, length) else DpSize(length, stage.dot))
            .drawBehind {
                val dot = stage.dot.toPx()
                var start = 0f
                shares.forEach { animated ->
                    val share = animated.value.coerceIn(0f, 1f)
                    val long = dot + (stage.dotCurrent.toPx() - dot) * share
                    drawRoundRect(
                        color = color,
                        topLeft = if (vertical) Offset(0f, start) else Offset(start, 0f),
                        size = if (vertical) Size(dot, long) else Size(long, dot),
                        cornerRadius = CornerRadius(dot / 2),
                        alpha = DOT_ALPHA + (1f - DOT_ALPHA) * share,
                    )
                    start += long + dot
                }
            },
    )
}

private const val DOT_ALPHA = 0.45f

/** Follows a finger that swipes the hero, and remembers the direction so the next title arrives from that side. */
@Stable
internal class HeroSwipe {
    /** How far the finger has pulled, in pixels. */
    var pull by mutableFloatStateOf(0f)
    var direction by mutableIntStateOf(0)

    /** Horizontal place of a title during a swipe and the fade that follows it; [arriving] is null at rest. */
    fun offset(
        arriving: Boolean,
        progress: Float,
        travel: Float,
    ): Float = if (arriving) direction * travel * (1f - progress) else pull * PULL_SHARE - direction * travel * progress

    private companion object {
        const val PULL_SHARE = 0.4f
    }
}

/** Swiping left or right shows the next or the previous title through [onStep]. Vertical scrolling stays free. */
@Composable
internal fun Modifier.heroSwipe(
    swipe: HeroSwipe,
    onStep: (Int) -> Boolean,
): Modifier {
    val scope = rememberCoroutineScope()
    val currentOnStep by rememberUpdatedState(onStep)
    val distance = with(LocalDensity.current) { DodoDimens.stage.swipeDistance.toPx() }
    val back = remember { Animatable(0f) }
    val state = rememberDraggableState { delta -> swipe.pull += delta }
    return draggable(
        state = state,
        orientation = Orientation.Horizontal,
        onDragStarted = { back.stop() },
        onDragStopped = { velocity ->
            val pulled = swipe.pull + velocity * FLING_SECONDS
            val step = if (pulled < 0f) 1 else -1
            if (abs(pulled) > distance && currentOnStep(step)) swipe.direction = step
            scope.launch {
                back.snapTo(swipe.pull)
                back.animateTo(0f, DodoMotion.glide()) { swipe.pull = value }
            }
        },
    )
}

/** A fling counts as if the finger had moved on for this long. */
private const val FLING_SECONDS = 0.15f

/** Moves the main action up by the space a title without a description leaves, so nothing gapes. */
@Composable
internal fun rememberActionShift(target: Float?): () -> Float {
    val shift = remember { mutableStateOf<Animatable<Float, *>?>(null) }
    LaunchedEffect(target) {
        if (target == null) return@LaunchedEffect
        val running = shift.value
        if (running == null) shift.value = Animatable(target) else running.animateTo(target, DodoMotion.long())
    }
    return { shift.value?.value ?: 0f }
}
