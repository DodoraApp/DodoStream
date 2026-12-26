package app.dodora.dodostream.shared.feature.addons

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalUriHandler
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.dodora.dodostream.core.data.addons.AddonStore
import app.dodora.dodostream.core.data.addons.InstalledAddon
import app.dodora.dodostream.core.data.cache.ResponseCache
import app.dodora.dodostream.core.data.request.RequestError
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.addons_no_browser
import app.dodora.dodostream.core.model.setupPage
import app.dodora.dodostream.shared.message.AppMessage
import app.dodora.dodostream.shared.message.AppMessages
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

/**
 * Opens the page of an add-on in the browser. Whoever comes back from there may have changed something, so the add-on is
 * asked for everything anew, at the same address.
 */
@Composable
internal fun rememberAddonConfiguration(scope: CoroutineScope): (InstalledAddon) -> Unit {
    val store = koinInject<AddonStore>()
    val cache = koinInject<ResponseCache>()
    val messages = koinInject<AppMessages>()
    val browser = LocalUriHandler.current
    // Kept while Android ends the app behind the browser.
    var configured by rememberSaveable { mutableStateOf<Long?>(null) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        val id = configured ?: return@LifecycleEventEffect
        configured = null
        scope.launch {
            val addon = store.installed.first().firstOrNull { it.id.value == id } ?: return@launch
            cache.refresh(addon.url)
            try {
                store.refresh(addon)
            } catch (_: RequestError) {
                // The list of the add-ons says for how long it has been silent.
            }
        }
    }
    return { addon ->
        try {
            browser.openUri(setupPage(addon.url))
            configured = addon.id.value
        } catch (_: IllegalArgumentException) {
            messages.show(AppMessage(Res.string.addons_no_browser))
        }
    }
}
