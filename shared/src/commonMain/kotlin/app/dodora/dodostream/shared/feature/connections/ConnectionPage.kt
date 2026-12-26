package app.dodora.dodostream.shared.feature.connections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.dodora.dodostream.core.data.sync.Connection
import app.dodora.dodostream.core.data.sync.Rejection
import app.dodora.dodostream.core.designsystem.component.DodoDialog
import app.dodora.dodostream.core.designsystem.component.DodoDialogAction
import app.dodora.dodostream.core.designsystem.component.DodoIcon
import app.dodora.dodostream.core.designsystem.component.DodoListItem
import app.dodora.dodostream.core.designsystem.component.DodoText
import app.dodora.dodostream.core.designsystem.component.DodoTextPanel
import app.dodora.dodostream.core.designsystem.focus.screenFocus
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.common_cancel
import app.dodora.dodostream.core.designsystem.resources.connections_disconnect
import app.dodora.dodostream.core.designsystem.resources.connections_disconnect_about
import app.dodora.dodostream.core.designsystem.resources.connections_disconnect_question
import app.dodora.dodostream.core.designsystem.resources.connections_gone
import app.dodora.dodostream.core.designsystem.resources.connections_gone_question
import app.dodora.dodostream.core.designsystem.resources.connections_gone_remove
import app.dodora.dodostream.core.designsystem.resources.connections_gone_restore
import app.dodora.dodostream.core.designsystem.resources.connections_last
import app.dodora.dodostream.core.designsystem.resources.connections_rejected
import app.dodora.dodostream.core.designsystem.resources.connections_rejected_full
import app.dodora.dodostream.core.designsystem.resources.connections_rejected_unknown
import app.dodora.dodostream.core.designsystem.resources.connections_sign_in
import app.dodora.dodostream.core.designsystem.resources.connections_sync
import app.dodora.dodostream.core.designsystem.resources.connections_syncing
import app.dodora.dodostream.core.designsystem.resources.connections_waiting
import app.dodora.dodostream.core.designsystem.resources.library_episodes
import app.dodora.dodostream.core.designsystem.resources.library_today
import app.dodora.dodostream.core.designsystem.theme.DodoDimens
import app.dodora.dodostream.core.model.CalendarDay
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.sync.TrackingService
import app.dodora.dodostream.shared.feature.settings.SettingsPage
import app.dodora.dodostream.shared.time.localMillis
import app.dodora.dodostream.shared.time.rememberTimeFormat
import app.dodora.dodostream.shared.title.dayText
import app.dodora.dodostream.shared.title.episodeText
import com.composables.icons.lucide.CircleAlert
import com.composables.icons.lucide.LogIn
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.RefreshCw
import com.composables.icons.lucide.Unlink
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** One connected service: how it goes, what it did not take, and the way out. */
@Composable
internal fun ConnectionPage(
    profile: ProfileId,
    service: TrackingService,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel = rememberConnectionsViewModel(profile)
    val connected by viewModel.connected.collectAsStateWithLifecycle()
    val known = connected
    val connection = known?.find { it.service == service }
    var isDisconnecting by remember { mutableStateOf(false) }
    var isDeciding by remember { mutableStateOf(false) }
    var showsRejected by remember { mutableStateOf(false) }
    // There is nothing to show about a service that is no longer connected.
    val isGone = known != null && connection == null
    val currentOnBack by rememberUpdatedState(onBack)
    LaunchedEffect(isGone) { if (isGone) currentOnBack() }
    SettingsPage(service.name, onBack, modifier.testTag("connection-page")) {
        if (connection == null) return@SettingsPage
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = DodoDimens.spacing.m),
            verticalArrangement = Arrangement.spacedBy(DodoDimens.spacing.s),
        ) {
            SyncRow(
                connection,
                now = viewModel.nowMillis(),
                onClick = {
                    when (connection.state) {
                        Connection.State.SignedOut -> viewModel.startSignIn(service)
                        is Connection.State.NeedsDecision -> isDeciding = true
                        Connection.State.Running -> Unit
                        Connection.State.Idle, is Connection.State.Failed -> viewModel.sync(service)
                    }
                },
            )
            if (connection.rejected.isNotEmpty()) {
                DodoListItem(
                    title = stringResource(Res.string.connections_rejected, connection.rejectedTitles().size),
                    description = connection.rejectedTitles().joinToString(),
                    onClick = { showsRejected = true },
                    leading = { DodoIcon(Lucide.CircleAlert, contentDescription = null) },
                    modifier = Modifier.screenFocus("rejected").testTag("connection-rejected"),
                )
            }
            DodoListItem(
                title = stringResource(Res.string.connections_disconnect),
                description = connection.accountName,
                onClick = { isDisconnecting = true },
                leading = { DodoIcon(Lucide.Unlink, contentDescription = null) },
                modifier = Modifier.screenFocus("disconnect").testTag("connection-disconnect"),
            )
        }
    }
    SignInPanel(viewModel)
    if (showsRejected && connection != null) {
        DodoTextPanel(
            title = stringResource(Res.string.connections_rejected, connection.rejectedTitles().size),
            text = connection.rejectedText(),
            onClose = { showsRejected = false },
        )
    }
    val gone = connection?.state as? Connection.State.NeedsDecision
    if (isDeciding && gone != null) {
        DecisionDialog(
            service = service,
            count = gone.count,
            onDecide = {
                isDeciding = false
                viewModel.decide(service, removeHere = it)
            },
            onClose = { isDeciding = false },
        )
    }
    if (isDisconnecting) {
        DodoDialog(
            title = stringResource(Res.string.connections_disconnect_question, service.name),
            onDismissRequest = { isDisconnecting = false },
            confirm =
                DodoDialogAction(stringResource(Res.string.connections_disconnect)) {
                    isDisconnecting = false
                    viewModel.disconnect(service)
                },
            modifier = Modifier.testTag("disconnect-dialog"),
            dismiss = DodoDialogAction(stringResource(Res.string.common_cancel)) { isDisconnecting = false },
            destructive = true,
        ) {
            DodoText(stringResource(Res.string.connections_disconnect_about))
        }
    }
}

@Composable
private fun SyncRow(
    connection: Connection,
    now: Long,
    onClick: () -> Unit,
) {
    val problem = connection.problem()
    val isSignedOut = connection.state is Connection.State.SignedOut
    DodoListItem(
        title =
            stringResource(
                when (connection.state) {
                    Connection.State.Running -> Res.string.connections_syncing
                    Connection.State.SignedOut -> Res.string.connections_sign_in
                    else -> Res.string.connections_sync
                },
            ),
        description = problem ?: connection.lastRunAt?.let { lastRunText(it, now) },
        descriptionIsError = problem != null,
        supporting = if (connection.waiting > 0) stringResource(Res.string.connections_waiting, connection.waiting) else null,
        onClick = onClick,
        leading = { DodoIcon(if (isSignedOut) Lucide.LogIn else Lucide.RefreshCw, contentDescription = null) },
        modifier = Modifier.screenFocus("sync", initial = true).testTag("connection-sync"),
    )
}

@Composable
private fun lastRunText(
    at: Long,
    now: Long,
): String {
    val time = rememberTimeFormat()
    val today = CalendarDay.of(localMillis(now))
    val day = CalendarDay.of(localMillis(at))
    val dayName = if (day == today) stringResource(Res.string.library_today) else dayText(day, today.year)
    return stringResource(Res.string.connections_last, dayName, time(at))
}

/** A series counts once, however many of its episodes are missing. */
private fun Connection.rejectedTitles(): List<String> = rejected.map { it.title }.distinct()

@Composable
private fun Connection.rejectedText(): String {
    val unknown = stringResource(Res.string.connections_rejected_unknown, service.name)
    val full = stringResource(Res.string.connections_rejected_full, service.name)
    return rejected
        .groupBy { it.title to it.reason }
        .map { (key, changes) ->
            val (title, reason) = key
            val episodes = changes.mapNotNull { change -> change.season?.let { season -> change.number?.let { season to it } } }.distinct()
            val name =
                when (episodes.size) {
                    0 -> title
                    1 -> episodes.single().let { (season, number) -> "$title · ${episodeText(season, number, null)}" }
                    else -> "$title · ${pluralStringResource(Res.plurals.library_episodes, episodes.size, episodes.size)}"
                }
            val why =
                when (reason) {
                    Rejection.Unknown, Rejection.Needless -> unknown
                    Rejection.Full -> full
                }
            "$name\n$why"
        }.joinToString("\n\n")
}

/** Unusually much is gone from the service, which may as well be a mistake there. Closing it leaves everything as it is. */
@Composable
private fun DecisionDialog(
    service: TrackingService,
    count: Int,
    onDecide: (removeHere: Boolean) -> Unit,
    onClose: () -> Unit,
) {
    DodoDialog(
        title = stringResource(Res.string.connections_gone, service.name, count),
        onDismissRequest = onClose,
        confirm = DodoDialogAction(stringResource(Res.string.connections_gone_remove)) { onDecide(true) },
        modifier = Modifier.testTag("decision-dialog"),
        dismiss = DodoDialogAction(stringResource(Res.string.connections_gone_restore, service.name)) { onDecide(false) },
        destructive = true,
    ) {
        DodoText(stringResource(Res.string.connections_gone_question, service.name))
    }
}
