package app.dodora.dodostream.shared.feature.collection

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.dodora.dodostream.core.designsystem.component.DodoChipRow
import app.dodora.dodostream.core.designsystem.component.DodoPicturePage
import app.dodora.dodostream.core.designsystem.component.DodoStageTitle
import app.dodora.dodostream.core.designsystem.component.ProvideSkeletonPulse
import app.dodora.dodostream.core.designsystem.component.bleed
import app.dodora.dodostream.core.designsystem.focus.ProvideFocusScrollMargin
import app.dodora.dodostream.core.designsystem.focus.screenFocus
import app.dodora.dodostream.core.designsystem.focus.scrollsAsWhole
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.collection_empty
import app.dodora.dodostream.core.designsystem.resources.collection_nested
import app.dodora.dodostream.core.designsystem.resources.collection_not_installed
import app.dodora.dodostream.core.designsystem.resources.collection_part_empty
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import app.dodora.dodostream.core.model.CollectionLayout
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.rules.CollectionPart
import app.dodora.dodostream.shared.feature.catalog.CatalogContent
import app.dodora.dodostream.shared.feature.catalog.CatalogGrid
import app.dodora.dodostream.shared.feature.catalog.CatalogMessage
import app.dodora.dodostream.shared.feature.catalog.CatalogSource
import app.dodora.dodostream.shared.feature.catalog.CatalogViewModel
import app.dodora.dodostream.shared.navigation.CatalogRoute
import app.dodora.dodostream.shared.title.ShownTitle
import app.dodora.dodostream.shared.title.toShownTitle
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.currentKoinScope
import org.koin.core.parameter.parametersOf

/** The page of a collection: its parts as tabs over one grid or as rows, below what it says about itself. */
@Composable
internal fun CollectionPage(
    viewModel: CollectionViewModel,
    profile: ProfileId,
    onOpen: (ShownTitle) -> Unit,
    onShowAll: (CatalogRoute) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val inMyList by viewModel.inMyList.collectAsStateWithLifecycle()
    val title = state.title
    val parts = state.parts.parts
    val nested = remember(state.parts) { state.parts.nestedCollections.map { it.toShownTitle() }.distinctBy { it.key } }
    val cards = CardActions(inMyList, onOpen, viewModel::toggleMyList)
    val picture =
        DodoStageTitle(
            id = title.key,
            name = title.name,
            backdropUrl = title.backdropUrl,
            posterUrl = title.posterUrl,
            logoUrl = title.logoUrl,
            description = title.description,
            isComplete = state.status != CollectionStatus.Loading,
        )
    val gutter = DodoTheme.windowSizeClass.pageGutter
    val gap = if (title.backdropUrl == null) DodoDimens.spacing.xs else DodoDimens.spacing.m
    ProvideFocusScrollMargin {
        ProvideSkeletonPulse {
            val rows = state.parts.layout == CollectionLayout.Rows && (parts.isNotEmpty() || nested.isNotEmpty())
            if (rows) {
                val list = rememberLazyListState()
                DodoPicturePage(picture, list, onBack, "collection", modifier.testTag("collection")) { head ->
                    CollectionRows(list, parts, nested, profile, title.key, cards, onShowAll) {
                        Box(Modifier.padding(horizontal = gutter)) { head(Modifier) }
                    }
                }
            } else {
                var selectedTab by rememberSaveable(title.key) { mutableIntStateOf(0) }
                if (selectedTab !in parts.indices) selectedTab = 0
                val part = parts.getOrNull(selectedTab)
                val catalog = part?.let { catalogViewModel(it, profile, title.key) }
                // Keyed, so that a tab never shows for a frame what the last one had.
                val partState = key(catalog) { catalog?.state?.collectAsStateWithLifecycle()?.value }
                val grid = rememberLazyGridState()
                val content =
                    when {
                        state.status == CollectionStatus.Loading -> CatalogContent()
                        else -> partState?.content ?: CatalogContent(isLoading = false)
                    }
                DodoPicturePage(picture, grid, onBack, "collection", modifier.testTag("collection")) { head ->
                    CatalogGrid(
                        content = content,
                        inMyList = inMyList,
                        name = "collection",
                        onEndNear = { catalog?.onEndNear() },
                        onRetry = { catalog?.retry() },
                        onOpen = onOpen,
                        onToggleMyList = viewModel::toggleMyList,
                        state = grid,
                        initialFocus = nested.isEmpty(),
                    ) {
                        val hasNoCards = content.titles.isEmpty() && !content.isLoading
                        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                            // The row pushes the cards out of a low window. So it has the first focus, and the head stays with it.
                            Column(Modifier.scrollsAsWhole(atStart = true), verticalArrangement = Arrangement.spacedBy(gap)) {
                                // Without cards, chips or "Try again" the way back is all there is to focus.
                                head(Modifier.screenFocus("collection-back", initial = hasNoCards && parts.size < 2 && !content.hasFailed))
                                if (nested.isNotEmpty()) {
                                    TitleRow(
                                        title = stringResource(Res.string.collection_nested),
                                        titles = nested,
                                        focusId = "collection-nested",
                                        cards = cards,
                                        initialFocus = true,
                                        modifier = Modifier.bleed(gutter).testTag("collection-nested"),
                                    )
                                }
                            }
                            if (parts.size > 1) {
                                DodoChipRow(
                                    options = parts.map { it.label() },
                                    selectedIndex = selectedTab,
                                    onSelectedIndexChange = { selectedTab = it },
                                    modifier =
                                        Modifier
                                            .bleed(gutter)
                                            .screenFocus("collection-tabs", initial = hasNoCards && !content.hasFailed)
                                            .testTag("collection-tabs"),
                                    contentPadding = PaddingValues(horizontal = gutter),
                                )
                            }
                            if (hasNoCards && (part != null || nested.isEmpty())) {
                                CollectionMessage(state.status, part != null, content.hasFailed) {
                                    if (state.status == CollectionStatus.Ready) catalog?.retry() else viewModel.retry()
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** What every card of the page can do. */
internal class CardActions(
    val inMyList: Set<String>,
    val open: (ShownTitle) -> Unit,
    val toggleMyList: (ShownTitle) -> Unit,
)

@Composable
private fun CollectionMessage(
    status: CollectionStatus,
    hasPart: Boolean,
    partFailed: Boolean,
    onRetry: () -> Unit,
) {
    val (tag, text) =
        when {
            status == CollectionStatus.NotInstalled -> "collection-not-installed" to Res.string.collection_not_installed
            status == CollectionStatus.Ready && hasPart -> "collection-part-empty" to Res.string.collection_part_empty
            else -> "collection-empty" to Res.string.collection_empty
        }
    CatalogMessage(
        hasFailed = status == CollectionStatus.Failed || partFailed,
        emptyText = stringResource(text),
        onRetry = onRetry,
        tag = "collection",
        modifier = Modifier.fillMaxWidth().padding(top = DodoDimens.spacing.xl).testTag(tag),
    )
}

/** The pages of [part], also of one whose titles came with the collection. */
@Composable
internal fun catalogViewModel(
    part: CollectionPart,
    profile: ProfileId,
    collectionKey: String,
): CatalogViewModel {
    val source = remember(part) { part.catalogSource() }
    val koin = currentKoinScope()
    return viewModel(key = "collection-$collectionKey-${source.hashCode()}") {
        koin.get<CatalogViewModel> { parametersOf(profile, source) }
    }
}

internal fun CollectionPart.catalogSource(): CatalogSource =
    when (this) {
        is CollectionPart.Items -> CatalogSource.Fixed(items.map { it.toShownTitle() }.distinctBy { it.key })
        is CollectionPart.Source -> CatalogSource.Part(source.addonId, source.type, source.catalogId, source.genre)
    }

internal fun CollectionPart.label(): String = listOfNotNull(name, kind).joinToString(" · ")
