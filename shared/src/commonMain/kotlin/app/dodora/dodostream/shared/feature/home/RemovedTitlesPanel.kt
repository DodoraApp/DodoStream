package app.dodora.dodostream.shared.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.dodora.dodostream.core.designsystem.component.DodoIcon
import app.dodora.dodostream.core.designsystem.component.DodoListItem
import app.dodora.dodostream.core.designsystem.component.DodoText
import app.dodora.dodostream.core.designsystem.focus.ProvideFocusScrollMargin
import app.dodora.dodostream.core.designsystem.focus.rememberListFocus
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.home_removed_about
import app.dodora.dodostream.core.designsystem.resources.home_removed_back
import app.dodora.dodostream.core.designsystem.resources.home_removed_titles
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import app.dodora.dodostream.shared.title.episodeText
import app.dodora.dodostream.shared.title.timeLeft
import com.composables.icons.lucide.Eye
import com.composables.icons.lucide.EyeOff
import com.composables.icons.lucide.Lucide
import org.jetbrains.compose.resources.stringResource

/** What was taken out of Continue Watching. A press brings a title back, another one removes it again. */
@Composable
internal fun RemovedTitlesPanel(viewModel: RemovedTitlesViewModel) {
    val current by viewModel.titles.collectAsStateWithLifecycle()
    val titles = current ?: return
    val list = rememberLazyListState()
    val focus = rememberListFocus("removed", remember(titles) { titles.map { it.card.title.key } }, list)
    val spacing = DodoDimens.spacing
    ProvideFocusScrollMargin {
        LazyColumn(
            state = list,
            contentPadding = PaddingValues(start = spacing.l, end = spacing.l, bottom = spacing.l),
            verticalArrangement = Arrangement.spacedBy(spacing.s),
            modifier = Modifier.testTag("removed-titles"),
        ) {
            item(key = "title") {
                Column(Modifier.padding(bottom = spacing.s), verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    DodoText(text = stringResource(Res.string.home_removed_titles), style = DodoTheme.typography.title)
                    DodoText(
                        text = stringResource(Res.string.home_removed_about),
                        style = DodoTheme.typography.body,
                        color = DodoTheme.colors.onSurfaceVariant,
                    )
                }
            }
            itemsIndexed(titles, key = { _, title -> title.card.title.key }) { index, title ->
                val card = title.card
                DodoListItem(
                    title = card.title.name,
                    description = if (title.isBack) stringResource(Res.string.home_removed_back) else card.whereItStopped(),
                    onClick = { viewModel.toggle(title) },
                    leading = {
                        DodoIcon(
                            if (title.isBack) Lucide.Eye else Lucide.EyeOff,
                            contentDescription = null,
                            tint = if (title.isBack) DodoTheme.colors.onSurface else DodoTheme.colors.onSurfaceVariant,
                        )
                    },
                    modifier = focus.item(index, initial = index == 0).testTag("removed-${card.title.id}"),
                )
            }
        }
    }
}

@Composable
private fun HomeResumeCard.whereItStopped(): String? =
    episode?.let { episodeText(it.season, it.number, it.name) } ?: minutesLeft?.let { timeLeft(it) }
