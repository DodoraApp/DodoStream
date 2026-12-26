package app.dodora.dodostream.shared.library

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import app.dodora.dodostream.core.data.library.Filling
import app.dodora.dodostream.core.model.TitleId
import org.koin.compose.koinInject

/** Loads what the library lacks about [title] before anything else, as long as the card that calls this is there. */
@Composable
internal fun FillWhileShown(title: TitleId) {
    val filling = koinInject<Filling>()
    DisposableEffect(filling, title) {
        filling.show(title)
        onDispose { filling.hide(title) }
    }
}
