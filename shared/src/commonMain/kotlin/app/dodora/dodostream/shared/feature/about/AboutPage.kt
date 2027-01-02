package app.dodora.dodostream.shared.feature.about

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import app.dodora.dodostream.core.data.log.BugLog
import app.dodora.dodostream.core.data.platform.PlatformEnvironment
import app.dodora.dodostream.core.data.platform.PlatformUi
import app.dodora.dodostream.core.data.sync.Connections
import app.dodora.dodostream.core.data.update.AppUpdates
import app.dodora.dodostream.core.designsystem.component.DodoIcon
import app.dodora.dodostream.core.designsystem.component.DodoIconButton
import app.dodora.dodostream.core.designsystem.component.DodoListItem
import app.dodora.dodostream.core.designsystem.component.DodoLogo
import app.dodora.dodostream.core.designsystem.component.DodoNewsDot
import app.dodora.dodostream.core.designsystem.component.DodoQrPanel
import app.dodora.dodostream.core.designsystem.component.DodoText
import app.dodora.dodostream.core.designsystem.focus.screenFocus
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.about_bug
import app.dodora.dodostream.core.designsystem.resources.about_code
import app.dodora.dodostream.core.designsystem.resources.about_discord
import app.dodora.dodostream.core.designsystem.resources.about_feature
import app.dodora.dodostream.core.designsystem.resources.about_legal
import app.dodora.dodostream.core.designsystem.resources.about_licenses
import app.dodora.dodostream.core.designsystem.resources.about_log
import app.dodora.dodostream.core.designsystem.resources.about_privacy
import app.dodora.dodostream.core.designsystem.resources.about_report_issue
import app.dodora.dodostream.core.designsystem.resources.about_report_text
import app.dodora.dodostream.core.designsystem.resources.about_source
import app.dodora.dodostream.core.designsystem.resources.about_trakt
import app.dodora.dodostream.core.designsystem.resources.about_version
import app.dodora.dodostream.core.designsystem.resources.addons_no_browser
import app.dodora.dodostream.core.designsystem.resources.news_title
import app.dodora.dodostream.core.designsystem.resources.settings_about_title
import app.dodora.dodostream.core.designsystem.resources.update_version
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.designsystem.theme.DodoTheme
import app.dodora.dodostream.core.model.sync.TrackingService
import app.dodora.dodostream.shared.feature.settings.SettingsPage
import app.dodora.dodostream.shared.message.AppMessage
import app.dodora.dodostream.shared.message.AppMessages
import com.composables.icons.lucide.Bug
import com.composables.icons.lucide.Code
import com.composables.icons.lucide.FileText
import com.composables.icons.lucide.Lightbulb
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.MessagesSquare
import com.composables.icons.lucide.QrCode
import com.composables.icons.lucide.Scale
import com.composables.icons.lucide.ShieldCheck
import com.composables.icons.lucide.Sparkles
import io.ktor.http.encodeURLParameter
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

private const val REPOSITORY = "https://github.com/DodoraApp/DodoStream"

private enum class AboutLink(
    val title: StringResource,
    val icon: ImageVector,
    val url: String,
) {
    Feature(Res.string.about_feature, Lucide.Lightbulb, "$REPOSITORY/issues/new?labels=enhancement&template=feature_request.yml"),
    Discord(Res.string.about_discord, Lucide.MessagesSquare, "https://discord.gg/fMSNVmxKfN"),
    Source(Res.string.about_source, Lucide.Code, REPOSITORY),
    Privacy(Res.string.about_privacy, Lucide.ShieldCheck, "$REPOSITORY/blob/main/PRIVACY.md"),
}

/** The form for a problem starts with what [environment] knows. The names are the IDs of its fields in bug_report.yml. */
private fun issueAddress(environment: PlatformEnvironment): String {
    val version = "${environment.appVersion} (${environment.commit})".encodeURLParameter()
    return "$REPOSITORY/issues/new?template=bug_report.yml&version=$version&device=${environment.deviceModel.encodeURLParameter()}"
}

/** A page for the browser, or for the phone. */
private data class Page(
    val title: String,
    val url: String,
)

/** Which version this is, where to get help, and what the law wants to be said. */
@Composable
internal fun AboutPage(
    onNews: () -> Unit,
    onReport: () -> Unit,
    onLicenses: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val browser = LocalUriHandler.current
    val messages = koinInject<AppMessages>()
    val platform = koinInject<PlatformUi>()
    // Many TVs have no browser, but whoever holds the remote has a phone.
    val withRemote = LocalInputModeManager.current.inputMode == InputMode.Keyboard && DodoTheme.windowSizeClass.usesNavRail
    var code by remember { mutableStateOf<Page?>(null) }
    val open: (Page) -> Unit = { page ->
        if (withRemote && !platform.hasBrowser()) {
            code = page
        } else {
            try {
                browser.openUri(page.url)
            } catch (_: IllegalArgumentException) {
                messages.show(AppMessage(Res.string.addons_no_browser, isError = true))
            }
        }
    }
    val showCode: ((Page) -> Unit)? = if (withRemote) ({ code = it }) else null
    val updates = koinInject<AppUpdates>()
    val about = stringResource(Res.string.settings_about_title)
    SettingsPage(about, onBack, modifier.testTag("settings-about-page")) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = DodoDimens.spacing.m),
            verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.s),
        ) {
            Heading()
            if (updates.isSupported) UpdateRow(updates, onNoInstaller = { open(Page(about, it)) })
            val newest = rememberNews().firstOrNull()
            if (newest != null) {
                DodoListItem(
                    title = stringResource(Res.string.news_title),
                    description = stringResource(Res.string.update_version, newest.name),
                    onClick = onNews,
                    leading = { DodoIcon(Lucide.Sparkles, contentDescription = null) },
                    trailing = if (hasUnseenNews()) ({ DodoNewsDot() }) else null,
                    modifier = Modifier.screenFocus("news", initial = !updates.isSupported).testTag("about-news"),
                )
            }
            DodoListItem(
                title = stringResource(Res.string.about_bug),
                onClick = onReport,
                leading = { DodoIcon(Lucide.Bug, contentDescription = null) },
                modifier = Modifier.screenFocus("report", initial = !updates.isSupported && newest == null).testTag("about-report"),
            )
            AboutLink.entries.forEach { link ->
                LinkRow(
                    page = Page(stringResource(link.title), link.url),
                    id = link.name,
                    onOpen = open,
                    onShowCode = showCode,
                    leading = { DodoIcon(link.icon, contentDescription = null) },
                )
            }
            DodoListItem(
                title = stringResource(Res.string.about_licenses),
                onClick = onLicenses,
                leading = { DodoIcon(Lucide.Scale, contentDescription = null) },
                modifier = Modifier.screenFocus("licenses").testTag("about-licenses"),
            )
        }
    }
    code?.let { DodoQrPanel(it.title, it.url, onClose = { code = null }) }
}

/**
 * What to do about a problem: write it on GitHub, and hand over the log. The log holds the last events of the app and
 * nothing personal, so it can go into the report as it is.
 */
@Composable
internal fun ReportProblemPage(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val browser = LocalUriHandler.current
    val messages = koinInject<AppMessages>()
    val environment = koinInject<PlatformEnvironment>()
    val platform = koinInject<PlatformUi>()
    val bugLog = koinInject<BugLog>()
    // Many TVs have no browser, but whoever holds the remote has a phone.
    val withRemote = LocalInputModeManager.current.inputMode == InputMode.Keyboard && DodoTheme.windowSizeClass.usesNavRail
    var code by remember { mutableStateOf<Page?>(null) }
    val open: (Page) -> Unit = { page ->
        if (withRemote && !platform.hasBrowser()) {
            code = page
        } else {
            try {
                browser.openUri(page.url)
            } catch (_: IllegalArgumentException) {
                messages.show(AppMessage(Res.string.addons_no_browser, isError = true))
            }
        }
    }
    val showCode: ((Page) -> Unit)? = if (withRemote) ({ code = it }) else null
    SettingsPage(stringResource(Res.string.about_bug), onBack, modifier.testTag("report-problem-page")) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = DodoDimens.spacing.m),
            verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.s),
        ) {
            DodoText(
                stringResource(Res.string.about_report_text),
                style = DodoTheme.typography.body,
                color = DodoTheme.colors.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = DodoDimens.spacing.m),
            )
            LinkRow(
                page = Page(stringResource(Res.string.about_report_issue), issueAddress(environment)),
                id = "Bug",
                onOpen = open,
                onShowCode = showCode,
                initial = true,
                leading = { DodoIcon(Lucide.Bug, contentDescription = null) },
            )
            val shareLog = stringResource(Res.string.about_log)
            DodoListItem(
                title = shareLog,
                onClick = { platform.shareText(bugLog.report(), shareLog) },
                leading = { DodoIcon(Lucide.FileText, contentDescription = null) },
                modifier = Modifier.screenFocus("buglog").testTag("report-buglog"),
            )
        }
    }
    code?.let { DodoQrPanel(it.title, it.url, onClose = { code = null }) }
}

/** A press opens the page here. With a remote, the button beside it shows the code for a phone. */
@Composable
private fun LinkRow(
    page: Page,
    id: String,
    onOpen: (Page) -> Unit,
    onShowCode: ((Page) -> Unit)?,
    leading: @Composable () -> Unit,
    initial: Boolean = false,
) {
    DodoListItem(
        title = page.title,
        onClick = { onOpen(page) },
        leading = leading,
        action =
            onShowCode?.let {
                {
                    DodoIconButton(
                        icon = Lucide.QrCode,
                        contentDescription = stringResource(Res.string.about_code, page.title),
                        onClick = { it(page) },
                        modifier = Modifier.screenFocus("$id-code").testTag("about-$id-code"),
                    )
                }
            },
        modifier = Modifier.screenFocus(id, initial = initial).testTag("about-$id"),
    )
}

@Composable
private fun Heading() {
    val environment = koinInject<PlatformEnvironment>()
    val colors = DodoTheme.colors
    Row(
        Modifier.padding(bottom = DodoDimens.spacing.m),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(DodoDimens.spacing.m),
    ) {
        DodoLogo(Modifier.size(DodoDimens.components.aboutLogo))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.xs)) {
            DodoText(
                stringResource(Res.string.about_version, environment.appVersion, environment.commit),
                style = DodoTheme.typography.subtitle,
                modifier = Modifier.testTag("about-version"),
            )
            DodoText(
                stringResource(Res.string.about_legal),
                style = DodoTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
            if (TrackingService.Trakt in koinInject<Connections>().services) {
                DodoText(
                    stringResource(Res.string.about_trakt),
                    style = DodoTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.testTag("about-trakt"),
                )
            }
        }
    }
}
