package app.dodora.dodostream.shared.library

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import app.dodora.dodostream.core.data.addons.AddonStore
import app.dodora.dodostream.core.data.download.Downloads
import app.dodora.dodostream.core.data.library.Filling
import app.dodora.dodostream.core.data.library.TitleStore
import app.dodora.dodostream.core.data.profile.ProfileStore
import app.dodora.dodostream.core.data.sync.Connections
import app.dodora.dodostream.core.data.update.AppUpdates
import app.dodora.dodostream.core.model.ProfileId
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

/**
 * Cleans up once at start and goes on with the downloads. Looks for an update of the app. While the app is visible, keeps the
 * add-ons current, brings the library of [active] in step with its connections and loads what it lacks.
 */
@Composable
fun LibraryUpkeep(active: ProfileId?) {
    val titles = koinInject<TitleStore>()
    LaunchedEffect(titles) { titles.cleanUp() }
    val downloads = koinInject<Downloads>()
    LaunchedEffect(downloads) { downloads.recover() }
    val owner = LocalLifecycleOwner.current
    val addons = koinInject<AddonStore>()
    LaunchedEffect(addons, owner) {
        owner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            launch { addons.watchHealth() }
            addons.renewManifests()
        }
    }
    // Somebody may come back from making space.
    LaunchedEffect(downloads, owner) { owner.repeatOnLifecycle(Lifecycle.State.STARTED) { downloads.retryIfThereIsSpace() } }
    // A deleted profile leaves its files behind.
    val profiles = koinInject<ProfileStore>()
    LaunchedEffect(downloads, profiles) {
        profiles.profiles
            .map { it?.all?.size }
            .distinctUntilChanged()
            .drop(1)
            .collect { downloads.cleanUp() }
    }
    val updates = koinInject<AppUpdates>()
    LaunchedEffect(updates, owner) { owner.repeatOnLifecycle(Lifecycle.State.STARTED) { updates.checkSometimes() } }
    val connections = koinInject<Connections>()
    LaunchedEffect(connections) { connections.cleanUp() }
    LaunchedEffect(connections, owner, active) {
        if (active != null) owner.repeatOnLifecycle(Lifecycle.State.STARTED) { connections.keepInStep(active) }
    }
    val filling = koinInject<Filling>()
    LaunchedEffect(filling, owner, active) {
        if (active != null) owner.repeatOnLifecycle(Lifecycle.State.STARTED) { filling.run(active) }
    }
}
