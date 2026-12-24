package app.dodora.dodostream.shared.feature.connections

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.dodora.dodostream.core.data.sync.Connection
import app.dodora.dodostream.core.data.sync.Connections
import app.dodora.dodostream.core.data.sync.SignInStep
import app.dodora.dodostream.core.designsystem.resources.Res
import app.dodora.dodostream.core.designsystem.resources.connections_connected
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.sync.TrackingService
import app.dodora.dodostream.shared.message.AppMessage
import app.dodora.dodostream.shared.message.AppMessages
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** A sign-in on its way. */
internal data class SignIn(
    val service: TrackingService,
    val step: SignInStep,
    /** The account is known here already, so nobody needs to hear what connecting means. */
    val isAgain: Boolean,
)

/** The connections of [profile]. A sign-in goes on while the user is in the browser. */
internal class ConnectionsViewModel(
    private val profile: ProfileId,
    private val connections: Connections,
    private val messages: AppMessages,
    val nowMillis: () -> Long,
) : ViewModel() {
    val services = connections.services

    /** Null until the database has answered. */
    val connected: StateFlow<List<Connection>?> =
        connections.of(profile).stateIn(viewModelScope, SharingStarted.WhileSubscribed(KEEP_MILLIS), null)

    private val mutableSignIn = MutableStateFlow<SignIn?>(null)
    val signIn: StateFlow<SignIn?> = mutableSignIn.asStateFlow()
    private var signingIn: Job? = null

    fun startSignIn(service: TrackingService) {
        signingIn?.cancel()
        val isAgain = connected.value.orEmpty().any { it.service == service }
        signingIn =
            viewModelScope.launch {
                connections.signIn(profile, service).collect { step ->
                    mutableSignIn.value = SignIn(service, step, isAgain)
                    if (step is SignInStep.Connected) {
                        messages.show(AppMessage(Res.string.connections_connected, service.name, step.accountName))
                    }
                }
            }
    }

    fun endSignIn() {
        signingIn?.cancel()
        mutableSignIn.value = null
    }

    fun sync(service: TrackingService) {
        viewModelScope.launch { connections.syncNow(profile, service) }
    }

    fun decide(
        service: TrackingService,
        removeHere: Boolean,
    ) {
        viewModelScope.launch { connections.decide(profile, service, removeHere) }
    }

    fun disconnect(service: TrackingService) {
        viewModelScope.launch { connections.disconnect(profile, service) }
    }

    private companion object {
        const val KEEP_MILLIS = 5_000L
    }
}
