package app.dodora.dodostream.shared.feature.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.dodora.dodostream.core.designsystem.component.DodoChipRow
import app.dodora.dodostream.core.designsystem.component.DodoMediaListItem
import app.dodora.dodostream.core.designsystem.component.DodoText
import app.dodora.dodostream.core.designsystem.focus.ProvideFocusScrollMargin
import app.dodora.dodostream.core.designsystem.focus.rememberListFocus
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.details_episodes
import app.dodora.dodostream.core.designsystem.resources.player_playing
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import app.dodora.dodostream.core.model.library.EpisodeState
import app.dodora.dodostream.shared.title.label
import app.dodora.dodostream.shared.title.meta
import app.dodora.dodostream.shared.title.progress
import app.dodora.dodostream.shared.title.seasonName
import org.jetbrains.compose.resources.stringResource

/** The content of the panel with the episodes of what plays. It opens at the one that plays. */
@Composable
internal fun EpisodesPanel(
    viewModel: EpisodesViewModel,
    onChoose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state = viewModel.state.collectAsStateWithLifecycle().value ?: return
    val now = remember(viewModel) { viewModel.now }
    ProvideFocusScrollMargin {
        Column(modifier.fillMaxWidth().testTag("episodes")) {
            DodoText(
                text = stringResource(Res.string.details_episodes),
                style = DodoTheme.typography.title,
                modifier = Modifier.padding(start = DodoDimens.spacing.l, end = DodoDimens.spacing.l, bottom = DodoDimens.spacing.m),
            )
            if (state.numbers.size > 1) {
                DodoChipRow(
                    options = state.numbers.map { seasonName(it) },
                    selectedIndex = state.numbers.indexOf(state.selected),
                    onSelectedIndexChange = { viewModel.chooseSeason(state.numbers[it]) },
                    contentPadding = PaddingValues(horizontal = DodoDimens.spacing.l),
                    modifier = Modifier.padding(bottom = DodoDimens.spacing.m).testTag("episodes-seasons"),
                )
            }
            // Another season begins at its own first episode.
            key(state.selected) {
                EpisodeList(state, now) {
                    viewModel.play(it)
                    onChoose()
                }
            }
        }
    }
}

@Composable
private fun EpisodeList(
    state: EpisodesState,
    now: Long,
    onChoose: (EpisodeState) -> Unit,
) {
    val keys = state.episodes.map { it.episode.key.value }
    val playing = keys.indexOf(state.playing.value)
    // One before it stays in view, so that nobody thinks the list begins here.
    val list = rememberLazyListState(initialFirstVisibleItemIndex = (playing - 1).coerceAtLeast(0))
    val focus = rememberListFocus("episodes-${state.selected}", keys, list)
    LazyColumn(
        state = list,
        contentPadding = PaddingValues(start = DodoDimens.spacing.l, end = DodoDimens.spacing.l, bottom = DodoDimens.spacing.l),
        verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.s),
        modifier = Modifier.testTag("episodes-list"),
    ) {
        itemsIndexed(state.episodes, key = { _, item -> item.episode.key.value }, contentType = { _, _ -> "episode" }) { index, item ->
            val isPlaying = index == playing
            DodoMediaListItem(
                imageUrl = item.episode.image ?: state.backdropUrl,
                title = item.episode.label(),
                meta = item.meta(now),
                badge = if (isPlaying) stringResource(Res.string.player_playing) else null,
                progress = item.position?.progress,
                watched = item.isWatched,
                selected = isPlaying,
                onClick = { onChoose(item) },
                modifier = focus.item(index, initial = isPlaying).testTag("episodes-${item.episode.key.value}"),
            )
        }
    }
}
