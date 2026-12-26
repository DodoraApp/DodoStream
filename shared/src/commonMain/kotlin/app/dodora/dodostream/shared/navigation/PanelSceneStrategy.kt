package app.dodora.dodostream.shared.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.NavMetadataKey
import androidx.navigation3.runtime.get
import androidx.navigation3.runtime.metadata
import androidx.navigation3.scene.OverlayScene
import androidx.navigation3.scene.Scene
import androidx.navigation3.scene.SceneStrategy
import androidx.navigation3.scene.SceneStrategyScope
import app.dodora.dodostream.core.designsystem.component.DodoPanel
import app.dodora.dodostream.core.designsystem.component.DodoPanelState

/**
 * Shows entries marked with [panel] in a [DodoPanel] over the page they were opened from, which stays composed and
 * keeps its focus and scroll position. A panel is a route, so it has its own ViewModel and survives process death.
 */
internal class PanelSceneStrategy<T : Any> : SceneStrategy<T> {
    override fun SceneStrategyScope<T>.calculateScene(entries: List<NavEntry<T>>): Scene<T>? {
        val entry = entries.lastOrNull() ?: return null
        if (entry.metadata[PanelKey] != true) return null
        return PanelScene(entry = entry, previousEntries = entries.dropLast(1), onBack = onBack)
    }

    companion object {
        /** Entry metadata of a route that is shown as a panel. */
        fun panel(): Map<String, Any> = metadata { put(PanelKey, true) }
    }

    private object PanelKey : NavMetadataKey<Boolean>
}

private data class PanelScene<T : Any>(
    private val entry: NavEntry<T>,
    override val previousEntries: List<NavEntry<T>>,
    private val onBack: () -> Unit,
) : OverlayScene<T> {
    // Set by the content, so a scene that is rebuilt while the panel is open keeps the state on screen.
    private var state: DodoPanelState? = null

    override val key: Any = entry.contentKey
    override val entries: List<NavEntry<T>> = listOf(entry)
    override val overlaidEntries: List<NavEntry<T>> = previousEntries

    override val content: @Composable () -> Unit = {
        val panelState = remember { DodoPanelState() }
        state = panelState
        DodoPanel(onDismissRequest = onBack, state = panelState) { entry.Content() }
    }

    override suspend fun onRemove() {
        state?.hide()
    }
}

/** The content of a [ShownAsPanel]. */
internal inline fun <reified K : ShownAsPanel> EntryProviderScope<NavKey>.panel(noinline content: @Composable (K) -> Unit) =
    entry<K>(metadata = PanelSceneStrategy.panel(), content = content)
