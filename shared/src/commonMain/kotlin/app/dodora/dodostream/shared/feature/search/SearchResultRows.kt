package app.dodora.dodostream.shared.feature.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import app.dodora.dodostream.core.designsystem.component.DodoButton
import app.dodora.dodostream.core.designsystem.component.DodoButtonVariant
import app.dodora.dodostream.core.designsystem.component.DodoLoadingFade
import app.dodora.dodostream.core.designsystem.component.DodoMediaRail
import app.dodora.dodostream.core.designsystem.component.DodoMediaRailSkeleton
import app.dodora.dodostream.core.designsystem.component.DodoMessageState
import app.dodora.dodostream.core.designsystem.component.DodoNotice
import app.dodora.dodostream.core.designsystem.component.MediaCardSize
import app.dodora.dodostream.core.designsystem.component.dpSize
import app.dodora.dodostream.core.designsystem.focus.screenFocus
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.addons_install
import app.dodora.dodostream.core.designsystem.resources.collection_nested
import app.dodora.dodostream.core.designsystem.resources.common_try_again
import app.dodora.dodostream.core.designsystem.resources.search_no_addon
import app.dodora.dodostream.core.designsystem.resources.search_nothing
import app.dodora.dodostream.core.designsystem.resources.search_silent
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.shared.title.TitleCard
import app.dodora.dodostream.shared.title.cardSize
import app.dodora.dodostream.shared.title.pluralText
import com.composables.icons.lucide.Blocks
import com.composables.icons.lucide.CloudOff
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Plus
import com.composables.icons.lucide.RotateCcw
import com.composables.icons.lucide.Search
import org.jetbrains.compose.resources.stringResource

/** What the add-ons have found: one row for each kind of title, in a fixed order. */
@Composable
internal fun SearchResultRows(
    results: SearchResults,
    inMyList: Set<String>,
    actions: SearchActions,
    contentPadding: PaddingValues,
) {
    when {
        results.hasNobodyToAsk -> NobodyToAsk(actions, contentPadding)

        results.isDone && results.groups.isEmpty() -> NothingFound(results, actions, contentPadding)

        // Every search starts at the top.
        else -> key(results.text) { ResultRails(results, inMyList, actions, contentPadding) }
    }
}

@Composable
private fun ResultRails(
    results: SearchResults,
    inMyList: Set<String>,
    actions: SearchActions,
    contentPadding: PaddingValues,
) {
    val direction = LocalLayoutDirection.current
    val sides = PaddingValues(start = contentPadding.calculateStartPadding(direction), end = contentPadding.calculateEndPadding(direction))
    LazyColumn(
        state = rememberLazyListState(),
        modifier = Modifier.fillMaxSize().testTag("search-results"),
        contentPadding = PaddingValues(top = contentPadding.calculateTopPadding(), bottom = contentPadding.calculateBottomPadding()),
        verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.s),
    ) {
        items(results.groups, key = { it.key }, contentType = { "group" }) { group ->
            DodoLoadingFade(
                isLoading = group.titles.isEmpty(),
                placeholder = { DodoMediaRailSkeleton(Modifier.testTag("search-waiting"), contentPadding = sides, captioned = true) },
                waits = false,
            ) { ResultRail(group, inMyList, actions, sides) }
        }
        if (results.silentAddons.isNotEmpty()) {
            item(key = "silent", contentType = "notice") { SilentNotice(results, actions, Modifier.padding(sides)) }
        }
    }
}

@Composable
private fun ResultRail(
    group: ResultGroup,
    inMyList: Set<String>,
    actions: SearchActions,
    contentPadding: PaddingValues,
) {
    val rowSize = if (group.isLandscape) MediaCardSize.Landscape else MediaCardSize.Poster
    DodoMediaRail(
        title = group.kind?.pluralText() ?: stringResource(Res.string.collection_nested),
        items = group.titles,
        key = { it.key },
        cardSize = rowSize,
        contentPadding = contentPadding,
        focusId = "search-${group.key}",
    ) { title ->
        val size = title.cardSize(rowSize)
        TitleCard(
            title = title,
            inMyList = title.key in inMyList,
            onOpen = actions.open,
            onToggleMyList = actions.toggleMyList,
            artwork = size.dpSize(),
            modifier = Modifier.testTag("search-result-${title.id}"),
        )
    }
}

@Composable
private fun SilentNotice(
    results: SearchResults,
    actions: SearchActions,
    modifier: Modifier = Modifier,
) {
    DodoNotice(
        text = stringResource(Res.string.search_silent, results.silentAddons.joinToString(", ")),
        onRetry = actions.retry,
        modifier = modifier.testTag("search-silent"),
    )
}

/** Without an answer from anybody it would be wrong to say that there is nothing. */
@Composable
private fun NothingFound(
    results: SearchResults,
    actions: SearchActions,
    contentPadding: PaddingValues,
) = Message(contentPadding) {
    val silent = results.silentAddons
    DodoMessageState(
        icon = if (results.hasAnswer) Lucide.Search else Lucide.CloudOff,
        title =
            if (results.hasAnswer) {
                stringResource(Res.string.search_nothing, results.text)
            } else {
                stringResource(Res.string.search_silent, silent.joinToString(", "))
            },
        message =
            if (results.hasAnswer && silent.isNotEmpty()) {
                stringResource(Res.string.search_silent, silent.joinToString(", "))
            } else {
                null
            },
        isError = !results.hasAnswer,
        action =
            if (silent.isEmpty()) {
                null
            } else {
                {
                    DodoButton(
                        text = stringResource(Res.string.common_try_again),
                        onClick = actions.retry,
                        variant = DodoButtonVariant.Secondary,
                        icon = Lucide.RotateCcw,
                        modifier = Modifier.screenFocus("search-try-again").testTag("search-try-again"),
                    )
                }
            },
    )
}

@Composable
private fun NobodyToAsk(
    actions: SearchActions,
    contentPadding: PaddingValues,
) = Message(contentPadding) {
    DodoMessageState(
        icon = Lucide.Blocks,
        title = stringResource(Res.string.search_no_addon),
        action = {
            DodoButton(
                text = stringResource(Res.string.addons_install),
                onClick = actions.installAddon,
                icon = Lucide.Plus,
                modifier = Modifier.screenFocus("search-install").testTag("search-install"),
            )
        },
    )
}

@Composable
private fun Message(
    contentPadding: PaddingValues,
    content: @Composable () -> Unit,
) {
    Box(Modifier.fillMaxSize().padding(contentPadding), contentAlignment = Alignment.Center) { content() }
}
