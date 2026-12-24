package app.dodora.dodostream.shared.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import app.dodora.dodostream.core.designsystem.component.DodoIcon
import app.dodora.dodostream.core.designsystem.component.DodoListItem
import app.dodora.dodostream.core.designsystem.component.DodoMenuAnchor
import app.dodora.dodostream.core.designsystem.component.DodoMenuItem
import app.dodora.dodostream.core.designsystem.component.DodoPanel
import app.dodora.dodostream.core.designsystem.component.DodoPanelState
import app.dodora.dodostream.core.designsystem.component.DodoReorderHandle
import app.dodora.dodostream.core.designsystem.component.DodoReorderItem
import app.dodora.dodostream.core.designsystem.component.DodoReorderState
import app.dodora.dodostream.core.designsystem.component.DodoText
import app.dodora.dodostream.core.designsystem.component.dodoReorderable
import app.dodora.dodostream.core.designsystem.component.rememberDodoReorderState
import app.dodora.dodostream.core.designsystem.focus.DodoScreenFocus
import app.dodora.dodostream.core.designsystem.focus.ProvideFocusScrollMargin
import app.dodora.dodostream.core.designsystem.focus.rememberListFocus
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.addons_move
import app.dodora.dodostream.core.designsystem.resources.addons_remove
import app.dodora.dodostream.core.designsystem.resources.settings_playback_add_language
import app.dodora.dodostream.core.designsystem.resources.settings_playback_device_language
import app.dodora.dodostream.core.designsystem.resources.settings_playback_off
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import app.dodora.dodostream.core.model.library.searchName
import app.dodora.dodostream.core.model.settings.SelectableLanguages
import app.dodora.dodostream.shared.language.deviceLanguages
import app.dodora.dodostream.shared.language.languageName
import com.composables.icons.lucide.ArrowUpDown
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Plus
import com.composables.icons.lucide.Trash2
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/**
 * The languages in their order of preference, each with a number, and the way to one more. [chosen] is empty for the
 * languages of the device and null for none, which only exists if it [canBeOff].
 */
@Composable
internal fun LanguagesPanel(
    title: String,
    chosen: List<String>?,
    canBeOff: Boolean,
    onChange: (change: (List<String>?) -> List<String>?) -> Unit,
    onClose: () -> Unit,
) {
    val panel = remember { DodoPanelState() }
    val scope = rememberCoroutineScope()
    var isAdding by rememberSaveable { mutableStateOf(false) }
    var added by rememberSaveable { mutableStateOf<String?>(null) }
    // Back to the order only once the new language is in it, so that it can take the focus.
    LaunchedEffect(chosen, added) { if (added != null && added in chosen.orEmpty()) isAdding = false }
    val list = rememberLazyListState()
    val reorder = rememberDodoReorderState(list, chosen.orEmpty(), if (canBeOff) 3 else 2) { order, _ -> onChange { order } }
    DodoPanel(
        onDismissRequest = {
            when {
                reorder.carried != null -> {
                    reorder.cancel()
                }

                isAdding -> {
                    isAdding = false
                }

                else -> {
                    scope.launch {
                        panel.hide()
                        onClose()
                    }
                }
            }
        },
        state = panel,
        modifier = Modifier.testTag("languages-panel"),
    ) {
        key(isAdding) {
            DodoScreenFocus {
                ProvideFocusScrollMargin {
                    if (isAdding) {
                        MoreLanguages(chosen.orEmpty()) { code ->
                            added = code
                            onChange { it.orEmpty() - code + code }
                        }
                    } else {
                        LanguageOrder(title, chosen, canBeOff, start = added, list, reorder, onChange) {
                            added = null
                            isAdding = true
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LanguageOrder(
    title: String,
    chosen: List<String>?,
    canBeOff: Boolean,
    start: String?,
    list: LazyListState,
    reorder: DodoReorderState,
    onChange: (change: (List<String>?) -> List<String>?) -> Unit,
    onAdd: () -> Unit,
) {
    val device = remember { deviceLanguages() }
    val shown = reorder.sorted(chosen.orEmpty()) { it }
    val before = listOfNotNull(DEVICE, OFF.takeIf { canBeOff })
    val keys = before + chosen.orEmpty() + ADD
    val focus = rememberListFocus("languages", keys, list)
    // Decided once: a press must not move the focus.
    val first = remember { start ?: if (chosen == null) OFF else chosen.firstOrNull() ?: DEVICE }

    @Composable
    fun target(key: String) = focus.item(keys.indexOf(key), initial = key == first).testTag("language-$key")
    LazyColumn(
        state = list,
        contentPadding = panelPadding(),
        verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.s),
        modifier = Modifier.dodoReorderable(reorder).testTag("languages"),
    ) {
        item(key = "title") { PanelTitle(title) }
        item(key = DEVICE) {
            DodoListItem(
                title = stringResource(Res.string.settings_playback_device_language),
                description = device.joinToString { languageName(it) }.ifEmpty { null },
                selected = chosen?.isEmpty() == true,
                onClick = { onChange { emptyList() } },
                modifier = target(DEVICE),
            )
        }
        if (canBeOff) {
            item(key = OFF) {
                DodoListItem(
                    title = stringResource(Res.string.settings_playback_off),
                    selected = chosen == null,
                    onClick = { onChange { null } },
                    modifier = target(OFF),
                )
            }
        }
        itemsIndexed(shown, key = { _, code -> code }) { index, code ->
            DodoReorderItem(reorder, code) {
                ChosenLanguage(code, index + 1, shown.size > 1, reorder, onRemove = { onChange { it.orEmpty() - code } }, target(code))
            }
        }
        item(key = ADD) {
            DodoListItem(
                title = stringResource(Res.string.settings_playback_add_language),
                onClick = { if (reorder.carried == null) onAdd() },
                leading = { DodoIcon(Lucide.Plus, contentDescription = null) },
                modifier = Modifier.animateItem().then(target(ADD)),
            )
        }
    }
}

/** A press offers to move or remove it; a finger can also drag it by its handle. */
@Composable
private fun ChosenLanguage(
    code: String,
    number: Int,
    canMove: Boolean,
    reorder: DodoReorderState,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val move = DodoMenuItem(stringResource(Res.string.addons_move), { reorder.carry(code) }, Lucide.ArrowUpDown)
    val remove = DodoMenuItem(stringResource(Res.string.addons_remove), onRemove, Lucide.Trash2)
    DodoMenuAnchor(items = listOfNotNull(move.takeIf { canMove }, remove)) { openMenu ->
        DodoListItem(
            title = languageName(code),
            onClick = { if (reorder.carried == null) openMenu() else reorder.drop() },
            leading = { DodoText(number.toString(), style = DodoTheme.typography.subtitle, color = DodoTheme.colors.primary) },
            trailing =
                if (canMove) {
                    { DodoReorderHandle(reorder, code, Modifier.testTag("language-handle-$code")) }
                } else {
                    null
                },
            modifier = modifier,
        )
    }
}

/** Everything that is not chosen yet, with the languages of the device first. */
@Composable
private fun MoreLanguages(
    chosen: List<String>,
    onAdd: (String) -> Unit,
) {
    // Decided once: a press must not move the rows.
    val codes =
        remember {
            val byName = SelectableLanguages.sortedBy { searchName(languageName(it)) }
            (deviceLanguages() + byName).distinct() - chosen.toSet()
        }
    val list = rememberLazyListState()
    val focus = rememberListFocus("more-languages", codes, list)
    LazyColumn(
        state = list,
        contentPadding = panelPadding(),
        verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.s),
        modifier = Modifier.testTag("more-languages"),
    ) {
        item(key = "title") { PanelTitle(stringResource(Res.string.settings_playback_add_language)) }
        itemsIndexed(codes, key = { _, code -> code }) { index, code ->
            DodoListItem(
                title = languageName(code),
                onClick = { onAdd(code) },
                modifier = focus.item(index, initial = index == 0).testTag("add-language-$code"),
            )
        }
    }
}

@Composable
private fun PanelTitle(title: String) =
    DodoText(text = title, style = DodoTheme.typography.title, modifier = Modifier.padding(bottom = DodoDimens.spacing.s))

private fun panelPadding() = DodoDimens.spacing.let { PaddingValues(start = it.l, end = it.l, bottom = it.l) }

private const val DEVICE = "device"
private const val OFF = "off"
private const val ADD = "add"
