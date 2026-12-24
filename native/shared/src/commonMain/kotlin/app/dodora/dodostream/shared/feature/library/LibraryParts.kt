package app.dodora.dodostream.shared.feature.library

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import app.dodora.dodostream.core.designsystem.component.DodoButton
import app.dodora.dodostream.core.designsystem.component.DodoChip
import app.dodora.dodostream.core.designsystem.component.DodoMessageState
import app.dodora.dodostream.core.designsystem.focus.screenFocus
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.addons_offer_live
import app.dodora.dodostream.core.designsystem.resources.addons_offer_movies
import app.dodora.dodostream.core.designsystem.resources.addons_offer_series
import app.dodora.dodostream.core.designsystem.resources.library_browse
import app.dodora.dodostream.core.designsystem.resources.streams_clear_filters
import app.dodora.dodostream.core.designsystem.resources.streams_filtered
import app.dodora.dodostream.core.model.library.TitleKind
import com.composables.icons.lucide.Compass
import com.composables.icons.lucide.ListFilter
import com.composables.icons.lucide.Lucide
import org.jetbrains.compose.resources.stringResource

/** The way out of an empty library. */
@Composable
internal fun BrowseButton(onBrowse: () -> Unit) {
    DodoButton(
        text = stringResource(Res.string.library_browse),
        onClick = onBrowse,
        icon = Lucide.Compass,
        modifier = Modifier.screenFocus("browse", initial = true).testTag("library-browse"),
    )
}

/** One chip for each of [kinds]. Pressing the [chosen] one again shows everything. */
@Composable
internal fun KindChips(
    kinds: List<TitleKind>,
    chosen: TitleKind?,
    list: String,
    onChoose: (TitleKind?) -> Unit,
) = kinds.forEach { kind ->
    val name =
        when (kind) {
            TitleKind.Movie -> Res.string.addons_offer_movies
            TitleKind.Series -> Res.string.addons_offer_series
            TitleKind.Channel -> Res.string.addons_offer_live
        }
    val id = "$list-filter-${kind.key}"
    DodoChip(
        text = stringResource(name),
        selected = kind == chosen,
        onClick = { onChoose(kind.takeIf { it != chosen }) },
        modifier = Modifier.screenFocus(id).testTag(id),
    )
}

@Composable
internal fun NothingMatches(onClear: () -> Unit) {
    DodoMessageState(
        icon = Lucide.ListFilter,
        title = stringResource(Res.string.streams_filtered),
        action = {
            DodoButton(
                text = stringResource(Res.string.streams_clear_filters),
                onClick = onClear,
                modifier = Modifier.screenFocus("clear-filters", initial = true).testTag("library-clear-filters"),
            )
        },
    )
}
