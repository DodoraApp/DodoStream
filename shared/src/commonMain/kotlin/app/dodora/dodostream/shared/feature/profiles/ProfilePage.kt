package app.dodora.dodostream.shared.feature.profiles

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
import app.dodora.dodostream.core.data.profile.ProfileStore
import app.dodora.dodostream.core.designsystem.component.DodoAvatar
import app.dodora.dodostream.core.designsystem.component.DodoDialog
import app.dodora.dodostream.core.designsystem.component.DodoDialogAction
import app.dodora.dodostream.core.designsystem.component.DodoIcon
import app.dodora.dodostream.core.designsystem.component.DodoListItem
import app.dodora.dodostream.core.designsystem.component.DodoText
import app.dodora.dodostream.core.designsystem.component.DodoValueRow
import app.dodora.dodostream.core.designsystem.focus.screenFocus
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.common_cancel
import app.dodora.dodostream.core.designsystem.resources.navigation_profile
import app.dodora.dodostream.core.designsystem.resources.preset_amethyst
import app.dodora.dodostream.core.designsystem.resources.preset_ember
import app.dodora.dodostream.core.designsystem.resources.preset_emerald
import app.dodora.dodostream.core.designsystem.resources.preset_sapphire
import app.dodora.dodostream.core.designsystem.resources.profile_delete
import app.dodora.dodostream.core.designsystem.resources.profile_delete_confirm
import app.dodora.dodostream.core.designsystem.resources.profile_delete_last_text
import app.dodora.dodostream.core.designsystem.resources.profile_delete_text
import app.dodora.dodostream.core.designsystem.resources.profile_delete_title
import app.dodora.dodostream.core.designsystem.resources.profile_deleted
import app.dodora.dodostream.core.designsystem.resources.profile_edit
import app.dodora.dodostream.core.designsystem.resources.profile_language
import app.dodora.dodostream.core.designsystem.resources.profile_language_czech
import app.dodora.dodostream.core.designsystem.resources.profile_language_danish
import app.dodora.dodostream.core.designsystem.resources.profile_language_dutch
import app.dodora.dodostream.core.designsystem.resources.profile_language_english
import app.dodora.dodostream.core.designsystem.resources.profile_language_finnish
import app.dodora.dodostream.core.designsystem.resources.profile_language_french
import app.dodora.dodostream.core.designsystem.resources.profile_language_german
import app.dodora.dodostream.core.designsystem.resources.profile_language_hungarian
import app.dodora.dodostream.core.designsystem.resources.profile_language_indonesian
import app.dodora.dodostream.core.designsystem.resources.profile_language_italian
import app.dodora.dodostream.core.designsystem.resources.profile_language_norwegian
import app.dodora.dodostream.core.designsystem.resources.profile_language_polish
import app.dodora.dodostream.core.designsystem.resources.profile_language_portuguese_brazil
import app.dodora.dodostream.core.designsystem.resources.profile_language_portuguese_portugal
import app.dodora.dodostream.core.designsystem.resources.profile_language_romanian
import app.dodora.dodostream.core.designsystem.resources.profile_language_spanish
import app.dodora.dodostream.core.designsystem.resources.profile_language_swedish
import app.dodora.dodostream.core.designsystem.resources.profile_language_turkish
import app.dodora.dodostream.core.designsystem.resources.profile_pin
import app.dodora.dodostream.core.designsystem.resources.profile_pin_off
import app.dodora.dodostream.core.designsystem.resources.profile_pin_on
import app.dodora.dodostream.core.designsystem.resources.profile_theme
import app.dodora.dodostream.core.designsystem.resources.settings_playback_device_language
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoThemePresets
import app.dodora.dodostream.core.model.profile.Profile
import app.dodora.dodostream.core.model.settings.AppLanguage
import app.dodora.dodostream.shared.feature.settings.ChoicePanel
import app.dodora.dodostream.shared.feature.settings.SettingsPage
import app.dodora.dodostream.shared.message.AppMessage
import app.dodora.dodostream.shared.message.AppMessages
import com.composables.icons.lucide.ChevronRight
import com.composables.icons.lucide.Lucide
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

private enum class ProfileChoice { Theme, Language }

/** Everything about whoever is watching. Theme and language change with the press. */
@Composable
internal fun ProfilePage(
    profile: Profile,
    isLast: Boolean,
    onEdit: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val store = koinInject<ProfileStore>()
    val scope = rememberCoroutineScope()
    var choosesPin by rememberSaveable { mutableStateOf(false) }
    if (choosesPin) PinSettingsPanel(profile, onClose = { choosesPin = false })
    var deletes by rememberSaveable { mutableStateOf(false) }
    if (deletes) DeleteProfile(profile, isLast, onClose = { deletes = false })
    var choosing by rememberSaveable { mutableStateOf<ProfileChoice?>(null) }
    val themes = DodoThemePresets.all.map { preset -> themeName(preset.id)?.let { stringResource(it) } ?: preset.id }
    val theme = DodoThemePresets.all.indexOf(DodoThemePresets.byId(profile.theme.orEmpty()))
    when (choosing) {
        ProfileChoice.Theme -> {
            ChoicePanel(
                id = "profile-theme",
                title = stringResource(Res.string.profile_theme),
                options = themes,
                selectedIndex = theme,
                onChoose = { index -> scope.launch { store.chooseTheme(profile, DodoThemePresets.all[index].id) } },
                onClose = { choosing = null },
            )
        }

        ProfileChoice.Language -> {
            val languages = listOf(null) + AppLanguage.entries
            ChoicePanel(
                id = "profile-language",
                title = stringResource(Res.string.profile_language),
                options = languages.map { stringResource(it.label) },
                selectedIndex = languages.indexOf(profile.language),
                onChoose = { index -> scope.launch { store.setLanguage(profile.id, languages[index]) } },
                onClose = { choosing = null },
            )
        }

        null -> {}
    }
    SettingsPage(stringResource(Res.string.navigation_profile), onBack, modifier.testTag("settings-profile-page")) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = DodoDimens.spacing.m),
            verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.s),
        ) {
            DodoListItem(
                title = profile.name,
                description = stringResource(Res.string.profile_edit),
                onClick = onEdit,
                leading = { DodoAvatar(icon = profile.avatar.symbol.icon, contentDescription = null, tone = profile.avatar.color.tone) },
                trailing = { DodoIcon(Lucide.ChevronRight, contentDescription = null) },
                modifier = Modifier.screenFocus("edit", initial = true).testTag("profile-edit"),
            )
            DodoValueRow(
                title = stringResource(Res.string.profile_theme),
                value = themes[theme],
                onClick = { choosing = ProfileChoice.Theme },
                modifier = Modifier.screenFocus("theme").testTag("profile-theme"),
            )
            DodoValueRow(
                title = stringResource(Res.string.profile_language),
                value = stringResource(profile.language.label),
                onClick = { choosing = ProfileChoice.Language },
                modifier = Modifier.screenFocus("language").testTag("profile-language"),
            )
            DodoValueRow(
                title = stringResource(Res.string.profile_pin),
                value = stringResource(if (profile.locked) Res.string.profile_pin_on else Res.string.profile_pin_off),
                onClick = { choosesPin = true },
                modifier = Modifier.screenFocus("pin").testTag("profile-pin"),
            )
            DodoValueRow(
                title = stringResource(Res.string.profile_delete),
                onClick = { deletes = true },
                modifier = Modifier.screenFocus("delete").testTag("profile-delete"),
            )
        }
    }
}

/** Asks before it deletes [profile]. With a PIN, only whoever knows it can. */
@Composable
private fun DeleteProfile(
    profile: Profile,
    isLast: Boolean,
    onClose: () -> Unit,
) {
    val store = koinInject<ProfileStore>()
    val messages = koinInject<AppMessages>()
    val scope = rememberCoroutineScope()
    var isAllowed by remember { mutableStateOf(!profile.locked) }
    if (!isAllowed) {
        EnterPinPanel(
            profile = profile,
            check = { store.checkPin(profile.id, it) },
            onRight = { isAllowed = true },
            // Also called after the right PIN, when the question follows.
            onClose = { if (!isAllowed) onClose() },
        )
        return
    }
    DeleteProfileDialog(
        profile = profile,
        isLast = isLast,
        onDelete = { scope.launch { store.delete(profile, messages) } },
        onClose = onClose,
    )
}

/** The question before [profile] is deleted. */
@Composable
internal fun DeleteProfileDialog(
    profile: Profile,
    isLast: Boolean,
    onDelete: () -> Unit,
    onClose: () -> Unit,
) {
    DodoDialog(
        title = stringResource(Res.string.profile_delete_title, profile.name),
        onDismissRequest = onClose,
        confirm = DodoDialogAction(stringResource(Res.string.profile_delete_confirm), onDelete),
        dismiss = DodoDialogAction(stringResource(Res.string.common_cancel), onClose),
        destructive = true,
    ) {
        DodoText(stringResource(if (isLast) Res.string.profile_delete_last_text else Res.string.profile_delete_text))
    }
}

/** Deletes [profile] and says so. The message also replaces an "Undo" that would bring something back for this profile. */
internal suspend fun ProfileStore.delete(
    profile: Profile,
    messages: AppMessages,
) {
    messages.show(AppMessage(Res.string.profile_deleted, profile.name))
    delete(profile.id)
}

/** The default theme is not stored, so a better one later reaches everybody who never chose. */
internal suspend fun ProfileStore.chooseTheme(
    profile: Profile,
    theme: String,
) = setTheme(profile.id, theme.takeUnless { it == DodoThemePresets.DEFAULT_ID })

internal fun themeName(id: String): StringResource? =
    when (id) {
        "emerald" -> Res.string.preset_emerald
        "sapphire" -> Res.string.preset_sapphire
        "amethyst" -> Res.string.preset_amethyst
        "ember" -> Res.string.preset_ember
        else -> null
    }

/** A language is called what its speakers call it, so everybody finds their own. */
internal val AppLanguage?.label: StringResource
    get() =
        when (this) {
            null -> Res.string.settings_playback_device_language
            AppLanguage.English -> Res.string.profile_language_english
            AppLanguage.German -> Res.string.profile_language_german
            AppLanguage.BrazilianPortuguese -> Res.string.profile_language_portuguese_brazil
            AppLanguage.Portuguese -> Res.string.profile_language_portuguese_portugal
            AppLanguage.Spanish -> Res.string.profile_language_spanish
            AppLanguage.French -> Res.string.profile_language_french
            AppLanguage.Italian -> Res.string.profile_language_italian
            AppLanguage.Dutch -> Res.string.profile_language_dutch
            AppLanguage.Polish -> Res.string.profile_language_polish
            AppLanguage.Turkish -> Res.string.profile_language_turkish
            AppLanguage.Romanian -> Res.string.profile_language_romanian
            AppLanguage.Czech -> Res.string.profile_language_czech
            AppLanguage.Hungarian -> Res.string.profile_language_hungarian
            AppLanguage.Swedish -> Res.string.profile_language_swedish
            AppLanguage.Danish -> Res.string.profile_language_danish
            AppLanguage.Norwegian -> Res.string.profile_language_norwegian
            AppLanguage.Finnish -> Res.string.profile_language_finnish
            AppLanguage.Indonesian -> Res.string.profile_language_indonesian
        }
