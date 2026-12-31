package app.dodora.dodostream.shared.feature.collection

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.dodora.dodostream.core.designsystem.component.DodoGridCardSkeleton
import app.dodora.dodostream.core.designsystem.component.DodoMediaRail
import app.dodora.dodostream.core.designsystem.component.DodoNotice
import app.dodora.dodostream.core.designsystem.component.DodoSectionHeader
import app.dodora.dodostream.core.designsystem.component.MediaCardSize
import app.dodora.dodostream.core.designsystem.component.dpSize
import app.dodora.dodostream.core.designsystem.focus.screenFocus
import app.dodora.dodostream.core.designsystem.focus.scrollsAsWhole
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.collection_nested
import app.dodora.dodostream.core.designsystem.resources.collection_part_empty
import app.dodora.dodostream.core.designsystem.resources.state_failed_title
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.rules.CollectionPart
import app.dodora.dodostream.shared.navigation.CatalogRoute
import app.dodora.dodostream.shared.title.ShownTitle
import app.dodora.dodostream.shared.title.TitleCard
import app.dodora.dodostream.shared.title.cardSize
import app.dodora.dodostream.shared.title.isLandscapeRow
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun CollectionRows(
    list: LazyListState,
    parts: List<CollectionPart>,
    nested: List<ShownTitle>,
    profile: ProfileId,
    collectionKey: String,
    cards: CardActions,
    onShowAll: (CatalogRoute) -> Unit,
    head: @Composable () -> Unit,
) {
    // The first row that has something: an empty one passes the first focus on.
    var firstRow by remember(parts) { mutableIntStateOf(0) }
    val row: @Composable (Int) -> Unit = { index ->
        CollectionRow(parts[index], index, profile, collectionKey, cards, onShowAll, nested.isEmpty() && index == firstRow) {
            if (index == firstRow) firstRow++
        }
    }
    // The head and the row below it stay together, so that the first card has focus with the head still in view.
    val withHead = if (nested.isEmpty()) 1 else 0
    LazyColumn(
        state = list,
        modifier = Modifier.fillMaxSize().focusRestorer().testTag("collection-rows"),
        contentPadding = PaddingValues(vertical = DodoDimens.spacing.s),
        verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.m),
    ) {
        item(key = "head") {
            Column(Modifier.scrollsAsWhole(atStart = true), verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.m)) {
                head()
                if (nested.isNotEmpty()) {
                    TitleRow(
                        title = stringResource(Res.string.collection_nested),
                        titles = nested,
                        focusId = "collection-nested",
                        cards = cards,
                        initialFocus = true,
                        modifier = Modifier.testTag("collection-nested"),
                    )
                } else if (parts.isNotEmpty()) {
                    row(0)
                }
            }
        }
        items(parts.size - withHead, key = { "${it + withHead}-${parts[it + withHead].label()}" }) { row(it + withHead) }
    }
}

/** One part as a row, which names itself also without cards. [onEmpty] says that it has none to offer. */
@Composable
private fun CollectionRow(
    part: CollectionPart,
    index: Int,
    profile: ProfileId,
    collectionKey: String,
    cards: CardActions,
    onShowAll: (CatalogRoute) -> Unit,
    initialFocus: Boolean,
    onEmpty: () -> Unit,
) {
    val catalog = catalogViewModel(part, profile, collectionKey)
    val passOn by rememberUpdatedState(onEmpty)
    val state by catalog.state.collectAsStateWithLifecycle()
    val content = state.content
    val focusId = "collection-row-$index"
    val hasNone = content.titles.isEmpty()
    if (hasNone && !content.isLoading) {
        if (!content.hasFailed) LaunchedEffect(Unit) { passOn() }
        Column(Modifier.fillMaxWidth().testTag(focusId)) {
            val margin = Modifier.padding(horizontal = DodoTheme.windowSizeClass.pageGutter)
            DodoSectionHeader(part.label(), margin)
            if (content.hasFailed) {
                DodoNotice(
                    text = stringResource(Res.string.state_failed_title),
                    onRetry = catalog::retry,
                    modifier = margin.screenFocus("$focusId-failed", initial = initialFocus),
                )
            } else {
                DodoNotice(text = stringResource(Res.string.collection_part_empty), modifier = margin)
            }
        }
    } else {
        val more = content.titles.size > ROW_CARDS || (state.hasPages && content.next != null)
        TitleRow(
            title = part.label(),
            titles = content.titles.take(ROW_CARDS),
            focusId = focusId,
            cards = cards,
            initialFocus = initialFocus,
            modifier = Modifier.testTag(if (hasNone) "$focusId-loading" else focusId),
            onShowAll = { onShowAll(CatalogRoute(part.label(), part.catalogSource())) }.takeIf { more },
        )
    }
}

/** A row of cards with one shape. Without titles they are on their way. */
@Composable
internal fun TitleRow(
    title: String,
    titles: List<ShownTitle>,
    focusId: String,
    cards: CardActions,
    initialFocus: Boolean,
    modifier: Modifier = Modifier,
    onShowAll: (() -> Unit)? = null,
) {
    val size = if (titles.isLandscapeRow()) MediaCardSize.Landscape else MediaCardSize.Poster
    DodoMediaRail(
        title = title,
        items = titles.ifEmpty { List(PLACES) { it } },
        // Android saves the keys, so a place without a title needs one that it can save.
        key = { if (it is ShownTitle) it.key else it },
        cardSize = size,
        focusId = focusId.takeUnless { titles.isEmpty() },
        initialFocus = initialFocus,
        onShowAll = onShowAll,
        modifier = modifier,
    ) { shown ->
        if (shown !is ShownTitle) {
            DodoGridCardSkeleton(size.dpSize())
        } else {
            TitleCard(
                title = shown,
                inMyList = shown.key in cards.inMyList,
                onOpen = cards.open,
                onToggleMyList = cards.toggleMyList,
                artwork = shown.cardSize(size).dpSize(),
                modifier = Modifier.testTag("collection-${shown.id}"),
            )
        }
    }
}

private const val PLACES = 8
private const val ROW_CARDS = 20
