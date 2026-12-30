package app.dodora.dodostream.shared.feature.streams

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.dodora.dodostream.core.designsystem.component.DodoBadgeTone
import app.dodora.dodostream.core.designsystem.component.DodoButton
import app.dodora.dodostream.core.designsystem.component.DodoChip
import app.dodora.dodostream.core.designsystem.component.DodoFilterChip
import app.dodora.dodostream.core.designsystem.component.DodoMessageState
import app.dodora.dodostream.core.designsystem.component.DodoNotice
import app.dodora.dodostream.core.designsystem.component.DodoStreamRow
import app.dodora.dodostream.core.designsystem.component.DodoStreamRowSkeleton
import app.dodora.dodostream.core.designsystem.component.DodoText
import app.dodora.dodostream.core.designsystem.component.ProvideSkeletonPulse
import app.dodora.dodostream.core.designsystem.component.SectionLabel
import app.dodora.dodostream.core.designsystem.component.StayAtTop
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
import app.dodora.dodostream.core.designsystem.resources.streams_age
import app.dodora.dodostream.core.designsystem.resources.streams_age_month
import app.dodora.dodostream.core.designsystem.resources.streams_age_week
import app.dodora.dodostream.core.designsystem.resources.streams_age_year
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
import app.dodora.dodostream.core.designsystem.resources.streams_order
import app.dodora.dodostream.core.designsystem.resources.streams_order_largest
import app.dodora.dodostream.core.designsystem.resources.streams_order_newest
import app.dodora.dodostream.core.designsystem.resources.streams_order_sent
import app.dodora.dodostream.core.designsystem.resources.streams_order_smallest
import app.dodora.dodostream.core.designsystem.resources.streams_p2p_hidden
import app.dodora.dodostream.core.designsystem.resources.streams_rate
import app.dodora.dodostream.core.designsystem.resources.streams_ready
import app.dodora.dodostream.core.designsystem.resources.streams_resolution
import app.dodora.dodostream.core.designsystem.resources.streams_service
import app.dodora.dodostream.core.designsystem.resources.streams_size
import app.dodora.dodostream.core.designsystem.resources.streams_source
import app.dodora.dodostream.core.designsystem.resources.streams_unsupported
import app.dodora.dodostream.core.designsystem.resources.streams_up_to
import app.dodora.dodostream.core.designsystem.resources.streams_up_to_rate
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import app.dodora.dodostream.core.model.AddonId
import app.dodora.dodostream.core.model.download.isPlaylist
import app.dodora.dodostream.core.model.streams.GIGABYTE
import app.dodora.dodostream.core.model.streams.ListedStream
import app.dodora.dodostream.core.model.streams.StreamFilter
import app.dodora.dodostream.core.model.streams.StreamSort
import app.dodora.dodostream.shared.message.AppMessage
import app.dodora.dodostream.shared.message.AppMessages
import app.dodora.dodostream.shared.title.PlayTarget
import app.dodora.dodostream.shared.title.episodeText
import com.composables.icons.lucide.ExternalLink
import com.composables.icons.lucide.ListFilter
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.SearchX
import com.composables.icons.lucide.X
import org.jetbrains.compose.resources.StringResource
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

/**
 * The chips for what tells the streams at hand apart. They are a list, so that focus moves to a neighbour when a chip
 * leaves, as "Clear filters" does.
 */
@Composable
private fun Filters(
    state: StreamsState,
    onChange: (StreamFilter) -> Unit,
) {
    val filter = state.filter
    val choices = state.choices
    val chips =
        buildList<Pair<String, @Composable (Modifier) -> Unit>> {
            if (choices.sorts.isNotEmpty()) {
                add(
                    "sort" to { modifier ->
                        ChoiceChip(
                            name = Res.string.streams_order,
                            values = choices.sorts - StreamSort.AsSent,
                            chosen = filter.sort,
                            onChoose = { onChange(filter.copy(sort = it ?: StreamSort.AsSent)) },
                            modifier = modifier,
                            first = Res.string.streams_order_sent,
                        ) { stringResource(sortName(it)) }
                    },
                )
            }
            if (choices.readyOnly) {
                add(
                    "ready" to { modifier ->
                        DodoChip(
                            text = stringResource(Res.string.streams_ready),
                            selected = filter.readyOnly,
                            onClick = { onChange(filter.copy(readyOnly = !filter.readyOnly)) },
                            modifier = modifier,
                        )
                    },
                )
            }
            if (choices.resolutions.isNotEmpty()) {
                add(
                    "resolution" to { modifier ->
                        ChoiceChip(
                            name = Res.string.streams_resolution,
                            values = choices.resolutions,
                            chosen = filter.resolution,
                            onChoose = { onChange(filter.copy(resolution = it)) },
                            modifier = modifier,
                        ) { resolutionName(it) }
                    },
                )
            }
            if (choices.maxBytes.isNotEmpty()) {
                add(
                    "size" to { modifier ->
                        ChoiceChip(
                            name = Res.string.streams_size,
                            values = choices.maxBytes,
                            chosen = filter.maxBytes,
                            onChoose = { onChange(filter.copy(maxBytes = it)) },
                            modifier = modifier,
                        ) { stringResource(Res.string.streams_up_to, (it / GIGABYTE).toInt()) }
                    },
                )
            }
            if (choices.addons.isNotEmpty()) {
                add(
                    "addon" to { modifier ->
                        ChoiceChip(
                            name = Res.string.streams_addon,
                            values = choices.addons,
                            chosen = filter.addon,
                            onChoose = { onChange(filter.copy(addon = it)) },
                            modifier = modifier,
                        ) { state.addonNames[it].orEmpty() }
                    },
                )
            }
            if (choices.services.isNotEmpty()) {
                add(
                    "service" to { modifier ->
                        ChoiceChip(
                            name = Res.string.streams_service,
                            values = choices.services,
                            // The stored name may differ in case from the one of these streams.
                            chosen = choices.services.find { it.equals(filter.service, ignoreCase = true) },
                            onChoose = { onChange(filter.copy(service = it)) },
                            modifier = modifier,
                        ) { it }
                    },
                )
            }
            if (choices.sources.isNotEmpty()) {
                add(
                    "source" to { modifier ->
                        ChoiceChip(
                            name = Res.string.streams_source,
                            values = choices.sources,
                            chosen = choices.sources.find { it.equals(filter.source, ignoreCase = true) },
                            onChoose = { onChange(filter.copy(source = it)) },
                            modifier = modifier,
                        ) { it }
                    },
                )
            }
            if (choices.maxAgeDays.isNotEmpty()) {
                add(
                    "age" to { modifier ->
                        ChoiceChip(
                            name = Res.string.streams_age,
                            values = choices.maxAgeDays,
                            chosen = filter.maxAgeDays,
                            onChoose = { onChange(filter.copy(maxAgeDays = it)) },
                            modifier = modifier,
                        ) { stringResource(ageName(it)) }
                    },
                )
            }
            if (choices.maxBitsPerSecond.isNotEmpty()) {
                add(
                    "rate" to { modifier ->
                        ChoiceChip(
                            name = Res.string.streams_rate,
                            values = choices.maxBitsPerSecond,
                            chosen = filter.maxBitsPerSecond,
                            onChoose = { onChange(filter.copy(maxBitsPerSecond = it)) },
                            modifier = modifier,
                        ) { stringResource(Res.string.streams_up_to_rate, (it / MEGABIT).toInt()) }
                    },
                )
            }
            if (filter.isActive) {
                add(
                    "clear" to { modifier ->
                        DodoChip(
                            text = stringResource(Res.string.streams_clear_filters),
                            onClick = { onChange(StreamFilter(sort = filter.sort)) },
                            leadingIcon = Lucide.X,
                            modifier = modifier,
                        )
                    },
                )
            }
        }
    val list = rememberLazyListState()
    val focus = rememberListFocus("filters", chips.map { (id, _) -> "filter-$id" }, list)
    // Streams arrive one add-on after the other, and each may bring a chip that goes before the others.
    StayAtTop(chips.map { (id, _) -> id }, isAtTop = { !list.canScrollBackward }, toTop = { list.requestScrollToItem(0) })
    LazyRow(
        state = list,
        contentPadding = PaddingValues(start = DodoDimens.spacing.l, end = DodoDimens.spacing.l, bottom = DodoDimens.spacing.m),
        horizontalArrangement = Arrangement.spacedBy(DodoDimens.components.controlGap),
        modifier = Modifier.fillMaxWidth().focusRestorer().testTag("streams-filters"),
    ) {
        itemsIndexed(chips, key = { _, (id, _) -> id }) { index, (id, chip) ->
            chip(focus.item(index).testTag("streams-filter-$id"))
        }
    }
}

/** A chip with a menu: [first], which is the default, and one option for each of the [values]. */
@Composable
private fun <T> ChoiceChip(
    name: StringResource,
    values: List<T>,
    chosen: T?,
    onChoose: (T?) -> Unit,
    modifier: Modifier = Modifier,
    first: StringResource = Res.string.streams_all,
    label: @Composable (T) -> String,
) {
    DodoFilterChip(
        name = stringResource(name),
        options = listOf(stringResource(first)) + values.map { label(it) },
        selectedIndex = values.indexOf(chosen) + 1,
        onSelectedIndexChange = { onChoose(values.getOrNull(it - 1)) },
        modifier = modifier,
    )
}

private fun resolutionName(lines: Int) = if (lines == ULTRA_HD) "4K" else "${lines}p"

private fun sortName(sort: StreamSort) =
    when (sort) {
        StreamSort.AsSent -> Res.string.streams_order_sent
        StreamSort.Largest -> Res.string.streams_order_largest
        StreamSort.Smallest -> Res.string.streams_order_smallest
        StreamSort.Newest -> Res.string.streams_order_newest
    }

private fun ageName(days: Int) =
    when {
        days <= DAYS_OF_A_WEEK -> Res.string.streams_age_week
        days <= DAYS_OF_A_MONTH -> Res.string.streams_age_month
        else -> Res.string.streams_age_year
    }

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
private const val MEGABIT = 1_000_000L
private const val DAYS_OF_A_WEEK = 7
private const val DAYS_OF_A_MONTH = 30
