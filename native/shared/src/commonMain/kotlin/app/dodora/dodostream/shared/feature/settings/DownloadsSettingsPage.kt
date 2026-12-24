package app.dodora.dodostream.shared.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.dodora.dodostream.core.data.download.Downloads
import app.dodora.dodostream.core.data.settings.SettingsStore
import app.dodora.dodostream.core.designsystem.component.DodoNotice
import app.dodora.dodostream.core.designsystem.component.DodoPickerOption
import app.dodora.dodostream.core.designsystem.component.DodoSwitchRow
import app.dodora.dodostream.core.designsystem.component.DodoValueRow
import app.dodora.dodostream.core.designsystem.component.PickerModal
import app.dodora.dodostream.core.designsystem.focus.screenFocus
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.downloads_after_watching
import app.dodora.dodostream.core.designsystem.resources.downloads_ask
import app.dodora.dodostream.core.designsystem.resources.downloads_delete
import app.dodora.dodostream.core.designsystem.resources.downloads_keep
import app.dodora.dodostream.core.designsystem.resources.downloads_mobile_data
import app.dodora.dodostream.core.designsystem.resources.downloads_title
import app.dodora.dodostream.core.designsystem.resources.downloads_used
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.model.download.AfterWatching
import app.dodora.dodostream.shared.feature.downloads.sizeText
import com.composables.icons.lucide.HardDrive
import com.composables.icons.lucide.Lucide
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/** What the downloads of all profiles take on the device, or null for nothing. */
@Composable
internal fun rememberDownloadedBytes(): Long? {
    val downloads = koinInject<Downloads>()
    val all by remember(downloads) { downloads.all() }.collectAsStateWithLifecycle(emptyList())
    return all.sumOf { it.bytesDone }.takeIf { it > 0 }
}

@Composable
internal fun DownloadsSettingsPage(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val store = koinInject<SettingsStore>()
    val downloads = koinInject<Downloads>()
    val scope = rememberCoroutineScope()
    val stored by store.afterWatching.collectAsStateWithLifecycle(null)
    val storedAnywhere by store.downloadsAnywhere.collectAsStateWithLifecycle(null)
    val used = rememberDownloadedBytes()
    val afterWatching = stored ?: return
    val anywhere = storedAnywhere ?: return
    var isChoosing by rememberSaveable { mutableStateOf(false) }
    SettingsPage(stringResource(Res.string.downloads_title), onBack, modifier.testTag("settings-downloads-page")) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = DodoDimens.spacing.m),
            verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.s),
        ) {
            DodoSwitchRow(
                title = stringResource(Res.string.downloads_mobile_data),
                checked = anywhere,
                onCheckedChange = { scope.launch { downloads.setAnywhere(it) } },
                modifier = Modifier.screenFocus("mobile-data", initial = true).testTag("downloads-mobile-data"),
            )
            DodoValueRow(
                title = stringResource(Res.string.downloads_after_watching),
                description = stringResource(afterWatching.label),
                onClick = { isChoosing = true },
                modifier = Modifier.screenFocus("after-watching").testTag("downloads-after-watching"),
            )
            if (used != null) DodoNotice(stringResource(Res.string.downloads_used, sizeText(used)), icon = Lucide.HardDrive)
        }
    }
    if (isChoosing) {
        PickerModal(
            title = stringResource(Res.string.downloads_after_watching),
            options = AfterWatching.entries.map { DodoPickerOption(it.key, stringResource(it.label)) },
            selectedKey = afterWatching.key,
            onSelect = { key ->
                isChoosing = false
                scope.launch { store.setAfterWatching(AfterWatching.entries.first { it.key == key }) }
            },
            onDismissRequest = { isChoosing = false },
        )
    }
}

private val AfterWatching.label: StringResource
    get() =
        when (this) {
            AfterWatching.Ask -> Res.string.downloads_ask
            AfterWatching.Delete -> Res.string.downloads_delete
            AfterWatching.Keep -> Res.string.downloads_keep
        }
