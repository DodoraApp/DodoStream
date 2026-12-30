package app.dodora.dodostream.shared.feature.catalog

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import app.dodora.dodostream.core.designsystem.component.DodoButton
import app.dodora.dodostream.core.designsystem.component.DodoButtonVariant
import app.dodora.dodostream.core.designsystem.component.DodoGridCardSkeleton
import app.dodora.dodostream.core.designsystem.component.DodoMediaGrid
import app.dodora.dodostream.core.designsystem.component.DodoMessageState
import app.dodora.dodostream.core.designsystem.component.DodoNotice
import app.dodora.dodostream.core.designsystem.focus.screenFocus
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.common_try_again
import app.dodora.dodostream.core.designsystem.resources.state_failed_title
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import app.dodora.dodostream.shared.title.ShownTitle
import app.dodora.dodostream.shared.title.TitleCard
import app.dodora.dodostream.shared.title.gridArtwork
import app.dodora.dodostream.shared.title.gridShape
import com.composables.icons.lucide.Clapperboard
import com.composables.icons.lucide.CloudOff
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.RotateCcw
import org.jetbrains.compose.resources.stringResource

/**
 * The cards of [content] below a [header] that scrolls with them, with a notice if a further page failed. [name] begins
 * the focus id and the test tags.
 */
@Composable
internal fun CatalogGrid(
    content: CatalogContent,
    inMyList: Set<String>,
    name: String,
    onEndNear: () -> Unit,
    onRetry: () -> Unit,
    onOpen: (ShownTitle) -> Unit,
    onToggleMyList: (ShownTitle) -> Unit,
    modifier: Modifier = Modifier,
    state: LazyGridState = rememberLazyGridState(),
    initialFocus: Boolean = true,
    header: @Composable () -> Unit,
) {
    EndNearEffect(state, content, onEndNear)
    Column(modifier) {
        DodoMediaGrid(
            items = remember(content) { content.cells() },
            key = { it.title?.key ?: "loading-${it.place}" },
            cardSize = remember(content) { content.titles.gridShape() },
            focusId = name,
            contentPadding = PaddingValues(horizontal = DodoTheme.windowSizeClass.pageGutter, vertical = DodoDimens.spacing.s),
            modifier = Modifier.weight(1f).testTag("$name-grid"),
            state = state,
            initialFocus = initialFocus,
            header = header,
        ) { cell, artwork ->
            val shown = cell.title
            if (shown == null) {
                DodoGridCardSkeleton(artwork, Modifier.testTag("$name-skeleton"))
            } else {
                TitleCard(
                    title = shown,
                    inMyList = shown.key in inMyList,
                    onOpen = onOpen,
                    onToggleMyList = onToggleMyList,
                    artwork = shown.gridArtwork(artwork),
                    modifier = Modifier.testTag("$name-${shown.id}"),
                )
            }
        }
        if (content.titles.isNotEmpty() && content.hasFailed) {
            DodoNotice(
                text = stringResource(Res.string.state_failed_title),
                onRetry = onRetry,
                modifier = Modifier.padding(horizontal = DodoTheme.windowSizeClass.pageGutter).testTag("$name-failed"),
            )
        }
    }
}

/** Why there are no cards: it failed, which offers to try again, or [emptyText]. */
@Composable
internal fun CatalogMessage(
    hasFailed: Boolean,
    emptyText: String,
    onRetry: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
) {
    Box(modifier, contentAlignment = Alignment.Center) {
        if (hasFailed) {
            DodoMessageState(
                icon = Lucide.CloudOff,
                title = stringResource(Res.string.state_failed_title),
                isError = true,
                action = {
                    DodoButton(
                        text = stringResource(Res.string.common_try_again),
                        onClick = onRetry,
                        variant = DodoButtonVariant.Secondary,
                        icon = Lucide.RotateCcw,
                        modifier = Modifier.screenFocus("$tag-try-again", initial = true).testTag("$tag-try-again"),
                    )
                },
            )
        } else {
            DodoMessageState(icon = Lucide.Clapperboard, title = emptyText)
        }
    }
}

/** A title, or without one the place of a title that is on its way. */
private class CatalogCell(
    val title: ShownTitle?,
    val place: Int = 0,
)

private fun CatalogContent.cells(): List<CatalogCell> {
    val waiting =
        if (!isLoading) {
            0
        } else if (titles.isEmpty()) {
            PLACES_AT_START
        } else {
            PLACES_AT_END
        }
    return titles.map { CatalogCell(it) } + List(waiting) { CatalogCell(null, it) }
}

/** Asks for more before anybody gets to the end. */
@Composable
private fun EndNearEffect(
    grid: LazyGridState,
    content: CatalogContent,
    onEndNear: () -> Unit,
) {
    val current by rememberUpdatedState(onEndNear)
    val count = content.titles.size
    LaunchedEffect(grid, count, content.isLoading) {
        snapshotFlow {
            val seen = grid.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            count > 0 && seen >= count - TITLES_AHEAD
        }.collect { isNear -> if (isNear) current() }
    }
}

// Start values.
private const val PLACES_AT_START = 24
private const val PLACES_AT_END = 12

/** About three rows of a wide window. */
private const val TITLES_AHEAD = 24
