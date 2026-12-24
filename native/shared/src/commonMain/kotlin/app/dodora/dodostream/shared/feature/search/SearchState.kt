package app.dodora.dodostream.shared.feature.search

import androidx.compose.runtime.Immutable
import app.dodora.dodostream.shared.title.ShownTitle

/** What stands below the field. */
@Immutable
internal sealed interface SearchState {
    /** The device has not been read yet, which takes a moment. */
    data object Opening : SearchState

    /** Nothing is typed. */
    data class Start(
        val recent: List<String>,
    ) : SearchState

    /** Something is typed: what the device knows about it by itself. */
    data class Typing(
        val text: String,
        val recent: List<String>,
        val titles: List<ShownTitle>,
    ) : SearchState

    /** The add-ons were asked. */
    data class Found(
        val results: SearchResults,
    ) : SearchState
}
