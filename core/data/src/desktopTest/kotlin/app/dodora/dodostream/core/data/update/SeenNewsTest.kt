package app.dodora.dodostream.core.data.update

import app.dodora.dodostream.core.data.db.DatabaseTest
import app.dodora.dodostream.core.data.db.UserStore
import app.dodora.dodostream.core.data.platform.AppChannel
import app.dodora.dodostream.core.data.platform.PlatformEnvironment
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals

class SeenNewsTest : DatabaseTest() {
    private fun session(
        version: String,
        block: suspend (SeenNews) -> Unit,
    ) = runBlocking {
        val store = UserStore(drivers)
        try {
            block(SeenNews(store, PlatformEnvironment(version, "0dd0c0de", AppChannel.Release)))
        } finally {
            store.close()
        }
    }

    @Test
    fun `an update keeps what was seen, and a first start has seen nothing`() {
        session("1.2.0") { news ->
            assertEquals(AppVersion(0, 0, 0), news.upTo.first())
            news.markSeen()
        }
        session("1.3.1") { news ->
            assertEquals(AppVersion(1, 2, 0), news.upTo.first())
            assertEquals(AppVersion(1, 3, 1), news.current)
        }
    }
}
