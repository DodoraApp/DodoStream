package app.dodora.dodostream.shared.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import app.dodora.dodostream.core.designsystem.component.DodoListItem
import app.dodora.dodostream.core.designsystem.component.DodoPanel
import app.dodora.dodostream.core.designsystem.component.DodoPanelState
import app.dodora.dodostream.core.designsystem.component.DodoText
import app.dodora.dodostream.core.designsystem.focus.DodoScreenFocus
import app.dodora.dodostream.core.designsystem.focus.ProvideFocusScrollMargin
import app.dodora.dodostream.core.designsystem.focus.rememberListFocus
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import kotlinx.coroutines.launch

/**
 * One of [options], picked in a panel that opens on the chosen one and closes with the press. The row that opens it shows
 * the choice. [id] names the panel and, with the index, its options.
 */
@Composable
internal fun ChoicePanel(
    id: String,
    title: String,
    options: List<String>,
    selectedIndex: Int,
    onChoose: (Int) -> Unit,
    onClose: () -> Unit,
) {
    val panel = remember { DodoPanelState() }
    val scope = rememberCoroutineScope()

    fun close() {
        scope.launch {
            panel.hide()
            onClose()
        }
    }
    // Decided once: the choice changes while the panel closes, and the focus must not move with it.
    val start = remember { selectedIndex.coerceAtLeast(0) }
    val list = rememberLazyListState(initialFirstVisibleItemIndex = (start - OPTIONS_BEFORE).coerceAtLeast(0))
    DodoPanel(onDismissRequest = ::close, state = panel, modifier = Modifier.testTag("$id-panel")) {
        DodoScreenFocus {
            ProvideFocusScrollMargin {
                val focus = rememberListFocus(id, options.indices.toList(), list)
                Column {
                    DodoText(
                        text = title,
                        style = DodoTheme.typography.title,
                        modifier =
                            Modifier.padding(
                                start = DodoDimens.spacing.l,
                                end = DodoDimens.spacing.l,
                                bottom = DodoDimens.spacing.m,
                            ),
                    )
                    LazyColumn(
                        state = list,
                        contentPadding = DodoDimens.spacing.let { PaddingValues(start = it.l, end = it.l, bottom = it.l) },
                        verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.s),
                        modifier = Modifier.testTag("$id-options"),
                    ) {
                        itemsIndexed(options, key = { index, _ -> index }) { index, option ->
                            DodoListItem(
                                title = option,
                                selected = index == selectedIndex,
                                onClick = {
                                    onChoose(index)
                                    close()
                                },
                                modifier = focus.item(index, initial = index == start).testTag("$id-$index"),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** How many options stay in view above the chosen one, so that it is clear that the list goes on there. */
private const val OPTIONS_BEFORE = 2
