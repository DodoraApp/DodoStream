package app.dodora.dodostream.shared.feature.streams

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.dodora.dodostream.core.designsystem.component.DodoBadgeTone
import app.dodora.dodostream.core.designsystem.component.DodoButton
import app.dodora.dodostream.core.designsystem.component.DodoFilterChip
import app.dodora.dodostream.core.designsystem.component.DodoMessageState
import app.dodora.dodostream.core.designsystem.component.DodoNotice
import app.dodora.dodostream.core.designsystem.component.DodoStreamRow
import app.dodora.dodostream.core.designsystem.component.DodoStreamRowSkeleton
import app.dodora.dodostream.core.designsystem.component.DodoText
import app.dodora.dodostream.core.designsystem.component.ProvideSkeletonPulse
import app.dodora.dodostream.core.designsystem.component.SectionLabel
import app.dodora.dodostream.core.designsystem.component.fadesInPlace
import app.dodora.dodostream.core.designsystem.focus.ProvideFocusScrollMargin
import app.dodora.dodostream.core.designsystem.focus.rememberListFocus
import app.dodora.dodostream.core.designsystem.focus.screenFocus
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.addons_install
import app.dodora.dodostream.core.designsystem.resources.addons_no_browser
import app.dodora.dodostream.core.designsystem.resources.addons_title
import app.dodora.dodostream.core.designsystem.resources.download_cannot
import app.dodora.dodostream.core.designsystem.resources.home_silent
import app.dodora.dodostream.core.designsystem.resources.streams_addon
import app.dodora.dodostream.core.designsystem.resources.streams_all
import app.dodora.dodostream.core.designsystem.resources.streams_clear_filters
import app.dodora.dodostream.core.designsystem.resources.streams_external
import app.dodora.dodostream.core.designsystem.resources.streams_failed
import app.dodora.dodostream.core.designsystem.resources.streams_filtered
import app.dodora.dodostream.core.designsystem.resources.streams_guest_stars
import app.dodora.dodostream.core.designsystem.resources.streams_last_used
import app.dodora.dodostream.core.designsystem.resources.streams_no_addon
import app.dodora.dodostream.core.designsystem.resources.streams_no_stream_addon
import app.dodora.dodostream.core.designsystem.resources.streams_none
import app.dodora.dodostream.core.designsystem.resources.streams_not_specified
import app.dodora.dodostream.core.designsystem.resources.streams_p2p_hidden
import app.dodora.dodostream.core.designsystem.resources.streams_resolution
import app.dodora.dodostream.core.designsystem.resources.streams_size
import app.dodora.dodostream.core.designsystem.resources.streams_unsupported
import app.dodora.dodostream.core.designsystem.resources.streams_up_to
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import app.dodora.dodostream.core.model.AddonId
import app.dodora.dodostream.core.model.download.isPlaylist
import app.dodora.dodostream.core.model.streams.GIGABYTE
import app.dodora.dodostream.core.model.streams.ListedStream
import app.dodora.dodostream.core.model.streams.StreamFilter
import app.dodora.dodostream.shared.message.AppMessage
import app.dodora.dodostream.shared.message.AppMessages
import app.dodora.dodostream.shared.title.PlayTarget
import app.dodora.dodostream.shared.title.episodeText
import com.composables.icons.lucide.ExternalLink
import com.composables.icons.lucide.ListFilter
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.SearchX
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/** The content of the panel with every stream of one video, in the order and with the text of the add-ons. */
@Composable
internal fun StreamsPanel(
    viewModel: StreamsViewModel,
    onChoose: (ListedStream) -> Unit,
    onOpenAddons: () -> Unit,
    modifier: Modifier = Modifier,
    /** Then only one file can be chosen, no playlist and no other app. */
    isForDownload: Boolean = false,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val messages = koinInject<AppMessages>()
    val browser = LocalUriHandler.current
    val choose: (ListedStream) -> Unit = { listed ->
        val address = listed.externalAddress
        val link = listed.option.link
        when {
            isForDownload && (link == null || link.isPlaylist) -> {
                messages.show(AppMessage(Res.string.download_cannot))
            }

            link != null -> {
                onChoose(listed)
            }

            address != null -> {
                try {
                    browser.openUri(address)
                } catch (_: IllegalArgumentException) {
                    messages.show(AppMessage(Res.string.addons_no_browser, isError = true))
                }
            }

            else -> {
                messages.show(AppMessage(Res.string.streams_unsupported))
            }
        }
    }
    ProvideFocusScrollMargin {
        Column(modifier.fillMaxWidth().testTag("streams")) {
            Heading(viewModel.target)
            if (!state.choices.isEmpty) Filters(state, viewModel::setFilter)
            val entries = state.entries ?: return@Column
            if (entries.isEmpty()) {
                NothingThere(state, onClear = { viewModel.setFilter(StreamFilter(sort = state.filter.sort)) }, onOpenAddons = onOpenAddons)
            } else {
                StreamList(entries, state.lastUsed, choose, onRetry = viewModel::retry)
            }
        }
    }
}

@Composable
private fun Heading(target: PlayTarget) {
    Column(Modifier.padding(start = DodoDimens.spacing.l, end = DodoDimens.spacing.l, bottom = DodoDimens.spacing.m)) {
        DodoText(text = target.title.name, style = DodoTheme.typography.title, maxLines = 1)
        val episode = target.episodeText() ?: return@Column
        DodoText(text = episode, style = DodoTheme.typography.bodySmall, color = DodoTheme.colors.onSurfaceVariant, maxLines = 1)
        val guests = target.guestStars.ifEmpty { return@Column }
        DodoText(
            text = pluralStringResource(Res.plurals.streams_guest_stars, guests.size, guests.joinToString(", ")),
            style = DodoTheme.typography.bodySmall,
            color = DodoTheme.colors.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

@Composable
private fun Filters(
    state: StreamsState,
    onChange: (StreamFilter) -> Unit,
) {
    val filter = state.filter
    val choices = state.choices
    val all = stringResource(Res.string.streams_all)
    Row(
        Modifier
            .horizontalScroll(rememberScrollState())
            .padding(start = DodoDimens.spacing.l, end = DodoDimens.spacing.l, bottom = DodoDimens.spacing.m)
            .testTag("streams-filters"),
        horizontalArrangement = Arrangement.spacedBy(DodoDimens.components.controlGap),
    ) {
        if (choices.resolutions.isNotEmpty()) {
            DodoFilterChip(
                name = stringResource(Res.string.streams_resolution),
                options = listOf(all) + choices.resolutions.map(::resolutionName),
                selectedIndex = choices.resolutions.indexOf(filter.resolution) + 1,
                onSelectedIndexChange = { onChange(filter.copy(resolution = choices.resolutions.getOrNull(it - 1))) },
                modifier = Modifier.screenFocus("filter-resolution").testTag("streams-filter-resolution"),
            )
        }
        if (choices.maxBytes.isNotEmpty()) {
            DodoFilterChip(
                name = stringResource(Res.string.streams_size),
                options = listOf(all) + choices.maxBytes.map { stringResource(Res.string.streams_up_to, (it / GIGABYTE).toInt()) },
                selectedIndex = choices.maxBytes.indexOf(filter.maxBytes) + 1,
                onSelectedIndexChange = { onChange(filter.copy(maxBytes = choices.maxBytes.getOrNull(it - 1))) },
                modifier = Modifier.screenFocus("filter-size").testTag("streams-filter-size"),
            )
        }
        if (choices.addons.isNotEmpty()) {
            DodoFilterChip(
                name = stringResource(Res.string.streams_addon),
                options = listOf(all) + choices.addons.map { state.addonNames[it].orEmpty() },
                selectedIndex = choices.addons.indexOf(filter.addon) + 1,
                onSelectedIndexChange = { onChange(filter.copy(addon = choices.addons.getOrNull(it - 1))) },
                modifier = Modifier.screenFocus("filter-addon").testTag("streams-filter-addon"),
            )
        }
    }
}

private fun resolutionName(lines: Int) = if (lines == ULTRA_HD) "4K" else "${lines}p"

@Composable
private fun StreamList(
    entries: List<StreamsEntry>,
    lastUsed: String?,
    onChoose: (ListedStream) -> Unit,
    onRetry: (AddonId) -> Unit,
) {
    val list = rememberLazyListState()
    val focus = rememberListFocus("streams", entries.map { it.key }, list)
    // Decided once: what arrives later must not move anybody.
    var start by rememberSaveable { mutableStateOf<String?>(null) }
    if (start ==
        null
    ) {
        start =
            entries
                .filterIsInstance<StreamsEntry.Item>()
                .let { items ->
                    items.find { it.key == lastUsed } ?: items.find { !it.hasFailed }
                        ?: items.firstOrNull()
                }?.key
    }
    LaunchedEffect(start) {
        val index = entries.indexOfFirst { it.key == start }
        if (index > 1) list.scrollToItem(index - 1)
    }
    ProvideSkeletonPulse {
        LazyColumn(
            state = list,
            contentPadding = PaddingValues(start = DodoDimens.spacing.l, end = DodoDimens.spacing.l, bottom = DodoDimens.spacing.l),
            verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.s),
            modifier = Modifier.testTag("streams-list"),
        ) {
            itemsIndexed(entries, key = { _, entry -> entry.key }, contentType = { _, entry -> entry::class }) { index, entry ->
                val target = focus.item(index, initial = entry.key == start)
                when (entry) {
                    is StreamsEntry.Heading -> {
                        SectionLabel(entry.name, if (index == 0) Modifier else Modifier.padding(top = DodoDimens.spacing.m))
                    }

                    is StreamsEntry.NotSpecified -> {
                        SectionLabel(stringResource(Res.string.streams_not_specified), Modifier.padding(top = DodoDimens.spacing.s))
                    }

                    is StreamsEntry.Loading -> {
                        DodoStreamRowSkeleton(Modifier.fadesInPlace(this).testTag("streams-${entry.key}"))
                    }

                    is StreamsEntry.Failed -> {
                        DodoNotice(
                            text = stringResource(Res.string.home_silent, entry.name),
                            onRetry = { onRetry(entry.addon) },
                            modifier = Modifier.testTag("streams-${entry.key}"),
                        )
                    }

                    is StreamsEntry.P2p -> {
                        DodoNotice(
                            text = pluralStringResource(Res.plurals.streams_p2p_hidden, entry.count, entry.count),
                            error = true,
                            modifier = Modifier.testTag("streams-${entry.key}"),
                        )
                    }

                    is StreamsEntry.Item -> {
                        StreamRow(entry, onChoose, Modifier.fadesInPlace(this).then(target).testTag("streams-item-$index"))
                    }
                }
            }
        }
    }
}

@Composable
private fun StreamRow(
    entry: StreamsEntry.Item,
    onChoose: (ListedStream) -> Unit,
    modifier: Modifier = Modifier,
) {
    val stream = entry.listed.stream
    val name = stream.name.lines()
    val text = listOf(stream.title.lines(), stream.description.lines()).filter { it.isNotEmpty() }.distinct()
    DodoStreamRow(
        name = name.ifEmpty { text.firstOrNull() ?: stream.behaviorHints?.filename.orEmpty() },
        text = text.drop(if (name.isEmpty()) 1 else 0).joinToString("\n").ifEmpty { null },
        onClick = { onChoose(entry.listed) },
        badge =
            when {
                entry.hasFailed -> stringResource(Res.string.streams_failed)
                entry.isLastUsed -> stringResource(Res.string.streams_last_used)
                else -> null
            },
        badgeTone = if (entry.hasFailed) DodoBadgeTone.Neutral else DodoBadgeTone.Accent,
        icon = if (entry.listed.externalAddress != null) Lucide.ExternalLink else null,
        iconDescription = stringResource(Res.string.streams_external),
        modifier = modifier,
    )
}

/** Add-ons lay out their text with line breaks. Only empty lines go. */
private fun String?.lines(): String =
    orEmpty()
        .lineSequence()
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .joinToString("\n")

@Composable
private fun NothingThere(
    state: StreamsState,
    onClear: () -> Unit,
    onOpenAddons: () -> Unit,
) {
    val hasNoAddon = state.addonNames.isEmpty()
    val title =
        when {
            state.isFilteredOut -> Res.string.streams_filtered
            !state.hasStreamAddon -> Res.string.streams_no_stream_addon
            hasNoAddon -> Res.string.streams_no_addon
            else -> Res.string.streams_none
        }
    Box(Modifier.fillMaxWidth().padding(DodoDimens.spacing.l), contentAlignment = Alignment.Center) {
        DodoMessageState(
            icon = if (state.isFilteredOut) Lucide.ListFilter else Lucide.SearchX,
            title = stringResource(title),
            action = {
                DodoButton(
                    text =
                        stringResource(
                            when {
                                state.isFilteredOut -> Res.string.streams_clear_filters
                                !state.hasStreamAddon -> Res.string.addons_install
                                else -> Res.string.addons_title
                            },
                        ),
                    onClick = if (state.isFilteredOut) onClear else onOpenAddons,
                    modifier = Modifier.screenFocus("nothing", initial = true).testTag("streams-nothing"),
                )
            },
        )
    }
}

private const val ULTRA_HD = 2160
