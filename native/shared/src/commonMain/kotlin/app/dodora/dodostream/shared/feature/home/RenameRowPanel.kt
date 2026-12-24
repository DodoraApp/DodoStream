package app.dodora.dodostream.shared.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import app.dodora.dodostream.core.data.home.HomeLayoutStore
import app.dodora.dodostream.core.designsystem.component.DodoButton
import app.dodora.dodostream.core.designsystem.component.DodoButtonVariant
import app.dodora.dodostream.core.designsystem.component.DodoText
import app.dodora.dodostream.core.designsystem.component.DodoTextField
import app.dodora.dodostream.core.designsystem.focus.screenFocus
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.addons_save
import app.dodora.dodostream.core.designsystem.resources.home_row_original_name
import app.dodora.dodostream.core.designsystem.resources.home_row_rename
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import app.dodora.dodostream.core.model.AddonId
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.rules.HomeRowId
import app.dodora.dodostream.shared.navigation.RenameRowRoute
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/** Asks for another name of a row. An empty field, like its own name, gives it back the name it came with. */
@Composable
internal fun RenameRowPanel(
    route: RenameRowRoute,
    profile: ProfileId,
    onClose: () -> Unit,
) {
    val layouts = koinInject<HomeLayoutStore>()
    val scope = rememberCoroutineScope()
    val field = rememberTextFieldState(route.name)
    val rename: (String?) -> Unit = { name ->
        scope.launch {
            layouts.rename(profile, HomeRowId(route.key, route.addon?.let(::AddonId)), name)
            onClose()
        }
    }
    val save = { rename(field.text.toString().takeIf { it.trim() != route.originalName }) }
    val spacing = DodoDimens.spacing
    Column(
        Modifier
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(start = spacing.l, end = spacing.l, bottom = spacing.l)
            .testTag("rename-row"),
        verticalArrangement = Arrangement.spacedBy(spacing.m),
    ) {
        DodoText(text = stringResource(Res.string.home_row_rename), style = DodoTheme.typography.title)
        DodoTextField(
            state = field,
            placeholder = route.originalName,
            onSubmit = save,
            modifier = Modifier.screenFocus("name", initial = true).testTag("rename-row-name"),
        )
        DodoButton(
            text = stringResource(Res.string.addons_save),
            onClick = save,
            modifier = Modifier.fillMaxWidth().screenFocus("save").testTag("rename-row-save"),
        )
        if (route.name != route.originalName) {
            DodoButton(
                text = stringResource(Res.string.home_row_original_name),
                onClick = { rename(null) },
                variant = DodoButtonVariant.Secondary,
                modifier = Modifier.fillMaxWidth().screenFocus("original").testTag("rename-row-original"),
            )
        }
    }
}
