package app.dodora.dodostream.shared.language

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import app.dodora.dodostream.core.model.settings.AppLanguage

/** Nobody reads it. It is static, so a change composes everything below anew, and with it every text. */
private val LocalAppLanguage = staticCompositionLocalOf<AppLanguage?> { null }

/** Shows [content] in this [language], or in that of the device. Names, dates and sorting follow, because the whole process does. */
@Composable
internal fun ProvideAppLanguage(
    language: AppLanguage?,
    content: @Composable () -> Unit,
) {
    UseLocale(language?.code)
    CompositionLocalProvider(LocalAppLanguage provides language, content = content)
}

/**
 * Makes the language with this [code], as in [AppLanguage.code], the one of the process while composing, so that what
 * follows already has it.
 */
@Composable
internal expect fun UseLocale(code: String?)

/** The same for work while the app is closed. */
internal expect fun setLocale(code: String?)
