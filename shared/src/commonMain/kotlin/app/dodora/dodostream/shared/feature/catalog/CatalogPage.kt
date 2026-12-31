package app.dodora.dodostream.shared.feature.catalog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.dodora.dodostream.core.designsystem.component.DodoChipRow
import app.dodora.dodostream.core.designsystem.component.DodoTopBar
import app.dodora.dodostream.core.designsystem.component.ProvideSkeletonPulse
import app.dodora.dodostream.core.designsystem.component.bleed
import app.dodora.dodostream.core.designsystem.focus.ProvideFocusScrollMargin
import app.dodora.dodostream.core.designsystem.focus.screenFocus
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.catalog_all
import app.dodora.dodostream.core.designsystem.resources.catalog_empty
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import app.dodora.dodostream.shared.title.ShownTitle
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
    ProvideFocusScrollMargin {
        ProvideSkeletonPulse {
            Box(modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).testTag("catalog")) {
                CatalogGrid(
                    content = content,
                    inMyList = inMyList,
                    name = "catalog",
                    onEndNear = viewModel::onEndNear,
                    onRetry = viewModel::retry,
                    onOpen = onOpen,
                    onToggleMyList = viewModel::toggleMyList,
                ) { CatalogHeader(title, state, viewModel::choose, onBack) }
                if (content.titles.isEmpty() && !content.isLoading) {
                    CatalogMessage(
                        hasFailed = content.hasFailed,
                        emptyText = stringResource(Res.string.catalog_empty),
                        onRetry = viewModel::retry,
                        tag = "catalog",
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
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
