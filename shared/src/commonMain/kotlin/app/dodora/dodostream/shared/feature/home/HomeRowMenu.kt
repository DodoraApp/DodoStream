package app.dodora.dodostream.shared.feature.home

import androidx.compose.runtime.Composable
import app.dodora.dodostream.core.designsystem.component.DodoMenuItem
import app.dodora.dodostream.core.designsystem.component.DodoStageState
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.home_continue_watching
import app.dodora.dodostream.core.designsystem.resources.home_edit
import app.dodora.dodostream.core.designsystem.resources.home_my_list
import app.dodora.dodostream.core.designsystem.resources.home_removed_titles
import app.dodora.dodostream.core.designsystem.resources.home_row_down
import app.dodora.dodostream.core.designsystem.resources.home_row_hide
import app.dodora.dodostream.core.designsystem.resources.home_row_rename
import app.dodora.dodostream.core.designsystem.resources.home_row_up
import app.dodora.dodostream.core.model.rules.HomeRowId
import app.dodora.dodostream.shared.navigation.RenameRowRoute
import app.dodora.dodostream.shared.title.pluralText
import com.composables.icons.lucide.ArrowDown
import com.composables.icons.lucide.ArrowUp
import com.composables.icons.lucide.EyeOff
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Pencil
import com.composables.icons.lucide.SlidersHorizontal
import com.composables.icons.lucide.Undo2
import org.jetbrains.compose.resources.stringResource

/** What the "…" of a row does. */
internal class HomeRowActions(
    val move: (key: String, step: Int) -> Unit,
    val hide: (row: HomeRowId, name: String) -> Unit,
    val rename: (RenameRowRoute) -> Unit,
    val removedTitles: () -> Unit,
    val edit: () -> Unit,
) {
    /** The same on a page that keeps a row in sight while it moves. */
    fun following(stage: DodoStageState) =
        HomeRowActions(
            move = { key, step ->
                stage.followRow(key)
                move(key, step)
            },
            hide = hide,
            rename = rename,
            removedTitles = removedTitles,
            edit = edit,
        )
}

@Composable
internal fun rowMenu(
    row: HomeRowId,
    name: String,
    originalName: String,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    hasRemoved: Boolean,
    actions: HomeRowActions,
): List<DodoMenuItem> =
    listOfNotNull(
        DodoMenuItem(
            stringResource(Res.string.home_row_up),
            onClick = { actions.move(row.key, -1) },
            icon = Lucide.ArrowUp,
            enabled = canMoveUp,
        ),
        DodoMenuItem(
            stringResource(Res.string.home_row_down),
            onClick = { actions.move(row.key, 1) },
            icon = Lucide.ArrowDown,
            enabled = canMoveDown,
        ),
        DodoMenuItem(
            stringResource(Res.string.home_row_rename),
            onClick = { actions.rename(RenameRowRoute(row.key, row.addon?.value, name, originalName)) },
            icon = Lucide.Pencil,
        ),
        DodoMenuItem(stringResource(Res.string.home_row_hide), onClick = { actions.hide(row, name) }, icon = Lucide.EyeOff),
        DodoMenuItem(stringResource(Res.string.home_removed_titles), onClick = actions.removedTitles, icon = Lucide.Undo2)
            .takeIf { hasRemoved },
        DodoMenuItem(stringResource(Res.string.home_edit), onClick = actions.edit, icon = Lucide.SlidersHorizontal),
    )

@Composable
internal fun HomeRowName.text(): String = listOfNotNull(name, kind?.pluralText(), addon).joinToString(" · ")

/** What the row is called as long as nobody gives it another name. */
@Composable
internal fun HomeSection.originalName(): String =
    when (this) {
        is HomeSection.Continue -> stringResource(Res.string.home_continue_watching)
        is HomeSection.MyList -> stringResource(Res.string.home_my_list)
        is HomeSection.Titles -> row.name.text()
    }
