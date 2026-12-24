package app.dodora.dodostream.shared.title

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.DpSize
import app.dodora.dodostream.core.designsystem.component.DodoGridCard
import app.dodora.dodostream.core.designsystem.component.DodoMenuAnchor
import app.dodora.dodostream.core.designsystem.component.DodoMenuItem
import app.dodora.dodostream.core.designsystem.component.MediaCardSize
import app.dodora.dodostream.core.designsystem.component.dpSize
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.title_details
import app.dodora.dodostream.core.designsystem.resources.title_my_list_add
import app.dodora.dodostream.core.designsystem.resources.title_my_list_remove
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.Info
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Plus
import org.jetbrains.compose.resources.stringResource

/** A found title: a press opens its page, holding it offers My List. */
@Composable
internal fun TitleCard(
    title: ShownTitle,
    inMyList: Boolean,
    onOpen: (ShownTitle) -> Unit,
    onToggleMyList: (ShownTitle) -> Unit,
    modifier: Modifier = Modifier,
    artwork: DpSize = MediaCardSize.Poster.dpSize(),
) {
    val actions =
        listOf(
            DodoMenuItem(
                label = stringResource(if (inMyList) Res.string.title_my_list_remove else Res.string.title_my_list_add),
                onClick = { onToggleMyList(title) },
                icon = if (inMyList) Lucide.Check else Lucide.Plus,
            ),
            DodoMenuItem(label = stringResource(Res.string.title_details), onClick = { onOpen(title) }, icon = Lucide.Info),
        )
    DodoMenuAnchor(items = actions) { openMenu ->
        DodoGridCard(
            imageUrl = title.posterUrl,
            title = title.name,
            subtitle = title.year,
            artwork = artwork,
            onClick = { onOpen(title) },
            onLongClick = openMenu,
            modifier = modifier,
        )
    }
}
