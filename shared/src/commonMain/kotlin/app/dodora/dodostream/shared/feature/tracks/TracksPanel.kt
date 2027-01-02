package app.dodora.dodostream.shared.feature.tracks

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import app.dodora.dodostream.core.designsystem.component.DodoBadge
import app.dodora.dodostream.core.designsystem.component.DodoIconButton
import app.dodora.dodostream.core.designsystem.component.DodoListItem
import app.dodora.dodostream.core.designsystem.component.DodoNotice
import app.dodora.dodostream.core.designsystem.component.DodoStreamRowSkeleton
import app.dodora.dodostream.core.designsystem.component.DodoText
import app.dodora.dodostream.core.designsystem.component.ProvideSkeletonPulse
import app.dodora.dodostream.core.designsystem.component.fadesInPlace
import app.dodora.dodostream.core.designsystem.focus.ProvideFocusScrollMargin
import app.dodora.dodostream.core.designsystem.focus.rememberListFocus
import app.dodora.dodostream.core.designsystem.focus.screenFocus
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.home_silent
import app.dodora.dodostream.core.designsystem.resources.tracks_audio
import app.dodora.dodostream.core.designsystem.resources.tracks_earlier
import app.dodora.dodostream.core.designsystem.resources.tracks_earlier_by
import app.dodora.dodostream.core.designsystem.resources.tracks_failed
import app.dodora.dodostream.core.designsystem.resources.tracks_forced
import app.dodora.dodostream.core.designsystem.resources.tracks_hard_of_hearing
import app.dodora.dodostream.core.designsystem.resources.tracks_in_video
import app.dodora.dodostream.core.designsystem.resources.tracks_later
import app.dodora.dodostream.core.designsystem.resources.tracks_later_by
import app.dodora.dodostream.core.designsystem.resources.tracks_mono
import app.dodora.dodostream.core.designsystem.resources.tracks_more
import app.dodora.dodostream.core.designsystem.resources.tracks_off
import app.dodora.dodostream.core.designsystem.resources.tracks_seconds
import app.dodora.dodostream.core.designsystem.resources.tracks_stereo
import app.dodora.dodostream.core.designsystem.resources.tracks_subtitles
import app.dodora.dodostream.core.designsystem.resources.tracks_timing
import app.dodora.dodostream.core.designsystem.resources.tracks_unknown
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import app.dodora.dodostream.core.model.AddonId
import app.dodora.dodostream.core.model.tracks.AudioTrack
import app.dodora.dodostream.core.model.tracks.SubtitleOption
import app.dodora.dodostream.shared.language.languageName
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Minus
import com.composables.icons.lucide.Plus
import kotlinx.coroutines.flow.first
import org.jetbrains.compose.resources.stringResource
import kotlin.math.abs

/**
 * The content of the panels "Audio" and "Subtitles". It keeps nothing: every press goes to a callback, and the panel shows
 * what comes back in [state]. [onSubtitlesChange] gets null for "off", [onDelayChange] the new delay in milliseconds.
 */
@Composable
internal fun TracksPanel(
    kind: TracksKind,
    state: TracksState,
    onAudioChange: (AudioTrack) -> Unit,
    onSubtitlesChange: (SubtitleOption?) -> Unit,
    onDelayChange: (Long) -> Unit,
    onRetry: (AddonId) -> Unit,
    modifier: Modifier = Modifier,
) {
    // The names of the groups that somebody wants to see completely.
    var open by rememberSaveable { mutableStateOf(emptyList<String>()) }
    val entries = remember(kind, state, open) { tracksEntries(kind, state, open.toSet()) { languageName(it.tag) } }
    // Decided once: a choice or what arrives later must not move anybody.
    val start = rememberSaveable { entries.start().orEmpty() }
    val startIndex = remember { entries.indexOfFirst { it.key == start } }
    // The current choice has to be there with the first frame, or the panel focuses something else. If there is room, the
    // panel begins at the top.
    val rowsInWindow =
        with(LocalDensity.current) {
            LocalWindowInfo.current.containerSize.height /
                DodoDimens.components.rowHeight.roundToPx()
        }
    // A finger needs no focus and scrolls at once, so there it always begins at the top.
    val isTouch = LocalInputModeManager.current.inputMode == InputMode.Touch
    val list =
        rememberLazyListState(
            initialFirstVisibleItemIndex =
                if (!isTouch &&
                    startIndex > rowsInWindow - ROWS_OF_HEADING
                ) {
                    startIndex - 1
                } else {
                    0
                },
        )
    val focus = rememberListFocus("tracks", entries.map { it.key }, list)
    LaunchedEffect(Unit) { if (!isTouch) list.show(startIndex) }

    ProvideFocusScrollMargin {
        Column(modifier.fillMaxWidth().testTag("tracks")) {
            DodoText(
                text = stringResource(if (kind == TracksKind.Audio) Res.string.tracks_audio else Res.string.tracks_subtitles),
                style = DodoTheme.typography.title,
                modifier = Modifier.padding(start = DodoDimens.spacing.l, end = DodoDimens.spacing.l, bottom = DodoDimens.spacing.m),
            )
            ProvideSkeletonPulse {
                LazyColumn(
                    state = list,
                    contentPadding = PaddingValues(start = DodoDimens.spacing.l, end = DodoDimens.spacing.l, bottom = DodoDimens.spacing.l),
                    verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.s),
                    modifier = Modifier.testTag("tracks-list"),
                ) {
                    itemsIndexed(entries, key = { _, entry -> entry.key }, contentType = { _, entry -> entry::class }) { index, entry ->
                        val target =
                            Modifier
                                .fadesInPlace(this)
                                .then(focus.item(index, initial = entry.key == start))
                                .testTag("tracks-${entry.key}")
                        when (entry) {
                            is TracksEntry.Audio -> {
                                AudioRow(entry, { onAudioChange(entry.track) }, target)
                            }

                            TracksEntry.Timing -> {
                                TimingRow(state.subtitleDelayMs, onDelayChange)
                            }

                            is TracksEntry.Off -> {
                                DodoListItem(
                                    title = stringResource(Res.string.tracks_off),
                                    onClick = { onSubtitlesChange(null) },
                                    selected = entry.isCurrent,
                                    modifier = target,
                                )
                            }

                            is TracksEntry.Subtitles -> {
                                SubtitlesRow(entry, { onSubtitlesChange(entry.option) }, target)
                            }

                            is TracksEntry.More -> {
                                DodoListItem(
                                    title = stringResource(Res.string.tracks_more, entry.count),
                                    onClick = { open = open + entry.group },
                                    modifier = target,
                                )
                            }

                            TracksEntry.Loading -> {
                                DodoStreamRowSkeleton(Modifier.fadesInPlace(this).testTag("tracks-loading"))
                            }

                            is TracksEntry.Failed -> {
                                DodoNotice(
                                    text = stringResource(Res.string.home_silent, entry.name),
                                    onRetry = { onRetry(entry.addon) },
                                    modifier = Modifier.testTag("tracks-${entry.key}"),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Scrolls only if the item at [index] is not on the screen anyway. */
private suspend fun LazyListState.show(index: Int) {
    val layout = snapshotFlow { layoutInfo }.first { it.totalItemsCount > 0 }
    val isVisible = layout.visibleItemsInfo.any { it.index == index && it.offset + it.size <= layout.viewportEndOffset }
    if (index > 0 && !isVisible) scrollToItem(index - 1)
}

/** How many speakers a sound is made for, as it is usually written. */
@Composable
internal fun channelsText(count: Int?): String? =
    when (count) {
        null -> null

        1 -> stringResource(Res.string.tracks_mono)

        2 -> stringResource(Res.string.tracks_stereo)

        in 3..5 -> "$count.0"

        // One of them is for the low sounds.
        else -> "${count - 1}.1"
    }

@Composable
private fun AudioRow(
    entry: TracksEntry.Audio,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val track = entry.track
    val channels = channelsText(track.channels)
    val name = track.language?.let { languageName(it.tag) }
    DodoListItem(
        title = name ?: track.label ?: stringResource(Res.string.tracks_unknown),
        description = listOfNotNull(track.label.takeIf { name != null }, channels).joined(),
        onClick = onClick,
        selected = entry.isCurrent,
        modifier = modifier,
    )
}

@Composable
private fun SubtitlesRow(
    entry: TracksEntry.Subtitles,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val option = entry.option
    val name = option.language?.let { languageName(it.tag) }
    val inVideo = stringResource(Res.string.tracks_in_video)

    fun nameOf(source: SubtitleOption.Source) = (source as? SubtitleOption.Source.Addon)?.name ?: inVideo

    val facts =
        if (entry.sources.isNotEmpty()) {
            entry.sources.map(::nameOf)
        } else {
            listOfNotNull(
                stringResource(Res.string.tracks_forced).takeIf { option.isForced },
                stringResource(Res.string.tracks_hard_of_hearing).takeIf { option.isForHardOfHearing },
                option.label.takeIf { name != null },
                listOfNotNull(nameOf(option.source), entry.number).joinToString(" "),
            )
        }
    DodoListItem(
        title = name ?: option.label?.takeIf { entry.sources.isEmpty() } ?: stringResource(Res.string.tracks_unknown),
        description = (facts + listOfNotNull(stringResource(Res.string.tracks_failed).takeIf { entry.hasFailed })).joined(),
        descriptionIsError = entry.hasFailed,
        // Of a closed language it is the one that a press takes.
        trailing = option.format?.let { format -> { DodoBadge(format.label) } },
        onClick = onClick,
        selected = entry.isCurrent,
        modifier = modifier,
    )
}

private fun List<String>.joined() = joinToString(" · ").ifEmpty { null }

@Composable
private fun TimingRow(
    delayMs: Long,
    onChange: (Long) -> Unit,
) {
    val seconds = decimalText(abs(delayMs) / 1_000.0)
    val value =
        when {
            delayMs > 0 -> stringResource(Res.string.tracks_later_by, seconds)
            delayMs < 0 -> stringResource(Res.string.tracks_earlier_by, seconds)
            else -> stringResource(Res.string.tracks_seconds, seconds)
        }
    Row(
        Modifier
            .fillMaxWidth()
            .background(DodoTheme.colors.surfaceContainer, RoundedCornerShape(DodoDimens.borderRadii.m))
            .padding(start = DodoDimens.spacing.m, top = DodoDimens.spacing.s, end = DodoDimens.spacing.s, bottom = DodoDimens.spacing.s),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(DodoDimens.spacing.s),
    ) {
        Column(Modifier.weight(1f)) {
            DodoText(text = stringResource(Res.string.tracks_timing), style = DodoTheme.typography.subtitle, maxLines = 1)
            DodoText(
                text = value,
                style = DodoTheme.typography.bodySmall,
                color = DodoTheme.colors.onSurfaceVariant,
                maxLines = 1,
                modifier = Modifier.testTag("tracks-delay"),
            )
        }
        DodoIconButton(
            icon = Lucide.Minus,
            contentDescription = stringResource(Res.string.tracks_earlier),
            onClick = { onChange((delayMs - DELAY_STEP_MILLIS).coerceAtLeast(-LONGEST_DELAY_MILLIS)) },
            modifier = Modifier.screenFocus("earlier").testTag("tracks-earlier"),
        )
        DodoIconButton(
            icon = Lucide.Plus,
            contentDescription = stringResource(Res.string.tracks_later),
            onClick = { onChange((delayMs + DELAY_STEP_MILLIS).coerceAtMost(LONGEST_DELAY_MILLIS)) },
            modifier = Modifier.screenFocus("later").testTag("tracks-later"),
        )
    }
}

// Start values.
private const val ROWS_OF_HEADING = 2
private const val DELAY_STEP_MILLIS = 250L
private const val LONGEST_DELAY_MILLIS = 60_000L
