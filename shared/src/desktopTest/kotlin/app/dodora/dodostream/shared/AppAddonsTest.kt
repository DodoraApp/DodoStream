package app.dodora.dodostream.shared

import androidx.compose.ui.test.ExperimentalTestApi
import app.dodora.dodostream.core.data.cache.Cached
import app.dodora.dodostream.core.data.cache.ResponseCache
import app.dodora.dodostream.core.data.request.Importance
import app.dodora.dodostream.core.data.stremio.StremioQueries
import app.dodora.dodostream.core.data.testing.LineUps
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.koin.core.context.GlobalContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/** The wiring of the app reaches the scripted add-ons, on the clock of the interface. */
@OptIn(ExperimentalTestApi::class)
class AppAddonsTest : AppTest() {
    override val addons = LineUps.rough()

    @Test
    fun `the app loads from add-ons through its cache, and a slow one costs no real time`() =
        runApp(Tv) {
            val cache = GlobalContext.get().get<ResponseCache>()
            val shown = mutableMapOf<String, Cached<*>>()
            val scope = CoroutineScope(Dispatchers.Main)
            for (name in listOf("main", "slow")) {
                val query = StremioQueries.catalog("https://$name.test/manifest.json", "movie", "top")
                scope.launch { shown[name] = cache.observe(query, Importance.Visible).first { it.settled } }
            }
            mainClock.advanceTimeBy(1_000)
            assertEquals(setOf("main"), shown.keys)
            mainClock.advanceTimeBy(8_000)
            assertIs<Cached.Found<*>>(shown["slow"])
            assertEquals(2, requests.size)
        }
}
