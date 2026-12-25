package app.dodora.dodostream.shared

import app.dodora.dodostream.core.data.remote.RemoteAccess
import app.dodora.dodostream.core.data.remote.RemotePhone
import app.dodora.dodostream.core.data.remote.RemoteState
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import org.koin.core.context.GlobalContext
import org.koin.dsl.module

/** The remote control for a picture. The real one has another port and another code every time. */
internal fun useScriptedPhone(phone: RemotePhone = RemotePhone.Invited("482913")) =
    GlobalContext.get().loadModules(
        listOf(
            module {
                single<RemoteAccess> {
                    object : RemoteAccess {
                        override val state = MutableStateFlow(RemoteState.Ready("http://192.168.0.24:41237"))
                        override val phone = flowOf(phone)

                        override suspend fun run() = awaitCancellation()

                        override suspend fun invite() = awaitCancellation()

                        override fun disconnect() = Unit
                    }
                }
            },
        ),
    )
