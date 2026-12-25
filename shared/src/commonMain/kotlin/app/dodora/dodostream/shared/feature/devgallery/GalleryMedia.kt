package app.dodora.dodostream.shared.feature.devgallery

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import app.dodora.dodostream.core.designsystem.component.BackdropScaffold
import app.dodora.dodostream.core.designsystem.component.BackdropScrim
import app.dodora.dodostream.core.designsystem.component.ContinueWatchingCard
import app.dodora.dodostream.core.designsystem.component.DodoButton
import app.dodora.dodostream.core.designsystem.component.DodoButtonVariant
import app.dodora.dodostream.core.designsystem.component.DodoIconButton
import app.dodora.dodostream.core.designsystem.component.DodoIconButtonVariant
import app.dodora.dodostream.core.designsystem.component.DodoMediaListItem
import app.dodora.dodostream.core.designsystem.component.DodoMediaRail
import app.dodora.dodostream.core.designsystem.component.DodoMenuAnchor
import app.dodora.dodostream.core.designsystem.component.DodoMenuItem
import app.dodora.dodostream.core.designsystem.component.DodoMessageState
import app.dodora.dodostream.core.designsystem.component.DodoMetaRow
import app.dodora.dodostream.core.designsystem.component.DodoNotice
import app.dodora.dodostream.core.designsystem.component.DodoOverflowMenu
import app.dodora.dodostream.core.designsystem.component.DodoText
import app.dodora.dodostream.core.designsystem.component.MediaCard
import app.dodora.dodostream.core.designsystem.component.MediaCardSize
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.common_more_options
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import app.dodora.dodostream.core.designsystem.theme.DodoWidthSizeClass
import app.dodora.dodostream.shared.message.AppMessage
import com.composables.icons.lucide.Bookmark
import com.composables.icons.lucide.CloudOff
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Play
import com.composables.icons.lucide.Plus
import com.composables.icons.lucide.Puzzle
import com.composables.icons.lucide.RotateCcw
import com.composables.icons.lucide.Trash2
import org.jetbrains.compose.resources.stringResource

/**
 * The three card kinds in media rails, so focus (ring, scale, entry card), per-rail focus restoration, "show all" and
 * scrolling can be judged. A long press on a Continue Watching card opens its actions; removing it can be undone. The cards have no artwork, so
 * the flat fallback tiles show.
 */
@Composable
internal fun CardSamples(
    contentPadding: PaddingValues,
    onMessage: (AppMessage) -> Unit,
) {
    var hidden by remember { mutableStateOf(emptySet<Int>()) }
    val names = GalleryNames
    val cards = names.withIndex().toList()
    val new = "New"
    Column(verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.m)) {
        DodoMediaRail(
            title = "Poster card",
            items = cards,
            key = { it.index },
            contentPadding = contentPadding,
            onShowAll = {},
        ) { (index, name) ->
            MediaCard(
                imageUrl = null,
                title = name,
                onClick = {},
                badge = new.takeIf { index == 0 },
                watched = index == 1,
                modifier = Modifier.testTag("gallery-poster-$index"),
            )
        }
        DodoMediaRail(
            title = "Landscape card",
            items = cards,
            key = { it.index },
            cardSize = MediaCardSize.Landscape,
            contentPadding = contentPadding,
        ) { (index, name) ->
            MediaCard(
                imageUrl = null,
                title = name,
                onClick = {},
                size = MediaCardSize.Landscape,
                modifier = Modifier.testTag("gallery-landscape-$index"),
            )
        }
        DodoMediaRail(
            title = "Continue Watching card",
            items = remember(cards, hidden) { cards.filterNot { it.index in hidden } },
            key = { it.index },
            cardSize = MediaCardSize.Landscape,
            contentPadding = contentPadding,
            focusId = "continue",
        ) { (index, name) ->
            ContinueSample(index, name) {
                hidden = hidden + index
                onMessage(AppMessage("$name removed", undo = { hidden = hidden - index }))
            }
        }
    }
}

@Composable
private fun ContinueSample(
    index: Int,
    name: String,
    onRemove: () -> Unit,
) {
    DodoMenuAnchor(items = sampleActions(onRemove)) { openMenu ->
        ContinueWatchingCard(
            imageUrl = null,
            title = name,
            subtitle = "Subtitle line",
            progress = PROGRESS_BASE + PROGRESS_STEP * index,
            onClick = {},
            onLongClick = openMenu,
            modifier = Modifier.testTag("gallery-continue-$index"),
        )
    }
}

@Composable
private fun sampleActions(onRemove: () -> Unit = {}): List<DodoMenuItem> =
    listOf(
        DodoMenuItem(label = "First action", onClick = {}, icon = Lucide.Play),
        DodoMenuItem(
            label = "Destructive action",
            onClick = onRemove,
            icon = Lucide.Trash2,
            destructive = true,
        ),
    )

/** Media rows in progress, watched and new, each with its overflow menu as the second control. */
@Composable
internal fun MediaRowSamples() {
    Column(verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.s)) {
        GalleryNames.take(MEDIA_ROWS).forEachIndexed { index, name ->
            DodoMediaListItem(
                imageUrl = null,
                title = name,
                meta = "Subtitle line",
                description = "A short overview in two or three lines, so the scrim can be judged with real text over the artwork.",
                onClick = {},
                progress = PROGRESS_BASE.takeIf { index == 0 },
                watched = index == 1,
                badge = "New".takeIf { index == 2 },
                action = { DodoOverflowMenu(items = sampleActions(), contentDescription = stringResource(Res.string.common_more_options)) },
                modifier = Modifier.testTag("gallery-media-row-$index"),
            )
        }
    }
}

/** The empty and the error state, side by side where there is room, and the quiet line for a part that is missing. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StateSamples() {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.xl),
        maxItemsInEachRow = if (DodoTheme.windowSizeClass.width == DodoWidthSizeClass.Compact) 1 else 2,
    ) {
        DodoMessageState(
            icon = Lucide.Puzzle,
            title = "Nothing here yet",
            message = "An empty state says what belongs here and how to add it.",
            action = { DodoButton(text = "Add something", onClick = {}, icon = Lucide.Plus) },
            modifier = Modifier.weight(1f, fill = false),
        )
        DodoMessageState(
            icon = Lucide.CloudOff,
            title = "That did not work",
            message = "An error state says what went wrong and offers another try.",
            isError = true,
            action = {
                DodoButton(
                    text = "Try again",
                    onClick = {},
                    variant = DodoButtonVariant.Secondary,
                    icon = Lucide.RotateCcw,
                )
            },
            modifier = Modifier.weight(1f, fill = false),
        )
    }
    DodoNotice(text = "One add-on does not answer.", onRetry = {})
}

/**
 * The backdrop scaffold with an information column over flat stand-in artwork: title, facts, text and actions. Wide
 * windows use both scrims and a column at the start, compact ones a taller frame with the vertical scrim only.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BackdropSamples() {
    val compact = DodoTheme.windowSizeClass.width == DodoWidthSizeClass.Compact
    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(if (compact) COMPACT_FRAME_RATIO else FRAME_RATIO)
            .clip(RoundedCornerShape(DodoDimens.borderRadii.xl)),
    ) {
        BackdropScaffold(scrim = if (compact) BackdropScrim.Vertical else BackdropScrim.Both, backdrop = { GalleryArtwork() }) {
            Column(
                modifier =
                    Modifier
                        .align(Alignment.BottomStart)
                        .padding(if (compact) DodoDimens.spacing.m else DodoDimens.spacing.l)
                        .widthIn(max = DodoDimens.components.infoColumnMaxWidth),
                verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.s),
            ) {
                DodoText(
                    text = "Backdrop title",
                    style = if (compact) DodoTheme.typography.headline else DodoTheme.typography.display,
                    maxLines = 2,
                )
                DodoMetaRow(
                    facts = listOf("2024", "2 h 14 min", "Genre"),
                    badges = listOf("4K"),
                )
                DodoText(
                    text = "A short overview in two or three lines, so the scrim can be judged with real text over the artwork.",
                    style = DodoTheme.typography.body,
                    color = DodoTheme.colors.onSurfaceVariant,
                    maxLines = 3,
                )
                FlowRow(
                    modifier = Modifier.padding(top = DodoDimens.spacing.s),
                    horizontalArrangement = Arrangement.spacedBy(DodoDimens.components.controlGap),
                    verticalArrangement = Arrangement.spacedBy(DodoDimens.components.controlGap),
                ) {
                    DodoButton(text = "Primary", onClick = {}, icon = Lucide.Play)
                    DodoIconButton(
                        icon = Lucide.Bookmark,
                        contentDescription = "Toggle",
                        onClick = {},
                        variant = DodoIconButtonVariant.Tonal,
                    )
                }
            }
        }
    }
}

private const val FRAME_RATIO = 16f / 9f
private const val COMPACT_FRAME_RATIO = 4f / 5f
private const val MEDIA_ROWS = 3
private const val PROGRESS_BASE = 0.15f
private const val PROGRESS_STEP = 0.15f
