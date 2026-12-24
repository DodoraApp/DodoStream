package app.dodora.dodostream.shared.feature.connections

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.dodora.dodostream.core.data.sync.Connection
import app.dodora.dodostream.core.data.sync.Connections
import app.dodora.dodostream.core.data.sync.ServiceFailure
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.connections_failed
import app.dodora.dodostream.core.designsystem.resources.connections_failed_busy
import app.dodora.dodostream.core.designsystem.resources.connections_failed_daily_limit
import app.dodora.dodostream.core.designsystem.resources.connections_failed_offline
import app.dodora.dodostream.core.designsystem.resources.connections_failed_refused
import app.dodora.dodostream.core.designsystem.resources.connections_failed_unreachable
import app.dodora.dodostream.core.designsystem.resources.connections_gone
import app.dodora.dodostream.core.designsystem.resources.connections_signed_out
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.shared.message.AppMessage
import app.dodora.dodostream.shared.message.AppMessages
import kotlinx.coroutines.flow.emptyFlow
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/** The connections of [profile], empty until they are read. */
@Composable
internal fun rememberConnections(profile: ProfileId?): List<Connection> {
    val connections = koinInject<Connections>()
    val flow = remember(connections, profile) { profile?.let(connections::of) ?: emptyFlow() }
    val connected by flow.collectAsStateWithLifecycle(emptyList())
    return connected
}

/** Says once that a sync ended badly. */
@Composable
internal fun SyncProblemEffect(
    connections: Connections,
    messages: AppMessages,
) {
    LaunchedEffect(connections, messages) {
        connections.problems.collect { messages.show(AppMessage(it.reason.text(), it.service.name, isError = true)) }
    }
}

/** Takes the name of the service. */
internal fun ServiceFailure.Reason.text(): StringResource =
    when (this) {
        ServiceFailure.Reason.Offline -> Res.string.connections_failed_offline
        ServiceFailure.Reason.Unreachable, ServiceFailure.Reason.Unclear -> Res.string.connections_failed_unreachable
        ServiceFailure.Reason.Busy -> Res.string.connections_failed_busy
        ServiceFailure.Reason.DailyLimit -> Res.string.connections_failed_daily_limit
        ServiceFailure.Reason.SignedOut -> Res.string.connections_signed_out
        ServiceFailure.Reason.Refused -> Res.string.connections_failed_refused
        ServiceFailure.Reason.Invalid -> Res.string.connections_failed
    }

/** What is wrong with this connection, if anything is. */
@Composable
internal fun Connection.problem(): String? =
    when (val state = state) {
        is Connection.State.Failed -> stringResource(state.reason.text(), service.name)
        is Connection.State.NeedsDecision -> stringResource(Res.string.connections_gone, service.name, state.count)
        Connection.State.SignedOut -> stringResource(Res.string.connections_signed_out, service.name)
        Connection.State.Idle, Connection.State.Running -> null
    }
