package app.dodora.dodostream.shared.feature.catalog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.dodora.dodostream.core.designsystem.component.DodoButton
import app.dodora.dodostream.core.designsystem.component.DodoButtonVariant
import app.dodora.dodostream.core.designsystem.component.DodoChipRow
import app.dodora.dodostream.core.designsystem.component.DodoGridCardSkeleton
import app.dodora.dodostream.core.designsystem.component.DodoMediaGrid
import app.dodora.dodostream.core.designsystem.component.DodoMessageState
import app.dodora.dodostream.core.designsystem.component.DodoNotice
import app.dodora.dodostream.core.designsystem.component.DodoTopBar
import app.dodora.dodostream.core.designsystem.component.ProvideSkeletonPulse
import app.dodora.dodostream.core.designsystem.component.bleed
import app.dodora.dodostream.core.designsystem.focus.ProvideFocusScrollMargin
import app.dodora.dodostream.core.designsystem.focus.screenFocus
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.catalog_all
import app.dodora.dodostream.core.designsystem.resources.catalog_empty
import app.dodora.dodostream.core.designsystem.resources.common_try_again
import app.dodora.dodostream.core.designsystem.resources.state_failed_title
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import app.dodora.dodostream.shared.title.ShownTitle
import app.dodora.dodostream.shared.title.TitleCard
import com.composables.icons.lucide.Clapperboard
import com.composables.icons.lucide.CloudOff
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.RotateCcw
import org.jetbrains.compose.resources.stringResource

/** Everything in one catalog of an add-on, with its genres to choose from. */
@Composable
internal fun CatalogPage(
    viewModel: CatalogViewModel,
    title: String,
    onOpen: (ShownTitle) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val inMyList by viewModel.inMyList.collectAsStateWithLifecycle()
    val content = state.content
    val grid = rememberLazyGridState()
    EndNearEffect(grid, content, viewModel::onEndNear)
    ProvideFocusScrollMargin {
        ProvideSkeletonPulse {
            Column(modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).testTag("catalog")) {
                Box(Modifier.weight(1f)) {
                    DodoMediaGrid(
                        items = remember(content) { content.cells() },
                        key = { it.title?.key ?: "loading-${it.place}" },
                        focusId = "catalog",
                        contentPadding =
                            PaddingValues(horizontal = DodoTheme.windowSizeClass.pageGutter, vertical = DodoDimens.spacing.s),
                        modifier = Modifier.testTag("catalog-grid"),
                        state = grid,
                        initialFocus = true,
                        header = { CatalogHeader(title, state, viewModel::choose, onBack) },
                    ) { cell, artwork ->
                        val shown = cell.title
                        if (shown == null) {
                            DodoGridCardSkeleton(artwork)
                        } else {
                            TitleCard(
                                title = shown,
                                inMyList = shown.key in inMyList,
                                onOpen = onOpen,
                                onToggleMyList = viewModel::toggleMyList,
                                artwork = artwork,
                                modifier = Modifier.testTag("catalog-${shown.id}"),
                            )
                        }
                    }
                    if (content.titles.isEmpty() && !content.isLoading) NothingToShow(content.hasFailed, viewModel::retry)
                }
                if (content.titles.isNotEmpty() && content.hasFailed) {
                    DodoNotice(
                        text = stringResource(Res.string.state_failed_title),
                        onRetry = viewModel::retry,
                        modifier = Modifier.padding(horizontal = DodoTheme.windowSizeClass.pageGutter).testTag("catalog-failed"),
                    )
                }
            }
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

@Composable
private fun CatalogHeader(
    title: String,
    state: CatalogState,
    onChoose: (Int?) -> Unit,
    onBack: () -> Unit,
) {
    val gutter = DodoTheme.windowSizeClass.pageGutter
    Column(verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.xs)) {
        DodoTopBar(title = title, onBack = onBack)
        if (state.genres.isNotEmpty()) {
            DodoChipRow(
                options = listOf(stringResource(Res.string.catalog_all)) + state.genres,
                selectedIndex = state.selected?.let { it + 1 } ?: 0,
                onSelectedIndexChange = { onChoose((it - 1).takeIf { index -> index >= 0 }) },
                // Without it the screen would take the focus back to the card that a new genre removed.
                modifier = Modifier.bleed(gutter).screenFocus("catalog-genres").testTag("catalog-genres"),
                contentPadding = PaddingValues(horizontal = gutter),
            )
        }
    }
}

@Composable
private fun NothingToShow(
    hasFailed: Boolean,
    onRetry: () -> Unit,
) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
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
                        modifier = Modifier.screenFocus("catalog-try-again", initial = true).testTag("catalog-try-again"),
                    )
                },
            )
        } else {
            DodoMessageState(icon = Lucide.Clapperboard, title = stringResource(Res.string.catalog_empty))
        }
    }
}

// Start values.
private const val PLACES_AT_START = 24
private const val PLACES_AT_END = 12

/** About three rows of a wide window. */
private const val TITLES_AHEAD = 24
